package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "tables",
  indices = [Index(name = "idx_tables_rest_status", value = ["restaurantId", "status"])]
)
data class TableEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long = 1L,
  val tableNumber: String = "",
  val tableName: String,
  val capacity: Int,
  val area: String = "Main Hall",
  val status: String = "Available", // Available, Occupied, Reserved
  val currentOrderId: Long? = null
)

@Entity(
  tableName = "menu_items",
  indices = [Index(name = "idx_menu_rest_cat_avail", value = ["restaurantId", "category", "isAvailable"])]
)
data class MenuItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long = 1L,
  val name: String,
  val category: String,
  val price: Double,
  val description: String,
  val imageUrl: String = "",
  val isVeg: Boolean = true,
  val isAvailable: Boolean = true,
  val isFeatured: Boolean = false,
  val expectedPrepMinutes: Int = 10, // Feature 5: prep time setting
  val sizesConfig: String = "", // Format: "Regular:0,Medium:60,Large:120"
  val addonsConfig: String = "", // Format: "Extra Cheese:60,Double Shot:70"
  val extrasConfig: String = "", // Format: "Spicy Achar:30,Garlic Dip:40"
  val enableSpiceLevel: Boolean = false,
  val enableSugarLevel: Boolean = false,
  val enableIceLevel: Boolean = false,
  val originalPrice: Double = 0.0,
  val offerBadge: String = "",
  val isCombo: Boolean = false,
  val sortOrder: Int = 0
)

@Entity(
  tableName = "qr_codes",
  indices = [
    Index(name = "idx_qr_rest_active", value = ["restaurantId", "isActive"]),
    Index(name = "idx_qr_token", value = ["qrToken"], unique = true)
  ]
)
data class QrCodeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long = 1L,
  val qrToken: String,
  val qrType: String, // "RESTAURANT_MENU" or "TABLE"
  val tableId: Long = 0L,
  val tableNumber: String = "",
  val tableName: String,
  val area: String = "",
  val targetUrl: String,
  val isActive: Boolean = true,
  val createdAtMillis: Long = System.currentTimeMillis(),
  val updatedAtMillis: Long = System.currentTimeMillis(),
  val scanCount: Int = 0,
  val lastScannedMillis: Long = 0L,
  val generationCount: Int = 1
)

@Entity(
  tableName = "qr_order_links",
  indices = [
    Index(name = "idx_qr_order_cloud_id", value = ["cloudOrderId"], unique = true),
    Index(name = "idx_qr_order_idempotency", value = ["idempotencyKey"])
  ]
)
data class QrOrderLinkEntity(
  @PrimaryKey val localOrderId: Long,
  val cloudOrderId: String,
  val restaurantToken: String,
  val idempotencyKey: String = ""
)

@Entity(
  tableName = "orders",
  indices = [
    Index(name = "idx_orders_rest_ts_status", value = ["restaurantId", "timestamp", "status"]),
    Index(name = "idx_orders_number", value = ["orderNumber"])
  ]
)
data class OrderEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long = 1L,
  val orderNumber: String,
  val orderType: String, // Dine-in, Takeaway, Delivery, Counter
  val tableName: String,
  val customerName: String,
  val itemsSummary: String,
  val totalAmount: Double,
  val discount: Double = 0.0,
  val tax: Double = 0.0,
  val status: String, // Active, KOT, Ready, Completed, Cancelled
  val paymentMethod: String = "Cash", // Cash, Card, Esewa, Fonepay, Pay at Table, Pay at Counter, Online Payment
  val timestamp: Long = System.currentTimeMillis(),
  val startTime: Long = System.currentTimeMillis(),
  val prepDurationMinutes: Int = 8, // Feature 5 tracking
  val isDelayed: Boolean = false
)

@Entity(
  tableName = "inventory",
  indices = [
    Index(name = "idx_inventory_name", value = ["itemName"]),
    Index(name = "idx_inventory_stock", value = ["currentStock", "minStock"])
  ]
)
data class InventoryItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val itemName: String,
  val category: String,
  val currentStock: Int,
  val minStock: Int,
  val unit: String, // Kg, Litre, Grams, Ml, Pieces
  val unitPrice: Double,
  val supplierName: String,
  val expiryDate: String = "2026-12-31" // Feature 4 expiry tracking
)

@Entity(
  tableName = "recipes",
  indices = [Index(name = "idx_recipes_menu_ing", value = ["menuName", "ingredientName"])]
)
data class RecipeItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val menuName: String,
  val ingredientName: String,
  val quantity: Double,
  val unit: String
)

@Entity(
  tableName = "shift_closings",
  indices = [Index(name = "idx_shifts_ts_status", value = ["timestamp", "status"])]
)
data class ShiftClosingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val openingCash: Double,
  val cashSales: Double,
  val digitalSales: Double,
  val expenses: Double,
  val expectedCash: Double,
  val actualCash: Double,
  val cashDifference: Double,
  val staffName: String,
  val status: String = "Submitted", // Submitted, Reviewed, Approved
  val timestamp: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "waste_records",
  indices = [Index(name = "idx_waste_date", value = ["date"])]
)
data class WasteRecordEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val itemName: String,
  val quantity: Double,
  val unit: String,
  val reason: String, // Expired, Spoiled, Over-prepared, Damaged, Other
  val cost: Double,
  val staffName: String,
  val date: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "transactions",
  indices = [Index(name = "idx_tx_type_date", value = ["type", "date"])]
)
data class TransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val type: String, // Income, Expense, Purchase, Sale
  val title: String,
  val amount: Double,
  val paymentMethod: String,
  val date: Long = System.currentTimeMillis()
)

@Entity(
  tableName = "customers",
  indices = [Index(name = "idx_customers_name_phone", value = ["name", "phone"])]
)
data class CustomerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val phone: String,
  val email: String,
  val address: String,
  val totalSpending: Double = 0.0,
  val visitsCount: Int = 1
)

@Entity(
  tableName = "staff",
  indices = [Index(name = "idx_staff_name_role", value = ["name", "role"])]
)
data class StaffEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val role: String, // Chef, Waiter, Cashier, Manager
  val phone: String,
  val email: String,
  val status: String = "Active", // Active, On Leave
  val salary: Double,
  val attendance: String = "Present",
  val photoUrl: String = ""
)
