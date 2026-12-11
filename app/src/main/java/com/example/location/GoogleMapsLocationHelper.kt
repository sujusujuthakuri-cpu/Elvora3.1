package com.example.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.coroutines.resume

data class DetectedLocationResult(
  val address: String,
  val city: String,
  val latitude: Double,
  val longitude: Double,
  val googleMapsUrl: String
)

object GoogleMapsLocationHelper {

  fun formatCoordinates(latitude: Double, longitude: Double): String {
    return String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
  }

  fun hasValidCoordinates(latitude: Double?, longitude: Double?): Boolean {
    if (latitude == null || longitude == null) return false
    if (latitude.isNaN() || longitude.isNaN()) return false
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
    return !(latitude == 0.0 && longitude == 0.0)
  }

  fun buildGoogleMapsUrl(
    latitude: Double? = null,
    longitude: Double? = null,
    query: String = "",
    customUrl: String = ""
  ): String {
    val trimmedCustom = customUrl.trim()
    if (trimmedCustom.startsWith("https://", ignoreCase = true) ||
      trimmedCustom.startsWith("http://", ignoreCase = true)
    ) {
      return trimmedCustom
    }
    if (hasValidCoordinates(latitude, longitude)) {
      val latStr = String.format(Locale.US, "%.6f", latitude)
      val lngStr = String.format(Locale.US, "%.6f", longitude)
      return "https://www.google.com/maps/search/?api=1&query=$latStr,$lngStr"
    }
    val cleanQuery = query.trim()
    val encoded = URLEncoder.encode(
      cleanQuery.ifBlank { "Kathmandu, Nepal" },
      StandardCharsets.UTF_8.name()
    )
    return "https://www.google.com/maps/search/?api=1&query=$encoded"
  }

  fun buildGeoUri(
    latitude: Double?,
    longitude: Double?,
    label: String
  ): String {
    val cleanLabel = label.trim().ifBlank { "ELVORA Location" }
    val encodedLabel = URLEncoder.encode(cleanLabel, StandardCharsets.UTF_8.name())
    return if (hasValidCoordinates(latitude, longitude)) {
      val latStr = String.format(Locale.US, "%.6f", latitude)
      val lngStr = String.format(Locale.US, "%.6f", longitude)
      "geo:$latStr,$lngStr?q=$latStr,$lngStr($encodedLabel)"
    } else {
      "geo:0,0?q=$encodedLabel"
    }
  }

  fun parseCoordinatesFromGoogleMapsUrl(input: String): Pair<Double, Double>? {
    val trimmed = input.trim()
    if (trimmed.isBlank()) return null

    val patterns = listOf(
      Regex("""@(-?\d{1,2}\.\d+),(-?\d{1,3}\.\d+)"""),
      Regex("""[?&](?:q|query|ll|destination)=(-?\d{1,2}\.\d+)(?:,|%2C)\s*(-?\d{1,3}\.\d+)""", RegexOption.IGNORE_CASE),
      Regex("""!3d(-?\d{1,2}\.\d+)!4d(-?\d{1,3}\.\d+)"""),
      Regex("""^\s*(-?\d{1,2}(?:\.\d+)?)\s*,\s*(-?\d{1,3}(?:\.\d+)?)\s*$""")
    )

    for (regex in patterns) {
      val match = regex.find(trimmed) ?: continue
      val lat = match.groupValues.getOrNull(1)?.toDoubleOrNull()
      val lng = match.groupValues.getOrNull(2)?.toDoubleOrNull()
      if (hasValidCoordinates(lat, lng)) {
        return lat!! to lng!!
      }
    }
    return null
  }

  fun sanitizePhoneNumber(raw: String): String {
    val trimmed = raw.trim()
    val plusPrefix = if (trimmed.startsWith("+")) "+" else ""
    val digits = trimmed.filter { it.isDigit() }
    return if (digits.isBlank()) "" else "$plusPrefix$digits"
  }

  fun isValidPhoneNumber(raw: String): Boolean {
    val digitsCount = raw.count { it.isDigit() }
    return digitsCount in 6..15
  }

  fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  fun openInGoogleMaps(
    context: Context,
    latitude: Double? = null,
    longitude: Double? = null,
    label: String = "",
    customUrl: String = ""
  ): Boolean {
    val trimmedCustom = customUrl.trim()
    if (trimmedCustom.startsWith("http://", ignoreCase = true) ||
      trimmedCustom.startsWith("https://", ignoreCase = true)
    ) {
      val mapsAppIntent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmedCustom)).apply {
        setPackage("com.google.android.apps.maps")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (mapsAppIntent.resolveActivity(context.packageManager) != null) {
        return runCatching { context.startActivity(mapsAppIntent) }.isSuccess
      }
      val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmedCustom)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      return runCatching { context.startActivity(webIntent) }.isSuccess
    }

    val geoUri = Uri.parse(buildGeoUri(latitude, longitude, label))
    val mapsIntent = Intent(Intent.ACTION_VIEW, geoUri).apply {
      setPackage("com.google.android.apps.maps")
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    if (mapsIntent.resolveActivity(context.packageManager) != null) {
      if (runCatching { context.startActivity(mapsIntent) }.isSuccess) return true
    }

    val webUrl = buildGoogleMapsUrl(latitude, longitude, label, customUrl)
    val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching { context.startActivity(fallbackIntent) }.isSuccess
  }

  fun dialPhoneNumber(context: Context, phoneNumber: String): Boolean {
    val clean = sanitizePhoneNumber(phoneNumber)
    if (clean.isBlank()) return false
    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching { context.startActivity(intent) }.isSuccess
  }

  @SuppressLint("MissingPermission")
  suspend fun fetchCurrentLocation(context: Context): Result<DetectedLocationResult> {
    if (!hasLocationPermission(context)) {
      return Result.failure(SecurityException("Location permission not granted."))
    }

    val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    val location = suspendCancellableCoroutine<Location?> { cont ->
      val cancellation = CancellationTokenSource()
      cont.invokeOnCancellation { cancellation.cancel() }
      fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancellation.token)
        .addOnSuccessListener { currentLoc ->
          if (currentLoc != null) {
            if (cont.isActive) cont.resume(currentLoc)
          } else {
            fusedClient.lastLocation
              .addOnSuccessListener { lastLoc ->
                if (cont.isActive) cont.resume(lastLoc)
              }
              .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
              }
          }
        }
        .addOnFailureListener {
          fusedClient.lastLocation
            .addOnSuccessListener { lastLoc ->
              if (cont.isActive) cont.resume(lastLoc)
            }
            .addOnFailureListener {
              if (cont.isActive) cont.resume(null)
            }
        }
    } ?: return Result.failure(
      IllegalStateException("GPS location unavailable. Enable Location Services or enter your address manually.")
    )

    val lat = location.latitude
    val lng = location.longitude
    val geocoded = reverseGeocode(context, lat, lng)
    val addressText = geocoded?.first?.takeIf { it.isNotBlank() }
      ?: formatCoordinates(lat, lng)
    val cityText = geocoded?.second?.takeIf { it.isNotBlank() } ?: ""
    val mapsUrl = buildGoogleMapsUrl(latitude = lat, longitude = lng, query = addressText)

    return Result.success(
      DetectedLocationResult(
        address = addressText,
        city = cityText,
        latitude = lat,
        longitude = lng,
        googleMapsUrl = mapsUrl
      )
    )
  }

  private suspend fun reverseGeocode(
    context: Context,
    latitude: Double,
    longitude: Double
  ): Pair<String, String>? = withContext(Dispatchers.IO) {
    if (!Geocoder.isPresent()) return@withContext null
    val geocoder = Geocoder(context, Locale.getDefault())
    try {
      val addressObj: Address? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        suspendCancellableCoroutine { cont ->
          geocoder.getFromLocation(latitude, longitude, 1, object : Geocoder.GeocodeListener {
            override fun onGeocode(addresses: MutableList<Address>) {
              if (cont.isActive) cont.resume(addresses.firstOrNull())
            }

            override fun onError(errorMessage: String?) {
              if (cont.isActive) cont.resume(null)
            }
          })
        }
      } else {
        @Suppress("DEPRECATION")
        geocoder.getFromLocation(latitude, longitude, 1)?.firstOrNull()
      }
      if (addressObj == null) return@withContext null
      val line = (0..addressObj.maxAddressLineIndex)
        .mapNotNull { addressObj.getAddressLine(it)?.trim() }
        .firstOrNull { it.isNotBlank() }
        ?: listOfNotNull(
          addressObj.featureName,
          addressObj.thoroughfare,
          addressObj.subLocality,
          addressObj.locality
        ).distinct().joinToString(", ")
      val city = addressObj.locality
        ?: addressObj.subAdminArea
        ?: addressObj.adminArea
        ?: ""
      line to city
    } catch (_: Exception) {
      null
    }
  }
}
