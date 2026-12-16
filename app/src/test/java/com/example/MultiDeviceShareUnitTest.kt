package com.example

import com.example.qr.QrUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiDeviceShareUnitTest {

  @Test
  fun `buildPlatformPortalUrl outputs clean public HTTPS management link for Firebase, Cloudflare, Netlify, and Vercel`() {
    val providers = listOf(
      "https://gen-lang-client-0088160025.web.app" to "https://gen-lang-client-0088160025.web.app/manage.html?r=elvora-cafe",
      "https://elvora-cafe.pages.dev/" to "https://elvora-cafe.pages.dev/manage.html?r=elvora-cafe",
      "https://elvora-cafe.netlify.app" to "https://elvora-cafe.netlify.app/manage.html?r=elvora-cafe",
      "https://elvora-cafe.vercel.app" to "https://elvora-cafe.vercel.app/manage.html?r=elvora-cafe",
      "https://portal.mycafe.com" to "https://portal.mycafe.com/manage.html?r=elvora-cafe"
    )

    providers.forEach { (base, expected) ->
      val res = QrUrlValidator.buildPlatformPortalUrl(base, "ELVORA Cafe")
      assertTrue("Expected success for $base", res.isSuccess)
      assertEquals(expected, res.getOrNull())
      assertFalse(expected.contains("password", ignoreCase = true))
      assertFalse(expected.contains("secret", ignoreCase = true))
    }
  }

  @Test
  fun `buildPlatformPortalUrl blocks private IPs, localhost, http, and temporary preview links`() {
    val forbidden = listOf(
      "http://gen-lang-client-0088160025.web.app",
      "https://localhost",
      "https://127.0.0.1",
      "https://192.168.1.25",
      "https://10.0.0.8",
      "https://172.16.4.2",
      "https://ais-dev-abc123.aistudio.google.com",
      "https://ais-pre-xyz987.web.app",
      "https://cafe.local"
    )

    forbidden.forEach { base ->
      val res = QrUrlValidator.buildPlatformPortalUrl(base, "elvora-1")
      assertTrue("Expected rejection for $base", res.isFailure)
    }
  }

  @Test
  fun `buildPortalShareMessage, WhatsApp URL, and SMS URI include clean public link without credentials`() {
    val portalUrl = QrUrlValidator.buildPlatformPortalUrl(
      baseUrl = "https://elvora-cafe.pages.dev",
      restaurantToken = "himalaya-roastery"
    ).getOrThrow()

    val msg = QrUrlValidator.buildPortalShareMessage("Himalaya Roastery", portalUrl)
    assertTrue(msg.contains("Himalaya Roastery"))
    assertTrue(msg.contains("https://elvora-cafe.pages.dev/manage.html?r=himalaya-roastery"))
    assertFalse(msg.contains("192.168."))
    assertFalse(msg.contains("localhost"))

    val waUrl = QrUrlValidator.buildWhatsAppShareUrl(msg)
    assertTrue(waUrl.startsWith("https://wa.me/?text="))

    val smsUri = QrUrlValidator.buildSmsShareUri(msg)
    assertTrue(smsUri.startsWith("sms:?body="))
    assertFalse(smsUri.contains("+"))
  }
}
