package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface QrDao {
  // QR Codes
  @Query("SELECT * FROM restaurant_qr_codes WHERE restaurantId = :restaurantId ORDER BY id ASC")
  fun getQrCodesForRestaurant(restaurantId: Long): Flow<List<RestaurantQrCodeEntity>>

  @Query("SELECT * FROM restaurant_qr_codes ORDER BY restaurantId ASC, id ASC")
  fun getAllQrCodes(): Flow<List<RestaurantQrCodeEntity>>

  @Query("SELECT * FROM restaurant_qr_codes WHERE restaurantToken = :restaurantToken AND tableToken = :tableToken LIMIT 1")
  suspend fun getQrCodeByTokens(restaurantToken: String, tableToken: String): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE tableToken = :tableToken LIMIT 1")
  suspend fun getQrCodeByTableToken(tableToken: String): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE restaurantId = :restaurantId AND tableId = :tableId LIMIT 1")
  suspend fun getQrCodeForTable(restaurantId: Long, tableId: Long): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE restaurantId = :restaurantId AND qrType = :qrType LIMIT 1")
  suspend fun getSpecialQrCode(restaurantId: Long, qrType: String): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE isActive = 1 ORDER BY id ASC LIMIT 1")
  suspend fun getFirstActiveQrCode(): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE LOWER(tableNumber) = LOWER(:tableNumber) OR LOWER(tableLabel) = LOWER(:tableNumber) LIMIT 1")
  suspend fun getQrCodeByTableNumber(tableNumber: String): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE restaurantId = :restaurantId AND (LOWER(tableNumber) = LOWER(:tableNumber) OR LOWER(tableLabel) = LOWER(:tableNumber)) LIMIT 1")
  suspend fun getQrCodeByRestaurantAndTableNumber(restaurantId: Long, tableNumber: String): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE restaurantToken = :token OR tableToken = :token OR LOWER(tableNumber) = LOWER(:token) LIMIT 1")
  suspend fun getQrCodeByAnyToken(token: String): RestaurantQrCodeEntity?

  @Query("SELECT * FROM restaurant_qr_codes WHERE isActive = 1 ORDER BY id ASC")
  suspend fun getAllActiveQrCodes(): List<RestaurantQrCodeEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertQrCode(qr: RestaurantQrCodeEntity): Long

  @Update
  suspend fun updateQrCode(qr: RestaurantQrCodeEntity)

  @Delete
  suspend fun deleteQrCode(qr: RestaurantQrCodeEntity)

  // QR Design
  @Query("SELECT * FROM qr_designs WHERE restaurantId = :restaurantId LIMIT 1")
  fun getQrDesignFlow(restaurantId: Long): Flow<QrDesignEntity?>

  @Query("SELECT * FROM qr_designs")
  fun getAllQrDesigns(): Flow<List<QrDesignEntity>>

  @Query("SELECT * FROM qr_designs WHERE restaurantId = :restaurantId LIMIT 1")
  suspend fun getQrDesign(restaurantId: Long): QrDesignEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOrUpdateQrDesign(design: QrDesignEntity)

  // QR Ordering Settings
  @Query("SELECT * FROM qr_ordering_settings WHERE restaurantId = :restaurantId LIMIT 1")
  fun getQrSettingsFlow(restaurantId: Long): Flow<QrOrderingSettingsEntity?>

  @Query("SELECT * FROM qr_ordering_settings")
  fun getAllQrSettings(): Flow<List<QrOrderingSettingsEntity>>

  @Query("SELECT * FROM qr_ordering_settings WHERE restaurantId = :restaurantId LIMIT 1")
  suspend fun getQrSettings(restaurantId: Long): QrOrderingSettingsEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOrUpdateQrSettings(settings: QrOrderingSettingsEntity)

  // Dining Sessions
  @Query("SELECT * FROM dining_sessions WHERE restaurantId = :restaurantId ORDER BY startedAt DESC")
  fun getDiningSessionsForRestaurant(restaurantId: Long): Flow<List<DiningSessionEntity>>

  @Query("SELECT * FROM dining_sessions ORDER BY startedAt DESC")
  fun getAllDiningSessions(): Flow<List<DiningSessionEntity>>

  @Query("SELECT * FROM dining_sessions WHERE restaurantId = :restaurantId AND tableNumber = :tableNumber AND status = 'Active' ORDER BY startedAt DESC LIMIT 1")
  suspend fun getActiveSessionForTable(restaurantId: Long, tableNumber: String): DiningSessionEntity?

  @Query("SELECT * FROM dining_sessions WHERE id = :sessionId LIMIT 1")
  suspend fun getDiningSessionById(sessionId: Long): DiningSessionEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertDiningSession(session: DiningSessionEntity): Long

  @Update
  suspend fun updateDiningSession(session: DiningSessionEntity)

  // Customer Orders
  @Query("SELECT * FROM customer_orders WHERE restaurantId = :restaurantId ORDER BY createdAt DESC")
  fun getCustomerOrdersForRestaurant(restaurantId: Long): Flow<List<CustomerOrderEntity>>

  @Query("SELECT * FROM customer_orders WHERE restaurantId = :restaurantId ORDER BY createdAt DESC LIMIT :limit OFFSET :offset")
  suspend fun getCustomerOrdersForRestaurantPaged(restaurantId: Long, limit: Int, offset: Int): List<CustomerOrderEntity>

  @Query("SELECT * FROM customer_orders ORDER BY createdAt DESC")
  fun getAllCustomerOrders(): Flow<List<CustomerOrderEntity>>

  @Query("SELECT * FROM customer_orders WHERE sessionId = :sessionId ORDER BY createdAt DESC")
  fun getCustomerOrdersBySession(sessionId: Long): Flow<List<CustomerOrderEntity>>

  @Query("SELECT * FROM customer_orders WHERE restaurantId = :restaurantId AND tableNumber = :tableNumber AND status != 'Cancelled' ORDER BY createdAt DESC")
  fun getActiveCustomerOrdersForTable(restaurantId: Long, tableNumber: String): Flow<List<CustomerOrderEntity>>

  @Query("SELECT * FROM customer_orders WHERE id = :orderId LIMIT 1")
  fun getCustomerOrderFlow(orderId: Long): Flow<CustomerOrderEntity?>

  @Query("SELECT * FROM customer_orders WHERE id = :orderId LIMIT 1")
  suspend fun getCustomerOrderById(orderId: Long): CustomerOrderEntity?

  @Query("SELECT * FROM customer_orders WHERE posOrderId = :posOrderId LIMIT 1")
  suspend fun getCustomerOrderByPosId(posOrderId: Long): CustomerOrderEntity?

  @Query("SELECT * FROM customer_orders WHERE submissionKey = :submissionKey LIMIT 1")
  suspend fun getCustomerOrderBySubmissionKey(submissionKey: String): CustomerOrderEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomerOrder(order: CustomerOrderEntity): Long

  @Update
  suspend fun updateCustomerOrder(order: CustomerOrderEntity)

  // Customer Order Items & Customizations
  @Query("SELECT * FROM customer_order_items WHERE customerOrderId = :orderId")
  fun getOrderItemsFlow(orderId: Long): Flow<List<CustomerOrderItemEntity>>

  @Query("SELECT * FROM customer_order_items")
  fun getAllCustomerOrderItems(): Flow<List<CustomerOrderItemEntity>>

  @Query("SELECT * FROM customer_order_items WHERE customerOrderId = :orderId")
  suspend fun getOrderItems(orderId: Long): List<CustomerOrderItemEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertCustomerOrderItem(item: CustomerOrderItemEntity): Long

  @Query("SELECT * FROM order_customizations")
  fun getAllOrderCustomizations(): Flow<List<OrderCustomizationEntity>>

  @Query("SELECT * FROM order_customizations WHERE customerOrderItemId = :orderItemId")
  suspend fun getCustomizationsForItem(orderItemId: Long): List<OrderCustomizationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertOrderCustomization(customization: OrderCustomizationEntity): Long

  // Status History
  @Query("SELECT * FROM customer_order_status_history WHERE customerOrderId = :orderId ORDER BY timestamp ASC")
  fun getStatusHistoryFlow(orderId: Long): Flow<List<CustomerOrderStatusHistoryEntity>>

  @Query("SELECT * FROM customer_order_status_history ORDER BY timestamp ASC")
  fun getAllStatusHistory(): Flow<List<CustomerOrderStatusHistoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertStatusHistory(history: CustomerOrderStatusHistoryEntity): Long

  // Scan Logs
  @Query("SELECT * FROM qr_scan_logs WHERE restaurantId = :restaurantId ORDER BY scannedAt DESC")
  fun getScanLogsForRestaurant(restaurantId: Long): Flow<List<QrScanLogEntity>>

  @Query("SELECT * FROM qr_scan_logs ORDER BY scannedAt DESC")
  fun getAllScanLogs(): Flow<List<QrScanLogEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertScanLog(log: QrScanLogEntity): Long
}
