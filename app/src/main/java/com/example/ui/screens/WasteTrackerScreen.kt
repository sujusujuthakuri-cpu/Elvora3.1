package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WasteTrackerScreen(viewModel: ElvoraViewModel) {
  val wasteRecords by viewModel.wasteRecords.collectAsState()
  val inventory by viewModel.inventory.collectAsState()
  var showAddDialog by remember { mutableStateOf(false) }

  var itemName by remember { mutableStateOf("Tomatoes") }
  var quantity by remember { mutableStateOf("2.0") }
  var unit by remember { mutableStateOf("Kg") }
  var reason by remember { mutableStateOf("Expired") }
  var cost by remember { mutableStateOf("140") }
  var staffName by remember { mutableStateOf(viewModel.currentUserName) }

  val curr = viewModel.currencySymbol
  val totalWasteCost = wasteRecords.sumOf { it.cost }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Food Waste & Expiry Tracker", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          Button(
            onClick = { showAddDialog = true },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 12.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = "Log Waste", tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Log Waste", color = Color.White, fontSize = 13.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
        ) {
          Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
            Text("Monthly Waste Cost", color = Color.LightGray, fontSize = 14.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text("$curr ${String.format("%,.2f", totalWasteCost)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text("Track and minimize ingredient spoilage & expiry loss.", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
        }
      }

      item {
        Text("Waste & Expiry Records (${wasteRecords.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
      }

      if (wasteRecords.isEmpty()) {
        item {
          Text("No waste records logged yet.", color = ElvoraGrayText, fontSize = 14.sp)
        }
      } else {
        items(wasteRecords) { waste ->
          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
          ) {
            Row(
              modifier = Modifier.padding(16.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text(waste.itemName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  Surface(shape = RoundedCornerShape(4.dp), color = ElvoraPrimary.copy(alpha = 0.15f)) {
                    Text(waste.reason, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                  }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Quantity: ${waste.quantity} ${waste.unit} • Staff: ${waste.staffName}", fontSize = 13.sp, color = ElvoraGrayText)
              }
              Text("$curr ${String.format("%,.2f", waste.cost)}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
            }
          }
        }
      }
    }

    if (showAddDialog) {
      AlertDialog(
        onDismissRequest = { showAddDialog = false },
        title = { Text("Log Food Waste / Expiry", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (inventory.isNotEmpty()) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(inventory) { inv ->
                  FilterChip(
                    selected = itemName == inv.itemName,
                    onClick = {
                      itemName = inv.itemName
                      unit = inv.unit
                      cost = ((quantity.toDoubleOrNull() ?: 1.0) * inv.unitPrice).toInt().toString()
                    },
                    label = { Text(inv.itemName, fontSize = 11.sp) }
                  )
                }
              }
            }
            OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(value = quantity, onValueChange = { quantity = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(listOf("Expired", "Spoiled", "Over-prepared", "Damaged")) { r ->
                FilterChip(selected = reason == r, onClick = { reason = r }, label = { Text(r, fontSize = 11.sp) })
              }
            }
            OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Estimated Cost ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = staffName, onValueChange = { staffName = it }, label = { Text("Staff Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (itemName.isNotBlank()) {
                viewModel.recordWaste(
                  itemName = itemName.trim(),
                  quantity = quantity.toDoubleOrNull() ?: 1.0,
                  unit = unit.trim().ifBlank { "Kg" },
                  reason = reason,
                  cost = cost.toDoubleOrNull() ?: 100.0,
                  staffName = staffName.trim()
                )
                showAddDialog = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
          ) {
            Text("Log Waste", color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}
