package com.example.evaluacion

import android.content.Context
import android.util.AtomicFile
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.evaluacion.data.auth.AlmacenSesionCifrado
import com.example.evaluacion.data.auth.SesionGuardada
import java.io.File
import java.security.KeyStore
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlmacenSesionCifradoTest {
    @Test
    fun cifraLaSesionYLaVinculaAlOrigenDelBackend() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val alias = "test_sesion_" + UUID.randomUUID()
        val archivo = AtomicFile(File(context.noBackupFilesDir, alias))
        val guardada = SesionGuardada("a".repeat(43), 1_800_000)
        val origen = "https://usuarios.example.invalid/"
        val almacen = AlmacenSesionCifrado(archivo, origen, alias)
        try {
            assertNull(almacen.leer())
            almacen.guardar(guardada)
            assertFalse(archivo.readFully().decodeToString().contains(guardada.token))
            assertEquals(guardada, AlmacenSesionCifrado(archivo, origen, alias).leer())

            val otroServidor = AlmacenSesionCifrado(archivo, "https://otro.example.invalid/", alias)
            assertNull(otroServidor.leer())
            assertNull(almacen.leer())
            almacen.guardar(guardada)
            almacen.borrar()
            assertNull(almacen.leer())
        } finally {
            almacen.borrar()
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(alias)
        }
    }
}
