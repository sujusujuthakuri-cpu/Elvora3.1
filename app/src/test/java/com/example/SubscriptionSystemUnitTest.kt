package com.example

import com.example.data.RestaurantSubscriptionEntity
import com.example.data.SubscriptionPaymentEntity
import com.example.data.SubscriptionPlanEntity
import org.junit.Assert.*
import org.junit.Test

class SubscriptionSystemUnitTest {

  @Test
  fun `verify official ALVORAZ standard subscription pricing`() {
    val standard6M = SubscriptionPlanEntity(
      planName = "Standard",
      billingDurationMonths = 6,
      priceNpr = 6580.0,
      description = "6 Months Validity",
      featuresList = "POS, KDS, QR Menu"
    )

    val standard12M = SubscriptionPlanEntity(
      planName = "Standard 12M",
      billingDurationMonths = 12,
      priceNpr = 11999.0,
      description = "12 Months Validity (1 Year)",
      featuresList = "POS, KDS, QR Menu, Inventory"
    )

    assertEquals("Standard", standard6M.planName)
    assertEquals(6, standard6M.billingDurationMonths)
    assertEquals(6580.0, standard6M.priceNpr, 0.01)

    assertEquals("Standard 12M", standard12M.planName)
    assertEquals(12, standard12M.billingDurationMonths)
    assertEquals(11999.0, standard12M.priceNpr, 0.01)
  }

  @Test
  fun `verify 15 day free trial countdown calculation`() {
    val now = 1700000000000L
    val fifteenDaysMillis = 15L * 24L * 60L * 60L * 1000L
    val expiryMillis = now + fifteenDaysMillis

    val trialSub = RestaurantSubscriptionEntity(
      restaurantId = 1L,
      planName = "Free Trial",
      status = "Free Trial",
      startDateMillis = now,
      expiryDateMillis = expiryMillis,
      billingDurationMonths = 0,
      priceNpr = 0.0
    )

    val remainingDaysAtStart = ((trialSub.expiryDateMillis - now) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
    assertEquals(15L, remainingDaysAtStart)

    // After 5 days
    val fiveDaysLater = now + (5L * 24L * 60L * 60L * 1000L)
    val remainingDaysAfter5Days = ((trialSub.expiryDateMillis - fiveDaysLater) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
    assertEquals(10L, remainingDaysAfter5Days)

    // After 16 days (expired)
    val sixteenDaysLater = now + (16L * 24L * 60L * 60L * 1000L)
    val isExpired = sixteenDaysLater > trialSub.expiryDateMillis
    assertTrue(isExpired)
  }

  @Test
  fun `verify promotional trial extensions add correct days`() {
    val now = 1700000000000L
    val currentExpiry = now + (3L * 24L * 60L * 60L * 1000L) // 3 days remaining

    fun extend(expiry: Long, addDays: Int): Long {
      val baseTime = maxOf(now, expiry)
      return baseTime + (addDays.toLong() * 24L * 60L * 60L * 1000L)
    }

    val extended7 = extend(currentExpiry, 7)
    val remainingDays7 = ((extended7 - now) / (1000L * 60L * 60L * 24L))
    assertEquals(10L, remainingDays7)

    val extended15 = extend(currentExpiry, 15)
    val remainingDays15 = ((extended15 - now) / (1000L * 60L * 60L * 24L))
    assertEquals(18L, remainingDays15)

    val extended30 = extend(currentExpiry, 30)
    val remainingDays30 = ((extended30 - now) / (1000L * 60L * 60L * 24L))
    assertEquals(33L, remainingDays30)
  }

  @Test
  fun `verify payment approval extends from future expiry`() {
    val now = 1700000000000L
    val currentExpiry = now + (10L * 24L * 60L * 60L * 1000L) // 10 days remaining on trial

    val payment = SubscriptionPaymentEntity(
      restaurantId = 1L,
      restaurantName = "ALVORAZ Bistro",
      planName = "Standard",
      amountNpr = 6580.0,
      billingDurationMonths = 6,
      paymentMethod = "eSewa",
      transactionReference = "ESW-887192-NP",
      status = "Approved",
      submittedAtMillis = now,
      verifiedAtMillis = now
    )

    val baseTime = maxOf(now, currentExpiry)
    val durationDays = payment.billingDurationMonths * 30L
    val newExpiry = baseTime + (durationDays * 24L * 60L * 60L * 1000L)

    val totalDays = (newExpiry - now) / (1000L * 60L * 60L * 24L)
    assertEquals(190L, totalDays) // 10 days remaining + 180 days (6 months)
  }
}
