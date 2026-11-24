package com.example.evaluacion.ui.post

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.evaluacion.data.model.Post
import com.example.evaluacion.data.repository.PostRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface PostUiState {
    data object Cargando : PostUiState
    data class Publicaciones(val posts: List<Post>) : PostUiState
    data object Error : PostUiState
}

class PostViewModel(private val repository: PostRepository = PostRepository()) : ViewModel() {
    private val _uiState = MutableStateFlow<PostUiState>(PostUiState.Cargando)
    val uiState = _uiState.asStateFlow()

    init {
        fetchPosts()
    }

    private fun fetchPosts() {
        viewModelScope.launch {
            try {
                _uiState.value = PostUiState.Publicaciones(repository.getPosts())
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("PostViewModel", "No se pudieron cargar las publicaciones", error)
                _uiState.value = PostUiState.Error
            }
        }
    }
}
