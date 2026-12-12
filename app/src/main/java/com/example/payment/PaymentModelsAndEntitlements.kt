package com.example.payment

import com.example.data.RestaurantSubscriptionEntity
import com.example.data.SubscriptionPlanEntity
import kotlin.math.abs

object PaymentStatuses {
  const val PENDING_VERIFICATION = "Pending Verification"
  const val VERIFYING = "Verifying"
  const val PAYMENT_SUCCESSFUL = "Payment Successful"
  const val PAYMENT_REJECTED = "Payment Rejected"
  const val DUPLICATE_TRANSACTION = "Duplicate Transaction"
  const val PAYMENT_FAILED = "Payment Failed"

  val allStatuses = listOf(
    PENDING_VERIFICATION,
    VERIFYING,
    PAYMENT_SUCCESSFUL,
    PAYMENT_REJECTED,
    DUPLICATE_TRANSACTION,
    PAYMENT_FAILED
  )

  fun isApproved(status: String): Boolean {
    return status == PAYMENT_SUCCESSFUL || status.equals("Approved", ignoreCase = true)
  }

  fun isPendingAction(status: String): Boolean {
    return status == PENDING_VERIFICATION ||
      status == VERIFYING ||
      status.equals("Pending", ignoreCase = true)
  }

  fun normalize(status: String): String = when {
    status.equals("Approved", ignoreCase = true) -> PAYMENT_SUCCESSFUL
    status.equals("Rejected", ignoreCase = true) -> PAYMENT_REJECTED
    status.equals("Pending", ignoreCase = true) -> PENDING_VERIFICATION
    status in allStatuses -> status
    else -> PENDING_VERIFICATION
  }
}

enum class ElvoraPlanTier {
  LOCKED,
  FREE_TRIAL,
  STANDARD,
  ADVANCED
}

enum class ElvoraFeature(val title: String, val requiredTier: ElvoraPlanTier) {
  POS_BILLING("POS & Quick Billing", ElvoraPlanTier.FREE_TRIAL),
  KDS("Kitchen Display System (KDS)", ElvoraPlanTier.FREE_TRIAL),
  QR_MENU_ORDERING("QR Digital Menu & Self-Ordering", ElvoraPlanTier.FREE_TRIAL),
  TABLES("Table & Floor Management", ElvoraPlanTier.FREE_TRIAL),
  INVENTORY_BASIC("Inventory & Low-Stock Alerts", ElvoraPlanTier.FREE_TRIAL),
  SHIFT_HANDOVER("Shift Handover & Cash Closing", ElvoraPlanTier.FREE_TRIAL),
  STAFF_ROLES("Staff & Role Controls", ElvoraPlanTier.FREE_TRIAL),
  CUSTOMERS("Customer Directory", ElvoraPlanTier.FREE_TRIAL),
  // Advanced-only modules (NEVER unlocked for Standard subscribers)
  ADVANCED_ANALYTICS_REPORTS("Advanced Reports & Profit Analytics", ElvoraPlanTier.ADVANCED),
  RECIPE_COSTING_AUTO_DEDUCT("Recipe Costing & Auto Stock Deduction", ElvoraPlanTier.ADVANCED),
  WASTE_EXPIRY_TRACKING("Food Waste & Expiry Analytics", ElvoraPlanTier.ADVANCED),
  ADVANCED_FINANCE_PNL("Multi-Period Finance & P&L Suite", ElvoraPlanTier.ADVANCED)
}

data class SubscriptionEntitlements(
  val tier: ElvoraPlanTier,
  val planName: String,
  val statusLabel: String,
  val isSubscriptionActive: Boolean,
  val isTrial: Boolean,
  val isStandardUnlocked: Boolean,
  val isAdvancedUnlocked: Boolean,
  val remainingDays: Long,
  val lockReason: String? = null
) {
  fun isFeatureUnlocked(feature: ElvoraFeature): Boolean {
    if (!isSubscriptionActive) return false
    return when (feature.requiredTier) {
      ElvoraPlanTier.LOCKED -> false
      ElvoraPlanTier.FREE_TRIAL -> isStandardUnlocked || isTrial || isAdvancedUnlocked
      ElvoraPlanTier.STANDARD -> isStandardUnlocked || isAdvancedUnlocked
      ElvoraPlanTier.ADVANCED -> isAdvancedUnlocked
    }
  }
}

object SubscriptionPlanCatalog {
  const val PLAN_FREE_TRIAL = "Free Trial"
  const val PLAN_STANDARD_6M = "Standard"
  const val PLAN_STANDARD_12M = "Standard 12M"
  const val PLAN_ADVANCED = "Advanced"

  const val PRICE_FREE_TRIAL_NPR = 0.0
  const val PRICE_STANDARD_6M_NPR = 6580.0
  const val PRICE_STANDARD_12M_NPR = 11999.0
  const val PRICE_ADVANCED_12M_NPR = 19999.0

  fun expectedPriceForPlan(planName: String): Double? = when {
    planName.equals(PLAN_FREE_TRIAL, ignoreCase = true) -> PRICE_FREE_TRIAL_NPR
    planName.equals(PLAN_STANDARD_6M, ignoreCase = true) -> PRICE_STANDARD_6M_NPR
    planName.equals(PLAN_STANDARD_12M, ignoreCase = true) -> PRICE_STANDARD_12M_NPR
    planName.equals(PLAN_ADVANCED, ignoreCase = true) -> PRICE_ADVANCED_12M_NPR
    else -> null
  }

  fun durationMonthsForPlan(planName: String): Int = when {
    planName.equals(PLAN_FREE_TRIAL, ignoreCase = true) -> 0
    planName.equals(PLAN_STANDARD_6M, ignoreCase = true) -> 6
    planName.equals(PLAN_STANDARD_12M, ignoreCase = true) -> 12
    planName.equals(PLAN_ADVANCED, ignoreCase = true) -> 12
    else -> 6
  }

  fun amountsMatchExactly(submittedAmount: Double, expectedAmount: Double): Boolean {
    return expectedAmount > 0.0 && abs(submittedAmount - expectedAmount) < 0.01
  }

  fun defaultSeedPlans(): List<SubscriptionPlanEntity> = listOf(
    SubscriptionPlanEntity(
      planName = PLAN_STANDARD_6M,
      billingDurationMonths = 6,
      priceNpr = PRICE_STANDARD_6M_NPR,
      description = "Essential POS, QR Digital Menu, Inventory & KDS (6 Months)",
      featuresList = "POS Billing, QR Digital Menu, Inventory Alerts, Live KDS, Tables, Staff Roles, Shift Handover",
      isActive = true
    ),
    SubscriptionPlanEntity(
      planName = PLAN_STANDARD_12M,
      billingDurationMonths = 12,
      priceNpr = PRICE_STANDARD_12M_NPR,
      description = "Complete Standard Suite for 1 Year (Save 25%)",
      featuresList = "Everything in Standard 6M, 365 Days Uninterrupted Service, Downloadable Invoices, Priority Support",
      isActive = true
    ),
    SubscriptionPlanEntity(
      planName = PLAN_ADVANCED,
      billingDurationMonths = 12,
      priceNpr = PRICE_ADVANCED_12M_NPR,
      description = "Full Advanced Hospitality Suite with P&L, Recipe Costing & Waste Analytics",
      featuresList = "Everything in Standard, Advanced Reports & Analytics, Recipe Costing & Auto Deduction, Waste & Expiry Tracker, Multi-Period Finance & P&L",
      isActive = true
    )
  )

  fun computeEntitlements(
    subscription: RestaurantSubscriptionEntity?,
    nowMillis: Long = System.currentTimeMillis()
  ): SubscriptionEntitlements {
    if (subscription == null) {
      return SubscriptionEntitlements(
        tier = ElvoraPlanTier.LOCKED,
        planName = "No Active Plan",
        statusLabel = "Pending Verification",
        isSubscriptionActive = false,
        isTrial = false,
        isStandardUnlocked = false,
        isAdvancedUnlocked = false,
        remainingDays = 0L,
        lockReason = "Select a 15-Day Free Trial or verify a paid subscription to unlock ELVORA modules."
      )
    }

    val status = subscription.status.trim()
    val isExpired = nowMillis > subscription.expiryDateMillis
    val remainingDays = ((subscription.expiryDateMillis - nowMillis) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)

    val isRevokedOrUnpaid = status.equals("Expired", ignoreCase = true) ||
      status.equals("Suspended", ignoreCase = true) ||
      status.equals("Cancelled", ignoreCase = true) ||
      status.equals("Pending Payment", ignoreCase = true) ||
      status.equals(PaymentStatuses.PENDING_VERIFICATION, ignoreCase = true) ||
      status.equals(PaymentStatuses.VERIFYING, ignoreCase = true) ||
      status.equals(PaymentStatuses.PAYMENT_REJECTED, ignoreCase = true) ||
      status.equals(PaymentStatuses.DUPLICATE_TRANSACTION, ignoreCase = true) ||
      status.equals(PaymentStatuses.PAYMENT_FAILED, ignoreCase = true)

    if (isExpired || isRevokedOrUnpaid) {
      return SubscriptionEntitlements(
        tier = ElvoraPlanTier.LOCKED,
        planName = subscription.planName,
        statusLabel = if (isExpired) "Expired" else status,
        isSubscriptionActive = false,
        isTrial = false,
        isStandardUnlocked = false,
        isAdvancedUnlocked = false,
        remainingDays = 0L,
        lockReason = if (isExpired) {
          "Your subscription has expired. Verify a renewal payment to unlock features."
        } else {
          "Subscription status is '$status'. Features stay locked until verified."
        }
      )
    }

    val isTrial = subscription.planName.contains("Trial", ignoreCase = true) ||
      status.contains("Trial", ignoreCase = true)
    val isAdvanced = subscription.planName.contains("Advanced", ignoreCase = true) &&
      (status.startsWith("Active", ignoreCase = true) || status == PaymentStatuses.PAYMENT_SUCCESSFUL)

    return when {
      isAdvanced -> SubscriptionEntitlements(
        tier = ElvoraPlanTier.ADVANCED,
        planName = subscription.planName,
        statusLabel = status,
        isSubscriptionActive = true,
        isTrial = false,
        isStandardUnlocked = true,
        isAdvancedUnlocked = true,
        remainingDays = remainingDays
      )
      isTrial -> SubscriptionEntitlements(
        tier = ElvoraPlanTier.FREE_TRIAL,
        planName = subscription.planName,
        statusLabel = status,
        isSubscriptionActive = true,
        isTrial = true,
        isStandardUnlocked = true,
        isAdvancedUnlocked = false,
        remainingDays = remainingDays
      )
      else -> SubscriptionEntitlements(
        tier = ElvoraPlanTier.STANDARD,
        planName = subscription.planName,
        statusLabel = status,
        isSubscriptionActive = true,
        isTrial = false,
        isStandardUnlocked = true,
        isAdvancedUnlocked = false,
        remainingDays = remainingDays
      )
    }
  }
}
