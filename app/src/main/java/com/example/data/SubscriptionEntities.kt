package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
  tableName = "subscription_plans",
  indices = [Index(name = "idx_sub_plans_name_active", value = ["planName", "isActive"])]
)
data class SubscriptionPlanEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val planName: String, // "Standard", "Standard 12M", "Advanced"
  val billingDurationMonths: Int, // 6 or 12
  val priceNpr: Double,
  val description: String,
  val featuresList: String, // comma separated features
  val isActive: Boolean = true
)

@Entity(
  tableName = "restaurant_subscriptions",
  indices = [Index(name = "idx_rest_sub_rest_id", value = ["restaurantId"])]
)
data class RestaurantSubscriptionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long,
  val planName: String, // "Free Trial", "Standard", "Standard 12M", "Advanced"
  val status: String, // "Free Trial", "Active – Standard", "Active – Advanced", "Pending Verification", "Expired", "Suspended", "Cancelled"
  val startDateMillis: Long,
  val expiryDateMillis: Long,
  val billingDurationMonths: Int = 0,
  val priceNpr: Double = 0.0,
  val autoRenew: Boolean = false
)

@Entity(
  tableName = "subscription_payments",
  indices = [
    Index(name = "idx_sub_pay_rest_sub", value = ["restaurantId", "submittedAtMillis"]),
    Index(name = "idx_sub_pay_status", value = ["status"]),
    Index(name = "idx_sub_pay_tx_ref", value = ["transactionReference"]),
    Index(name = "idx_sub_pay_hash", value = ["proofFileHashSha256"])
  ]
)
data class SubscriptionPaymentEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val restaurantId: Long,
  val restaurantName: String,
  val planName: String,
  val amountNpr: Double,
  val billingDurationMonths: Int,
  val paymentMethod: String, // "Machhapuchchhre Bank QR", "Fonepay", "eSewa", "Khalti", "Bank Transfer"
  val transactionReference: String,
  val proofImageUrl: String = "",
  val status: String, // "Pending Verification", "Verifying", "Payment Successful", "Payment Rejected", "Duplicate Transaction", "Payment Failed"
  val submittedAtMillis: Long,
  val verifiedAtMillis: Long = 0L,
  val adminNotes: String = "",
  val customerName: String = "",
  val customerEmail: String = "",
  val paymentDateTimeMillis: Long = submittedAtMillis,
  val proofFileName: String = "",
  val proofMimeType: String = "",
  val proofFileHashSha256: String = "",
  val receivingAccount: String = "",
  val bankVerificationRef: String = "",
  val bankTransactionStatus: String = "",
  val verifiedAmountNpr: Double = 0.0,
  val fraudRiskScore: Int = 0,
  val fraudFlags: String = "",
  val webhookVerified: Boolean = false,
  val verificationSource: String = "Pending",
  val requestedNewScreenshot: Boolean = false,
  val emailConfirmationStatus: String = ""
)

@Entity(
  tableName = "subscription_invoices",
  indices = [Index(name = "idx_sub_inv_rest_issued", value = ["restaurantId", "issuedAtMillis"])]
)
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

@Entity(
  tableName = "payment_audit_logs",
  indices = [
    Index(name = "idx_pay_audit_pay_ts", value = ["paymentId", "timestamp"]),
    Index(name = "idx_pay_audit_rest_ts", value = ["restaurantId", "timestamp"]),
    Index(name = "idx_pay_audit_tx_ref", value = ["transactionReference"])
  ]
)
data class PaymentAuditLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val paymentId: Long,
  val restaurantId: Long,
  val transactionReference: String,
  val action: String, // SUBMITTED, DUPLICATE_REJECTED, AMOUNT_MISMATCH, BANK_API_VERIFIED, BANK_API_FAILED, WEBHOOK_VERIFIED, ADMIN_APPROVED, ADMIN_REJECTED, SCREENSHOT_REQUESTED, SCREENSHOT_RESUBMITTED, SUBSCRIPTION_ACTIVATED
  val previousStatus: String,
  val newStatus: String,
  val actorName: String,
  val details: String,
  val timestamp: Long = System.currentTimeMillis()
)
