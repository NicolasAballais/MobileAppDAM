$ErrorActionPreference = 'Stop'
. (Join-Path (Split-Path -Parent $PSScriptRoot) 'Iniciar-Backend.ps1')

function Afirmar([bool] $Condicion, [string] $Mensaje) {
    if (-not $Condicion) { throw $Mensaje }
}

function Esperar-Fallo([scriptblock] $Accion, [string] $Patron) {
    try { & $Accion }
    catch {
        if ($_.Exception.Message -like $Patron) { return }
        throw
    }
    throw "Faltó el error esperado: $Patron"
}

function Puerto-Prueba {
    $socket = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, 0)
    try { $socket.Start(); $socket.LocalEndpoint.Port } finally { $socket.Stop() }
}

function Probar-ArranqueDesdeOtroProceso($Servicios, [string] $Directorio, [string] $UriSimulada) {
    $hijoScript = Join-Path $Directorio 'preparar procesos simulados.ps1'
    $configuracion = Join-Path $Directorio 'servicios de prueba.json'
    [IO.File]::WriteAllText($configuracion, ($Servicios | ConvertTo-Json))
    [IO.File]::WriteAllText($hijoScript, @'
param($Principal, $Directorio, $Configuracion)
$ErrorActionPreference = 'Stop'
. $Principal
function Compilar-Backend($Servicios, [string] $Java) {}
$servicios = Get-Content -LiteralPath $Configuracion -Raw | ConvertFrom-Json
Preparar-Backend $servicios $Directorio '' 15
'@)
    $inicio = New-Object Diagnostics.ProcessStartInfo
    $inicio.FileName = (Get-Process -Id $PID).Path
    $principal = Join-Path (Split-Path -Parent $PSScriptRoot) 'Iniciar-Backend.ps1'
    $inicio.Arguments = '-NoProfile -NonInteractive -ExecutionPolicy RemoteSigned -File "{0}" -Principal "{1}" -Directorio "{2}" -Configuracion "{3}"' -f
        $hijoScript, $principal, $Directorio, $configuracion
    $inicio.UseShellExecute = $false
    $inicio.CreateNoWindow = $true
    $inicio.RedirectStandardOutput = $true
    $inicio.RedirectStandardError = $true
    $proceso = [Diagnostics.Process]::Start($inicio)
    try {
        $salida = $proceso.StandardOutput.ReadToEndAsync()
        $errores = $proceso.StandardError.ReadToEndAsync()
        Afirmar ($proceso.WaitForExit(30000)) 'La preparación no devolvió el control al proceso que la invocó.'
        Afirmar ($proceso.ExitCode -eq 0) 'Falló el arranque desde un proceso separado.'
        Afirmar ($salida.Wait(3000) -and $errores.Wait(3000)) 'Un servicio dejó abierta la salida del proceso de preparación.'
        Afirmar (-not ($salida.Result + $errores.Result).Contains($UriSimulada)) 'La salida de Java expuso la URI de prueba.'
        foreach ($servicio in $Servicios) {
            Afirmar ((Obtener-EstadoServicio $servicio) -eq 'Listo') 'Un servicio terminó junto con la preparación.'
        }
    } finally {
        if (-not $proceso.HasExited) { $proceso.Kill(); $proceso.WaitForExit() }
        $proceso.Dispose()
    }
}

# El doble usa Java y HTTP en puertos efímeros. Nunca conecta a MongoDB.
$fuente = @'
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

class ServicioSimulado {
    public static void main(String[] args) throws Exception {
        String uri = System.getenv("MONGODB_URI");
        if (uri == null || !uri.startsWith("mongodb+srv://fixture:") || !uri.endsWith("/mobileappdam_009d")) {
            System.exit(20);
        }
        // La prueba exige que estos dos textos no salgan del supervisor.
        System.out.println(uri);
        System.err.println(uri);
        if (System.getenv("SPRING_PROFILES_ACTIVE") != null) System.exit(21);

        int puerto = Integer.parseInt(opcion(args, "--server.port="));
        String nombre = opcion(args, "--spring.application.name=");
        boolean caido = uri.contains("@sin-atlas.invalid/");
        var servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", puerto), 0);
        servidor.createContext("/_local/mobileappdam/listo", intercambio -> {
            String respuesta = """
                    {"proyecto":"MobileAppDAM-009D","servicio":"%s","base":"mobileappdam_009d","estado":"%s"}
                    """.formatted(nombre, caido ? "ATLAS_NO_DISPONIBLE" : "LISTO");
            byte[] cuerpo = respuesta.getBytes(StandardCharsets.UTF_8);
            try (intercambio) {
                intercambio.getResponseHeaders().set("Content-Type", "application/json");
                intercambio.sendResponseHeaders(caido ? 503 : 200, cuerpo.length);
                intercambio.getResponseBody().write(cuerpo);
            }
        });
        servidor.start();
    }

    private static String opcion(String[] args, String prefijo) {
        return Arrays.stream(args).filter(arg -> arg.startsWith(prefijo)).findFirst()
                .orElseThrow().substring(prefijo.length());
    }
}
'@

# Cambia únicamente el paso de empaquetado. Se conservan el arranque, DPAPI, HTTP y cierre reales.
$script:compilacionesPrueba = @()
function Compilar-Backend($Servicios, [string] $Java) {
    $script:compilacionesPrueba += @($Servicios | ForEach-Object { $_.Nombre })
}

$temporal = [IO.Path]::GetFullPath([IO.Path]::GetTempPath())
$marcaPrueba = 'MobileAppDAM prueba ' + [guid]::NewGuid().ToString('N')
$directorio = Join-Path $temporal $marcaPrueba
$jar = Join-Path $directorio 'servicio simulado.jar'
$servicios = @(Obtener-Servicios)
$servicios[0].Puerto = Puerto-Prueba
do { $servicios[1].Puerto = Puerto-Prueba } while ($servicios[0].Puerto -eq $servicios[1].Puerto)
foreach ($servicio in $servicios) {
    Afirmar ($servicio.Puerto -notin @(8081, 8082)) 'La prueba no puede usar los puertos reales.'
    $servicio.Jar = $jar
}
$java = Resolver-Java ''
$bin = Split-Path -Parent $java
$original = [Environment]::GetEnvironmentVariable('MONGODB_URI', 'Process')
$simulada = "mongodb+srv://fixture:$([guid]::NewGuid().ToString('N'))@atlas-prueba.invalid/mobileappdam_009d"
$secreto = ConvertTo-SecureString $simulada -AsPlainText -Force

try {
    $null = [IO.Directory]::CreateDirectory($directorio)
    $archivo = Join-Path $directorio 'ServicioSimulado.java'
    [IO.File]::WriteAllText($archivo, $fuente)
    & (Join-Path $bin 'javac.exe') --add-modules jdk.httpserver -d $directorio $archivo
    Afirmar ($LASTEXITCODE -eq 0) 'No compiló el servicio simulado.'
    & (Join-Path $bin 'jar.exe') --create --file $jar --main-class ServicioSimulado -C $directorio ServicioSimulado.class
    Afirmar ($LASTEXITCODE -eq 0) 'No se pudo empaquetar el servicio simulado.'

    Esperar-Fallo { Preparar-Backend $servicios $directorio '' 10 } '*Falta la credencial de Atlas*'
    Afirmar ($script:compilacionesPrueba.Count -eq 0) 'Se intentó compilar sin credencial.'
    Guardar-CredencialAtlas $secreto $directorio
    $rutaCredencial = Join-Path $directorio 'atlas.dpapi'
    Afirmar (-not [IO.File]::ReadAllText($rutaCredencial).Contains($simulada)) 'La credencial se guardó en claro.'
    $recuperada = Leer-CredencialAtlas $directorio
    try {
        Usar-UriSegura $recuperada { param($uri) Afirmar ($uri -ceq $simulada) 'Falló la recuperación con DPAPI.' }
    } finally { $recuperada.Dispose() }

    Preparar-Backend $servicios $directorio '' 15
    $registros = @($servicios | ForEach-Object { [IO.File]::ReadAllText((Ruta-Registro $_ $directorio)) })
    Afirmar ($script:compilacionesPrueba.Count -eq 2) 'Debieron iniciarse ambos servicios.'
    [IO.File]::Delete($rutaCredencial)
    Preparar-Backend $servicios $directorio '' 15
    Afirmar ($script:compilacionesPrueba.Count -eq 2) 'Se duplicaron servicios activos.'
    foreach ($i in 0, 1) {
        Afirmar ($registros[$i] -ceq [IO.File]::ReadAllText((Ruta-Registro $servicios[$i] $directorio))) 'Cambió el registro de un servicio reutilizado.'
    }

    Detener-Backend @($servicios[1]) $directorio
    Guardar-CredencialAtlas $secreto $directorio
    Preparar-Backend $servicios $directorio '' 15
    Afirmar ($script:compilacionesPrueba.Count -eq 3 -and $script:compilacionesPrueba[-1] -eq 'solicitudes-service') 'Se debía iniciar solo el servicio faltante.'
    Afirmar ($registros[0] -ceq [IO.File]::ReadAllText((Ruta-Registro $servicios[0] $directorio))) 'Se reinició el servicio que ya funcionaba.'
    Detener-Backend $servicios $directorio

    Probar-ArranqueDesdeOtroProceso $servicios $directorio $simulada
    Detener-Backend $servicios $directorio

    $ajeno = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $servicios[0].Puerto)
    try {
        $ajeno.Start()
        Esperar-Fallo { Preparar-Backend $servicios $directorio '' 5 } '*ocupado por un programa sin identificar*'
        Afirmar ($ajeno.LocalEndpoint.Port -eq $servicios[0].Puerto) 'Se afectó el puerto ajeno.'
    } finally { $ajeno.Stop() }

    $caida = ConvertTo-SecureString ($simulada.Replace('@atlas-prueba.invalid/', '@sin-atlas.invalid/')) -AsPlainText -Force
    try { Guardar-CredencialAtlas $caida $directorio } finally { $caida.Dispose() }
    Esperar-Fallo { Preparar-Backend $servicios $directorio '' 6 } '*Atlas no está disponible*'
    Detener-Backend $servicios $directorio
    Afirmar ([Environment]::GetEnvironmentVariable('MONGODB_URI', 'Process') -ceq $original) 'Cambió el entorno de la sesión.'
    Write-Host 'Pruebas aprobadas: DPAPI y rotación, arranque doble y parcial, reutilización, puertos ajenos, Atlas caído, rutas con espacios y procesos separados sin secretos en su salida.'
} finally {
    $secreto.Dispose()
    Detener-Backend $servicios $directorio
    $comprobado = (Resolve-Path -LiteralPath $directorio -ErrorAction SilentlyContinue).Path
    if ($comprobado -and (Split-Path $comprobado -Leaf) -eq $marcaPrueba -and
        (Split-Path $comprobado -Parent).TrimEnd('\') -eq $temporal.TrimEnd('\')) {
        Remove-Item -LiteralPath $comprobado -Recurse
    }
}
