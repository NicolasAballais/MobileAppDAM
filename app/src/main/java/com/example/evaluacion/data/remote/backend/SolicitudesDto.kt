package com.example.evaluacion.data.remote.backend

enum class EstadoRemoto(val etiqueta: String) {
    RECIBIDA("Recibida"),
    EN_REVISION("En revisión"),
    ASIGNADA("Asignada"),
    EN_PROCESO("En proceso"),
    PENDIENTE_DE_INFORMACION("Pendiente de información"),
    RESUELTA("Resuelta"),
    CERRADA("Cerrada"),
    CANCELADA("Cancelada")
}

enum class PrioridadRemota(val etiqueta: String) {
    BAJA("Baja"), MEDIA("Media"), ALTA("Alta")
}

enum class AccionRemota {
    REVISAR, INICIAR, RESOLVER, CONFIRMAR, CERRAR, REABRIR,
    SOLICITAR_INFORMACION, RESPONDER_INFORMACION, CANCELAR
}

data class FiltrosRemotos(
    val clienteId: String? = null,
    val estado: EstadoRemoto? = null,
    val prioridad: PrioridadRemota? = null,
    val tecnicoId: String? = null
) {
    fun incluye(solicitud: SolicitudResponse): Boolean =
        (clienteId == null || clienteId == solicitud.clienteId) &&
            (estado == null || estado == solicitud.estado) &&
            (prioridad == null || prioridad == solicitud.prioridad) &&
            (tecnicoId == null || tecnicoId == solicitud.tecnicoId)
}

data class CrearSolicitudRequest(
    val servicioId: String,
    val titulo: String,
    val descripcion: String,
    val categoria: String
)

data class PrioridadRequest(val prioridad: PrioridadRemota)
data class AsignacionRequest(val tecnicoId: String)
data class TransicionRequest(
    val accion: AccionRemota,
    val comentario: String? = null,
    val categoria: String? = null
)
data class ComentarioRequest(val texto: String)

data class SolicitudResponse(
    val id: String,
    val codigo: String,
    val clienteId: String,
    val tecnicoId: String?,
    val servicioId: String,
    val titulo: String,
    val descripcion: String,
    val categoria: String,
    val estado: EstadoRemoto,
    val prioridad: PrioridadRemota,
    val fechaCreacion: String?,
    val fechaActualizacion: String?,
    val historial: List<EventoResponse>,
    val comentarios: List<ComentarioResponse>,
    val evidencias: List<EvidenciaResponse>
)

data class EventoResponse(
    val id: String,
    val actorId: String?,
    val tipo: String,
    val estadoAnterior: EstadoRemoto?,
    val estadoNuevo: EstadoRemoto?,
    val comentario: String?,
    val fecha: String
)

data class ComentarioResponse(val id: String, val autorId: String, val texto: String, val fecha: String)
data class EvidenciaResponse(val id: String, val autorId: String?, val nombre: String, val tipo: String, val fecha: String)
