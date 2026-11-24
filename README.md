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

1. Clonar el repositorio desde GitHub.
2. Abrir el proyecto en Android Studio.
3. Esperar la sincronización de Gradle.
4. Configurar un emulador Android o conectar un dispositivo físico.
5. Ejecutar la aplicación mediante Run.
6. Autorizar los permisos de cámara y notificaciones cuando sean solicitados.

Para utilizar el lector QR en un emulador, la cámara del dispositivo virtual puede configurarse para utilizar la webcam del computador.

## Flujo principal

Inicia sesión por ID y abre la opción de solicitudes en línea de tu perfil. El Cliente también puede abrir la gestión local y consultar solicitudes locales por QR. Los tres perfiles tienen acceso a Posts.

### Demostrar el circuito remoto en el emulador

Ejecuta las escrituras de este circuito con autorización sobre los datos de demostración de Atlas.

1. Desde `backend/`, arranca `usuarios-service` y `solicitudes-service` en terminales separadas con la misma base `mobileappdam_009d`. Usa el prompt protegido y los comandos de arranque del [README del backend](backend/README.md#compilar-y-arrancar).
2. Ejecuta la variante `debug` en Android Emulator. La app conecta a `10.0.2.2:8081` para sesión, catálogo y directorio, y a `10.0.2.2:8082` para solicitudes. En Android 17, concede el permiso de red local cuando se solicite.
3. Ingresa con `demo-cliente` y su contraseña ya aprovisionada. En **Solicitudes en línea** → **Crear solicitud**, elige un servicio, ingresa título y descripción y envía. Anota el código del detalle en estado **Recibida**. Vuelve al menú y cierra sesión.
4. Ingresa con `demo-administrador`. En **Gestionar solicitudes en línea**, localiza el mismo código. Puedes usar **Filtros** para elegir cliente, estado, prioridad o técnico. Abre el detalle, pulsa **Revisar y clasificar**, confirma la categoría, cambia la prioridad y elige el técnico en **Asignar técnico**. El estado pasa a **Asignada**.
5. Cierra sesión e ingresa con `demo-tecnico`. Abre **Mis casos asignados**, localiza el código y elige **Comenzar atención**. Usa **Registrar avance** y **Proponer resolución** con sus respectivos comentarios. Comprueba el estado **Resuelta**.
6. Cierra sesión e ingresa de nuevo con `demo-cliente`. Abre el mismo código desde el listado y comprueba el historial y los comentarios. Usa **Confirmar resolución** para llegar a **Cerrada**, o **Solicitar reapertura** con un motivo para volver a **En revisión**. La reapertura libera al técnico. Para probar ambos resultados en la misma solicitud, reabre, repite la asignación y la atención, y confirma la segunda resolución.
7. Comprueba en Atlas, mediante una consulta de solo lectura, que el mismo código existe en `mobileappdam_009d.solicitudes` con su estado e historial.

El dispositivo guarda el token y su vencimiento cifrados mediante Android Keystore en un archivo excluido de copias de seguridad. Cerrar sesión borra ese archivo y solicita la revocación al servidor. Si falla la conexión, la app vuelve al login e informa que la revocación remota no se pudo confirmar.

El permiso de red local y la excepción HTTP se declaran en `src/debug` y la excepción se limita a `10.0.2.2`. Los orígenes de release se configuran con las propiedades Gradle `usuariosReleaseBaseUrl` y `solicitudesReleaseBaseUrl`, usando URLs HTTPS sin credenciales. JSONPlaceholder conserva su cliente Retrofit independiente.

En esta etapa, la creación remota usa la categoría del servicio seleccionado. El administrador puede reclasificarla en la revisión. El detalle y las respuestas de escritura incluyen el historial y los comentarios. Las evidencias fotográficas y la consulta QR siguen perteneciendo al flujo local.

## Datos utilizados

Todos los datos, códigos QR y evidencias utilizados durante el desarrollo y demostración son ficticios y tienen únicamente fines académicos.
