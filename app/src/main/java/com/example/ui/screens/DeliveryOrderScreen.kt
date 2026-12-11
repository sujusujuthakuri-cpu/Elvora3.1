package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.OrderEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeliveryOrderScreen(viewModel: ElvoraViewModel) {
  var customerName by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }
  var orderItems by remember { mutableStateOf("1x Chicken Biryani, 2x Garlic Naan") }
  var deliveryCharge by remember { mutableStateOf("150") }
  var totalAmount by remember { mutableStateOf("780") }

  val curr = viewModel.currencySymbol

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Delivery Order Management", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      item {
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Customer Information", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("Customer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Delivery Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = orderItems, onValueChange = { orderItems = it }, label = { Text("Order Items Summary") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = deliveryCharge, onValueChange = { deliveryCharge = it }, label = { Text("Delivery Charge ($curr)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = totalAmount, onValueChange = { totalAmount = it }, label = { Text("Total Amount ($curr)") }, singleLine = true, modifier = Modifier.fillMaxWidth())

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
