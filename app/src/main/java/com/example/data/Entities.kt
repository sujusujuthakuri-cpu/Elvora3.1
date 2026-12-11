package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tables")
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

@Entity(tableName = "menu_items")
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
  val enableIceLevel: Boolean = false
)

@Entity(tableName = "orders")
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

@Entity(tableName = "inventory")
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

@Entity(tableName = "recipes")
data class RecipeItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val menuName: String,
  val ingredientName: String,
  val quantity: Double,
  val unit: String
)

@Entity(tableName = "shift_closings")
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

@Entity(tableName = "waste_records")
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

@Entity(tableName = "transactions")
data class TransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val type: String, // Income, Expense, Purchase, Sale
  val title: String,
  val amount: Double,
  val paymentMethod: String,
  val date: Long = System.currentTimeMillis()
)

@Entity(tableName = "customers")
data class CustomerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val name: String,
  val phone: String,
  val email: String,
  val address: String,
  val totalSpending: Double = 0.0,
  val visitsCount: Int = 1
)

@Entity(tableName = "staff")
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
