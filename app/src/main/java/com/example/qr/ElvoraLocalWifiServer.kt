package com.example.qr

import android.content.Context
import android.util.Log
import com.example.data.ElvoraRepository
import com.example.data.MenuItemEntity
import com.example.data.OrderEntity
import com.example.data.QrCodeEntity
import com.example.data.QrOrderLinkEntity
import com.example.data.RestaurantTenantEntity
import com.example.data.TableEntity
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class LocalWifiServerStatus(
  val isRunning: Boolean = false,
  val baseUrl: String = "",
  val port: Int = DEFAULT_WIFI_PORT,
  val statusMessage: String = "Local Wi-Fi server stopped."
) {
  companion object {
    const val DEFAULT_WIFI_PORT = 8088
  }
}

/**
 * Lightweight embedded HTTP/1.1 ServerSocket hosting the ELVORA Digital QR Menu and live
 * order-intake API on the local Wi-Fi network for offline / LAN testing without external hosting.
 * All incoming orders are strictly validated and priced server-side against Room database records.
 */
class ElvoraLocalWifiServer(
  private val context: Context,
  private val repository: ElvoraRepository,
  private val activeRestaurantProvider: () -> RestaurantTenantEntity?,
  private val taxRateProvider: () -> Double = { 13.0 },
  private val onLocalOrderAccepted: (OrderEntity, TableEntity?) -> Unit = { _, _ -> }
) {
  private val running = AtomicBoolean(false)
  private var serverSocket: ServerSocket? = null
  private var acceptThread: Thread? = null
  private var workerPool: ExecutorService? = null

  @Volatile
  var boundPort: Int = LocalWifiServerStatus.DEFAULT_WIFI_PORT
    private set

  @Volatile
  var currentBaseUrl: String = ""
    private set

  fun start(requestedPort: Int = LocalWifiServerStatus.DEFAULT_WIFI_PORT): Result<LocalWifiServerStatus> {
    if (running.get() && serverSocket != null && !serverSocket!!.isClosed) {
      return Result.success(
        LocalWifiServerStatus(
          isRunning = true,
          baseUrl = currentBaseUrl,
          port = boundPort,
          statusMessage = "Local Wi-Fi Menu Server active at $currentBaseUrl"
        )
      )
    }

    return try {
      val socket = ServerSocket(requestedPort, 32, InetAddress.getByName("0.0.0.0"))
      socket.soTimeout = 0
      serverSocket = socket
      boundPort = socket.localPort
      val detectedIp = detectLanIpv4Address() ?: "127.0.0.1"
      currentBaseUrl = "http://$detectedIp:$boundPort"
      running.set(true)
      workerPool = Executors.newFixedThreadPool(8)

      acceptThread = Thread {
        while (running.get() && !socket.isClosed) {
          try {
            val client = socket.accept()
            workerPool?.execute { handleClient(client) }
          } catch (_: Exception) {
            if (!running.get() || socket.isClosed) break
          }
        }
      }.apply {
        name = "ElvoraWifiServerAccept"
        isDaemon = true
        start()
      }

      val isRealWifi = detectedIp != "127.0.0.1"
      val msg = if (isRealWifi) {
        "Serving Local Wi-Fi Menu on $currentBaseUrl (same Wi-Fi LAN only)"
      } else {
        "Listening on port $boundPort (connect phone to Wi-Fi LAN to get 192.168.x.x IP)"
      }
      Result.success(
        LocalWifiServerStatus(
          isRunning = true,
          baseUrl = currentBaseUrl,
          port = boundPort,
          statusMessage = msg
        )
      )
    } catch (e: Exception) {
      stop()
      Result.failure(IllegalStateException("Could not start Local Wi-Fi server: ${e.message ?: "Port busy"}"))
    }
  }

  fun stop() {
    running.set(false)
    runCatching { serverSocket?.close() }
    serverSocket = null
    runCatching { workerPool?.shutdownNow() }
    workerPool = null
    acceptThread = null
    currentBaseUrl = ""
  }

  private fun handleClient(socket: Socket) {
    socket.use { client ->
      runCatching {
        client.soTimeout = 8000
        val input = BufferedInputStream(client.getInputStream())
        val output = client.getOutputStream()

        val req = readHttpRequest(input) ?: return
        routeRequest(req, output)
      }.onFailure { err ->
        Log.w("ElvoraWifiServer", "Client error: ${err.message}")
      }
    }
  }

  private data class HttpReq(
    val method: String,
    val path: String,
    val query: Map<String, String>,
    val body: String
  )

  private fun readHttpRequest(input: InputStream): HttpReq? {
    val headerBuf = ByteArrayOutputStream()
    var prev3 = 0
    var prev2 = 0
    var prev1 = 0
    var b: Int
    while (true) {
      b = input.read()
      if (b == -1) return null
      headerBuf.write(b)
      if (headerBuf.size() > 32_768) return null
      if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) break
      if (prev1 == '\n'.code && b == '\n'.code) break
      prev3 = prev2
      prev2 = prev1
      prev1 = b
    }

    val headerText = headerBuf.toString(StandardCharsets.UTF_8.name())
    val lines = headerText.split("\r\n", "\n")
    val requestLine = lines.firstOrNull()?.trim().orEmpty()
    val parts = requestLine.split(' ')
    if (parts.size < 2) return null

    val method = parts[0].uppercase(Locale.US)
    val rawTarget = parts[1]
    val qIndex = rawTarget.indexOf('?')
    val path = if (qIndex >= 0) rawTarget.substring(0, qIndex) else rawTarget
    val queryStr = if (qIndex >= 0) rawTarget.substring(qIndex + 1) else ""
    val query = parseQueryString(queryStr)

    var contentLength = 0
    for (line in lines.drop(1)) {
      val colon = line.indexOf(':')
      if (colon > 0) {
        val name = line.substring(0, colon).trim().lowercase(Locale.US)
        val value = line.substring(colon + 1).trim()
        if (name == "content-length") {
          contentLength = value.toIntOrNull()?.coerceIn(0, 512_000) ?: 0
        }
      }
    }

    val bodyBytes = if (contentLength > 0) {
      val buf = ByteArray(contentLength)
      var total = 0
      while (total < contentLength) {
        val read = input.read(buf, total, contentLength - total)
        if (read <= 0) break
        total += read
      }
      String(buf, 0, total, StandardCharsets.UTF_8)
    } else {
      ""
    }

    return HttpReq(method = method, path = path, query = query, body = bodyBytes)
  }

  private fun parseQueryString(query: String): Map<String, String> {
    if (query.isBlank()) return emptyMap()
    val map = LinkedHashMap<String, String>()
    query.split('&').forEach { pair ->
      if (pair.isBlank()) return@forEach
      val eq = pair.indexOf('=')
      val key = if (eq >= 0) decodeUrl(pair.substring(0, eq)) else decodeUrl(pair)
      val value = if (eq >= 0) decodeUrl(pair.substring(eq + 1)) else ""
      if (key.isNotBlank()) map[key] = value
    }
    return map
  }

  private fun decodeUrl(s: String): String =
    runCatching { URLDecoder.decode(s, StandardCharsets.UTF_8.name()) }.getOrDefault(s)

  private fun routeRequest(req: HttpReq, out: OutputStream) {
    if (req.method == "OPTIONS") {
      sendResponse(out, 204, "text/plain", ByteArray(0))
      return
    }

    when {
      req.method == "GET" && (req.path == "/" || req.path == "/menu" || req.path == "/menu.html") -> {
        val bytes = readWebAssetBytes("web/menu.html")
        if (bytes != null) sendResponse(out, 200, "text/html; charset=utf-8", bytes)
        else sendJsonError(out, 404, "Menu web asset missing.")
      }
      req.method == "GET" && req.path == "/menu.css" -> {
        val bytes = readWebAssetBytes("web/menu.css")
        if (bytes != null) sendResponse(out, 200, "text/css; charset=utf-8", bytes)
        else sendResponse(out, 404, "text/plain", ByteArray(0))
      }
      req.method == "GET" && req.path == "/menu.js" -> {
        val bytes = readWebAssetBytes("web/menu.js")
        if (bytes != null) sendResponse(out, 200, "application/javascript; charset=utf-8", bytes)
        else sendResponse(out, 404, "text/plain", ByteArray(0))
      }
      req.method == "GET" && req.path == "/sw.js" -> {
        val bytes = readWebAssetBytes("web/sw.js")
        if (bytes != null) sendResponse(out, 200, "application/javascript; charset=utf-8", bytes)
        else sendResponse(out, 404, "text/plain", ByteArray(0))
      }
      req.method == "GET" && req.path.startsWith("/assets/") -> {
        val assetName = req.path.removePrefix("/").replace("..", "")
        val contentType = when {
          assetName.endsWith(".svg") -> "image/svg+xml; charset=utf-8"
          assetName.endsWith(".png") -> "image/png"
          assetName.endsWith(".jpg") || assetName.endsWith(".jpeg") -> "image/jpeg"
          else -> "application/octet-stream"
        }
        val bytes = readWebAssetBytes("web/$assetName")
        if (bytes != null) sendResponse(out, 200, contentType, bytes)
        else sendResponse(out, 404, "text/plain", ByteArray(0))
      }
      req.method == "GET" && req.path == "/api/health" -> {
        val obj = JSONObject().put("ok", true).put("mode", "LOCAL_WIFI").put("port", boundPort)
        sendJson(out, 200, obj)
      }
      req.method == "GET" && req.path == "/api/menu" -> {
        handleGetMenuApi(req.query, out)
      }
      req.method == "POST" && req.path == "/api/scan" -> {
        handlePostScanApi(req.body, out)
      }
      req.method == "POST" && req.path == "/api/orders" -> {
        handlePostOrderApi(req.body, out)
      }
      req.method == "GET" && req.path == "/api/orders" -> {
        handleGetOrderStatusApi(req.query, out)
      }
      else -> sendJsonError(out, 404, "Route '${req.path}' not found.")
    }
  }

  private fun handleGetMenuApi(query: Map<String, String>, out: OutputStream) {
    val restaurant = activeRestaurantProvider()
    if (restaurant == null) {
      sendJsonError(out, 404, "No active restaurant configured on ELVORA host.")
      return
    }

    val requestedRestToken = query["r"]?.trim().orEmpty()
    val localRestToken = restaurant.restaurantToken.ifBlank {
      QrUrlValidator.sanitizeToken(restaurant.restaurantName, "elvora-${restaurant.id}")
    }
    if (requestedRestToken.isNotBlank() && !requestedRestToken.equals(localRestToken, ignoreCase = true)) {
      sendJsonError(out, 404, "Restaurant '$requestedRestToken' does not match active host cafe.")
      return
    }

    val qrToken = query["q"]?.trim().orEmpty()
    val tableParam = (query["table"] ?: query["t"])?.trim().orEmpty()

    val (menuItems, qrList, tables) = runBlocking {
      Triple(
        repository.getMenuItemsForRestaurantOnce(restaurant.id),
        repository.getQrCodesForRestaurantOnce(restaurant.id),
        getTablesOnce(restaurant.id)
      )
    }

    val matchedQr: QrCodeEntity? = if (qrToken.isNotBlank()) {
      qrList.firstOrNull { it.qrToken == qrToken }
    } else null

    if (matchedQr != null && !matchedQr.isActive) {
      sendJsonError(out, 403, "This QR code has been deactivated by the cafe manager.")
      return
    }

    val lockedTableNumber = when {
      matchedQr != null && matchedQr.qrType == "TABLE" -> matchedQr.tableNumber.ifBlank { matchedQr.tableName }
      tableParam.isNotBlank() -> tableParam
      else -> ""
    }
    val matchedTable = if (lockedTableNumber.isNotBlank()) {
      tables.firstOrNull {
        it.tableNumber.equals(lockedTableNumber, ignoreCase = true) ||
          it.tableName.equals(lockedTableNumber, ignoreCase = true)
      }
    } else null

    val resolvedTableLabel = matchedQr?.tableName?.ifBlank { matchedTable?.tableName.orEmpty() }
      ?: matchedTable?.tableName
      ?: lockedTableNumber

    val restJson = JSONObject().apply {
      put("restaurantToken", localRestToken)
      put("restaurantName", restaurant.restaurantName)
      put("restaurantType", restaurant.restaurantType)
      put("tagline", restaurant.tagline)
      put("logoUrl", restaurant.logoUrl)
      put("city", restaurant.city)
      put("address", restaurant.address)
      put("phone", restaurant.phone)
      put("currency", restaurant.currency)
      put("currencySymbol", extractCurrencySymbol(restaurant.currency))
      put("taxRatePercent", taxRateProvider().coerceIn(0.0, 50.0))
      put("googleMapsUrl", restaurant.googleMapsUrl)
      put("menuPublished", restaurant.menuPublished)
      put("active", restaurant.subscriptionStatus != "Suspended")
      put("tableOptions", JSONArray(tables.map { it.tableNumber.ifBlank { it.tableName } }))
    }

    val qrJson = JSONObject().apply {
      put("qrId", matchedQr?.qrToken ?: "DIRECT_MENU")
      put("qrType", matchedQr?.qrType ?: if (lockedTableNumber.isNotBlank()) "TABLE" else "RESTAURANT_MENU")
      put("tableNumber", lockedTableNumber)
      put("tableName", resolvedTableLabel)
      put("tableLocked", lockedTableNumber.isNotBlank())
      put("active", matchedQr?.isActive ?: true)
    }

    val itemsArr = JSONArray()
    menuItems.sortedWith(compareBy<MenuItemEntity> { it.sortOrder }.thenBy { it.id }).forEach { item ->
      itemsArr.put(
        JSONObject().apply {
          put("id", "item_${item.id}")
          put("localItemId", item.id)
          put("name", item.name)
          put("category", item.category)
          put("price", item.price)
          put("originalPrice", item.originalPrice)
          put("offerBadge", item.offerBadge)
          put("description", item.description)
          put("webImageUrl", item.imageUrl)
          put("veg", item.isVeg)
          put("available", item.isAvailable)
          put("featured", item.isFeatured)
          put("combo", item.isCombo)
          put("expectedPrepMinutes", item.expectedPrepMinutes)
          put("sizesConfig", item.sizesConfig)
          put("addonsConfig", item.addonsConfig)
          put("extrasConfig", item.extrasConfig)
          put("enableSpiceLevel", item.enableSpiceLevel)
          put("enableSugarLevel", item.enableSugarLevel)
          put("enableIceLevel", item.enableIceLevel)
        }
      )
    }

    val payload = JSONObject().apply {
      put("mode", "LOCAL_WIFI")
      put("restaurant", restJson)
      put("qrContext", qrJson)
      put("menuItems", itemsArr)
    }
    sendJson(out, 200, payload)
  }

  private fun handlePostScanApi(body: String, out: OutputStream) {
    val json = runCatching { JSONObject(body) }.getOrNull()
    val qrId = json?.optString("qrId")?.trim().orEmpty()
    if (qrId.isBlank() || qrId == "DIRECT_MENU") {
      sendJson(out, 200, JSONObject().put("recorded", false))
      return
    }
    runBlocking {
      val existing = repository.getQrCodeByToken(qrId)
      if (existing != null && existing.isActive) {
        repository.incrementQrScanStats(qrId, System.currentTimeMillis())
      }
    }
    sendJson(out, 200, JSONObject().put("recorded", true))
  }

  private fun handlePostOrderApi(body: String, out: OutputStream) {
    val restaurant = activeRestaurantProvider()
    if (restaurant == null) {
      sendJsonError(out, 404, "Restaurant host is unavailable.")
      return
    }
    if (!restaurant.menuPublished) {
      sendJsonError(out, 403, "Digital menu ordering is currently paused by the restaurant.")
      return
    }

    val payload = runCatching { JSONObject(body) }.getOrElse {
      sendJsonError(out, 400, "Invalid JSON order payload.")
      return
    }

    val idempotencyKey = payload.optString("idempotencyKey").trim()
    if (idempotencyKey.length < 8) {
      sendJsonError(out, 400, "Missing idempotencyKey.")
      return
    }

    val qrId = payload.optString("qrId", "DIRECT_MENU").trim().ifBlank { "DIRECT_MENU" }
    val requestedTableNumber = payload.optString("tableNumber").trim()
    val requestedTableName = payload.optString("tableName").trim()
    val orderType = payload.optString("orderType", "Dine-in").trim().let {
      if (it == "Takeaway") "Takeaway" else "Dine-in"
    }
    val customerName = payload.optString("customerName").trim().ifBlank { "QR Guest" }.take(80)
    val customerPhone = payload.optString("customerPhone").trim().take(30)
    val specialNotes = payload.optString("specialInstructions").trim().take(300)
    val paymentMethod = payload.optString("paymentMethod", "Pay at Counter").trim().ifBlank { "Pay at Counter" }.take(40)
    val claimedSubtotal = if (payload.has("subtotal")) payload.optDouble("subtotal", -1.0) else null
    val claimedGrandTotal = if (payload.has("grandTotal")) payload.optDouble("grandTotal", -1.0) else null

    val rawItems = payload.optJSONArray("items")
    if (rawItems == null || rawItems.length() == 0) {
      sendJsonError(out, 400, "Cart cannot be empty.")
      return
    }

    val lineInputs = mutableListOf<VerifiedOrderLineInput>()
    for (i in 0 until rawItems.length()) {
      val obj = rawItems.optJSONObject(i) ?: continue
      val addonsArr = obj.optJSONArray("addons")
      val extrasArr = obj.optJSONArray("extras")
      val addons = buildList {
        if (addonsArr != null) {
          for (j in 0 until addonsArr.length()) {
            val s = addonsArr.optString(j).trim()
            if (s.isNotBlank()) add(s)
          }
        }
      }
      val extras = buildList {
        if (extrasArr != null) {
          for (j in 0 until extrasArr.length()) {
            val s = extrasArr.optString(j).trim()
            if (s.isNotBlank()) add(s)
          }
        }
      }
      lineInputs.add(
        VerifiedOrderLineInput(
          localItemId = obj.optLong("localItemId", 0L),
          name = obj.optString("name"),
          qty = obj.optInt("qty", 1),
          sizeName = obj.optString("size"),
          addonNames = addons,
          extraNames = extras,
          spiceLevel = obj.optString("spiceLevel"),
          sugarLevel = obj.optString("sugarLevel"),
          iceLevel = obj.optString("iceLevel"),
          claimedUnitPrice = if (obj.has("unitPrice")) obj.optDouble("unitPrice") else null
        )
      )
    }

    val restToken = restaurant.restaurantToken.ifBlank {
      QrUrlValidator.sanitizeToken(restaurant.restaurantName, "elvora-${restaurant.id}")
    }

    val resultJson: Pair<Int, JSONObject> = runBlocking {
      // Idempotency / duplicate submission guard
      val existingLink = repository.getOrderLinkByIdempotencyKey(idempotencyKey)
      if (existingLink != null) {
        val existingOrder = repository.getOrderById(existingLink.localOrderId)
        if (existingOrder != null) {
          return@runBlocking 200 to JSONObject().apply {
            put("orderId", existingLink.cloudOrderId)
            put("localOrderId", existingOrder.id)
            put("orderNumber", existingOrder.orderNumber)
            put("status", mapLocalToCustomerStatus(existingOrder.status))
            put("tableName", existingOrder.tableName)
            put("subtotal", existingOrder.totalAmount - existingOrder.tax)
            put("tax", existingOrder.tax)
            put("grandTotal", existingOrder.totalAmount)
            put("deduplicated", true)
            put("verifiedServerSide", true)
          }
        }
      }

      // Validate QR state & enforce table lock
      var matchedQr: QrCodeEntity? = null
      if (qrId != "DIRECT_MENU") {
        matchedQr = repository.getQrCodeByToken(qrId)
        if (matchedQr == null || matchedQr.restaurantId != restaurant.id) {
          return@runBlocking 403 to JSONObject().put("error", "Invalid QR code for this restaurant.")
        }
        if (!matchedQr.isActive) {
          return@runBlocking 403 to JSONObject().put("error", "This QR code has been deactivated.")
        }
        if (matchedQr.qrType == "TABLE" && requestedTableNumber.isNotBlank() &&
          !matchedQr.tableNumber.equals(requestedTableNumber, ignoreCase = true) &&
          !matchedQr.tableName.equals(requestedTableNumber, ignoreCase = true)
        ) {
          return@runBlocking 403 to JSONObject().put(
            "error",
            "Table is locked to ${matchedQr.tableName} (${matchedQr.tableNumber}) by this QR code."
          )
        }
      }

      val catalog = repository.getMenuItemsForRestaurantOnce(restaurant.id)
      val evaluation = ElvoraOrderCatalogVerifier.verifyLines(
        requestedLines = lineInputs,
        catalog = catalog,
        taxRatePercent = taxRateProvider(),
        claimedSubtotal = claimedSubtotal,
        claimedGrandTotal = claimedGrandTotal
      )
      if (!evaluation.isValid) {
        return@runBlocking 400 to JSONObject().put("error", evaluation.rejectionReason)
      }

      val tables = getTablesOnce(restaurant.id)
      val lockedTableKey = when {
        matchedQr != null && matchedQr.qrType == "TABLE" -> matchedQr.tableNumber.ifBlank { matchedQr.tableName }
        else -> requestedTableNumber
      }
      val matchedTable = tables.firstOrNull {
        lockedTableKey.isNotBlank() && (
          it.tableNumber.equals(lockedTableKey, ignoreCase = true) ||
            it.tableName.equals(lockedTableKey, ignoreCase = true)
          )
      }
      val finalTableName = when {
        orderType == "Takeaway" && lockedTableKey.isBlank() -> "Takeaway Counter"
        matchedTable != null -> matchedTable.tableName
        matchedQr != null && matchedQr.qrType == "TABLE" -> matchedQr.tableName
        requestedTableName.isNotBlank() -> requestedTableName
        lockedTableKey.isNotBlank() -> lockedTableKey
        else -> "Walk-in / Menu QR"
      }

      val now = System.currentTimeMillis()
      val suffix = (1000..9999).random()
      val orderNumber = "ELV-WFI-$suffix"
      val cloudId = "wifi_${now}_${idempotencyKey.replace(Regex("[^a-zA-Z0-9_-]"), "").take(16)}"

      val summaryWithDetails = buildString {
        append(evaluation.itemsSummary)
        if (customerPhone.isNotBlank()) append(" | Tel: ").append(customerPhone)
        if (specialNotes.isNotBlank()) append(" | Note: ").append(specialNotes)
        if (evaluation.priceTamperDetected) append(" | [Price Re-verified Server-Side]")
      }.take(900)

      val newOrder = OrderEntity(
        restaurantId = restaurant.id,
        orderNumber = orderNumber,
        orderType = orderType,
        tableName = finalTableName,
        customerName = customerName,
        itemsSummary = summaryWithDetails,
        totalAmount = evaluation.verifiedGrandTotal,
        discount = 0.0,
        tax = evaluation.verifiedTax,
        status = "Active",
        paymentMethod = paymentMethod,
        timestamp = now,
        startTime = now,
        prepDurationMinutes = 12
      )
      val insertedId = repository.insertOrder(newOrder)
      val savedOrder = newOrder.copy(id = insertedId)
      repository.insertQrOrderLink(
        QrOrderLinkEntity(
          localOrderId = insertedId,
          cloudOrderId = cloudId,
          restaurantToken = restToken,
          idempotencyKey = idempotencyKey
        )
      )

      var updatedTable: TableEntity? = null
      if (matchedTable != null && orderType == "Dine-in") {
        val occupied = matchedTable.copy(status = "Occupied", currentOrderId = insertedId)
        repository.updateTable(occupied)
        updatedTable = occupied
      }

      onLocalOrderAccepted(savedOrder, updatedTable)

      201 to JSONObject().apply {
        put("orderId", cloudId)
        put("localOrderId", insertedId)
        put("orderNumber", orderNumber)
        put("status", "Pending")
        put("tableName", finalTableName)
        put("subtotal", evaluation.verifiedSubtotal)
        put("tax", evaluation.verifiedTax)
        put("grandTotal", evaluation.verifiedGrandTotal)
        put("deduplicated", false)
        put("verifiedServerSide", true)
      }
    }

    sendJson(out, resultJson.first, resultJson.second)
  }

  private fun handleGetOrderStatusApi(query: Map<String, String>, out: OutputStream) {
    val cloudOrderId = query["id"]?.trim().orEmpty()
    val localIdParam = query["localId"]?.toLongOrNull()
    if (cloudOrderId.isBlank() && localIdParam == null) {
      sendJsonError(out, 400, "Order ID required.")
      return
    }

    val order = runBlocking {
      val resolvedLocalId = localIdParam
        ?: repository.getOrderLinkByCloudId(cloudOrderId)?.localOrderId
      if (resolvedLocalId != null) repository.getOrderById(resolvedLocalId) else null
    }
    if (order == null) {
      sendJsonError(out, 404, "Order not found.")
      return
    }

    val payload = JSONObject().apply {
      put("orderId", cloudOrderId.ifBlank { "local_${order.id}" })
      put("localOrderId", order.id)
      put("orderNumber", order.orderNumber)
      put("tableName", order.tableName)
      put("status", mapLocalToCustomerStatus(order.status))
      put("grandTotal", order.totalAmount)
      put("tax", order.tax)
      put("prepMinutes", order.prepDurationMinutes)
      put("itemsSummary", order.itemsSummary)
    }
    sendJson(out, 200, payload)
  }

  private suspend fun getTablesOnce(restaurantId: Long): List<TableEntity> {
    var result: List<TableEntity> = emptyList()
    repository.getTablesForRestaurant(restaurantId).let { flowVal ->
      result = flowVal.firstOrNullSafe() ?: emptyList()
    }
    return result
  }

  private fun readWebAssetBytes(assetPath: String): ByteArray? =
    runCatching {
      context.assets.open(assetPath).use { it.readBytes() }
    }.getOrNull()

  private fun sendJson(out: OutputStream, status: Int, obj: JSONObject) {
    sendResponse(out, status, "application/json; charset=utf-8", obj.toString().toByteArray(StandardCharsets.UTF_8))
  }

  private fun sendJsonError(out: OutputStream, status: Int, message: String) {
    sendJson(out, status, JSONObject().put("error", message))
  }

  private fun sendResponse(out: OutputStream, status: Int, contentType: String, body: ByteArray) {
    val reason = when (status) {
      200 -> "OK"
      201 -> "Created"
      204 -> "No Content"
      400 -> "Bad Request"
      403 -> "Forbidden"
      404 -> "Not Found"
      else -> "Error"
    }
    val headers = buildString {
      append("HTTP/1.1 $status $reason\r\n")
      append("Content-Type: $contentType\r\n")
      append("Content-Length: ${body.size}\r\n")
      append("Access-Control-Allow-Origin: *\r\n")
      append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
      append("Access-Control-Allow-Headers: Content-Type\r\n")
      append("Cache-Control: no-cache\r\n")
      append("Connection: close\r\n\r\n")
    }
    out.write(headers.toByteArray(StandardCharsets.US_ASCII))
    if (body.isNotEmpty()) out.write(body)
    out.flush()
  }

  private fun mapLocalToCustomerStatus(localStatus: String): String = when (localStatus) {
    "Active" -> "Pending"
    "KOT" -> "Preparing"
    "Ready" -> "Ready"
    "Completed" -> "Completed"
    "Cancelled" -> "Cancelled"
    else -> "Accepted"
  }

  private fun extractCurrencySymbol(currency: String): String {
    val match = Regex("\\(([^)]+)\\)").find(currency)
    if (match != null) return match.groupValues[1].trim()
    return when {
      currency.contains("USD", ignoreCase = true) -> "$"
      currency.contains("INR", ignoreCase = true) -> "₹"
      currency.contains("EUR", ignoreCase = true) -> "€"
      else -> "Rs."
    }
  }

  companion object {
    fun detectLanIpv4Address(): String? {
      return runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching null
        val candidates = mutableListOf<String>()
        while (interfaces.hasMoreElements()) {
          val iface = interfaces.nextElement()
          if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
          val addresses = iface.inetAddresses
          while (addresses.hasMoreElements()) {
            val addr = addresses.nextElement()
            if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
              val ip = addr.hostAddress ?: continue
              val name = iface.name.lowercase(Locale.US)
              if (name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("ap")) {
                return@runCatching ip
              }
              candidates.add(ip)
            }
          }
        }
        candidates.firstOrNull()
      }.getOrNull()
    }
  }
}

private suspend fun <T> kotlinx.coroutines.flow.Flow<T>.firstOrNullSafe(): T? {
  var value: T? = null
  kotlinx.coroutines.coroutineScope {
    try {
      collect {
        value = it
        throw kotlinx.coroutines.CancellationException("Done")
      }
    } catch (_: kotlinx.coroutines.CancellationException) {
      // Expected single-shot collect termination
    }
  }
  return value
}
