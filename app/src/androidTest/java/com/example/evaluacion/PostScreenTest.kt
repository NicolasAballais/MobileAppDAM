package com.example.evaluacion

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.evaluacion.data.model.Post
import com.example.evaluacion.data.remote.ApiService
import com.example.evaluacion.data.repository.PostRepository
import com.example.evaluacion.ui.post.PostScreen
import com.example.evaluacion.ui.post.PostViewModel
import com.example.evaluacion.ui.theme.EvaluacionTheme
import java.io.IOException
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PostScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun muestraTituloYContenidoDeLaPublicacion() {
        mostrarPosts { listOf(Post(1, 10, "Mantenimiento", "El portal estará en revisión.")) }

        compose.onNodeWithText("Listado de Posts").assertIsDisplayed()
        compose.onNodeWithText("Título: Mantenimiento").assertIsDisplayed()
        compose.onNodeWithText("El portal estará en revisión.").assertIsDisplayed()
    }

    @Test
    fun muestraMensajeCuandoLaListaEstaVacia() {
        mostrarPosts { emptyList() }

        compose.onNodeWithText("No hay publicaciones disponibles.").assertIsDisplayed()
    }

    @Test
    fun muestraMensajeCuandoLaApiFalla() {
        mostrarPosts { throw IOException("Sin conexión simulada") }

        compose.onNodeWithText("No se pudieron cargar las publicaciones.").assertIsDisplayed()
    }

    private fun mostrarPosts(respuesta: suspend () -> List<Post>) {
        val api = object : ApiService {
            override suspend fun getPosts(): List<Post> = respuesta()
        }
        compose.setContent {
            EvaluacionTheme {
                val posts = viewModel { PostViewModel(PostRepository(api)) }
                PostScreen(posts, onVolver = {})
            }
        }
    }
}
