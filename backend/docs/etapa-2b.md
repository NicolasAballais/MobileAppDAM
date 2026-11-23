# Gestión de solicitudes · Etapa 2B

La API de solicitudes sigue en `http://127.0.0.1:8082/api/v1/solicitudes`. Envía el encabezado `Authorization: Bearer …` de la sesión emitida en 8081. El servidor obtiene de esa sesión el rol y el autor de cada evento.

## Endpoints de gestión

| Método y ruta relativa | Quién puede usarlo | JSON de entrada |
|---|---|---|
| `GET /` | Los tres perfiles con su alcance | El administrador puede combinar los parámetros `clienteId`, `estado`, `prioridad` y `tecnicoId`. |
| `GET /{id}` y `GET /por-codigo/{codigo}` | Cliente titular, técnico asignado o administrador | Sin cuerpo. |
| `POST /` | Cliente | `servicioId`, `titulo`, `descripcion`, `categoria`. |
| `PUT /{id}/asignacion` | Administrador | `{"tecnicoId":"demo-tecnico"}`. |
| `PUT /{id}/prioridad` | Administrador | `{"prioridad":"ALTA"}`. Admite `BAJA`, `MEDIA` y `ALTA`. |
| `POST /{id}/transiciones` | Según la acción | `{"accion":"REVISAR","categoria":"Soporte","comentario":"Revisión inicial"}`. `categoria` es opcional y se admite durante `REVISAR`. |
| `POST /{id}/comentarios` | Técnico asignado durante `EN_PROCESO` | `{"texto":"Diagnóstico completado"}`. |
| `GET /{id}/historial` y `GET /{id}/comentarios` | Cliente titular, técnico asignado o administrador | Sin cuerpo. |

Las mutaciones de gestión devuelven `200` y la solicitud actualizada. El alta devuelve `201`. Los antiguos `PATCH` y `DELETE /{id}` siguen devolviendo `403` con sesión.

El administrador puede cambiar la prioridad en `RECIBIDA`, `EN_REVISION`, `ASIGNADA`, `EN_PROCESO` y `PENDIENTE_DE_INFORMACION`. Reenviar la misma prioridad conserva el documento y su historial. La asignación exige que el ID exista en `usuarios` con rol `TECNICO`. Reasignar desde `ASIGNADA` o `EN_PROCESO` deja el caso en `ASIGNADA` para que el nuevo técnico lo inicie. Enviar el mismo técnico nuevamente devuelve `409`.

## Transiciones y trazabilidad

| Operación | Perfil | Estado de origen | Estado resultante |
|---|---|---|---|
| Alta | Cliente | — | `RECIBIDA` |
| `REVISAR` | Administrador | `RECIBIDA` | `EN_REVISION` |
| Asignar o reasignar | Administrador | `EN_REVISION`, `ASIGNADA`, `EN_PROCESO` | `ASIGNADA` |
| `INICIAR` | Técnico asignado | `ASIGNADA` | `EN_PROCESO` |
| Registrar avance | Técnico asignado | `EN_PROCESO` | `EN_PROCESO` |
| `RESOLVER` | Técnico asignado | `EN_PROCESO` | `RESUELTA` |
| `CONFIRMAR` | Cliente titular | `RESUELTA` | `CERRADA` |
| `CERRAR` | Administrador | `RESUELTA` | `CERRADA` |
| `REABRIR` | Cliente titular | `RESUELTA`, `CERRADA` | `EN_REVISION` |
| `SOLICITAR_INFORMACION` | Administrador | `EN_REVISION`, `ASIGNADA`, `EN_PROCESO` | `PENDIENTE_DE_INFORMACION` |
| `RESPONDER_INFORMACION` | Cliente titular | `PENDIENTE_DE_INFORMACION` | Estado registrado antes de pedir información |
| `CANCELAR` | Administrador | `RECIBIDA`, `EN_REVISION`, `ASIGNADA`, `EN_PROCESO`, `PENDIENTE_DE_INFORMACION` | `CANCELADA` |

`RESOLVER`, `REABRIR`, `SOLICITAR_INFORMACION`, `RESPONDER_INFORMACION` y `CANCELAR` requieren `comentario` no vacío. Reabrir conserva el historial de resolución y libera al técnico anterior. Cancelar conserva el documento y su historial. El técnico mantiene su asignación durante una pausa por información.

Cada modificación se guarda junto con su evento en el mismo documento de MongoDB. Los avances y la respuesta de información agregan un comentario con su autor. El historial incluye los estados anterior y nuevo, el actor autenticado y la fecha. La versión del documento evita que dos escrituras simultáneas se sobrescriban.

| HTTP | Cuándo aparece |
|---|---|
| `400` | Entrada inválida, técnico inexistente o con otro rol, o comentario obligatorio ausente. |
| `401` | Sesión ausente, inválida, expirada o revocada. |
| `403` | Operación fuera del perfil. |
| `404` | Solicitud inexistente, dada de baja o fuera del alcance de lectura. |
| `409` | Estado incompatible, asignación al mismo técnico o modificación concurrente. |

## Verificación manual con PowerShell

Ejecuta este bloque únicamente cuando autorices cambios en una de las solicitudes ficticias existentes. Usa una que pertenezca a `demo-cliente`, esté en `RECIBIDA` y carezca de técnico. Si ninguna cumple las condiciones, detén la prueba y reúne una solicitud de prueba válida. Cada escritura del bloque se limita al ID que confirmas.

Arranca ambos servicios según el [README](../README.md#compilar-y-arrancar) en terminales separadas. En la terminal de pruebas usa `Leer-Secreto`, `Abrir-Sesion`, `$cliente`, `$admin`, `$tecnico` y `$solicitudesApi` de la [guía de sesión](../README.md#verificar-los-tres-perfiles-desde-powershell), hasta el bloque que muestra los perfiles. El alta del ejemplo de la Etapa 2A queda fuera de este recorrido sobre una solicitud existente.

```powershell
$codigoPrueba = (Read-Host 'Código de la solicitud ficticia existente').Trim()
if ([string]::IsNullOrWhiteSpace($codigoPrueba)) { throw 'Falta el código.' }
$detalle = Invoke-RestMethod "$solicitudesApi/por-codigo/$([uri]::EscapeDataString($codigoPrueba))" -Headers $admin -ErrorAction Stop
$detalle | Select-Object id,codigo,titulo,clienteId,tecnicoId,estado
if ($detalle.clienteId -ne 'demo-cliente' -or $detalle.estado -ne 'RECIBIDA' -or $detalle.tecnicoId) {
    throw 'La solicitud no cumple las condiciones de esta prueba.'
}
if ((Read-Host 'Escribe el ID mostrado para autorizar los cambios en esta solicitud ficticia') -cne $detalle.id) {
    throw 'Prueba cancelada.'
}
$rutaPrueba = "$solicitudesApi/$($detalle.id)"

function Enviar-Gestion([string] $Ruta, [string] $Metodo, [hashtable] $Cabecera, [hashtable] $Cuerpo) {
    Invoke-RestMethod -Uri $Ruta -Method $Metodo -Headers $Cabecera -ErrorAction Stop `
        -ContentType 'application/json; charset=utf-8' -Body ($Cuerpo | ConvertTo-Json -Compress)
}

$resultado = Enviar-Gestion "$rutaPrueba/transiciones" Post $admin @{ accion = 'REVISAR'; categoria = $detalle.categoria }
$resultado = Enviar-Gestion "$rutaPrueba/prioridad" Put $admin @{ prioridad = 'ALTA' }
$resultado = Enviar-Gestion "$rutaPrueba/asignacion" Put $admin @{ tecnicoId = 'demo-tecnico' }
Invoke-RestMethod $rutaPrueba -Headers $tecnico -ErrorAction Stop | Select-Object codigo,estado,tecnicoId
$resultado = Enviar-Gestion "$rutaPrueba/transiciones" Post $tecnico @{ accion = 'INICIAR' }
$resultado = Enviar-Gestion "$rutaPrueba/comentarios" Post $tecnico @{ texto = 'Diagnóstico de la demostración completado.' }
$resultado = Enviar-Gestion "$rutaPrueba/transiciones" Post $tecnico @{ accion = 'RESOLVER'; comentario = 'Resolución de demostración propuesta.' }
$resultado = Enviar-Gestion "$rutaPrueba/transiciones" Post $cliente @{ accion = 'REABRIR'; comentario = 'Reapertura de demostración.' }
$resultado | Select-Object codigo,estado,tecnicoId

# La reapertura quedó en revisión. Reasigna y completa el segundo ciclo.
$resultado = Enviar-Gestion "$rutaPrueba/asignacion" Put $admin @{ tecnicoId = 'demo-tecnico' }
$resultado = Enviar-Gestion "$rutaPrueba/transiciones" Post $tecnico @{ accion = 'INICIAR' }
$resultado = Enviar-Gestion "$rutaPrueba/transiciones" Post $tecnico @{ accion = 'RESOLVER'; comentario = 'Segunda resolución de demostración.' }
$resultado = Enviar-Gestion "$rutaPrueba/transiciones" Post $cliente @{ accion = 'CONFIRMAR' }
$resultado | Select-Object codigo,estado,tecnicoId
Invoke-RestMethod "$rutaPrueba/historial" -Headers $cliente -ErrorAction Stop |
    Select-Object tipo,actorId,estadoAnterior,estadoNuevo,fecha
Invoke-RestMethod "$rutaPrueba/comentarios" -Headers $cliente -ErrorAction Stop |
    Select-Object autorId,texto,fecha
```

El primer resultado es `EN_REVISION` sin técnico y el final es `CERRADA`. El historial debe incluir las dos resoluciones y conservar los eventos previos de esa solicitud. Comprueba en Atlas, mediante una consulta de solo lectura, el mismo ID en `mobileappdam_009d.solicitudes`, su estado y su historial. Cierra las tres sesiones con el bloque de revocación del README.

## Siguiente integración con Android

- Mantener Retrofit para el backend separado de JSONPlaceholder. Usar 8081 para sesión y 8082 para solicitudes, con el encabezado Bearer limitado a estos servicios.
- Crear DTO Kotlin para `asignacion`, `prioridad`, `transiciones` y `comentarios`. Enviar la acción como `String` o enum serializado por nombre, y consumir la solicitud actualizada que devuelven los cambios.
- Canalizar los cambios por el repositorio remoto y el ViewModel. Recargar detalle ante `409`, volver a login ante `401` y mostrar `403` o `404` como respuesta del servidor.
- Probar primero el circuito en el emulador mediante `10.0.2.2` y permitir HTTP únicamente en la configuración de desarrollo que se acuerde. La migración de Room y la transferencia remota de fotografías se harán por separado.
