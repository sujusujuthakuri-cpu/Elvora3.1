package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
  entities = [
    TableEntity::class,
    MenuItemEntity::class,
    OrderEntity::class,
    InventoryItemEntity::class,
    RecipeItemEntity::class,
    ShiftClosingEntity::class,
    WasteRecordEntity::class,
    TransactionEntity::class,
    CustomerEntity::class,
    StaffEntity::class,
    TenantUserEntity::class,
    RestaurantTenantEntity::class,
    RestaurantQrCodeEntity::class,
    QrDesignEntity::class,
    QrOrderingSettingsEntity::class,
    DiningSessionEntity::class,
    CustomerOrderEntity::class,
    CustomerOrderItemEntity::class,
    OrderCustomizationEntity::class,
    CustomerOrderStatusHistoryEntity::class,
    QrScanLogEntity::class
  ],
  version = 7,
  exportSchema = false
)
abstract class ElvoraDatabase : RoomDatabase() {
  abstract fun elvoraDao(): ElvoraDao
  abstract fun saasDao(): SaasDao
  abstract fun qrDao(): QrDao

  companion object {
    @Volatile private var INSTANCE: ElvoraDatabase? = null

    private val MIGRATION_6_7 = object : Migration(6, 7) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE staff ADD COLUMN photoUrl TEXT NOT NULL DEFAULT ''")
      }
    }

    fun getDatabase(context: Context): ElvoraDatabase {
      return INSTANCE
        ?: synchronized(this) {
          val instance =
            Room.databaseBuilder(
                context.applicationContext,
                ElvoraDatabase::class.java,
                "elvora_database"
              )
              .addMigrations(MIGRATION_6_7)
              .fallbackToDestructiveMigration()
              .addCallback(ElvoraDatabaseCallback())
              .build()
          INSTANCE = instance
          instance
        }
    }

    private class ElvoraDatabaseCallback : RoomDatabase.Callback() {
      override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        INSTANCE?.let { database ->
          CoroutineScope(Dispatchers.IO).launch {
            populateSeedData(database.elvoraDao(), database.saasDao(), database.qrDao())
          }
        }
      }
    }

    suspend fun populateSeedData(dao: ElvoraDao, saasDao: SaasDao, qrDao: QrDao) {
      val ownerId = saasDao.insertUser(
        TenantUserEntity(
          fullName = "Bishwas Ayush",
          email = "bishwasaayush7@gmail.com",
          phone = "9841234567",
          passwordHash = "Password123",
          isVerified = true,
          isSuperAdmin = true
        )
      )

      val rest1Token = "elvora-ktm-01"
      val rest2Token = "elvora-pkr-02"

      val rest1Id = saasDao.insertRestaurant(
        RestaurantTenantEntity(
          ownerId = ownerId,
          restaurantName = "ELVORA Fine Dining & Bar",
          restaurantType = "Restaurant",
          phone = "9841234567",
          email = "bishwasaayush7@gmail.com",
          city = "Kathmandu",
          address = "Durbar Marg, Kathmandu",
          currency = "NPR (Rs.)",
          subscriptionPlan = "Standard",
          subscriptionStatus = "Active",
          restaurantToken = rest1Token,
          coverImageUrl = "res:img_restaurant_cover"
        )
      )
      val rest2Id = saasDao.insertRestaurant(
        RestaurantTenantEntity(
          ownerId = ownerId,
          restaurantName = "ELVORA Lakeside Cafe",
          restaurantType = "Cafe",
          phone = "9841998877",
          email = "lakeside@elvora.com",
          city = "Pokhara",
          address = "Lakeside Road 6, Pokhara",
          currency = "NPR (Rs.)",
          subscriptionPlan = "Professional",
          subscriptionStatus = "Active",
          restaurantToken = rest2Token,
          coverImageUrl = "res:img_restaurant_cover"
        )
      )

      val now = System.currentTimeMillis()
      val r1Tables = DemoDataProvider.demoTables(rest1Id).map { t ->
        val id = dao.insertTable(t)
        t.copy(id = id)
      }
      val r2Tables = DemoDataProvider.demoTables(rest2Id).map { t ->
        val id = dao.insertTable(t)
        t.copy(id = id)
      }

      DemoDataProvider.demoMenuItems().forEach { item ->
        val targetRestId = if (item.restaurantId == 2L) rest2Id else rest1Id
        dao.insertMenuItem(item.copy(restaurantId = targetRestId))
      }
      DemoDataProvider.demoInventory().forEach { dao.insertInventory(it) }
      DemoDataProvider.demoRecipes().forEach { dao.insertRecipe(it) }
      DemoDataProvider.demoOrders(now).forEach { dao.insertOrder(it.copy(restaurantId = rest1Id)) }
      DemoDataProvider.demoTransactions(now).forEach { dao.insertTransaction(it) }
      DemoDataProvider.demoShiftClosings(now).forEach { dao.insertShiftClosing(it) }
      DemoDataProvider.demoWasteRecords(now).forEach { dao.insertWasteRecord(it) }
      DemoDataProvider.demoCustomers().forEach { dao.insertCustomer(it) }
      DemoDataProvider.demoStaff().forEach { dao.insertStaff(it) }

      // Seed QR Designs & Settings for both restaurants
      qrDao.insertOrUpdateQrDesign(DemoDataProvider.demoQrDesign(rest1Id, "ELVORA Fine Dining & Bar"))
      qrDao.insertOrUpdateQrDesign(DemoDataProvider.demoQrDesign(rest2Id, "ELVORA Lakeside Cafe").copy(templateName = "Cafe Style", borderColorHex = "#065F46"))
      qrDao.insertOrUpdateQrSettings(DemoDataProvider.demoQrSettings(rest1Id))
      qrDao.insertOrUpdateQrSettings(DemoDataProvider.demoQrSettings(rest2Id))

      // Seed QR Codes for all tables + Takeaway + Counter for Restaurant 1
      r1Tables.forEach { t ->
        val tNum = t.tableNumber.ifBlank { "T-%02d".format(t.id) }
        val tableToken = "tbl-${tNum.lowercase()}-k8m2"
        qrDao.insertQrCode(
          RestaurantQrCodeEntity(
            restaurantId = rest1Id,
            tableId = t.id,
            tableNumber = tNum,
            tableLabel = t.tableName,
            qrType = "TABLE",
            restaurantToken = rest1Token,
            tableToken = tableToken,
            qrUrl = "https://elvora.com/menu/$rest1Token/$tableToken",
            isActive = true,
            scanCount = if (tNum == "T-01") 14 else if (tNum == "T-02") 9 else 3
          )
        )
      }
      qrDao.insertQrCode(
        RestaurantQrCodeEntity(
          restaurantId = rest1Id,
          tableId = null,
          tableNumber = "TAKEAWAY",
          tableLabel = "Takeaway Pickup",
          qrType = "TAKEAWAY",
          restaurantToken = rest1Token,
          tableToken = "takeaway-ktm01",
          qrUrl = "https://elvora.com/menu/$rest1Token/takeaway-ktm01",
          isActive = true,
          scanCount = 7
        )
      )
      qrDao.insertQrCode(
        RestaurantQrCodeEntity(
          restaurantId = rest1Id,
          tableId = null,
          tableNumber = "COUNTER",
          tableLabel = "Counter Self-Order",
          qrType = "COUNTER",
          restaurantToken = rest1Token,
          tableToken = "counter-ktm01",
          qrUrl = "https://elvora.com/menu/$rest1Token/counter-ktm01",
          isActive = true,
          scanCount = 5
        )
      )
      // Seed 1 QR for Restaurant 2 so multi-tenant testing works out of box
      r2Tables.firstOrNull()?.let { t ->
        val tableToken = "tbl-${t.tableNumber.lowercase()}-p9r1"
        qrDao.insertQrCode(
          RestaurantQrCodeEntity(
            restaurantId = rest2Id,
            tableId = t.id,
            tableNumber = t.tableNumber,
            tableLabel = t.tableName,
            qrType = "TABLE",
            restaurantToken = rest2Token,
            tableToken = tableToken,
            qrUrl = "https://elvora.com/menu/$rest2Token/$tableToken",
            isActive = true
          )
        )
      }

      // Seed 1 demo customer QR order & dining session for immediate live tracking & analytics preview
      val sessionId = qrDao.insertDiningSession(
        DiningSessionEntity(
          sessionCode = "SES-1001",
          restaurantId = rest1Id,
          tableId = r1Tables.getOrNull(1)?.id,
          tableNumber = "T-02",
          qrType = "TABLE",
          qrToken = "tbl-t-02-k8m2",
          guestName = "Sita Sharma",
          status = "Active",
          totalOrdersCount = 1,
          totalAmount = 1242.6
        )
      )
      val posOrderId = dao.insertOrder(
        OrderEntity(
          restaurantId = rest1Id,
          orderNumber = "QR-2001",
          orderType = "Dine-in",
          tableName = "T-02 • Table 2",
          customerName = "Sita Sharma",
          itemsSummary = "2x Chicken MoMo (Steam) [Spicy], 1x Iced Caramel Latte [Large]",
          totalAmount = 1045.8,
          tax = 109.2,
          status = "KOT",
          paymentMethod = "Pay at Table",
          timestamp = now - 7L * 60_000L,
          prepDurationMinutes = 12
        )
      )
      val custOrderId = qrDao.insertCustomerOrder(
        CustomerOrderEntity(
          orderNumber = "QR-2001",
          submissionKey = "seed-qr-2001",
          restaurantId = rest1Id,
          sessionId = sessionId,
          posOrderId = posOrderId,
          tableId = r1Tables.getOrNull(1)?.id,
          tableNumber = "T-02",
          orderType = "Dine-in",
          customerName = "Sita Sharma",
          specialInstructions = "Serve hot with extra tomato achar",
          subtotal = 840.0,
          taxAmount = 109.2,
          discountAmount = 0.0,
          serviceChargeAmount = 84.0,
          grandTotal = 1033.2,
          paymentMethod = "Pay at Table",
          paymentStatus = "Unpaid",
          status = "Preparing",
          createdAt = now - 7L * 60_000L,
          updatedAt = now - 4L * 60_000L
        )
      )
      val item1Id = qrDao.insertCustomerOrderItem(
        CustomerOrderItemEntity(
          customerOrderId = custOrderId,
          menuItemId = 1L,
          itemName = "Chicken MoMo (Steam)",
          basePrice = 280.0,
          customizationExtraPrice = 0.0,
          unitTotalPrice = 280.0,
          quantity = 2,
          lineTotal = 560.0
        )
      )
      qrDao.insertOrderCustomization(
        OrderCustomizationEntity(customerOrderItemId = item1Id, optionGroup = "Spice Level", optionName = "Spicy", extraPrice = 0.0)
      )
      val item2Id = qrDao.insertCustomerOrderItem(
        CustomerOrderItemEntity(
          customerOrderId = custOrderId,
          menuItemId = 9L,
          itemName = "Iced Caramel Latte",
          basePrice = 220.0,
          customizationExtraPrice = 60.0,
          unitTotalPrice = 280.0,
          quantity = 1,
          lineTotal = 280.0
        )
      )
      qrDao.insertOrderCustomization(
        OrderCustomizationEntity(customerOrderItemId = item2Id, optionGroup = "Size", optionName = "Large (16 oz)", extraPrice = 60.0)
      )
      qrDao.insertStatusHistory(
        CustomerOrderStatusHistoryEntity(customerOrderId = custOrderId, status = "Order Placed", note = "Placed via Table T-02 QR", updatedBy = "Guest", timestamp = now - 7L * 60_000L)
      )
      qrDao.insertStatusHistory(
        CustomerOrderStatusHistoryEntity(customerOrderId = custOrderId, status = "Order Accepted", note = "Accepted by Cashier", updatedBy = "Staff", timestamp = now - 6L * 60_000L)
      )
      qrDao.insertStatusHistory(
        CustomerOrderStatusHistoryEntity(customerOrderId = custOrderId, status = "Preparing", note = "Sent to Kitchen Display", updatedBy = "Kitchen", timestamp = now - 4L * 60_000L)
      )
      qrDao.insertScanLog(QrScanLogEntity(restaurantId = rest1Id, qrCodeId = 1L, tableNumber = "T-01", qrType = "TABLE", scannedAt = now - 25L * 60_000L))
      qrDao.insertScanLog(QrScanLogEntity(restaurantId = rest1Id, qrCodeId = 2L, tableNumber = "T-02", qrType = "TABLE", scannedAt = now - 8L * 60_000L))
    }
  }
}
