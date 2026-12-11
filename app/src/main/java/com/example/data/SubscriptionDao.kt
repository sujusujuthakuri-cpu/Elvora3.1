package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriptionDao {
  @Query("SELECT * FROM subscription_plans")
  fun getAllPlans(): Flow<List<SubscriptionPlanEntity>>

  @Query("SELECT * FROM subscription_plans WHERE planName = :name LIMIT 1")
  suspend fun getPlanByName(name: String): SubscriptionPlanEntity?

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

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPayment(payment: SubscriptionPaymentEntity): Long

  @Update
  suspend fun updatePayment(payment: SubscriptionPaymentEntity)

  @Query("SELECT * FROM subscription_invoices WHERE restaurantId = :restaurantId ORDER BY issuedAtMillis DESC")
  fun getInvoicesForRestaurant(restaurantId: Long): Flow<List<SubscriptionInvoiceEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertInvoice(invoice: SubscriptionInvoiceEntity): Long
}
