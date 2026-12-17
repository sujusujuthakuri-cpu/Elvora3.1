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
    SubscriptionPlanEntity::class,
    RestaurantSubscriptionEntity::class,
    SubscriptionPaymentEntity::class,
    SubscriptionInvoiceEntity::class,
    PaymentAuditLogEntity::class,
    QrCodeEntity::class,
    QrOrderLinkEntity::class
  ],
  version = 17,
  exportSchema = false
)
abstract class ElvoraDatabase : RoomDatabase() {
  abstract fun elvoraDao(): ElvoraDao
  abstract fun saasDao(): SaasDao
  abstract fun subscriptionDao(): SubscriptionDao

  companion object {
    @Volatile private var INSTANCE: ElvoraDatabase? = null

    private fun tableColumns(db: SupportSQLiteDatabase, tableName: String): Set<String> {
      val cols = mutableSetOf<String>()
      db.query("PRAGMA table_info(`$tableName`)").use { cursor ->
        val nameIdx = cursor.getColumnIndex("name")
        if (nameIdx >= 0) {
          while (cursor.moveToNext()) {
            cols.add(cursor.getString(nameIdx))
          }
        }
      }
      return cols
    }

    private fun ensureMenuItemsColumns(db: SupportSQLiteDatabase) {
      val cols = tableColumns(db, "menu_items")
      if (cols.isEmpty()) return
      if ("originalPrice" !in cols) {
        db.execSQL("ALTER TABLE menu_items ADD COLUMN originalPrice REAL NOT NULL DEFAULT 0.0")
      }
      if ("offerBadge" !in cols) {
        db.execSQL("ALTER TABLE menu_items ADD COLUMN offerBadge TEXT NOT NULL DEFAULT ''")
      }
      if ("isCombo" !in cols) {
        db.execSQL("ALTER TABLE menu_items ADD COLUMN isCombo INTEGER NOT NULL DEFAULT 0")
      }
      if ("sortOrder" !in cols) {
        db.execSQL("ALTER TABLE menu_items ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
      }
    }

    private fun ensureQrSchemaExact(db: SupportSQLiteDatabase) {
      val expectedQrCols = setOf(
        "id", "restaurantId", "qrToken", "qrType", "tableId",
        "tableNumber", "tableName", "area", "targetUrl",
        "isActive", "createdAtMillis", "updatedAtMillis"
      )
      val currentQrCols = tableColumns(db, "qr_codes")
      if (currentQrCols.isNotEmpty() && currentQrCols != expectedQrCols) {
        db.execSQL("DROP TABLE IF EXISTS `qr_codes`")
      }
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `qr_codes` (
          `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
          `restaurantId` INTEGER NOT NULL,
          `qrToken` TEXT NOT NULL,
          `qrType` TEXT NOT NULL,
          `tableId` INTEGER NOT NULL,
          `tableNumber` TEXT NOT NULL,
          `tableName` TEXT NOT NULL,
          `area` TEXT NOT NULL,
          `targetUrl` TEXT NOT NULL,
          `isActive` INTEGER NOT NULL,
          `createdAtMillis` INTEGER NOT NULL,
          `updatedAtMillis` INTEGER NOT NULL
        )
        """.trimIndent()
      )
      db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qr_rest_active` ON `qr_codes` (`restaurantId`, `isActive`)")
      db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `idx_qr_token` ON `qr_codes` (`qrToken`)")

      val expectedLinkCols = setOf("localOrderId", "cloudOrderId", "restaurantToken")
      val currentLinkCols = tableColumns(db, "qr_order_links")
      if (currentLinkCols.isNotEmpty() && currentLinkCols != expectedLinkCols) {
        db.execSQL("DROP TABLE IF EXISTS `qr_order_links`")
      }
      db.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `qr_order_links` (
          `localOrderId` INTEGER PRIMARY KEY NOT NULL,
          `cloudOrderId` TEXT NOT NULL,
          `restaurantToken` TEXT NOT NULL
        )
        """.trimIndent()
      )
      db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `idx_qr_order_cloud_id` ON `qr_order_links` (`cloudOrderId`)")
    }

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

    val MIGRATION_11_12 = object : Migration(11, 12) {
      override fun migrate(db: SupportSQLiteDatabase) {
        ensureMenuItemsColumns(db)
      }
    }

    val MIGRATION_12_13 = object : Migration(12, 13) {
      override fun migrate(db: SupportSQLiteDatabase) {
        ensureMenuItemsColumns(db)
      }
    }

    val MIGRATION_13_14 = object : Migration(13, 14) {
      override fun migrate(db: SupportSQLiteDatabase) {
        ensureMenuItemsColumns(db)
      }
    }

    val MIGRATION_14_15 = object : Migration(14, 15) {
      override fun migrate(db: SupportSQLiteDatabase) {
        ensureMenuItemsColumns(db)
        ensureQrSchemaExact(db)
      }
    }

    val MIGRATION_15_16 = object : Migration(15, 16) {
      override fun migrate(db: SupportSQLiteDatabase) {
        ensureMenuItemsColumns(db)
        ensureQrSchemaExact(db)
      }
    }

    val MIGRATION_16_17 = object : Migration(16, 17) {
      override fun migrate(db: SupportSQLiteDatabase) {
        ensureMenuItemsColumns(db)
        val qrCols = tableColumns(db, "qr_codes")
        if (qrCols.isEmpty()) {
          ensureQrSchemaExact(db)
        }
        val refreshedQrCols = tableColumns(db, "qr_codes")
        if ("scanCount" !in refreshedQrCols) {
          db.execSQL("ALTER TABLE `qr_codes` ADD COLUMN `scanCount` INTEGER NOT NULL DEFAULT 0")
        }
        if ("lastScannedMillis" !in refreshedQrCols) {
          db.execSQL("ALTER TABLE `qr_codes` ADD COLUMN `lastScannedMillis` INTEGER NOT NULL DEFAULT 0")
        }
        if ("generationCount" !in refreshedQrCols) {
          db.execSQL("ALTER TABLE `qr_codes` ADD COLUMN `generationCount` INTEGER NOT NULL DEFAULT 1")
        }

        val linkCols = tableColumns(db, "qr_order_links")
        if (linkCols.isNotEmpty() && "idempotencyKey" !in linkCols) {
          db.execSQL("ALTER TABLE `qr_order_links` ADD COLUMN `idempotencyKey` TEXT NOT NULL DEFAULT ''")
        }
        db.execSQL("CREATE INDEX IF NOT EXISTS `idx_qr_order_idempotency` ON `qr_order_links` (`idempotencyKey`)")

        val tenantCols = tableColumns(db, "restaurant_tenants")
        if (tenantCols.isNotEmpty()) {
          if ("menuPublished" !in tenantCols) {
            db.execSQL("ALTER TABLE `restaurant_tenants` ADD COLUMN `menuPublished` INTEGER NOT NULL DEFAULT 1")
          }
          if ("tagline" !in tenantCols) {
            db.execSQL("ALTER TABLE `restaurant_tenants` ADD COLUMN `tagline` TEXT NOT NULL DEFAULT ''")
          }
          if ("logoUrl" !in tenantCols) {
            db.execSQL("ALTER TABLE `restaurant_tenants` ADD COLUMN `logoUrl` TEXT NOT NULL DEFAULT ''")
          }
        }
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
              .addMigrations(
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10,
                MIGRATION_10_11,
                MIGRATION_11_12,
                MIGRATION_12_13,
                MIGRATION_13_14,
                MIGRATION_14_15,
                MIGRATION_15_16,
                MIGRATION_16_17
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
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
            runCatching {
              populateSeedData(database.elvoraDao(), database.saasDao())
              populateSubscriptionSeedData(database.subscriptionDao(), database.saasDao())
            }
          }
        }
      }
    }

    suspend fun populateSeedData(dao: ElvoraDao, saasDao: SaasDao) {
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
      DemoDataProvider.demoTables(rest1Id).forEach { t ->
        dao.insertTable(t)
      }
      DemoDataProvider.demoTables(rest2Id).forEach { t ->
        dao.insertTable(t)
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
    }

    suspend fun populateSubscriptionSeedData(subDao: SubscriptionDao, saasDao: SaasDao) {
      val standard = subDao.getPlanByName("Standard")
      if (standard == null) {
        subDao.insertPlan(
          SubscriptionPlanEntity(
            planName = "Standard",
            billingDurationMonths = 6,
            priceNpr = 6580.0,
            description = "Essential POS, Table Management, Inventory & KDS",
            featuresList = "POS, Table Management, Inventory Management, KDS, Staff, Basic Reports",
            isActive = true
          )
        )
        subDao.insertPlan(
          SubscriptionPlanEntity(
            planName = "Standard 12M",
            billingDurationMonths = 12,
            priceNpr = 11999.0,
            description = "Complete Standard Suite for 1 Year (Save 25%)",
            featuresList = "POS, Table Management, Inventory Management, KDS, Staff, Basic Reports",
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
