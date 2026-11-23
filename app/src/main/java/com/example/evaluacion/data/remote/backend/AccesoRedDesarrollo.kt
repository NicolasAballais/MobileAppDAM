package com.example.evaluacion.data.remote.backend

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.evaluacion.BuildConfig

object AccesoRedDesarrollo {
    const val PERMISO = "android.permission.ACCESS_LOCAL_NETWORK"

    fun concedido(context: Context): Boolean =
        !BuildConfig.DEBUG || Build.VERSION.SDK_INT < 37 ||
            ContextCompat.checkSelfPermission(context, PERMISO) == PackageManager.PERMISSION_GRANTED
}
