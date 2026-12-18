package com.example.data.firebase

import android.util.Log

enum class OperationType {
    READ, WRITE, DELETE, UPDATE
}

fun handleFirestoreError(e: Exception, operation: OperationType): String {
    Log.e("FirestoreError", "Operation $operation failed: ${e.localizedMessage}", e)
    return e.localizedMessage ?: "Firestore operation failed"
}
