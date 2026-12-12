package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KDSScreen(viewModel: ElvoraViewModel) {
  val orders by viewModel.orders.collectAsStateWithLifecycle()
  val soundSettings by viewModel.soundSettings.collectAsStateWithLifecycle()
  val kdsOrders = remember(orders) {
    orders.filter { it.status == "Active" || it.status == "KOT" || it.status == "Ready" }.sortedBy { it.timestamp }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Kitchen Display & Delay Alerts", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          TextButton(
            onClick = {
              if (!soundSettings.soundSystemEnabled) viewModel.enableSoundSystem()
              else viewModel.navigateTo(ElvoraScreen.SoundSettings)
            }
          ) {
            Icon(
              if (soundSettings.soundSystemEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.VolumeOff,
              contentDescription = "Order Notification Sound",
              tint = if (soundSettings.soundSystemEnabled) ElvoraGreen else ElvoraPrimary,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              if (soundSettings.soundSystemEnabled) "Sound On" else "Enable Sound",
              color = if (soundSettings.soundSystemEnabled) ElvoraGreen else ElvoraPrimary,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    if (kdsOrders.isEmpty()) {
      Box(modifier = Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          Icon(Icons.Default.Kitchen, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(64.dp))
          Spacer(modifier = Modifier.height(8.dp))
          Text("No active kitchen orders", color = ElvoraGrayText, fontSize = 16.sp)
        }
      }
    } else {
      LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(kdsOrders, key = { it.id }) { order ->
          val elapsedMinutes = ((System.currentTimeMillis() - order.timestamp) / 60000).toInt().coerceAtLeast(0)
          val expectedPrep = order.prepDurationMinutes.coerceAtLeast(10)
          val isDelayed = elapsedMinutes > expectedPrep

          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = if (isDelayed) ElvoraPrimary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface),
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
                  Surface(shape = RoundedCornerShape(6.dp), color = ElvoraPrimary.copy(alpha = 0.15f)) {
                    Text(order.tableName, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                  }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (isDelayed) {
                    Surface(shape = RoundedCornerShape(6.dp), color = ElvoraPrimary) {
                      Text("DELAYED (${elapsedMinutes}m)", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                  }
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (order.status == "Ready") ElvoraGreen.copy(alpha = 0.15f) else ElvoraYellow.copy(alpha = 0.15f)
                  ) {
                    Text(
                      order.status,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (order.status == "Ready") ElvoraGreen else ElvoraYellow
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.height(10.dp))
              Text("Waiting Time: $elapsedMinutes mins (Expected: ${expectedPrep}m)", fontSize = 13.sp, color = if (isDelayed) ElvoraPrimary else ElvoraGrayText, fontWeight = FontWeight.SemiBold)
              Spacer(modifier = Modifier.height(4.dp))
              Text(order.itemsSummary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
              Spacer(modifier = Modifier.height(14.dp))

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (order.status == "Active" || order.status == "KOT") {
                  Button(
                    onClick = { viewModel.updateOrderPrepStatus(order, "Ready") },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
                    shape = RoundedCornerShape(8.dp)
                  ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark as Ready", color = Color.White)
                  }
                } else {
                  Button(
                    onClick = { viewModel.updateOrderStatusWithRecipeDeduction(order, "Completed") },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                    shape = RoundedCornerShape(8.dp)
                  ) {
                    Icon(Icons.Default.DoneAll, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Served / Complete", color = Color.White)
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
