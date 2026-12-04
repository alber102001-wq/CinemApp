package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Exception,
    operationType: OperationType,
    path: String?,
): Nothing {
    val user = Firebase.auth.currentUser
    val providerInfo = JSONArray().apply {
        user?.providerData?.forEach { profile ->
            put(
                JSONObject().apply {
                    put("providerId", profile.providerId)
                    put("displayName", profile.displayName)
                    put("email", profile.email)
                    put("photoUrl", profile.photoUrl?.toString())
                }
            )
        }
    }
    val errInfo = JSONObject().apply {
        put("error", exception.localizedMessage ?: exception.toString())
        put("operationType", operationType.value)
        put("path", path)
        if (BuildConfig.DEBUG) {
            put(
                "authInfo",
                JSONObject().apply {
                    put("userId", user?.uid)
                    put("email", user?.email)
                    put("emailVerified", user?.isEmailVerified)
                    put("isAnonymous", user?.isAnonymous)
                    put("tenantId", user?.tenantId)
                    put("providerInfo", providerInfo)
                }
            )
        }
    }
    val json = errInfo.toString()
    if (BuildConfig.DEBUG) {
        Log.e("FirestoreError", "Firestore Error: $json", exception)
    } else {
        Log.e("FirestoreError", "Firestore Error (${operationType.value}): ${exception.javaClass.simpleName}")
    }
    throw Error("Firestore Error: $json", exception)
}

suspend fun <T> Task<T>.awaitTask(): T = suspendCancellableCoroutine { cont ->
    addOnCompleteListener { task ->
        if (task.isCanceled) {
            cont.cancel()
        } else if (task.isSuccessful) {
            @Suppress("UNCHECKED_CAST")
            cont.resume(task.result as T)
        } else {
            cont.resumeWithException(task.exception ?: RuntimeException("Firebase task failed"))
        }
    }
}
