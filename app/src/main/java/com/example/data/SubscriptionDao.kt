package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
  @Query("SELECT * FROM subscription_plans WHERE isActive = 1 ORDER BY priceNpr ASC")
  fun getAllPlans(): Flow<List<SubscriptionPlanEntity>>

  @Query("SELECT * FROM subscription_plans WHERE planName = :name LIMIT 1")
  suspend fun getPlanByName(name: String): SubscriptionPlanEntity?

  @Query("DELETE FROM subscription_plans WHERE planName = :name")
  suspend fun deletePlanByName(name: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlan(plan: SubscriptionPlanEntity): Long

  @Update
  suspend fun updatePlan(plan: SubscriptionPlanEntity)

  @Query("SELECT * FROM restaurant_subscriptions WHERE restaurantId = :restaurantId LIMIT 1")
  suspend fun getSubscriptionForRestaurant(restaurantId: Long): RestaurantSubscriptionEntity?

  @Query("SELECT * FROM restaurant_subscriptions WHERE restaurantId = :restaurantId LIMIT 1")
  fun getSubscriptionFlow(restaurantId: Long): Flow<RestaurantSubscriptionEntity?>

  @Query("SELECT * FROM restaurant_subscriptions")
  fun getAllSubscriptions(): Flow<List<RestaurantSubscriptionEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSubscription(sub: RestaurantSubscriptionEntity): Long

  @Update
  suspend fun updateSubscription(sub: RestaurantSubscriptionEntity)

  @Query("SELECT * FROM subscription_payments ORDER BY submittedAtMillis DESC")
  fun getAllPayments(): Flow<List<SubscriptionPaymentEntity>>

  @Query("SELECT * FROM subscription_payments WHERE restaurantId = :restaurantId ORDER BY submittedAtMillis DESC")
  fun getPaymentsForRestaurant(restaurantId: Long): Flow<List<SubscriptionPaymentEntity>>

  @Query("SELECT * FROM subscription_payments WHERE id = :id LIMIT 1")
  suspend fun getPaymentById(id: Long): SubscriptionPaymentEntity?

  @Query(
    """
    SELECT * FROM subscription_payments
    WHERE UPPER(TRIM(transactionReference)) = UPPER(TRIM(:txRef))
      AND status IN ('Pending Verification', 'Verifying', 'Payment Successful', 'Pending', 'Approved')
    LIMIT 1
    """
  )
  suspend fun getActiveOrPendingPaymentByTransactionRef(txRef: String): SubscriptionPaymentEntity?

  @Query(
    """
    SELECT * FROM subscription_payments
    WHERE UPPER(TRIM(transactionReference)) = UPPER(TRIM(:txRef))
    ORDER BY submittedAtMillis DESC
    LIMIT 1
    """
  )
  suspend fun getLatestPaymentByTransactionRef(txRef: String): SubscriptionPaymentEntity?

  @Query(
    """
    SELECT * FROM subscription_payments
    WHERE proofFileHashSha256 = :hash AND proofFileHashSha256 != ''
    LIMIT 1
    """
  )
  suspend fun getPaymentByProofHash(hash: String): SubscriptionPaymentEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPayment(payment: SubscriptionPaymentEntity): Long

  @Update
  suspend fun updatePayment(payment: SubscriptionPaymentEntity)

  @Query("SELECT * FROM subscription_invoices WHERE restaurantId = :restaurantId ORDER BY issuedAtMillis DESC")
  fun getInvoicesForRestaurant(restaurantId: Long): Flow<List<SubscriptionInvoiceEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInvoice(invoice: SubscriptionInvoiceEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAuditLog(log: PaymentAuditLogEntity): Long

  @Query("SELECT * FROM payment_audit_logs ORDER BY timestamp DESC")
  fun getAllAuditLogs(): Flow<List<PaymentAuditLogEntity>>

  @Query("SELECT * FROM payment_audit_logs ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
  suspend fun getAuditLogsPaged(limit: Int, offset: Int): List<PaymentAuditLogEntity>

  @Query("SELECT * FROM subscription_payments ORDER BY submittedAtMillis DESC LIMIT :limit OFFSET :offset")
  suspend fun getPaymentsPaged(limit: Int, offset: Int): List<SubscriptionPaymentEntity>

  @Query("SELECT * FROM payment_audit_logs WHERE paymentId = :paymentId ORDER BY timestamp DESC")
  fun getAuditLogsForPayment(paymentId: Long): Flow<List<PaymentAuditLogEntity>>

  @Query("SELECT * FROM payment_audit_logs WHERE paymentId = :paymentId ORDER BY timestamp DESC")
  suspend fun getAuditLogsForPaymentOnce(paymentId: Long): List<PaymentAuditLogEntity>
}
