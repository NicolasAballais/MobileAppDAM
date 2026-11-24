[CmdletBinding()]
param([switch] $Detener, [string] $JavaHome)

. (Join-Path $PSScriptRoot 'Atlas-Local.ps1')
$script:RaizBackend = Join-Path (Split-Path -Parent $PSScriptRoot) 'backend'
$script:ScriptServicio = Join-Path $PSScriptRoot 'Ejecutar-Servicio.ps1'

function Obtener-Servicios {
    foreach ($dato in @(
        @{ Nombre = 'usuarios-service'; Puerto = 8081; Clase = 'com.mobileappdam.usuarios.UsuariosApplication'; Ruta = '/api/v1/usuarios/me' },
        @{ Nombre = 'solicitudes-service'; Puerto = 8082; Clase = 'com.mobileappdam.solicitudes.SolicitudesApplication'; Ruta = '/api/v1/solicitudes' }
    )) {
        $dato.Jar = Join-Path $script:RaizBackend "$($dato.Nombre)\build\libs\$($dato.Nombre)-0.1.0-SNAPSHOT.jar"
        [pscustomobject]$dato
    }
}

function Consultar-HttpLocal([int] $Puerto, [string] $Ruta) {
    $peticion = [Net.HttpWebRequest]::Create("http://127.0.0.1:$Puerto$Ruta")
    $peticion.Proxy = $null
    $peticion.AllowAutoRedirect = $false
    $peticion.Timeout = 5000
    $peticion.ReadWriteTimeout = 5000
    $respuesta = $null
    try {
        try {
            $respuesta = $peticion.GetResponse()
        } catch [Net.WebException] {
            $respuesta = $_.Exception.Response
        }
        if (-not $respuesta) { return }
        $cuerpo = $null
        if ($respuesta.ContentType -like 'application/*json*') {
            $lector = New-Object IO.StreamReader($respuesta.GetResponseStream())
            try {
                $buffer = New-Object char[] 4096
                $cantidad = $lector.ReadBlock($buffer, 0, $buffer.Length)
                if ($cantidad -lt $buffer.Length) {
                    $cuerpo = (New-Object string($buffer, 0, $cantidad)) | ConvertFrom-Json -ErrorAction Stop
                }
            } catch {} finally { $lector.Dispose() }
        }
        [pscustomobject]@{
            Codigo = [int]$respuesta.StatusCode
            Autenticacion = $respuesta.Headers['WWW-Authenticate']
            Cuerpo = $cuerpo
        }
    } finally {
        if ($respuesta) { $respuesta.Dispose() }
    }
}

function Obtener-EstadoServicio($Servicio) {
    $respuesta = Consultar-HttpLocal $Servicio.Puerto '/_local/mobileappdam/listo'
    if ($respuesta.Cuerpo.proyecto -ceq 'MobileAppDAM-009D' -and
        $respuesta.Cuerpo.servicio -ceq $Servicio.Nombre -and $respuesta.Cuerpo.base -ceq 'mobileappdam_009d') {
        if ($respuesta.Codigo -eq 200 -and $respuesta.Cuerpo.estado -ceq 'LISTO') { return 'Listo' }
        if ($respuesta.Codigo -eq 503 -and $respuesta.Cuerpo.estado -ceq 'ATLAS_NO_DISPONIBLE') { return 'Atlas' }
    }
    $escuchas = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if ($Servicio.Puerto -notin $escuchas.Port) { return 'Libre' }

    # Compatibilidad con bootRun y JAR anteriores a la comprobación de disponibilidad.
    $protegida = Consultar-HttpLocal $Servicio.Puerto $Servicio.Ruta
    if ($protegida.Codigo -eq 401 -and $protegida.Autenticacion -eq 'Bearer' -and
        $protegida.Cuerpo.detail -ceq 'La sesión es inválida o expiró.') {
        foreach ($escucha in @(Get-NetTCPConnection -State Listen -LocalPort $Servicio.Puerto -ErrorAction SilentlyContinue)) {
            if ($escucha.LocalAddress -ne '127.0.0.1') { continue }
            $proceso = Get-CimInstance Win32_Process -Filter "ProcessId = $($escucha.OwningProcess)" -ErrorAction SilentlyContinue
            if ($proceso.Name -in @('java.exe', 'javaw.exe') -and (
                $proceso.CommandLine -match ('(?:^|[\s"])' + [regex]::Escape($Servicio.Clase) + '(?=$|[\s"])') -or
                $proceso.CommandLine -match [regex]::Escape($Servicio.Jar)
            )) { return 'Anterior' }
        }
    }
    'Ocupado'
}

function Resolver-Java([string] $RutaJava) {
    if (-not $RutaJava) { $RutaJava = $env:JAVA_HOME }
    if ($RutaJava) {
        $java = Join-Path $RutaJava 'bin\java.exe'
    } else {
        $java = (Get-Command java.exe -ErrorAction SilentlyContinue).Source
    }
    if (-not $java -or -not [IO.File]::Exists($java)) {
        throw 'Instala un JDK 25 y configura JAVA_HOME para iniciar el backend.'
    }
    (Resolve-Path -LiteralPath $java).Path
}

function Compilar-Backend($Servicios, [string] $Java) {
    $tareas = $Servicios | ForEach-Object { ":$($_.Nombre):bootJar" }
    $arranque = New-Object Diagnostics.ProcessStartInfo
    $arranque.FileName = $env:ComSpec
    $arranque.WorkingDirectory = $script:RaizBackend
    $arranque.Arguments = '/d /c gradlew.bat --no-daemon ' + ($tareas -join ' ')
    $arranque.UseShellExecute = $false
    $arranque.EnvironmentVariables.Remove('MONGODB_URI')
    $arranque.EnvironmentVariables['JAVA_HOME'] = Split-Path -Parent (Split-Path -Parent $Java)
    $proceso = [Diagnostics.Process]::Start($arranque)
    try {
        $proceso.WaitForExit()
        if ($proceso.ExitCode -ne 0) { throw 'No se pudieron compilar los servicios. Revisa el JDK 25 y el acceso a los repositorios de Gradle.' }
    } finally { $proceso.Dispose() }
}

function Ruta-Registro($Servicio, [string] $Directorio) {
    Join-Path $Directorio "servicio-$($Servicio.Puerto).json"
}

function Obtener-ControlServicio($Servicio, [string] $Directorio) {
    $ruta = Ruta-Registro $Servicio $Directorio
    if (-not [IO.File]::Exists($ruta)) { return }
    try {
        $registro = [IO.File]::ReadAllText($ruta) | ConvertFrom-Json
        if ($registro.Marca -notmatch '\A[0-9a-f]{32}\z' -or $registro.Nombre -cne $Servicio.Nombre) { return }
        $proceso = Get-Process -Id $registro.Pid -ErrorAction Stop
        if ($proceso.ProcessName -notin @('powershell', 'pwsh') -or
            $proceso.StartTime.ToUniversalTime().Ticks -ne [long]$registro.Inicio) {
            $proceso.Dispose()
            return
        }
        [pscustomobject]@{ Proceso = $proceso; Control = Join-Path $Directorio $registro.Marca }
    } catch {}
}

function Iniciar-ServicioLocal($Servicio, [string] $Directorio, [string] $Java) {
    $marca = [guid]::NewGuid().ToString('N')
    $control = Join-Path $Directorio $marca
    $arranque = New-Object Diagnostics.ProcessStartInfo
    $arranque.FileName = (Get-Process -Id $PID).Path
    $arranque.Arguments = '-NoProfile -NonInteractive -ExecutionPolicy RemoteSigned -File "{0}" -Java "{1}" -Jar "{2}" -Nombre {3} -Puerto {4} -Control "{5}"' -f
        $script:ScriptServicio, $Java, $Servicio.Jar, $Servicio.Nombre, $Servicio.Puerto, $control
    # ShellExecute abre el supervisor aparte de la consola y los flujos de Gradle.
    $arranque.UseShellExecute = $true
    $arranque.WindowStyle = [Diagnostics.ProcessWindowStyle]::Hidden
    $proceso = [Diagnostics.Process]::Start($arranque)
    try {
        $registro = @{
            Nombre = $Servicio.Nombre; Pid = $proceso.Id
            Inicio = $proceso.StartTime.ToUniversalTime().Ticks; Marca = $marca
        }
        [IO.File]::WriteAllText((Ruta-Registro $Servicio $Directorio), ($registro | ConvertTo-Json -Compress))
    } catch {
        [IO.File]::WriteAllText("$control.detener", '')
        $proceso.Dispose()
        throw
    }
    [pscustomobject]@{ Proceso = $proceso; Control = $control }
}

function Esperar-Servicio($Servicio, $Control, [int] $Segundos) {
    $limite = [DateTime]::UtcNow.AddSeconds($Segundos)
    do {
        $estado = Obtener-EstadoServicio $Servicio
        if ($estado -in @('Listo', 'Anterior')) { return }
        if ($Control.Proceso.HasExited) {
            if ($estado -eq 'Ocupado') { throw "El puerto $($Servicio.Puerto) está ocupado por otro programa." }
            throw "$($Servicio.Nombre) terminó antes de estar disponible. Revisa Java 25 y la conexión con Atlas (Internet, acceso de red y credencial)."
        }
        Start-Sleep -Milliseconds 400
    } while ([DateTime]::UtcNow -lt $limite)
    if ($estado -eq 'Atlas') {
        throw "$($Servicio.Nombre) responde, pero Atlas no está disponible. Revisa Internet, el acceso de red y la credencial local."
    }
    throw "$($Servicio.Nombre) no respondió a tiempo en el puerto $($Servicio.Puerto). Comprueba Java 25 y la conexión con Atlas."
}

function Preparar-Backend($Servicios, [string] $Directorio, [string] $RutaJava, [int] $Segundos = 90) {
    $faltantes = @()
    foreach ($servicio in $Servicios) {
        $estado = Obtener-EstadoServicio $servicio
        if ($estado -eq 'Listo') {
            Write-Host "$($servicio.Nombre) ya está listo en $($servicio.Puerto)."
            continue
        }
        if ($estado -eq 'Anterior') {
            Write-Host "$($servicio.Nombre) ya está activo en $($servicio.Puerto). La versión anterior no expone el diagnóstico de Atlas."
            continue
        }
        if ($estado -eq 'Atlas') {
            throw "$($servicio.Nombre) está activo, pero Atlas no está disponible. Revisa Internet, el acceso de red y la credencial."
        }
        $control = Obtener-ControlServicio $servicio $Directorio
        if ($control) {
            try { Esperar-Servicio $servicio $control $Segundos } finally { $control.Proceso.Dispose() }
            continue
        }
        if ($estado -eq 'Ocupado') { throw "El puerto $($servicio.Puerto) está ocupado por un programa sin identificar. No se detuvo." }
        $faltantes += $servicio
    }
    if (-not $faltantes) { return }

    # Comprueba DPAPI antes de compilar. Cada supervisor lee la credencial al iniciar su Java.
    (Leer-CredencialAtlas $Directorio).Dispose()
    $java = Resolver-Java $RutaJava
    Compilar-Backend $faltantes $java
    foreach ($servicio in $faltantes) {
        $estado = Obtener-EstadoServicio $servicio
        if ($estado -in @('Listo', 'Anterior')) { continue }
        if ($estado -eq 'Atlas') { throw "$($servicio.Nombre) está activo, pero Atlas no está disponible." }
        if ($estado -eq 'Ocupado') { throw "El puerto $($servicio.Puerto) se ocupó durante la compilación. No se detuvo el proceso." }
        if (-not [IO.File]::Exists($servicio.Jar)) { throw "Falta el JAR de $($servicio.Nombre) después de compilar." }
        Write-Host "Iniciando $($servicio.Nombre) en $($servicio.Puerto)..."
        $control = Iniciar-ServicioLocal $servicio $Directorio $java
        try { Esperar-Servicio $servicio $control $Segundos } finally { $control.Proceso.Dispose() }
        Write-Host "$($servicio.Nombre) disponible."
    }
    foreach ($servicio in $Servicios) {
        $estado = Obtener-EstadoServicio $servicio
        if ($estado -eq 'Atlas') { throw "$($servicio.Nombre) responde, pero Atlas no está disponible." }
        if ($estado -notin @('Listo', 'Anterior')) { throw "$($servicio.Nombre) dejó de responder durante la preparación." }
    }
}

function Detener-Backend($Servicios, [string] $Directorio) {
    foreach ($servicio in $Servicios) {
        $control = Obtener-ControlServicio $servicio $Directorio
        if (-not $control) {
            Write-Host "$($servicio.Nombre) no tiene un proceso iniciado por esta automatización."
            continue
        }
        try {
            [IO.File]::WriteAllText("$($control.Control).detener", '')
            if (-not $control.Proceso.WaitForExit(15000)) {
                throw "$($servicio.Nombre) no confirmó el cierre. Revisa su estado antes de volver a iniciar."
            }
            [IO.File]::Delete((Ruta-Registro $servicio $Directorio))
            [IO.File]::Delete("$($control.Control).detener")
            [IO.File]::Delete("$($control.Control).resultado")
            Write-Host "$($servicio.Nombre) detenido."
        } finally { $control.Proceso.Dispose() }
    }
}

if ($MyInvocation.InvocationName -ne '.') {
    $ErrorActionPreference = 'Stop'
    if ([Console]::IsOutputRedirected) { [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false) }
    $mutex = New-Object Threading.Mutex($false, 'Local\MobileAppDAM-009D-Backend')
    $bloqueado = $false
    try {
        try { $bloqueado = $mutex.WaitOne([TimeSpan]::FromMinutes(5)) }
        catch [Threading.AbandonedMutexException] { $bloqueado = $true }
        if (-not $bloqueado) { throw 'Ya hay otra preparación del backend en curso.' }
        $servicios = @(Obtener-Servicios)
        $directorio = Obtener-DirectorioMobileAppDAM
        if ($Detener) { Detener-Backend $servicios $directorio }
        else { Preparar-Backend $servicios $directorio $JavaHome }
    } catch {
        [Console]::Error.WriteLine($_.Exception.Message)
        exit 1
    } finally {
        if ($bloqueado) { $mutex.ReleaseMutex() }
        $mutex.Dispose()
    }
}
