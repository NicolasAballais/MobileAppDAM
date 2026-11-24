package com.example.evaluacion.data.remote.backend

import com.example.evaluacion.BuildConfig
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.RequestBody
import okio.BufferedSink
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object BackendSolicitudes {
    val api: SolicitudesApi? by lazy {
        val url = BuildConfig.SOLICITUDES_BASE_URL
        if (url.isEmpty()) null else Retrofit.Builder()
            .baseUrl(url)
            .client(
                OkHttpClient.Builder()
                    .followRedirects(false)
                    .followSslRedirects(false)
                    .retryOnConnectionFailure(false)
                    .addInterceptor(EscriturasSinReenvio)
                    .callTimeout(15, TimeUnit.SECONDS)
                    .build()
            )
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(SolicitudesApi::class.java)
    }
}

internal val EscriturasSinReenvio = Interceptor { cadena ->
    val peticion = cadena.request()
    val cuerpo = peticion.body
    if (cuerpo == null || peticion.method !in listOf("POST", "PUT")) {
        cadena.proceed(peticion)
    } else {
        // OkHttp puede reenviar un 503 con Retry-After: 0 aunque desactive sus reintentos de conexión.
        val cuerpoUnico = object : RequestBody() {
            override fun contentType() = cuerpo.contentType()
            override fun contentLength() = cuerpo.contentLength()
            override fun writeTo(sink: BufferedSink) = cuerpo.writeTo(sink)
            override fun isOneShot() = true
        }
        cadena.proceed(peticion.newBuilder().method(peticion.method, cuerpoUnico).build())
    }
}
