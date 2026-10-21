package com.example.evaluacion.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

object NotificacionHelper {

    private const val CHANNEL_ID =
        "solicitudes_channel"

    private const val CHANNEL_NAME =
        "Gestión de solicitudes"

    fun mostrarSolicitudGuardada(
        context: Context,
        esEdicion: Boolean
    ) {

        crearCanalNotificaciones(context)

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            return
        }


        val titulo =
            if (esEdicion) {
                "Solicitud actualizada"
            } else {
                "Solicitud registrada"
            }


        val mensaje =
            if (esEdicion) {
                "Los cambios fueron guardados correctamente."
            } else {
                "La solicitud fue guardada correctamente."
            }


        val notification =
            NotificationCompat.Builder(
                context,
                CHANNEL_ID
            )
                .setSmallIcon(
                    android.R.drawable.ic_dialog_info
                )
                .setContentTitle(titulo)
                .setContentText(mensaje)
                .setPriority(
                    NotificationCompat.PRIORITY_HIGH
                )
                .setAutoCancel(true)
                .build()


        NotificationManagerCompat
            .from(context)
            .notify(
                System.currentTimeMillis().toInt(),
                notification
            )
    }

    private fun crearCanalNotificaciones(
        context: Context
    ) {

        if (
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.O
        ) {

            val channel =
                NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {

                    description =
                        "Notificaciones sobre el registro " +
                                "y actualización de solicitudes"
                }


            val notificationManager =
                context.getSystemService(
                    Context.NOTIFICATION_SERVICE
                ) as NotificationManager


            notificationManager
                .createNotificationChannel(channel)
        }
    }
}