package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ElvoraDao {
  // Tables
  @Query("SELECT * FROM tables") fun getAllTables(): Flow<List<TableEntity>>
  @Query("SELECT * FROM tables WHERE restaurantId = :restaurantId") fun getTablesForRestaurant(restaurantId: Long): Flow<List<TableEntity>>
  @Query("SELECT * FROM tables WHERE restaurantId = :restaurantId") suspend fun getTablesForRestaurantOnce(restaurantId: Long): List<TableEntity>
  @Query("SELECT * FROM tables WHERE id = :id LIMIT 1") suspend fun getTableById(id: Long): TableEntity?
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTable(table: TableEntity): Long
  @Update suspend fun updateTable(table: TableEntity)
  @Delete suspend fun deleteTable(table: TableEntity)

  // Menu Items
  @Query("SELECT * FROM menu_items ORDER BY sortOrder ASC, id ASC") fun getAllMenuItems(): Flow<List<MenuItemEntity>>
  @Query("SELECT * FROM menu_items WHERE restaurantId = :restaurantId ORDER BY sortOrder ASC, id ASC") fun getMenuItemsForRestaurant(restaurantId: Long): Flow<List<MenuItemEntity>>
  @Query("SELECT * FROM menu_items WHERE restaurantId = :restaurantId ORDER BY sortOrder ASC, id ASC") suspend fun getMenuItemsForRestaurantOnce(restaurantId: Long): List<MenuItemEntity>
  @Query("SELECT * FROM menu_items WHERE id = :id AND restaurantId = :restaurantId LIMIT 1") suspend fun getMenuItemForRestaurant(id: Long, restaurantId: Long): MenuItemEntity?
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertMenuItem(item: MenuItemEntity): Long
  @Update suspend fun updateMenuItem(item: MenuItemEntity)
  @Delete suspend fun deleteMenuItem(item: MenuItemEntity)

  // QR Codes
  @Query("SELECT * FROM qr_codes WHERE restaurantId = :restaurantId ORDER BY CASE WHEN qrType = 'RESTAURANT_MENU' THEN 0 ELSE 1 END, id ASC")
  fun getQrCodesForRestaurant(restaurantId: Long): Flow<List<QrCodeEntity>>
  @Query("SELECT * FROM qr_codes WHERE restaurantId = :restaurantId ORDER BY CASE WHEN qrType = 'RESTAURANT_MENU' THEN 0 ELSE 1 END, id ASC")
  suspend fun getQrCodesForRestaurantOnce(restaurantId: Long): List<QrCodeEntity>
  @Query("SELECT * FROM qr_codes WHERE qrToken = :qrToken LIMIT 1")
  suspend fun getQrCodeByToken(qrToken: String): QrCodeEntity?
  @Query("UPDATE qr_codes SET scanCount = scanCount + 1, lastScannedMillis = :scannedAtMillis WHERE qrToken = :qrToken")
  suspend fun incrementQrScanStats(qrToken: String, scannedAtMillis: Long)
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertQrCode(qr: QrCodeEntity): Long
  @Update suspend fun updateQrCode(qr: QrCodeEntity)
  @Delete suspend fun deleteQrCode(qr: QrCodeEntity)

  // QR Order Links
  @Query("SELECT * FROM qr_order_links WHERE cloudOrderId = :cloudOrderId LIMIT 1")
  suspend fun getOrderLinkByCloudId(cloudOrderId: String): QrOrderLinkEntity?
  @Query("SELECT * FROM qr_order_links WHERE idempotencyKey = :idempotencyKey LIMIT 1")
  suspend fun getOrderLinkByIdempotencyKey(idempotencyKey: String): QrOrderLinkEntity?
  @Query("SELECT * FROM qr_order_links WHERE localOrderId = :localOrderId LIMIT 1")
  suspend fun getOrderLinkByLocalId(localOrderId: Long): QrOrderLinkEntity?
  @Query("SELECT * FROM qr_order_links")
  fun getAllQrOrderLinks(): Flow<List<QrOrderLinkEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertQrOrderLink(link: QrOrderLinkEntity)

  // Orders
  @Query("SELECT * FROM orders ORDER BY timestamp DESC") fun getAllOrders(): Flow<List<OrderEntity>>
  @Query("SELECT * FROM orders WHERE restaurantId = :restaurantId ORDER BY timestamp DESC") fun getOrdersForRestaurant(restaurantId: Long): Flow<List<OrderEntity>>
  @Query("SELECT * FROM orders WHERE restaurantId = :restaurantId ORDER BY timestamp DESC LIMIT :limit OFFSET :offset")
  suspend fun getOrdersForRestaurantPaged(restaurantId: Long, limit: Int, offset: Int): List<OrderEntity>
  @Query("SELECT * FROM orders WHERE id = :id LIMIT 1") suspend fun getOrderById(id: Long): OrderEntity?
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertOrder(order: OrderEntity): Long
  @Update suspend fun updateOrder(order: OrderEntity)
  @Delete suspend fun deleteOrder(order: OrderEntity)

  // Inventory
  @Query("SELECT * FROM inventory") fun getAllInventory(): Flow<List<InventoryItemEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertInventory(item: InventoryItemEntity): Long
  @Update suspend fun updateInventory(item: InventoryItemEntity)
  @Delete suspend fun deleteInventory(item: InventoryItemEntity)

  // Recipes (Feature 3)
  @Query("SELECT * FROM recipes") fun getAllRecipes(): Flow<List<RecipeItemEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertRecipe(recipe: RecipeItemEntity)
  @Delete suspend fun deleteRecipe(recipe: RecipeItemEntity)

  // Shift Closings (Feature 2)
  @Query("SELECT * FROM shift_closings ORDER BY timestamp DESC") fun getAllShiftClosings(): Flow<List<ShiftClosingEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertShiftClosing(closing: ShiftClosingEntity)

  // Waste Records (Feature 4)
  @Query("SELECT * FROM waste_records ORDER BY date DESC") fun getAllWasteRecords(): Flow<List<WasteRecordEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertWasteRecord(waste: WasteRecordEntity)

  // Transactions
  @Query("SELECT * FROM transactions ORDER BY date DESC") fun getAllTransactions(): Flow<List<TransactionEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertTransaction(tx: TransactionEntity): Long
  @Delete suspend fun deleteTransaction(tx: TransactionEntity)

  // Customers
  @Query("SELECT * FROM customers") fun getAllCustomers(): Flow<List<CustomerEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertCustomer(customer: CustomerEntity): Long
  @Update suspend fun updateCustomer(customer: CustomerEntity)
  @Delete suspend fun deleteCustomer(customer: CustomerEntity)

  // Staff
  @Query("SELECT * FROM staff") fun getAllStaff(): Flow<List<StaffEntity>>
  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertStaff(staff: StaffEntity): Long
  @Update suspend fun updateStaff(staff: StaffEntity)
  @Delete suspend fun deleteStaff(staff: StaffEntity)
}
