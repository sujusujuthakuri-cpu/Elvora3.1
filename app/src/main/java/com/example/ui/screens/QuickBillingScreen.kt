package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.OrderEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickBillingScreen(viewModel: ElvoraViewModel) {
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
  var customerName by remember { mutableStateOf("Quick Walk-in") }
  var paymentMethod by remember { mutableStateOf("Cash") }
  val cart = remember { mutableStateMapOf<Long, Int>() }
  val menuItemsById = remember(menuItems) { menuItems.associateBy { it.id } }

  val subtotal by remember(menuItemsById) {
    derivedStateOf {
      cart.entries.sumOf { entry ->
        (menuItemsById[entry.key]?.price ?: 0.0) * entry.value
      }
    }
  }
  val taxPercent = viewModel.taxRatePercent
  val curr = viewModel.currencySymbol
  val tax = subtotal * (taxPercent / 100.0)
  val total = subtotal + tax

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("ELVORA Quick Billing POS", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    bottomBar = {
      Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Subtotal: $curr ${String.format("%,.2f", subtotal)}", color = ElvoraGrayText)
            Text("Tax (${taxPercent.toInt()}%): $curr ${String.format("%,.2f", tax)}", color = ElvoraGrayText)
          }
          Spacer(modifier = Modifier.height(4.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Total: $curr ${String.format("%,.2f", total)}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ElvoraPrimary)
            Button(
              onClick = {
                if (subtotal > 0) {
                  val itemsSummary = cart.entries.joinToString(", ") { entry ->
                    val item = menuItemsById[entry.key]
                    "${entry.value}x ${item?.name ?: ""}"
                  }
                  viewModel.createOrder(
                    OrderEntity(
                      orderNumber = "QB-${(1000..9999).random()}",
                      orderType = "Quick Billing",
                      tableName = "Counter",
                      customerName = customerName,
                      itemsSummary = itemsSummary,
                      totalAmount = total,
                      tax = tax,
                      status = "Completed",
                      paymentMethod = paymentMethod
                    )
                  )
                  viewModel.navigateTo(ElvoraScreen.Orders)
                }
              },
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(10.dp),
              enabled = subtotal > 0
            ) {
              Icon(Icons.Default.Print, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Complete & Bill", color = Color.White)
            }
          }
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      item {
        OutlinedTextField(
          value = customerName,
          onValueChange = { customerName = it },
          label = { Text("Customer Name / Table") },
          modifier = Modifier.fillMaxWidth(),
          singleLine = true
        )
      }
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf("Cash", "Card", "Esewa", "Fonepay").forEach { pm ->
            FilterChip(selected = paymentMethod == pm, onClick = { paymentMethod = pm }, label = { Text(pm, fontSize = 12.sp) })
          }
        }
      }
      item {
        Text("Select Items for Quick Billing", fontWeight = FontWeight.Bold, fontSize = 16.sp)
      }
      items(menuItems, key = { it.id }) { item ->
        val qty = cart[item.id] ?: 0
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            com.example.ui.components.DishImage(
              imageUrl = item.imageUrl,
              contentDescription = item.name,
              modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)),
              fallbackIconSize = 22.dp
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
              Text("Rs. ${item.price}", color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (qty > 0) {
                IconButton(onClick = { if (qty > 1) cart[item.id] = qty - 1 else cart.remove(item.id) }, modifier = Modifier.size(32.dp)) {
                  Icon(Icons.Default.Remove, contentDescription = "Decrease")
                }
                Text(qty.toString(), fontWeight = FontWeight.Bold, fontSize = 16.sp)
              }
              IconButton(onClick = { cart[item.id] = qty + 1 }, modifier = Modifier.size(32.dp).background(ElvoraPrimary, RoundedCornerShape(8.dp))) {
                Icon(Icons.Default.Add, contentDescription = "Increase", tint = Color.White)
              }
            }
          }
        }
      }
    }
  }
}
