package com.example.evaluacion.ui.qr

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.IOException

private val formatoCodigoRemoto = Regex("SOL-[0-9A-Fa-f]{24}")

internal fun esCodigoSeguimientoRemoto(codigo: String): Boolean = formatoCodigoRemoto.matches(codigo)

internal fun generarQrSeguimiento(codigo: String): Bitmap {
    require(esCodigoSeguimientoRemoto(codigo))
    val matriz = QRCodeWriter().encode(codigo, BarcodeFormat.QR_CODE, 384, 384)
    val pixeles = IntArray(matriz.width * matriz.height)
    for (y in 0 until matriz.height) {
        for (x in 0 until matriz.width) {
            pixeles[y * matriz.width + x] = if (matriz[x, y]) Color.BLACK else Color.WHITE
        }
    }
    return Bitmap.createBitmap(pixeles, matriz.width, matriz.height, Bitmap.Config.ARGB_8888)
}

internal fun prepararCompartirQr(context: Context, imagen: Bitmap): Intent {
    val carpeta = File(context.cacheDir, "qr-compartidos")
    if (!carpeta.isDirectory && !carpeta.mkdirs() && !carpeta.isDirectory) {
        throw IOException("No se pudo preparar la caché del QR.")
    }
    val archivo = File.createTempFile("solicitud-qr-", ".png", carpeta)
    try {
        archivo.outputStream().use {
            if (!imagen.compress(Bitmap.CompressFormat.PNG, 100, it)) {
                throw IOException("No se pudo guardar el QR en PNG.")
            }
        }
    } catch (error: IOException) {
        archivo.delete()
        throw error
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", archivo)
    return Intent(Intent.ACTION_SEND)
        .setType("image/png")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .apply { clipData = ClipData.newRawUri("Código QR", uri) }
}
