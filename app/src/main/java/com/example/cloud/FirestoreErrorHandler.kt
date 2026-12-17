package com.example.cloud

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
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
  private const val TAG = "FirestoreSecurity"

  fun handleFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String
  ) {
    val user = FirebaseAuth.getInstance().currentUser
    val payload = JSONObject().apply {
      put("error", error.message ?: "Unknown Firestore error")
      put("operationType", operationType.name)
      put("path", path)
      put("authUserId", user?.uid ?: "unauthenticated")
      put("authEmail", user?.email ?: "")
    }
    Log.e(TAG, payload.toString(), error)
  }
}
