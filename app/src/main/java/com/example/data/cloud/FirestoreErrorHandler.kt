package com.example.data.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): Exception {
    if (exception is CancellationException) throw exception
    val user = Firebase.auth.currentUser
    val providerList = user?.providerData?.map { info ->
        JSONObject().apply {
            put("providerId", info.providerId)
            put("email", info.email ?: "")
            put("displayName", info.displayName ?: "")
        }
    }.orEmpty()

    val payload = JSONObject().apply {
        put("error", exception.message ?: exception.javaClass.simpleName)
        put("operationType", operationType.value)
        put("path", path ?: "")
        put("authInfo", JSONObject().apply {
            put("userId", user?.uid ?: "")
            put("email", user?.email ?: "")
            put("emailVerified", user?.isEmailVerified ?: false)
            put("providerInfo", JSONArray(providerList))
        })
    }
    Log.e("FirestoreError", payload.toString(), exception)
    return if (exception is Exception) exception else RuntimeException(exception)
}
