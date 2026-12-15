package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.ElvoraDatabase
import com.example.data.ElvoraRepository
import com.example.util.PasswordHasher
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ElvoraLaunchRobolectricTest {

  private var previousHandler: Thread.UncaughtExceptionHandler? = null
  private val uncaughtErrors = CopyOnWriteArrayList<Throwable>()

  @Before
  fun captureUncaughtExceptions() {
    uncaughtErrors.clear()
    previousHandler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
      uncaughtErrors.add(throwable)
      previousHandler?.uncaughtException(thread, throwable)
    }
  }

  @After
  fun restoreHandler() {
    Thread.setDefaultUncaughtExceptionHandler(previousHandler)
  }

  @get:Rule
  val composeRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `app launches splash and landing screen with zero uncaught exceptions`() {
    composeRule.waitForIdle()
    assertTrue(
      "Uncaught exceptions occurred during startup: ${uncaughtErrors.joinToString { it.stackTraceToString() }}",
      uncaughtErrors.isEmpty()
    )

    // Verify splash or landing renders ELVORA cleanly
    assertTrue(composeRule.onAllNodesWithText("ELVORA").fetchSemanticsNodes().isNotEmpty())

    // Tap splash if still visible to reveal landing screen
    val splashNodes = composeRule.onAllNodesWithTag("elvora_splash_screen").fetchSemanticsNodes()
    if (splashNodes.isNotEmpty()) {
      composeRule.onNodeWithTag("elvora_splash_screen").performClick()
      composeRule.waitForIdle()
    }

    composeRule.onNodeWithText("Manage Your Restaurant Smarter.").assertIsDisplayed()
    composeRule.onNodeWithTag("landing_greeting_badge").assertIsDisplayed()
    assertTrue(composeRule.onAllNodesWithText("Explore Live Demo (All Features)").fetchSemanticsNodes().isEmpty())
    assertTrue(composeRule.onAllNodesWithText("ELVORA Advanced (12 Months)").fetchSemanticsNodes().isEmpty())
    composeRule.onNodeWithText("Get Started Free (15-Day Free Trial)")
      .performScrollTo()
      .performClick()
    composeRule.waitForIdle()

    assertTrue(
      "Uncaught exceptions occurred during registration navigation: ${uncaughtErrors.joinToString { it.stackTraceToString() }}",
      uncaughtErrors.isEmpty()
    )
    assertTrue(composeRule.onAllNodesWithText("ELVORA Client Registration").fetchSemanticsNodes().isNotEmpty())
  }

  @Test
  fun `login page supports phone number and password registration with normalized login lookup`() {
    composeRule.waitForIdle()
    val splashNodes = composeRule.onAllNodesWithTag("elvora_splash_screen").fetchSemanticsNodes()
    if (splashNodes.isNotEmpty()) {
      composeRule.onNodeWithTag("elvora_splash_screen").performClick()
      composeRule.waitForIdle()
    }

    composeRule.onNodeWithText("Login").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("login_mode_phone_register").performClick()
    composeRule.waitForIdle()

    val formattedPhone = "+977 980-5551234"
    val rawDigits10 = "9805551234"
    composeRule.onNodeWithTag("login_reg_phone_input").performTextInput(formattedPhone)
    composeRule.onNodeWithTag("login_reg_name_input").performTextInput("Himalayan Brew")
    composeRule.onNodeWithTag("login_reg_password_input").performScrollTo().performTextInput("secret99")
    composeRule.onNodeWithTag("login_reg_confirm_password_input").performScrollTo().performTextInput("secret99")
    composeRule.onNodeWithTag("login_reg_submit_button").performScrollTo().performClick()

    composeRule.waitUntil(timeoutMillis = 8000L) {
      composeRule.onAllNodesWithTag("dashboard_greeting_text").fetchSemanticsNodes().isNotEmpty()
    }
    composeRule.onNodeWithTag("dashboard_greeting_text").assertIsDisplayed()

    // Verify normalized phone lookup works both with formatted number and 10-digit suffix
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = ElvoraDatabase.getDatabase(context)
    val repo = ElvoraRepository(db.elvoraDao(), db.saasDao(), db.subscriptionDao(), db)
    runBlocking {
      val byFormatted = repo.getUserByEmailOrPhone(formattedPhone)
      val byNormalized = repo.getUserByEmailOrPhone(rawDigits10)
      assertNotNull(byFormatted)
      assertNotNull(byNormalized)
      assertEquals(byFormatted?.id, byNormalized?.id)
      assertEquals("Himalayan Brew", byNormalized?.fullName)
      assertTrue(PasswordHasher.verifyPassword("secret99", byNormalized!!.passwordHash))
    }
    assertTrue(uncaughtErrors.isEmpty())
  }

  @Test
  fun `database opens and handles existing data cleanly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = ElvoraDatabase.getDatabase(context)
    runBlocking {
      val first = db.saasDao().getFirstRestaurant()
      assertNotNull(db)
      assertTrue(first == null || first.restaurantName.isNotBlank())
    }
    assertTrue(uncaughtErrors.isEmpty())
  }
}
