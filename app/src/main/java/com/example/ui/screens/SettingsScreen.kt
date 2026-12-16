package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.location.GoogleMapsLocationHelper
import com.example.ui.components.GoogleMapLocationPreviewCard
import com.example.ui.components.rememberGpsLocationController
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val soundState by viewModel.soundSettings.collectAsState()

  var restaurantName by remember(viewModel.activeRestaurantId) { mutableStateOf(viewModel.activeRestaurantName) }
  var customPhone by remember(viewModel.activeRestaurantId) { mutableStateOf(viewModel.activeRestaurantPhone) }
  var locationAddress by remember(viewModel.activeRestaurantId) { mutableStateOf(viewModel.activeRestaurantAddress) }
  var locationCity by remember(viewModel.activeRestaurantId) { mutableStateOf(viewModel.activeRestaurantCity) }
  var latitudeText by remember(viewModel.activeRestaurantId) {
    mutableStateOf(String.format(Locale.US, "%.5f", viewModel.activeRestaurantLatitude))
  }
  var longitudeText by remember(viewModel.activeRestaurantId) {
    mutableStateOf(String.format(Locale.US, "%.5f", viewModel.activeRestaurantLongitude))
  }
  var googleMapsUrl by remember(viewModel.activeRestaurantId) { mutableStateOf(viewModel.activeRestaurantMapsUrl) }

  var currency by remember(viewModel.activeRestaurantId) { mutableStateOf(viewModel.currencyLabel) }
  var taxRate by remember(viewModel.activeRestaurantId) { mutableStateOf(viewModel.taxRatePercent.toInt().toString()) }
  var notificationsEnabled by remember { mutableStateOf(viewModel.notificationsEnabled) }

  val parsedLat = latitudeText.toDoubleOrNull()
  val parsedLng = longitudeText.toDoubleOrNull()

  val gpsController = rememberGpsLocationController(
    onLocationDetected = { detected ->
      locationAddress = detected.address
      if (detected.city.isNotBlank()) {
        locationCity = detected.city
      }
      latitudeText = String.format(Locale.US, "%.5f", detected.latitude)
      longitudeText = String.format(Locale.US, "%.5f", detected.longitude)
      googleMapsUrl = detected.googleMapsUrl
      viewModel.showMessage("GPS Location updated: ${detected.address}")
    },
    onError = { err ->
      viewModel.showMessage(err)
    }
  )

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Customization & Settings", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .padding(padding)
        .fillMaxSize()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // 1. Restaurant Profile & Customization Number
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Storefront, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(20.dp))
              Text("Business Profile & ${stringResource(R.string.customization_number_title)}", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            }
            OutlinedTextField(
              value = restaurantName,
              onValueChange = { restaurantName = it },
              label = { Text("Business Name") },
              leadingIcon = { Icon(Icons.Default.Restaurant, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_business_name_input")
            )
            OutlinedTextField(
              value = customPhone,
              onValueChange = { input ->
                customPhone = input.filter { ch -> ch.isDigit() || ch == '+' || ch == '-' || ch == ' ' }
              },
              label = { Text("Customization Number (Contact / Order Phone)") },
              placeholder = { Text("+977 9841234567") },
              leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = ElvoraGreen) },
              trailingIcon = {
                if (GoogleMapsLocationHelper.isValidPhoneNumber(customPhone)) {
                  IconButton(onClick = { GoogleMapsLocationHelper.dialPhoneNumber(context, customPhone) }) {
                    Icon(Icons.Default.Call, contentDescription = stringResource(R.string.call_number), tint = ElvoraGreen)
                  }
                }
              },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              supportingText = {
                Text(
                  if (customPhone.isBlank() || GoogleMapsLocationHelper.isValidPhoneNumber(customPhone)) {
                    "Shown on your digital menu & receipt for customer calls"
                  } else {
                    "Enter a valid 6–15 digit phone number"
                  },
                  fontSize = 11.sp
                )
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_custom_phone_input")
            )

            Text("Currency", fontSize = 12.sp, color = ElvoraGrayText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("NPR (Rs.)", "USD ($)", "INR (₹)").forEach { curr ->
                FilterChip(selected = currency == curr, onClick = { currency = curr }, label = { Text(curr, fontSize = 12.sp) })
              }
            }
            OutlinedTextField(
              value = currency,
              onValueChange = { currency = it },
              label = { Text("Currency Settings") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            Text("Quick Tax / VAT %", fontSize = 12.sp, color = ElvoraGrayText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("0", "5", "13", "18").forEach { pct ->
                FilterChip(selected = taxRate == pct, onClick = { taxRate = pct }, label = { Text("$pct%", fontSize = 12.sp) })
              }
            }
            OutlinedTextField(
              value = taxRate,
              onValueChange = { taxRate = it.filter { ch -> ch.isDigit() || ch == '.' } },
              label = { Text("Tax / VAT Rate (%)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
        }
      }

      // 2. My Location & Google Map Customization
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF1A73E8), modifier = Modifier.size(20.dp))
              Text(stringResource(R.string.customization_location_title), fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            }

            GoogleMapLocationPreviewCard(
              title = restaurantName.ifBlank { viewModel.activeRestaurantName },
              address = locationAddress,
              city = locationCity,
              phone = customPhone,
              latitude = parsedLat,
              longitude = parsedLng,
              googleMapsUrl = googleMapsUrl,
              isDetectingGps = gpsController.isDetecting,
              onUseMyLocation = { gpsController.requestCurrentLocation() }
            )

            OutlinedTextField(
              value = locationAddress,
              onValueChange = { locationAddress = it },
              label = { Text("My Location / Street Address") },
              placeholder = { Text("e.g. Durbar Marg, Kathmandu") },
              leadingIcon = { Icon(Icons.Default.Place, contentDescription = null, tint = ElvoraPrimary) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_location_address_input")
            )

            OutlinedTextField(
              value = locationCity,
              onValueChange = { locationCity = it },
              label = { Text("City / Area") },
              leadingIcon = { Icon(Icons.Default.LocationCity, contentDescription = null) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_location_city_input")
            )

            OutlinedTextField(
              value = googleMapsUrl,
              onValueChange = { newVal ->
                googleMapsUrl = newVal
                GoogleMapsLocationHelper.parseCoordinatesFromGoogleMapsUrl(newVal)?.let { (lat, lng) ->
                  latitudeText = String.format(Locale.US, "%.5f", lat)
                  longitudeText = String.format(Locale.US, "%.5f", lng)
                }
              },
              label = { Text("Google Maps Link / Pin URL") },
              placeholder = { Text("Paste Google Maps share link or coordinates") },
              leadingIcon = { Icon(Icons.Default.Map, contentDescription = null, tint = Color(0xFF1A73E8)) },
              trailingIcon = {
                if (googleMapsUrl.isNotBlank()) {
                  IconButton(onClick = { googleMapsUrl = "" }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear link")
                  }
                }
              },
              supportingText = {
                Text("Paste a Google Maps URL to auto-pin coordinates, or tap 'Use My GPS'.", fontSize = 11.sp)
              },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("settings_google_maps_url_input")
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = latitudeText,
                onValueChange = { ch ->
                  latitudeText = ch.filter { it.isDigit() || it == '.' || it == '-' }
                },
                label = { Text("Latitude") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("settings_latitude_input")
              )
              OutlinedTextField(
                value = longitudeText,
                onValueChange = { ch ->
                  longitudeText = ch.filter { it.isDigit() || it == '.' || it == '-' }
                },
                label = { Text("Longitude") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("settings_longitude_input")
              )
            }
          }
        }
      }

      // 2b. Multi-Device Access & Shareable HTTPS Link
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clickable { viewModel.navigateTo(ElvoraScreen.MultiDeviceShare) }
            .testTag("settings_multi_device_share_card")
        ) {
          Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Devices, contentDescription = "Multi-Device HTTPS Portal", tint = ElvoraGreen, modifier = Modifier.size(24.dp))
              Column {
                Text("Multi-Device HTTPS Portal & Share Link", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
                Text(
                  "Copy or share your public HTTPS link via WhatsApp, Messenger, SMS & manage team emails.",
                  fontSize = 11.sp,
                  color = ElvoraGrayText
                )
              }
            }
            Icon(Icons.Default.ChevronRight, contentDescription = "Open Multi-Device Share", tint = ElvoraGrayText)
          }
        }
      }

      // 3. Preferences
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
             Text("Appearance & Luxury Theme", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)

            Text("Select Theme Mode", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              listOf(
                com.example.ui.theme.ThemeModeOption.LIGHT to "Light Mode",
                com.example.ui.theme.ThemeModeOption.DARK to "Dark Mode",
                com.example.ui.theme.ThemeModeOption.SYSTEM to "System Default"
              ).forEach { (modeOption, label) ->
                val isSelected = com.example.ui.theme.AlvorazThemeManager.themeMode == modeOption
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    com.example.ui.theme.AlvorazThemeManager.changeThemeMode(modeOption)
                    viewModel.showMessage("Switched to $label")
                  },
                  label = { Text(label, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                  modifier = Modifier.weight(1f)
                )
              }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Low-Stock & KDS Notifications", fontWeight = FontWeight.Medium)
              Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
            }

            HorizontalDivider()

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Table Order Notification Sounds", fontWeight = FontWeight.SemiBold)
                Text("Real-time table-wise order & completion chimes", fontSize = 11.sp, color = ElvoraGrayText)
              }
              Switch(
                checked = soundState.soundSystemEnabled,
                onCheckedChange = { enabled ->
                  if (enabled) viewModel.enableSoundSystem()
                  else viewModel.updateSoundSettings(soundState.copy(soundSystemEnabled = false))
                }
              )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { viewModel.testNewOrderSound() },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.Notifications, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test New Order", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
              OutlinedButton(
                onClick = { viewModel.testOrderCompletedSound() },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.DoneAll, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test Completed", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }

            TextButton(
              onClick = { viewModel.navigateTo(ElvoraScreen.SoundSettings) },
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("Open Sound Settings & History Dashboard →", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }

      item {
        OutlinedButton(
          onClick = { viewModel.loadMissingDemoData() },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Load / Restore Demo Menu, Orders & Data", fontWeight = FontWeight.Bold, color = ElvoraPrimary)
        }
      }

      item {
        Button(
          onClick = {
            viewModel.updateSettings(
              businessName = restaurantName,
              currency = currency,
              taxInput = taxRate,
              pushEnabled = notificationsEnabled,
              phone = customPhone,
              address = locationAddress,
              city = locationCity,
              latitude = parsedLat ?: viewModel.activeRestaurantLatitude,
              longitude = parsedLng ?: viewModel.activeRestaurantLongitude,
              googleMapsUrl = googleMapsUrl
            )
            viewModel.navigateBack()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_settings_button"),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Save Configuration", fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }
  }
}
