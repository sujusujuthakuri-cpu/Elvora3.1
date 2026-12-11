package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestaurantRegistrationScreen(
  viewModel: ElvoraViewModel,
  onBackClick: () -> Unit
) {
  var restaurantName by remember { mutableStateOf("") }
  var restaurantType by remember { mutableStateOf("Restaurant") }
  var phone by remember { mutableStateOf(viewModel.currentUserPhone) }
  var email by remember { mutableStateOf(viewModel.currentUserEmail) }
  var city by remember { mutableStateOf("Kathmandu") }
  var address by remember { mutableStateOf("") }
  var currency by remember { mutableStateOf("NPR (Rs.)") }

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
        Text("Configure your business workspace in ELVORA.", fontSize = 13.sp, color = ElvoraGrayText)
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
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Restaurant Phone") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Restaurant Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City / State") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Full Address") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency (Default: NPR Rs.)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
      }
      item {
        Button(
          onClick = {
            if (isFormValid) {
              viewModel.registerRestaurant(restaurantName, restaurantType, phone, email, city, address, currency) {}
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
