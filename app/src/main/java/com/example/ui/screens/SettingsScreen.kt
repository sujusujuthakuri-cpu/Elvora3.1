package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: ElvoraViewModel) {
  val soundState by viewModel.soundSettings.collectAsState()
  var restaurantName by remember { mutableStateOf(viewModel.activeRestaurantName) }
  var currency by remember { mutableStateOf(viewModel.currencyLabel) }
  var taxRate by remember { mutableStateOf(viewModel.taxRatePercent.toInt().toString()) }
  var notificationsEnabled by remember { mutableStateOf(viewModel.notificationsEnabled) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Settings & Configuration", fontWeight = FontWeight.Bold) },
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
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Restaurant Profile & Tax", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            OutlinedTextField(
              value = restaurantName,
              onValueChange = { restaurantName = it },
              label = { Text("Business Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            Text("Currency", fontSize = 12.sp, color = ElvoraGrayText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("NPR (Rs.)", "USD ($)", "INR (₹)").forEach { curr ->
                FilterChip(selected = currency == curr, onClick = { currency = curr }, label = { Text(curr, fontSize = 12.sp) })
              }
            }
            OutlinedTextField(
              value = currency,
              onValueChange = { currency = it },
              label = { Text("Currency Settings") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            Text("Quick Tax / VAT %", fontSize = 12.sp, color = ElvoraGrayText)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("0", "5", "13", "18").forEach { pct ->
                FilterChip(selected = taxRate == pct, onClick = { taxRate = pct }, label = { Text("$pct%", fontSize = 12.sp) })
              }
            }
            OutlinedTextField(
              value = taxRate,
              onValueChange = { taxRate = it.filter { ch -> ch.isDigit() || ch == '.' } },
              label = { Text("Tax / VAT Rate (%)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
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
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Preferences", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Dark Mode", fontWeight = FontWeight.Medium)
              Switch(checked = viewModel.isDarkMode, onCheckedChange = { viewModel.toggleDarkMode() })
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Low-Stock & KDS Notifications", fontWeight = FontWeight.Medium)
              Switch(checked = notificationsEnabled, onCheckedChange = { notificationsEnabled = it })
            }

            HorizontalDivider()

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Table Order Notification Sounds", fontWeight = FontWeight.SemiBold)
                Text("Real-time table-wise order & completion chimes", fontSize = 11.sp, color = ElvoraGrayText)
              }
              Switch(
                checked = soundState.soundSystemEnabled,
                onCheckedChange = { enabled ->
                  if (enabled) viewModel.enableSoundSystem()
                  else viewModel.updateSoundSettings(soundState.copy(soundSystemEnabled = false))
                }
              )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { viewModel.testNewOrderSound() },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.Notifications, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test New Order", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
              OutlinedButton(
                onClick = { viewModel.testOrderCompletedSound() },
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.DoneAll, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Test Completed", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }

            TextButton(
              onClick = { viewModel.navigateTo(ElvoraScreen.SoundSettings) },
              modifier = Modifier.fillMaxWidth()
            ) {
              Text("Open Sound Settings & History Dashboard →", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }

      item {
        OutlinedButton(
          onClick = { viewModel.loadMissingDemoData() },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Load / Restore Demo Menu, Orders & Data", fontWeight = FontWeight.Bold, color = ElvoraPrimary)
        }
      }

      item {
        Button(
          onClick = {
            viewModel.updateSettings(restaurantName, currency, taxRate, notificationsEnabled)
            viewModel.navigateBack()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Save Configuration", fontWeight = FontWeight.Bold, color = Color.White)
        }
      }
    }
  }
}
