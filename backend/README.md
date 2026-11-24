# Backend MobileAppDAM · Caso 009D

Backend académico con dos aplicaciones Java 25 y Spring Boot 4.2.0. El build de este directorio tiene su propio Gradle Wrapper 9.6.0 y produce un JAR ejecutable por servicio. Los dos servidores escuchan en la interfaz local del PC. Consulta la [gestión de solicitudes de la Etapa 2B](docs/etapa-2b.md) para ver las transiciones, los filtros y el recorrido sobre una solicitud ficticia existente.

En Windows, el [inicio automático de Android y backend](../README.md#inicio-automático-en-windows) prepara los servicios que falten. Las instrucciones de esta página también permiten arrancarlos manualmente.

## Conexión a Atlas

Los dos servicios usan la base `mobileappdam_009d` del clúster Atlas preparado para el caso. Usa la cadena del usuario de base dedicado con `readWrite` limitado a esa base. Los servicios leen `spring.mongodb.uri` desde `MONGODB_URI` y fijan `spring.mongodb.database` a la base del caso. El arranque rechaza una configuración que seleccione otra base. La URI puede venir con la ruta `/mobileappdam_009d` o sin ruta de base.

En cada terminal PowerShell, desde `backend/`, introduce la URI real mediante el prompt protegido. El valor queda en el entorno de esa terminal y de sus procesos hijos, sin entrar como comando en el historial. Conserva las opciones de conexión que entrega Atlas y usa credenciales con los caracteres especiales codificados para URI. Cierra la terminal de pruebas cuando termines.

```powershell
$entradaAtlas = Read-Host 'URI privada de MongoDB Atlas para mobileappdam_009d' -AsSecureString
$punteroAtlas = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($entradaAtlas)
try {
    $env:MONGODB_URI = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($punteroAtlas)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($punteroAtlas)
    $entradaAtlas.Dispose()
}
```

[.env.example](.env.example) muestra el formato con un host ficticio. El servicio toma la variable del proceso. El ejemplo sirve como referencia y no se carga automáticamente.

## Preparar las cuentas de demostración

Las cuentas mantienen los IDs `demo-cliente`, `demo-administrador` y `demo-tecnico`. Cada una usa una contraseña definida localmente y almacenada como hash BCrypt con costo 12. El perfil `credenciales-demo` actualiza únicamente `passwordHash` si falta o es nulo, verifica el rol esperado y conserva el resto del documento. Reiniciar con el perfil activo deja intactos los hashes ya configurados.

En una base vacía, inicia primero `:usuarios-service:bootRun --args="--spring.profiles.active=demo"` y detén el servicio cuando termine de insertar los datos. En la base actual, usa los tres IDs existentes. En la terminal de usuarios, con `MONGODB_URI` ya preparada, introduce contraseñas distintas de al menos 12 caracteres y un máximo de 72 bytes UTF-8.

```powershell
function Leer-Secreto([string] $Mensaje) {
    $seguro = Read-Host $Mensaje -AsSecureString
    $puntero = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($seguro)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($puntero) }
    finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($puntero)
        $seguro.Dispose()
    }
}

$env:DEMO_CLIENTE_PASSWORD = Leer-Secreto 'Contraseña de demo-cliente'
$env:DEMO_ADMINISTRADOR_PASSWORD = Leer-Secreto 'Contraseña de demo-administrador'
$env:DEMO_TECNICO_PASSWORD = Leer-Secreto 'Contraseña de demo-tecnico'
.\gradlew.bat --no-daemon :usuarios-service:bootRun --args="--spring.profiles.active=credenciales-demo"
# Una vez preparado, detén Spring Boot con Ctrl+C y limpia las variables de arranque.
Remove-Item Env:DEMO_CLIENTE_PASSWORD,Env:DEMO_ADMINISTRADOR_PASSWORD,Env:DEMO_TECNICO_PASSWORD
```

## Compilar y arrancar

Ejecuta los comandos desde `backend/`. Cada terminal de servidor requiere su propia `MONGODB_URI`. Las contraseñas de arranque se usan durante el aprovisionamiento. Las ejecuciones normales consultan el hash de Atlas.

```powershell
.\gradlew.bat test bootJar
# Terminal 1
.\gradlew.bat --no-daemon :usuarios-service:bootRun
# Terminal 2
.\gradlew.bat --no-daemon :solicitudes-service:bootRun
```

Si el JDK no reconoce un certificado que Windows sí reconoce al resolver dependencias, usa temporalmente su almacén de confianza en la terminal de compilación. La verificación TLS sigue activa.

```powershell
$env:JAVA_TOOL_OPTIONS = "$env:JAVA_TOOL_OPTIONS -Djavax.net.ssl.trustStoreType=Windows-ROOT -Djavax.net.ssl.trustStore=NONE"
.\gradlew.bat --no-daemon test bootJar
```

## Sesión y permisos

`POST /api/v1/sesiones` recibe `usuarioId` y `contrasena`. Tras verificar BCrypt, usuarios devuelve un token aleatorio opaco, `tipo: Bearer`, `expiraEn` y el perfil `usuario`. La colección `sesiones` guarda la huella SHA-256, el usuario y las fechas de vencimiento y revocación. Ambos servicios validan el encabezado `Authorization` contra la misma colección de `mobileappdam_009d` y resuelven el rol actual en `usuarios`. La sesión dura 30 minutos. El cierre fija `revocadaEn` y la sesión deja de ser válida para ambos servicios.

| Método y ruta | Acceso |
|---|---|
| `POST /api/v1/sesiones` · 8081 | Inicio de sesión. Credenciales incorrectas devuelven 401. |
| `GET /api/v1/usuarios/me` · 8081 | Perfil de la sesión. |
| `DELETE /api/v1/sesiones/actual` · 8081 | Revoca la sesión presentada y devuelve 204. |
| `GET /api/v1/usuarios` · 8081 | Administrador. `?rol=TECNICO` filtra los técnicos. |
| `GET /api/v1/usuarios/{id}` · 8081 | Perfil propio o administrador. |
| `GET /api/v1/servicios` y `/{id}` · 8081 | Catálogo para cualquier usuario autenticado. El listado admite `?categoria=Soporte`. |
| `POST /api/v1/solicitudes` · 8082 | Cliente. El propietario y el autor del alta salen de la sesión. |
| `GET /api/v1/solicitudes`, `/{id}` y `/por-codigo/{codigo}` · 8082 | Cliente titular, técnico asignado o administrador. |
| `PATCH` y `DELETE /api/v1/solicitudes/{id}` · 8082 | 403 con sesión para los tres perfiles durante la Etapa 2A. Se conserva la lógica interna de edición, historial y baja lógica. |

Una sesión ausente, inválida, expirada o revocada devuelve 401. Un recurso inexistente o fuera del alcance devuelve el mismo 404. Una operación reservada devuelve 403. El alta recibe `servicioId`, `titulo`, `descripcion` y `categoria`; el servidor mantiene el código, el estado `RECIBIDA`, la prioridad `MEDIA` y las fechas UTC. Los campos de identidad, rol, técnico, estado y prioridad quedan fuera de la entrada. Los errores de validación usan `application/problem+json`.

## Verificar los tres perfiles desde PowerShell

En una terminal de pruebas define `Leer-Secreto` con la función anterior. Los comandos asignan las sesiones a variables y solo muestran perfiles y estados HTTP. Crean una solicitud ficticia nueva y la dejan en la base para poder revisarla.

```powershell
$usuariosApi = 'http://127.0.0.1:8081/api/v1'
$solicitudesApi = 'http://127.0.0.1:8082/api/v1/solicitudes'

function Abrir-Sesion([string] $Id) {
    $cuerpo = @{ usuarioId = $Id; contrasena = (Leer-Secreto "Contraseña de $Id") } | ConvertTo-Json -Compress
    $sesion = Invoke-RestMethod "$usuariosApi/sesiones" -Method Post -Body $cuerpo -ContentType 'application/json; charset=utf-8'
    @{ Authorization = "Bearer $($sesion.token)" }
}

function Verificar-Http([string] $Uri, [string] $Metodo, [int] $Esperado, [hashtable] $Cabecera = @{}) {
    try {
        $respuesta = Invoke-WebRequest $Uri -Method $Metodo -Headers $Cabecera -UseBasicParsing -ErrorAction Stop
        $status = [int] $respuesta.StatusCode
    } catch {
        if (-not $_.Exception.Response) { throw }
        $status = [int] $_.Exception.Response.StatusCode
    }
    if ($status -ne $Esperado) { throw "Se esperaba HTTP $Esperado y llegó HTTP $status" }
    "$Metodo $status"
}

$cliente = Abrir-Sesion 'demo-cliente'
$admin = Abrir-Sesion 'demo-administrador'
$tecnico = Abrir-Sesion 'demo-tecnico'
foreach ($cabecera in @($cliente, $admin, $tecnico)) {
    Invoke-RestMethod "$usuariosApi/usuarios/me" -Headers $cabecera | Select-Object id,nombre,rol
}

$entrada = @{
    servicioId = 'demo-soporte'
    titulo = '[DEMO-2A] Verificar alcance'
    descripcion = 'Solicitud ficticia para comprobar permisos.'
    categoria = 'Soporte'
} | ConvertTo-Json
$creada = Invoke-RestMethod $solicitudesApi -Method Post -Headers $cliente -Body $entrada -ContentType 'application/json; charset=utf-8'
$detalle = "$solicitudesApi/$($creada.id)"
$porCodigo = "$solicitudesApi/por-codigo/$($creada.codigo)"

Verificar-Http $solicitudesApi GET 401
Verificar-Http $solicitudesApi GET 200 $cliente
Verificar-Http $solicitudesApi GET 200 $admin
Verificar-Http $solicitudesApi GET 200 $tecnico
Verificar-Http $porCodigo GET 200 $cliente
Verificar-Http $detalle GET 200 $admin
Verificar-Http $porCodigo GET 404 $tecnico
Verificar-Http $detalle PATCH 403 $cliente
Verificar-Http $detalle DELETE 403 $cliente

foreach ($cabecera in @($cliente, $admin, $tecnico)) {
    Verificar-Http "$usuariosApi/sesiones/actual" DELETE 204 $cabecera
    Verificar-Http "$usuariosApi/usuarios/me" GET 401 $cabecera
    Verificar-Http $solicitudesApi GET 401 $cabecera
}
Remove-Variable cliente,admin,tecnico,cabecera
```

Las pruebas JUnit verifican el alcance entre clientes y técnicos, la validación de credenciales y la baja lógica con repositorios simulados. Para comprobar asignaciones, transiciones y avances, sigue el [recorrido de la Etapa 2B](docs/etapa-2b.md#verificación-manual-con-powershell).

## Evidencias fotográficas remotas

- `POST /api/v1/solicitudes/{id}/evidencias` recibe `multipart/form-data` con la parte `foto` y un UUID en `Idempotency-Key`. El Cliente titular puede adjuntar en `RECIBIDA`, `EN_REVISION` o `PENDIENTE_DE_INFORMACION`. El Técnico asignado puede adjuntar en `EN_PROCESO`. El servidor valida JPEG/PNG, 5 MiB y 25 megapíxeles como máximos. Devuelve la solicitud actualizada con el evento `EVIDENCIA_ADJUNTADA`. Reenviar el mismo UUID para esa solicitud y autor devuelve la evidencia ya registrada.
- `GET /api/v1/solicitudes/{id}/evidencias/{evidenciaId}` entrega la imagen al Cliente titular, al Técnico asignado o al Administrador. Ambos endpoints requieren Bearer. La clave de GridFS permanece interna.
- GridFS usa el bucket `evidencias` en `mobileappdam_009d` y crea `evidencias.files` y `evidencias.chunks` al usarse. Los metadatos y el evento se guardan juntos en `solicitudes`. Si una actualización pierde un conflicto de versión, se retira únicamente el archivo de ese intento. Si el resultado de la escritura es incierto, se conserva el archivo para evitar borrar una evidencia que pudo quedar vinculada.
