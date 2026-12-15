package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.OrderEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@Composable
fun OrderManagementScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val orders by viewModel.orders.collectAsStateWithLifecycle()
  val cloudOrders by viewModel.cloudCustomerOrders.collectAsStateWithLifecycle()
  val qrLinks by viewModel.qrOrderLinks.collectAsStateWithLifecycle()
  val linkedLocalOrderIds = remember(qrLinks) { qrLinks.map { it.localOrderId }.toSet() }
  val pendingQrCount = remember(cloudOrders) { cloudOrders.count { it.status.equals("Pending", ignoreCase = true) } }
  var selectedTab by remember { mutableStateOf(0) }
  var searchQuery by remember { mutableStateOf("") }
  var receiptOrder by remember { mutableStateOf<OrderEntity?>(null) }

  val tabs = listOf("All", "Active", "KOT", "Ready", "Completed")
  val curr = viewModel.currencySymbol

  val filteredOrders = remember(orders, selectedTab, searchQuery) {
    val byStatus = when (tabs[selectedTab]) {
      "Active" -> orders.filter { it.status == "Active" }
      "KOT" -> orders.filter { it.status == "KOT" }
      "Ready" -> orders.filter { it.status == "Ready" }
      "Completed" -> orders.filter { it.status == "Completed" }
      else -> orders
    }
    if (searchQuery.isBlank()) byStatus
    else byStatus.filter {
      it.orderNumber.contains(searchQuery, ignoreCase = true) ||
        it.tableName.contains(searchQuery, ignoreCase = true) ||
        it.customerName.contains(searchQuery, ignoreCase = true) ||
        it.itemsSummary.contains(searchQuery, ignoreCase = true)
    }
  }

  Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search order #, table, guest...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f)
      )
      Button(
        onClick = { viewModel.navigateTo(ElvoraScreen.CreateOrder) },
        colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
      ) {
        Icon(Icons.Default.Add, contentDescription = "New Order", tint = Color.White, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("New", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
      }
      FilledTonalIconButton(
        onClick = { viewModel.navigateTo(ElvoraScreen.QrMenuHub) }
      ) {
        Icon(Icons.Default.QrCode2, contentDescription = "Open QR Orders Hub", tint = ElvoraPrimary)
      }
    }

    if (pendingQrCount > 0) {
      Spacer(modifier = Modifier.height(8.dp))
      Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = ElvoraPrimary.copy(alpha = 0.12f)),
        onClick = { viewModel.navigateTo(ElvoraScreen.QrMenuHub) },
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(18.dp))
            Text("$pendingQrCount new QR Customer Order(s) waiting", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElvoraPrimary)
          }
          Text("Review →", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElvoraPrimary)
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    ScrollableTabRow(
      selectedTabIndex = selectedTab,
      edgePadding = 0.dp,
      containerColor = MaterialTheme.colorScheme.background
    ) {
      tabs.forEachIndexed { index, title ->
        Tab(
          selected = selectedTab == index,
          onClick = { selectedTab = index },
          text = { Text(title, fontWeight = FontWeight.SemiBold) }
        )
      }
    }

    Spacer(modifier = Modifier.height(12.dp))

    if (filteredOrders.isEmpty()) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(64.dp))
          Spacer(modifier = Modifier.height(8.dp))
          Text("No orders found", color = ElvoraGrayText, fontSize = 16.sp)
        }
      }
    } else {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(filteredOrders, key = { it.id }) { order ->
          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(modifier = Modifier.padding(16.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  Text(order.orderNumber, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  if (order.id in linkedLocalOrderIds || order.orderNumber.startsWith("QR-")) {
                    Surface(shape = RoundedCornerShape(6.dp), color = ElvoraCharcoal) {
                      Text(
                        "QR",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                      )
                    }
                  }
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when (order.orderType) {
                      "Dine-in" -> ElvoraBlue.copy(alpha = 0.15f)
                      "Takeaway" -> ElvoraYellow.copy(alpha = 0.15f)
                      else -> ElvoraPurple.copy(alpha = 0.15f)
                    }
                  ) {
                    Text(
                      order.orderType,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = when (order.orderType) {
                        "Dine-in" -> ElvoraBlue
                        "Takeaway" -> ElvoraYellow
                        else -> ElvoraPurple
                      }
                    )
                  }
                }
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = when (order.status) {
                    "Active" -> ElvoraBlue.copy(alpha = 0.15f)
                    "KOT" -> ElvoraYellow.copy(alpha = 0.15f)
                    "Ready" -> ElvoraPurple.copy(alpha = 0.15f)
                    "Completed" -> ElvoraGreen.copy(alpha = 0.15f)
                    else -> ElvoraPrimary.copy(alpha = 0.15f)
                  }
                ) {
                  Text(
                    order.status,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = when (order.status) {
                      "Active" -> ElvoraBlue
                      "KOT" -> ElvoraYellow
                      "Ready" -> ElvoraPurple
                      "Completed" -> ElvoraGreen
                      else -> ElvoraPrimary
                    }
                  )
                }
              }

              Spacer(modifier = Modifier.height(8.dp))
              Text("Table: ${order.tableName} • Customer: ${order.customerName}", fontSize = 13.sp, color = ElvoraGrayText)
              Spacer(modifier = Modifier.height(4.dp))
              Text("Items: ${order.itemsSummary}", fontSize = 14.sp, fontWeight = FontWeight.Medium)
              Spacer(modifier = Modifier.height(12.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  "$curr ${String.format("%,.2f", order.totalAmount)} (${order.paymentMethod})",
                  fontWeight = FontWeight.Bold,
                  fontSize = 15.sp,
                  color = ElvoraPrimary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  when (order.status) {
                    "Active" -> {
                      OutlinedButton(
                        onClick = { viewModel.updateOrderPrepStatus(order, "KOT") },
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                      ) { Text("Send KOT", fontSize = 11.sp) }
                    }
                    "KOT" -> {
                      OutlinedButton(
                        onClick = { viewModel.updateOrderPrepStatus(order, "Ready") },
                        modifier = Modifier.height(32.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                      ) { Text("Mark Ready", fontSize = 11.sp) }
                    }
                    "Ready" -> {
                      Button(
                        onClick = { viewModel.updateOrderStatusWithRecipeDeduction(order, "Completed") },
                        modifier = Modifier.height(32.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                      ) { Text("Complete", fontSize = 11.sp, color = Color.White) }
                    }
                  }
                  IconButton(onClick = { receiptOrder = order }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Receipt, contentDescription = "View Receipt", tint = ElvoraBlue, modifier = Modifier.size(18.dp))
                  }
                  IconButton(onClick = { viewModel.deleteOrder(order) }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Order", tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  receiptOrder?.let { order ->
    val receiptText = buildString {
      appendLine("===== ${viewModel.activeRestaurantName} =====")
      appendLine("Order #: ${order.orderNumber}")
      appendLine("Type: ${order.orderType} | Table: ${order.tableName}")
      appendLine("Customer: ${order.customerName}")
      appendLine("Items: ${order.itemsSummary}")
      appendLine("Tax: $curr ${String.format("%.2f", order.tax)}")
      appendLine("Discount: $curr ${String.format("%.2f", order.discount)}")
      appendLine("TOTAL: $curr ${String.format("%.2f", order.totalAmount)}")
      appendLine("Payment: ${order.paymentMethod} | Status: ${order.status}")
    }
    AlertDialog(
      onDismissRequest = { receiptOrder = null },
      title = { Text("Invoice ${order.orderNumber}", fontWeight = FontWeight.Bold) },
      text = { Text(receiptText, fontSize = 13.sp) },
      confirmButton = {
        Button(
          onClick = {
            val intent = Intent(Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(Intent.EXTRA_SUBJECT, "Invoice ${order.orderNumber}")
              putExtra(Intent.EXTRA_TEXT, receiptText)
            }
            context.startActivity(Intent.createChooser(intent, "Share / Print Receipt"))
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) {
          Icon(Icons.Default.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Share / Print", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { receiptOrder = null }) { Text("Close") }
      }
    )
  }
}
