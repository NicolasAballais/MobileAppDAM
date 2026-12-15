package com.example.evaluacion.ui.solicitudremota

import com.example.evaluacion.data.remote.backend.SolicitudResponse
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun mensajeSeguimiento(nombreApp: String, solicitud: SolicitudResponse): String = listOf(
    nombreApp,
    "Código de seguimiento: ${solicitud.codigo}",
    "Título: ${solicitud.titulo.enUnaLinea()}",
    "Categoría: ${solicitud.categoria.enUnaLinea()}",
    "Estado: ${solicitud.estado.etiqueta}",
    "Referencia de seguimiento: consulta ${solicitud.codigo} en $nombreApp con tu cuenta autorizada."
).joinToString("\n")

private fun String.enUnaLinea(): String = lineSequence().joinToString(" ") { it.trim() }.trim()

private val fechaIso = Regex("""(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.(\d{1,9}))?(Z|[+-]\d{2}:\d{2})""")

internal fun leerFechaRemota(valor: String?): Date? {
    val fecha = fechaIso.matchEntire(valor.orEmpty()) ?: return null
    val milisegundos = fecha.groupValues[2].take(3).padEnd(3, '0')
    val entrada = "${fecha.groupValues[1]}.$milisegundos${fecha.groupValues[3]}"
    val posicion = ParsePosition(0)
    return SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSXXX", Locale.ROOT).apply {
        isLenient = false
    }.parse(entrada, posicion)?.takeIf { posicion.index == entrada.length }
}

internal fun formatearUltimaActualizacion(valor: String?, zona: TimeZone = TimeZone.getDefault()): String? {
    val instante = leerFechaRemota(valor) ?: return null
    return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).apply { timeZone = zona }.format(instante)
}
