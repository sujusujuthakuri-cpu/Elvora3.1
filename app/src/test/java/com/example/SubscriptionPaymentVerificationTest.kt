package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import com.example.payment.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SubscriptionPaymentVerificationTest {

  private lateinit var db: ElvoraDatabase
  private lateinit var repository: ElvoraRepository
  private var restaurantId: Long = 1L

  private val validJpegBytes: ByteArray by lazy {
    // Valid JPEG SOI + SOF markers + sufficient size (> 512 bytes) without editing software signatures
    ByteArray(768) { index ->
      when (index) {
        0 -> 0xFF.toByte()
        1 -> 0xD8.toByte()
        2 -> 0xFF.toByte()
        3 -> 0xE0.toByte()
        else -> 0x20
      }
    }
  }

  @Before
  fun setUp() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db = Room.inMemoryDatabaseBuilder(context, ElvoraDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repository = ElvoraRepository(
      dao = db.elvoraDao(),
      saasDao = db.saasDao(),
      qrDao = db.qrDao(),
      subscriptionDao = db.subscriptionDao()
    )
    runBlocking {
      val ownerId = db.saasDao().insertUser(
        TenantUserEntity(
          fullName = "Aarav Shrestha",
          email = "aarav@himalayanbistro.com",
          phone = "9841000001",
          country = "Nepal",
          passwordHash = "Secret123",
          isVerified = true,
          isSuperAdmin = false
        )
      )
      restaurantId = db.saasDao().insertRestaurant(
        RestaurantTenantEntity(
          ownerId = ownerId,
          restaurantName = "Himalayan Bistro",
          restaurantType = "Restaurant",
          phone = "9841000001",
          email = "aarav@himalayanbistro.com",
          city = "Kathmandu",
          address = "Jhamsikhel",
          currency = "NPR (Rs.)",
          subscriptionPlan = "Standard",
          subscriptionStatus = "Pending Verification",
          restaurantToken = "himalayan-101"
        )
      )
      val now = System.currentTimeMillis()
      db.subscriptionDao().insertSubscription(
        RestaurantSubscriptionEntity(
          restaurantId = restaurantId,
          planName = "Standard",
          status = PaymentStatuses.PENDING_VERIFICATION,
          startDateMillis = now,
          expiryDateMillis = now
        )
      )
    }
  }

  @After
  fun tearDown() {
    db.close()
  }

  private fun configuredBankConfig(emailWebhookUrl: String = ""): BankCredentialsConfig =
    BankCredentialsConfig(
      baseUrl = "https://bank-api.machhapuchchhre.test/v1/",
      merchantId = "ELVORA-MERCHANT-01",
      apiKey = "test-api-key-123",
      apiSecret = "test-api-secret-456",
      receivingAccount = "01928374650011",
      webhookSecret = "whsec_elvora_mbl_secret_999",
      emailWebhookUrl = emailWebhookUrl
    )

  private fun mockVerifier(
    config: BankCredentialsConfig = configuredBankConfig(),
    handler: (okhttp3.Request) -> Pair<Int, String>
  ): MachhapuchchhreBankVerifier {
    val client = OkHttpClient.Builder()
      .addInterceptor(Interceptor { chain ->
        val req = chain.request()
        val (code, bodyJson) = handler(req)
        Response.Builder()
          .code(code)
          .message("OK")
          .protocol(Protocol.HTTP_1_1)
          .request(req)
          .body(bodyJson.toResponseBody("application/json; charset=utf-8".toMediaType()))
          .build()
      })
      .build()
    return MachhapuchchhreBankVerifier(config = config, httpClient = client)
  }

  @Test
  fun `successful bank verification automatically activates subscription unlocks Standard and records audit log`() = runBlocking {
    val verifier = mockVerifier(
      config = configuredBankConfig(emailWebhookUrl = "https://email-hook.elvora.test/send")
    ) { req ->
      if (req.url.encodedPath.contains("transactions/verify")) {
        200 to """
          {
            "transactionId": "MBL-TX-900101",
            "bankReference": "MBL-CORE-778899",
            "status": "SUCCESS",
            "amount": 11999.0,
            "currency": "NPR",
            "receivingAccount": "01928374650011",
            "customerEmail": "aarav@himalayanbistro.com",
            "message": "Settled"
          }
        """.trimIndent()
      } else {
        200 to """{"sent": true}"""
      }
    }

    val fraud = PaymentFraudAnalyzer.analyzeEvidence(
      fileBytes = validJpegBytes,
      declaredMimeType = "image/jpeg",
      transactionRef = "MBL-TX-900101",
      submittedAmountNpr = 11999.0,
      expectedPlanAmountNpr = 11999.0,
      paymentDateTimeMillis = System.currentTimeMillis()
    )

    val outcome = repository.submitAndVerifyQrPayment(
      restaurantId = restaurantId,
      restaurantName = "Himalayan Bistro",
      customerName = "Aarav Shrestha",
      customerEmail = "aarav@himalayanbistro.com",
      planName = SubscriptionPlanCatalog.PLAN_STANDARD_12M,
      submittedAmountNpr = 11999.0,
      durationMonths = 12,
      paymentMethod = "Machhapuchchhre Bank QR",
      transactionRef = "MBL-TX-900101",
      paymentDateTimeMillis = System.currentTimeMillis(),
      proofLocalPath = "/tmp/proof.jpg",
      proofFileName = "mbl_receipt.jpg",
      proofMimeType = "image/jpeg",
      proofFileHashSha256 = PaymentFraudAnalyzer.computeSha256(validJpegBytes),
      fraudResult = fraud,
      bankVerifier = verifier
    )

    assertTrue(outcome.activatedSubscription)
    assertEquals(PaymentStatuses.PAYMENT_SUCCESSFUL, outcome.savedPayment.status)
    assertEquals("MBL-CORE-778899", outcome.savedPayment.bankVerificationRef)
    assertTrue(outcome.savedPayment.emailConfirmationStatus.contains("dispatched", ignoreCase = true))

    val sub = db.subscriptionDao().getSubscriptionForRestaurant(restaurantId)
    assertNotNull(sub)
    assertEquals("Active – Standard", sub!!.status)
    assertEquals(SubscriptionPlanCatalog.PLAN_STANDARD_12M, sub.planName)
    assertTrue(sub.expiryDateMillis > System.currentTimeMillis())

    val entitlements = SubscriptionPlanCatalog.computeEntitlements(sub)
    assertTrue(entitlements.isSubscriptionActive)
    assertTrue(entitlements.isFeatureUnlocked(ElvoraFeature.POS_BILLING))
    assertTrue(entitlements.isFeatureUnlocked(ElvoraFeature.QR_MENU_ORDERING))
    // Critical Requirement 9: NEVER unlock Advanced features for Standard subscribers
    assertFalse(entitlements.isFeatureUnlocked(ElvoraFeature.ADVANCED_ANALYTICS_REPORTS))
    assertFalse(entitlements.isFeatureUnlocked(ElvoraFeature.RECIPE_COSTING_AUTO_DEDUCT))
    assertFalse(entitlements.isFeatureUnlocked(ElvoraFeature.WASTE_EXPIRY_TRACKING))
    assertFalse(entitlements.isFeatureUnlocked(ElvoraFeature.ADVANCED_FINANCE_PNL))

    val logs = db.subscriptionDao().getAuditLogsForPayment(outcome.savedPayment.id).first()
    assertTrue(logs.any { it.action == "BANK_API_VERIFIED" })
  }

  @Test
  fun `failed reversed or not found bank responses reject payment and keep subscription locked`() = runBlocking {
    val statusesToTest = listOf("FAILED" to PaymentStatuses.PAYMENT_FAILED, "REVERSED" to PaymentStatuses.PAYMENT_FAILED, "NOT_FOUND" to PaymentStatuses.PAYMENT_REJECTED)
    statusesToTest.forEachIndexed { idx, (bankStatus, expectedPaymentStatus) ->
      val txId = "MBL-FAIL-000$idx"
      val verifier = mockVerifier {
        200 to """
          {
            "transactionId": "$txId",
            "status": "$bankStatus",
            "amount": 6580.0,
            "receivingAccount": "01928374650011"
          }
        """.trimIndent()
      }
      val fraud = PaymentFraudAnalyzer.analyzeEvidence(
        fileBytes = validJpegBytes,
        declaredMimeType = "image/jpeg",
        transactionRef = txId,
        submittedAmountNpr = 6580.0,
        expectedPlanAmountNpr = 6580.0,
        paymentDateTimeMillis = System.currentTimeMillis()
      )
      val outcome = repository.submitAndVerifyQrPayment(
        restaurantId = restaurantId,
        restaurantName = "Himalayan Bistro",
        customerName = "Aarav Shrestha",
        customerEmail = "aarav@himalayanbistro.com",
        planName = SubscriptionPlanCatalog.PLAN_STANDARD_6M,
        submittedAmountNpr = 6580.0,
        durationMonths = 6,
        paymentMethod = "Machhapuchchhre Bank QR",
        transactionRef = txId,
        paymentDateTimeMillis = System.currentTimeMillis(),
        proofLocalPath = "/tmp/proof_$idx.jpg",
        proofFileName = "proof_$idx.jpg",
        proofMimeType = "image/jpeg",
        proofFileHashSha256 = "hash_$idx",
        fraudResult = fraud,
        bankVerifier = verifier
      )

      assertFalse(outcome.activatedSubscription)
      assertEquals(expectedPaymentStatus, outcome.savedPayment.status)
      val sub = db.subscriptionDao().getSubscriptionForRestaurant(restaurantId)
      assertFalse(SubscriptionPlanCatalog.computeEntitlements(sub).isSubscriptionActive)
    }
  }

  @Test
  fun `duplicate transaction ID is immediately blocked and flagged Duplicate Transaction`() = runBlocking {
    val verifier = mockVerifier {
      200 to """
        {
          "transactionId": "MBL-DUP-55555",
          "bankReference": "MBL-OK-1",
          "status": "SUCCESS",
          "amount": 6580.0,
          "receivingAccount": "01928374650011",
          "customerEmail": "aarav@himalayanbistro.com"
        }
      """.trimIndent()
    }
    val fraud = PaymentFraudAnalyzer.analyzeEvidence(
      fileBytes = validJpegBytes,
      declaredMimeType = "image/jpeg",
      transactionRef = "MBL-DUP-55555",
      submittedAmountNpr = 6580.0,
      expectedPlanAmountNpr = 6580.0,
      paymentDateTimeMillis = System.currentTimeMillis()
    )

    val first = repository.submitAndVerifyQrPayment(
      restaurantId = restaurantId,
      restaurantName = "Himalayan Bistro",
      customerName = "Aarav Shrestha",
      customerEmail = "aarav@himalayanbistro.com",
      planName = SubscriptionPlanCatalog.PLAN_STANDARD_6M,
      submittedAmountNpr = 6580.0,
      durationMonths = 6,
      paymentMethod = "Machhapuchchhre Bank QR",
      transactionRef = "MBL-DUP-55555",
      paymentDateTimeMillis = System.currentTimeMillis(),
      proofLocalPath = "/tmp/dup1.jpg",
      proofFileName = "dup1.jpg",
      proofMimeType = "image/jpeg",
      proofFileHashSha256 = "hash_dup_1",
      fraudResult = fraud,
      bankVerifier = verifier
    )
    assertTrue(first.activatedSubscription)

    val second = repository.submitAndVerifyQrPayment(
      restaurantId = restaurantId,
      restaurantName = "Himalayan Bistro",
      customerName = "Aarav Shrestha",
      customerEmail = "aarav@himalayanbistro.com",
      planName = SubscriptionPlanCatalog.PLAN_ADVANCED,
      submittedAmountNpr = 19999.0,
      durationMonths = 12,
      paymentMethod = "Machhapuchchhre Bank QR",
      transactionRef = "MBL-DUP-55555",
      paymentDateTimeMillis = System.currentTimeMillis(),
      proofLocalPath = "/tmp/dup2.jpg",
      proofFileName = "dup2.jpg",
      proofMimeType = "image/jpeg",
      proofFileHashSha256 = "hash_dup_2",
      fraudResult = fraud,
      bankVerifier = verifier
    )
    assertFalse(second.activatedSubscription)
    assertEquals(PaymentStatuses.DUPLICATE_TRANSACTION, second.savedPayment.status)
  }

  @Test
  fun `incorrect payment amount is rejected before activation`() = runBlocking {
    val verifier = mockVerifier {
      200 to """{"transactionId": "MBL-AMT-100", "status": "SUCCESS", "amount": 100.0}"""
    }
    val fraud = PaymentFraudAnalyzer.analyzeEvidence(
      fileBytes = validJpegBytes,
      declaredMimeType = "image/jpeg",
      transactionRef = "MBL-AMT-100",
      submittedAmountNpr = 100.0,
      expectedPlanAmountNpr = SubscriptionPlanCatalog.PRICE_ADVANCED_12M_NPR,
      paymentDateTimeMillis = System.currentTimeMillis()
    )

    val outcome = repository.submitAndVerifyQrPayment(
      restaurantId = restaurantId,
      restaurantName = "Himalayan Bistro",
      customerName = "Aarav Shrestha",
      customerEmail = "aarav@himalayanbistro.com",
      planName = SubscriptionPlanCatalog.PLAN_ADVANCED,
      submittedAmountNpr = 100.0,
      durationMonths = 12,
      paymentMethod = "Machhapuchchhre Bank QR",
      transactionRef = "MBL-AMT-100",
      paymentDateTimeMillis = System.currentTimeMillis(),
      proofLocalPath = "/tmp/amt.jpg",
      proofFileName = "amt.jpg",
      proofMimeType = "image/jpeg",
      proofFileHashSha256 = "hash_amt",
      fraudResult = fraud,
      bankVerifier = verifier
    )

    assertFalse(outcome.activatedSubscription)
    assertEquals(PaymentStatuses.PAYMENT_REJECTED, outcome.savedPayment.status)
    assertEquals("AMOUNT_MISMATCH", outcome.savedPayment.bankTransactionStatus)
    val sub = db.subscriptionDao().getSubscriptionForRestaurant(restaurantId)
    assertFalse(SubscriptionPlanCatalog.computeEntitlements(sub).isSubscriptionActive)
  }

  @Test
  fun `fake edited screenshot detection flags Photoshop spoofed header and never auto-approves without bank API`() = runBlocking {
    val editedBytes = ByteArray(700) { 0x20 }.also { buf ->
      buf[0] = 0xFF.toByte()
      buf[1] = 0xD8.toByte()
      buf[2] = 0xFF.toByte()
      val marker = "Adobe Photoshop CC Edited".toByteArray(Charsets.ISO_8859_1)
      System.arraycopy(marker, 0, buf, 16, marker.size)
    }

    val editedAnalysis = PaymentFraudAnalyzer.analyzeEvidence(
      fileBytes = editedBytes,
      declaredMimeType = "image/jpeg",
      transactionRef = "MBL-FAKE-777",
      submittedAmountNpr = 19999.0,
      expectedPlanAmountNpr = 19999.0,
      paymentDateTimeMillis = System.currentTimeMillis()
    )
    assertTrue(editedAnalysis.riskScore >= 40)
    assertTrue(editedAnalysis.flags.any { it.contains("editing software", ignoreCase = true) })

    val spoofedBytes = "NOT_A_REAL_PNG_FILE".repeat(40).toByteArray()
    val spoofedAnalysis = PaymentFraudAnalyzer.analyzeEvidence(
      fileBytes = spoofedBytes,
      declaredMimeType = "image/png",
      transactionRef = "MBL-FAKE-888",
      submittedAmountNpr = 19999.0,
      expectedPlanAmountNpr = 19999.0,
      paymentDateTimeMillis = System.currentTimeMillis()
    )
    assertTrue(spoofedAnalysis.hasCriticalAnomaly)
    assertTrue(spoofedAnalysis.flags.any { it.contains("spoofed file header", ignoreCase = true) })

    // Unconfigured bank API must fall back to Pending Verification and NEVER approve just because a file was uploaded
    val unconfiguredVerifier = MachhapuchchhreBankVerifier(
      config = BankCredentialsConfig(
        baseUrl = "MBL_BANK_API_BASE_URL_PLACEHOLDER",
        merchantId = "MBL_MERCHANT_ID_PLACEHOLDER",
        apiKey = "MBL_API_KEY_PLACEHOLDER",
        apiSecret = "MBL_API_SECRET_PLACEHOLDER",
        receivingAccount = "MBL_RECEIVING_ACCOUNT_PLACEHOLDER",
        webhookSecret = "MBL_WEBHOOK_SECRET_PLACEHOLDER",
        emailWebhookUrl = "CONFIRMATION_EMAIL_WEBHOOK_URL_PLACEHOLDER"
      )
    )
    val outcome = repository.submitAndVerifyQrPayment(
      restaurantId = restaurantId,
      restaurantName = "Himalayan Bistro",
      customerName = "Aarav Shrestha",
      customerEmail = "aarav@himalayanbistro.com",
      planName = SubscriptionPlanCatalog.PLAN_ADVANCED,
      submittedAmountNpr = 19999.0,
      durationMonths = 12,
      paymentMethod = "Machhapuchchhre Bank QR",
      transactionRef = "MBL-MANUAL-1122",
      paymentDateTimeMillis = System.currentTimeMillis(),
      proofLocalPath = "/tmp/manual.jpg",
      proofFileName = "manual.jpg",
      proofMimeType = "image/jpeg",
      proofFileHashSha256 = "hash_manual",
      fraudResult = editedAnalysis,
      bankVerifier = unconfiguredVerifier
    )
    assertFalse(outcome.activatedSubscription)
    assertEquals(PaymentStatuses.PENDING_VERIFICATION, outcome.savedPayment.status)

    // Admin Manual Fallback approves and unlocks Advanced
    val adminOutcome = repository.adminApprovePaymentManually(
      payment = outcome.savedPayment,
      adminName = "Bishwas Ayush",
      adminNotes = "Verified in Machhapuchchhre Bank statement",
      bankVerifier = unconfiguredVerifier
    )
    assertTrue(adminOutcome.activatedSubscription)
    assertEquals(PaymentStatuses.PAYMENT_SUCCESSFUL, adminOutcome.savedPayment.status)

    val sub = db.subscriptionDao().getSubscriptionForRestaurant(restaurantId)
    val entitlements = SubscriptionPlanCatalog.computeEntitlements(sub)
    assertTrue(entitlements.isAdvancedUnlocked)
    assertTrue(entitlements.isFeatureUnlocked(ElvoraFeature.ADVANCED_ANALYTICS_REPORTS))
    assertTrue(entitlements.isFeatureUnlocked(ElvoraFeature.RECIPE_COSTING_AUTO_DEDUCT))
    assertTrue(entitlements.isFeatureUnlocked(ElvoraFeature.WASTE_EXPIRY_TRACKING))
    assertTrue(entitlements.isFeatureUnlocked(ElvoraFeature.ADVANCED_FINANCE_PNL))
  }

  @Test
  fun `webhook rejects invalid HMAC signature and activates once on valid signed webhook`() = runBlocking {
    val verifier = mockVerifier(
      config = BankCredentialsConfig(
        baseUrl = "MBL_BANK_API_BASE_URL_PLACEHOLDER",
        merchantId = "MBL_MERCHANT_ID_PLACEHOLDER",
        apiKey = "MBL_API_KEY_PLACEHOLDER",
        apiSecret = "MBL_API_SECRET_PLACEHOLDER",
        receivingAccount = "01928374650011",
        webhookSecret = "whsec_elvora_mbl_secret_999",
        emailWebhookUrl = ""
      )
    ) { 503 to "" }

    val fraud = PaymentFraudAnalyzer.analyzeEvidence(
      fileBytes = validJpegBytes,
      declaredMimeType = "image/jpeg",
      transactionRef = "MBL-HOOK-3344",
      submittedAmountNpr = 19999.0,
      expectedPlanAmountNpr = 19999.0,
      paymentDateTimeMillis = System.currentTimeMillis()
    )
    val submission = repository.submitAndVerifyQrPayment(
      restaurantId = restaurantId,
      restaurantName = "Himalayan Bistro",
      customerName = "Aarav Shrestha",
      customerEmail = "aarav@himalayanbistro.com",
      planName = SubscriptionPlanCatalog.PLAN_ADVANCED,
      submittedAmountNpr = 19999.0,
      durationMonths = 12,
      paymentMethod = "Machhapuchchhre Bank QR",
      transactionRef = "MBL-HOOK-3344",
      paymentDateTimeMillis = System.currentTimeMillis(),
      proofLocalPath = "/tmp/hook.jpg",
      proofFileName = "hook.jpg",
      proofMimeType = "image/jpeg",
      proofFileHashSha256 = "hash_hook",
      fraudResult = fraud,
      bankVerifier = verifier
    )
    assertEquals(PaymentStatuses.PENDING_VERIFICATION, submission.savedPayment.status)

    val webhookJson = """
      {
        "eventType": "PAYMENT_UPDATE",
        "transactionId": "MBL-HOOK-3344",
        "bankReference": "MBL-WH-8801",
        "status": "SUCCESS",
        "amount": 19999.0,
        "receivingAccount": "01928374650011",
        "customerEmail": "aarav@himalayanbistro.com"
      }
    """.trimIndent()

    val (badOk, badMsg) = repository.processSignedPaymentWebhook(
      rawPayloadJson = webhookJson,
      providedSignatureHex = "0000badsignature",
      bankVerifier = verifier
    )
    assertFalse(badOk)
    assertTrue(badMsg.contains("signature", ignoreCase = true))

    val validSig = verifier.computeHmacSha256(webhookJson, "whsec_elvora_mbl_secret_999")
    val (goodOk, _) = repository.processSignedPaymentWebhook(
      rawPayloadJson = webhookJson,
      providedSignatureHex = validSig,
      bankVerifier = verifier
    )
    assertTrue(goodOk)

    val sub = db.subscriptionDao().getSubscriptionForRestaurant(restaurantId)
    assertEquals("Active – Advanced", sub?.status)

    // Duplicate webhook replay must not reactivate or fail
    val (dupOk, dupMsg) = repository.processSignedPaymentWebhook(
      rawPayloadJson = webhookJson,
      providedSignatureHex = validSig,
      bankVerifier = verifier
    )
    assertTrue(dupOk)
    assertTrue(dupMsg.contains("already verified", ignoreCase = true))
  }
}
