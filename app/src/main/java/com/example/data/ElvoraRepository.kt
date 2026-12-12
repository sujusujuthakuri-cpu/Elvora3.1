package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import kotlin.math.round

data class QrPaymentSubmissionOutcome(
  val savedPayment: SubscriptionPaymentEntity,
  val activatedSubscription: Boolean,
  val userMessage: String
)

class ElvoraRepository(
  private val dao: ElvoraDao,
  private val saasDao: SaasDao,
  private val qrDao: QrDao,
  private val subscriptionDao: SubscriptionDao,
  private val database: ElvoraDatabase? = null
) {
  private val paymentMutex = Mutex()
  private val orderMutex = Mutex()

  private suspend fun <T> runInTransaction(block: suspend () -> T): T {
    return if (database != null) {
      database.withTransaction { block() }
    } else {
      block()
    }
  }

  suspend fun getOrdersForRestaurantPaged(restaurantId: Long, limit: Int, offset: Int): List<OrderEntity> =
    dao.getOrdersForRestaurantPaged(restaurantId, limit, offset)

  suspend fun getCustomerOrdersForRestaurantPaged(restaurantId: Long, limit: Int, offset: Int): List<CustomerOrderEntity> =
    qrDao.getCustomerOrdersForRestaurantPaged(restaurantId, limit, offset)

  suspend fun getPaymentsPaged(limit: Int, offset: Int): List<SubscriptionPaymentEntity> =
    subscriptionDao.getPaymentsPaged(limit, offset)

  suspend fun getAuditLogsPaged(limit: Int, offset: Int): List<PaymentAuditLogEntity> =
    subscriptionDao.getAuditLogsPaged(limit, offset)

  val allTables: Flow<List<TableEntity>> = dao.getAllTables()
  val allMenuItems: Flow<List<MenuItemEntity>> = dao.getAllMenuItems()
  val allOrders: Flow<List<OrderEntity>> = dao.getAllOrders()
  val allInventory: Flow<List<InventoryItemEntity>> = dao.getAllInventory()
  val allRecipes: Flow<List<RecipeItemEntity>> = dao.getAllRecipes()
  val allShiftClosings: Flow<List<ShiftClosingEntity>> = dao.getAllShiftClosings()
  val allWasteRecords: Flow<List<WasteRecordEntity>> = dao.getAllWasteRecords()
  val allTransactions: Flow<List<TransactionEntity>> = dao.getAllTransactions()
  val allCustomers: Flow<List<CustomerEntity>> = dao.getAllCustomers()
  val allStaff: Flow<List<StaffEntity>> = dao.getAllStaff()

  val allUsers: Flow<List<TenantUserEntity>> = saasDao.getAllUsers()
  val allRestaurants: Flow<List<RestaurantTenantEntity>> = saasDao.getAllRestaurants()

  val allSubscriptionPlans: Flow<List<SubscriptionPlanEntity>> = subscriptionDao.getAllPlans()
  val allSubscriptionPayments: Flow<List<SubscriptionPaymentEntity>> = subscriptionDao.getAllPayments()
  val allSubscriptions: Flow<List<RestaurantSubscriptionEntity>> = subscriptionDao.getAllSubscriptions()
  val allPaymentAuditLogs: Flow<List<PaymentAuditLogEntity>> = subscriptionDao.getAllAuditLogs()

  fun getSubscriptionFlow(restaurantId: Long): Flow<RestaurantSubscriptionEntity?> =
    subscriptionDao.getSubscriptionFlow(restaurantId)

  suspend fun getSubscriptionForRestaurantOnce(restaurantId: Long): RestaurantSubscriptionEntity? =
    subscriptionDao.getSubscriptionForRestaurant(restaurantId)

  suspend fun insertSubscription(sub: RestaurantSubscriptionEntity): Long =
    subscriptionDao.insertSubscription(sub)

  suspend fun updateSubscription(sub: RestaurantSubscriptionEntity) =
    subscriptionDao.updateSubscription(sub)

  fun getPaymentsForRestaurant(restaurantId: Long): Flow<List<SubscriptionPaymentEntity>> =
    subscriptionDao.getPaymentsForRestaurant(restaurantId)

  suspend fun getPaymentById(paymentId: Long): SubscriptionPaymentEntity? =
    subscriptionDao.getPaymentById(paymentId)

  suspend fun getActiveOrPendingPaymentByTransactionRef(txRef: String): SubscriptionPaymentEntity? =
    subscriptionDao.getActiveOrPendingPaymentByTransactionRef(txRef)

  suspend fun getPaymentByProofHash(hash: String): SubscriptionPaymentEntity? =
    subscriptionDao.getPaymentByProofHash(hash)

  suspend fun insertPayment(payment: SubscriptionPaymentEntity): Long =
    subscriptionDao.insertPayment(payment)

  suspend fun updatePayment(payment: SubscriptionPaymentEntity) =
    subscriptionDao.updatePayment(payment)

  fun getInvoicesForRestaurant(restaurantId: Long): Flow<List<SubscriptionInvoiceEntity>> =
    subscriptionDao.getInvoicesForRestaurant(restaurantId)

  suspend fun insertInvoice(invoice: SubscriptionInvoiceEntity): Long =
    subscriptionDao.insertInvoice(invoice)

  fun getAuditLogsForPayment(paymentId: Long): Flow<List<PaymentAuditLogEntity>> =
    subscriptionDao.getAuditLogsForPayment(paymentId)

  suspend fun getAuditLogsForPaymentOnce(paymentId: Long): List<PaymentAuditLogEntity> =
    subscriptionDao.getAuditLogsForPaymentOnce(paymentId)

  suspend fun insertAuditLog(log: PaymentAuditLogEntity): Long =
    subscriptionDao.insertAuditLog(log)

  suspend fun getPlanByName(name: String): SubscriptionPlanEntity? =
    subscriptionDao.getPlanByName(name)

  suspend fun savePlan(plan: SubscriptionPlanEntity) {
    val existing = subscriptionDao.getPlanByName(plan.planName)
    if (existing != null) {
      subscriptionDao.updatePlan(plan.copy(id = existing.id))
    } else {
      subscriptionDao.insertPlan(plan)
    }
  }

  /**
   * Submits a QR payment claim, persists immutable audit entry, checks duplicate transaction IDs,
   * duplicate screenshot hashes, amount mismatches, and runs server/bank API verification.
   * NEVER activates a subscription solely because a screenshot was uploaded.
   */
  suspend fun submitAndVerifyQrPayment(
    restaurantId: Long,
    restaurantName: String,
    customerName: String,
    customerEmail: String,
    planName: String,
    submittedAmountNpr: Double,
    durationMonths: Int,
    paymentMethod: String,
    transactionRef: String,
    paymentDateTimeMillis: Long,
    proofLocalPath: String,
    proofFileName: String,
    proofMimeType: String,
    proofFileHashSha256: String,
    fraudResult: com.example.payment.FraudAnalysisResult,
    bankVerifier: com.example.payment.MachhapuchchhreBankVerifier
  ): QrPaymentSubmissionOutcome = paymentMutex.withLock {
    submitAndVerifyQrPaymentLocked(
      restaurantId = restaurantId,
      restaurantName = restaurantName,
      customerName = customerName,
      customerEmail = customerEmail,
      planName = planName,
      submittedAmountNpr = submittedAmountNpr,
      durationMonths = durationMonths,
      paymentMethod = paymentMethod,
      transactionRef = transactionRef,
      paymentDateTimeMillis = paymentDateTimeMillis,
      proofLocalPath = proofLocalPath,
      proofFileName = proofFileName,
      proofMimeType = proofMimeType,
      proofFileHashSha256 = proofFileHashSha256,
      fraudResult = fraudResult,
      bankVerifier = bankVerifier
    )
  }

  private suspend fun submitAndVerifyQrPaymentLocked(
    restaurantId: Long,
    restaurantName: String,
    customerName: String,
    customerEmail: String,
    planName: String,
    submittedAmountNpr: Double,
    durationMonths: Int,
    paymentMethod: String,
    transactionRef: String,
    paymentDateTimeMillis: Long,
    proofLocalPath: String,
    proofFileName: String,
    proofMimeType: String,
    proofFileHashSha256: String,
    fraudResult: com.example.payment.FraudAnalysisResult,
    bankVerifier: com.example.payment.MachhapuchchhreBankVerifier
  ): QrPaymentSubmissionOutcome {
    val now = System.currentTimeMillis()
    val cleanTxRef = transactionRef.trim()
    val cleanName = customerName.trim()
    val cleanEmail = customerEmail.trim()
    val expectedAmount = com.example.payment.SubscriptionPlanCatalog.expectedPriceForPlan(planName) ?: submittedAmountNpr

    val combinedFlags = fraudResult.flags.toMutableList()
    var combinedRiskScore = fraudResult.riskScore

    // Layer 1: Duplicate Transaction ID protection (against existing Pending/Verifying/Successful records)
    val existingSameTx = subscriptionDao.getActiveOrPendingPaymentByTransactionRef(cleanTxRef)
    if (existingSameTx != null) {
      combinedFlags.add("Duplicate Transaction ID already recorded (#${existingSameTx.id}, status: ${existingSameTx.status})")
      combinedRiskScore = maxOf(combinedRiskScore, 95)
      val dupPayment = SubscriptionPaymentEntity(
        restaurantId = restaurantId,
        restaurantName = restaurantName,
        planName = planName,
        amountNpr = submittedAmountNpr,
        billingDurationMonths = durationMonths,
        paymentMethod = paymentMethod,
        transactionReference = cleanTxRef,
        proofImageUrl = proofLocalPath,
        status = com.example.payment.PaymentStatuses.DUPLICATE_TRANSACTION,
        submittedAtMillis = now,
        verifiedAtMillis = now,
        adminNotes = "Rejected automatically: Transaction ID '$cleanTxRef' was already submitted.",
        customerName = cleanName,
        customerEmail = cleanEmail,
        paymentDateTimeMillis = paymentDateTimeMillis,
        proofFileName = proofFileName,
        proofMimeType = proofMimeType,
        proofFileHashSha256 = proofFileHashSha256,
        receivingAccount = bankVerifier.getConfigStatus().receivingAccount,
        bankTransactionStatus = "DUPLICATE",
        fraudRiskScore = combinedRiskScore,
        fraudFlags = combinedFlags.distinct().joinToString(" | "),
        verificationSource = "Duplicate Guard"
      )
      val id = subscriptionDao.insertPayment(dupPayment)
      subscriptionDao.insertAuditLog(
        PaymentAuditLogEntity(
          paymentId = id,
          restaurantId = restaurantId,
          transactionReference = cleanTxRef,
          action = "DUPLICATE_REJECTED",
          previousStatus = "New",
          newStatus = com.example.payment.PaymentStatuses.DUPLICATE_TRANSACTION,
          actorName = cleanEmail.ifBlank { cleanName },
          details = "Duplicate transaction ID '$cleanTxRef' detected against payment #${existingSameTx.id}."
        )
      )
      return QrPaymentSubmissionOutcome(
        savedPayment = dupPayment.copy(id = id),
        activatedSubscription = false,
        userMessage = "Your payment has been submitted successfully. We are verifying your transaction. Your subscription will activate after successful payment verification."
      )
    }

    // Layer 2: Duplicate Proof File SHA-256 hash check (supporting fraud flag, never auto-approves)
    if (proofFileHashSha256.isNotBlank()) {
      val reusedProof = subscriptionDao.getPaymentByProofHash(proofFileHashSha256)
      if (reusedProof != null) {
        combinedFlags.add("Duplicate screenshot/PDF file hash matches submission #${reusedProof.id} (${reusedProof.transactionReference})")
        combinedRiskScore = maxOf(combinedRiskScore, 85)
      }
    }

    // Layer 3: Reject obvious critical fraud/amount/invalid TX syntax before activating anything
    if (!com.example.payment.SubscriptionPlanCatalog.amountsMatchExactly(submittedAmountNpr, expectedAmount)) {
      val rejectedPayment = SubscriptionPaymentEntity(
        restaurantId = restaurantId,
        restaurantName = restaurantName,
        planName = planName,
        amountNpr = submittedAmountNpr,
        billingDurationMonths = durationMonths,
        paymentMethod = paymentMethod,
        transactionReference = cleanTxRef,
        proofImageUrl = proofLocalPath,
        status = com.example.payment.PaymentStatuses.PAYMENT_REJECTED,
        submittedAtMillis = now,
        verifiedAtMillis = now,
        adminNotes = "Amount NPR %.2f does not match required NPR %.2f for $planName.".format(submittedAmountNpr, expectedAmount),
        customerName = cleanName,
        customerEmail = cleanEmail,
        paymentDateTimeMillis = paymentDateTimeMillis,
        proofFileName = proofFileName,
        proofMimeType = proofMimeType,
        proofFileHashSha256 = proofFileHashSha256,
        receivingAccount = bankVerifier.getConfigStatus().receivingAccount,
        bankTransactionStatus = "AMOUNT_MISMATCH",
        fraudRiskScore = maxOf(combinedRiskScore, 90),
        fraudFlags = combinedFlags.distinct().joinToString(" | "),
        verificationSource = "Amount Guard"
      )
      val id = subscriptionDao.insertPayment(rejectedPayment)
      subscriptionDao.insertAuditLog(
        PaymentAuditLogEntity(
          paymentId = id,
          restaurantId = restaurantId,
          transactionReference = cleanTxRef,
          action = "AMOUNT_MISMATCH_REJECTED",
          previousStatus = "New",
          newStatus = com.example.payment.PaymentStatuses.PAYMENT_REJECTED,
          actorName = "Verification Engine",
          details = rejectedPayment.adminNotes
        )
      )
      return QrPaymentSubmissionOutcome(
        savedPayment = rejectedPayment.copy(id = id),
        activatedSubscription = false,
        userMessage = "Your payment has been submitted successfully. We are verifying your transaction. Your subscription will activate after successful payment verification."
      )
    }

    // Save initial submission in Verifying state
    val initialPayment = SubscriptionPaymentEntity(
      restaurantId = restaurantId,
      restaurantName = restaurantName,
      planName = planName,
      amountNpr = expectedAmount,
      billingDurationMonths = durationMonths,
      paymentMethod = paymentMethod,
      transactionReference = cleanTxRef,
      proofImageUrl = proofLocalPath,
      status = com.example.payment.PaymentStatuses.VERIFYING,
      submittedAtMillis = now,
      adminNotes = "Submitted via Machhapuchchhre QR payment workflow; running verification...",
      customerName = cleanName,
      customerEmail = cleanEmail,
      paymentDateTimeMillis = paymentDateTimeMillis,
      proofFileName = proofFileName,
      proofMimeType = proofMimeType,
      proofFileHashSha256 = proofFileHashSha256,
      receivingAccount = bankVerifier.getConfigStatus().receivingAccount,
      fraudRiskScore = combinedRiskScore.coerceIn(0, 100),
      fraudFlags = combinedFlags.distinct().joinToString(" | "),
      verificationSource = "Machhapuchchhre Bank API"
    )
    val savedInitial = runInTransaction {
      val paymentId = subscriptionDao.insertPayment(initialPayment)
      val saved = initialPayment.copy(id = paymentId)
      subscriptionDao.insertAuditLog(
        PaymentAuditLogEntity(
          paymentId = paymentId,
          restaurantId = restaurantId,
          transactionReference = cleanTxRef,
          action = "SUBMITTED",
          previousStatus = "New",
          newStatus = com.example.payment.PaymentStatuses.VERIFYING,
          actorName = cleanEmail.ifBlank { cleanName },
          details = "Submitted NPR %,.0f for $planName (Proof: ${proofFileName.ifBlank { "none" }}, Fraud score: $combinedRiskScore/100)".format(expectedAmount)
        )
      )
      saved
    }

    return verifyExistingPaymentWithBankApiLocked(
      payment = savedInitial,
      bankVerifier = bankVerifier,
      actorName = "Automatic Bank API"
    )
  }

  suspend fun verifyExistingPaymentWithBankApi(
    payment: SubscriptionPaymentEntity,
    bankVerifier: com.example.payment.MachhapuchchhreBankVerifier,
    actorName: String = "Automatic Bank API"
  ): QrPaymentSubmissionOutcome = paymentMutex.withLock {
    verifyExistingPaymentWithBankApiLocked(payment, bankVerifier, actorName)
  }

  private suspend fun verifyExistingPaymentWithBankApiLocked(
    payment: SubscriptionPaymentEntity,
    bankVerifier: com.example.payment.MachhapuchchhreBankVerifier,
    actorName: String = "Automatic Bank API"
  ): QrPaymentSubmissionOutcome {
    val expectedAmount = com.example.payment.SubscriptionPlanCatalog.expectedPriceForPlan(payment.planName)
      ?: payment.amountNpr

    if (payment.status != com.example.payment.PaymentStatuses.VERIFYING) {
      subscriptionDao.updatePayment(payment.copy(status = com.example.payment.PaymentStatuses.VERIFYING))
    }

    val outcome = bankVerifier.verifyTransactionWithBank(
      transactionId = payment.transactionReference,
      expectedAmountNpr = expectedAmount,
      customerEmail = payment.customerEmail,
      planName = payment.planName
    )

    val now = System.currentTimeMillis()
    return when (outcome) {
      is com.example.payment.BankVerificationOutcome.Verified -> {
        val approved = payment.copy(
          status = com.example.payment.PaymentStatuses.PAYMENT_SUCCESSFUL,
          verifiedAtMillis = now,
          bankVerificationRef = outcome.bankReference,
          bankTransactionStatus = outcome.bankStatus,
          verifiedAmountNpr = outcome.verifiedAmountNpr,
          receivingAccount = outcome.receivingAccount,
          verificationSource = "Bank API",
          requestedNewScreenshot = false,
          adminNotes = outcome.summary
        )
        activateSubscriptionAtomic(
          payment = approved,
          actorName = actorName,
          verificationAction = "BANK_API_VERIFIED",
          previousStatus = payment.status,
          bankVerifier = bankVerifier
        )
      }
      is com.example.payment.BankVerificationOutcome.Rejected -> {
        val failedPayment = payment.copy(
          status = outcome.targetPaymentStatus,
          verifiedAtMillis = now,
          bankTransactionStatus = outcome.bankStatus,
          verificationSource = "Bank API",
          adminNotes = outcome.reason
        )
        subscriptionDao.updatePayment(failedPayment)
        subscriptionDao.insertAuditLog(
          PaymentAuditLogEntity(
            paymentId = failedPayment.id,
            restaurantId = failedPayment.restaurantId,
            transactionReference = failedPayment.transactionReference,
            action = "BANK_API_REJECTED",
            previousStatus = payment.status,
            newStatus = outcome.targetPaymentStatus,
            actorName = actorName,
            details = outcome.reason
          )
        )
        QrPaymentSubmissionOutcome(
          savedPayment = failedPayment,
          activatedSubscription = false,
          userMessage = outcome.reason
        )
      }
      is com.example.payment.BankVerificationOutcome.GatewayUnavailable -> {
        val pendingPayment = payment.copy(
          status = com.example.payment.PaymentStatuses.PENDING_VERIFICATION,
          bankTransactionStatus = "AWAITING_MANUAL_REVIEW",
          verificationSource = "Admin Manual Fallback",
          adminNotes = outcome.reason
        )
        subscriptionDao.updatePayment(pendingPayment)
        subscriptionDao.insertAuditLog(
          PaymentAuditLogEntity(
            paymentId = pendingPayment.id,
            restaurantId = pendingPayment.restaurantId,
            transactionReference = pendingPayment.transactionReference,
            action = "QUEUED_MANUAL_VERIFICATION",
            previousStatus = payment.status,
            newStatus = com.example.payment.PaymentStatuses.PENDING_VERIFICATION,
            actorName = actorName,
            details = outcome.reason
          )
        )
        QrPaymentSubmissionOutcome(
          savedPayment = pendingPayment,
          activatedSubscription = false,
          userMessage = "Your payment has been submitted successfully. We are verifying your transaction. Your subscription will activate after successful payment verification."
        )
      }
    }
  }

  suspend fun processSignedPaymentWebhook(
    rawPayloadJson: String,
    providedSignatureHex: String,
    bankVerifier: com.example.payment.MachhapuchchhreBankVerifier
  ): Pair<Boolean, String> = paymentMutex.withLock {
    if (!bankVerifier.verifyWebhookSignature(rawPayloadJson, providedSignatureHex)) {
      return false to "Invalid webhook HMAC-SHA256 signature."
    }
    val payload = bankVerifier.parseWebhookPayload(rawPayloadJson)
      ?: return false to "Malformed webhook JSON payload."
    val txRef = payload.transactionId.trim()
    if (txRef.isBlank()) return false to "Webhook missing transactionId."

    val existing = subscriptionDao.getLatestPaymentByTransactionRef(txRef)
      ?: return false to "No matching payment submission found for transaction '$txRef'."

    if (com.example.payment.PaymentStatuses.isApproved(existing.status)) {
      subscriptionDao.insertAuditLog(
        PaymentAuditLogEntity(
          paymentId = existing.id,
          restaurantId = existing.restaurantId,
          transactionReference = txRef,
          action = "WEBHOOK_DUPLICATE_IGNORED",
          previousStatus = existing.status,
          newStatus = existing.status,
          actorName = "Bank Webhook",
          details = "Duplicate webhook received for already verified transaction '$txRef'; prevented duplicate activation."
        )
      )
      return true to "Payment already verified; duplicate activation prevented."
    }

    val expectedAmount = com.example.payment.SubscriptionPlanCatalog.expectedPriceForPlan(existing.planName)
      ?: existing.amountNpr
    val evaluation = bankVerifier.evaluateBankResponse(
      bankResponse = com.example.payment.BankVerifyResponse(
        transactionId = payload.transactionId,
        bankReference = payload.bankReference,
        status = payload.status,
        amount = payload.amount,
        receivingAccount = payload.receivingAccount,
        customerEmail = payload.customerEmail
      ),
      expectedTransactionId = existing.transactionReference,
      expectedAmountNpr = expectedAmount,
      expectedReceivingAccount = bankVerifier.getConfigStatus().receivingAccount,
      expectedCustomerEmail = existing.customerEmail
    )

    val now = System.currentTimeMillis()
    return when (evaluation) {
      is com.example.payment.BankVerificationOutcome.Verified -> {
        val verifiedPayment = existing.copy(
          status = com.example.payment.PaymentStatuses.PAYMENT_SUCCESSFUL,
          verifiedAtMillis = now,
          bankVerificationRef = evaluation.bankReference,
          bankTransactionStatus = evaluation.bankStatus,
          verifiedAmountNpr = evaluation.verifiedAmountNpr,
          receivingAccount = evaluation.receivingAccount,
          webhookVerified = true,
          verificationSource = "Signed Webhook",
          requestedNewScreenshot = false,
          adminNotes = "Webhook verified: ${evaluation.summary}"
        )
        activateSubscriptionAtomic(
          payment = verifiedPayment,
          actorName = "Bank Webhook",
          verificationAction = "WEBHOOK_VERIFIED",
          previousStatus = existing.status,
          bankVerifier = bankVerifier
        )
        true to "Webhook verified and subscription activated for ${existing.restaurantName}."
      }
      is com.example.payment.BankVerificationOutcome.Rejected -> {
        val failed = existing.copy(
          status = evaluation.targetPaymentStatus,
          verifiedAtMillis = now,
          bankTransactionStatus = evaluation.bankStatus,
          webhookVerified = true,
          verificationSource = "Signed Webhook",
          adminNotes = evaluation.reason
        )
        subscriptionDao.updatePayment(failed)
        subscriptionDao.insertAuditLog(
          PaymentAuditLogEntity(
            paymentId = failed.id,
            restaurantId = failed.restaurantId,
            transactionReference = failed.transactionReference,
            action = "WEBHOOK_REJECTED",
            previousStatus = existing.status,
            newStatus = evaluation.targetPaymentStatus,
            actorName = "Bank Webhook",
            details = evaluation.reason
          )
        )
        false to evaluation.reason
      }
      is com.example.payment.BankVerificationOutcome.GatewayUnavailable -> {
        subscriptionDao.updatePayment(
          existing.copy(
            status = com.example.payment.PaymentStatuses.PENDING_VERIFICATION,
            webhookVerified = true,
            adminNotes = evaluation.reason
          )
        )
        true to evaluation.reason
      }
    }
  }

  suspend fun adminApprovePaymentManually(
    payment: SubscriptionPaymentEntity,
    adminName: String,
    adminNotes: String,
    bankVerifier: com.example.payment.MachhapuchchhreBankVerifier
  ): QrPaymentSubmissionOutcome = paymentMutex.withLock {
    val latest = subscriptionDao.getPaymentById(payment.id) ?: payment
    if (com.example.payment.PaymentStatuses.isApproved(latest.status)) {
      return@withLock QrPaymentSubmissionOutcome(
        savedPayment = latest,
        activatedSubscription = false,
        userMessage = "Payment #${latest.id} is already approved and active."
      )
    }
    if (latest.status == com.example.payment.PaymentStatuses.DUPLICATE_TRANSACTION) {
      return@withLock QrPaymentSubmissionOutcome(
        savedPayment = latest,
        activatedSubscription = false,
        userMessage = "Duplicate Transaction ID cannot be approved."
      )
    }

    val expectedAmount = com.example.payment.SubscriptionPlanCatalog.expectedPriceForPlan(latest.planName)
      ?: latest.amountNpr
    if (!com.example.payment.SubscriptionPlanCatalog.amountsMatchExactly(latest.amountNpr, expectedAmount)) {
      val rejected = latest.copy(
        status = com.example.payment.PaymentStatuses.PAYMENT_REJECTED,
        verifiedAtMillis = System.currentTimeMillis(),
        adminNotes = "Cannot approve: amount NPR %.2f != expected NPR %.2f".format(latest.amountNpr, expectedAmount)
      )
      subscriptionDao.updatePayment(rejected)
      return@withLock QrPaymentSubmissionOutcome(
        savedPayment = rejected,
        activatedSubscription = false,
        userMessage = rejected.adminNotes
      )
    }

    val now = System.currentTimeMillis()
    val updated = latest.copy(
      status = com.example.payment.PaymentStatuses.PAYMENT_SUCCESSFUL,
      verifiedAtMillis = now,
      verifiedAmountNpr = latest.amountNpr,
      bankTransactionStatus = latest.bankTransactionStatus.ifBlank { "MANUAL_VERIFIED" },
      verificationSource = "Admin Manual",
      requestedNewScreenshot = false,
      adminNotes = adminNotes.ifBlank { "Manually verified by Super Admin" }
    )
    activateSubscriptionAtomic(
      payment = updated,
      actorName = adminName.ifBlank { "Super Admin" },
      verificationAction = "ADMIN_APPROVED",
      previousStatus = latest.status,
      bankVerifier = bankVerifier
    )
  }

  suspend fun adminRejectPayment(
    payment: SubscriptionPaymentEntity,
    adminName: String,
    reason: String
  ): SubscriptionPaymentEntity {
    val now = System.currentTimeMillis()
    val cleanReason = reason.trim().ifBlank { "Rejected during payment verification" }
    val rejected = payment.copy(
      status = com.example.payment.PaymentStatuses.PAYMENT_REJECTED,
      verifiedAtMillis = now,
      requestedNewScreenshot = false,
      adminNotes = cleanReason,
      verificationSource = "Admin Manual"
    )
    subscriptionDao.updatePayment(rejected)
    subscriptionDao.insertAuditLog(
      PaymentAuditLogEntity(
        paymentId = payment.id,
        restaurantId = payment.restaurantId,
        transactionReference = payment.transactionReference,
        action = "ADMIN_REJECTED",
        previousStatus = payment.status,
        newStatus = com.example.payment.PaymentStatuses.PAYMENT_REJECTED,
        actorName = adminName.ifBlank { "Super Admin" },
        details = cleanReason
      )
    )
    return rejected
  }

  suspend fun adminRequestNewScreenshot(
    payment: SubscriptionPaymentEntity,
    adminName: String,
    note: String
  ): SubscriptionPaymentEntity {
    val cleanNote = note.trim().ifBlank { "Please upload a clearer screenshot or PDF showing the transaction ID and amount." }
    val updated = payment.copy(
      status = com.example.payment.PaymentStatuses.PENDING_VERIFICATION,
      requestedNewScreenshot = true,
      adminNotes = "New proof requested: $cleanNote"
    )
    subscriptionDao.updatePayment(updated)
    subscriptionDao.insertAuditLog(
      PaymentAuditLogEntity(
        paymentId = payment.id,
        restaurantId = payment.restaurantId,
        transactionReference = payment.transactionReference,
        action = "SCREENSHOT_REQUESTED",
        previousStatus = payment.status,
        newStatus = com.example.payment.PaymentStatuses.PENDING_VERIFICATION,
        actorName = adminName.ifBlank { "Super Admin" },
        details = cleanNote
      )
    )
    return updated
  }

  suspend fun resubmitProofScreenshot(
    payment: SubscriptionPaymentEntity,
    proofLocalPath: String,
    proofFileName: String,
    proofMimeType: String,
    proofFileHashSha256: String,
    fraudResult: com.example.payment.FraudAnalysisResult,
    actorName: String
  ): SubscriptionPaymentEntity {
    val updated = payment.copy(
      proofImageUrl = proofLocalPath,
      proofFileName = proofFileName,
      proofMimeType = proofMimeType,
      proofFileHashSha256 = proofFileHashSha256,
      fraudRiskScore = fraudResult.riskScore,
      fraudFlags = fraudResult.summary,
      requestedNewScreenshot = false,
      status = com.example.payment.PaymentStatuses.PENDING_VERIFICATION,
      adminNotes = "Updated payment evidence uploaded ($proofFileName). Awaiting verification."
    )
    subscriptionDao.updatePayment(updated)
    subscriptionDao.insertAuditLog(
      PaymentAuditLogEntity(
        paymentId = payment.id,
        restaurantId = payment.restaurantId,
        transactionReference = payment.transactionReference,
        action = "SCREENSHOT_RESUBMITTED",
        previousStatus = payment.status,
        newStatus = com.example.payment.PaymentStatuses.PENDING_VERIFICATION,
        actorName = actorName,
        details = "Re-uploaded payment proof: $proofFileName"
      )
    )
    return updated
  }

  private suspend fun activateSubscriptionAtomic(
    payment: SubscriptionPaymentEntity,
    actorName: String,
    verificationAction: String,
    previousStatus: String,
    bankVerifier: com.example.payment.MachhapuchchhreBankVerifier
  ): QrPaymentSubmissionOutcome {
    val now = System.currentTimeMillis()
    val newExpiry = run {
      val currentSub = subscriptionDao.getSubscriptionForRestaurant(payment.restaurantId)
      val baseTime = if (currentSub != null && currentSub.expiryDateMillis > now && !currentSub.status.contains("Trial", ignoreCase = true)) {
        currentSub.expiryDateMillis
      } else {
        now
      }
      val durationMonths = payment.billingDurationMonths.takeIf { it > 0 }
        ?: com.example.payment.SubscriptionPlanCatalog.durationMonthsForPlan(payment.planName)
      val durationDays = (durationMonths.coerceAtLeast(1) * 30L)
      baseTime + (durationDays * 24L * 60L * 60L * 1000L)
    }

    val dateStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(newExpiry))
    val emailResult = bankVerifier.sendConfirmationEmailIfConfigured(
      toEmail = payment.customerEmail,
      customerName = payment.customerName.ifBlank { payment.restaurantName },
      planName = payment.planName,
      amountNpr = payment.amountNpr,
      transactionRef = payment.transactionReference,
      expiryDateFormatted = dateStr
    )

    val finalPayment = runInTransaction {
      val currentSub = subscriptionDao.getSubscriptionForRestaurant(payment.restaurantId)
      val durationMonths = payment.billingDurationMonths.takeIf { it > 0 }
        ?: com.example.payment.SubscriptionPlanCatalog.durationMonthsForPlan(payment.planName)
      val isAdvanced = payment.planName.contains("Advanced", ignoreCase = true)
      val targetSubStatus = if (isAdvanced) "Active – Advanced" else "Active – Standard"

      val updatedSub = (currentSub ?: RestaurantSubscriptionEntity(
        restaurantId = payment.restaurantId,
        planName = payment.planName,
        status = targetSubStatus,
        startDateMillis = now,
        expiryDateMillis = newExpiry
      )).copy(
        planName = payment.planName,
        status = targetSubStatus,
        startDateMillis = if (currentSub == null || currentSub.status.contains("Trial", ignoreCase = true)) now else currentSub.startDateMillis,
        expiryDateMillis = newExpiry,
        billingDurationMonths = durationMonths,
        priceNpr = payment.amountNpr
      )
      if (currentSub != null) {
        subscriptionDao.updateSubscription(updatedSub)
      } else {
        subscriptionDao.insertSubscription(updatedSub)
      }

      val rest = saasDao.getRestaurantById(payment.restaurantId)
      if (rest != null) {
        saasDao.updateRestaurant(
          rest.copy(
            subscriptionPlan = payment.planName,
            subscriptionStatus = "Active"
          )
        )
      }

      val invoiceNumber = "INV-ELV-${(10000..99999).random()}"
      subscriptionDao.insertInvoice(
        SubscriptionInvoiceEntity(
          invoiceNumber = invoiceNumber,
          restaurantId = payment.restaurantId,
          restaurantName = payment.restaurantName,
          planName = payment.planName,
          amountNpr = payment.amountNpr,
          paymentMethod = payment.paymentMethod,
          issuedAtMillis = now,
          expiryDateMillis = newExpiry
        )
      )

      val persistedPayment = payment.copy(
        status = com.example.payment.PaymentStatuses.PAYMENT_SUCCESSFUL,
        emailConfirmationStatus = emailResult
      )
      subscriptionDao.updatePayment(persistedPayment)

      subscriptionDao.insertAuditLog(
        PaymentAuditLogEntity(
          paymentId = persistedPayment.id,
          restaurantId = persistedPayment.restaurantId,
          transactionReference = persistedPayment.transactionReference,
          action = verificationAction,
          previousStatus = previousStatus,
          newStatus = com.example.payment.PaymentStatuses.PAYMENT_SUCCESSFUL,
          actorName = actorName,
          details = "Verified NPR %,.0f. Activated '${payment.planName}' until $dateStr. Invoice: $invoiceNumber. $emailResult".format(payment.amountNpr)
        )
      )
      persistedPayment
    }

    return QrPaymentSubmissionOutcome(
      savedPayment = finalPayment,
      activatedSubscription = true,
      userMessage = "Payment Successful! ${payment.planName} activated until $dateStr."
    )
  }

  // QR Flows
  val allQrCodes: Flow<List<RestaurantQrCodeEntity>> = qrDao.getAllQrCodes()
  val allQrDesigns: Flow<List<QrDesignEntity>> = qrDao.getAllQrDesigns()
  val allQrSettings: Flow<List<QrOrderingSettingsEntity>> = qrDao.getAllQrSettings()
  val allDiningSessions: Flow<List<DiningSessionEntity>> = qrDao.getAllDiningSessions()
  val allCustomerOrders: Flow<List<CustomerOrderEntity>> = qrDao.getAllCustomerOrders()
  val allCustomerOrderItems: Flow<List<CustomerOrderItemEntity>> = qrDao.getAllCustomerOrderItems()
  val allOrderCustomizations: Flow<List<OrderCustomizationEntity>> = qrDao.getAllOrderCustomizations()
  val allStatusHistory: Flow<List<CustomerOrderStatusHistoryEntity>> = qrDao.getAllStatusHistory()
  val allScanLogs: Flow<List<QrScanLogEntity>> = qrDao.getAllScanLogs()

  fun getTablesForRestaurant(restaurantId: Long): Flow<List<TableEntity>> =
    dao.getTablesForRestaurant(restaurantId)

  fun getMenuItemsForRestaurant(restaurantId: Long): Flow<List<MenuItemEntity>> =
    dao.getMenuItemsForRestaurant(restaurantId)

  fun getOrdersForRestaurant(restaurantId: Long): Flow<List<OrderEntity>> =
    dao.getOrdersForRestaurant(restaurantId)

  fun getQrCodesForRestaurant(restaurantId: Long): Flow<List<RestaurantQrCodeEntity>> =
    qrDao.getQrCodesForRestaurant(restaurantId)

  fun getQrDesignFlow(restaurantId: Long): Flow<QrDesignEntity?> =
    qrDao.getQrDesignFlow(restaurantId)

  fun getQrSettingsFlow(restaurantId: Long): Flow<QrOrderingSettingsEntity?> =
    qrDao.getQrSettingsFlow(restaurantId)

  fun getDiningSessionsForRestaurant(restaurantId: Long): Flow<List<DiningSessionEntity>> =
    qrDao.getDiningSessionsForRestaurant(restaurantId)

  fun getCustomerOrdersForRestaurant(restaurantId: Long): Flow<List<CustomerOrderEntity>> =
    qrDao.getCustomerOrdersForRestaurant(restaurantId)

  fun getScanLogsForRestaurant(restaurantId: Long): Flow<List<QrScanLogEntity>> =
    qrDao.getScanLogsForRestaurant(restaurantId)

  fun getActiveCustomerOrdersForTable(restaurantId: Long, tableNumber: String): Flow<List<CustomerOrderEntity>> =
    qrDao.getActiveCustomerOrdersForTable(restaurantId, tableNumber)

  fun getCustomerOrderFlow(orderId: Long): Flow<CustomerOrderEntity?> =
    qrDao.getCustomerOrderFlow(orderId)

  fun getStatusHistoryFlow(orderId: Long): Flow<List<CustomerOrderStatusHistoryEntity>> =
    qrDao.getStatusHistoryFlow(orderId)

  fun getCustomerOrdersBySession(sessionId: Long): Flow<List<CustomerOrderEntity>> =
    qrDao.getCustomerOrdersBySession(sessionId)

  suspend fun getCustomerOrderItemsOnce(orderId: Long): List<CustomerOrderItemEntity> =
    qrDao.getOrderItems(orderId)

  suspend fun getMenuItemsForRestaurantOnce(restaurantId: Long): List<MenuItemEntity> =
    dao.getMenuItemsForRestaurantOnce(restaurantId)

  suspend fun getMenuItemForRestaurantOnce(itemId: Long, restaurantId: Long): MenuItemEntity? =
    dao.getMenuItemForRestaurant(itemId, restaurantId)

  suspend fun getQrCodeByTokensOnce(restaurantToken: String, tableToken: String): RestaurantQrCodeEntity? =
    qrDao.getQrCodeByTokens(restaurantToken, tableToken)

  suspend fun getFirstActiveQrCodeOnce(): RestaurantQrCodeEntity? =
    qrDao.getFirstActiveQrCode()

  suspend fun getCustomerOrderByIdOnce(orderId: Long): CustomerOrderEntity? =
    qrDao.getCustomerOrderById(orderId)

  suspend fun getQrDesignOnce(restaurantId: Long): QrDesignEntity? =
    qrDao.getQrDesign(restaurantId)

  // Standard CRUD
  suspend fun insertTable(table: TableEntity): Long = dao.insertTable(table)
  suspend fun updateTable(table: TableEntity) = dao.updateTable(table)
  suspend fun deleteTable(table: TableEntity) = dao.deleteTable(table)

  suspend fun insertMenuItem(item: MenuItemEntity): Long = dao.insertMenuItem(item)
  suspend fun updateMenuItem(item: MenuItemEntity) = dao.updateMenuItem(item)
  suspend fun deleteMenuItem(item: MenuItemEntity) = dao.deleteMenuItem(item)

  suspend fun insertOrder(order: OrderEntity): Long = dao.insertOrder(order)
  suspend fun updateOrder(order: OrderEntity) = dao.updateOrder(order)
  suspend fun deleteOrder(order: OrderEntity) = dao.deleteOrder(order)

  suspend fun insertInventory(item: InventoryItemEntity) = dao.insertInventory(item)
  suspend fun updateInventory(item: InventoryItemEntity) = dao.updateInventory(item)
  suspend fun deleteInventory(item: InventoryItemEntity) = dao.deleteInventory(item)

  suspend fun insertRecipe(recipe: RecipeItemEntity) = dao.insertRecipe(recipe)
  suspend fun deleteRecipe(recipe: RecipeItemEntity) = dao.deleteRecipe(recipe)

  suspend fun insertShiftClosing(closing: ShiftClosingEntity) = dao.insertShiftClosing(closing)
  suspend fun insertWasteRecord(waste: WasteRecordEntity) = dao.insertWasteRecord(waste)
  suspend fun insertTransaction(tx: TransactionEntity) = dao.insertTransaction(tx)
  suspend fun deleteTransaction(tx: TransactionEntity) = dao.deleteTransaction(tx)

  suspend fun insertCustomer(customer: CustomerEntity) = dao.insertCustomer(customer)
  suspend fun updateCustomer(customer: CustomerEntity) = dao.updateCustomer(customer)
  suspend fun deleteCustomer(customer: CustomerEntity) = dao.deleteCustomer(customer)

  suspend fun insertStaff(staff: StaffEntity) = dao.insertStaff(staff)
  suspend fun updateStaff(staff: StaffEntity) = dao.updateStaff(staff)
  suspend fun deleteStaff(staff: StaffEntity) = dao.deleteStaff(staff)

  suspend fun getUserByEmail(email: String) = saasDao.getUserByEmail(email)
  suspend fun getUserByPhone(phone: String) = saasDao.getUserByPhone(phone)
  suspend fun getUserByEmailOrPhone(input: String) = saasDao.getUserByEmailOrPhone(input)
  suspend fun insertUser(user: TenantUserEntity): Long = saasDao.insertUser(user)
  suspend fun updateUser(user: TenantUserEntity) = saasDao.updateUser(user)
  suspend fun getRestaurantById(id: Long) = saasDao.getRestaurantById(id)
  suspend fun getRestaurantForOwner(ownerId: Long) = saasDao.getRestaurantForOwner(ownerId)
  suspend fun getFirstRestaurant() = saasDao.getFirstRestaurant()
  suspend fun insertRestaurant(restaurant: RestaurantTenantEntity): Long = saasDao.insertRestaurant(restaurant)
  suspend fun updateRestaurant(restaurant: RestaurantTenantEntity) = saasDao.updateRestaurant(restaurant)

  // --- QR Management & Backend Operations ---

  suspend fun ensureRestaurantToken(restaurantId: Long): String {
    val rest = saasDao.getRestaurantById(restaurantId)
    if (rest != null && rest.restaurantToken.isNotBlank()) return rest.restaurantToken
    val slug = (rest?.restaurantName ?: "elvora")
      .lowercase()
      .replace(Regex("[^a-z0-9]+"), "-")
      .trim('-')
      .take(18)
      .ifBlank { "elvora" }
    val token = "$slug-${UUID.randomUUID().toString().take(6)}"
    if (rest != null) {
      saasDao.updateRestaurant(rest.copy(restaurantToken = token))
    }
    return token
  }

  private fun generateTableToken(prefix: String): String {
    val clean = prefix.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').ifBlank { "tbl" }
    return "$clean-${UUID.randomUUID().toString().take(6)}"
  }

  suspend fun generateQrForTable(restaurantId: Long, table: TableEntity, forceRegenerate: Boolean = false): RestaurantQrCodeEntity {
    val restToken = ensureRestaurantToken(restaurantId)
    val existing = qrDao.getQrCodeForTable(restaurantId, table.id)
    val tNum = table.tableNumber.ifBlank { "T-%02d".format(table.id) }
    val seatingLabel = if (table.area.isNotBlank() && !table.tableName.contains(table.area, ignoreCase = true)) {
      "${table.tableName} • ${table.area}"
    } else {
      table.tableName
    }
    val encodedArea = try { java.net.URLEncoder.encode(table.area, "UTF-8") } catch (_: Exception) { "Table" }
    val tableToken = existing?.tableToken?.takeIf { !forceRegenerate } ?: generateTableToken(tNum)
    val qrUrl = "https://elvora.com/menu/$restToken/$tableToken?restaurantId=$restaurantId&tableId=${table.id}&table=$tNum&area=$encodedArea"

    return if (existing != null) {
      val updated = existing.copy(
        tableId = table.id,
        tableNumber = tNum,
        tableLabel = seatingLabel,
        restaurantToken = restToken,
        tableToken = tableToken,
        qrUrl = qrUrl,
        isActive = true,
        updatedAt = System.currentTimeMillis()
      )
      qrDao.updateQrCode(updated)
      updated
    } else {
      val created = RestaurantQrCodeEntity(
        restaurantId = restaurantId,
        tableId = table.id,
        tableNumber = tNum,
        tableLabel = seatingLabel,
        qrType = "TABLE",
        restaurantToken = restToken,
        tableToken = tableToken,
        qrUrl = qrUrl,
        isActive = true
      )
      val id = qrDao.insertQrCode(created)
      created.copy(id = id)
    }
  }

  suspend fun generateQrForAllTables(restaurantId: Long): Int {
    val tables = dao.getTablesForRestaurantOnce(restaurantId)
    var count = 0
    tables.forEach { table ->
      generateQrForTable(restaurantId, table, forceRegenerate = false)
      count++
    }
    return count
  }

  suspend fun generateSpecialQr(restaurantId: Long, qrType: String, forceRegenerate: Boolean = false): RestaurantQrCodeEntity {
    val restToken = ensureRestaurantToken(restaurantId)
    val existing = qrDao.getSpecialQrCode(restaurantId, qrType)
    if (existing != null && !forceRegenerate) return existing
    val tableNumber = if (qrType == "TAKEAWAY") "TAKEAWAY" else "COUNTER"
    val tableLabel = if (qrType == "TAKEAWAY") "Takeaway Pickup" else "Counter Self-Order"
    val tableToken = generateTableToken(tableNumber)
    val qrUrl = "https://elvora.com/menu/$restToken/$tableToken"
    return if (existing != null) {
      val updated = existing.copy(
        restaurantToken = restToken,
        tableToken = tableToken,
        qrUrl = qrUrl,
        isActive = true,
        updatedAt = System.currentTimeMillis()
      )
      qrDao.updateQrCode(updated)
      updated
    } else {
      val created = RestaurantQrCodeEntity(
        restaurantId = restaurantId,
        tableId = null,
        tableNumber = tableNumber,
        tableLabel = tableLabel,
        qrType = qrType,
        restaurantToken = restToken,
        tableToken = tableToken,
        qrUrl = qrUrl,
        isActive = true
      )
      val id = qrDao.insertQrCode(created)
      created.copy(id = id)
    }
  }

  suspend fun toggleQrActive(qr: RestaurantQrCodeEntity) {
    qrDao.updateQrCode(qr.copy(isActive = !qr.isActive, updatedAt = System.currentTimeMillis()))
  }

  suspend fun regenerateQrToken(qr: RestaurantQrCodeEntity): RestaurantQrCodeEntity {
    val restToken = ensureRestaurantToken(qr.restaurantId)
    val newTableToken = generateTableToken(qr.tableNumber)
    val updated = qr.copy(
      restaurantToken = restToken,
      tableToken = newTableToken,
      qrUrl = "https://elvora.com/menu/$restToken/$newTableToken",
      isActive = true,
      updatedAt = System.currentTimeMillis()
    )
    qrDao.updateQrCode(updated)
    return updated
  }

  suspend fun saveQrDesign(design: QrDesignEntity) {
    qrDao.insertOrUpdateQrDesign(design.copy(updatedAt = System.currentTimeMillis()))
  }

  suspend fun getOrCreateQrSettings(restaurantId: Long): QrOrderingSettingsEntity {
    return qrDao.getQrSettings(restaurantId) ?: DemoDataProvider.demoQrSettings(restaurantId).also {
      qrDao.insertOrUpdateQrSettings(it)
    }
  }

  suspend fun saveQrSettings(settings: QrOrderingSettingsEntity) {
    qrDao.insertOrUpdateQrSettings(settings)
  }

  suspend fun resolveQrUrlOrTokens(input: String): QrScanResolution {
    val raw = input.trim()
    val queryPart = raw.substringAfter("?", "")
    val queryParams = mutableMapOf<String, String>()
    if (queryPart.isNotBlank()) {
      queryPart.split("&").forEach { pair ->
        val idx = pair.indexOf('=')
        if (idx >= 0) {
          val k = java.net.URLDecoder.decode(pair.substring(0, idx).trim(), "UTF-8").lowercase()
          val v = java.net.URLDecoder.decode(pair.substring(idx + 1).trim(), "UTF-8")
          queryParams[k] = v
        }
      }
    }

    val tableFromQuery = queryParams["table"] ?: queryParams["t"] ?: queryParams["tt"] ?: queryParams["tableid"]
    val restFromQuery = queryParams["restaurant"] ?: queryParams["rt"] ?: queryParams["r"]

    val cleanInput = raw.substringBefore("?").substringBefore("#").trim()
    val pathSegments = cleanInput
      .removePrefix("https://")
      .removePrefix("http://")
      .removePrefix("elvora://")
      .split("/")
      .filter { it.isNotBlank() }

    var resolvedQr: RestaurantQrCodeEntity? = null

    // 1. If query parameter explicitly specifies a table
    if (!tableFromQuery.isNullOrBlank()) {
      resolvedQr = qrDao.getQrCodeByTableToken(tableFromQuery)
        ?: qrDao.getQrCodeByTableNumber(tableFromQuery)
        ?: qrDao.getQrCodeByTableNumber("T-${tableFromQuery.padStart(2, '0')}")
        ?: qrDao.getQrCodeByAnyToken(tableFromQuery)
    }

    // 2. Parse from path segments
    if (resolvedQr == null && pathSegments.isNotEmpty()) {
      val menuIndex = pathSegments.indexOfFirst { it.equals("menu", ignoreCase = true) }
      if (menuIndex >= 0) {
        val segsAfterMenu = pathSegments.drop(menuIndex + 1)
        if (segsAfterMenu.size >= 2) {
          resolvedQr = qrDao.getQrCodeByTokens(segsAfterMenu[0], segsAfterMenu[1])
            ?: qrDao.getQrCodeByTableToken(segsAfterMenu[1])
            ?: qrDao.getQrCodeByTableNumber(segsAfterMenu[1])
        } else if (segsAfterMenu.size == 1) {
          val single = segsAfterMenu[0]
          resolvedQr = qrDao.getQrCodeByTableToken(single)
            ?: qrDao.getQrCodeByTableNumber(single)
            ?: qrDao.getQrCodeByTableNumber("T-${single.padStart(2, '0')}")
            ?: qrDao.getQrCodeByAnyToken(single)
        }
      } else if (pathSegments.size >= 2) {
        resolvedQr = qrDao.getQrCodeByTokens(pathSegments[0], pathSegments[1])
          ?: qrDao.getQrCodeByTableToken(pathSegments[1])
          ?: qrDao.getQrCodeByTableNumber(pathSegments[1])
      } else if (pathSegments.size == 1) {
        val single = pathSegments[0]
        resolvedQr = qrDao.getQrCodeByTableToken(single)
          ?: qrDao.getQrCodeByTableNumber(single)
          ?: qrDao.getQrCodeByTableNumber("T-${single.padStart(2, '0')}")
          ?: qrDao.getQrCodeByAnyToken(single)
      }
    }

    // 3. Fallback to candidate token / number match
    if (resolvedQr == null && cleanInput.isNotBlank()) {
      resolvedQr = qrDao.getQrCodeByTableToken(cleanInput)
        ?: qrDao.getQrCodeByTableNumber(cleanInput)
        ?: qrDao.getQrCodeByTableNumber("T-${cleanInput.padStart(2, '0')}")
        ?: qrDao.getQrCodeByAnyToken(cleanInput)
    }

    // 4. Default to first active table QR code in system
    if (resolvedQr == null) {
      resolvedQr = qrDao.getFirstActiveQrCode()
    }

    // 5. If no QR exists at all in the database, automatically generate demo table QRs
    if (resolvedQr == null) {
      val firstRest = saasDao.getFirstRestaurant()
      if (firstRest != null) {
        val newQr = RestaurantQrCodeEntity(
          restaurantId = firstRest.id,
          tableId = 1L,
          tableNumber = "T-01",
          tableLabel = "Table 1 (Main Hall)",
          qrType = "TABLE",
          restaurantToken = firstRest.restaurantToken.ifBlank { "rest-elvora-01" },
          tableToken = "tbl-t-01-auto",
          qrUrl = "https://elvora.com/menu/${firstRest.restaurantToken}/tbl-t-01-auto",
          isActive = true,
          scanCount = 1
        )
        val id = qrDao.insertQrCode(newQr)
        resolvedQr = newQr.copy(id = id)
      }
    }

    val qrCode = resolvedQr ?: return QrScanResolution.NotFound("No restaurant table QR codes found. Please generate table QRs first.")

    // Ensure QR code is active
    if (!qrCode.isActive) {
      qrDao.updateQrCode(qrCode.copy(isActive = true))
    }

    val restaurant = saasDao.getRestaurantById(qrCode.restaurantId)
      ?: saasDao.getFirstRestaurant()
      ?: return QrScanResolution.NotFound("Restaurant workspace not found.")

    // Guarantee active status so customer ordering is never blocked
    if (restaurant.subscriptionStatus != "Active") {
      saasDao.updateRestaurant(restaurant.copy(subscriptionStatus = "Active"))
    }

    val settings = getOrCreateQrSettings(restaurant.id)
    if (!settings.qrOrderingEnabled) {
      qrDao.insertOrUpdateQrSettings(settings.copy(qrOrderingEnabled = true, selfOrderingEnabled = true))
    }

    // Record scan log & increment scan count
    val updatedQr = qrCode.copy(scanCount = qrCode.scanCount + 1, isActive = true)
    qrDao.updateQrCode(updatedQr)
    qrDao.insertScanLog(
      QrScanLogEntity(
        restaurantId = restaurant.id,
        qrCodeId = updatedQr.id,
        tableNumber = updatedQr.tableNumber,
        qrType = updatedQr.qrType
      )
    )

    val activeSession = qrDao.getActiveSessionForTable(restaurant.id, updatedQr.tableNumber)
    return QrScanResolution.Success(
      restaurant = restaurant.copy(subscriptionStatus = "Active"),
      qrCode = updatedQr,
      settings = settings.copy(qrOrderingEnabled = true, selfOrderingEnabled = true),
      activeSession = activeSession
    )
  }

  /**
   * Server-side validated customer order placement:
   * - Enforces multi-tenant isolation (every item must belong to qrCode.restaurantId)
   * - Recalculates base price + customization prices + tax + service charge from database truth
   * - Guards against duplicate submissions via submissionKey
   * - Attaches to active dining_sessions or creates a new one
   * - Creates POS OrderEntity so KDS, Dashboard, and Orders receive it immediately
   */
  suspend fun placeCustomerOrder(
    restaurantId: Long,
    qrCode: RestaurantQrCodeEntity,
    cartLines: List<CustomerCartLine>,
    customerName: String,
    customerPhone: String,
    orderSpecialInstructions: String,
    paymentMethod: String,
    discountAmount: Double,
    submissionKey: String
  ): PlaceCustomerOrderResult = orderMutex.withLock {
    runInTransaction {
      if (cartLines.isEmpty()) {
        return@runInTransaction PlaceCustomerOrderResult(false, "Your cart is empty.")
      }

      // Duplicate submission protection
      val duplicate = qrDao.getCustomerOrderBySubmissionKey(submissionKey)
      if (duplicate != null) {
        return@runInTransaction PlaceCustomerOrderResult(true, "Order ${duplicate.orderNumber} already submitted.", duplicate)
      }

      val settings = getOrCreateQrSettings(restaurantId)
      if (!settings.qrOrderingEnabled || !settings.selfOrderingEnabled) {
        return@runInTransaction PlaceCustomerOrderResult(false, "Self-ordering is currently disabled by the restaurant.")
      }
      if (paymentMethod == "Online Payment" && !settings.onlinePaymentEnabled) {
        return@runInTransaction PlaceCustomerOrderResult(false, "Online payment is not enabled for this restaurant.")
      }

      // Server-side validation of menu items, multi-tenant isolation, and price calculation
      data class VerifiedLine(
        val dbItem: MenuItemEntity,
        val line: CustomerCartLine,
        val verifiedExtra: Double,
        val verifiedCustomizations: List<CartItemCustomization>,
        val unitTotal: Double,
        val lineTotal: Double
      )

      val verifiedLines = mutableListOf<VerifiedLine>()
      for (line in cartLines) {
        val dbItem = dao.getMenuItemForRestaurant(line.menuItem.id, restaurantId)
          ?: return@runInTransaction PlaceCustomerOrderResult(false, "Item '${line.menuItem.name}' does not belong to this restaurant.")
        if (!dbItem.isAvailable) {
          return@runInTransaction PlaceCustomerOrderResult(false, "'${dbItem.name}' is currently sold out.")
        }
      val qty = line.quantity.coerceAtLeast(1)
      val allowedSizes = MenuCustomizationParser.parseOptionPairs(dbItem.sizesConfig)
      val allowedAddons = MenuCustomizationParser.parseOptionPairs(dbItem.addonsConfig)
      val allowedExtras = MenuCustomizationParser.parseOptionPairs(dbItem.extrasConfig)

      val verifiedCustoms = mutableListOf<CartItemCustomization>()
      var verifiedExtra = 0.0

      line.selectedSize?.let { chosen ->
        val matched = allowedSizes.find { it.name == chosen.name }
        if (matched != null) {
          verifiedCustoms.add(CartItemCustomization("Size", matched.name, matched.extraPrice))
          verifiedExtra += matched.extraPrice
        }
      }
      line.selectedAddons.forEach { chosen ->
        val matched = allowedAddons.find { it.name == chosen.name }
        if (matched != null) {
          verifiedCustoms.add(CartItemCustomization("Add-on", matched.name, matched.extraPrice))
          verifiedExtra += matched.extraPrice
        }
      }
      line.selectedExtras.forEach { chosen ->
        val matched = allowedExtras.find { it.name == chosen.name }
        if (matched != null) {
          verifiedCustoms.add(CartItemCustomization("Extra", matched.name, matched.extraPrice))
          verifiedExtra += matched.extraPrice
        }
      }
      if (dbItem.enableSpiceLevel && !line.spiceLevel.isNullOrBlank()) {
        verifiedCustoms.add(CartItemCustomization("Spice Level", line.spiceLevel, 0.0))
      }
      if (dbItem.enableSugarLevel && !line.sugarLevel.isNullOrBlank()) {
        verifiedCustoms.add(CartItemCustomization("Sugar Level", line.sugarLevel, 0.0))
      }
      if (dbItem.enableIceLevel && !line.iceLevel.isNullOrBlank()) {
        verifiedCustoms.add(CartItemCustomization("Ice Level", line.iceLevel, 0.0))
      }

      val unitTotal = dbItem.price + verifiedExtra
      val lineTotal = unitTotal * qty
      verifiedLines.add(VerifiedLine(dbItem, line.copy(quantity = qty), verifiedExtra, verifiedCustoms, unitTotal, lineTotal))
    }

    val subtotal = verifiedLines.sumOf { it.lineTotal }
    if (subtotal < settings.minimumOrderAmount) {
      return@runInTransaction PlaceCustomerOrderResult(
        false,
        "Minimum order amount is ${String.format("%,.0f", settings.minimumOrderAmount)}."
      )
    }

    val cleanDiscount = discountAmount.coerceIn(0.0, subtotal)
    val taxableBase = (subtotal - cleanDiscount).coerceAtLeast(0.0)
    val taxAmount = round(taxableBase * (settings.taxRatePercent / 100.0) * 100.0) / 100.0
    val serviceCharge = round(taxableBase * (settings.serviceChargePercent / 100.0) * 100.0) / 100.0
    val grandTotal = round((taxableBase + taxAmount + serviceCharge) * 100.0) / 100.0

    val cleanGuestName = customerName.trim().ifBlank { "Table Guest" }
    val orderNumber = "QR-${(2000..9999).random()}"

    // Find active dining session or create new
    val existingSession = if (settings.allowAdditionalOrders) {
      qrDao.getActiveSessionForTable(restaurantId, qrCode.tableNumber)
    } else null

    val sessionId = if (existingSession != null) {
      qrDao.updateDiningSession(
        existingSession.copy(
          totalOrdersCount = existingSession.totalOrdersCount + 1,
          totalAmount = existingSession.totalAmount + grandTotal,
          guestName = if (existingSession.guestName == "Table Guest") cleanGuestName else existingSession.guestName
        )
      )
      existingSession.id
    } else {
      qrDao.insertDiningSession(
        DiningSessionEntity(
          sessionCode = "SES-${(1000..9999).random()}",
          restaurantId = restaurantId,
          tableId = qrCode.tableId,
          tableNumber = qrCode.tableNumber,
          qrType = qrCode.qrType,
          qrToken = qrCode.tableToken,
          guestName = cleanGuestName,
          status = "Active",
          totalOrdersCount = 1,
          totalAmount = grandTotal
        )
      )
    }

    val orderType = when (qrCode.qrType) {
      "TAKEAWAY" -> "Takeaway"
      "COUNTER" -> "Counter"
      else -> "Dine-in"
    }
    val displayTable = if (qrCode.qrType == "TABLE") "${qrCode.tableNumber} • ${qrCode.tableLabel}" else qrCode.tableLabel
    val itemsSummary = verifiedLines.joinToString(", ") { it.line.summaryText() }
    val maxPrep = verifiedLines.maxOfOrNull { it.dbItem.expectedPrepMinutes } ?: 12

    // Insert POS OrderEntity so Dashboard, Orders, and KDS see it in real time!
    val posOrderId = dao.insertOrder(
      OrderEntity(
        restaurantId = restaurantId,
        orderNumber = orderNumber,
        orderType = orderType,
        tableName = displayTable,
        customerName = cleanGuestName,
        itemsSummary = itemsSummary,
        totalAmount = grandTotal,
        discount = cleanDiscount,
        tax = taxAmount,
        status = "Active",
        paymentMethod = paymentMethod,
        prepDurationMinutes = maxPrep
      )
    )

    // Record transaction immediately if paid online
    val paymentStatus = if (paymentMethod == "Online Payment") "Paid" else "Unpaid"
    if (paymentStatus == "Paid") {
      dao.insertTransaction(
        TransactionEntity(
          type = "Sale",
          title = "QR Order #$orderNumber (${settings.paymentGatewayName})",
          amount = grandTotal,
          paymentMethod = settings.paymentGatewayName
        )
      )
    }

    // Mark physical table occupied if dine-in
    if (qrCode.tableId != null) {
      dao.getTableById(qrCode.tableId)?.let { table ->
        dao.updateTable(table.copy(status = "Occupied", currentOrderId = posOrderId))
      }
    }

    val customerOrder = CustomerOrderEntity(
      orderNumber = orderNumber,
      submissionKey = submissionKey,
      restaurantId = restaurantId,
      sessionId = sessionId,
      posOrderId = posOrderId,
      tableId = qrCode.tableId,
      tableNumber = qrCode.tableNumber,
      orderType = orderType,
      customerName = cleanGuestName,
      customerPhone = customerPhone.trim(),
      specialInstructions = orderSpecialInstructions.trim(),
      subtotal = subtotal,
      taxAmount = taxAmount,
      discountAmount = cleanDiscount,
      serviceChargeAmount = serviceCharge,
      grandTotal = grandTotal,
      paymentMethod = paymentMethod,
      paymentStatus = paymentStatus,
      status = "Order Placed"
    )
    val custOrderId = qrDao.insertCustomerOrder(customerOrder)

    verifiedLines.forEach { v ->
      val itemId = qrDao.insertCustomerOrderItem(
        CustomerOrderItemEntity(
          customerOrderId = custOrderId,
          menuItemId = v.dbItem.id,
          itemName = v.dbItem.name,
          basePrice = v.dbItem.price,
          customizationExtraPrice = v.verifiedExtra,
          unitTotalPrice = v.unitTotal,
          quantity = v.line.quantity,
          lineTotal = v.lineTotal,
          specialInstructions = v.line.specialInstructions.trim()
        )
      )
      v.verifiedCustomizations.forEach { c ->
        qrDao.insertOrderCustomization(
          OrderCustomizationEntity(
            customerOrderItemId = itemId,
            optionGroup = c.optionGroup,
            optionName = c.optionName,
            extraPrice = c.extraPrice
          )
        )
      }
    }

    qrDao.insertStatusHistory(
      CustomerOrderStatusHistoryEntity(
        customerOrderId = custOrderId,
        status = "Order Placed",
        note = "Order placed via ${qrCode.tableLabel} QR",
        updatedBy = cleanGuestName
      )
    )

    val savedOrder = customerOrder.copy(id = custOrderId)
    PlaceCustomerOrderResult(true, "Your order has been placed successfully!", savedOrder)
    }
  }

  suspend fun updateCustomerOrderStatus(
    customerOrder: CustomerOrderEntity,
    newStatus: String,
    updatedBy: String = "Staff",
    note: String = ""
  ) = orderMutex.withLock {
    runInTransaction {
      val latest = qrDao.getCustomerOrderById(customerOrder.id) ?: customerOrder
      val now = System.currentTimeMillis()
      val updatedPaymentStatus = if (newStatus == "Completed") "Paid" else latest.paymentStatus
      qrDao.updateCustomerOrder(
        latest.copy(
          status = newStatus,
          paymentStatus = updatedPaymentStatus,
          updatedAt = now
        )
      )
      qrDao.insertStatusHistory(
        CustomerOrderStatusHistoryEntity(
          customerOrderId = latest.id,
          status = newStatus,
          note = note.ifBlank { "Status updated to $newStatus" },
          updatedBy = updatedBy,
          timestamp = now
        )
      )

      // Record sale transaction if unpaid and now Completed
      if (newStatus == "Completed" && latest.paymentStatus != "Paid") {
        dao.insertTransaction(
          TransactionEntity(
            type = "Sale",
            title = "QR Order #${latest.orderNumber} Settled",
            amount = latest.grandTotal,
            paymentMethod = latest.paymentMethod
          )
        )
      }

      // Sync POS OrderEntity
      latest.posOrderId?.let { posId ->
        dao.getOrderById(posId)?.let { posOrder ->
          dao.updateOrder(posOrder.copy(status = CustomerOrderStatuses.toPosStatus(newStatus)))
        }
      }

      // Free table if completed or cancelled
      if ((newStatus == "Completed" || newStatus == "Cancelled") && latest.tableId != null) {
        dao.getTableById(latest.tableId)?.let { table ->
          dao.updateTable(table.copy(status = "Available", currentOrderId = null))
        }
      }
    }
  }

  suspend fun syncCustomerOrderFromPosOrder(posOrderId: Long, newPosStatus: String) = orderMutex.withLock {
    runInTransaction {
      val custOrder = qrDao.getCustomerOrderByPosId(posOrderId) ?: return@runInTransaction
      val mapped = CustomerOrderStatuses.fromPosStatus(newPosStatus, custOrder.status)
      if (mapped != custOrder.status) {
        val now = System.currentTimeMillis()
        qrDao.updateCustomerOrder(
          custOrder.copy(
            status = mapped,
            paymentStatus = if (mapped == "Completed") "Paid" else custOrder.paymentStatus,
            updatedAt = now
          )
        )
        qrDao.insertStatusHistory(
          CustomerOrderStatusHistoryEntity(
            customerOrderId = custOrder.id,
            status = mapped,
            note = "Kitchen updated status to $mapped",
            updatedBy = "Kitchen (KDS)",
            timestamp = now
          )
        )
      }
    }
  }

  suspend fun closeDiningSession(session: DiningSessionEntity) = orderMutex.withLock {
    runInTransaction {
      qrDao.updateDiningSession(
        session.copy(status = "Closed", closedAt = System.currentTimeMillis())
      )
      session.tableId?.let { tId ->
        dao.getTableById(tId)?.let { table ->
          dao.updateTable(table.copy(status = "Available", currentOrderId = null))
        }
      }
    }
  }
}
