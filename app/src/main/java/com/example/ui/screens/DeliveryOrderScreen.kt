package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OrderEntity
import com.example.location.GoogleMapsLocationHelper
import com.example.ui.components.rememberGpsLocationController
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryOrderScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  var customerName by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }
  var latitude by remember { mutableStateOf<Double?>(null) }
  var longitude by remember { mutableStateOf<Double?>(null) }
  var mapsLink by remember { mutableStateOf("") }
  var orderItems by remember { mutableStateOf("1x Chicken Biryani, 2x Garlic Naan") }
  var deliveryCharge by remember { mutableStateOf("150") }
  var totalAmount by remember { mutableStateOf("780") }

  val curr = viewModel.currencySymbol
  val gpsController = rememberGpsLocationController(
    onLocationDetected = { detected ->
      address = listOf(detected.address, detected.city)
        .filter { it.isNotBlank() }
        .distinct()
        .joinToString(", ")
      latitude = detected.latitude
      longitude = detected.longitude
      mapsLink = detected.googleMapsUrl
      viewModel.showMessage("Delivery GPS location detected.")
    },
    onError = { err -> viewModel.showMessage(err) }
  )

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Delivery Order Management", fontWeight = FontWeight.Bold) },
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
      item {
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Customer & Delivery Location", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("Customer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
              value = phone,
              onValueChange = { ch -> phone = ch.filter { it.isDigit() || it == '+' || it == '-' || it == ' ' } },
              label = { Text("Phone Number") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = address,
              onValueChange = { address = it },
              label = { Text("Delivery Address") },
              leadingIcon = { Icon(Icons.Default.Place, contentDescription = null, tint = ElvoraPrimary) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = mapsLink,
              onValueChange = { newVal ->
                mapsLink = newVal
                GoogleMapsLocationHelper.parseCoordinatesFromGoogleMapsUrl(newVal)?.let { (lat, lng) ->
                  latitude = lat
                  longitude = lng
                }
              },
              label = { Text("Google Maps Pin Link (Optional)") },
              placeholder = { Text("Paste Google Maps link or tap Use My GPS") },
              leadingIcon = { Icon(Icons.Default.Map, contentDescription = null, tint = Color(0xFF1A73E8)) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { gpsController.requestCurrentLocation() },
                enabled = !gpsController.isDetecting,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(44.dp).testTag("delivery_use_gps_btn")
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
                    label = address.ifBlank { viewModel.activeRestaurantAddress },
                    customUrl = mapsLink
                  )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(44.dp).testTag("delivery_open_maps_btn")
              ) {
                Icon(Icons.Default.Directions, contentDescription = null, tint = Color(0xFF1A73E8), modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Google Maps", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A73E8))
              }
            }

            if (GoogleMapsLocationHelper.hasValidCoordinates(latitude, longitude)) {
              Text(
                "Pinned GPS: ${String.format(Locale.US, "%.5f, %.5f", latitude, longitude)}",
                fontSize = 11.sp,
                color = ElvoraGreen,
                fontWeight = FontWeight.SemiBold
              )
            }

            OutlinedTextField(value = orderItems, onValueChange = { orderItems = it }, label = { Text("Order Items Summary") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = deliveryCharge, onValueChange = { deliveryCharge = it }, label = { Text("Delivery Charge ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = totalAmount, onValueChange = { totalAmount = it }, label = { Text("Total Amount ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())

            Spacer(modifier = Modifier.height(8.dp))

            Button(
              onClick = {
                if (customerName.isNotBlank() && orderItems.isNotBlank()) {
                  viewModel.createOrder(
                    OrderEntity(
                      orderNumber = "DEL-${(1000..9999).random()}",
                      orderType = "Delivery",
                      tableName = address.ifBlank { "Online Delivery" },
                      customerName = customerName.trim(),
                      itemsSummary = orderItems.trim(),
                      totalAmount = totalAmount.toDoubleOrNull() ?: 800.0,
                      status = "Active",
                      paymentMethod = "Cash on Delivery"
                    )
                  )
                  viewModel.navigateTo(ElvoraScreen.Orders)
                }
              },
              modifier = Modifier.fillMaxWidth().height(48.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(10.dp),
              enabled = customerName.isNotBlank() && orderItems.isNotBlank()
            ) {
              Icon(Icons.Default.DeliveryDining, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Dispatch Delivery Order", fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }
  }
}
