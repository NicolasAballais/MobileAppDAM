package com.example.evaluacion.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AlmacenSesionCifrado(
    private val archivoSesion: AtomicFile,
    private val origen: String,
    private val alias: String = "mobileappdam_sesion"
) : AlmacenSesion {

    constructor(context: Context, origen: String) : this(
        AtomicFile(File(context.noBackupFilesDir, "sesion-backend")),
        origen
    )

    override fun leer(): SesionGuardada? {
        if (!archivoSesion.baseFile.exists()) return null

        return try {
            val bytes = archivoSesion.readFully()
            require(bytes.size > IV_BYTES)
            val cifrado = Cipher.getInstance(TRANSFORMACION)
            cifrado.init(
                Cipher.DECRYPT_MODE,
                clave(),
                GCMParameterSpec(128, bytes.copyOfRange(0, IV_BYTES))
            )
            cifrado.updateAAD(origen.encodeToByteArray())
            val partes = cifrado.doFinal(bytes.copyOfRange(IV_BYTES, bytes.size))
                .decodeToString().split(':', limit = 2)
            require(partes.size == 2 && partes[1].isNotEmpty())
            SesionGuardada(partes[1], partes[0].toLong())
        } catch (_: GeneralSecurityException) {
            descartar()
        } catch (_: IllegalArgumentException) {
            descartar()
        } catch (_: IOException) {
            descartar()
        } catch (_: ProviderException) {
            descartar()
        }
    }

    override fun guardar(sesion: SesionGuardada) {
        val cifrado = Cipher.getInstance(TRANSFORMACION)
        cifrado.init(Cipher.ENCRYPT_MODE, clave())
        cifrado.updateAAD(origen.encodeToByteArray())
        check(cifrado.iv.size == IV_BYTES)
        val contenido = "${sesion.expiraEnMillis}:${sesion.token}".encodeToByteArray()
        val bytes = cifrado.iv + cifrado.doFinal(contenido)

        val salida = archivoSesion.startWrite()
        try {
            salida.write(bytes)
            archivoSesion.finishWrite(salida)
        } catch (error: IOException) {
            archivoSesion.failWrite(salida)
            throw error
        }
    }

    override fun borrar() {
        archivoSesion.delete()
    }

    private fun descartar(): SesionGuardada? {
        borrar()
        return null
    }

    private fun clave(): SecretKey {
        val keystore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keystore.getKey(alias, null) as? SecretKey)?.let { return it }

        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
    }

    private companion object {
        const val IV_BYTES = 12
        const val TRANSFORMACION = "AES/GCM/NoPadding"
    }
}
