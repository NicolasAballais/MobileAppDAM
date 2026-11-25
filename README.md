# Evaluación - Gestión móvil de solicitudes

Aplicación móvil desarrollada en Android Studio para gestionar y realizar seguimiento de solicitudes de clientes de una empresa de servicios informáticos y digitales.

El proyecto corresponde a la Evaluación Parcial 2 de la asignatura Desarrollo de Aplicaciones Móviles (DSY1105).

## Integrantes

- Nicolás Aballais
- Ricardo Peralta

## Funcionalidades implementadas

- Inicio de sesión con el servicio de usuarios Spring Boot y perfiles Cliente, Administrador y Técnico.
- Menú principal de navegación.
- Gestión de solicitudes en línea con Retrofit, Spring Boot y MongoDB Atlas, con acciones según el perfil.
- Registro de nuevas solicitudes.
- Edición y eliminación de solicitudes.
- Generación automática de código único de seguimiento.
- Estado inicial de las solicitudes: "Recibida".
- Validación de campos obligatorios.
- Listado reactivo de solicitudes almacenadas.
- Persistencia local mediante Room.
- Arquitectura MVVM.
- Gestión de estado mediante UiState y StateFlow.
- Captura de evidencias fotográficas mediante la cámara.
- Asociación de múltiples fotografías a una solicitud.
- Visualización y eliminación de evidencias fotográficas.
- Consulta de solicitudes mediante códigos QR.
- Lectura de códigos QR utilizando la cámara del dispositivo.
- Notificaciones locales al registrar o actualizar solicitudes.
- Animaciones y retroalimentación visual en la interfaz.

## Arquitectura

El proyecto utiliza una estructura basada en MVVM:

- UI: pantallas desarrolladas con Jetpack Compose.
- ViewModel: manejo de estado y lógica de validación.
- Repository: intermediario entre ViewModel y persistencia.
- DAO: acceso a los datos almacenados.
- Room: persistencia local de solicitudes y evidencias.
- Navigation Compose: navegación entre pantallas.

## Recursos nativos utilizados

### Cámara

La cámara se utiliza para:

- Capturar fotografías como evidencias asociadas a solicitudes.
- Leer códigos QR que contienen códigos de seguimiento.

### Notificaciones

La aplicación utiliza notificaciones locales de Android para informar cuando una solicitud es registrada o actualizada.

## Persistencia

Las solicitudes en línea se guardan en MongoDB Atlas a través de `solicitudes-service`. La gestión local usa Room.

Las evidencias fotográficas se guardan en el almacenamiento interno de la aplicación y Room mantiene la asociación entre cada fotografía y su solicitud correspondiente.

Los datos permanecen disponibles después de cerrar y volver a ejecutar la aplicación.

## Tecnologías utilizadas

- Kotlin
- Android Studio
- Jetpack Compose
- Material 3
- MVVM
- Room
- StateFlow
- Navigation Compose
- CameraX
- ML Kit Barcode Scanning
- Coil

## Ejecución del proyecto

En el segundo PC, clona `master` y abre la carpeta que contiene `settings.gradle.kts` en una versión de Android Studio compatible con Android Gradle Plugin 9.4.1.

```powershell
git clone --branch master https://github.com/NicolasAballais/MobileAppDAM.git
cd MobileAppDAM
```

Instala el SDK de **Android 17 (API 37)**, Android SDK Platform-Tools, Android Emulator y una imagen de sistema desde SDK Manager. Android Studio crea `local.properties` con la ruta del SDK local. Si compilas antes de abrir el IDE, configura `ANDROID_HOME` con la ruta de ese SDK. Gradle se ejecuta con el wrapper del repositorio.

Para el circuito con `10.0.2.2`, usa el **emulador** y sigue el inicio automático de la sección siguiente. Concede los permisos de red local, cámara y notificaciones cuando correspondan. Para instalar un APK de entrega en un teléfono físico, consulta [APK de entrega](#apk-de-entrega).

Para utilizar el lector QR en un emulador, la cámara del dispositivo virtual puede configurarse para utilizar la webcam del computador.

### Inicio automático en Windows

Cada integrante necesita Windows con PowerShell y un **JDK 25**. Configura `JAVA_HOME` antes de abrir Android Studio y selecciona ese JDK en la configuración de Gradle del IDE si hace falta. El primer uso del Gradle Wrapper requiere acceso HTTPS a Gradle, Google Maven y Maven Central. Si el JDK devuelve `PKIX` al descargar dependencias y Windows reconoce el certificado, consulta el [procedimiento con el almacén de confianza de Windows](backend/README.md#compilar-y-arrancar).

Confirma que el segundo PC tenga acceso autorizado al mismo clúster Atlas. Solicita la URI y las contraseñas de demostración por el canal privado del equipo. Para la base `mobileappdam_009d`, usa las cuentas y datos ya aprovisionados. La sección de aprovisionamiento del backend se reserva para preparar una base nueva.

**Una vez por usuario y computador**, abre PowerShell en la raíz del repositorio y ejecuta:

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Configurar-Atlas.ps1
```

Pega la URI privada en el prompt protegido. Windows DPAPI la cifra para tu usuario en `%LOCALAPPDATA%\MobileAppDAM\atlas.dpapi`. Repite el mismo comando si cambia la URI. El archivo es local a tu perfil y se configura desde cero en el otro computador.

**En Android Studio**, abre o sincroniza el proyecto, verifica que `app` esté en la variante **debug**, elige el emulador y selecciona **MobileAppDAM — Android + Backend (Debug)**. Al pulsar **Run ▶**, la tarea `:prepararBackendLocal` reutiliza los servicios disponibles y prepara los que falten en 8081 y 8082. Al terminar la tarea, Android Studio instala y abre la app. El siguiente Run repite la comprobación con la credencial ya guardada.

Si la configuración compartida no aparece después de sincronizar, agrega **Run Gradle task** con `:prepararBackendLocal` antes de la tarea de Android en una configuración Android App para `Evaluacion.app`. También puedes preparar ambos servicios con un solo comando y pulsar **Run** en la configuración tradicional:

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Iniciar-Backend.ps1
```

La comprobación de los procesos nuevos incluye un ping a MongoDB. Las instancias iniciadas con una versión anterior se reconocen por el proceso Java y su ruta protegida. Su diagnóstico de Atlas queda disponible cuando se actualicen y se inicien con la automatización.

Al terminar las operaciones de la app, usa este comando para cerrar los servicios iniciados por la automatización. Los servicios arrancados manualmente se cierran con **Ctrl+C** en sus terminales originales. Para aplicar una URI nueva en procesos ya activos, vuelve a iniciarlos después de cerrarlos.

```powershell
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File .\scripts\Iniciar-Backend.ps1 -Detener
```

La configuración `.run/`, los scripts y los wrappers están incluidos en `master`. Mantén el directorio `%LOCALAPPDATA%\MobileAppDAM` en cada computador. El archivo DPAPI y los registros de proceso se generan allí.

## Compilar, probar y medir cobertura

Ejecuta desde la raíz del repositorio. Para la suite instrumentada, enciende el emulador antes de lanzar Gradle. Las pruebas usan APIs simuladas, Room en memoria y archivos temporales.

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:coberturaLogicaDebug
.\gradlew.bat -p backend test bootJar
```

Gradle deja estos informes después de ejecutar cada suite.

- Unitarias Android en `app/build/reports/tests/testDebugUnitTest/index.html`.
- Instrumentadas en `app/build/reports/androidTests/connected/debug/index.html`.
- JaCoCo en `app/build/reports/jacoco/coberturaLogicaDebug/html/index.html`.
- Backend en `backend/usuarios-service/build/reports/tests/test/index.html` y `backend/solicitudes-service/build/reports/tests/test/index.html`.

## APK de entrega

Para un `release` con login y solicitudes remotas, configura `usuariosReleaseBaseUrl` y `solicitudesReleaseBaseUrl` en el `gradle.properties` de tu usuario de Gradle. Usa los orígenes HTTPS del equipo, accesibles desde el teléfono y con una cadena de certificados válida. Los servicios locales de la configuración debug escuchan en el PC. Con las propiedades de release vacías, Gradle puede compilar, pero la app queda sin orígenes para login y solicitudes.

La tarea `:app:assembleRelease` produce un APK sin firmar en `app/build/outputs/apk/release/`. Para el APK de entrega, elige **Build → Generate Signed Bundle / APK → APK**, selecciona el módulo `app` y la variante `release`, y usa el almacén de claves autorizado para la entrega. Mantén el almacén fuera del repositorio e introduce sus credenciales en el asistente. Verifica el APK generado con `apksigner verify --verbose` de Android SDK Build-Tools y comprueba el login en el teléfono con los orígenes HTTPS definitivos.

## Flujo principal

Inicia sesión por ID y abre la opción de solicitudes en línea de tu perfil. El Cliente también puede abrir la gestión local y consultar solicitudes locales por QR. Los tres perfiles tienen acceso a Posts.

Antes de la defensa, abre **Posts** en el emulador y comprueba que muestra las publicaciones de JSONPlaceholder. Si Android informa `Trust anchor for certification path not found`, comprueba si el equipo usa inspección HTTPS de antivirus o de red. Ejecuta la demostración en un entorno donde Android reciba una cadena de certificados de confianza. El almacén de Windows del JDK se aplica a Gradle, mientras Android valida sus propias conexiones HTTPS.

### Demostrar el circuito remoto en el emulador

Ejecuta las escrituras de este circuito con autorización sobre los datos de demostración de Atlas.

1. Prepara los dos servicios con el [inicio automático en Windows](#inicio-automático-en-windows). El [README del backend](backend/README.md#compilar-y-arrancar) conserva el procedimiento manual.
2. Ejecuta la variante `debug` en Android Emulator. La app conecta a `10.0.2.2:8081` para sesión, catálogo y directorio, y a `10.0.2.2:8082` para solicitudes. En Android 17, concede el permiso de red local cuando se solicite.
3. Ingresa con `demo-cliente` y su contraseña ya aprovisionada. En **Solicitudes en línea** → **Crear solicitud**, elige un servicio, ingresa título y descripción y envía. Anota el código del detalle en estado **Recibida**. Vuelve al menú y cierra sesión.
4. Ingresa con `demo-administrador`. En **Gestionar solicitudes en línea**, localiza el mismo código. Puedes usar **Filtros** para elegir cliente, estado, prioridad o técnico. Abre el detalle, pulsa **Revisar y clasificar**, confirma la categoría, cambia la prioridad y elige el técnico en **Asignar técnico**. El estado pasa a **Asignada**.
5. Cierra sesión e ingresa con `demo-tecnico`. Abre **Mis casos asignados**, localiza el código y elige **Comenzar atención**. Usa **Registrar avance** y **Proponer resolución** con sus respectivos comentarios. Comprueba el estado **Resuelta**.
6. Cierra sesión e ingresa de nuevo con `demo-cliente`. Abre el mismo código desde el listado y comprueba el historial y los comentarios. Usa **Confirmar resolución** para llegar a **Cerrada**, o **Solicitar reapertura** con un motivo para volver a **En revisión**. La reapertura libera al técnico. Para probar ambos resultados en la misma solicitud, reabre, repite la asignación y la atención, y confirma la segunda resolución.
7. Comprueba en Atlas, mediante una consulta de solo lectura, que el mismo código existe en `mobileappdam_009d.solicitudes` con su estado e historial.

El dispositivo guarda el token y su vencimiento cifrados mediante Android Keystore en un archivo excluido de copias de seguridad. Cerrar sesión borra ese archivo y solicita la revocación al servidor. Si falla la conexión, la app vuelve al login e informa que la revocación remota no se pudo confirmar.

El permiso de red local y la excepción HTTP se declaran en `src/debug` y la excepción se limita a `10.0.2.2`. Los orígenes de release se configuran con las propiedades Gradle `usuariosReleaseBaseUrl` y `solicitudesReleaseBaseUrl`, usando URLs HTTPS sin credenciales. JSONPlaceholder conserva su cliente Retrofit independiente.

La creación remota usa la categoría del servicio seleccionado y el administrador puede reclasificarla en la revisión. El detalle y las respuestas de escritura incluyen historial, comentarios y metadatos de las fotos.

### Demostrar fotos y QR remotos

1. Con autorización para trabajar sobre una solicitud de demostración, abre su detalle con el Cliente titular en **Recibida**, **En revisión** o **Pendiente de información**. Pulsa **Tomar foto**, captura una imagen ficticia y pulsa **Subir foto**.
2. Desde otra sesión autorizada, abre la misma solicitud y pulsa **Ver foto** en **Evidencias fotográficas**. Cuando el Técnico asignado tenga el caso **En proceso**, puede tomar y subir otra foto desde su detalle.
3. En el detalle de una solicitud nueva o existente, pulsa **Mostrar QR**. Android genera la imagen a partir del código de seguimiento. **Compartir QR** envía un PNG y **Compartir código** envía el código en texto plano.
4. Abre el PNG en otro dispositivo o en una pantalla frente a la webcam configurada como cámara del emulador. Desde el listado remoto, pulsa **Consultar por QR**, **Escanear código QR** y luego **Consultar solicitud**. El detalle se abre si el perfil tiene acceso. Para un código desconocido o ajeno, el lector muestra un error y permite escanear de nuevo.
5. Para comprobar el QR local, abre **Consultar solicitud local por QR** en el menú Cliente y usa el código de 8 caracteres de una solicitud de Room.

Los borradores de fotos remotas quedan separados por sesión de usuario y solicitud dentro de `filesDir/evidencias-remotas`. Si se interrumpe la subida, comprueba el estado desde el detalle. El borrador conserva su identificador y queda disponible para reintentar si el servidor todavía no lo registró.

## Datos utilizados

Todos los datos, códigos QR y evidencias utilizados durante el desarrollo y demostración son ficticios y tienen únicamente fines académicos.
