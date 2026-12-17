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
  val idempotencyKey: String = "",
  val tableNumber: String = "",
  val tableName: String = "",
  val orderType: String = "Dine-in",
  val customerName: String = "",
  val customerPhone: String = "",
  val specialInstructions: String = "",
  val itemsSummary: String = "",
  val itemsLines: List<String> = emptyList(),
  val itemsDetails: List<Map<String, Any>> = emptyList(),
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
      val rawDetails = (data["itemsDetails"] as? List<*>)?.mapNotNull { entry ->
        @Suppress("UNCHECKED_CAST")
        (entry as? Map<*, *>)?.entries?.mapNotNull { (k, v) ->
          val ks = k as? String
          if (ks != null && v != null) ks to v else null
        }?.toMap()
      } ?: emptyList()
      return CloudCustomerOrder(
        id = doc.id,
        orderNumber = data["orderNumber"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        ownerUid = data["ownerUid"] as? String ?: "",
        localRestaurantId = (data["localRestaurantId"] as? Number)?.toLong() ?: 1L,
        qrId = data["qrId"] as? String ?: "DIRECT_MENU",
        idempotencyKey = data["idempotencyKey"] as? String ?: "",
        tableNumber = data["tableNumber"] as? String ?: "",
        tableName = data["tableName"] as? String ?: "",
        orderType = data["orderType"] as? String ?: "Dine-in",
        customerName = data["customerName"] as? String ?: "",
        customerPhone = data["customerPhone"] as? String ?: "",
        specialInstructions = data["specialInstructions"] as? String ?: "",
        itemsSummary = data["itemsSummary"] as? String ?: "",
        itemsLines = rawLines,
        itemsDetails = rawDetails,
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
  data class Synced(val syncedAtMillis: Long, val itemCount: Int) : CloudSyncUiState
  data class Error(val message: String) : CloudSyncUiState
}

@Keep
@IgnoreExtraProperties
data class CloudRestaurantWorkspace(
  @DocumentId val id: String = "",
  val restaurantToken: String = "",
  val ownerUid: String = "",
  val localRestaurantId: Long = 1L,
  val restaurantName: String = "",
  val restaurantType: String = "Cafe",
  val city: String = "",
  val address: String = "",
  val phone: String = "",
  val currency: String = "NPR (Rs.)",
  val currencySymbol: String = "Rs.",
  val taxRatePercent: Double = 13.0,
  val googleMapsUrl: String = "",
  val publicBaseUrl: String = "",
  val memberUids: List<String> = emptyList(),
  val memberRoles: Map<String, String> = emptyMap(),
  val menuPublished: Boolean = true,
  val tagline: String = "",
  val logoUrl: String = "",
  val active: Boolean = true,
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudRestaurantWorkspace? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      val rawUids = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
      val rawRoles = (data["memberRoles"] as? Map<*, *>)?.entries
        ?.mapNotNull { (k, v) ->
          val ks = k as? String
          val vs = v as? String
          if (ks != null && vs != null) ks to vs else null
        }?.toMap() ?: emptyMap()
      return CloudRestaurantWorkspace(
        id = doc.id,
        restaurantToken = data["restaurantToken"] as? String ?: doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        localRestaurantId = (data["localRestaurantId"] as? Number)?.toLong() ?: 1L,
        restaurantName = data["restaurantName"] as? String ?: "",
        restaurantType = data["restaurantType"] as? String ?: "Cafe",
        city = data["city"] as? String ?: "",
        address = data["address"] as? String ?: "",
        phone = data["phone"] as? String ?: "",
        currency = data["currency"] as? String ?: "NPR (Rs.)",
        currencySymbol = data["currencySymbol"] as? String ?: "Rs.",
        taxRatePercent = (data["taxRatePercent"] as? Number)?.toDouble() ?: 13.0,
        googleMapsUrl = data["googleMapsUrl"] as? String ?: "",
        publicBaseUrl = data["publicBaseUrl"] as? String ?: "",
        memberUids = rawUids,
        memberRoles = rawRoles,
        menuPublished = data["menuPublished"] as? Boolean ?: true,
        tagline = data["tagline"] as? String ?: "",
        logoUrl = data["logoUrl"] as? String ?: "",
        active = data["active"] as? Boolean ?: true,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudAuthorizedMember(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val email: String = "",
  val name: String = "",
  val role: String = "Waiter",
  val status: String = "Active",
  val claimedUid: String = "",
  val managerUids: List<String> = emptyList(),
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudAuthorizedMember? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      val rawManagers = (data["managerUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
      return CloudAuthorizedMember(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        email = data["email"] as? String ?: doc.id,
        name = data["name"] as? String ?: "",
        role = data["role"] as? String ?: "Waiter",
        status = data["status"] as? String ?: "Active",
        claimedUid = data["claimedUid"] as? String ?: "",
        managerUids = rawManagers,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudWorkspaceInvite(
  @DocumentId val id: String = "",
  val restaurantToken: String = "",
  val restaurantName: String = "",
  val ownerUid: String = "",
  val email: String = "",
  val name: String = "",
  val role: String = "Waiter",
  val status: String = "Pending",
  val claimedUid: String = "",
  val managerUids: List<String> = emptyList(),
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudWorkspaceInvite? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      val rawManagers = (data["managerUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
      return CloudWorkspaceInvite(
        id = doc.id,
        restaurantToken = data["restaurantToken"] as? String ?: "",
        restaurantName = data["restaurantName"] as? String ?: "",
        ownerUid = data["ownerUid"] as? String ?: "",
        email = data["email"] as? String ?: "",
        name = data["name"] as? String ?: "",
        role = data["role"] as? String ?: "Waiter",
        status = data["status"] as? String ?: "Pending",
        claimedUid = data["claimedUid"] as? String ?: "",
        managerUids = rawManagers,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudTableRecord(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val localTableId: Long = 0L,
  val tableNumber: String = "",
  val tableName: String = "",
  val capacity: Int = 4,
  val area: String = "Main Hall",
  val status: String = "Available",
  val currentOrderId: Long? = null,
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudTableRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudTableRecord(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        localTableId = (data["localTableId"] as? Number)?.toLong() ?: 0L,
        tableNumber = data["tableNumber"] as? String ?: "",
        tableName = data["tableName"] as? String ?: "",
        capacity = (data["capacity"] as? Number)?.toInt() ?: 4,
        area = data["area"] as? String ?: "Main Hall",
        status = data["status"] as? String ?: "Available",
        currentOrderId = (data["currentOrderId"] as? Number)?.toLong(),
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudPosOrder(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val localOrderId: Long = 0L,
  val localRestaurantId: Long = 1L,
  val orderNumber: String = "",
  val orderType: String = "Dine-in",
  val tableName: String = "",
  val customerName: String = "",
  val itemsSummary: String = "",
  val totalAmount: Double = 0.0,
  val discount: Double = 0.0,
  val tax: Double = 0.0,
  val status: String = "Active",
  val paymentMethod: String = "Cash",
  val timestampMillis: Long = 0L,
  val startTimeMillis: Long = 0L,
  val prepDurationMinutes: Int = 8,
  val delayed: Boolean = false,
  val sourceDevice: String = "ANDROID",
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudPosOrder? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudPosOrder(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        localOrderId = (data["localOrderId"] as? Number)?.toLong() ?: 0L,
        localRestaurantId = (data["localRestaurantId"] as? Number)?.toLong() ?: 1L,
        orderNumber = data["orderNumber"] as? String ?: "",
        orderType = data["orderType"] as? String ?: "Dine-in",
        tableName = data["tableName"] as? String ?: "",
        customerName = data["customerName"] as? String ?: "",
        itemsSummary = data["itemsSummary"] as? String ?: "",
        totalAmount = (data["totalAmount"] as? Number)?.toDouble() ?: 0.0,
        discount = (data["discount"] as? Number)?.toDouble() ?: 0.0,
        tax = (data["tax"] as? Number)?.toDouble() ?: 0.0,
        status = data["status"] as? String ?: "Active",
        paymentMethod = data["paymentMethod"] as? String ?: "Cash",
        timestampMillis = (data["timestampMillis"] as? Number)?.toLong() ?: 0L,
        startTimeMillis = (data["startTimeMillis"] as? Number)?.toLong() ?: 0L,
        prepDurationMinutes = (data["prepDurationMinutes"] as? Number)?.toInt() ?: 8,
        delayed = data["delayed"] as? Boolean ?: false,
        sourceDevice = data["sourceDevice"] as? String ?: "WEB",
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudInventoryRecord(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val localInventoryId: Long = 0L,
  val itemName: String = "",
  val category: String = "",
  val currentStock: Int = 0,
  val minStock: Int = 0,
  val unit: String = "",
  val unitPrice: Double = 0.0,
  val supplierName: String = "",
  val expiryDate: String = "2026-12-31",
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudInventoryRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudInventoryRecord(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        localInventoryId = (data["localInventoryId"] as? Number)?.toLong() ?: 0L,
        itemName = data["itemName"] as? String ?: "",
        category = data["category"] as? String ?: "",
        currentStock = (data["currentStock"] as? Number)?.toInt() ?: 0,
        minStock = (data["minStock"] as? Number)?.toInt() ?: 0,
        unit = data["unit"] as? String ?: "",
        unitPrice = (data["unitPrice"] as? Number)?.toDouble() ?: 0.0,
        supplierName = data["supplierName"] as? String ?: "",
        expiryDate = data["expiryDate"] as? String ?: "2026-12-31",
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudStaffRecord(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val localStaffId: Long = 0L,
  val name: String = "",
  val role: String = "Waiter",
  val phone: String = "",
  val email: String = "",
  val status: String = "Active",
  val salary: Double = 0.0,
  val attendance: String = "Present",
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudStaffRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudStaffRecord(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        localStaffId = (data["localStaffId"] as? Number)?.toLong() ?: 0L,
        name = data["name"] as? String ?: "",
        role = data["role"] as? String ?: "Waiter",
        phone = data["phone"] as? String ?: "",
        email = data["email"] as? String ?: "",
        status = data["status"] as? String ?: "Active",
        salary = (data["salary"] as? Number)?.toDouble() ?: 0.0,
        attendance = data["attendance"] as? String ?: "Present",
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudCustomerRecord(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val localCustomerId: Long = 0L,
  val name: String = "",
  val phone: String = "",
  val email: String = "",
  val address: String = "",
  val totalSpending: Double = 0.0,
  val visitsCount: Int = 1,
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudCustomerRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudCustomerRecord(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        localCustomerId = (data["localCustomerId"] as? Number)?.toLong() ?: 0L,
        name = data["name"] as? String ?: "",
        phone = data["phone"] as? String ?: "",
        email = data["email"] as? String ?: "",
        address = data["address"] as? String ?: "",
        totalSpending = (data["totalSpending"] as? Number)?.toDouble() ?: 0.0,
        visitsCount = (data["visitsCount"] as? Number)?.toInt() ?: 1,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudTransactionRecord(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val localTxId: Long = 0L,
  val type: String = "Sale",
  val title: String = "",
  val amount: Double = 0.0,
  val paymentMethod: String = "Cash",
  val dateMillis: Long = 0L,
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudTransactionRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudTransactionRecord(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        localTxId = (data["localTxId"] as? Number)?.toLong() ?: 0L,
        type = data["type"] as? String ?: "Sale",
        title = data["title"] as? String ?: "",
        amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
        paymentMethod = data["paymentMethod"] as? String ?: "Cash",
        dateMillis = (data["dateMillis"] as? Number)?.toLong() ?: 0L,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudMenuItemRecord(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val localItemId: Long = 0L,
  val name: String = "",
  val category: String = "",
  val price: Double = 0.0,
  val originalPrice: Double = 0.0,
  val offerBadge: String = "",
  val description: String = "",
  val webImageUrl: String = "",
  val veg: Boolean = true,
  val available: Boolean = true,
  val featured: Boolean = false,
  val combo: Boolean = false,
  val expectedPrepMinutes: Int = 10,
  val sortOrder: Int = 0,
  val sizesConfig: String = "",
  val addonsConfig: String = "",
  val extrasConfig: String = "",
  val enableSpiceLevel: Boolean = false,
  val enableSugarLevel: Boolean = false,
  val enableIceLevel: Boolean = false,
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudMenuItemRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudMenuItemRecord(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        localItemId = (data["localItemId"] as? Number)?.toLong() ?: 0L,
        name = data["name"] as? String ?: "",
        category = data["category"] as? String ?: "General",
        price = (data["price"] as? Number)?.toDouble() ?: 0.0,
        originalPrice = (data["originalPrice"] as? Number)?.toDouble() ?: 0.0,
        offerBadge = data["offerBadge"] as? String ?: "",
        description = data["description"] as? String ?: "",
        webImageUrl = data["webImageUrl"] as? String ?: "",
        veg = data["veg"] as? Boolean ?: true,
        available = data["available"] as? Boolean ?: true,
        featured = data["featured"] as? Boolean ?: false,
        combo = data["combo"] as? Boolean ?: false,
        expectedPrepMinutes = (data["expectedPrepMinutes"] as? Number)?.toInt() ?: 10,
        sortOrder = (data["sortOrder"] as? Number)?.toInt() ?: 0,
        sizesConfig = data["sizesConfig"] as? String ?: "",
        addonsConfig = data["addonsConfig"] as? String ?: "",
        extrasConfig = data["extrasConfig"] as? String ?: "",
        enableSpiceLevel = data["enableSpiceLevel"] as? Boolean ?: false,
        enableSugarLevel = data["enableSugarLevel"] as? Boolean ?: false,
        enableIceLevel = data["enableIceLevel"] as? Boolean ?: false,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

data class CloudMultiDeviceSyncSummary(
  val restaurantToken: String,
  val tablesSynced: Int,
  val ordersSynced: Int,
  val inventorySynced: Int,
  val staffSynced: Int,
  val customersSynced: Int,
  val transactionsSynced: Int
)

@Keep
@IgnoreExtraProperties
data class CloudQrCodeRecord(
  @DocumentId val id: String = "",
  val qrToken: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val memberUids: List<String> = emptyList(),
  val qrType: String = "TABLE",
  val localTableId: Long = 0L,
  val tableNumber: String = "",
  val tableName: String = "",
  val area: String = "",
  val targetUrl: String = "",
  val active: Boolean = true,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudQrCodeRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      val rawMembers = (data["memberUids"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
      return CloudQrCodeRecord(
        id = doc.id,
        qrToken = data["qrToken"] as? String ?: doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        memberUids = rawMembers,
        qrType = data["qrType"] as? String ?: "TABLE",
        localTableId = (data["localTableId"] as? Number)?.toLong() ?: 0L,
        tableNumber = data["tableNumber"] as? String ?: "",
        tableName = data["tableName"] as? String ?: "",
        area = data["area"] as? String ?: "",
        targetUrl = data["targetUrl"] as? String ?: "",
        active = data["active"] as? Boolean ?: true,
        createdAt = data["createdAt"] as? Timestamp,
        updatedAt = data["updatedAt"] as? Timestamp
      )
    }
  }
}

@Keep
@IgnoreExtraProperties
data class CloudQrScanRecord(
  @DocumentId val id: String = "",
  val ownerUid: String = "",
  val restaurantToken: String = "",
  val qrId: String = "",
  val tableNumber: String = "",
  val source: String = "QR_WEB",
  val scannedAt: Timestamp? = null
) {
  companion object {
    fun fromSnapshot(doc: DocumentSnapshot): CloudQrScanRecord? {
      if (!doc.exists()) return null
      val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
      return CloudQrScanRecord(
        id = doc.id,
        ownerUid = data["ownerUid"] as? String ?: "",
        restaurantToken = data["restaurantToken"] as? String ?: "",
        qrId = data["qrId"] as? String ?: "",
        tableNumber = data["tableNumber"] as? String ?: "",
        source = data["source"] as? String ?: "QR_WEB",
        scannedAt = data["scannedAt"] as? Timestamp
      )
    }
  }
}
