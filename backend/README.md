# Backend MobileAppDAM · Caso 009D

Etapa 1A con dos aplicaciones Java 25 y Spring Boot 4.2.0. El build de este directorio tiene su propio Gradle Wrapper 9.6.0 y produce un JAR ejecutable por servicio. Los dos servidores escuchan en la interfaz local del PC. Los endpoints son para pruebas académicas con datos ficticios y requieren autenticación y autorización antes de cualquier exposición.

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

## Compilar, probar y arrancar

```powershell
# Desde backend/
.\gradlew.bat test bootJar

# Terminal 1. El perfil demo inserta usuarios y catálogo reproducibles
.\gradlew.bat --no-daemon :usuarios-service:bootRun --args="--spring.profiles.active=demo"

# Terminal 2
.\gradlew.bat --no-daemon :solicitudes-service:bootRun
```

El perfil `demo` usa IDs fijos e inserta solo registros que faltan. Puede iniciarse varias veces conservando los documentos existentes. Para arrancar usuarios y catálogo sin sembrar datos, omite `--args`.

Si el JDK no puede resolver dependencias por un certificado que Windows sí reconoce, usa temporalmente su almacén de confianza en la terminal de compilación. La verificación TLS sigue activa.

```powershell
$env:JAVA_TOOL_OPTIONS = "$env:JAVA_TOOL_OPTIONS -Djavax.net.ssl.trustStoreType=Windows-ROOT -Djavax.net.ssl.trustStore=NONE"
.\gradlew.bat --no-daemon test bootJar
```

## Usuarios y catálogo · 8081

Las respuestas de usuarios tienen los campos `id`, `nombre` y `rol`. Los roles almacenados son `CLIENTE`, `ADMINISTRADOR` y `TECNICO`. Filtrar por rol es una consulta de datos. En catálogo se devuelven los servicios activos con `id`, `nombre`, `categoria` y `descripcion`.

| Método y ruta | Respuesta |
|---|---|
| `GET /api/v1/usuarios` | Lista de usuarios. `?rol=TECNICO` lista solo técnicos. |
| `GET /api/v1/usuarios/{id}` | Usuario o 404. |
| `GET /api/v1/servicios` | Lista de servicios activos. Admite `?categoria=Soporte`. |
| `GET /api/v1/servicios/{id}` | Servicio activo o 404. |

```powershell
Invoke-RestMethod 'http://127.0.0.1:8081/api/v1/usuarios'
Invoke-RestMethod 'http://127.0.0.1:8081/api/v1/usuarios?rol=TECNICO'
Invoke-RestMethod 'http://127.0.0.1:8081/api/v1/servicios?categoria=Soporte'
```

## Solicitudes · 8082

| Método y ruta | Respuesta |
|---|---|
| `POST /api/v1/solicitudes` | 201 con `Location` y la solicitud creada. |
| `GET /api/v1/solicitudes` | Lista de solicitudes vigentes, por fecha de creación descendente. |
| `GET /api/v1/solicitudes/{id}` | Solicitud vigente o 404. |
| `GET /api/v1/solicitudes/por-codigo/{codigo}` | Solicitud vigente por código o 404. |
| `PATCH /api/v1/solicitudes/{id}` | 200 con la solicitud actualizada. Admite `servicioId`, `titulo`, `descripcion` y `categoria`. |
| `DELETE /api/v1/solicitudes/{id}` | 204. Registra una baja lógica y conserva el documento y su historial. |

El alta exige `clienteId`, `servicioId`, `titulo`, `descripcion` y `categoria`. El servidor asigna el ID como cadena, el código único, `RECIBIDA`, prioridad `MEDIA`, `tecnicoId: null` y fechas UTC en formato ISO 8601. La respuesta incluye `historial`, `comentarios` y `evidencias`. El historial registra las operaciones de esta etapa con `actorId: null` porque aún no hay una sesión autenticada. Los comentarios, las evidencias, las asignaciones y los cambios de estado tienen su estructura prevista para etapas posteriores.

`PATCH` conserva campos omitidos o con `null` y requiere al menos un valor editable. El estado, la prioridad y el propietario se mantienen durante esa edición. Los errores devuelven `application/problem+json` con `status` y `detail`. En validaciones de campos también incluyen `campos` con el motivo de cada campo inválido.

```powershell
$solicitudes = 'http://127.0.0.1:8082/api/v1/solicitudes'
$cuerpo = @{
    clienteId = 'demo-cliente'
    servicioId = 'demo-soporte'
    titulo = 'Diagnóstico de demo'
    descripcion = 'Pantalla en negro al iniciar.'
    categoria = 'Soporte'
} | ConvertTo-Json
$creada = Invoke-RestMethod $solicitudes -Method Post -Body $cuerpo -ContentType 'application/json; charset=utf-8'
$detalle = "$solicitudes/$($creada.id)"
Invoke-RestMethod $detalle
Invoke-RestMethod "$solicitudes/por-codigo/$($creada.codigo)"
Invoke-RestMethod $detalle -Method Patch -Body '{"titulo":"Diagnóstico actualizado"}' -ContentType 'application/json; charset=utf-8'
Invoke-RestMethod $solicitudes
# Baja únicamente de la solicitud ficticia creada arriba
Invoke-RestMethod $detalle -Method Delete
```

Los IDs de cliente y servicio se reciben como referencias de demostración. La verificación entre microservicios y el control de quién puede ejecutar cada acción se incorporarán en una fase posterior.

## Verificar persistencia real

Con la conexión privada configurada, arranca ambos servicios y crea la solicitud de ejemplo. Antes de darla de baja, reinicia `solicitudes-service` y consulta el mismo ID. En Atlas verifica las colecciones `usuarios`, `servicios_catalogo` y `solicitudes` dentro de `mobileappdam_009d`, además del índice único de `codigo`. Tras la baja, comprueba que la API devuelve 404 y el documento conserva `eliminadaEn` y el evento `BAJA_LOGICA`. Las pruebas JUnit ejecutan la lógica y los contratos HTTP con repositorios simulados.
