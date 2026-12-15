package com.example.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class CloudCustomerOrder(
  @DocumentId val id: String = "",
  val orderNumber: String = "",
  val restaurantToken: String = "",
  val ownerUid: String = "",
  val localRestaurantId: Long = 1L,
  val qrId: String = "DIRECT_MENU",
  val tableNumber: String = "",
  val tableName: String = "",
  val orderType: String = "Dine-in",
  val customerName: String = "",
  val customerPhone: String = "",
  val specialInstructions: String = "",
  val itemsSummary: String = "",
  val itemsLines: List<String> = emptyList(),
  val subtotal: Double = 0.0,
  val discount: Double = 0.0,
  val tax: Double = 0.0,
  val grandTotal: Double = 0.0,
  val status: String = "Pending",
  val paymentMethod: String = "Pay at Counter",
  val rejectionReason: String = "",
  val prepMinutes: Int = 0,
  val source: String = "QR_WEB",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudCustomerOrder? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      val rawLines = (data["itemsLines"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
      return CloudCustomerOrder(
        id = doc.id,
        orderNumber = data["orderNumber"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        ownerUid = data["ownerUid"] as? String ?: "",
        localRestaurantId = (data["localRestaurantId"] as? Number)?.toLong() ?: 1L,
        qrId = data["qrId"] as? String ?: "DIRECT_MENU",
        tableNumber = data["tableNumber"] as? String ?: "",
        tableName = data["tableName"] as? String ?: "",
        orderType = data["orderType"] as? String ?: "Dine-in",
        customerName = data["customerName"] as? String ?: "",
        customerPhone = data["customerPhone"] as? String ?: "",
        specialInstructions = data["specialInstructions"] as? String ?: "",
        itemsSummary = data["itemsSummary"] as? String ?: "",
        itemsLines = rawLines,
        subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
        discount = (data["discount"] as? Number)?.toDouble() ?: 0.0,
        tax = (data["tax"] as? Number)?.toDouble() ?: 0.0,
        grandTotal = (data["grandTotal"] as? Number)?.toDouble() ?: 0.0,
        status = data["status"] as? String ?: "Pending",
        paymentMethod = data["paymentMethod"] as? String ?: "Pay at Counter",
        rejectionReason = data["rejectionReason"] as? String ?: "",
        prepMinutes = (data["prepMinutes"] as? Number)?.toInt() ?: 0,
        source = data["source"] as? String ?: "QR_WEB",
        createdAt = data["createdAt"] as? Timestamp,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

sealed interface CloudSyncUiState {
  object NotSignedIn : CloudSyncUiState
  object Idle : CloudSyncUiState
  object Syncing : CloudSyncUiState
  data class Synced(val syncedAtMillis: Long, val itemCount: Int, val qrCount: Int) : CloudSyncUiState
  data class Error(val message: String) : CloudSyncUiState
}
