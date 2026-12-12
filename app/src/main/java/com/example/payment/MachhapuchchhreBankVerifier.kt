package com.example.payment

import com.example.BuildConfig
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

data class BankCredentialsConfig(
  val baseUrl: String = BuildConfig.MBL_BANK_API_BASE_URL,
  val merchantId: String = BuildConfig.MBL_MERCHANT_ID,
  val apiKey: String = BuildConfig.MBL_API_KEY,
  val apiSecret: String = BuildConfig.MBL_API_SECRET,
  val receivingAccount: String = BuildConfig.MBL_RECEIVING_ACCOUNT,
  val webhookSecret: String = BuildConfig.MBL_WEBHOOK_SECRET,
  val emailWebhookUrl: String = BuildConfig.CONFIRMATION_EMAIL_WEBHOOK_URL
) {
  companion object {
    fun isConfiguredValue(value: String): Boolean {
      val trimmed = value.trim()
      return trimmed.isNotBlank() &&
        !trimmed.contains("_PLACEHOLDER", ignoreCase = true) &&
        !trimmed.equals("null", ignoreCase = true)
    }
  }

  val isBankApiConfigured: Boolean
    get() = isConfiguredValue(baseUrl) &&
      isConfiguredValue(merchantId) &&
      isConfiguredValue(apiKey) &&
      isConfiguredValue(apiSecret) &&
      isConfiguredValue(receivingAccount)

  val isWebhookSecretConfigured: Boolean
    get() = isConfiguredValue(webhookSecret)

  val isEmailWebhookConfigured: Boolean
    get() = isConfiguredValue(emailWebhookUrl)

  fun statusItems(): List<Pair<String, Boolean>> = listOf(
    "MBL_BANK_API_BASE_URL" to isConfiguredValue(baseUrl),
    "MBL_MERCHANT_ID" to isConfiguredValue(merchantId),
    "MBL_API_KEY" to isConfiguredValue(apiKey),
    "MBL_API_SECRET" to isConfiguredValue(apiSecret),
    "MBL_RECEIVING_ACCOUNT" to isConfiguredValue(receivingAccount),
    "MBL_WEBHOOK_SECRET" to isConfiguredValue(webhookSecret),
    "CONFIRMATION_EMAIL_WEBHOOK_URL" to isConfiguredValue(emailWebhookUrl)
  )
}

@JsonClass(generateAdapter = true)
data class BankVerifyRequest(
  val merchantId: String,
  val transactionId: String,
  val expectedAmount: Double,
  val currency: String = "NPR",
  val receivingAccount: String,
  val customerEmail: String,
  val planName: String
)

@JsonClass(generateAdapter = true)
data class BankVerifyResponse(
  val transactionId: String = "",
  val bankReference: String = "",
  val status: String = "",
  val amount: Double = 0.0,
  val currency: String = "NPR",
  val receivingAccount: String = "",
  val customerEmail: String = "",
  val message: String = ""
)

@JsonClass(generateAdapter = true)
data class PaymentWebhookPayload(
  val eventType: String = "PAYMENT_UPDATE",
  val transactionId: String = "",
  val bankReference: String = "",
  val status: String = "",
  val amount: Double = 0.0,
  val receivingAccount: String = "",
  val customerEmail: String = "",
  val timestampMillis: Long = System.currentTimeMillis()
)

interface MachhapuchchhreBankApiService {
  @POST("transactions/verify")
  suspend fun verifyTransaction(
    @Header("X-Merchant-Id") merchantId: String,
    @Header("X-Api-Key") apiKey: String,
    @Header("X-Signature") signature: String,
    @Body request: BankVerifyRequest
  ): Response<BankVerifyResponse>
}

sealed class BankVerificationOutcome {
  data class Verified(
    val bankReference: String,
    val bankStatus: String,
    val verifiedAmountNpr: Double,
    val receivingAccount: String,
    val summary: String
  ) : BankVerificationOutcome()

  data class Rejected(
    val targetPaymentStatus: String,
    val bankStatus: String,
    val reason: String
  ) : BankVerificationOutcome()

  data class GatewayUnavailable(
    val reason: String
  ) : BankVerificationOutcome()
}

class MachhapuchchhreBankVerifier(
  private val config: BankCredentialsConfig = BankCredentialsConfig(),
  private val httpClient: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .build()
) {
  private val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  fun getConfigStatus(): BankCredentialsConfig = config

  fun computeHmacSha256(payload: String, secret: String): String {
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(SecretKeySpec(secret.toByteArray(Charsets.UTF_8), "HmacSHA256"))
    val raw = mac.doFinal(payload.toByteArray(Charsets.UTF_8))
    return raw.joinToString("") { "%02x".format(it) }
  }

  fun verifyWebhookSignature(
    rawJsonPayload: String,
    providedSignatureHex: String,
    secretOverride: String = config.webhookSecret
  ): Boolean {
    if (!BankCredentialsConfig.isConfiguredValue(secretOverride)) return false
    if (providedSignatureHex.isBlank()) return false
    val expected = computeHmacSha256(rawJsonPayload, secretOverride)
    val cleanProvided = providedSignatureHex.removePrefix("sha256=").trim().lowercase(Locale.US)
    return MessageDigest.isEqual(
      expected.toByteArray(Charsets.UTF_8),
      cleanProvided.toByteArray(Charsets.UTF_8)
    )
  }

  fun parseWebhookPayload(rawJson: String): PaymentWebhookPayload? {
    return try {
      moshi.adapter(PaymentWebhookPayload::class.java).fromJson(rawJson)
    } catch (_: Throwable) {
      null
    }
  }

  suspend fun verifyTransactionWithBank(
    transactionId: String,
    expectedAmountNpr: Double,
    customerEmail: String,
    planName: String
  ): BankVerificationOutcome = withContext(Dispatchers.IO) {
    val cleanTx = transactionId.trim()
    if (!PaymentFraudAnalyzer.isValidTransactionReferenceSyntax(cleanTx)) {
      return@withContext BankVerificationOutcome.Rejected(
        targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
        bankStatus = "INVALID_FORMAT",
        reason = "Transaction ID '$cleanTx' failed format validation."
      )
    }

    if (!config.isBankApiConfigured) {
      return@withContext BankVerificationOutcome.GatewayUnavailable(
        "Machhapuchchhre Bank API credentials are not configured in AI Studio Secrets. Queued for Admin Manual Verification."
      )
    }

    return@withContext try {
      val normalizedBase = config.baseUrl.trimEnd('/') + "/"
      val retrofit = Retrofit.Builder()
        .baseUrl(normalizedBase)
        .client(httpClient)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()

      val service = retrofit.create(MachhapuchchhreBankApiService::class.java)
      val payloadObj = BankVerifyRequest(
        merchantId = config.merchantId.trim(),
        transactionId = cleanTx,
        expectedAmount = expectedAmountNpr,
        receivingAccount = config.receivingAccount.trim(),
        customerEmail = customerEmail.trim(),
        planName = planName
      )
      val canonical = "${payloadObj.merchantId}|${payloadObj.transactionId}|${"%.2f".format(Locale.US, payloadObj.expectedAmount)}|${payloadObj.receivingAccount}"
      val signature = computeHmacSha256(canonical, config.apiSecret.trim())

      val response = service.verifyTransaction(
        merchantId = config.merchantId.trim(),
        apiKey = config.apiKey.trim(),
        signature = signature,
        request = payloadObj
      )

      if (!response.isSuccessful) {
        if (response.code() in 500..599) {
          return@withContext BankVerificationOutcome.GatewayUnavailable(
            "Bank verification gateway returned HTTP ${response.code()}. Queued for Admin Manual Verification."
          )
        }
        return@withContext BankVerificationOutcome.Rejected(
          targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
          bankStatus = "HTTP_${response.code()}",
          reason = "Bank verification declined (HTTP ${response.code()})."
        )
      }

      val body = response.body()
        ?: return@withContext BankVerificationOutcome.GatewayUnavailable(
          "Empty response from Machhapuchchhre Bank API. Queued for Admin Manual Verification."
        )

      evaluateBankResponse(
        bankResponse = body,
        expectedTransactionId = cleanTx,
        expectedAmountNpr = expectedAmountNpr,
        expectedReceivingAccount = config.receivingAccount.trim(),
        expectedCustomerEmail = customerEmail.trim()
      )
    } catch (e: Throwable) {
      BankVerificationOutcome.GatewayUnavailable(
        "Machhapuchchhre Bank API unreachable (${e.message ?: "network error"}). Queued for Admin Manual Verification."
      )
    }
  }

  /**
   * Evaluates a bank transaction verification response (also shared by signed webhook processing).
   */
  fun evaluateBankResponse(
    bankResponse: BankVerifyResponse,
    expectedTransactionId: String,
    expectedAmountNpr: Double,
    expectedReceivingAccount: String,
    expectedCustomerEmail: String
  ): BankVerificationOutcome {
    val bankStatus = bankResponse.status.trim().uppercase(Locale.US)
    val returnedTx = bankResponse.transactionId.trim()

    if (returnedTx.isNotBlank() && !returnedTx.equals(expectedTransactionId.trim(), ignoreCase = true)) {
      return BankVerificationOutcome.Rejected(
        targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
        bankStatus = bankStatus.ifBlank { "TX_MISMATCH" },
        reason = "Bank returned transaction ID '$returnedTx' which does not match '$expectedTransactionId'."
      )
    }

    if (bankStatus in setOf("FAILED", "REVERSED", "EXPIRED", "CANCELLED", "INVALID")) {
      return BankVerificationOutcome.Rejected(
        targetPaymentStatus = PaymentStatuses.PAYMENT_FAILED,
        bankStatus = bankStatus,
        reason = bankResponse.message.ifBlank { "Bank reported transaction status: $bankStatus." }
      )
    }

    if (bankStatus == "NOT_FOUND") {
      return BankVerificationOutcome.Rejected(
        targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
        bankStatus = bankStatus,
        reason = "Transaction ID '$expectedTransactionId' was not found in Machhapuchchhre Bank records."
      )
    }

    if (bankStatus == "PENDING" || bankStatus == "PROCESSING") {
      return BankVerificationOutcome.GatewayUnavailable(
        "Bank transaction is still '$bankStatus'. Awaiting confirmation or Admin review."
      )
    }

    if (bankStatus != "SUCCESS") {
      return BankVerificationOutcome.Rejected(
        targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
        bankStatus = bankStatus.ifBlank { "UNKNOWN" },
        reason = "Bank status '$bankStatus' is not SUCCESS."
      )
    }

    if (abs(bankResponse.amount - expectedAmountNpr) >= 0.01) {
      return BankVerificationOutcome.Rejected(
        targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
        bankStatus = "AMOUNT_MISMATCH",
        reason = "Verified bank amount NPR %.2f does not match expected NPR %.2f.".format(
          bankResponse.amount,
          expectedAmountNpr
        )
      )
    }

    if (
      BankCredentialsConfig.isConfiguredValue(expectedReceivingAccount) &&
      bankResponse.receivingAccount.isNotBlank()
    ) {
      val normExpected = expectedReceivingAccount.replace(Regex("[^A-Za-z0-9]"), "").uppercase(Locale.US)
      val normActual = bankResponse.receivingAccount.replace(Regex("[^A-Za-z0-9]"), "").uppercase(Locale.US)
      if (normExpected != normActual) {
        return BankVerificationOutcome.Rejected(
          targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
          bankStatus = "ACCOUNT_MISMATCH",
          reason = "Receiving account '${bankResponse.receivingAccount}' does not match merchant account."
        )
      }
    }

    if (
      expectedCustomerEmail.isNotBlank() &&
      bankResponse.customerEmail.isNotBlank() &&
      !bankResponse.customerEmail.trim().equals(expectedCustomerEmail.trim(), ignoreCase = true)
    ) {
      return BankVerificationOutcome.Rejected(
        targetPaymentStatus = PaymentStatuses.PAYMENT_REJECTED,
        bankStatus = "OWNER_MISMATCH",
        reason = "Transaction belongs to a different account email (${bankResponse.customerEmail})."
      )
    }

    return BankVerificationOutcome.Verified(
      bankReference = bankResponse.bankReference.ifBlank { returnedTx.ifBlank { expectedTransactionId } },
      bankStatus = bankStatus,
      verifiedAmountNpr = bankResponse.amount,
      receivingAccount = bankResponse.receivingAccount.ifBlank { expectedReceivingAccount },
      summary = "Verified via Machhapuchchhre Bank API (NPR %.2f • Ref: %s)".format(
        bankResponse.amount,
        bankResponse.bankReference.ifBlank { expectedTransactionId }
      )
    )
  }

  suspend fun sendConfirmationEmailIfConfigured(
    toEmail: String,
    customerName: String,
    planName: String,
    amountNpr: Double,
    transactionRef: String,
    expiryDateFormatted: String
  ): String = withContext(Dispatchers.IO) {
    if (!config.isEmailWebhookConfigured || toEmail.isBlank()) {
      return@withContext "Email integration not configured (confirmation recorded in app)"
    }
    try {
      val json = """
        {
          "to": "${toEmail.replace("\"", "")}",
          "customerName": "${customerName.replace("\"", "")}",
          "subject": "ELVORA Payment Successful - $planName Subscription Activated",
          "planName": "$planName",
          "amountNpr": $amountNpr,
          "transactionReference": "${transactionRef.replace("\"", "")}",
          "expiresOn": "$expiryDateFormatted"
        }
      """.trimIndent()
      val request = Request.Builder()
        .url(config.emailWebhookUrl.trim())
        .post(json.toRequestBody("application/json; charset=utf-8".toMediaType()))
        .build()
      httpClient.newCall(request).execute().use { resp ->
        if (resp.isSuccessful) {
          "Confirmation email dispatched to $toEmail"
        } else {
          "Confirmation email webhook returned HTTP ${resp.code}"
        }
      }
    } catch (e: Throwable) {
      "Confirmation email pending (${e.message ?: "network error"})"
    }
  }
}
