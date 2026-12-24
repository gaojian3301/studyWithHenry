package com.test.app.democode.compose

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class DemoViewModel : ViewModel() {
    private val movies = MutableStateFlow<List<Movie>>(emptyList())
    val moviesState = movies.asStateFlow()
    val movies11 = mutableStateOf(emptyList<Movie>())

    val movies2 = MutableStateFlow<List<Movie>>(emptyList())
}