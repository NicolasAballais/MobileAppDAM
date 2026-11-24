package com.example.evaluacion.ui.solicitudremota

import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.UUID

data class FotoPendiente(val id: String, val archivo: File)

internal class BorradoresFotosRemotas(private val raiz: File, private val usuarioId: String) {
    fun recuperar(solicitudId: String): FotoPendiente? =
        carpeta(solicitudId).listFiles()?.firstOrNull {
            it.isFile && it.extension == "jpg" && ID.matches(it.nameWithoutExtension) && it.length() > 0
        }?.let { FotoPendiente(it.nameWithoutExtension, it) }

    fun preparar(solicitudId: String): FotoPendiente {
        val carpeta = carpeta(solicitudId)
        if (!carpeta.isDirectory && !carpeta.mkdirs()) throw IOException("No se pudo preparar la carpeta de fotos.")
        val id = UUID.randomUUID().toString()
        val archivo = File(carpeta, "$id.jpg")
        if (!archivo.createNewFile()) throw IOException("No se pudo preparar el archivo de la foto.")
        return FotoPendiente(id, archivo)
    }

    private fun carpeta(solicitudId: String) =
        File(File(raiz, huella(usuarioId)), huella(solicitudId))

    private fun huella(texto: String): String = MessageDigest.getInstance("SHA-256")
        .digest(texto.encodeToByteArray()).joinToString("") { "%02x".format(it) }

    private companion object {
        val ID = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
    }
}
