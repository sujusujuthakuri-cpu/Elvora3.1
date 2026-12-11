package com.example.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID
import kotlin.math.round

class ElvoraRepository(
  private val dao: ElvoraDao,
  private val saasDao: SaasDao,
  private val qrDao: QrDao,
  private val subscriptionDao: SubscriptionDao
) {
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

  suspend fun insertPayment(payment: SubscriptionPaymentEntity): Long =
    subscriptionDao.insertPayment(payment)

  suspend fun updatePayment(payment: SubscriptionPaymentEntity) =
    subscriptionDao.updatePayment(payment)

  fun getInvoicesForRestaurant(restaurantId: Long): Flow<List<SubscriptionInvoiceEntity>> =
    subscriptionDao.getInvoicesForRestaurant(restaurantId)

  suspend fun insertInvoice(invoice: SubscriptionInvoiceEntity): Long =
    subscriptionDao.insertInvoice(invoice)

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
    if (existing != null && !forceRegenerate) {
      return existing
    }
    val tableToken = generateTableToken(tNum)
    val qrUrl = "https://elvora.com/menu/$restToken/$tableToken"
    return if (existing != null) {
      val updated = existing.copy(
        tableNumber = tNum,
        tableLabel = table.tableName,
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
        tableLabel = table.tableName,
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
    val cleanInput = input.trim().substringBefore("?").substringBefore("#")
    // Extract tokens from https://elvora.com/menu/<restToken>/<tableToken> or elvora://menu/... or raw tableToken
    val pathSegments = cleanInput
      .removePrefix("https://")
      .removePrefix("http://")
      .removePrefix("elvora://")
      .split("/")
      .filter { it.isNotBlank() }

    val qrCode = when {
      pathSegments.size >= 3 && pathSegments[1].equals("menu", ignoreCase = true) -> {
        qrDao.getQrCodeByTokens(pathSegments[2], pathSegments.getOrNull(3).orEmpty())
      }
      pathSegments.size >= 3 && pathSegments[0].equals("menu", ignoreCase = true) -> {
        qrDao.getQrCodeByTokens(pathSegments[1], pathSegments[2])
      }
      pathSegments.size == 2 -> {
        qrDao.getQrCodeByTokens(pathSegments[0], pathSegments[1])
      }
      else -> {
        qrDao.getQrCodeByTableToken(cleanInput)
      }
    } ?: return QrScanResolution.NotFound("QR code not recognized. Please scan a valid ELVORA table QR.")

    if (!qrCode.isActive) {
      return QrScanResolution.Disabled("This table QR code has been deactivated by the restaurant.")
    }

    val restaurant = saasDao.getRestaurantById(qrCode.restaurantId)
      ?: return QrScanResolution.NotFound("Restaurant workspace not found.")

    if (restaurant.subscriptionStatus != "Active") {
      return QrScanResolution.Disabled("Digital ordering is temporarily unavailable for ${restaurant.restaurantName}.")
    }

    val settings = getOrCreateQrSettings(restaurant.id)
    if (!settings.qrOrderingEnabled) {
      return QrScanResolution.Disabled("QR menu ordering is currently paused by ${restaurant.restaurantName}.")
    }

    // Record scan log & increment scan count
    qrDao.updateQrCode(qrCode.copy(scanCount = qrCode.scanCount + 1))
    qrDao.insertScanLog(
      QrScanLogEntity(
        restaurantId = restaurant.id,
        qrCodeId = qrCode.id,
        tableNumber = qrCode.tableNumber,
        qrType = qrCode.qrType
      )
    )

    val activeSession = qrDao.getActiveSessionForTable(restaurant.id, qrCode.tableNumber)
    return QrScanResolution.Success(
      restaurant = restaurant,
      qrCode = qrCode.copy(scanCount = qrCode.scanCount + 1),
      settings = settings,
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
  ): PlaceCustomerOrderResult {
    if (cartLines.isEmpty()) {
      return PlaceCustomerOrderResult(false, "Your cart is empty.")
    }

    // Duplicate submission protection
    val duplicate = qrDao.getCustomerOrderBySubmissionKey(submissionKey)
    if (duplicate != null) {
      return PlaceCustomerOrderResult(true, "Order ${duplicate.orderNumber} already submitted.", duplicate)
    }

    val settings = getOrCreateQrSettings(restaurantId)
    if (!settings.qrOrderingEnabled || !settings.selfOrderingEnabled) {
      return PlaceCustomerOrderResult(false, "Self-ordering is currently disabled by the restaurant.")
    }
    if (paymentMethod == "Online Payment" && !settings.onlinePaymentEnabled) {
      return PlaceCustomerOrderResult(false, "Online payment is not enabled for this restaurant.")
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
        ?: return PlaceCustomerOrderResult(false, "Item '${line.menuItem.name}' does not belong to this restaurant.")
      if (!dbItem.isAvailable) {
        return PlaceCustomerOrderResult(false, "'${dbItem.name}' is currently sold out.")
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
      return PlaceCustomerOrderResult(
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
    return PlaceCustomerOrderResult(true, "Your order has been placed successfully!", savedOrder)
  }

  suspend fun updateCustomerOrderStatus(
    customerOrder: CustomerOrderEntity,
    newStatus: String,
    updatedBy: String = "Staff",
    note: String = ""
  ) {
    val now = System.currentTimeMillis()
    val updatedPaymentStatus = if (newStatus == "Completed") "Paid" else customerOrder.paymentStatus
    qrDao.updateCustomerOrder(
      customerOrder.copy(
        status = newStatus,
        paymentStatus = updatedPaymentStatus,
        updatedAt = now
      )
    )
    qrDao.insertStatusHistory(
      CustomerOrderStatusHistoryEntity(
        customerOrderId = customerOrder.id,
        status = newStatus,
        note = note.ifBlank { "Status updated to $newStatus" },
        updatedBy = updatedBy,
        timestamp = now
      )
    )

    // Record sale transaction if unpaid and now Completed
    if (newStatus == "Completed" && customerOrder.paymentStatus != "Paid") {
      dao.insertTransaction(
        TransactionEntity(
          type = "Sale",
          title = "QR Order #${customerOrder.orderNumber} Settled",
          amount = customerOrder.grandTotal,
          paymentMethod = customerOrder.paymentMethod
        )
      )
    }

    // Sync POS OrderEntity
    customerOrder.posOrderId?.let { posId ->
      dao.getOrderById(posId)?.let { posOrder ->
        dao.updateOrder(posOrder.copy(status = CustomerOrderStatuses.toPosStatus(newStatus)))
      }
    }

    // Free table if completed or cancelled
    if ((newStatus == "Completed" || newStatus == "Cancelled") && customerOrder.tableId != null) {
      dao.getTableById(customerOrder.tableId)?.let { table ->
        dao.updateTable(table.copy(status = "Available", currentOrderId = null))
      }
    }
  }

  suspend fun syncCustomerOrderFromPosOrder(posOrderId: Long, newPosStatus: String) {
    val custOrder = qrDao.getCustomerOrderByPosId(posOrderId) ?: return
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

  suspend fun closeDiningSession(session: DiningSessionEntity) {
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
