package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "restaurant_qr_codes",
  indices = [
    Index(name = "idx_qr_rest_active", value = ["restaurantId", "isActive"]),
    Index(name = "idx_qr_tokens", value = ["restaurantToken", "tableToken"]),
    Index(name = "idx_qr_table_token", value = ["tableToken"])
  ]
)
data class RestaurantQrCodeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long,
  val tableId: Long? = null,
  val tableNumber: String, // e.g. T-01, TAKEAWAY, COUNTER
  val tableLabel: String, // e.g. Table 1, Takeaway Pickup, Counter Order
  val qrType: String = "TABLE", // TABLE, TAKEAWAY, COUNTER
  val restaurantToken: String,
  val tableToken: String,
  val qrUrl: String, // https://elvora.com/menu/<restaurantToken>/<tableToken>
  val isActive: Boolean = true,
  val scanCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "qr_designs")
data class QrDesignEntity(
  @PrimaryKey val restaurantId: Long,
  val templateName: String = "Modern", // Classic, Modern, Premium, Minimal, Cafe Style
  val restaurantDisplayName: String = "ELVORA Fine Dining & Bar",
  val showLogo: Boolean = true,
  val showTableNumber: Boolean = true,
  val showBorder: Boolean = true,
  val qrColorHex: String = "#252525",
  val backgroundColorHex: String = "#FFFFFF",
  val borderColorHex: String = "#C8102E",
  val frameStyle: String = "Rounded Card", // Rounded Card, Badge Frame, Tabletop Tent, Minimalist
  val headerText: String = "SCAN TO ORDER",
  val footerText: String = "Powered by ELVORA",
  val scanMessage: String = "Browse menu, customize dishes & order directly",
  val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "qr_ordering_settings")
data class QrOrderingSettingsEntity(
  @PrimaryKey val restaurantId: Long,
  val qrOrderingEnabled: Boolean = true,
  val selfOrderingEnabled: Boolean = true,
  val onlinePaymentEnabled: Boolean = true,
  val paymentGatewayName: String = "Fonepay / eSewa",
  val allowGuestOrdering: Boolean = true,
  val minimumOrderAmount: Double = 0.0,
  val taxRatePercent: Double = 13.0,
  val serviceChargePercent: Double = 10.0,
  val customerNotificationsEnabled: Boolean = true,
  val orderNotificationSoundEnabled: Boolean = true,
  val allowAdditionalOrders: Boolean = true,
  val showSoldOutItems: Boolean = true,
  val welcomeMessage: String = "Welcome to ELVORA! Browse our freshly prepared menu and order right from your table."
)

@Entity(
  tableName = "dining_sessions",
  indices = [
    Index(name = "idx_sessions_rest_tbl_status", value = ["restaurantId", "tableNumber", "status", "startedAt"])
  ]
)
data class DiningSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val sessionCode: String,
  val restaurantId: Long,
  val tableId: Long? = null,
  val tableNumber: String,
  val qrType: String = "TABLE",
  val qrToken: String,
  val guestName: String = "Table Guest",
  val status: String = "Active", // Active, Closed
  val totalOrdersCount: Int = 0,
  val totalAmount: Double = 0.0,
  val startedAt: Long = System.currentTimeMillis(),
  val closedAt: Long? = null
)

@Entity(
  tableName = "customer_orders",
  indices = [
    Index(name = "idx_cust_orders_rest_created", value = ["restaurantId", "createdAt"]),
    Index(name = "idx_cust_orders_session", value = ["sessionId", "createdAt"]),
    Index(name = "idx_cust_orders_pos_id", value = ["posOrderId"]),
    Index(name = "idx_cust_orders_sub_key", value = ["submissionKey"]),
    Index(name = "idx_cust_orders_tbl_status", value = ["restaurantId", "tableNumber", "status"])
  ]
)
data class CustomerOrderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val orderNumber: String,
  val submissionKey: String,
  val restaurantId: Long,
  val sessionId: Long,
  val posOrderId: Long? = null,
  val tableId: Long? = null,
  val tableNumber: String,
  val orderType: String = "Dine-in", // Dine-in, Takeaway, Counter
  val customerName: String = "Table Guest",
  val customerPhone: String = "",
  val specialInstructions: String = "",
  val subtotal: Double,
  val taxAmount: Double,
  val discountAmount: Double = 0.0,
  val serviceChargeAmount: Double = 0.0,
  val grandTotal: Double,
  val paymentMethod: String = "Pay at Table", // Pay at Table, Pay at Counter, Online Payment
  val paymentStatus: String = "Unpaid", // Unpaid, Paid
  val status: String = "Order Placed", // Order Placed, Order Accepted, Preparing, Ready, Served, Completed, Cancelled
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "customer_order_items",
  indices = [Index(name = "idx_cust_items_order_menu", value = ["customerOrderId", "menuItemId"])]
)
data class CustomerOrderItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val customerOrderId: Long,
  val menuItemId: Long,
  val itemName: String,
  val basePrice: Double,
  val customizationExtraPrice: Double,
  val unitTotalPrice: Double,
  val quantity: Int,
  val lineTotal: Double,
  val specialInstructions: String = ""
)

@Entity(
  tableName = "order_customizations",
  indices = [Index(name = "idx_order_cust_item", value = ["customerOrderItemId"])]
)
data class OrderCustomizationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val customerOrderItemId: Long,
  val optionGroup: String, // Size, Add-on, Extra, Spice Level, Sugar Level, Ice Level
  val optionName: String,
  val extraPrice: Double = 0.0
)

@Entity(
  tableName = "customer_order_status_history",
  indices = [Index(name = "idx_cust_hist_order_ts", value = ["customerOrderId", "timestamp"])]
)
data class CustomerOrderStatusHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val customerOrderId: Long,
  val status: String,
  val note: String = "",
  val updatedBy: String = "Customer",
  val timestamp: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "qr_scan_logs",
  indices = [
    Index(name = "idx_qr_scans_rest_ts", value = ["restaurantId", "scannedAt"]),
    Index(name = "idx_qr_scans_code", value = ["qrCodeId"])
  ]
)
data class QrScanLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long,
  val qrCodeId: Long,
  val tableNumber: String,
  val qrType: String,
  val scannedAt: Long = System.currentTimeMillis()
)
