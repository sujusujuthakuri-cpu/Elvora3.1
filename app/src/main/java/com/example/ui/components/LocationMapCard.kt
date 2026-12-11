package com.example.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.location.DetectedLocationResult
import com.example.location.GoogleMapsLocationHelper
import com.example.ui.theme.*
import kotlinx.coroutines.launch

@Stable
class GpsLocationController(
  val isDetecting: Boolean,
  private val onTrigger: () -> Unit
) {
  fun requestCurrentLocation() = onTrigger()
}

@Composable
fun rememberGpsLocationController(
  onLocationDetected: (DetectedLocationResult) -> Unit,
  onError: (String) -> Unit
): GpsLocationController {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var isDetecting by remember { mutableStateOf(false) }

  fun launchFetch() {
    if (isDetecting) return
    scope.launch {
      isDetecting = true
      val res = GoogleMapsLocationHelper.fetchCurrentLocation(context)
      isDetecting = false
      res.onSuccess { onLocationDetected(it) }
        .onFailure { onError(it.message ?: "Unable to detect GPS location.") }
    }
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { grants ->
    val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
      grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
    if (granted) {
      launchFetch()
    } else {
      onError("Location permission denied. You can still type an address or paste a Google Maps link.")
    }
  }

  val trigger = remember(context) {
    {
      if (GoogleMapsLocationHelper.hasLocationPermission(context)) {
        launchFetch()
      } else {
        permissionLauncher.launch(
          arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
          )
        )
      }
    }
  }

  return remember(isDetecting, trigger) {
    GpsLocationController(isDetecting = isDetecting, onTrigger = trigger)
  }
}

@Composable
fun GoogleMapLocationPreviewCard(
  title: String,
  address: String,
  city: String,
  phone: String,
  latitude: Double?,
  longitude: Double?,
  googleMapsUrl: String,
  isDetectingGps: Boolean = false,
  onUseMyLocation: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val hasCoords = GoogleMapsLocationHelper.hasValidCoordinates(latitude, longitude)
  val displayAddress = listOf(address.trim(), city.trim())
    .filter { it.isNotBlank() }
    .distinct()
    .joinToString(", ")
    .ifBlank { "Tap 'Use My GPS' or enter address" }

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column {
      // Stylized Google Maps Pin Canvas Preview
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(148.dp)
          .background(
            Brush.linearGradient(
              listOf(Color(0xFFE7F0E4), Color(0xFFEBF2F7), Color(0xFFF3EFE6))
            )
          )
          .clickable {
            GoogleMapsLocationHelper.openInGoogleMaps(
              context = context,
              latitude = latitude,
              longitude = longitude,
              label = title.ifBlank { displayAddress },
              customUrl = googleMapsUrl
            )
          }
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val w = size.width
          val h = size.height
          val minorRoad = Color(0xFFFFFFFF).copy(alpha = 0.85f)
          val majorRoad = Color(0xFFFDE68A).copy(alpha = 0.85f)
          val parkFill = Color(0xFFCDE5C4).copy(alpha = 0.7f)

          drawRect(color = parkFill, topLeft = Offset(w * 0.06f, h * 0.14f), size = androidx.compose.ui.geometry.Size(w * 0.24f, h * 0.35f))
          drawRect(color = parkFill, topLeft = Offset(w * 0.72f, h * 0.56f), size = androidx.compose.ui.geometry.Size(w * 0.22f, h * 0.32f))

          drawLine(minorRoad, Offset(0f, h * 0.25f), Offset(w, h * 0.42f), strokeWidth = 10f)
          drawLine(minorRoad, Offset(0f, h * 0.75f), Offset(w, h * 0.60f), strokeWidth = 8f)
          drawLine(minorRoad, Offset(w * 0.22f, 0f), Offset(w * 0.30f, h), strokeWidth = 9f)
          drawLine(minorRoad, Offset(w * 0.76f, 0f), Offset(w * 0.68f, h), strokeWidth = 8f)

          drawLine(majorRoad, Offset(0f, h * 0.52f), Offset(w, h * 0.48f), strokeWidth = 16f)
          drawLine(majorRoad, Offset(w * 0.49f, 0f), Offset(w * 0.52f, h), strokeWidth = 14f)

          drawCircle(
            color = Color(0xFF1A73E8).copy(alpha = 0.15f),
            radius = 52f,
            center = Offset(w * 0.5f, h * 0.5f)
          )
        }

        // Google Maps badge top-left
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color.White.copy(alpha = 0.94f),
          shadowElevation = 2.dp,
          modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(Icons.Default.Map, contentDescription = null, tint = Color(0xFF1A73E8), modifier = Modifier.size(15.dp))
            Text("Google Maps Pin", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElvoraCharcoal)
          }
        }

        // Coordinates chip top-right
        if (hasCoords) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = ElvoraCharcoal.copy(alpha = 0.85f),
            modifier = Modifier.align(Alignment.TopEnd).padding(10.dp)
          ) {
            Text(
              GoogleMapsLocationHelper.formatCoordinates(latitude!!, longitude!!),
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
          }
        }

        // Center Location Marker Pin
        Column(
          modifier = Modifier.align(Alignment.Center),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Box(
            modifier = Modifier
              .size(40.dp)
              .clip(CircleShape)
              .background(ElvoraPrimary)
              .border(2.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(Icons.Default.LocationOn, contentDescription = "Pinned Location", tint = Color.White, modifier = Modifier.size(22.dp))
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.96f),
            shadowElevation = 2.dp,
            modifier = Modifier.padding(top = 4.dp)
          ) {
            Text(
              title.ifBlank { "My Location" },
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              color = ElvoraCharcoal,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
          }
        }
      }

      // Details & Quick Actions
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(Icons.Default.Place, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(18.dp))
          Text(
            displayAddress,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }

        if (phone.isNotBlank()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .clickable { GoogleMapsLocationHelper.dialPhoneNumber(context, phone) }
              .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Icon(Icons.Default.Phone, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(18.dp))
            Text(
              phone,
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = ElvoraGreen,
              modifier = Modifier.weight(1f)
            )
            Text("Tap to call", fontSize = 11.sp, color = ElvoraGrayText)
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (onUseMyLocation != null) {
            OutlinedButton(
              onClick = onUseMyLocation,
              enabled = !isDetectingGps,
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
              modifier = Modifier.weight(1f).height(44.dp).testTag("use_my_gps_location_btn")
            ) {
              if (isDetectingGps) {
                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Locating...", fontSize = 12.sp, fontWeight = FontWeight.Bold)
              } else {
                Icon(Icons.Default.MyLocation, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Use My GPS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          Button(
            onClick = {
              GoogleMapsLocationHelper.openInGoogleMaps(
                context = context,
                latitude = latitude,
                longitude = longitude,
                label = title.ifBlank { displayAddress },
                customUrl = googleMapsUrl
              )
            },
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A73E8)),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier.weight(1f).height(44.dp).testTag("open_google_maps_btn")
          ) {
            Icon(Icons.Default.Directions, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Google Maps", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
