package com.example.evaluacion.data.local

import android.content.Context
import java.io.File
import java.security.MessageDigest

@ConsistentCopyVisibility
internal data class AlmacenSolicitudesLocales private constructor(val nombreBase: String) {
    fun carpetaEvidencias(contexto: Context): File = File(contexto.filesDir, "evidencias/$nombreBase")

    companion object {
        val demo = AlmacenSolicitudesLocales("solicitudes_demo")

        fun cuenta(origen: String, usuarioId: String): AlmacenSolicitudesLocales {
            val huella = MessageDigest.getInstance("SHA-256")
                .digest("$origen\u0000$usuarioId".encodeToByteArray())
                .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
            return AlmacenSolicitudesLocales("solicitudes_cuenta_$huella")
        }
    }
}
