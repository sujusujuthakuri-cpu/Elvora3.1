package com.example.server

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.example.R
import com.example.data.*
import com.example.location.GoogleMapsLocationHelper
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

data class NetworkInterfaceCandidate(
  val name: String,
  val hostAddress: String,
  val isUp: Boolean,
  val isLoopback: Boolean,
  val isSiteLocal: Boolean
)

data class LocalNetworkInfo(
  val ipAddress: String?,
  val baseUrl: String?,
  val isLanReachable: Boolean,
  val interfaceLabel: String,
  val hintMessage: String
)

sealed class MenuRoute {
  object Home : MenuRoute()
  data class TableMenu(val restaurantToken: String, val tableToken: String) : MenuRoute()
  object ApiHealth : MenuRoute()
  data class ApiMenu(val restaurantToken: String, val tableToken: String) : MenuRoute()
  data class ApiImage(val menuItemId: Long, val restaurantToken: String, val tableToken: String) : MenuRoute()
  object ApiOrderPost : MenuRoute()
  data class ApiOrderStatus(val orderId: Long) : MenuRoute()
  object NotFound : MenuRoute()
}

object QrServerUrlHelper {

  const val DEFAULT_PORT = 8888

  fun detectBestLanIp(
    candidates: List<NetworkInterfaceCandidate>,
    port: Int = DEFAULT_PORT
  ): LocalNetworkInfo {
    val active = candidates.filter { it.isUp && !it.isLoopback && it.hostAddress.isNotBlank() }
    val emulatorCandidate = active.firstOrNull { it.hostAddress == "10.0.2.15" }

    val scored = active
      .filter { candidate ->
        val ip = candidate.hostAddress
        val n = candidate.name.lowercase()
        ip != "10.0.2.15" &&
          !ip.startsWith("127.") &&
          !n.startsWith("lo") &&
          !n.startsWith("tun") &&
          !n.startsWith("ppp") &&
          !n.startsWith("rmnet") &&
          !n.startsWith("ccmni") &&
          !n.startsWith("v4-rmnet")
      }
      .map { candidate ->
        val n = candidate.name.lowercase()
        val ip = candidate.hostAddress
        val priority = when {
          n.startsWith("wlan") || n.startsWith("wifi") || n.startsWith("en") -> 100
          n.startsWith("ap") || n.startsWith("swlan") || n.startsWith("softap") || n.startsWith("rndis") -> 90
          candidate.isSiteLocal || ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.") -> 70
          else -> 30
        }
        candidate to priority
      }
      .sortedByDescending { it.second }

    val best = scored.firstOrNull()?.first
    if (best != null) {
      val n = best.name.lowercase()
      val label = when {
        n.startsWith("ap") || n.startsWith("swlan") || n.startsWith("softap") || n.startsWith("rndis") -> "Mobile Hotspot (${best.name})"
        n.startsWith("wlan") || n.startsWith("wifi") || n.startsWith("en") -> "Wi-Fi (${best.name})"
        else -> "Local Network (${best.name})"
      }
      val url = "http://${best.hostAddress}:$port"
      return LocalNetworkInfo(
        ipAddress = best.hostAddress,
        baseUrl = url,
        isLanReachable = true,
        interfaceLabel = label,
        hintMessage = "Active on $label. Any phone on the same Wi-Fi/Hotspot can scan the QR code to open the live menu."
      )
    }

    if (emulatorCandidate != null) {
      return LocalNetworkInfo(
        ipAddress = emulatorCandidate.hostAddress,
        baseUrl = null,
        isLanReachable = false,
        interfaceLabel = "Emulator NAT (10.0.2.15)",
        hintMessage = "Running inside an emulator without LAN Wi-Fi. Install on a phone connected to Wi-Fi/Hotspot so another phone can scan & open the menu."
      )
    }

    return LocalNetworkInfo(
      ipAddress = null,
      baseUrl = null,
      isLanReachable = false,
      interfaceLabel = "No Wi-Fi / Hotspot",
      hintMessage = "Turn on Wi-Fi or Mobile Hotspot and connect both phones to the same network, then tap Refresh IP."
    )
  }

  fun buildScannableUrl(
    qr: RestaurantQrCodeEntity,
    serverBaseUrl: String?,
    customBaseUrl: String? = null
  ): String {
    val chosenBase = customBaseUrl?.trim()?.takeIf { it.isNotBlank() }
      ?: serverBaseUrl?.trim()?.takeIf { it.isNotBlank() }
      ?: return qr.qrUrl
    val normalizedBase = chosenBase.trimEnd('/')
    val withScheme = if (normalizedBase.startsWith("http://", true) || normalizedBase.startsWith("https://", true)) {
      normalizedBase
    } else {
      "http://$normalizedBase"
    }
    return "$withScheme/menu/${qr.restaurantToken}/${qr.tableToken}"
  }

  fun parseQueryParams(rawQuery: String?): Map<String, String> {
    if (rawQuery.isNullOrBlank()) return emptyMap()
    val result = linkedMapOf<String, String>()
    rawQuery.split("&").forEach { pair ->
      if (pair.isBlank()) return@forEach
      val idx = pair.indexOf('=')
      val rawKey = if (idx >= 0) pair.substring(0, idx) else pair
      val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
      val key = URLDecoder.decode(rawKey, "UTF-8")
      val value = URLDecoder.decode(rawVal, "UTF-8")
      if (key.isNotBlank()) result[key] = value
    }
    return result
  }

  fun parseRoute(method: String, rawTarget: String): MenuRoute {
    val pathPart = rawTarget.substringBefore("?").trim()
    val queryPart = rawTarget.substringAfter("?", "")
    val params = parseQueryParams(queryPart)
    val segments = pathPart.split("/").filter { it.isNotBlank() }

    if (method.equals("POST", ignoreCase = true) && pathPart == "/api/order") {
      return MenuRoute.ApiOrderPost
    }
    if (!method.equals("GET", ignoreCase = true)) {
      return MenuRoute.NotFound
    }
    val tableParam = params["table"] ?: params["t"] ?: params["tt"] ?: params["tableId"] ?: params["tableid"]
    val restParam = params["restaurant"] ?: params["rt"] ?: params["r"]

    return when {
      pathPart == "/api/health" -> MenuRoute.ApiHealth
      pathPart == "/api/menu" -> {
        MenuRoute.ApiMenu(restParam.orEmpty(), tableParam.orEmpty())
      }
      pathPart == "/api/image" -> {
        MenuRoute.ApiImage(
          params["id"]?.toLongOrNull() ?: 0L,
          restParam.orEmpty(),
          tableParam.orEmpty()
        )
      }
      pathPart == "/api/order" -> {
        MenuRoute.ApiOrderStatus(params["id"]?.toLongOrNull() ?: 0L)
      }
      segments.isEmpty() || (segments.size == 1 && segments[0].equals("menu", ignoreCase = true)) -> {
        if (!tableParam.isNullOrBlank() || !restParam.isNullOrBlank()) {
          MenuRoute.TableMenu(restParam.orEmpty(), tableParam.orEmpty())
        } else {
          MenuRoute.Home
        }
      }
      segments.size >= 3 && segments[0].equals("menu", ignoreCase = true) -> {
        MenuRoute.TableMenu(segments[1], segments[2])
      }
      segments.size == 2 && segments[0].equals("menu", ignoreCase = true) -> {
        if (!tableParam.isNullOrBlank()) {
          MenuRoute.TableMenu(segments[1], tableParam)
        } else {
          MenuRoute.TableMenu("", segments[1])
        }
      }
      segments.size == 1 -> {
        MenuRoute.TableMenu("", segments[0])
      }
      else -> {
        MenuRoute.Home
      }
    }
  }
}

class ElvoraLocalMenuServer(
  private val context: Context,
  private val repository: ElvoraRepository,
  private val onNetworkStateChanged: (LocalNetworkInfo, Int) -> Unit
) {
  companion object {
    private const val TAG = "ElvoraLocalMenuServer"
    private const val MAX_BODY_BYTES = 1024 * 1024
  }

  private val running = AtomicBoolean(false)
  private var serverSocket: ServerSocket? = null
  private var acceptThread: Thread? = null
  private var workerPool: ExecutorService? = null
  @Volatile var boundPort: Int = QrServerUrlHelper.DEFAULT_PORT
    private set

  fun start() {
    if (!running.compareAndSet(false, true)) {
      refreshNetworkInfo()
      return
    }
    workerPool = Executors.newCachedThreadPool()
    acceptThread = Thread({
      val socket = openFirstAvailableSocket()
      if (socket == null) {
        running.set(false)
        onNetworkStateChanged(
          LocalNetworkInfo(
            ipAddress = null,
            baseUrl = null,
            isLanReachable = false,
            interfaceLabel = "Server Offline",
            hintMessage = "Could not bind local HTTP menu port."
          ),
          boundPort
        )
        return@Thread
      }
      serverSocket = socket
      boundPort = socket.localPort
      refreshNetworkInfo()
      while (running.get() && !socket.isClosed) {
        try {
          val client = socket.accept()
          workerPool?.execute { handleClient(client) }
        } catch (e: Exception) {
          if (running.get()) {
            Log.w(TAG, "Socket accept error: ${e.message}")
          }
        }
      }
    }, "ElvoraHttpAcceptThread").apply {
      isDaemon = true
      start()
    }
  }

  private fun openFirstAvailableSocket(): ServerSocket? {
    for (port in QrServerUrlHelper.DEFAULT_PORT..(QrServerUrlHelper.DEFAULT_PORT + 7)) {
      try {
        return ServerSocket(port, 50, InetAddress.getByName("0.0.0.0")).apply {
          reuseAddress = true
        }
      } catch (e: Exception) {
        Log.w(TAG, "Port $port busy: ${e.message}")
      }
    }
    return null
  }

  fun refreshNetworkInfo(): LocalNetworkInfo {
    val candidates = mutableListOf<NetworkInterfaceCandidate>()
    try {
      val ifaces = NetworkInterface.getNetworkInterfaces()
      while (ifaces != null && ifaces.hasMoreElements()) {
        val iface = ifaces.nextElement()
        val addrs = iface.inetAddresses
        while (addrs.hasMoreElements()) {
          val addr = addrs.nextElement()
          if (addr is Inet4Address) {
            candidates.add(
              NetworkInterfaceCandidate(
                name = iface.name.orEmpty(),
                hostAddress = addr.hostAddress.orEmpty(),
                isUp = iface.isUp,
                isLoopback = iface.isLoopback || addr.isLoopbackAddress,
                isSiteLocal = addr.isSiteLocalAddress
              )
            )
          }
        }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Network enumeration failed: ${e.message}")
    }
    val info = QrServerUrlHelper.detectBestLanIp(candidates, boundPort)
    onNetworkStateChanged(info, boundPort)
    return info
  }

  fun stop() {
    running.set(false)
    try {
      serverSocket?.close()
    } catch (_: Exception) {}
    serverSocket = null
    workerPool?.shutdownNow()
    workerPool = null
    acceptThread = null
  }

  private fun handleClient(client: Socket) {
    client.use { sock ->
      sock.soTimeout = 10_000
      val input = BufferedInputStream(sock.getInputStream())
      val requestLine = readLineAscii(input) ?: return
      val parts = requestLine.split(" ")
      if (parts.size < 2) return
      val method = parts[0].uppercase()
      val target = parts[1]

      val headers = mutableMapOf<String, String>()
      while (true) {
        val line = readLineAscii(input) ?: break
        if (line.isEmpty()) break
        val colon = line.indexOf(':')
        if (colon > 0) {
          headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
        }
      }

      if (method == "OPTIONS") {
        writeBytesResponse(sock, 204, "No Content", "text/plain; charset=utf-8", ByteArray(0))
        return
      }

      val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
      val bodyBytes = if (contentLength > 0) readFixedBytes(input, contentLength) else ByteArray(0)
      val bodyText = bodyBytes.toString(StandardCharsets.UTF_8)

      try {
        when (val route = QrServerUrlHelper.parseRoute(method, target)) {
          is MenuRoute.Home -> handleHtmlMenu(sock, null, null)
          is MenuRoute.TableMenu -> handleHtmlMenu(sock, route.restaurantToken, route.tableToken)
          is MenuRoute.ApiHealth -> {
            val json = JSONObject().put("ok", true).put("app", "ELVORA").put("port", boundPort)
            writeJson(sock, 200, json)
          }
          is MenuRoute.ApiMenu -> handleApiMenu(sock, route.restaurantToken, route.tableToken)
          is MenuRoute.ApiImage -> handleApiImage(sock, route.menuItemId, route.restaurantToken, route.tableToken)
          is MenuRoute.ApiOrderPost -> handleApiOrderPost(sock, bodyText)
          is MenuRoute.ApiOrderStatus -> handleApiOrderStatus(sock, route.orderId)
          is MenuRoute.NotFound -> {
            writeText(sock, 404, "Not Found", "text/html; charset=utf-8", ElvoraWebMenuHtml.renderErrorPage("Page Not Found", "Scan a valid ELVORA table QR code."))
          }
        }
      } catch (e: Exception) {
        Log.e(TAG, "Error handling $method $target: ${e.message}", e)
        writeJson(sock, 500, JSONObject().put("ok", false).put("message", e.message ?: "Internal server error"))
      }
    }
  }

  private fun handleHtmlMenu(sock: Socket, restToken: String?, tableToken: String?) {
    val resolution = runBlocking {
      val query = when {
        !restToken.isNullOrBlank() && !tableToken.isNullOrBlank() -> "menu/$restToken/$tableToken"
        !tableToken.isNullOrBlank() -> tableToken
        !restToken.isNullOrBlank() -> restToken
        else -> ""
      }
      repository.resolveQrUrlOrTokens(query)
    }
    when (resolution) {
      is QrScanResolution.Success -> {
        val html = ElvoraWebMenuHtml.renderMenuPage(
          restaurantToken = resolution.qrCode.restaurantToken,
          tableToken = resolution.qrCode.tableToken,
          restaurantName = resolution.restaurant.restaurantName,
          tableNumber = resolution.qrCode.tableNumber,
          tableLabel = resolution.qrCode.tableLabel
        )
        writeText(sock, 200, "OK", "text/html; charset=utf-8", html)
      }
      is QrScanResolution.Disabled -> {
        writeText(sock, 403, "Forbidden", "text/html; charset=utf-8", ElvoraWebMenuHtml.renderErrorPage("QR Temporarily Paused", resolution.message))
      }
      is QrScanResolution.NotFound -> {
        writeText(sock, 404, "Not Found", "text/html; charset=utf-8", ElvoraWebMenuHtml.renderErrorPage("Menu Not Found", resolution.message))
      }
    }
  }

  private fun handleApiMenu(sock: Socket, restToken: String, tableToken: String) {
    val payload = runBlocking {
      val query = when {
        restToken.isNotBlank() && tableToken.isNotBlank() -> "menu/$restToken/$tableToken"
        tableToken.isNotBlank() -> tableToken
        restToken.isNotBlank() -> restToken
        else -> ""
      }
      val resolution = repository.resolveQrUrlOrTokens(query)
      val qr = when (resolution) {
        is QrScanResolution.Success -> resolution.qrCode
        else -> repository.getFirstActiveQrCodeOnce()
      } ?: return@runBlocking JSONObject().put("ok", false).put("message", "Table QR code not found.")

      val rest = repository.getRestaurantById(qr.restaurantId)
        ?: return@runBlocking JSONObject().put("ok", false).put("message", "Restaurant workspace not found.")
      val settings = repository.getOrCreateQrSettings(rest.id)

      val items = repository.getMenuItemsForRestaurantOnce(rest.id)
        .filter { settings.showSoldOutItems || it.isAvailable }

      val currencySym = if (rest.currency.contains("USD", ignoreCase = true)) "$" else "Rs."
      val badge = if (qr.qrType == "TABLE") "${qr.tableNumber} • ${qr.tableLabel}" else qr.tableLabel

      val itemsJson = JSONArray()
      items.forEach { item ->
        itemsJson.put(
          JSONObject()
            .put("id", item.id)
            .put("name", item.name)
            .put("category", item.category)
            .put("price", item.price)
            .put("description", item.description)
            .put("isVeg", item.isVeg)
            .put("isAvailable", item.isAvailable)
            .put("isFeatured", item.isFeatured)
            .put("prepMinutes", item.expectedPrepMinutes)
            .put("enableSpiceLevel", item.enableSpiceLevel)
            .put("enableSugarLevel", item.enableSugarLevel)
            .put("enableIceLevel", item.enableIceLevel)
            .put("sizes", optionsToJsonArray(MenuCustomizationParser.parseOptionPairs(item.sizesConfig)))
            .put("addons", optionsToJsonArray(MenuCustomizationParser.parseOptionPairs(item.addonsConfig)))
            .put("extras", optionsToJsonArray(MenuCustomizationParser.parseOptionPairs(item.extrasConfig)))
        )
      }

      val settingsJson = JSONObject()
        .put("selfOrderingEnabled", settings.selfOrderingEnabled)
        .put("onlinePaymentEnabled", settings.onlinePaymentEnabled)
        .put("paymentGatewayName", settings.paymentGatewayName)
        .put("minimumOrderAmount", settings.minimumOrderAmount)
        .put("taxRatePercent", settings.taxRatePercent)
        .put("serviceChargePercent", settings.serviceChargePercent)
        .put("allowAdditionalOrders", settings.allowAdditionalOrders)

      val mapsUrl = GoogleMapsLocationHelper.buildGoogleMapsUrl(
        latitude = rest.latitude,
        longitude = rest.longitude,
        query = listOf(rest.address, rest.city).filter { it.isNotBlank() }.joinToString(", "),
        customUrl = rest.googleMapsUrl
      )

      JSONObject()
        .put("ok", true)
        .put("restaurantName", rest.restaurantName)
        .put("restaurantPhone", rest.phone)
        .put("restaurantAddress", rest.address)
        .put("restaurantCity", rest.city)
        .put("googleMapsUrl", mapsUrl)
        .put("tableBadge", badge)
        .put("currencySymbol", currencySym)
        .put("welcomeMessage", settings.welcomeMessage)
        .put("settings", settingsJson)
        .put("items", itemsJson)
    }
    writeJson(sock, 200, payload)
  }

  private fun optionsToJsonArray(list: List<CustomOption>): JSONArray {
    val arr = JSONArray()
    list.forEach { opt ->
      arr.put(JSONObject().put("name", opt.name).put("extraPrice", opt.extraPrice))
    }
    return arr
  }

  private fun handleApiImage(sock: Socket, menuItemId: Long, restToken: String, tableToken: String) {
    val imageUrl = runBlocking {
      val qr = if (restToken.isNotBlank() && tableToken.isNotBlank()) {
        repository.getQrCodeByTokensOnce(restToken, tableToken)
      } else {
        repository.getFirstActiveQrCodeOnce()
      }
      val restId = qr?.restaurantId ?: 1L
      repository.getMenuItemForRestaurantOnce(menuItemId, restId)?.imageUrl.orEmpty()
    }

    val resId = when (imageUrl) {
      "res:img_dish_momo" -> R.drawable.img_dish_momo
      "res:img_dish_biryani" -> R.drawable.img_dish_biryani
      "res:img_dish_thali" -> R.drawable.img_dish_thali
      "res:img_dish_beverage" -> R.drawable.img_dish_beverage
      else -> null
    }

    if (resId != null) {
      val bytes = bitmapDrawableToJpeg(resId)
      if (bytes != null) {
        writeBytesResponse(sock, 200, "OK", "image/jpeg", bytes)
        return
      }
    }

    if (imageUrl.isNotBlank()) {
      val localBytes = readUriOrFileBytes(imageUrl)
      if (localBytes != null) {
        writeBytesResponse(sock, 200, "OK", "image/jpeg", localBytes)
        return
      }
    }

    val fallbackBytes = bitmapDrawableToJpeg(R.drawable.ic_elvora_logo) ?: ByteArray(0)
    writeBytesResponse(sock, 200, "OK", "image/png", fallbackBytes)
  }

  private fun bitmapDrawableToJpeg(resId: Int): ByteArray? {
    return try {
      val bmp = BitmapFactory.decodeResource(context.resources, resId) ?: return null
      val out = ByteArrayOutputStream()
      val format = if (resId == R.drawable.ic_elvora_logo) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
      bmp.compress(format, 82, out)
      bmp.recycle()
      out.toByteArray()
    } catch (_: Exception) {
      null
    }
  }

  private fun readUriOrFileBytes(imageUrl: String): ByteArray? {
    return try {
      val stream: InputStream? = when {
        imageUrl.startsWith("content://") -> context.contentResolver.openInputStream(Uri.parse(imageUrl))
        imageUrl.startsWith("file://") -> File(Uri.parse(imageUrl).path ?: "").takeIf { it.exists() }?.inputStream()
        imageUrl.startsWith("/") -> File(imageUrl).takeIf { it.exists() }?.inputStream()
        else -> null
      }
      stream?.use { it.readBytes() }
    } catch (_: Exception) {
      null
    }
  }

  private fun handleApiOrderPost(sock: Socket, bodyText: String) {
    val json = try {
      JSONObject(bodyText)
    } catch (_: Exception) {
      writeJson(sock, 400, JSONObject().put("ok", false).put("message", "Invalid JSON payload."))
      return
    }

    val rt = json.optString("restaurantToken", "").trim()
    val tt = json.optString("tableToken", "").trim()
    val result = runBlocking {
      val qr = repository.getQrCodeByTokensOnce(rt, tt)
        ?: return@runBlocking PlaceCustomerOrderResult(false, "Invalid or expired table QR code.")
      if (!qr.isActive) {
        return@runBlocking PlaceCustomerOrderResult(false, "This table QR code has been deactivated.")
      }

      val dbItems = repository.getMenuItemsForRestaurantOnce(qr.restaurantId).associateBy { it.id }
      val arr = json.optJSONArray("items") ?: JSONArray()
      val lines = mutableListOf<CustomerCartLine>()
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val itemId = obj.optLong("menuItemId", 0L)
        val dbItem = dbItems[itemId] ?: continue
        val qty = obj.optInt("quantity", 1).coerceAtLeast(1)
        val sizeName = obj.optString("selectedSize", "")
        val addonNames = jsonStringList(obj.optJSONArray("selectedAddons"))
        val extraNames = jsonStringList(obj.optJSONArray("selectedExtras"))

        val selSize = if (sizeName.isNotBlank()) {
          MenuCustomizationParser.parseOptionPairs(dbItem.sizesConfig).find { it.name == sizeName }
        } else null
        val allowedAddons = MenuCustomizationParser.parseOptionPairs(dbItem.addonsConfig)
        val selAddons = addonNames.mapNotNull { n -> allowedAddons.find { it.name == n } }
        val allowedExtras = MenuCustomizationParser.parseOptionPairs(dbItem.extrasConfig)
        val selExtras = extraNames.mapNotNull { n -> allowedExtras.find { it.name == n } }

        lines.add(
          CustomerCartLine(
            menuItem = dbItem,
            quantity = qty,
            selectedSize = selSize,
            selectedAddons = selAddons,
            selectedExtras = selExtras,
            spiceLevel = obj.optString("spiceLevel", "").ifBlank { null },
            sugarLevel = obj.optString("sugarLevel", "").ifBlank { null },
            iceLevel = obj.optString("iceLevel", "").ifBlank { null },
            specialInstructions = obj.optString("specialInstructions", "")
          )
        )
      }

      val subtotal = lines.sumOf { it.lineTotal }
      val promoCode = json.optString("promoCode", "").trim().uppercase()
      val discount = when (promoCode) {
        "ELVORA10" -> subtotal * 0.10
        "WELCOME50" -> 50.0.coerceAtMost(subtotal)
        else -> 0.0
      }

      val submissionKey = json.optString("submissionKey", "").trim().ifBlank { UUID.randomUUID().toString() }
      val paymentMethod = json.optString("paymentMethod", "Pay at Table").ifBlank { "Pay at Table" }

      repository.placeCustomerOrder(
        restaurantId = qr.restaurantId,
        qrCode = qr,
        cartLines = lines,
        customerName = json.optString("customerName", ""),
        customerPhone = json.optString("customerPhone", ""),
        orderSpecialInstructions = json.optString("specialInstructions", ""),
        paymentMethod = paymentMethod,
        discountAmount = discount,
        submissionKey = submissionKey
      )
    }

    if (result.success && result.customerOrder != null) {
      val ord = result.customerOrder
      writeJson(
        sock,
        200,
        JSONObject()
          .put("ok", true)
          .put("message", result.message)
          .put("orderId", ord.id)
          .put("orderNumber", ord.orderNumber)
          .put("grandTotal", ord.grandTotal)
          .put("status", ord.status)
      )
    } else {
      writeJson(sock, 400, JSONObject().put("ok", false).put("message", result.message))
    }
  }

  private fun jsonStringList(arr: JSONArray?): List<String> {
    if (arr == null) return emptyList()
    val out = mutableListOf<String>()
    for (i in 0 until arr.length()) {
      val s = arr.optString(i, "").trim()
      if (s.isNotBlank()) out.add(s)
    }
    return out
  }

  private fun handleApiOrderStatus(sock: Socket, orderId: Long) {
    if (orderId <= 0L) {
      writeJson(sock, 400, JSONObject().put("ok", false).put("message", "Invalid order id."))
      return
    }
    val order = runBlocking { repository.getCustomerOrderByIdOnce(orderId) }
    if (order == null) {
      writeJson(sock, 404, JSONObject().put("ok", false).put("message", "Order not found."))
      return
    }
    writeJson(
      sock,
      200,
      JSONObject()
        .put("ok", true)
        .put("orderId", order.id)
        .put("orderNumber", order.orderNumber)
        .put("tableNumber", order.tableNumber)
        .put("status", order.status)
        .put("grandTotal", order.grandTotal)
        .put("paymentStatus", order.paymentStatus)
        .put("updatedAt", order.updatedAt)
    )
  }

  private fun readLineAscii(input: InputStream): String? {
    val buf = ByteArrayOutputStream()
    var prev = -1
    var readAny = false
    while (true) {
      val b = input.read()
      if (b == -1) {
        return if (!readAny) null else buf.toString("UTF-8")
      }
      readAny = true
      if (b == '\n'.code) {
        val bytes = buf.toByteArray()
        val len = if (bytes.isNotEmpty() && prev == '\r'.code) bytes.size - 1 else bytes.size
        return String(bytes, 0, len, StandardCharsets.UTF_8)
      }
      prev = b
      buf.write(b)
    }
  }

  private fun readFixedBytes(input: InputStream, length: Int): ByteArray {
    val result = ByteArray(length)
    var offset = 0
    while (offset < length) {
      val count = input.read(result, offset, length - offset)
      if (count == -1) break
      offset += count
    }
    return if (offset == length) result else result.copyOf(offset)
  }

  private fun writeJson(sock: Socket, code: Int, json: JSONObject) {
    val reason = when (code) {
      200 -> "OK"
      400 -> "Bad Request"
      404 -> "Not Found"
      else -> "Error"
    }
    writeText(sock, code, reason, "application/json; charset=utf-8", json.toString())
  }

  private fun writeText(sock: Socket, code: Int, reason: String, contentType: String, body: String) {
    writeBytesResponse(sock, code, reason, contentType, body.toByteArray(StandardCharsets.UTF_8))
  }

  private fun writeBytesResponse(
    sock: Socket,
    code: Int,
    reason: String,
    contentType: String,
    bytes: ByteArray
  ) {
    val header = buildString {
      append("HTTP/1.1 $code $reason\r\n")
      append("Content-Type: $contentType\r\n")
      append("Content-Length: ${bytes.size}\r\n")
      append("Access-Control-Allow-Origin: *\r\n")
      append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
      append("Access-Control-Allow-Headers: Content-Type\r\n")
      append("Cache-Control: no-store\r\n")
      append("Connection: close\r\n\r\n")
    }.toByteArray(StandardCharsets.UTF_8)
    val out = sock.getOutputStream()
    out.write(header)
    if (bytes.isNotEmpty()) out.write(bytes)
    out.flush()
  }
}
