# Evaluación - Gestión móvil de solicitudes

Aplicación móvil desarrollada en Android Studio para gestionar y realizar seguimiento de solicitudes de clientes de una empresa de servicios informáticos y digitales.

El proyecto corresponde a la Evaluación Parcial 2 de la asignatura Desarrollo de Aplicaciones Móviles (DSY1105).

## Integrantes

- Nicolás Aballais
- Ricardo Peralta

## Funcionalidades implementadas

- Inicio de sesión simulado.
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

Login → Menú principal → Gestión de solicitudes → Crear/editar solicitud.

También es posible acceder desde el menú a la opción de consulta QR, escanear un código de seguimiento y abrir directamente la solicitud asociada.

## Datos utilizados

Todos los datos, códigos QR y evidencias utilizados durante el desarrollo y demostración son ficticios y tienen únicamente fines académicos.