package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.util.PasswordHasher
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
    QrScanLogEntity::class,
    SubscriptionPlanEntity::class,
    RestaurantSubscriptionEntity::class,
    SubscriptionPaymentEntity::class,
    SubscriptionInvoiceEntity::class,
    PaymentAuditLogEntity::class
  ],
  version = 11,
  exportSchema = false
)
abstract class ElvoraDatabase : RoomDatabase() {
  abstract fun elvoraDao(): ElvoraDao
  abstract fun saasDao(): SaasDao
  abstract fun qrDao(): QrDao
  abstract fun subscriptionDao(): SubscriptionDao

  companion object {
    @Volatile private var INSTANCE: ElvoraDatabase? = null

    private val MIGRATION_6_7 = object : Migration(6, 7) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE staff ADD COLUMN photoUrl TEXT NOT NULL DEFAULT ''")
      }
    }

    private val MIGRATION_7_8 = object : Migration(7, 8) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE restaurant_tenants ADD COLUMN latitude REAL NOT NULL DEFAULT 27.7116")
        db.execSQL("ALTER TABLE restaurant_tenants ADD COLUMN longitude REAL NOT NULL DEFAULT 85.3156")
        db.execSQL("ALTER TABLE restaurant_tenants ADD COLUMN googleMapsUrl TEXT NOT NULL DEFAULT ''")
      }
    }

    private val MIGRATION_8_9 = object : Migration(8, 9) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS subscription_plans (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, planName TEXT NOT NULL, billingDurationMonths INTEGER NOT NULL, priceNpr REAL NOT NULL, description TEXT NOT NULL, featuresList TEXT NOT NULL, isActive INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS restaurant_subscriptions (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, restaurantId INTEGER NOT NULL, planName TEXT NOT NULL, status TEXT NOT NULL, startDateMillis INTEGER NOT NULL, expiryDateMillis INTEGER NOT NULL, billingDurationMonths INTEGER NOT NULL, priceNpr REAL NOT NULL, autoRenew INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS subscription_payments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, restaurantId INTEGER NOT NULL, restaurantName TEXT NOT NULL, planName TEXT NOT NULL, amountNpr REAL NOT NULL, billingDurationMonths INTEGER NOT NULL, paymentMethod TEXT NOT NULL, transactionReference TEXT NOT NULL, proofImageUrl TEXT NOT NULL, status TEXT NOT NULL, submittedAtMillis INTEGER NOT NULL, verifiedAtMillis INTEGER NOT NULL, adminNotes TEXT NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS subscription_invoices (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, invoiceNumber TEXT NOT NULL, restaurantId INTEGER NOT NULL, restaurantName TEXT NOT NULL, planName TEXT NOT NULL, amountNpr REAL NOT NULL, paymentMethod TEXT NOT NULL, issuedAtMillis INTEGER NOT NULL, expiryDateMillis INTEGER NOT NULL)")
      }
    }

    private val MIGRATION_9_10 = object : Migration(9, 10) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN customerName TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN customerEmail TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN paymentDateTimeMillis INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN proofFileName TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN proofMimeType TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN proofFileHashSha256 TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN receivingAccount TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN bankVerificationRef TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN bankTransactionStatus TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN verifiedAmountNpr REAL NOT NULL DEFAULT 0.0")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN fraudRiskScore INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN fraudFlags TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN webhookVerified INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN verificationSource TEXT NOT NULL DEFAULT 'Pending'")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN requestedNewScreenshot INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE subscription_payments ADD COLUMN emailConfirmationStatus TEXT NOT NULL DEFAULT ''")
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS payment_audit_logs (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            paymentId INTEGER NOT NULL,
            restaurantId INTEGER NOT NULL,
            transactionReference TEXT NOT NULL,
            action TEXT NOT NULL,
            previousStatus TEXT NOT NULL,
            newStatus TEXT NOT NULL,
            actorName TEXT NOT NULL,
            details TEXT NOT NULL,
            timestamp INTEGER NOT NULL
          )
          """.trimIndent()
        )
      }
    }

    val MIGRATION_10_11 = object : Migration(10, 11) {
      override fun migrate(db: SupportSQLiteDatabase) {
        val indexStatements = listOf(
          "CREATE INDEX IF NOT EXISTS `idx_tables_rest_status` ON `tables` (`restaurantId`, `status`)",
          "CREATE INDEX IF NOT EXISTS `idx_menu_rest_cat_avail` ON `menu_items` (`restaurantId`, `category`, `isAvailable`)",
          "CREATE INDEX IF NOT EXISTS `idx_orders_rest_ts_status` ON `orders` (`restaurantId`, `timestamp`, `status`)",
          "CREATE INDEX IF NOT EXISTS `idx_orders_number` ON `orders` (`orderNumber`)",
          "CREATE INDEX IF NOT EXISTS `idx_inventory_name` ON `inventory` (`itemName`)",
          "CREATE INDEX IF NOT EXISTS `idx_inventory_stock` ON `inventory` (`currentStock`, `minStock`)",
          "CREATE INDEX IF NOT EXISTS `idx_recipes_menu_ing` ON `recipes` (`menuName`, `ingredientName`)",
          "CREATE INDEX IF NOT EXISTS `idx_shifts_ts_status` ON `shift_closings` (`timestamp`, `status`)",
          "CREATE INDEX IF NOT EXISTS `idx_waste_date` ON `waste_records` (`date`)",
          "CREATE INDEX IF NOT EXISTS `idx_tx_type_date` ON `transactions` (`type`, `date`)",
          "CREATE INDEX IF NOT EXISTS `idx_customers_name_phone` ON `customers` (`name`, `phone`)",
          "CREATE INDEX IF NOT EXISTS `idx_staff_name_role` ON `staff` (`name`, `role`)",
          "CREATE INDEX IF NOT EXISTS `idx_qr_rest_active` ON `restaurant_qr_codes` (`restaurantId`, `isActive`)",
          "CREATE INDEX IF NOT EXISTS `idx_qr_tokens` ON `restaurant_qr_codes` (`restaurantToken`, `tableToken`)",
          "CREATE INDEX IF NOT EXISTS `idx_qr_table_token` ON `restaurant_qr_codes` (`tableToken`)",
          "CREATE INDEX IF NOT EXISTS `idx_sessions_rest_tbl_status` ON `dining_sessions` (`restaurantId`, `tableNumber`, `status`, `startedAt`)",
          "CREATE INDEX IF NOT EXISTS `idx_cust_orders_rest_created` ON `customer_orders` (`restaurantId`, `createdAt`)",
          "CREATE INDEX IF NOT EXISTS `idx_cust_orders_session` ON `customer_orders` (`sessionId`, `createdAt`)",
          "CREATE INDEX IF NOT EXISTS `idx_cust_orders_pos_id` ON `customer_orders` (`posOrderId`)",
          "CREATE INDEX IF NOT EXISTS `idx_cust_orders_sub_key` ON `customer_orders` (`submissionKey`)",
          "CREATE INDEX IF NOT EXISTS `idx_cust_orders_tbl_status` ON `customer_orders` (`restaurantId`, `tableNumber`, `status`)",
          "CREATE INDEX IF NOT EXISTS `idx_cust_items_order_menu` ON `customer_order_items` (`customerOrderId`, `menuItemId`)",
          "CREATE INDEX IF NOT EXISTS `idx_order_cust_item` ON `order_customizations` (`customerOrderItemId`)",
          "CREATE INDEX IF NOT EXISTS `idx_cust_hist_order_ts` ON `customer_order_status_history` (`customerOrderId`, `timestamp`)",
          "CREATE INDEX IF NOT EXISTS `idx_qr_scans_rest_ts` ON `qr_scan_logs` (`restaurantId`, `scannedAt`)",
          "CREATE INDEX IF NOT EXISTS `idx_qr_scans_code` ON `qr_scan_logs` (`qrCodeId`)",
          "CREATE INDEX IF NOT EXISTS `idx_users_email` ON `tenant_users` (`email`)",
          "CREATE INDEX IF NOT EXISTS `idx_users_phone` ON `tenant_users` (`phone`)",
          "CREATE INDEX IF NOT EXISTS `idx_tenants_owner` ON `restaurant_tenants` (`ownerId`)",
          "CREATE INDEX IF NOT EXISTS `idx_tenants_token` ON `restaurant_tenants` (`restaurantToken`)",
          "CREATE INDEX IF NOT EXISTS `idx_tenants_status` ON `restaurant_tenants` (`subscriptionStatus`)",
          "CREATE INDEX IF NOT EXISTS `idx_sub_plans_name_active` ON `subscription_plans` (`planName`, `isActive`)",
          "CREATE INDEX IF NOT EXISTS `idx_rest_sub_rest_id` ON `restaurant_subscriptions` (`restaurantId`)",
          "CREATE INDEX IF NOT EXISTS `idx_sub_pay_rest_sub` ON `subscription_payments` (`restaurantId`, `submittedAtMillis`)",
          "CREATE INDEX IF NOT EXISTS `idx_sub_pay_status` ON `subscription_payments` (`status`)",
          "CREATE INDEX IF NOT EXISTS `idx_sub_pay_tx_ref` ON `subscription_payments` (`transactionReference`)",
          "CREATE INDEX IF NOT EXISTS `idx_sub_pay_hash` ON `subscription_payments` (`proofFileHashSha256`)",
          "CREATE INDEX IF NOT EXISTS `idx_sub_inv_rest_issued` ON `subscription_invoices` (`restaurantId`, `issuedAtMillis`)",
          "CREATE INDEX IF NOT EXISTS `idx_pay_audit_pay_ts` ON `payment_audit_logs` (`paymentId`, `timestamp`)",
          "CREATE INDEX IF NOT EXISTS `idx_pay_audit_rest_ts` ON `payment_audit_logs` (`restaurantId`, `timestamp`)",
          "CREATE INDEX IF NOT EXISTS `idx_pay_audit_tx_ref` ON `payment_audit_logs` (`transactionReference`)"
        )
        indexStatements.forEach { db.execSQL(it) }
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
              .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
              .addMigrations(MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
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
            populateSubscriptionSeedData(database.subscriptionDao(), database.saasDao())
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
          passwordHash = PasswordHasher.hashPassword("Password123"),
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
          coverImageUrl = "res:img_restaurant_cover",
          latitude = 27.7116,
          longitude = 85.3156,
          googleMapsUrl = "https://www.google.com/maps/search/?api=1&query=27.7116,85.3156"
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
          coverImageUrl = "res:img_restaurant_cover",
          latitude = 28.2096,
          longitude = 83.9595,
          googleMapsUrl = "https://www.google.com/maps/search/?api=1&query=28.2096,83.9595"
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

    suspend fun populateSubscriptionSeedData(subDao: SubscriptionDao, saasDao: SaasDao) {
      val standard = subDao.getPlanByName("Standard")
      if (standard == null) {
        subDao.insertPlan(
          SubscriptionPlanEntity(
            planName = "Standard",
            billingDurationMonths = 6,
            priceNpr = 6580.0,
            description = "Essential POS, QR Digital Menu, Inventory & KDS",
            featuresList = "POS, QR Digital Menu, Inventory Management, KDS, Tables, Staff, Basic Reports",
            isActive = true
          )
        )
        subDao.insertPlan(
          SubscriptionPlanEntity(
            planName = "Standard 12M",
            billingDurationMonths = 12,
            priceNpr = 11999.0,
            description = "Complete Standard Suite for 1 Year (Save 25%)",
            featuresList = "POS, QR Digital Menu, Inventory Management, KDS, Tables, Staff, Basic Reports",
            isActive = true
          )
        )
      }
      val existingAdvanced = subDao.getPlanByName("Advanced")
      if (existingAdvanced == null) {
        subDao.insertPlan(
          SubscriptionPlanEntity(
            planName = "Advanced",
            billingDurationMonths = 12,
            priceNpr = 19999.0,
            description = "Full Advanced Suite: Reports & P&L, Recipe Costing & Waste Analytics",
            featuresList = "Everything in Standard, Advanced Reports & Analytics, Recipe Costing & Auto Stock Deduction, Food Waste & Expiry Analytics, Multi-Period Finance & P&L",
            isActive = true
          )
        )
      }

      val existingSub = subDao.getSubscriptionForRestaurant(1L)
      if (existingSub == null) {
        val now = System.currentTimeMillis()
        val fifteenDays = 15L * 24L * 60L * 60L * 1000L
        subDao.insertSubscription(
          RestaurantSubscriptionEntity(
            restaurantId = 1L,
            planName = "Free Trial",
            status = "Free Trial",
            startDateMillis = now,
            expiryDateMillis = now + fifteenDays,
            billingDurationMonths = 0,
            priceNpr = 0.0,
            autoRenew = false
          )
        )
      }
      val existingSub2 = subDao.getSubscriptionForRestaurant(2L)
      if (existingSub2 == null) {
        val now = System.currentTimeMillis()
        val fifteenDays = 15L * 24L * 60L * 60L * 1000L
        subDao.insertSubscription(
          RestaurantSubscriptionEntity(
            restaurantId = 2L,
            planName = "Free Trial",
            status = "Free Trial",
            startDateMillis = now,
            expiryDateMillis = now + fifteenDays,
            billingDurationMonths = 0,
            priceNpr = 0.0,
            autoRenew = false
          )
        )
      }
    }
  }
}
