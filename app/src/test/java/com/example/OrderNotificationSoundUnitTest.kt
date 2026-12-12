package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ElvoraSoundNotificationEngine
import com.example.audio.ElvoraSystemNotificationHelper
import com.example.audio.OrderNotificationFormatter
import com.example.audio.SoundSettingsState
import com.example.data.CustomerOrderEntity
import com.example.data.OrderEntity
import com.example.ui.viewmodel.NotificationAlertsSummary
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OrderNotificationSoundUnitTest {

  @Test
  fun `order notification formatter formats table number and ordered food items`() {
    val newTitle = OrderNotificationFormatter.formatNotificationTitle(
      isCompletion = false,
      tableNumber = "T-03",
      orderNumber = "QR-103"
    )
    assertTrue(newTitle.contains("ELVORA"))
    assertTrue(newTitle.contains("T-03"))
    assertTrue(newTitle.contains("QR-103"))

    val newBody = OrderNotificationFormatter.formatNotificationBody(
      isCompletion = false,
      tableNumber = "T-03",
      itemsSummary = "2x Chicken MoMo, 1x Masala Chai"
    )
    assertTrue(newBody.contains("T-03"))
    assertTrue(newBody.contains("2x Chicken MoMo"))
    assertTrue(newBody.contains("1x Masala Chai"))

    val completedTitle = OrderNotificationFormatter.formatNotificationTitle(
      isCompletion = true,
      tableNumber = "Table 7",
      orderNumber = "ORD-77"
    )
    assertTrue(completedTitle.contains("Order Ready"))
    assertTrue(completedTitle.contains("Table 7"))

    val parsed = OrderNotificationFormatter.parseItemsSummary(
      "2x Chicken MoMo [Spicy], 1x Masala Chai"
    )
    assertEquals(listOf(2 to "Chicken MoMo", 1 to "Masala Chai"), parsed)
    assertEquals(
      "2x Chicken MoMo, 1x Masala Chai",
      OrderNotificationFormatter.formatItemsForDisplay(parsed)
    )
    assertEquals("Table 5", OrderNotificationFormatter.formatTablePhrase("T-05", "Dine-in"))
    assertEquals("Takeaway Counter", OrderNotificationFormatter.formatTablePhrase("TAKEAWAY", "Takeaway"))
  }

  @Test
  fun `sound settings defaults enable chime sounds and push notifications without voice`() {
    val defaults = SoundSettingsState()
    assertTrue(defaults.soundSystemEnabled)
    assertTrue(defaults.newOrderSoundEnabled)
    assertTrue(defaults.completedOrderSoundEnabled)
    assertTrue(defaults.systemNotificationEnabled)
    assertTrue(defaults.announceCustomerScreen)
    assertEquals("Sweet Himalayan Chime", defaults.newOrderChimeStyle)
    assertEquals("Warm Completion Bell", defaults.completedOrderChimeStyle)
  }

  @Test
  fun `notification alerts summary holds table number and food summaries for qr and pos orders`() {
    val qrOrder = CustomerOrderEntity(
      id = 42L,
      orderNumber = "QR-3042",
      submissionKey = "key-42",
      restaurantId = 1L,
      sessionId = 10L,
      tableId = 3L,
      tableNumber = "T-03",
      orderType = "Dine-in",
      customerName = "Aarav",
      subtotal = 663.72,
      taxAmount = 86.28,
      grandTotal = 750.0,
      paymentMethod = "Pay at Table",
      status = "Order Placed"
    )
    val posOrder = OrderEntity(
      id = 15L,
      restaurantId = 1L,
      orderNumber = "ORD-1015",
      orderType = "Dine-in",
      tableName = "T-05 • Table 5",
      customerName = "Sita",
      itemsSummary = "2x Chicken Burger, 1x Peach Iced Tea",
      totalAmount = 890.0,
      status = "KOT",
      paymentMethod = "Cash"
    )
    val summary = NotificationAlertsSummary(
      newQrOrders = listOf(qrOrder),
      newQrOrderItemSummaries = mapOf(42L to "2x Chicken MoMo, 1x Masala Chai"),
      activePosOrders = listOf(posOrder),
      totalCount = 2
    )
    assertEquals("T-03", summary.newQrOrders.first().tableNumber)
    assertEquals("2x Chicken MoMo, 1x Masala Chai", summary.newQrOrderItemSummaries[42L])
    assertEquals("T-05 • Table 5", summary.activePosOrders.first().tableName)
    assertEquals("2x Chicken Burger, 1x Peach Iced Tea", summary.activePosOrders.first().itemsSummary)
    assertEquals(2, summary.totalCount)
  }

  @Test
  fun `sound engine and system notification helper with logo run safely without throwing`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val engine = ElvoraSoundNotificationEngine(context)
    val settings = SoundSettingsState()

    engine.playNewOrderSound(
      tableNumber = "Table 4",
      orderType = "Dine-in",
      itemsSummary = "2x Chicken MoMo, 1x Cold Coffee",
      settings = settings
    )
    engine.playOrderCompletedSound(
      tableNumber = "Table 4",
      orderType = "Dine-in",
      itemsSummary = "2x Chicken MoMo, 1x Cold Coffee",
      settings = settings
    )
    ElvoraSystemNotificationHelper.postOrderNotification(
      context = context,
      eventType = "New Order",
      tableNumber = "Table 4",
      orderNumber = "QR-4012",
      itemsSummary = "2x Chicken MoMo, 1x Cold Coffee",
      settings = settings
    )
    engine.shutdown()
  }
}
