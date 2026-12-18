package com.example.data.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TelegramSyncCoordinator {
    private val _uploadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())

    fun observeUploadProgress(): Flow<Map<String, Float>> = _uploadProgress.asStateFlow()

    fun updateProgress(path: String, progress: Float) {
        _uploadProgress.value = _uploadProgress.value + (path to progress)
    }
}
