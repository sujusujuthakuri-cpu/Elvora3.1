package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@Composable
fun ReportsScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val orders by viewModel.orders.collectAsStateWithLifecycle()
  val transactions by viewModel.transactions.collectAsStateWithLifecycle()
  val inventory by viewModel.inventory.collectAsStateWithLifecycle()
  val wasteRecords by viewModel.wasteRecords.collectAsStateWithLifecycle()

  var selectedPeriod by remember { mutableStateOf("All Time") }
  var showExportPreview by remember { mutableStateOf(false) }

  val now = remember(selectedPeriod) { System.currentTimeMillis() }
  val periodMillis = when (selectedPeriod) {
    "Today" -> 24L * 60 * 60 * 1000
    "Weekly" -> 7L * 24 * 60 * 60 * 1000
    "Monthly" -> 30L * 24 * 60 * 60 * 1000
    else -> Long.MAX_VALUE
  }

  val filteredOrders = remember(orders, selectedPeriod, now) {
    orders.filter { it.status != "Cancelled" && (selectedPeriod == "All Time" || (now - it.timestamp) <= periodMillis) }
  }
  val filteredTx = remember(transactions, selectedPeriod, now) {
    transactions.filter { selectedPeriod == "All Time" || (now - it.date) <= periodMillis }
  }

  val curr = viewModel.currencySymbol
  val totalSales = remember(filteredOrders) { filteredOrders.sumOf { it.totalAmount } }
  val avgTicket = remember(filteredOrders, totalSales) {
    if (filteredOrders.isEmpty()) 0.0 else totalSales / filteredOrders.size
  }
  val totalTax = remember(filteredOrders) { filteredOrders.sumOf { it.tax } }
  val totalPurchases = remember(filteredTx) { filteredTx.filter { it.type == "Purchase" }.sumOf { it.amount } }
  val totalExpenses = remember(filteredTx) { filteredTx.filter { it.type == "Expense" }.sumOf { it.amount } }
  val totalWaste = remember(wasteRecords) { wasteRecords.sumOf { it.cost } }
  val stockValue = remember(inventory) { inventory.sumOf { it.currentStock * it.unitPrice } }

  // Dynamically parse item quantities from order summaries
  val bestSellers = remember(filteredOrders) {
    val counts = mutableMapOf<String, Int>()
    filteredOrders.forEach { order ->
      order.itemsSummary.split(",").forEach { token ->
        val trimmed = token.trim()
        val match = Regex("""^(\d+)x\s+(.+)$""").find(trimmed)
        if (match != null) {
          val qty = match.groupValues[1].toIntOrNull() ?: 1
          val dish = match.groupValues[2].trim()
          counts[dish] = (counts[dish] ?: 0) + qty
        } else if (trimmed.isNotBlank()) {
          counts[trimmed] = (counts[trimmed] ?: 0) + 1
        }
      }
    }
    counts.entries.sortedByDescending { it.value }.take(5)
  }

  val csvReportText = remember(filteredOrders, totalSales, totalPurchases, totalExpenses, totalWaste, selectedPeriod) {
    buildString {
      appendLine("ELVORA Restaurant Report ($selectedPeriod)")
      appendLine("Restaurant,${viewModel.activeRestaurantName}")
      appendLine("Metric,Value")
      appendLine("Total Orders,${filteredOrders.size}")
      appendLine("Gross Sales,$curr ${String.format("%.2f", totalSales)}")
      appendLine("Average Order Value,$curr ${String.format("%.2f", avgTicket)}")
      appendLine("Tax Collected,$curr ${String.format("%.2f", totalTax)}")
      appendLine("Purchases,$curr ${String.format("%.2f", totalPurchases)}")
      appendLine("Expenses,$curr ${String.format("%.2f", totalExpenses)}")
      appendLine("Waste Cost,$curr ${String.format("%.2f", totalWaste)}")
      appendLine()
      appendLine("Top Selling Items,Quantity")
      bestSellers.forEach { (dish, qty) -> appendLine("\"$dish\",$qty") }
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Today", "Weekly", "Monthly", "All Time").forEach { period ->
          FilterChip(
            selected = selectedPeriod == period,
            onClick = { selectedPeriod = period },
            label = { Text(period, fontSize = 12.sp) }
          )
        }
      }
    }

    item {
      Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Sales & Tax Summary ($selectedPeriod)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
          Spacer(modifier = Modifier.height(12.dp))
          ReportRow("Total Orders", "${filteredOrders.size}")
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
          ReportRow("Gross Sales", "$curr ${String.format("%,.2f", totalSales)}")
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
          ReportRow("Average Order Value", "$curr ${String.format("%,.2f", avgTicket)}")
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
          ReportRow("Tax / VAT Collected", "$curr ${String.format("%,.2f", totalTax)}")
        }
      }
    }

    item {
      Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Best-Selling Menu Items", fontWeight = FontWeight.Bold, fontSize = 16.sp)
          Spacer(modifier = Modifier.height(12.dp))
          if (bestSellers.isEmpty()) {
            Text("Place orders to see best-selling dish analytics.", color = ElvoraGrayText, fontSize = 13.sp)
          } else {
            bestSellers.forEachIndexed { index, (dish, qty) ->
              ReportRow("${index + 1}. $dish", "$qty sold")
              if (index < bestSellers.lastIndex) HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            }
          }
        }
      }
    }

    item {
      Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text("Inventory & Cost Breakdown", fontWeight = FontWeight.Bold, fontSize = 16.sp)
          Spacer(modifier = Modifier.height(12.dp))
          ReportRow("Current Stock Valuation", "$curr ${String.format("%,.2f", stockValue)}")
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
          ReportRow("Total Purchases", "$curr ${String.format("%,.2f", totalPurchases)}")
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
          ReportRow("Operating Expenses", "$curr ${String.format("%,.2f", totalExpenses)}")
          HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
          ReportRow("Logged Waste Cost", "$curr ${String.format("%,.2f", totalWaste)}")
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(
          onClick = { showExportPreview = true },
          modifier = Modifier.weight(1f).height(48.dp),
          shape = RoundedCornerShape(10.dp)
        ) {
          Icon(Icons.Default.Visibility, contentDescription = null, tint = ElvoraPrimary)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Preview CSV", fontWeight = FontWeight.Bold, color = ElvoraPrimary)
        }
        Button(
          onClick = {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
              type = "text/csv"
              putExtra(Intent.EXTRA_SUBJECT, "ELVORA $selectedPeriod Report")
              putExtra(Intent.EXTRA_TEXT, csvReportText)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Export ELVORA Report"))
            viewModel.showMessage("Report ready to share/export.")
          },
          modifier = Modifier.weight(1f).height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(10.dp)
        ) {
          Icon(Icons.Default.Download, contentDescription = null, tint = Color.White)
          Spacer(modifier = Modifier.width(6.dp))
          Text("Export & Share", fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }
  }

  if (showExportPreview) {
    AlertDialog(
      onDismissRequest = { showExportPreview = false },
      title = { Text("CSV Report Preview", fontWeight = FontWeight.Bold) },
      text = { Text(csvReportText, fontSize = 12.sp) },
      confirmButton = {
        Button(
          onClick = { showExportPreview = false },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) { Text("Close", color = Color.White) }
      }
    )
  }
}

@Composable
fun ReportRow(title: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(title, color = ElvoraGrayText, fontSize = 14.sp)
    Text(value, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
  }
}
