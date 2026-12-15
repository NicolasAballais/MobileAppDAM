# MobileAppDAM · EFT DSY1105

Aplicación Android del caso 009D de Desarrollo de Aplicaciones Móviles. Una empresa de servicios informáticos y digitales recibe solicitudes de clientes, coordina su atención y permite seguirlas mediante un código único o QR.

## Integrantes

- Nicolás Aballais
- Ricardo Peralta

## Funcionalidades y permisos

| Rol | Acciones en línea |
| --- | --- |
| Cliente | Se registra, consulta y edita su perfil, crea solicitudes desde el catálogo y consulta solo las propias. Recibe un código y estado inicial **Recibida**. Puede adjuntar fotos en los estados habilitados, responder consultas, confirmar una resolución y pedir reapertura. |
| Administrador | Consulta las solicitudes operativas de todos los clientes, revisa y clasifica, asigna técnicos y prioridad, solicita información, cierra o cancela y puede dar de baja una solicitud cancelada. Cuenta con filtros, resumen de estados y atrasos, alta de técnicos y emisión de códigos de recuperación. |
| Técnico | Consulta solo las solicitudes asignadas, inicia la atención, registra avances y adjunta fotos durante el trabajo y propone la resolución. |

La sesión se inicia con ID y contraseña. El backend aplica el alcance y los permisos en cada petición. El detalle muestra estado, última actualización, historial, comentarios y evidencias. El flujo principal pasa por **Recibida**, **En revisión**, **Asignada**, **En proceso**, **Resuelta** y **Cerrada**. La reapertura devuelve el caso a **En revisión** y libera al técnico. **Compartir seguimiento** prepara un mensaje con código, título, categoría, estado y referencia. El selector de Android permite enviarlo a WhatsApp si está instalado. El acceso por código o QR conserva los permisos del listado.

El CRUD remoto comprende alta, consulta, actualizaciones mediante operaciones específicas y baja lógica. La baja conserva la solicitud cancelada, su historial, comentarios y fotos en MongoDB y la retira de la consulta operativa. Las pantallas Room tienen su propio CRUD y permiten retirar fotos locales. Los formularios ofrecen mensajes de validación, estados de carga y retroalimentación visual con Compose y Material 3.

### Recuperación de contraseña

1. El usuario contacta al administrador y este verifica manualmente su identidad.
2. El administrador genera un código temporal para el ID del usuario y se lo entrega por un canal acordado. La aplicación carece de envío de correos reales.
3. Desde **Recuperar contraseña**, el usuario ingresa su ID, el código y la nueva contraseña con su confirmación. El código dura 10 minutos, admite hasta cinco intentos incorrectos y se consume al completar el cambio. El cambio invalida las sesiones anteriores. Las cuentas de demostración protegidas quedan fuera de este procedimiento.

### API externa

**Posts**, disponible para los tres roles, muestra títulos y contenido de comunicados ficticios desde `GET https://jsonplaceholder.typicode.com/posts`. `PostViewModel`, `PostRepository` y el cliente Retrofit externo gestionan carga, resultados, lista vacía y error. Este circuito tiene su propio origen HTTPS y opera independientemente de las solicitudes y los microservicios.

## Arquitectura

Las pantallas de Jetpack Compose y Navigation Compose observan `UiState` mediante `StateFlow`. Los ViewModels coordinan validaciones, acciones y errores. Los repositorios acceden a Room mediante DAO o a los microservicios mediante interfaces Retrofit y DTO JSON. Spring Boot aplica los permisos y las reglas de negocio antes de persistir en MongoDB con Spring Data.

| Ruta | Contenido |
| --- | --- |
| `app/src/main/java/com/example/evaluacion/` | `ui` contiene pantallas, navegación y ViewModels. `data/local` y `data/remote` contienen Room y Retrofit. `data/repository` conecta ambos tipos de datos con los ViewModels. |
| `app/src/main/res/`, `app/src/debug/`, `app/src/releaseAcademico/` | Recursos Android y configuración de red por variante. |
| `app/src/test/`, `app/src/androidTest/` | Pruebas unitarias e instrumentadas. |
| `backend/usuarios-service/` | Spring Boot en 8081. Login, sesiones, perfiles, registro, técnicos, recuperación y catálogo. |
| `backend/solicitudes-service/` | Spring Boot en 8082. Solicitudes, asignación, prioridad, transiciones, historial, comentarios y evidencias. |
| `backend/shared/`, `scripts/`, `.run/` | Identidad y sesión compartidas por los servicios, scripts PowerShell y configuración de arranque de Android Studio. |

Consulta el [inventario de endpoints, permisos y operaciones del backend](backend/README.md#inventario-de-endpoints-propios).

## Recursos nativos utilizados

### Cámara

La cámara se utiliza para:

- Capturar fotografías como evidencias asociadas a solicitudes.
- Leer códigos QR que contienen códigos de seguimiento.

### Notificaciones

La aplicación utiliza notificaciones locales de Android para informar cuando se registra o actualiza una solicitud de Room.

### Almacenamiento interno y compartir

Android guarda fotos locales y borradores en almacenamiento privado de la aplicación. `FileProvider` concede acceso temporal a la cámara y permite compartir el PNG del QR. La app solicita cámara para escanear y notificaciones cuando la versión de Android lo requiere. CameraX y ML Kit leen el QR. ZXing genera el QR de seguimiento.

## Persistencia

MongoDB Atlas es la fuente de verdad de los flujos compartidos. Los microservicios mantienen usuarios, catálogo, sesiones, solicitudes e historial en `mobileappdam_009d`. Las fotos remotas viajan por HTTP multipart y se guardan en GridFS, con metadatos en la solicitud. Solo los microservicios reciben la URI a través de su entorno.

Room guarda las solicitudes y las referencias a evidencias del circuito local. Cada foto reside en el almacenamiento privado del dispositivo. Los circuitos local y remoto son independientes y carecen de sincronización o doble escritura.

Desde el login, **Demostración local sin conexión** abre el CRUD Room con almacenamiento privado separado y datos de prueba ingresados por el usuario. No crea una sesión remota. Las pantallas locales de un cliente autenticado usan otra base y otra carpeta de evidencias, identificadas por su usuario y el origen del servicio. La antigua base compartida `solicitudes_database` y sus archivos se conservan sin reasignar sus registros, porque carecen de propietario.

En la gestión remota, el resumen y el filtro **Solo atrasadas** usan el mismo cálculo. Una solicitud activa está atrasada cuando han transcurrido **más de siete días** desde su creación. El cálculo excluye **Resuelta**, **Cerrada** y **Cancelada**. Los siete días son una decisión académica del proyecto, definida en `AtrasoSolicitudRemota.kt`.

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

En el segundo PC, usa la copia de entrega o clona el repositorio y selecciona la referencia de entrega indicada por el equipo. Abre la carpeta que contiene `settings.gradle.kts` en Android Studio compatible con Android Gradle Plugin 9.4.1.

```powershell
git clone https://github.com/NicolasAballais/MobileAppDAM.git
cd MobileAppDAM
```

Instala el SDK de **Android 17 (API 37)**, Android SDK Platform-Tools, Android Emulator y una imagen de sistema desde SDK Manager. Android Studio crea `local.properties` con la ruta del SDK local. Si compilas antes de abrir el IDE, configura `ANDROID_HOME` con la ruta de ese SDK. Gradle se ejecuta con el wrapper del repositorio.

Para verificar la firma instala también Android SDK Build-Tools. Para el circuito académico en un teléfono, usa Android 7.0 o superior (API 24) y un cable USB con transferencia de datos. Windows y PowerShell cubren los scripts proporcionados. El PC necesita acceso a los repositorios de dependencias, a Atlas para el backend y a JSONPlaceholder para la demostración de Posts.

Para el circuito con `10.0.2.2`, usa el **emulador** y sigue el inicio automático de la sección siguiente. Concede los permisos de red local, cámara y notificaciones cuando correspondan. Para instalar un APK de entrega en un teléfono físico, consulta [APK de entrega académica](#apk-de-entrega-académica).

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

La configuración `.run/`, los scripts y los wrappers forman parte del código fuente. El archivo cifrado con DPAPI y los registros de proceso se generan en `%LOCALAPPDATA%\MobileAppDAM` por computador y usuario.

## Compilar, probar y medir cobertura

Ejecuta desde la raíz del repositorio. Las pruebas Android usan APIs simuladas, Room en memoria o aislado por escenario y archivos temporales. Las integraciones del backend usan un MongoDB de prueba separado. [Configurar las integraciones de MongoDB](backend/README.md#regresión-del-backend)

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
.\gradlew.bat :app:coberturaLogicaDebug
.\gradlew.bat -p backend test bootJar
.\gradlew.bat :app:assembleDebugAndroidTest
```

Para ejecutar la suite instrumentada, selecciona un AVD limpio para pruebas y confirma su nombre mediante `adb -s SERIAL_AVD_TEST emu avd name`. Ejecuta `.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.injected.device.serial=SERIAL_AVD_TEST"`. Si Gradle no registra casos, instala los APK debug de la aplicación y de pruebas en ese AVD y ejecuta AndroidJUnitRunner directamente.

```powershell
$adb = Join-Path $env:LOCALAPPDATA 'Android\Sdk\platform-tools\adb.exe'
$serial = 'SERIAL_AVD_TEST'
& $adb -s $serial install -r app/build/outputs/apk/debug/app-debug.apk
& $adb -s $serial install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
& $adb -s $serial shell am instrument -w -r com.example.evaluacion.test/androidx.test.runner.AndroidJUnitRunner
```

| Informe | Ubicación |
| --- | --- |
| Android unitarias | `app/build/reports/tests/testDebugUnitTest/index.html` y XML en `app/build/test-results/testDebugUnitTest/` |
| JaCoCo | `app/build/reports/jacoco/coberturaLogicaDebug/html/index.html` y `coberturaLogicaDebug.xml` en el directorio padre |
| Backend | `backend/usuarios-service/build/reports/tests/test/index.html` y `backend/solicitudes-service/build/reports/tests/test/index.html`, con los XML en `build/test-results/test/` de cada servicio |
| Instrumentadas | Gradle registra la ejecución ordinaria en `app/build/reports/androidTests/connected/debug/`. La ejecución definitiva por runner queda en `documentacion_eft/cierre-4b/instrumentadas-runner.txt`, material local de entrega. |

### Resultado automatizado del EFT

| Suite | Total | Aprobadas | Fallidas | Omitidas |
| --- | ---: | ---: | ---: | ---: |
| Unitarias Android | 156 | 156 | 0 | 0 |
| Backend Usuarios | 24 | 24 | 0 | 0 |
| Backend Solicitudes | 46 | 46 | 0 | 0 |
| Instrumentadas Android | 47 | 47 | 0 | 0 |
| **Total** | **273** | **273** | **0** | **0** |

La compilación debug, el APK de pruebas, los dos JAR de Spring Boot y la prueba simulada de los scripts de arranque completaron correctamente. Las integraciones de recuperación y baja lógica usaron MongoDB local aislado. Gradle registró cero casos instrumentados por un conflicto con la firma de una instalación previa en un AVD de pruebas. La ejecución completa se hizo directamente con AndroidJUnitRunner en el AVD separado `Auditoria_EFT` con Android 17, en modo de solo lectura. El runner devolvió `OK (47 tests)`.

JaCoCo mide la lógica Kotlin de la variante `debug` con las pruebas unitarias. El XML enumera **143 clases de bytecode**, incluidas clases de apoyo que genera Kotlin. El contador de clases con código contabiliza 115. El alcance comprende repositorios, ViewModels, borradores y validaciones de solicitudes, filtros remotos, estados y operaciones, fotos pendientes, recuperación, presentación de solicitudes, cálculo de atrasos y selección del almacén local. Pantallas Compose, DAOs, clientes Retrofit fuera de la selección y código Java del backend quedan fuera de esa métrica.

La cobertura definitiva alcanzó **98,63 % de líneas** (1.438 de 1.458), **96,95 % de instrucciones** (12.429 de 12.820) y **82,66 % de ramas** (796 de 963). Las tres métricas superan el umbral académico de 80 % para el alcance configurado.

## APK de entrega académica

El APK académico definitivo está en [app/releaseAcademico/app-releaseAcademico.apk](app/releaseAcademico/app-releaseAcademico.apk). Mide 37.708.757 bytes (35,96 MiB), usa `com.example.evaluacion` y lleva versión `1.0` con `versionCode` 1. La verificación confirmó firma V2, RSA de 2048 bits y código de salida 0 de `apksigner`.

`SHA-256: D70784FC9335572ACB382741BEEC7D4E98E744E1E3AAA465DD7A913549F40936`

| Variante | Red y firma |
| --- | --- |
| `debug` | Android Emulator accede al PC en `10.0.2.2:8081` y `10.0.2.2:8082`. Usa la clave de debug y pide permiso de red local en Android 17. |
| `releaseAcademico` | HTTP propio limitado a `127.0.0.1:8081` y `127.0.0.1:8082`. ADB Reverse comunica el dispositivo con los servicios del PC. El APK de entrega lleva la firma privada académica. |
| `release` | Requiere dos orígenes HTTPS configurados y accesibles desde el dispositivo. Puede usar el asistente de firma o la configuración privada de Gradle. |

Los tres DEX y las 408 entradas de recursos optimizados, incluidos manifiesto y tabla de recursos, coinciden byte a byte con los intermedios recompilados a partir del código Android de cierre. El backend se compila y ejecuta por separado.

### Preparar el computador y conectar el dispositivo

1. En el PC que ejecutará el backend, prepara el JDK 25, Android SDK Platform-Tools y la [configuración privada de Atlas](#inicio-automático-en-windows). Comprueba que la red de ese PC tiene acceso autorizado a Atlas. Desde la raíz del proyecto, ejecuta `.\gradlew.bat :prepararBackendLocal` o, desde Android Studio, usa la configuración de arranque habitual. Repite la configuración privada de Atlas en cada PC que vaya a ejecutar los servicios.
2. Inicia el AVD o conecta el teléfono por USB. En un teléfono activa **Opciones de desarrollador → Depuración USB** y acepta la autorización de ese computador. El serial debe figurar con estado `device`.
3. Instala el APK firmado en un dispositivo destinado a la evaluación con el comando `install -r` de abajo. Si ya contiene una versión con otra firma, elige otro dispositivo. Crea y comprueba los reenvíos y luego abre MobileAppDAM. Sustituye `SERIAL_DE_PRUEBA` por el identificador que mostró `adb devices`.

```powershell
$sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$adb = Join-Path $sdk 'platform-tools\adb.exe'
$dispositivo = 'SERIAL_DE_PRUEBA'
& $adb devices -l
& $adb -s $dispositivo install -r app/releaseAcademico/app-releaseAcademico.apk
& $adb -s $dispositivo reverse tcp:8081 tcp:8081
& $adb -s $dispositivo reverse tcp:8082 tcp:8082
& $adb -s $dispositivo reverse --list
```

Repite los reenvíos si reinicias el dispositivo, desconectas el USB o cambias de computador. Un segundo PC puede ejecutar un APK ya firmado siguiendo estos pasos, sin el `.jks`. Para compilar y firmar de nuevo requiere la configuración de Android Studio y acceso autorizado al almacén. Cuando termine la demostración, retira los dos reenvíos con `reverse --remove tcp:8081` y `reverse --remove tcp:8082`.

### Generar y conservar el APK firmado

El estudiante generó y firmó personalmente el APK con Android Studio. El almacén `mobileappdam-release.jks`, su respaldo y las contraseñas permanecen en una ubicación privada bajo su custodia, fuera del repositorio. El estudiante usó el alias `mobileappdam-release` y configuró 25 años de vigencia. El certificado público leído del APK es válido del 13 de diciembre de 2026 al 7 de diciembre de 2051. El procedimiento sirve como evidencia de generación y para futuras entregas autorizadas. Para esta entrega se utiliza el APK existente.

1. En Android Studio abre **Build → Generate Signed App Bundle or APK → APK → Next**. Selecciona el módulo `app` y el almacén `.jks` de release autorizado con **Choose existing**.
2. Selecciona `mobileappdam-release.jks` en la carpeta privada del equipo, usa el alias `mobileappdam-release` e introduce ambas contraseñas en el asistente. Conserva el almacén fuera de Git junto con su respaldo privado.
3. Selecciona **`releaseAcademico`** y elige una carpeta de salida privada. Si el asistente permite elegir esquemas, selecciona V2 como mínimo, compatible con el `minSdk` 24 del proyecto. Genera el APK y usa **Locate** para identificar el archivo exacto. Conserva el mismo almacén y alias para firmar actualizaciones posteriores.
4. Verifica el APK con los Build-Tools del Android SDK. Sustituye las rutas del ejemplo por las de tu equipo y ejecuta `adb install -r` en un dispositivo de prueba limpio o que ya tenga una versión firmada con la misma clave. Si hay un APK debug con el mismo identificador, elige otro dispositivo o crea un AVD de prueba. La instalación sobre una firma distinta falla. Conserva los datos del dispositivo existente.

```powershell
$apk = 'C:\ruta-privada\app-releaseAcademico.apk'
$sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk'
$buildTools = Join-Path $sdk 'build-tools\36.0.0'
& (Join-Path $buildTools 'apksigner.bat') verify --verbose --print-certs $apk
$LASTEXITCODE
& (Join-Path $buildTools 'aapt2.exe') dump badging $apk | Select-String '^package:'
Get-FileHash -LiteralPath $apk -Algorithm SHA256
& (Join-Path $sdk 'platform-tools\adb.exe') devices
& (Join-Path $sdk 'platform-tools\adb.exe') -s SERIAL_DE_PRUEBA install -r $apk
```

Confirma que `apksigner` devuelve código `0` y que el paquete es `com.example.evaluacion`, versión `1.0` (`versionCode` 1). En el mismo APK, abre la app, ingresa con una cuenta ficticia autorizada, consulta su perfil y sus solicitudes, revisa un detalle y vuelve al login. Retira ambos reenvíos o detén el backend de la demostración, abre **Demostración local sin conexión** y verifica que permite consultar y guardar datos ficticios de Room. Guarda como evidencia la versión, el SHA-256 y el resultado de la firma sin contraseñas. Acuerda con el docente el canal privado para la evidencia o entrega del `.jks` prevista en la pauta.

El asistente de Android Studio introduce los cuatro datos de firma. Como alternativa, `:app:assembleReleaseAcademico` puede usar las cuatro variables de entorno de una sesión privada.

| Propiedad | Variable de entorno | Finalidad |
| --- | --- | --- |
| `storeFile` | `MOBILEAPPDAM_RELEASE_STORE_FILE` | Ruta absoluta al almacén de release autorizado. |
| `storePassword` | `MOBILEAPPDAM_RELEASE_STORE_PASSWORD` | Contraseña del almacén. |
| `keyAlias` | `MOBILEAPPDAM_RELEASE_KEY_ALIAS` | Nombre de la entrada de firma dentro del almacén. |
| `keyPassword` | `MOBILEAPPDAM_RELEASE_KEY_PASSWORD` | Contraseña de esa entrada. |

Gradle exige las cuatro variables si se configura alguna. Con las cuatro ausentes, `:app:assembleReleaseAcademico` por consola produce un APK sin firmar para diagnóstico. Para la entrega usa el asistente o la configuración privada completa.

### Release para distribución con HTTPS

La variante `release` exige `usuariosReleaseBaseUrl` y `solicitudesReleaseBaseUrl` en el `gradle.properties` del usuario de Gradle. Cada valor es un origen HTTPS accesible desde el dispositivo, con un certificado que Android reconozca y sin rutas, credenciales, parámetros ni fragmentos. Úsala para una distribución futura con orígenes externos. [Conectividad del backend](backend/README.md#conectividad-del-apk-release)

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

`src/debug` declara el permiso de red local y la excepción HTTP para `10.0.2.2`. `src/releaseAcademico` permite HTTP solo a `127.0.0.1` y usa `adb reverse`, que mantiene la conexión en loopback y funciona sin el permiso de red local de Android 17. JSONPlaceholder conserva su cliente Retrofit independiente y HTTPS.

La creación remota usa la categoría del servicio seleccionado y el administrador puede reclasificarla en la revisión. El detalle y las respuestas de escritura incluyen historial, comentarios y metadatos de las fotos.

### Demostrar fotos y QR remotos

1. Con autorización para trabajar sobre una solicitud de demostración, abre su detalle con el Cliente titular en **Recibida**, **En revisión** o **Pendiente de información**. Pulsa **Tomar foto**, captura una imagen ficticia y pulsa **Subir foto**.
2. Desde otra sesión autorizada, abre la misma solicitud y pulsa **Ver foto** en **Evidencias fotográficas**. Cuando el Técnico asignado tenga el caso **En proceso**, puede tomar y subir otra foto desde su detalle.
3. En el detalle de una solicitud nueva o existente, pulsa **Mostrar QR**. Android genera la imagen a partir del código de seguimiento. **Compartir QR** envía un PNG y **Compartir seguimiento** abre el selector de Android con el mensaje estructurado.
4. Abre el PNG en otro dispositivo o en una pantalla frente a la webcam configurada como cámara del emulador. Desde el listado remoto, pulsa **Consultar por QR**, **Escanear código QR** y luego **Consultar solicitud**. El detalle se abre si el perfil tiene acceso. Para un código desconocido o ajeno, el lector muestra un error y permite escanear de nuevo.
5. Para comprobar el QR local, abre **Consultar solicitud local por QR** en el menú Cliente y usa el código de 8 caracteres de una solicitud de Room.

Los borradores de fotos remotas quedan separados por sesión de usuario y solicitud dentro de `filesDir/evidencias-remotas`. Si se interrumpe la subida, comprueba el estado desde el detalle. El borrador conserva su identificador y queda disponible para reintentar si el servidor todavía no lo registró.

## Datos utilizados

Todos los datos, códigos QR y evidencias utilizados durante el desarrollo y demostración son ficticios y tienen únicamente fines académicos.

## Validación funcional reportada por el estudiante

El estudiante reportó instalación y apertura del APK firmado, autenticación y navegación, conexión por ADB Reverse con ambos microservicios y acceso a Atlas. Probó registro de clientes, alta de técnicos desde administración, recuperación de contraseña, consulta y gestión de solicitudes, resumen administrativo, atrasos, captura fotográfica, persistencia de evidencias y generación y lectura de QR. También reportó la comprobación directa en Atlas de nuevos usuarios y evidencias. Las suites automatizadas de la sección de pruebas se ejecutaron por separado con datos de prueba.

## Colaboración

El historial de Git acredita aportes de ambos integrantes. Nicolás Aballais incorporó la pantalla y API externa en [`c0fc3d1`](https://github.com/NicolasAballais/MobileAppDAM/commit/c0fc3d1) y trabajó en QR en [`7d59ef3`](https://github.com/NicolasAballais/MobileAppDAM/commit/7d59ef3). Ricardo Peralta incorporó Room y MVVM en [`a449e5a`](https://github.com/NicolasAballais/MobileAppDAM/commit/a449e5a) y los microservicios con Atlas en [`769b855`](https://github.com/NicolasAballais/MobileAppDAM/commit/769b855). La evidencia verificable disponible en el proyecto es el historial de Git. La evidencia del tablero Trello queda pendiente de aporte por el equipo.

Referencias docentes consultadas en [Guía 11 de formularios y validaciones](https://github.com/vicezapata/GUIA11Formulariosvalidaciones_Modificado) y [ejemplo de API REST](https://github.com/vicezapata/apirest0111).
