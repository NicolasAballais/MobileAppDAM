package com.example.evaluacion.data.repository

import com.example.evaluacion.data.model.Post
import com.example.evaluacion.data.remote.RetrofitInstance

class PostRepository{
    suspend fun getPosts(): List<Post>{
        return RetrofitInstance.api.getPosts()
    }
}