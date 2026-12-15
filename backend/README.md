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

## Conectividad del APK release

Para el EFT, usa `releaseAcademico` con ambos servicios en `127.0.0.1` y los dos reenvíos `adb reverse` de la [guía de instalación académica](../README.md#apk-de-entrega-académica). La configuración habitual del backend y Atlas se reutiliza en cada PC. Solo los microservicios reciben la URI de Atlas.

### Distribución futura por HTTPS

En el arranque local, `usuarios-service` y `solicitudes-service` escuchan en `127.0.0.1`, en los puertos 8081 y 8082. El APK `release` necesita orígenes HTTPS que el dispositivo pueda alcanzar y cuyos certificados pueda validar. `10.0.2.2` permite que el emulador alcance el PC durante el desarrollo. En un teléfono, `localhost` apunta al teléfono y `10.0.2.2` tampoco sustituye un origen HTTPS accesible.

Si el equipo ya dispone de un proxy HTTPS autorizado, se pueden mantener los JAR locales y usar el proxy del mismo equipo o una instalación existente donde el proxy pueda alcanzar ambos servicios. Con un único origen, enruta `/api/v1/solicitudes` y sus rutas hijas a solicitudes-service. Enruta `/api/v1/sesiones`, `/api/v1/usuarios`, `/api/v1/recuperaciones` y `/api/v1/servicios`, con sus rutas hijas, a usuarios-service. Conserva métodos, rutas, encabezados de autenticación y cuerpos. Con dos orígenes, configura cada uno en su propiedad Gradle correspondiente. Usa ambos servicios contra el mismo entorno de datos autorizado para que la sesión emitida por usuarios-service se pueda validar al consultar solicitudes.

Prueba ambos orígenes desde el emulador y desde el teléfono o la red del laboratorio que se utilizará en la defensa. Para un origen exclusivamente LAN, también importan las reglas de red del laboratorio. En Android 17, este `release` con target 37 no solicita `ACCESS_LOCAL_NETWORK`. Para esa versión usa un origen HTTPS alcanzable fuera de la LAN del dispositivo. Un dispositivo de prueba con Android hasta 16 puede utilizar un proxy LAN autorizado si alcanza el host y valida su certificado.

Si los servicios ya están desplegados en infraestructura autorizada, utiliza sus orígenes HTTPS y comprueba su acceso a Atlas desde el servidor. Si todavía no hay un origen HTTPS autorizado, la conectividad de release queda pendiente de infraestructura. La URI de Atlas solo se configura en los microservicios.

## Sesión y permisos

`POST /api/v1/sesiones` recibe `usuarioId` y `contrasena`. Tras verificar BCrypt, usuarios devuelve un token aleatorio opaco, `tipo: Bearer`, `expiraEn` y el perfil `usuario`. La colección `sesiones` guarda la huella SHA-256, el usuario y las fechas de vencimiento y revocación. Ambos servicios validan el encabezado `Authorization` contra la misma colección de `mobileappdam_009d` y resuelven el rol actual en `usuarios`. La sesión dura 30 minutos. El cierre fija `revocadaEn` y la sesión deja de ser válida para ambos servicios.

## Inventario de endpoints propios

Las rutas de negocio usan el prefijo `/api/v1`. Las operaciones protegidas requieren `Authorization: Bearer <token>`.

### Usuarios, puerto 8081

| Método y ruta relativa a `/api/v1` | Acceso y operación |
| --- | --- |
| `POST /sesiones` | Público. Valida credenciales y emite sesión. |
| `DELETE /sesiones/actual` | Usuario autenticado. Revoca la sesión y devuelve 204. |
| `GET /usuarios` | Administrador. Admite `?rol=TECNICO` y los otros valores de rol. |
| `GET /usuarios/me` | Usuario autenticado. Consulta su perfil. |
| `PATCH /usuarios/me` | Usuario autenticado. Actualiza los datos permitidos de su perfil. |
| `GET /usuarios/{id}` | Titular del perfil o administrador. |
| `POST /usuarios/registro` | Público. Crea una cuenta Cliente y devuelve 201. |
| `POST /usuarios/tecnicos` | Administrador. Crea una cuenta Técnico y devuelve 201. |
| `GET /servicios` y `GET /servicios/{id}` | Usuario autenticado. El listado admite `?categoria=Soporte`. |
| `POST /recuperaciones` | Administrador. Emite el código temporal para `usuarioId` y devuelve 201. |
| `POST /recuperaciones/restablecer` | Público. Valida `usuarioId`, `codigo`, `nuevaContrasena` y `confirmacion`. Devuelve 204. |

La recuperación requiere verificación manual de identidad por el administrador y entrega del código por un canal acordado. La aplicación carece de envío de correos reales. MongoDB guarda la huella del código, su vencimiento a 10 minutos y el contador de intentos. Tras cinco intentos incorrectos se requiere un nuevo código. La misma cuenta admite una emisión por minuto. El cambio consume el código y actualiza la versión de credencial que ambos servicios comprueban para invalidar sesiones previas.

### Solicitudes, puerto 8082

Las rutas de esta tabla parten de `/api/v1/solicitudes`. El alcance de lectura permite al Cliente ver sus casos, al Técnico ver sus asignaciones y al Administrador ver todas las solicitudes operativas.

| Método y ruta relativa | Acceso y operación |
| --- | --- |
| `POST /` | Cliente. Crea a su nombre y devuelve 201. |
| `GET /` | Tres roles bajo su alcance. Admite `clienteId`, `estado`, `prioridad` y `tecnicoId`. |
| `GET /{id}` y `GET /por-codigo/{codigo}` | Tres roles bajo su alcance. |
| `PUT /{id}/asignacion` | Administrador. Asigna o reasigna un técnico. |
| `PUT /{id}/prioridad` | Administrador. Cambia a `BAJA`, `MEDIA` o `ALTA`. |
| `POST /{id}/transiciones` | Rol autorizado para la acción y estado actual. |
| `GET /{id}/historial` y `GET /{id}/comentarios` | Tres roles bajo su alcance. |
| `POST /{id}/comentarios` | Técnico asignado en `EN_PROCESO`. Registra avances. |
| `POST /{id}/evidencias` | Cliente titular o Técnico asignado en los estados habilitados. |
| `GET /{id}/evidencias/{evidenciaId}` | Tres roles bajo su alcance. |
| `DELETE /{id}` | Administrador. Marca la baja lógica de una solicitud cancelada y devuelve 204, incluso al repetir la baja. Conserva documento, historial, comentarios y evidencia en GridFS. Las consultas operativas excluyen el caso. |
| `PATCH /{id}` | Ruta reservada que devuelve 403 con sesión. Las actualizaciones usan las operaciones específicas. |

El alta recibe `servicioId`, `titulo`, `descripcion` y `categoria`. El servidor asigna código único, cliente, estado `RECIBIDA`, prioridad `MEDIA` y fechas UTC. Una sesión ausente, inválida, expirada o revocada devuelve 401. Un recurso inexistente o fuera de alcance devuelve 404. Una operación reservada devuelve 403. Los errores de validación usan `application/problem+json`. El resumen y el filtro de atrasos se calculan en Android sobre los datos consultados con el plazo académico de siete días.

Ambos servicios ofrecen `GET /_local/mobileappdam/listo` cuando se activa `mobileappdam.disponibilidad-local`. El script de arranque lo usa en loopback para comprobar la disponibilidad y el ping a MongoDB.

La API externa `GET https://jsonplaceholder.typicode.com/posts` se consume directamente desde Android con otro cliente Retrofit.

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

## Regresión del backend

En la validación EFT se ejecutaron `test` y `bootJar` con JDK 25. **Usuarios aprobó 24 de 24 y Solicitudes aprobó 46 de 46**, con cero fallos y cero omisiones. La suite incluyó 4 casos de recuperación y 3 de baja lógica contra MongoDB local aislado. Para reproducirlos, arranca un `mongod` de prueba en `127.0.0.1` con un directorio de datos nuevo, asigna su puerto a `MOBILEAPPDAM_RECUPERACION_MONGO_PORT` y `MOBILEAPPDAM_BAJA_MONGO_PORT` en la terminal y ejecuta desde la raíz `.\gradlew.bat -p backend test bootJar --rerun-tasks`. Cada integración crea y elimina su propia base de pruebas. Las suites de integración usan exclusivamente loopback.

Los informes HTML se generan en `build/reports/tests/test/index.html` y los XML en `build/test-results/test/` dentro de cada microservicio. Los JAR ejecutables se generan en `usuarios-service/build/libs/` y `solicitudes-service/build/libs/`.

## Evidencias fotográficas remotas

- `POST /api/v1/solicitudes/{id}/evidencias` recibe `multipart/form-data` con la parte `foto` y un UUID en `Idempotency-Key`. El Cliente titular puede adjuntar en `RECIBIDA`, `EN_REVISION` o `PENDIENTE_DE_INFORMACION`. El Técnico asignado puede adjuntar en `EN_PROCESO`. El servidor valida JPEG/PNG, 5 MiB y 25 megapíxeles como máximos. Devuelve la solicitud actualizada con el evento `EVIDENCIA_ADJUNTADA`. Reenviar el mismo UUID para esa solicitud y autor devuelve la evidencia ya registrada.
- `GET /api/v1/solicitudes/{id}/evidencias/{evidenciaId}` entrega la imagen al Cliente titular, al Técnico asignado o al Administrador. Ambos endpoints requieren Bearer. La clave de GridFS permanece interna.
- GridFS usa el bucket `evidencias` en `mobileappdam_009d` y crea `evidencias.files` y `evidencias.chunks` al usarse. Los metadatos y el evento se guardan juntos en `solicitudes`. Si una actualización pierde un conflicto de versión, se retira únicamente el archivo de ese intento. Si el resultado de la escritura es incierto, se conserva el archivo para evitar borrar una evidencia que pudo quedar vinculada.
