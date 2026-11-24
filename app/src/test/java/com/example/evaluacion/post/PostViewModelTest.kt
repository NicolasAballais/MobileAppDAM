package com.example.evaluacion.post

import android.util.Log
import com.example.evaluacion.data.model.Post
import com.example.evaluacion.data.remote.ApiService
import com.example.evaluacion.data.repository.PostRepository
import com.example.evaluacion.ui.post.PostUiState
import com.example.evaluacion.ui.post.PostViewModel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class PostViewModelTest : FunSpec({
    test("mantiene Cargando hasta recibir las publicaciones y luego las expone") {
        conDispatcherDePrueba {
            val api = mockk<ApiService>()
            val respuesta = CompletableDeferred<List<Post>>()
            coEvery { api.getPosts() } coAnswers { respuesta.await() }
            val viewModel = PostViewModel(PostRepository(api))

            runCurrent()
            viewModel.uiState.value shouldBe PostUiState.Cargando

            val publicaciones = listOf(Post(1, 10, "Mantenimiento", "El portal estará en revisión."))
            respuesta.complete(publicaciones)
            advanceUntilIdle()

            viewModel.uiState.value shouldBe PostUiState.Publicaciones(publicaciones)
        }
    }

    test("publica Error cuando la API falla") {
        conDispatcherDePrueba {
            val api = mockk<ApiService>()
            coEvery { api.getPosts() } throws IOException("Sin conexión simulada")
            mockkStatic(Log::class)
            try {
                every { Log.w(any<String>(), any<String>(), any<Throwable>()) } returns 0
                val viewModel = PostViewModel(PostRepository(api))

                advanceUntilIdle()

                viewModel.uiState.value shouldBe PostUiState.Error
            } finally {
                unmockkStatic(Log::class)
            }
        }
    }

    test("cancelar la consulta no publica un error de red") {
        conDispatcherDePrueba {
            val api = mockk<ApiService>()
            coEvery { api.getPosts() } throws CancellationException("Consulta cancelada")
            val viewModel = PostViewModel(PostRepository(api))

            advanceUntilIdle()

            viewModel.uiState.value shouldBe PostUiState.Cargando
            coVerify(exactly = 1) { api.getPosts() }
        }
    }
})

@OptIn(ExperimentalCoroutinesApi::class)
private fun conDispatcherDePrueba(caso: suspend TestScope.() -> Unit) = runTest {
    Dispatchers.setMain(StandardTestDispatcher(testScheduler))
    try {
        caso()
    } finally {
        Dispatchers.resetMain()
    }
}
