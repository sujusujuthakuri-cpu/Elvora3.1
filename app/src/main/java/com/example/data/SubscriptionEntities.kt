package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subscription_plans")
data class SubscriptionPlanEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val planName: String, // "Standard", "Advanced"
  val billingDurationMonths: Int, // 6 or 12
  val priceNpr: Double,
  val description: String,
  val featuresList: String, // comma separated features
  val isActive: Boolean = true
)

@Entity(tableName = "restaurant_subscriptions")
data class RestaurantSubscriptionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long,
  val planName: String, // "Free Trial", "Standard", "Advanced"
  val status: String, // "Free Trial", "Active – Standard", "Active – Advanced", "Expired", "Pending Payment", "Suspended", "Cancelled"
  val startDateMillis: Long,
  val expiryDateMillis: Long,
  val billingDurationMonths: Int = 0,
  val priceNpr: Double = 0.0,
  val autoRenew: Boolean = false
)

@Entity(tableName = "subscription_payments")
data class SubscriptionPaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long,
  val restaurantName: String,
  val planName: String,
  val amountNpr: Double,
  val billingDurationMonths: Int,
  val paymentMethod: String, // "eSewa", "Khalti", "Fonepay", "Bank Transfer", "Manual Verification"
  val transactionReference: String,
  val proofImageUrl: String = "",
  val status: String, // "Pending", "Approved", "Rejected"
  val submittedAtMillis: Long,
  val verifiedAtMillis: Long = 0L,
  val adminNotes: String = ""
)

@Entity(tableName = "subscription_invoices")
data class SubscriptionInvoiceEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val invoiceNumber: String,
  val restaurantId: Long,
  val restaurantName: String,
  val planName: String,
  val amountNpr: Double,
  val paymentMethod: String,
  val issuedAtMillis: Long,
  val expiryDateMillis: Long
)
