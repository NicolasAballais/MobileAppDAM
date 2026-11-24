package com.example.evaluacion

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.IntentCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.evaluacion.ui.qr.generarQrSeguimiento
import com.example.evaluacion.ui.qr.prepararCompartirQr
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QrSeguimientoTest {
    @Test
    fun compartirQrPreparaUnPngLegibleConSoloElCodigo() {
        val codigo = "SOL-0123456789ABCDEF01234567"
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val intent = prepararCompartirQr(context, generarQrSeguimiento(codigo))
        val uri = requireNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
        try {
            assertEquals(Intent.ACTION_SEND, intent.action)
            assertEquals("image/png", intent.type)
            assertEquals("content", uri.scheme)
            assertEquals(uri, intent.clipData?.getItemAt(0)?.uri)
            assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertNull(intent.getStringExtra(Intent.EXTRA_TEXT))
            val imagen = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            assertEquals(codigo, leerQrConMlKit(requireNotNull(imagen)))
        } finally {
            context.contentResolver.delete(uri, null, null)
        }
    }
}

internal fun leerQrConMlKit(imagen: Bitmap): String {
    val opciones = BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
    val scanner = BarcodeScanning.getClient(opciones)
    try {
        val lectura = Tasks.await(scanner.process(InputImage.fromBitmap(imagen, 0)), 10, TimeUnit.SECONDS)
        return requireNotNull(lectura.single().rawValue)
    } finally {
        scanner.close()
    }
}
