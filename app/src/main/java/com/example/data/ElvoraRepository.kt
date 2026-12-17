package com.example.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class QrPaymentSubmissionOutcome(
  val savedPayment: SubscriptionPaymentEntity,
  val activatedSubscription: Boolean,
  val userMessage: String
)

class ElvoraRepository(
  private val dao: ElvoraDao,
  private val saasDao: SaasDao,
  private val subscriptionDao: SubscriptionDao,
  private val database: ElvoraDatabase? = null
) {
  private val paymentMutex = Mutex()

  private suspend fun <T> runInTransaction(block: suspend () -> T): T {
    return if (database != null) {
      database.withTransaction { block() }
    } else {
      block()
    }
  }

  suspend fun getOrdersForRestaurantPaged(restaurantId: Long, limit: Int, offset: Int): List<OrderEntity> =
    dao.getOrdersForRestaurantPaged(restaurantId, limit, offset)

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

  fun getTablesForRestaurant(restaurantId: Long): Flow<List<TableEntity>> =
    dao.getTablesForRestaurant(restaurantId)

  fun getMenuItemsForRestaurant(restaurantId: Long): Flow<List<MenuItemEntity>> =
    dao.getMenuItemsForRestaurant(restaurantId)

  fun getOrdersForRestaurant(restaurantId: Long): Flow<List<OrderEntity>> =
    dao.getOrdersForRestaurant(restaurantId)

  suspend fun getMenuItemsForRestaurantOnce(restaurantId: Long): List<MenuItemEntity> =
    dao.getMenuItemsForRestaurantOnce(restaurantId)

  suspend fun getMenuItemForRestaurantOnce(itemId: Long, restaurantId: Long): MenuItemEntity? =
    dao.getMenuItemForRestaurant(itemId, restaurantId)

  fun getQrCodesForRestaurant(restaurantId: Long): Flow<List<QrCodeEntity>> =
    dao.getQrCodesForRestaurant(restaurantId)

  suspend fun getQrCodesForRestaurantOnce(restaurantId: Long): List<QrCodeEntity> =
    dao.getQrCodesForRestaurantOnce(restaurantId)

  suspend fun getQrCodeByToken(qrToken: String): QrCodeEntity? =
    dao.getQrCodeByToken(qrToken)

  suspend fun incrementQrScanStats(qrToken: String, scannedAtMillis: Long = System.currentTimeMillis()) =
    dao.incrementQrScanStats(qrToken, scannedAtMillis)
  suspend fun insertQrCode(qr: QrCodeEntity): Long = dao.insertQrCode(qr)
  suspend fun updateQrCode(qr: QrCodeEntity) = dao.updateQrCode(qr)
  suspend fun deleteQrCode(qr: QrCodeEntity) = dao.deleteQrCode(qr)

  suspend fun getOrderLinkByCloudId(cloudOrderId: String): QrOrderLinkEntity? =
    dao.getOrderLinkByCloudId(cloudOrderId)

  suspend fun getOrderLinkByIdempotencyKey(idempotencyKey: String): QrOrderLinkEntity? =
    dao.getOrderLinkByIdempotencyKey(idempotencyKey)

  suspend fun getOrderLinkByLocalId(localOrderId: Long): QrOrderLinkEntity? =
    dao.getOrderLinkByLocalId(localOrderId)

  val allQrOrderLinks: Flow<List<QrOrderLinkEntity>> = dao.getAllQrOrderLinks()

  suspend fun insertQrOrderLink(link: QrOrderLinkEntity) = dao.insertQrOrderLink(link)

  // Standard CRUD
  suspend fun insertTable(table: TableEntity): Long = dao.insertTable(table)
  suspend fun updateTable(table: TableEntity) = dao.updateTable(table)
  suspend fun deleteTable(table: TableEntity) = dao.deleteTable(table)

  suspend fun insertMenuItem(item: MenuItemEntity): Long = dao.insertMenuItem(item)
  suspend fun updateMenuItem(item: MenuItemEntity) = dao.updateMenuItem(item)
  suspend fun deleteMenuItem(item: MenuItemEntity) = dao.deleteMenuItem(item)

  suspend fun getOrderById(id: Long): OrderEntity? = dao.getOrderById(id)
  suspend fun insertOrder(order: OrderEntity): Long = dao.insertOrder(order)
  suspend fun updateOrder(order: OrderEntity) = dao.updateOrder(order)
  suspend fun deleteOrder(order: OrderEntity) = dao.deleteOrder(order)

  suspend fun insertInventory(item: InventoryItemEntity): Long = dao.insertInventory(item)
  suspend fun updateInventory(item: InventoryItemEntity) = dao.updateInventory(item)
  suspend fun deleteInventory(item: InventoryItemEntity) = dao.deleteInventory(item)

  suspend fun insertRecipe(recipe: RecipeItemEntity) = dao.insertRecipe(recipe)
  suspend fun deleteRecipe(recipe: RecipeItemEntity) = dao.deleteRecipe(recipe)

  suspend fun insertShiftClosing(closing: ShiftClosingEntity) = dao.insertShiftClosing(closing)
  suspend fun insertWasteRecord(waste: WasteRecordEntity) = dao.insertWasteRecord(waste)
  suspend fun insertTransaction(tx: TransactionEntity): Long = dao.insertTransaction(tx)
  suspend fun deleteTransaction(tx: TransactionEntity) = dao.deleteTransaction(tx)

  suspend fun insertCustomer(customer: CustomerEntity): Long = dao.insertCustomer(customer)
  suspend fun updateCustomer(customer: CustomerEntity) = dao.updateCustomer(customer)
  suspend fun deleteCustomer(customer: CustomerEntity) = dao.deleteCustomer(customer)

  suspend fun insertStaff(staff: StaffEntity): Long = dao.insertStaff(staff)
  suspend fun updateStaff(staff: StaffEntity) = dao.updateStaff(staff)
  suspend fun deleteStaff(staff: StaffEntity) = dao.deleteStaff(staff)

  suspend fun getUserById(id: Long) = saasDao.getUserById(id)
  suspend fun getUserByEmail(email: String): TenantUserEntity? {
    val clean = email.trim()
    if (clean.isBlank()) return null
    return saasDao.getUserByEmail(clean)
      ?: saasDao.getAllUsersOnce().firstOrNull { it.email.equals(clean, ignoreCase = true) }
  }

  suspend fun getUserByPhone(phone: String): TenantUserEntity? {
    val clean = phone.trim()
    if (clean.isBlank()) return null
    saasDao.getUserByPhone(clean)?.let { return it }
    val digits = clean.filter { it.isDigit() }
    if (digits.length < 7) return null
    return saasDao.getAllUsersOnce().firstOrNull { user ->
      val userDigits = user.phone.filter { it.isDigit() }
      userDigits.isNotEmpty() && (
        userDigits == digits ||
          (digits.length >= 10 && userDigits.length >= 10 && userDigits.takeLast(10) == digits.takeLast(10))
        )
    }
  }

  suspend fun getUserByEmailOrPhone(input: String): TenantUserEntity? {
    val clean = input.trim()
    if (clean.isBlank()) return null
    saasDao.getUserByEmailOrPhone(clean)?.let { return it }
    if (clean.contains("@")) {
      return getUserByEmail(clean)
    }
    return getUserByPhone(clean) ?: getUserByEmail(clean)
  }

  suspend fun insertUser(user: TenantUserEntity): Long = saasDao.insertUser(user)
  suspend fun updateUser(user: TenantUserEntity) = saasDao.updateUser(user)
  suspend fun getRestaurantById(id: Long) = saasDao.getRestaurantById(id)
  suspend fun getRestaurantForOwner(ownerId: Long) = saasDao.getRestaurantForOwner(ownerId)
  suspend fun getFirstRestaurant() = saasDao.getFirstRestaurant()
  suspend fun insertRestaurant(restaurant: RestaurantTenantEntity): Long = saasDao.insertRestaurant(restaurant)
  suspend fun updateRestaurant(restaurant: RestaurantTenantEntity) = saasDao.updateRestaurant(restaurant)
}
