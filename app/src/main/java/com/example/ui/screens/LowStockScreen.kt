package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LowStockScreen(viewModel: ElvoraViewModel) {
  val inventory by viewModel.inventory.collectAsState()
  val lowStockItems = inventory.filter { it.currentStock <= it.minStock }
  val curr = viewModel.currencySymbol

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Smart Low-Stock & Reorder", fontWeight = FontWeight.Bold) },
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
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraPrimary)
        ) {
          Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = Color.White, modifier = Modifier.size(32.dp))
            Column {
              Text("Inventory Reorder Alerts", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
              Text("${lowStockItems.size} ingredients are currently below minimum safety stock levels.", color = Color.LightGray, fontSize = 13.sp)
            }
          }
        }
      }

      if (lowStockItems.isEmpty()) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(48.dp))
              Spacer(modifier = Modifier.height(8.dp))
              Text("All stock levels are optimal!", fontWeight = FontWeight.Bold, color = ElvoraGrayText)
            }
          }
        }
      } else {
        items(lowStockItems) { item ->
          val requiredQty = ((item.minStock * 2) - item.currentStock).coerceAtLeast(1)
          val estimatedCost = item.unitPrice * requiredQty

          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(item.itemName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Surface(shape = RoundedCornerShape(4.dp), color = ElvoraPrimary.copy(alpha = 0.15f)) {
                  Text("CRITICAL LOW", modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                }
              }

              Text("${item.itemName} Stock Running Low – Only ${item.currentStock} ${item.unit} Remaining.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)

              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Current Stock: ${item.currentStock} ${item.unit}", fontSize = 12.sp, color = ElvoraGrayText)
                Text("Min Required: ${item.minStock} ${item.unit}", fontSize = 12.sp, color = ElvoraGrayText)
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Suggested Reorder: $requiredQty ${item.unit}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ElvoraBlue)
                Text("Est. Cost: $curr ${String.format("%,.0f", estimatedCost)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ElvoraPrimary)
              }

              Spacer(modifier = Modifier.height(4.dp))

              Button(
                onClick = { viewModel.reorderStockItem(item, requiredQty) },
                modifier = Modifier.fillMaxWidth().height(42.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                shape = RoundedCornerShape(8.dp)
              ) {
                Icon(Icons.Default.AddShoppingCart, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Quick Purchase Reorder ($requiredQty ${item.unit})", fontSize = 13.sp, color = Color.White)
              }
            }
          }
        }
      }
    }
  }
}
