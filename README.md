# Evaluación - Gestión móvil de solicitudes

Aplicación móvil desarrollada en Android Studio para gestionar y realizar seguimiento de solicitudes de clientes de una empresa de servicios informáticos y digitales.

El proyecto corresponde a la Evaluación Parcial 2 de la asignatura Desarrollo de Aplicaciones Móviles (DSY1105).

## Integrantes

- Nicolás Aballais
- Ricardo Peralta

## Funcionalidades implementadas

- Inicio de sesión con el servicio de usuarios Spring Boot y perfiles Cliente, Administrador y Técnico.
- Menú principal de navegación.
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

Las solicitudes se almacenan localmente utilizando Room.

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

1. Clonar el repositorio desde GitHub.
2. Abrir el proyecto en Android Studio.
3. Esperar la sincronización de Gradle.
4. Configurar un emulador Android o conectar un dispositivo físico.
5. Ejecutar la aplicación mediante Run.
6. Autorizar los permisos de cámara y notificaciones cuando sean solicitados.

Para utilizar el lector QR en un emulador, la cámara del dispositivo virtual puede configurarse para utilizar la webcam del computador.

## Flujo principal

Login por ID → Menú del perfil. En la Etapa 3A, Cliente conserva la gestión y la consulta QR de las solicitudes locales del dispositivo. Room todavía no identifica propietarios remotos. Administrador y Técnico ven su perfil y el acceso a Posts.

### Probar los tres perfiles en el emulador

1. Confirma que `usuarios-service` está activo en el PC en `127.0.0.1:8081`. Si está detenido, prepara `MONGODB_URI` con el prompt protegido del [README del backend](backend/README.md#conexión-a-atlas) y ejecuta `.\gradlew.bat --no-daemon :usuarios-service:bootRun` desde `backend/`. Usa las contraseñas de prueba ya aprovisionadas.
2. Selecciona la variante `debug` del módulo `app` y ejecuta la app en Android Emulator. El login usa `http://10.0.2.2:8081/`. En Android 17, concede el permiso de red local cuando se solicite.
3. Ingresa con `demo-cliente`, verifica el nombre y perfil, y abre la gestión local, QR o Posts. Cierra sesión desde el menú.
4. Repite con `demo-administrador` y `demo-tecnico`. Comprueba que el rol coincide con el del servidor, que Posts sigue disponible y que las solicitudes locales se ofrecen únicamente al Cliente.
5. Para comprobar la restauración, cierra el proceso de la app y ábrela antes de que venza el token. Debe validar el perfil con el backend antes de volver al menú. Si el backend está caído, se muestra el error y se puede reintentar. Si la sesión venció o fue revocada, vuelve a ingresar.

El dispositivo guarda el token y su vencimiento cifrados mediante Android Keystore en un archivo excluido de copias de seguridad. Cerrar sesión borra ese archivo y solicita la revocación al servidor. Si falla la conexión, la app vuelve al login e informa que la revocación remota no se pudo confirmar.

El permiso de red local y la excepción HTTP se declaran en `src/debug`. La excepción se limita a `10.0.2.2`. Para configurar un origen de usuarios en release, proporciona `usuariosReleaseBaseUrl` como propiedad Gradle con una URL HTTPS sin credenciales. JSONPlaceholder conserva su cliente Retrofit independiente.

En esta etapa, Android consulta únicamente `usuarios-service`. Las solicitudes remotas de `solicitudes-service` se integrarán en la Etapa 3B.

## Datos utilizados

Todos los datos, códigos QR y evidencias utilizados durante el desarrollo y demostración son ficticios y tienen únicamente fines académicos.
