package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
fun CreateOrderScreen(viewModel: ElvoraViewModel) {
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
  val tables by viewModel.tables.collectAsStateWithLifecycle()

  var orderType by remember { mutableStateOf("Dine-in") }
  var selectedTable by remember { mutableStateOf("Table 1") }
  var customerName by remember { mutableStateOf("Walk-in Guest") }
  var paymentMethod by remember { mutableStateOf("Cash") }
  var discountInput by remember { mutableStateOf("0") }

  val menuItemsById = remember(menuItems) { menuItems.associateBy { it.id } }

  // Cart: Map of MenuItemId to Quantity
  val cart = remember { mutableStateMapOf<Long, Int>() }
  LaunchedEffect(Unit) {
    viewModel.consumePreselectedMenuItem()?.let { id ->
      cart[id] = (cart[id] ?: 0) + 1
    }
  }

  val subtotal by remember(menuItemsById) {
    derivedStateOf {
      cart.entries.sumOf { entry ->
        (menuItemsById[entry.key]?.price ?: 0.0) * entry.value
      }
    }
  }
  val discount = discountInput.toDoubleOrNull() ?: 0.0
  val taxPercent = viewModel.taxRatePercent
  val curr = viewModel.currencySymbol
  val tax = ((subtotal - discount).coerceAtLeast(0.0)) * (taxPercent / 100.0)
  val total = (subtotal - discount + tax).coerceAtLeast(0.0)

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Create New Order", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    bottomBar = {
      Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Subtotal", color = ElvoraGrayText)
            Text("$curr ${String.format("%,.2f", subtotal)}", fontWeight = FontWeight.SemiBold)
          }
          if (discount > 0) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text("Discount", color = ElvoraGrayText)
              Text("- $curr ${String.format("%,.2f", discount)}", color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tax / VAT (${taxPercent.toInt()}%)", color = ElvoraGrayText)
            Text("$curr ${String.format("%,.2f", tax)}", fontWeight = FontWeight.SemiBold)
          }
          Spacer(modifier = Modifier.height(4.dp))
          HorizontalDivider()
          Spacer(modifier = Modifier.height(4.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Total Amount", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("$curr ${String.format("%,.2f", total)}", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ElvoraPrimary)
          }
          Spacer(modifier = Modifier.height(12.dp))
          Button(
            onClick = {
              if (subtotal > 0) {
                val itemsSummary = cart.entries.joinToString(", ") { entry ->
                  val item = menuItemsById[entry.key]
                  "${entry.value}x ${item?.name ?: ""}"
                }
                val orderNumber = "ORD-${1005 + (0..900).random()}"
                viewModel.createOrder(
                  OrderEntity(
                    orderNumber = orderNumber,
                    orderType = orderType,
                    tableName = if (orderType == "Dine-in") selectedTable else orderType,
                    customerName = customerName.ifBlank { "Walk-in Guest" },
                    itemsSummary = itemsSummary,
                    totalAmount = total,
                    discount = discount,
                    tax = tax,
                    status = "Active",
                    paymentMethod = paymentMethod
                  )
                )
                viewModel.navigateTo(ElvoraScreen.Orders)
              }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(12.dp),
            enabled = subtotal > 0
          ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Place Order & Send KOT", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
          }
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      // Order Configuration
      item {
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Order Type", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("Dine-in", "Takeaway", "Delivery").forEach { type ->
                OutlinedButton(
                  onClick = { orderType = type },
                  modifier = Modifier.weight(1f),
                  colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (orderType == type) ElvoraPrimary.copy(alpha = 0.1f) else Color.Transparent,
                    contentColor = if (orderType == type) ElvoraPrimary else ElvoraGrayText
                  ),
                  border = BorderStroke(1.dp, if (orderType == type) ElvoraPrimary else ElvoraBorderColor)
                ) {
                  Text(type, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
              }
            }

            if (orderType == "Dine-in") {
              Text("Select Table", fontWeight = FontWeight.Bold, fontSize = 14.sp)
              if (tables.isNotEmpty()) {
                val selectedIndex = tables.indexOfFirst {
                  selectedTable == it.tableName || selectedTable == "${it.tableNumber} • ${it.tableName}"
                }.coerceAtLeast(0)
                ScrollableTabRow(
                  selectedTabIndex = selectedIndex,
                  edgePadding = 0.dp,
                  containerColor = MaterialTheme.colorScheme.surface
                ) {
                  tables.forEach { table ->
                    val formatted = if (table.tableNumber.isNotBlank()) "${table.tableNumber} • ${table.tableName}" else table.tableName
                    val label = if (table.tableNumber.isNotBlank()) "${table.tableNumber} (${table.tableName})" else table.tableName
                    Tab(
                      selected = selectedTable == table.tableName || selectedTable == formatted,
                      onClick = { selectedTable = formatted },
                      text = { Text(label) }
                    )
                  }
                }
              } else {
                Text("Loading tables...", fontSize = 12.sp, color = ElvoraGrayText)
              }
            }

            OutlinedTextField(
              value = customerName,
              onValueChange = { customerName = it },
              label = { Text("Customer Name") },
              modifier = Modifier.fillMaxWidth(),
              singleLine = true
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              OutlinedTextField(
                value = discountInput,
                onValueChange = { discountInput = it },
                label = { Text("Discount (Rs.)") },
                modifier = Modifier.weight(1f),
                singleLine = true
              )
              
              Column(modifier = Modifier.weight(1f)) {
                Text("Payment", fontSize = 12.sp, color = ElvoraGrayText)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  listOf("Cash", "Esewa", "Card").forEach { pm ->
                    FilterChip(
                      selected = paymentMethod == pm,
                      onClick = { paymentMethod = pm },
                      label = { Text(pm, fontSize = 11.sp) }
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Menu Catalog Selection
      item {
        Text("Select Food Items", fontWeight = FontWeight.Bold, fontSize = 16.sp)
      }

      items(menuItems, key = { it.id }) { item ->
        val qty = cart[item.id] ?: 0
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
          Row(
            modifier = Modifier.padding(12.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            com.example.ui.components.DishImage(
              imageUrl = item.imageUrl,
              contentDescription = item.name,
              modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
              fallbackIconSize = 24.dp
            )
            Column(modifier = Modifier.weight(1f)) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Surface(
                  shape = RoundedCornerShape(4.dp),
                  color = if (item.isVeg) ElvoraGreen.copy(alpha = 0.15f) else ElvoraPrimary.copy(alpha = 0.15f)
                ) {
                  Text(
                    if (item.isVeg) "VEG" else "NON-VEG",
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (item.isVeg) ElvoraGreen else ElvoraPrimary
                  )
                }
              }
              Spacer(modifier = Modifier.height(2.dp))
              Text(item.category, fontSize = 12.sp, color = ElvoraGrayText)
              Spacer(modifier = Modifier.height(4.dp))
              Text("Rs. ${item.price}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = ElvoraPrimary)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (qty > 0) {
                IconButton(
                  onClick = { if (qty > 1) cart[item.id] = qty - 1 else cart.remove(item.id) },
                  modifier = Modifier.size(32.dp).background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(8.dp))
                ) {
                  Icon(Icons.Default.Remove, contentDescription = "Decrease", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(16.dp))
                }
                Text(qty.toString(), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 4.dp))
              }
              IconButton(
                onClick = { cart[item.id] = qty + 1 },
                modifier = Modifier.size(32.dp).background(ElvoraPrimary, RoundedCornerShape(8.dp))
              ) {
                Icon(Icons.Default.Add, contentDescription = "Increase", tint = Color.White, modifier = Modifier.size(16.dp))
              }
            }
          }
        }
      }
    }
  }
}
