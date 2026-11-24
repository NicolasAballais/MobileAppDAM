package com.example.evaluacion.data.remote.backend

import com.example.evaluacion.BuildConfig
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object BackendUsuarios {
    private val retrofit: Retrofit? by lazy {
        val url = BuildConfig.USUARIOS_BASE_URL
        if (url.isEmpty()) {
            null
        } else {
            val cliente = OkHttpClient.Builder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build()
            Retrofit.Builder()
                .baseUrl(url)
                .client(cliente)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
        }
    }

    val api: UsuariosApi? by lazy { retrofit?.create(UsuariosApi::class.java) }
    val catalogo: CatalogoApi? by lazy { retrofit?.create(CatalogoApi::class.java) }
}
