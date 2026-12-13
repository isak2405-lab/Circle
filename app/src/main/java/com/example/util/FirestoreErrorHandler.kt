package com.example.util

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE
}

object FirestoreErrorHandler {
    private const val TAG = "FirestoreError"

    fun buildErrorJson(
        exception: Exception,
        operationType: OperationType,
        path: String?
    ): String {
        val currentUser = try {
            Firebase.auth.currentUser
        } catch (_: Exception) {
            null
        }

        val providerArray = JSONArray()
        currentUser?.providerData?.forEach { info ->
            providerArray.put(
                JSONObject().apply {
                    put("providerId", info.providerId)
                    put("displayName", info.displayName ?: "")
                }
            )
        }

        return JSONObject().apply {
            put("error", exception.message ?: exception.javaClass.simpleName)
            put("operationType", operationType.name.lowercase())
            put("path", path ?: "")
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", currentUser?.uid ?: "")
                    put("emailVerified", currentUser?.isEmailVerified ?: false)
                    put("providerInfo", providerArray)
                }
            )
        }.toString()
    }

    fun logError(
        exception: Exception,
        operationType: OperationType,
        path: String?
    ) {
        val payload = buildErrorJson(exception, operationType, path)
        Log.e(TAG, "Firestore Error: $payload", exception)
    }

    fun handleFirestoreError(
        exception: Exception,
        operationType: OperationType,
        path: String?
    ): Nothing {
        logError(exception, operationType, path)
        throw IllegalStateException("Firestore Error: ${exception.message}", exception)
    }
}
