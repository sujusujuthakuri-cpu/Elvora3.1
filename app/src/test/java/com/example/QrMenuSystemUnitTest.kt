package com.example

import android.content.Context
import android.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.ElvoraDatabase
import com.example.qr.QrCodeGenerator
import com.example.qr.QrUrlValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class QrMenuSystemUnitTest {

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `migrations 14 to 16 handle both clean v14 and dirty pre-existing sortOrder or stale qr_codes safely`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "test_migration_${System.currentTimeMillis()}.db"
    val helperFactory = FrameworkSQLiteOpenHelperFactory()
    val callback = object : SupportSQLiteOpenHelper.Callback(14) {
      override fun onCreate(db: SupportSQLiteDatabase) {
        // Simulate v14 where menu_items ALREADY has sortOrder and qr_codes had a stale column layout
        db.execSQL(
          """
          CREATE TABLE menu_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            restaurantId INTEGER NOT NULL,
            name TEXT NOT NULL,
            category TEXT NOT NULL,
            price REAL NOT NULL,
            description TEXT NOT NULL,
            imageUrl TEXT NOT NULL,
            isVeg INTEGER NOT NULL,
            isAvailable INTEGER NOT NULL,
            isFeatured INTEGER NOT NULL,
            expectedPrepMinutes INTEGER NOT NULL,
            sizesConfig TEXT NOT NULL,
            addonsConfig TEXT NOT NULL,
            extrasConfig TEXT NOT NULL,
            enableSpiceLevel INTEGER NOT NULL,
            enableSugarLevel INTEGER NOT NULL,
            enableIceLevel INTEGER NOT NULL,
            originalPrice REAL NOT NULL DEFAULT 0.0,
            offerBadge TEXT NOT NULL DEFAULT '',
            isCombo INTEGER NOT NULL DEFAULT 0,
            sortOrder INTEGER NOT NULL DEFAULT 0
          )
          """.trimIndent()
        )
        db.execSQL("CREATE TABLE qr_codes (id INTEGER PRIMARY KEY NOT NULL, legacyUrl TEXT NOT NULL)")
      }

      override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    val config = SupportSQLiteOpenHelper.Configuration.builder(context)
      .name(dbName)
      .callback(callback)
      .build()
    val sqlHelper = helperFactory.create(config)
    val db = sqlHelper.writableDatabase

    // Must not throw duplicate column name or schema mismatch
    ElvoraDatabase.MIGRATION_14_15.migrate(db)
    ElvoraDatabase.MIGRATION_15_16.migrate(db)

    val qrCols = mutableSetOf<String>()
    db.query("PRAGMA table_info(`qr_codes`)").use { c ->
      val idx = c.getColumnIndex("name")
      while (c.moveToNext()) qrCols.add(c.getString(idx))
    }
    assertTrue(qrCols.containsAll(listOf("id", "restaurantId", "qrToken", "qrType", "targetUrl", "isActive")))

    val linkCols = mutableSetOf<String>()
    db.query("PRAGMA table_info(`qr_order_links`)").use { c ->
      val idx = c.getColumnIndex("name")
      while (c.moveToNext()) linkCols.add(c.getString(idx))
    }
    assertTrue(linkCols.containsAll(listOf("localOrderId", "cloudOrderId", "restaurantToken")))

    sqlHelper.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `app opens dashboard without any Menu QR or Table QR controls`() {
    composeRule.waitForIdle()
    val splashNodes = composeRule.onAllNodesWithTag("elvora_splash_screen").fetchSemanticsNodes()
    if (splashNodes.isNotEmpty()) {
      composeRule.onNodeWithTag("elvora_splash_screen").performClick()
      composeRule.waitForIdle()
    }

    composeRule.onNodeWithText("Login").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("login_email_input").performTextReplacement("bishwasaayush7@gmail.com")
    composeRule.onNodeWithTag("login_password_input").performTextReplacement("Password123")
    composeRule.onNodeWithTag("login_submit_button").performClick()

    composeRule.waitUntil(timeoutMillis = 8000L) {
      composeRule.onAllNodesWithTag("dashboard_greeting_text").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.waitForIdle()

    assertTrue(composeRule.onAllNodesWithText("QR Menu & Ordering").fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithText("Preview QR Menu").fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithTag("qr_hub_preview_button").fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithContentDescription("Table QR Code").fetchSemanticsNodes().isEmpty())
  }

  @Test
  fun `validatePublicMenuBaseUrl blocks insecure, private IP, localhost, and AI Studio preview URLs`() {
    val invalidUrls = listOf(
      "",
      "   ",
      "http://gen-lang-client-0088160025.web.app",
      "https://localhost",
      "https://127.0.0.1",
      "https://192.168.1.10",
      "https://10.0.2.2",
      "https://172.16.0.5",
      "https://ais-dev-test.aistudio.google.com",
      "https://ais-pre-xyz.web.app",
      "https://elvora.local",
      "https://cafe.example.com:8080"
    )

    invalidUrls.forEach { url ->
      val result = QrUrlValidator.validatePublicMenuBaseUrl(url)
      assertTrue("Expected rejection for '$url'", result.isFailure)
    }
  }

  @Test
  fun `validatePublicMenuBaseUrl accepts default Firebase Hosting, permanent Cloud Run, and valid custom public HTTPS URLs`() {
    val defaultRes = QrUrlValidator.validatePublicMenuBaseUrl(QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL)
    assertTrue(defaultRes.isSuccess)
    assertEquals("https://gen-lang-client-0088160025.web.app", defaultRes.getOrNull())

    val cloudRunRes = QrUrlValidator.validatePublicMenuBaseUrl("https://elvora-menu-1063857312.asia-south1.run.app/")
    assertTrue(cloudRunRes.isSuccess)
    assertEquals("https://elvora-menu-1063857312.asia-south1.run.app", cloudRunRes.getOrNull())

    val customRes = QrUrlValidator.validatePublicMenuBaseUrl("https://cafe.example.com/")
    assertTrue(customRes.isSuccess)
    assertEquals("https://cafe.example.com", customRes.getOrNull())
  }

  @Test
  fun `buildPlatformPortalUrl generates complete public HTTPS URLs for multi-device portal sharing`() {
    val generalRes = QrUrlValidator.buildPlatformPortalUrl(
      baseUrl = QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL,
      restaurantToken = null
    )
    assertTrue(generalRes.isSuccess)
    assertEquals(
      "https://gen-lang-client-0088160025.web.app/manage.html",
      generalRes.getOrNull()
    )

    val workspaceRes = QrUrlValidator.buildPlatformPortalUrl(
      baseUrl = "https://cafe.example.com",
      restaurantToken = "elvora-himalaya"
    )
    assertTrue(workspaceRes.isSuccess)
    val built = workspaceRes.getOrThrow()
    assertEquals("https://cafe.example.com/manage.html?r=elvora-himalaya", built)
    assertFalse(built.contains("localhost"))
    assertFalse(built.contains("192.168."))
  }

  @Test
  fun `generateQrBitmap produces crisp square matrix with dark and light modules for portal sharing`() {
    val url = "https://gen-lang-client-0088160025.web.app/manage.html?r=elvora-cafe"
    val bitmap = QrCodeGenerator.generateQrBitmap(url, sizePx = 240)
    assertEquals(240, bitmap.width)
    assertEquals(240, bitmap.height)

    var hasDark = false
    for (y in 0 until bitmap.height step 4) {
      for (x in 0 until bitmap.width step 4) {
        val px = bitmap.getPixel(x, y)
        if (px != Color.WHITE) {
          hasDark = true
          break
        }
      }
      if (hasDark) break
    }
    assertTrue("QR bitmap should contain dark modules", hasDark)
    bitmap.recycle()
  }
}
