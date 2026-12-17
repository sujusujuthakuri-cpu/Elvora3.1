package com.example.qr

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object QrUrlValidator {
  // Default free Google-hosted Firebase Hosting origin mapped to project gen-lang-client-0088160025
  const val DEFAULT_PUBLIC_MENU_BASE_URL = "https://gen-lang-client-0088160025.web.app"

  private val IPV4_REGEX = Regex("^\\d{1,3}(\\.\\d{1,3}){3}$")
  private val TOKEN_REGEX = Regex("^[a-zA-Z0-9_-]{2,128}$")

  fun validatePublicMenuBaseUrl(rawUrl: String): Result<String> {
    val trimmed = rawUrl.trim().trimEnd('/')
    if (trimmed.isBlank()) {
      return Result.failure(IllegalArgumentException("Public HTTPS base URL cannot be empty."))
    }

    val uri = try {
      URI(trimmed)
    } catch (e: Exception) {
      return Result.failure(IllegalArgumentException("Invalid URL syntax: ${e.message ?: "Malformed URL"}"))
    }

    val scheme = uri.scheme?.lowercase().orEmpty()
    if (scheme != "https") {
      return Result.failure(
        IllegalArgumentException("QR URLs must use HTTPS (not $scheme://) so mobile cameras open directly in Chrome or Safari.")
      )
    }

    val host = uri.host?.lowercase().orEmpty()
    if (host.isBlank() || !host.contains('.')) {
      return Result.failure(IllegalArgumentException("A valid public domain hostname is required (e.g. $DEFAULT_PUBLIC_MENU_BASE_URL)."))
    }

    if (isForbiddenPrivateOrPreviewHost(host)) {
      return Result.failure(
        IllegalArgumentException(
          "Blocked non-public host '$host'. Private IPs, localhost, and temporary AI Studio preview links return HTTP 403 on customer phones."
        )
      )
    }

    if (uri.port != -1 && uri.port != 443) {
      return Result.failure(IllegalArgumentException("Public QR URLs must use standard HTTPS port 443."))
    }

    return Result.success(trimmed)
  }

  fun isForbiddenPrivateOrPreviewHost(rawHost: String): Boolean {
    val host = rawHost.trim().lowercase().removePrefix("[").removeSuffix("]")
    if (host.isBlank()) return true
    if (host == "localhost" || host == "::1" || host == "0.0.0.0") return true
    if (host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".localhost")) return true

    // AI Studio temporary dev/preview hosts return HTTP 403 to external mobile browsers
    if (host.startsWith("ais-dev-") ||
      host.startsWith("ais-pre-") ||
      host == "aistudio.google.com" ||
      host.endsWith(".aistudio.google.com")
    ) {
      return true
    }

    if (IPV4_REGEX.matches(host)) {
      val parts = host.split('.').mapNotNull { it.toIntOrNull() }
      if (parts.size != 4 || parts.any { it !in 0..255 }) return true
      val a = parts[0]
      val b = parts[1]
      if (a == 127 || a == 10 || a == 0) return true
      if (a == 192 && b == 168) return true
      if (a == 172 && b in 16..31) return true
      if (a == 169 && b == 254) return true
      return true // Any raw IP address is disallowed for public restaurant QR URLs
    }

    return false
  }

  fun sanitizeToken(raw: String, fallbackPrefix: String = "elvora"): String {
    val cleaned = raw.trim()
      .lowercase()
      .replace(Regex("[^a-z0-9_-]+"), "-")
      .trim('-', '_')
      .take(48)
    return if (cleaned.length >= 2) cleaned else "$fallbackPrefix-1"
  }

  fun buildQrMenuUrl(
    baseUrl: String,
    restaurantToken: String,
    qrToken: String,
    tableNumber: String? = null
  ): Result<String> {
    val validatedBase = validatePublicMenuBaseUrl(baseUrl).getOrElse { return Result.failure(it) }
    val cleanRestToken = restaurantToken.trim()
    val cleanQrToken = qrToken.trim()
    if (!TOKEN_REGEX.matches(cleanRestToken)) {
      return Result.failure(IllegalArgumentException("Invalid restaurant token '$cleanRestToken'."))
    }
    if (!TOKEN_REGEX.matches(cleanQrToken)) {
      return Result.failure(IllegalArgumentException("Invalid QR token '$cleanQrToken'."))
    }

    val params = buildString {
      val cleanTable = tableNumber?.trim().orEmpty()
      if (cleanTable.isNotBlank()) {
        append("table=").append(URLEncoder.encode(cleanTable, StandardCharsets.UTF_8.name()))
        append("&")
      }
      append("r=").append(URLEncoder.encode(cleanRestToken, StandardCharsets.UTF_8.name()))
      append("&q=").append(URLEncoder.encode(cleanQrToken, StandardCharsets.UTF_8.name()))
    }
    return Result.success("$validatedBase/menu?$params")
  }

  /**
   * Validates a local Wi-Fi LAN HTTP base URL strictly for in-cafe offline/LAN testing mode
   * (e.g. http://192.168.1.45:8088). Never accepted by [validatePublicMenuBaseUrl] or saved as
   * the public HTTPS destination.
   */
  fun validateLocalWifiBaseUrl(rawUrl: String): Result<String> {
    val trimmed = rawUrl.trim().trimEnd('/')
    if (trimmed.isBlank()) {
      return Result.failure(IllegalArgumentException("Local Wi-Fi server URL cannot be empty."))
    }
    val uri = try {
      URI(trimmed)
    } catch (e: Exception) {
      return Result.failure(IllegalArgumentException("Invalid local Wi-Fi URL: ${e.message ?: "Malformed"}"))
    }
    val scheme = uri.scheme?.lowercase().orEmpty()
    if (scheme != "http" && scheme != "https") {
      return Result.failure(IllegalArgumentException("Local Wi-Fi server URL must use http:// or https://."))
    }
    val host = uri.host?.lowercase().orEmpty().removePrefix("[").removeSuffix("]")
    if (host.isBlank() || host == "0.0.0.0" || host == "localhost" || host == "127.0.0.1") {
      return Result.failure(IllegalArgumentException("Use the device's Wi-Fi LAN IP (e.g. 192.168.x.x), not localhost/127.0.0.1."))
    }
    val isPrivateLanIp = if (IPV4_REGEX.matches(host)) {
      val parts = host.split('.').mapNotNull { it.toIntOrNull() }
      parts.size == 4 && parts.all { it in 0..255 } && (
        parts[0] == 10 ||
          (parts[0] == 192 && parts[1] == 168) ||
          (parts[0] == 172 && parts[1] in 16..31)
        )
    } else {
      false
    }
    if (!isPrivateLanIp) {
      return Result.failure(IllegalArgumentException("Local Wi-Fi test mode only allows RFC-1918 LAN IPs (192.168.x.x, 10.x.x.x, 172.16-31.x.x)."))
    }
    val port = uri.port
    if (port !in 1024..65535) {
      return Result.failure(IllegalArgumentException("Local Wi-Fi server port must be between 1024 and 65535."))
    }
    return Result.success("$scheme://$host:$port")
  }

  fun buildLocalWifiQrMenuUrl(
    wifiBaseUrl: String,
    restaurantToken: String,
    qrToken: String,
    tableNumber: String? = null
  ): Result<String> {
    val validatedWifi = validateLocalWifiBaseUrl(wifiBaseUrl).getOrElse { return Result.failure(it) }
    val cleanRestToken = restaurantToken.trim()
    val cleanQrToken = qrToken.trim()
    if (!TOKEN_REGEX.matches(cleanRestToken)) {
      return Result.failure(IllegalArgumentException("Invalid restaurant token '$cleanRestToken'."))
    }
    if (!TOKEN_REGEX.matches(cleanQrToken)) {
      return Result.failure(IllegalArgumentException("Invalid QR token '$cleanQrToken'."))
    }
    val params = buildString {
      val cleanTable = tableNumber?.trim().orEmpty()
      if (cleanTable.isNotBlank()) {
        append("table=").append(URLEncoder.encode(cleanTable, StandardCharsets.UTF_8.name()))
        append("&")
      }
      append("r=").append(URLEncoder.encode(cleanRestToken, StandardCharsets.UTF_8.name()))
      append("&q=").append(URLEncoder.encode(cleanQrToken, StandardCharsets.UTF_8.name()))
    }
    return Result.success("$validatedWifi/menu?$params")
  }

  fun buildPlatformPortalUrl(
    baseUrl: String,
    restaurantToken: String? = null
  ): Result<String> {
    val validatedBase = validatePublicMenuBaseUrl(baseUrl).getOrElse { return Result.failure(it) }
    val rawToken = restaurantToken?.trim().orEmpty()
    if (rawToken.isBlank()) {
      return Result.success("$validatedBase/manage.html")
    }
    val cleanToken = sanitizeToken(rawToken, "elvora-1")
    if (!TOKEN_REGEX.matches(cleanToken)) {
      return Result.failure(IllegalArgumentException("Invalid workspace token '$cleanToken'."))
    }
    val encodedToken = URLEncoder.encode(cleanToken, StandardCharsets.UTF_8.name())
    return Result.success("$validatedBase/manage.html?r=$encodedToken")
  }

  fun buildPortalShareMessage(restaurantName: String, portalUrl: String): String {
    val cleanName = restaurantName.trim().ifBlank { "ELVORA Cafe" }
    return "Open $cleanName on ELVORA (Mobile, Tablet & Desktop):\n$portalUrl\n\nSign in with your authorized email or Google account to manage live orders, kitchen display, tables, and inventory."
  }

  fun buildWhatsAppShareUrl(shareText: String): String {
    val encoded = URLEncoder.encode(shareText, StandardCharsets.UTF_8.name())
    return "https://wa.me/?text=$encoded"
  }

  fun buildSmsShareUri(shareText: String): String {
    val encoded = URLEncoder.encode(shareText, StandardCharsets.UTF_8.name()).replace("+", "%20")
    return "sms:?body=$encoded"
  }
}
