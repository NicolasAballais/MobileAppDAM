package com.example.evaluacion.ui.solicitudremota

import com.example.evaluacion.data.auth.RolUsuario
import com.example.evaluacion.data.auth.UsuarioAutenticado
import com.example.evaluacion.data.remote.backend.AccionRemota
import com.example.evaluacion.data.remote.backend.EstadoRemoto.*
import com.example.evaluacion.data.remote.backend.SolicitudResponse

enum class OperacionRemota(
    val etiqueta: String,
    val confirmacion: String,
    val accion: AccionRemota? = null,
    val requiereTexto: Boolean = false
) {
    REVISAR("Revisar y clasificar", "Solicitud en revisión.", AccionRemota.REVISAR),
    PRIORIZAR("Cambiar prioridad", "Prioridad actualizada."),
    ASIGNAR("Asignar técnico", "Técnico asignado."),
    REASIGNAR("Reasignar técnico", "Técnico reasignado."),
    PEDIR_INFORMACION(
        "Solicitar información", "Se solicitó información al cliente.", AccionRemota.SOLICITAR_INFORMACION, true
    ),
    CERRAR("Cerrar solicitud", "Solicitud cerrada.", AccionRemota.CERRAR),
    CANCELAR("Cancelar solicitud", "Solicitud cancelada.", AccionRemota.CANCELAR, true),
    BAJA_LOGICA("Dar de baja", "Solicitud dada de baja."),
    INICIAR("Comenzar atención", "Atención iniciada.", AccionRemota.INICIAR),
    COMENTAR("Registrar avance", "Avance registrado.", requiereTexto = true),
    RESOLVER("Proponer resolución", "Resolución propuesta.", AccionRemota.RESOLVER, true),
    CONFIRMAR("Confirmar resolución", "Resolución confirmada. La solicitud quedó cerrada.", AccionRemota.CONFIRMAR),
    REABRIR("Solicitar reapertura", "Solicitud reabierta y en revisión.", AccionRemota.REABRIR, true),
    RESPONDER_INFORMACION(
        "Responder al administrador", "Respuesta enviada.", AccionRemota.RESPONDER_INFORMACION, true
    )
}

fun SolicitudResponse.operacionesPara(usuario: UsuarioAutenticado): List<OperacionRemota> = buildList {
    when (usuario.rol) {
        RolUsuario.ADMINISTRADOR -> {
            val asignable = estado in setOf(EN_REVISION, ASIGNADA, EN_PROCESO)
            val vigente = asignable || estado == RECIBIDA || estado == PENDIENTE_DE_INFORMACION
            if (estado == RECIBIDA) add(OperacionRemota.REVISAR)
            if (vigente) add(OperacionRemota.PRIORIZAR)
            if (asignable) {
                add(if (tecnicoId == null) OperacionRemota.ASIGNAR else OperacionRemota.REASIGNAR)
                add(OperacionRemota.PEDIR_INFORMACION)
            }
            if (estado == RESUELTA) add(OperacionRemota.CERRAR)
            if (vigente) add(OperacionRemota.CANCELAR)
            if (estado == CANCELADA) add(OperacionRemota.BAJA_LOGICA)
        }
        RolUsuario.TECNICO -> if (tecnicoId == usuario.id) {
            if (estado == ASIGNADA) add(OperacionRemota.INICIAR)
            if (estado == EN_PROCESO) {
                add(OperacionRemota.COMENTAR)
                add(OperacionRemota.RESOLVER)
            }
        }
        RolUsuario.CLIENTE -> if (clienteId == usuario.id) {
            if (estado == RESUELTA) add(OperacionRemota.CONFIRMAR)
            if (estado == RESUELTA || estado == CERRADA) add(OperacionRemota.REABRIR)
            if (estado == PENDIENTE_DE_INFORMACION) add(OperacionRemota.RESPONDER_INFORMACION)
        }
    }
}
