package com.example

import com.example.data.*
import com.example.qr.QrCodeGenerator
import org.junit.Assert.*
import org.junit.Test

class QrMenuDomainUnitTest {

  @Test
  fun `qr matrix encoding and svg export generate valid scannable vector output`() {
    val qr = RestaurantQrCodeEntity(
      id = 1L,
      restaurantId = 1L,
      tableId = 1L,
      tableNumber = "T-01",
      tableLabel = "Table 1",
      qrType = "TABLE",
      restaurantToken = "elvora-ktm-01",
      tableToken = "tbl-t-01-k8m2",
      qrUrl = "https://elvora.com/menu/elvora-ktm-01/tbl-t-01-k8m2"
    )
    val design = QrDesignTemplates.applyTemplate(
      DemoDataProvider.demoQrDesign(1L, "ELVORA Fine Dining & Bar"),
      "Cafe Style"
    )

    val matrix = QrCodeGenerator.encodeMatrix(qr.qrUrl, 0)
    assertTrue("QR matrix width must be >= 21", matrix.width >= 21)
    assertEquals(matrix.width, matrix.height)

    val svg = QrCodeGenerator.generateQrSvgString(qr, design)
    assertTrue(svg.contains("<svg"))
    assertTrue(svg.contains("COFFEE &amp; BITES"))
    assertTrue(svg.contains("T-01 - Table 1"))
    assertTrue(svg.contains("#4A2C2A"))
  }

  @Test
  fun `menu customization parser and cart line calculation compute exact totals`() {
    val momo = DemoDataProvider.demoMenuItems().first { it.name.contains("Chicken MoMo") }
    val sizes = MenuCustomizationParser.parseOptionPairs(momo.sizesConfig)
    val addons = MenuCustomizationParser.parseOptionPairs(momo.addonsConfig)
    val extras = MenuCustomizationParser.parseOptionPairs(momo.extrasConfig)

    assertEquals(2, sizes.size)
    assertEquals(2, addons.size)
    assertEquals(2, extras.size)

    val jumbo = sizes.first { it.name.contains("Jumbo") } // +110
    val jhol = addons.first { it.name.contains("Jhol") } // +50
    val achar = extras.first { it.name.contains("Achar") } // +30

    val line = CustomerCartLine(
      menuItem = momo,
      quantity = 2,
      selectedSize = jumbo,
      selectedAddons = listOf(jhol),
      selectedExtras = listOf(achar),
      spiceLevel = "Spicy",
      specialInstructions = "Less oil"
    )

    assertEquals(190.0, line.customizationExtraPerUnit, 0.01)
    assertEquals(470.0, line.unitTotalPrice, 0.01)
    assertEquals(940.0, line.lineTotal, 0.01)
    assertTrue(line.summaryText().contains("2x Chicken MoMo (Steam)"))
    assertTrue(line.summaryText().contains("Spicy"))
    assertEquals(4, line.allCustomizations().size)
  }

  @Test
  fun `multi tenant demo data isolates restaurants and maps statuses accurately`() {
    val allItems = DemoDataProvider.demoMenuItems()
    val r1Items = allItems.filter { it.restaurantId == 1L }
    val r2Items = allItems.filter { it.restaurantId == 2L }

    assertTrue(r1Items.isNotEmpty())
    assertTrue(r2Items.isNotEmpty())
    assertTrue(r1Items.none { it.name.contains("Pokhara") })
    assertTrue(r2Items.all { it.restaurantId == 2L })

    assertEquals("Active", CustomerOrderStatuses.toPosStatus("Order Placed"))
    assertEquals("KOT", CustomerOrderStatuses.toPosStatus("Preparing"))
    assertEquals("Ready", CustomerOrderStatuses.toPosStatus("Ready"))
    assertEquals("Completed", CustomerOrderStatuses.toPosStatus("Completed"))
    assertEquals("Cancelled", CustomerOrderStatuses.toPosStatus("Cancelled"))

    assertEquals("Preparing", CustomerOrderStatuses.fromPosStatus("KOT", "Order Accepted"))
    assertEquals("Ready", CustomerOrderStatuses.fromPosStatus("Ready", "Preparing"))
    assertEquals("Completed", CustomerOrderStatuses.fromPosStatus("Completed", "Ready"))
  }

  @Test
  fun `all 5 qr design templates apply distinct styling`() {
    val base = DemoDataProvider.demoQrDesign(1L, "ELVORA")
    val templates = listOf("Classic", "Modern", "Premium", "Minimal", "Cafe Style")
    val applied = templates.map { QrDesignTemplates.applyTemplate(base, it) }

    assertEquals(5, applied.map { it.templateName }.distinct().size)
    assertFalse(applied.first { it.templateName == "Minimal" }.showBorder)
    assertEquals("#18181B", applied.first { it.templateName == "Premium" }.backgroundColorHex)
  }

  @Test
  fun `qr decoder reads real encoded elvora table menu qr pixels accurately`() {
    val expectedUrl = "https://elvora.com/menu/elvora-ktm-01/tbl-t-01-k8m2"
    val matrix = QrCodeGenerator.encodeMatrix(expectedUrl, 240)
    val width = matrix.width
    val height = matrix.height
    val pixels = IntArray(width * height) { idx ->
      val x = idx % width
      val y = idx / width
      if (matrix.get(x, y)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }

    val decoded = com.example.qr.QrCodeDecoder.decodeFromRgbPixels(pixels, width, height)
    assertEquals(expectedUrl, decoded)
  }

  @Test
  fun `table notification formatter and sound settings state manage table chimes and alerts`() {
    val parsed = com.example.audio.ProfessionalVoiceAnnouncementFormatter.parseItemsSummary(
      "2x Chicken Burger [Size: Large], 1x Cold Coffee"
    )
    assertEquals(listOf(2 to "Chicken Burger", 1 to "Cold Coffee"), parsed)

    val tablePhrase = com.example.audio.ProfessionalVoiceAnnouncementFormatter.formatTablePhrase("T-05", "Dine-in")
    assertEquals("Table 5", tablePhrase)

    val takeawayPhrase = com.example.audio.ProfessionalVoiceAnnouncementFormatter.formatTablePhrase("TAKEAWAY", "Takeaway")
    assertEquals("Takeaway Counter", takeawayPhrase)

    val defaults = com.example.audio.SoundSettingsState()
    assertTrue(defaults.soundSystemEnabled)
    assertTrue(defaults.newOrderSoundEnabled)
    assertTrue(defaults.completedOrderSoundEnabled)
    assertTrue("Customer-facing notification chimes enabled by default", defaults.announceCustomerScreen)
    assertEquals("Sweet Himalayan Chime", defaults.newOrderChimeStyle)
    assertEquals("Warm Completion Bell", defaults.completedOrderChimeStyle)

    val notif = com.example.audio.ActiveOrderNotification(
      eventType = "New Order",
      tableNumber = "Table 5",
      orderNumber = "QR-2045",
      summary = "2x Chicken Burger, 1x Cold Coffee"
    )
    assertEquals("Table 5", notif.tableNumber)
    assertEquals("New Order", notif.eventType)
    assertEquals("QR-2045", notif.orderNumber)
  }

  @Test
  fun `local mobile scan server prioritizes wifi ip builds scannable url and parses routes`() {
    val info = com.example.server.QrServerUrlHelper.detectBestLanIp(
      listOf(
        com.example.server.NetworkInterfaceCandidate("lo", "127.0.0.1", true, true, false),
        com.example.server.NetworkInterfaceCandidate("rmnet_data0", "10.120.4.8", true, false, true),
        com.example.server.NetworkInterfaceCandidate("wlan0", "192.168.1.42", true, false, true)
      ),
      port = 8888
    )
    assertTrue(info.isLanReachable)
    assertEquals("192.168.1.42", info.ipAddress)
    assertEquals("http://192.168.1.42:8888", info.baseUrl)

    val qr = RestaurantQrCodeEntity(
      id = 1L,
      restaurantId = 1L,
      tableId = 5L,
      tableNumber = "T-05",
      tableLabel = "Table 5",
      qrType = "TABLE",
      restaurantToken = "elvora-ktm-01",
      tableToken = "tbl-t05-abc",
      qrUrl = "https://elvora.com/menu/elvora-ktm-01/tbl-t05-abc"
    )
    val scannable = com.example.server.QrServerUrlHelper.buildScannableUrl(qr, info.baseUrl)
    assertEquals("http://192.168.1.42:8888/menu/elvora-ktm-01/tbl-t05-abc", scannable)

    // Verify ZXing round-trip on the live Wi-Fi URL
    val matrix = QrCodeGenerator.encodeMatrix(scannable, 240)
    val pixels = IntArray(matrix.width * matrix.height) { idx ->
      if (matrix.get(idx % matrix.width, idx / matrix.width)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }
    assertEquals(scannable, com.example.qr.QrCodeDecoder.decodeFromRgbPixels(pixels, matrix.width, matrix.height))

    // Verify route parsing
    val tableRoute = com.example.server.QrServerUrlHelper.parseRoute("GET", "/menu/elvora-ktm-01/tbl-t05-abc")
    assertTrue(tableRoute is com.example.server.MenuRoute.TableMenu)
    val tm = tableRoute as com.example.server.MenuRoute.TableMenu
    assertEquals("elvora-ktm-01", tm.restaurantToken)
    assertEquals("tbl-t05-abc", tm.tableToken)

    val apiOrderPost = com.example.server.QrServerUrlHelper.parseRoute("POST", "/api/order")
    assertTrue(apiOrderPost is com.example.server.MenuRoute.ApiOrderPost)

    val emuInfo = com.example.server.QrServerUrlHelper.detectBestLanIp(
      listOf(com.example.server.NetworkInterfaceCandidate("eth0", "10.0.2.15", true, false, true)),
      port = 8888
    )
    assertFalse(emuInfo.isLanReachable)
    assertNull(emuInfo.baseUrl)
  }

  @Test
  fun `staff entity supports photo url with salary and menu item preserves edited photo`() {
    val staff = StaffEntity(
      id = 10L,
      name = "Sita Gurung",
      role = "Chef",
      phone = "9841112233",
      email = "sita@elvora.com",
      salary = 38000.0,
      photoUrl = "file:///data/user/0/com.aistudio.elvora.posapp/files/staff_photos/staff_1.jpg"
    )
    assertEquals(38000.0, staff.salary, 0.01)
    assertTrue(staff.photoUrl.contains("staff_photos"))

    val dish = MenuItemEntity(
      id = 5L,
      restaurantId = 1L,
      name = "Chicken Burger",
      category = "Burgers",
      price = 320.0,
      description = "Grilled patty",
      imageUrl = "file:///data/user/0/com.aistudio.elvora.posapp/files/menu_photos/dish_1.jpg"
    )
    val edited = dish.copy(price = 350.0, imageUrl = "file:///data/user/0/com.aistudio.elvora.posapp/files/menu_photos/dish_2.jpg")
    assertEquals(350.0, edited.price, 0.01)
    assertTrue(edited.imageUrl.endsWith("dish_2.jpg"))
  }

  @Test
  fun `google maps helper parses share links builds map urls and validates custom phone`() {
    val helper = com.example.location.GoogleMapsLocationHelper

    val fromShare = helper.parseCoordinatesFromGoogleMapsUrl("https://www.google.com/maps/@27.71165,85.31562,17z")
    assertNotNull(fromShare)
    assertEquals(27.71165, fromShare!!.first, 0.0001)
    assertEquals(85.31562, fromShare.second, 0.0001)

    val fromQuery = helper.parseCoordinatesFromGoogleMapsUrl("https://www.google.com/maps/search/?api=1&query=28.2096,83.9595")
    assertNotNull(fromQuery)
    assertEquals(28.2096, fromQuery!!.first, 0.0001)
    assertEquals(83.9595, fromQuery.second, 0.0001)

    val fromPlain = helper.parseCoordinatesFromGoogleMapsUrl("27.7000, 85.3333")
    assertNotNull(fromPlain)
    assertEquals(27.7000, fromPlain!!.first, 0.0001)

    val builtUrl = helper.buildGoogleMapsUrl(27.7116, 85.3156, "Durbar Marg")
    assertEquals("https://www.google.com/maps/search/?api=1&query=27.711600,85.315600", builtUrl)

    val geoUri = helper.buildGeoUri(27.7116, 85.3156, "ELVORA")
    assertTrue(geoUri.startsWith("geo:27.711600,85.315600?q=27.711600,85.315600("))

    assertTrue(helper.isValidPhoneNumber("+977 9841234567"))
    assertEquals("+9779841234567", helper.sanitizePhoneNumber("+977 984-123-4567"))
    assertFalse(helper.isValidPhoneNumber("123"))
  }
}
