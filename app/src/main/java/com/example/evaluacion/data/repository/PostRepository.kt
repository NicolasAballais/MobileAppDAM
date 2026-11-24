package com.example.evaluacion.data.repository

import com.example.evaluacion.data.model.Post
import com.example.evaluacion.data.remote.ApiService
import com.example.evaluacion.data.remote.RetrofitInstance

class PostRepository(private val api: ApiService = RetrofitInstance.api) {
    suspend fun getPosts(): List<Post> = api.getPosts()
}
