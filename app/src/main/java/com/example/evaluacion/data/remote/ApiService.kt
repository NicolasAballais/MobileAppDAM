package com.example.evaluacion.data.remote

import com.example.evaluacion.data.model.Post
import retrofit2.http.GET

interface ApiService{
    @GET("/posts")
    suspend fun getPosts(): List<Post>
}