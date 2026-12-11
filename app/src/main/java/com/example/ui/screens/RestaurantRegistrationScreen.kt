package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.location.GoogleMapsLocationHelper
import com.example.ui.components.rememberGpsLocationController
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantRegistrationScreen(
  viewModel: ElvoraViewModel,
  onBackClick: () -> Unit
) {
  val context = LocalContext.current
  var restaurantName by remember { mutableStateOf("") }
  var restaurantType by remember { mutableStateOf("Restaurant") }
  var phone by remember { mutableStateOf(viewModel.currentUserPhone) }
  var email by remember { mutableStateOf(viewModel.currentUserEmail) }
  var city by remember { mutableStateOf("Kathmandu") }
  var address by remember { mutableStateOf("") }
  var latitude by remember { mutableDoubleStateOf(27.7116) }
  var longitude by remember { mutableDoubleStateOf(85.3156) }
  var googleMapsUrl by remember { mutableStateOf("") }
  var currency by remember { mutableStateOf("NPR (Rs.)") }

  val gpsController = rememberGpsLocationController(
    onLocationDetected = { detected ->
      address = detected.address
      if (detected.city.isNotBlank()) city = detected.city
      latitude = detected.latitude
      longitude = detected.longitude
      googleMapsUrl = detected.googleMapsUrl
      viewModel.showMessage("GPS Location captured: ${detected.address}")
    },
    onError = { err -> viewModel.showMessage(err) }
  )

  val categories = listOf("Cafe", "Restaurant", "Bakery", "Coffee Shop", "Fast Food", "Hotel Restaurant", "Other")
  val isFormValid = restaurantName.isNotBlank() && address.isNotBlank()

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Register Your Restaurant", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBackClick) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      item {
        Text("Restaurant Details", fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text("Configure your business workspace, contact number & Google Map pin in ELVORA.", fontSize = 13.sp, color = ElvoraGrayText)
      }
      item {
        OutlinedTextField(value = restaurantName, onValueChange = { restaurantName = it }, label = { Text("Restaurant Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        Text("Restaurant Category", fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(categories) { type ->
            FilterChip(selected = restaurantType == type, onClick = { restaurantType = type }, label = { Text(type, fontSize = 12.sp) })
          }
        }
      }
      item {
        OutlinedTextField(
          value = phone,
          onValueChange = { ch -> phone = ch.filter { it.isDigit() || it == '+' || it == '-' || it == ' ' } },
          label = { Text("Customization Phone Number") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          modifier = Modifier.fillMaxWidth(),
          singleLine = true
        )
      }
      item {
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Restaurant Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City / State") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Full Address / My Location") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        OutlinedTextField(
          value = googleMapsUrl,
          onValueChange = { newVal ->
            googleMapsUrl = newVal
            GoogleMapsLocationHelper.parseCoordinatesFromGoogleMapsUrl(newVal)?.let { (lat, lng) ->
              latitude = lat
              longitude = lng
            }
          },
          label = { Text("Google Maps Link (Optional)") },
          placeholder = { Text("Paste Google Maps link or use GPS") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true
        )
      }
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { gpsController.requestCurrentLocation() },
            enabled = !gpsController.isDetecting,
            modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(10.dp)
          ) {
            if (gpsController.isDetecting) {
              CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Locating...", fontSize = 12.sp)
            } else {
              Icon(Icons.Default.MyLocation, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Use My GPS", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
          }
          OutlinedButton(
            onClick = {
              GoogleMapsLocationHelper.openInGoogleMaps(
                context = context,
                latitude = latitude,
                longitude = longitude,
                label = restaurantName.ifBlank { address },
                customUrl = googleMapsUrl
              )
            },
            modifier = Modifier.weight(1f).height(44.dp),
            shape = RoundedCornerShape(10.dp)
          ) {
            Icon(Icons.Default.Map, contentDescription = null, tint = Color(0xFF1A73E8), modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Google Maps", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A73E8))
          }
        }
        Text(
          "Pinned: ${String.format(Locale.US, "%.5f, %.5f", latitude, longitude)}",
          fontSize = 11.sp,
          color = ElvoraGrayText,
          modifier = Modifier.padding(top = 4.dp)
        )
      }
      item {
        OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency (Default: NPR Rs.)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        Button(
          onClick = {
            if (isFormValid) {
              viewModel.registerRestaurant(
                name = restaurantName,
                type = restaurantType,
                phone = phone,
                email = email,
                city = city,
                address = address,
                currency = currency,
                latitude = latitude,
                longitude = longitude,
                googleMapsUrl = googleMapsUrl
              ) {}
            }
          },
          modifier = Modifier.fillMaxWidth().height(50.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(12.dp),
          enabled = isFormValid
        ) {
          Text("Continue to Subscription Plans", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
        }
      }
    }
  }
}
