param(
    [Parameter(Mandatory)] [string] $Java,
    [Parameter(Mandatory)] [string] $Jar,
    [Parameter(Mandatory)] [ValidateSet('usuarios-service', 'solicitudes-service')] [string] $Nombre,
    [Parameter(Mandatory)] [int] $Puerto,
    [Parameter(Mandatory)] [string] $Control
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Atlas-Local.ps1')
[Environment]::SetEnvironmentVariable('MONGODB_URI', $null, 'Process')
$javaProceso = $null
try {
    $arranque = New-Object System.Diagnostics.ProcessStartInfo
    $arranque.FileName = $Java
    $arranque.WorkingDirectory = Split-Path -Parent $Jar
    $arranque.Arguments = '-jar "{0}" --server.port={1} --server.address=127.0.0.1 --spring.application.name={2} --spring.mongodb.database=mobileappdam_009d --spring.config.location=classpath:/application.properties --mobileappdam.disponibilidad-local=true' -f $Jar, $Puerto, $Nombre
    $arranque.UseShellExecute = $false
    $arranque.CreateNoWindow = $true
    $arranque.RedirectStandardOutput = $true
    $arranque.RedirectStandardError = $true
    # Usa la configuración del JAR y excluye perfiles o propiedades de Spring heredados de otras tareas.
    foreach ($clave in @($arranque.EnvironmentVariables.Keys)) {
        if ($clave -like 'SPRING_*' -or $clave -in @('JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS', 'JDK_JAVA_OPTIONS')) {
            $arranque.EnvironmentVariables.Remove($clave)
        }
    }
    $credencial = Leer-CredencialAtlas (Split-Path -Parent $Control)
    try {
        $javaProceso = Usar-UriSegura $credencial {
            param($uri)
            $arranque.EnvironmentVariables['MONGODB_URI'] = $uri
            [Diagnostics.Process]::Start($arranque)
        }
    } finally {
        $arranque.EnvironmentVariables.Remove('MONGODB_URI')
        $credencial.Dispose()
    }
    # Consumir ambas salidas evita bloqueos. Ninguna salida cruda de Java se guarda o imprime.
    $null = $javaProceso.StandardOutput.BaseStream.CopyToAsync([IO.Stream]::Null)
    $null = $javaProceso.StandardError.BaseStream.CopyToAsync([IO.Stream]::Null)
    while (-not $javaProceso.WaitForExit(500)) {
        if ([IO.File]::Exists("$Control.detener")) {
            $javaProceso.Kill()
            $javaProceso.WaitForExit()
            [IO.File]::WriteAllText("$Control.resultado", 'detenido')
            return
        }
    }
    [IO.File]::WriteAllText("$Control.resultado", "salida $($javaProceso.ExitCode)")
} catch {
    # Un error de arranque puede contener la URI. Solo se comunica un estado fijo.
    [IO.File]::WriteAllText("$Control.resultado", 'error de arranque')
} finally {
    if ($javaProceso) {
        if (-not $javaProceso.HasExited) {
            try { $javaProceso.Kill(); $javaProceso.WaitForExit() } catch {}
        }
        $javaProceso.Dispose()
    }
}
