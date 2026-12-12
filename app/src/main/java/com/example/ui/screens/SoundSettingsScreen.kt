package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.SoundNotificationHistoryItem
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundSettingsScreen(viewModel: ElvoraViewModel) {
  val soundSettings by viewModel.soundSettings.collectAsState()
  val soundHistory by viewModel.soundHistory.collectAsState()
  val timeFormat = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Order Notification Sounds", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Table-wise New Order & Completion Alerts", fontSize = 11.sp, color = ElvoraGrayText)
          }
        },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          TextButton(onClick = { viewModel.enableSoundSystem() }) {
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              if (soundSettings.soundSystemEnabled) "Active" else "Enable",
              color = ElvoraPrimary,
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
    LazyColumn(
      modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Hero Status & Enable Sound Banner with ELVORA Logo
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(
                Brush.linearGradient(listOf(ElvoraCharcoal, Color(0xFF2B2320))),
                shape = RoundedCornerShape(16.dp)
              )
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
                Image(
                  painter = painterResource(id = R.drawable.ic_elvora_logo),
                  contentDescription = "ELVORA Logo",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                )
                Column {
                  Text(
                    if (soundSettings.soundSystemEnabled) "Table Chimes Active" else "Notification Sounds Paused",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                  )
                  Text(
                    "Chime Sound Only • Volume ${soundSettings.volumePercent}%",
                    color = Color.LightGray,
                    fontSize = 12.sp
                  )
                }
              }

              Switch(
                checked = soundSettings.soundSystemEnabled,
                onCheckedChange = { enabled ->
                  if (enabled) viewModel.enableSoundSystem()
                  else viewModel.updateSoundSettings(soundSettings.copy(soundSystemEnabled = false))
                }
              )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { viewModel.enableSoundSystem() },
                colors = ButtonDefaults.buttonColors(containerColor = if (soundSettings.soundSystemEnabled) ElvoraGreen else ElvoraPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(48.dp).testTag("enable_sound_button")
              ) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  if (soundSettings.soundSystemEnabled) "Notification Sound Ready" else "Enable Notification Sound",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp
                )
              }
            }
          }
        }
      }

      // Section 1: New Order Notification Sound
      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("New Order Table Notification", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
                Text("Plays chime & shows ELVORA alert with table number and food items", fontSize = 12.sp, color = ElvoraGrayText)
              }
              Switch(
                checked = soundSettings.newOrderSoundEnabled,
                onCheckedChange = { viewModel.updateSoundSettings(soundSettings.copy(newOrderSoundEnabled = it)) },
                modifier = Modifier.testTag("toggle_new_order_sound")
              )
            }

            Text("New Order Chime Sound", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraGrayText)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(listOf("Sweet Himalayan Chime", "Crisp Double Bell")) { style ->
                FilterChip(
                  selected = soundSettings.newOrderChimeStyle == style,
                  onClick = { viewModel.updateSoundSettings(soundSettings.copy(newOrderChimeStyle = style)) },
                  label = { Text(style, fontSize = 12.sp) }
                )
              }
            }

            Button(
              onClick = { viewModel.testNewOrderSound() },
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_new_order_sound_btn")
            ) {
              Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Test New Order Notification", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Section 2: Order Completed Notification Sound
      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Text("Order Completed Notification", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraGreen)
                Text("Plays completion chime & shows alert when table order is ready", fontSize = 12.sp, color = ElvoraGrayText)
              }
              Switch(
                checked = soundSettings.completedOrderSoundEnabled,
                onCheckedChange = { viewModel.updateSoundSettings(soundSettings.copy(completedOrderSoundEnabled = it)) },
                modifier = Modifier.testTag("toggle_completed_order_sound")
              )
            }

            Text("Order Completed Chime Sound", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraGrayText)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(listOf("Warm Completion Bell", "Success Triad Bell")) { style ->
                FilterChip(
                  selected = soundSettings.completedOrderChimeStyle == style,
                  onClick = { viewModel.updateSoundSettings(soundSettings.copy(completedOrderChimeStyle = style)) },
                  label = { Text(style, fontSize = 12.sp) }
                )
              }
            }

            Button(
              onClick = { viewModel.testOrderCompletedSound() },
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp).testTag("test_completed_order_sound_btn")
            ) {
              Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Test Order Completed Notification", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Audio & Notification Controls
      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Audio & Notification Settings", fontWeight = FontWeight.Bold, fontSize = 15.sp)

            // Volume (0 - 100%)
            Column {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Notification Volume", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("${soundSettings.volumePercent}%", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
              }
              Slider(
                value = soundSettings.volumePercent.toFloat(),
                onValueChange = { v ->
                  viewModel.updateSoundSettings(soundSettings.copy(volumePercent = v.toInt().coerceIn(0, 100)))
                },
                valueRange = 0f..100f
              )
            }

            HorizontalDivider()
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Device Push Notifications with Sound", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Shows ELVORA logo status-bar alert with table number & food list", fontSize = 11.sp, color = ElvoraGrayText)
              }
              Switch(
                checked = soundSettings.systemNotificationEnabled,
                onCheckedChange = { viewModel.updateSoundSettings(soundSettings.copy(systemNotificationEnabled = it)) },
                modifier = Modifier.testTag("toggle_system_notification")
              )
            }

            HorizontalDivider()
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("Allow Customer Screen Sound Alerts", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text("Plays notification chime & shows alert when customer orders food", fontSize = 11.sp, color = ElvoraGrayText)
              }
              Switch(
                checked = soundSettings.announceCustomerScreen,
                onCheckedChange = { viewModel.updateSoundSettings(soundSettings.copy(announceCustomerScreen = it)) }
              )
            }
          }
        }
      }

      // Table Notification History
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Table Notification History (${soundHistory.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
          if (soundHistory.isNotEmpty()) {
            TextButton(onClick = { viewModel.clearSoundHistory() }) {
              Text("Clear", color = ElvoraPrimary, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
          }
        }
      }

      if (soundHistory.isEmpty()) {
        item {
          Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(
              modifier = Modifier.padding(24.dp).fillMaxWidth(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(Icons.Default.NotificationsNone, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(36.dp))
              Text("No order notifications recorded yet", fontWeight = FontWeight.SemiBold, color = ElvoraGrayText)
              Text("Tap Test buttons above or place/complete an order to see notifications.", fontSize = 12.sp, color = ElvoraGrayText)
            }
          }
        }
      } else {
        items(soundHistory, key = { it.id }) { entry ->
          SoundHistoryRowCard(
            entry = entry,
            timeText = timeFormat.format(Date(entry.timestamp)),
            onReplay = { viewModel.replaySoundHistoryItem(entry) }
          )
        }
      }
    }
  }
}

@Composable
private fun SoundHistoryRowCard(
  entry: SoundNotificationHistoryItem,
  timeText: String,
  onReplay: () -> Unit
) {
  val isCompletion = entry.eventType.contains("Completed", ignoreCase = true)
  val badgeColor = if (isCompletion) ElvoraGreen else ElvoraPrimary

  Card(
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
          Surface(shape = RoundedCornerShape(6.dp), color = badgeColor.copy(alpha = 0.14f)) {
            Text(entry.eventType, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
          Surface(shape = RoundedCornerShape(6.dp), color = ElvoraCharcoal) {
            Text(entry.tableNumber, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
          }
        }
        Text(timeText, fontSize = 11.sp, color = ElvoraGrayText)
      }

      Text(
        if (isCompletion) {
          "${entry.tableNumber} Completed • Food: ${entry.itemsSummary}"
        } else {
          "${entry.tableNumber} Ordered • Food: ${entry.itemsSummary}"
        },
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(
          "${entry.orderNumber} • ${entry.status}",
          fontSize = 11.sp,
          color = if (entry.status == "Played" || entry.status == "Notification Played") ElvoraGreen else ElvoraGrayText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onReplay, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)) {
          Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Replay Sound", tint = ElvoraPrimary, modifier = Modifier.size(15.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Play Sound", color = ElvoraPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}
