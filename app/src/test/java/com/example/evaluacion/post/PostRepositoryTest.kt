package com.example.evaluacion.post

import com.example.evaluacion.data.model.Post
import com.example.evaluacion.data.remote.ApiService
import com.example.evaluacion.data.repository.PostRepository
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class PostRepositoryTest {
    @Test
    fun devuelveLasPublicacionesRecibidasDeLaApi() = runTest {
        val api = mockk<ApiService>()
        val publicaciones = listOf(Post(1, 10, "Mantenimiento", "El portal estará en revisión."))
        coEvery { api.getPosts() } returns publicaciones

        PostRepository(api).getPosts() shouldBe publicaciones

        coVerify(exactly = 1) { api.getPosts() }
    }

    @Test
    fun propagaUnaFallaDeRed() = runTest {
        val api = mockk<ApiService>()
        val falla = IOException("Conexión simulada interrumpida")
        coEvery { api.getPosts() } throws falla

        shouldThrow<IOException> { PostRepository(api).getPosts() } shouldBe falla
    }
}
