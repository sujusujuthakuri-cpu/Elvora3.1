package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TableEntity
import com.example.qr.QrCodeGenerator
import com.example.qr.QrUrlValidator
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrMenuHubScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val tables by viewModel.tables.collectAsStateWithLifecycle(emptyList())
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle(emptyList())
  val orders by viewModel.orders.collectAsStateWithLifecycle(emptyList())

  val wifiRunning = viewModel.isLocalWifiServerRunning
  val wifiIp = viewModel.localWifiServerIp
  val wifiPort = viewModel.localWifiServerPort
  val publicBaseUrl = viewModel.qrPublicBaseUrl

  var showUrlEditDialog by remember { mutableStateOf(false) }
  var urlDraft by remember(publicBaseUrl) { mutableStateOf(publicBaseUrl) }

  val generalMenuUrl = remember(publicBaseUrl, viewModel.activeRestaurantToken) {
    val cleanToken = viewModel.activeRestaurantToken.ifBlank { "elvora-${viewModel.activeRestaurantId}" }
    "$publicBaseUrl/menu?r=$cleanToken"
  }

  fun copyToClipboard(label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    viewModel.showMessage("Copied $label to clipboard.")
  }

  fun shareUrl(url: String, title: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, title)
      putExtra(Intent.EXTRA_TEXT, url)
    }
    runCatching {
      context.startActivity(Intent.createChooser(intent, "Share QR Menu Link"))
    }.onFailure {
      copyToClipboard("Menu URL", url)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Digital QR Menu & Table QRs", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Food list, table QR codes & contactless ordering", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        },
        navigationIcon = {
          IconButton(
            onClick = { viewModel.navigateBack() },
            modifier = Modifier.testTag("back_button")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = { viewModel.loadMissingDemoData() },
            modifier = Modifier.testTag("hub_seed_demo_button")
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "Load Demo Food & Tables", tint = ElvoraPrimary)
          }
          IconButton(
            onClick = { showUrlEditDialog = true },
            modifier = Modifier.testTag("edit_url_button")
          ) {
            Icon(Icons.Default.Settings, contentDescription = "Configure URLs")
          }
        }
      )
    }
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // 1. Food List & Menu Catalog Card
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("food_list_summary_card")
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                  modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(ElvoraPrimary.copy(alpha = 0.12f)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(Icons.Default.RestaurantMenu, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(24.dp))
                }
                Column {
                  Text("Restaurant Food List", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  val catCount = menuItems.map { it.category }.distinct().size
                  Text(
                    text = "${menuItems.size} dishes • $catCount categories",
                    style = MaterialTheme.typography.bodySmall,
                    color = ElvoraGrayText
                  )
                }
              }
              Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (menuItems.isNotEmpty()) ElvoraGreen.copy(alpha = 0.15f) else ElvoraYellow.copy(alpha = 0.2f)
              ) {
                Text(
                  text = if (menuItems.isNotEmpty()) "Live in Menu" else "Empty Menu",
                  color = if (menuItems.isNotEmpty()) ElvoraGreen else ElvoraPrimary,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
              }
            }

            Text(
              text = "Dishes created here appear instantly on customer phone screens when they scan table or restaurant QR codes.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { viewModel.navigateTo(ElvoraScreen.Menu) },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.weight(1f).testTag("hub_open_menu_button")
              ) {
                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Manage Food List")
              }
              if (menuItems.isEmpty()) {
                OutlinedButton(
                  onClick = { viewModel.loadMissingDemoData() },
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier.weight(1f).testTag("hub_load_demo_dishes_btn")
                ) {
                  Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Load 20+ Dishes")
                }
              }
            }
          }
        }
      }

      // 2. General Restaurant Digital Menu QR (Takeaway / Counter)
      item {
        val generalQrBitmap = remember(generalMenuUrl) {
          runCatching {
            QrCodeGenerator.generateStyledQrBitmap(
              url = generalMenuUrl,
              sizePx = 360,
              style = com.example.qr.QrDesignStyle.ROYAL_GOLD,
              includeCenterEmblem = false
            )
          }.getOrNull()
        }

        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth().testTag("general_menu_qr_card")
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                  modifier = Modifier.size(42.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF59E0B).copy(alpha = 0.15f)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(Icons.Default.QrCode, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(24.dp))
                }
                Column {
                  Text("Main Menu QR (Walk-in & Takeaway)", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  Text("Opens digital menu without a locked table", style = MaterialTheme.typography.bodySmall, color = ElvoraGrayText)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(16.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (generalQrBitmap != null) {
                Image(
                  bitmap = generalQrBitmap.asImageBitmap(),
                  contentDescription = "Main Menu QR",
                  modifier = Modifier.size(100.dp).clip(RoundedCornerShape(10.dp))
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  text = "Customers can browse your complete food menu, see item photos, and place takeaway orders directly from their phones.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = generalMenuUrl,
                  style = MaterialTheme.typography.bodySmall,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  color = MaterialTheme.colorScheme.primary,
                  fontWeight = FontWeight.SemiBold
                )
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = { copyToClipboard("Menu Link", generalMenuUrl) },
                modifier = Modifier.weight(1f).testTag("copy_general_menu_url")
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy Link")
              }
              OutlinedButton(
                onClick = { shareUrl(generalMenuUrl, "ELVORA Digital Menu — ${viewModel.activeRestaurantName}") },
                modifier = Modifier.weight(1f).testTag("share_general_menu_url")
              ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Share")
              }
              Button(
                onClick = {
                  runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(generalMenuUrl)))
                  }
                },
                modifier = Modifier.weight(1f).testTag("preview_general_menu_btn")
              ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Preview")
              }
            }
          }
        }
      }

      // 3. Local Wi-Fi Testing Server Card
      item {
        Card(
          colors = CardDefaults.cardColors(
            containerColor = if (wifiRunning) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
          ),
          modifier = Modifier.fillMaxWidth().testTag("wifi_server_card")
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                  imageVector = if (wifiRunning) Icons.Default.Wifi else Icons.Default.WifiOff,
                  contentDescription = null,
                  tint = if (wifiRunning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                  text = if (wifiRunning) "Local Wi-Fi QR Server Running" else "Local Wi-Fi Testing Server",
                  fontWeight = FontWeight.Bold,
                  fontSize = 16.sp
                )
              }
              Switch(
                checked = wifiRunning,
                onCheckedChange = { running ->
                  if (running) viewModel.startLocalWifiServer() else viewModel.stopLocalWifiServer()
                },
                modifier = Modifier.testTag("wifi_switch")
              )
            }

            if (wifiRunning && wifiIp != null) {
              Text(
                text = "Local Wi-Fi URL: http://$wifiIp:$wifiPort/menu",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
              )
              Text(
                text = "Connect other phones to the same Wi-Fi network and open this URL or scan table QRs to test live ordering instantly without internet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { copyToClipboard("Wi-Fi Menu URL", "http://$wifiIp:$wifiPort/menu") },
                  modifier = Modifier.testTag("copy_wifi_url_button")
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Copy Link")
                }
                OutlinedButton(
                  onClick = {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://$wifiIp:$wifiPort/menu")))
                    }
                  },
                  modifier = Modifier.testTag("open_wifi_url_button")
                ) {
                  Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Open Menu")
                }
              }
            } else {
              Text(
                text = "Enable Local Wi-Fi server to test QR customer menu ordering on local phones connected to your Wi-Fi router.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }
      }

      // 4. Tables & Table QRs Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Table QR Codes (${tables.size})",
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (tables.isEmpty()) {
              OutlinedButton(
                onClick = { viewModel.loadMissingDemoData() },
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                modifier = Modifier.testTag("hub_quick_add_tables_btn")
              ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text("Load Tables", fontSize = 12.sp)
              }
            }
            TextButton(
              onClick = { viewModel.navigateTo(ElvoraScreen.Tables) },
              modifier = Modifier.testTag("manage_tables_button")
            ) {
              Text("Manage Tables")
            }
          }
        }
      }

      if (tables.isEmpty()) {
        item {
          Card(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
              Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Text("No tables configured yet.", fontWeight = FontWeight.SemiBold)
                Text("Generate QR codes for each table so customers can scan and order directly.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  Button(
                    onClick = { viewModel.loadMissingDemoData() },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                    modifier = Modifier.testTag("hub_seed_tables_empty_btn")
                  ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Load 12 Tables")
                  }
                  OutlinedButton(
                    onClick = { viewModel.navigateTo(ElvoraScreen.Tables) },
                    modifier = Modifier.testTag("go_to_tables_button")
                  ) {
                    Text("Add Table")
                  }
                }
              }
            }
          }
        }
      } else {
        items(tables) { table ->
          val tableNum = table.tableNumber.ifBlank { table.tableName }
          val qrUrl = viewModel.getTableQrUrl(tableNum)
          val wifiUrl = if (wifiRunning && wifiIp != null) viewModel.getTableLocalWifiUrl(tableNum) else null

          Card(
            modifier = Modifier.fillMaxWidth().testTag("table_qr_card_$tableNum")
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column {
                  Text(text = "Table $tableNum", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  Text(text = "Area: ${table.area} • Capacity: ${table.capacity} • Status: ${table.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Badge(
                  containerColor = if (table.status == "Occupied") MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                ) {
                  Text(text = table.status, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }
              }

              // QR Code Bitmap Preview
              val qrBitmap = remember(qrUrl) {
                runCatching {
                  QrCodeGenerator.generateStyledQrBitmap(
                    url = qrUrl,
                    sizePx = 320,
                    style = com.example.qr.QrDesignStyle.ROYAL_GOLD,
                    includeCenterEmblem = false
                  )
                }.getOrNull()
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                if (qrBitmap != null) {
                  Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "QR for Table $tableNum",
                    modifier = Modifier.size(90.dp).clip(RoundedCornerShape(8.dp))
                  )
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Text(
                    text = qrUrl,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                  if (wifiUrl != null) {
                    Text(
                      text = "Wi-Fi: $wifiUrl",
                      style = MaterialTheme.typography.bodySmall,
                      maxLines = 1,
                      color = MaterialTheme.colorScheme.primary
                    )
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedButton(
                  onClick = { copyToClipboard("Table $tableNum QR URL", qrUrl) },
                  modifier = Modifier.weight(1f).testTag("copy_table_qr_$tableNum")
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Copy Link")
                }
                OutlinedButton(
                  onClick = { shareUrl(qrUrl, "ELVORA QR Menu — Table $tableNum") },
                  modifier = Modifier.weight(1f).testTag("share_table_qr_$tableNum")
                ) {
                  Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Share")
                }
                Button(
                  onClick = {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qrUrl)))
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("open_table_qr_$tableNum")
                ) {
                  Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Preview")
                }
              }
            }
          }
        }
      }

      // 5. Live Orders placed via QR Menu / POS
      item {
        Spacer(Modifier.height(8.dp))
        Text(
          text = "Live Orders & QR Menu Intake (${orders.size})",
          fontWeight = FontWeight.Bold,
          fontSize = 18.sp
        )
      }

      if (orders.isEmpty()) {
        item {
          Card(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
              Text("No orders received yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          }
        }
      } else {
        items(orders.take(10)) { order ->
          Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(text = "Order #${order.orderNumber} • Table: ${order.tableName}", fontWeight = FontWeight.Bold)
                Badge { Text(order.status) }
              }
              Text(text = "Type: ${order.orderType} • Payment: ${order.paymentMethod}", style = MaterialTheme.typography.bodySmall)
              Text(text = order.itemsSummary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
              Text(text = "Total: Rs. ${order.totalAmount}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
          }
        }
      }
    }
  }

  // Edit URL Dialog
  if (showUrlEditDialog) {
    AlertDialog(
      onDismissRequest = { showUrlEditDialog = false },
      title = { Text("Configure Public HTTPS Menu URL") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Enter the hosting base URL where your customer web menu is deployed:")
          OutlinedTextField(
            value = urlDraft,
            onValueChange = { urlDraft = it },
            label = { Text("Public Base URL") },
            modifier = Modifier.fillMaxWidth().testTag("url_input")
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.updateQrPublicBaseUrl(urlDraft) { success, _ ->
              if (success) showUrlEditDialog = false
            }
          },
          modifier = Modifier.testTag("save_url_button")
        ) {
          Text("Save & Sync")
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showUrlEditDialog = false },
          modifier = Modifier.testTag("cancel_url_button")
        ) {
          Text("Cancel")
        }
      }
    )
  }
}
