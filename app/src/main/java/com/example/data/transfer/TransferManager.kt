package com.example.data.transfer

import com.example.data.model.TransferTask
import com.example.data.model.TransferState
import com.example.data.model.TransferType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TransferManager {
    private val _tasks = MutableStateFlow<List<TransferTask>>(emptyList())
    val tasks: StateFlow<List<TransferTask>> = _tasks.asStateFlow()

    fun enqueueTask(fileId: String, fileName: String, type: TransferType, totalBytes: Long) {
        val newTask = TransferTask(
            id = "task_${System.currentTimeMillis()}",
            fileId = fileId,
            fileName = fileName,
            transferType = type,
            state = TransferState.RUNNING,
            progress = 0.5f,
            totalBytes = totalBytes,
            bytesTransferred = totalBytes / 2
        )
        _tasks.value = _tasks.value + newTask
    }

    fun cancelTask(taskId: String) {
        _tasks.value = _tasks.value.map {
            if (it.id == taskId) it.copy(state = TransferState.CANCELLED) else it
        }
    }

    fun clearCompleted() {
        _tasks.value = _tasks.value.filter { it.state == TransferState.RUNNING || it.state == TransferState.QUEUED }
    }
}
