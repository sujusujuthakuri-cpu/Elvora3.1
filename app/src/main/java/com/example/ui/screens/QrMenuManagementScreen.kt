package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.*
import com.example.qr.QrCodeGenerator
import com.example.qr.ScannableQrCodeCanvas
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrMenuManagementScreen(viewModel: ElvoraViewModel) {
  var selectedTab by remember { mutableStateOf(0) }
  val tabs = listOf("Overview", "Table QRs", "QR Designer", "QR Orders", "Settings", "Offline / PWA")

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("QR Menu & Ordering", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(viewModel.activeRestaurantName, fontSize = 11.sp, color = ElvoraGrayText)
          }
        },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          val qrList by viewModel.qrCodes.collectAsState()
          qrList.firstOrNull { it.isActive }?.let { firstQr ->
            TextButton(onClick = { viewModel.previewCustomerMenuFromOwner(firstQr) }) {
              Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Preview", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Column(modifier = Modifier.padding(padding).fillMaxSize()) {
      ScrollableTabRow(
        selectedTabIndex = selectedTab,
        edgePadding = 12.dp,
        containerColor = MaterialTheme.colorScheme.surface
      ) {
        tabs.forEachIndexed { idx, title ->
          Tab(
            selected = selectedTab == idx,
            onClick = { selectedTab = idx },
            text = {
              Text(
                title,
                fontWeight = if (selectedTab == idx) FontWeight.Bold else FontWeight.Medium,
                color = if (selectedTab == idx) ElvoraPrimary else MaterialTheme.colorScheme.onSurface
              )
            }
          )
        }
      }

      when (selectedTab) {
        0 -> QrOverviewAnalyticsTab(viewModel, onGoToTab = { selectedTab = it })
        1 -> QrTablesGeneratorTab(viewModel)
        2 -> QrDesignerTab(viewModel)
        3 -> QrCustomerOrdersTab(viewModel)
        4 -> QrSettingsTab(viewModel)
        5 -> QrOfflinePwaManagementTab(viewModel)
      }
    }
  }
}

@Composable
private fun QrOverviewAnalyticsTab(viewModel: ElvoraViewModel, onGoToTab: (Int) -> Unit) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val qrCodes by viewModel.qrCodes.collectAsState()
  val qrDesign by viewModel.qrDesign.collectAsState()
  val customerOrders by viewModel.customerOrders.collectAsState()
  val orderItems by viewModel.allCustomerOrderItems.collectAsState()
  val diningSessions by viewModel.diningSessions.collectAsState()
  val scanLogs by viewModel.qrScanLogs.collectAsState()
  val curr = viewModel.currencySymbol

  val totalScans = remember(qrCodes, scanLogs) { maxOf(qrCodes.sumOf { it.scanCount }, scanLogs.size) }
  val validOrders = remember(customerOrders) { customerOrders.filter { it.status != "Cancelled" } }
  val totalQrOrders = validOrders.size
  val totalQrRevenue = remember(validOrders) { validOrders.sumOf { it.grandTotal } }
  val avgOrderValue = if (totalQrOrders == 0) 0.0 else totalQrRevenue / totalQrOrders

  val orderIdSet = remember(validOrders) { validOrders.map { it.id }.toSet() }
  val popularFood = remember(orderItems, orderIdSet) {
    orderItems
      .filter { it.customerOrderId in orderIdSet }
      .groupBy { it.itemName }
      .maxByOrNull { (_, list) -> list.sumOf { it.quantity } }
      ?.let { "${it.key} (${it.value.sumOf { i -> i.quantity }})" }
      ?: "No QR orders yet"
  }
  val activeTableTop = remember(qrCodes, validOrders) {
    validOrders.groupingBy { it.tableNumber }.eachCount().maxByOrNull { it.value }?.let { "${it.key} (${it.value} orders)" }
      ?: qrCodes.maxByOrNull { it.scanCount }?.let { "${it.tableNumber} (${it.scanCount} scans)" }
      ?: "None"
  }

  val activeSessions = remember(diningSessions) { diningSessions.filter { it.status == "Active" } }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("QR Self-Ordering Control Hub", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
          Text(
            "Generate table-wise QR menus, customize tabletop cards, print A4 sheets, and track live table sessions.",
            color = Color.LightGray,
            fontSize = 12.sp
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = { viewModel.generateAllTableQrs() },
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).testTag("overview_generate_all_qr")
            ) {
              Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Generate All", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = {
                if (qrCodes.isEmpty()) {
                  viewModel.showMessage("Generate QR codes first.")
                } else {
                  coroutineScope.launch {
                    val pdf = withContext(Dispatchers.IO) {
                      QrCodeGenerator.exportAllTablesA4Pdf(context, qrCodes, qrDesign) {
                        viewModel.getScannableQrUrl(it)
                      }
                    }
                    QrCodeGenerator.printPdfFile(context, "ELVORA Table QR A4 Sheet", pdf)
                  }
                }
              },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f)
            ) {
              Icon(Icons.Default.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Print A4", color = Color.White, fontSize = 12.sp)
            }
          }
        }
      }
    }

    item {
      Text("QR Scan & Revenue Analytics", fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          QrAnalyticsKpiCard("Total QR Scans", totalScans.toString(), Icons.Default.QrCodeScanner, ElvoraBlue, Modifier.weight(1f)) { onGoToTab(1) }
          QrAnalyticsKpiCard("Total QR Orders", totalQrOrders.toString(), Icons.Default.ReceiptLong, ElvoraPrimary, Modifier.weight(1f)) { onGoToTab(3) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          QrAnalyticsKpiCard("Total QR Revenue", "$curr ${String.format("%,.0f", totalQrRevenue)}", Icons.Default.Payments, ElvoraGreen, Modifier.weight(1f)) { onGoToTab(3) }
          QrAnalyticsKpiCard("Avg Order Value", "$curr ${String.format("%,.0f", avgOrderValue)}", Icons.Default.Analytics, ElvoraPurple, Modifier.weight(1f)) { onGoToTab(3) }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          QrAnalyticsKpiCard("Most Popular Food", popularFood, Icons.Default.Star, ElvoraYellow, Modifier.weight(1f)) { onGoToTab(3) }
          QrAnalyticsKpiCard("Most Active Table", activeTableTop, Icons.Default.TableRestaurant, ElvoraCharcoal, Modifier.weight(1f)) { onGoToTab(1) }
        }
      }
    }

    item {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Active Dining Sessions (${activeSessions.size})", fontWeight = FontWeight.Bold, fontSize = 16.sp)
        TextButton(onClick = { onGoToTab(3) }) {
          Text("View Orders", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    if (activeSessions.isEmpty()) {
      item {
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Text("No active QR dining sessions right now.", modifier = Modifier.padding(16.dp), color = ElvoraGrayText, fontSize = 13.sp)
        }
      }
    } else {
      items(activeSessions, key = { it.id }) { session ->
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
          Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("${session.tableNumber} • ${session.guestName}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Text(
                "${session.sessionCode} • ${session.totalOrdersCount} order(s) • $curr ${String.format("%,.2f", session.totalAmount)}",
                fontSize = 12.sp,
                color = ElvoraGrayText
              )
            }
            OutlinedButton(
              onClick = { viewModel.closeDiningSession(session) },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              modifier = Modifier.height(32.dp)
            ) {
              Text("Close Table", fontSize = 11.sp, color = ElvoraPrimary)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QrAnalyticsKpiCard(
  title: String,
  value: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  color: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Card(
    modifier = modifier.clickable { onClick() },
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 11.sp, color = ElvoraGrayText, fontWeight = FontWeight.Medium)
        Box(modifier = Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).background(color.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
          Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(16.dp))
        }
      }
      Text(value, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}

@Composable
private fun QrTablesGeneratorTab(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val clipboardManager = LocalClipboardManager.current
  val tables by viewModel.tables.collectAsState()
  val qrCodes by viewModel.qrCodes.collectAsState()
  val qrDesign by viewModel.qrDesign.collectAsState()
  val localNet by viewModel.localNetworkInfo.collectAsState()
  val serverPort by viewModel.localServerPort.collectAsState()
  val customBaseUrl by viewModel.customServerBaseUrl.collectAsState()

  var filterType by remember { mutableStateOf("ALL") }
  var showTablePickerDialog by remember { mutableStateOf(false) }
  var enlargedQr by remember { mutableStateOf<RestaurantQrCodeEntity?>(null) }
  var showCustomUrlDialog by remember { mutableStateOf(false) }

  val effectiveBaseUrl = customBaseUrl.takeIf { it.isNotBlank() } ?: localNet.baseUrl
  val isLiveForOtherPhones = customBaseUrl.isNotBlank() || localNet.isLanReachable

  val filteredQrs = remember(qrCodes, filterType) {
    if (filterType == "ALL") qrCodes else qrCodes.filter { it.qrType == filterType }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
          containerColor = if (isLiveForOtherPhones) ElvoraGreen.copy(alpha = 0.09f) else ElvoraYellow.copy(alpha = 0.14f)
        ),
        border = androidx.compose.foundation.BorderStroke(
          1.dp,
          if (isLiveForOtherPhones) ElvoraGreen.copy(alpha = 0.35f) else ElvoraYellow.copy(alpha = 0.45f)
        ),
        modifier = Modifier.testTag("live_scan_server_card")
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(
                modifier = Modifier
                  .size(10.dp)
                  .clip(CircleShape)
                  .background(if (isLiveForOtherPhones) ElvoraGreen else ElvoraYellow)
              )
              Text(
                if (customBaseUrl.isNotBlank()) "Custom QR Scan Server"
                else if (localNet.isLanReachable) "Live Mobile Scan Server"
                else localNet.interfaceLabel,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
              )
            }
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (isLiveForOtherPhones) ElvoraGreen else ElvoraCharcoal
            ) {
              Text(
                if (isLiveForOtherPhones) "READY TO SCAN" else "PORT $serverPort",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
              )
            }
          }

          Text(
            if (effectiveBaseUrl != null) "Menu URL: $effectiveBaseUrl/menu/..."
            else "Local Browser Test: http://127.0.0.1:$serverPort/menu",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = ElvoraBlue
          )

          Text(
            if (customBaseUrl.isNotBlank()) {
              "All table QR codes currently encode $customBaseUrl so any mobile phone can open your digital menu."
            } else {
              localNet.hintMessage
            },
            fontSize = 11.sp,
            color = ElvoraGrayText
          )

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { viewModel.refreshServerNetwork() },
              modifier = Modifier.weight(1f).height(38.dp).testTag("refresh_server_ip_button"),
              contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
              Icon(Icons.Default.Refresh, contentDescription = "Refresh IP", modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Refresh IP", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
              onClick = { showCustomUrlDialog = true },
              modifier = Modifier.weight(1f).height(38.dp).testTag("custom_server_url_button"),
              contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
              Icon(Icons.Default.Edit, contentDescription = "Set URL", modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Server URL", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            val firstQr = qrCodes.firstOrNull { it.isActive }
            if (firstQr != null) {
              FilledTonalButton(
                onClick = {
                  val testUrl = "http://127.0.0.1:$serverPort/menu/${firstQr.restaurantToken}/${firstQr.tableToken}"
                  try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(testUrl)))
                  } catch (_: Exception) {
                    viewModel.showMessage("Open in browser: $testUrl")
                  }
                },
                modifier = Modifier.weight(1f).height(38.dp).testTag("test_browser_menu_button"),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.Language, contentDescription = "Test Web Menu", modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Web Test", fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { viewModel.generateAllTableQrs() },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f).testTag("generate_all_tables_qr_button")
          ) {
            Text("Generate All Tables", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = { showTablePickerDialog = true },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Text("Assign to Table", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = { viewModel.generateTakeawayQr() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Default.TakeoutDining, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Takeaway QR", fontSize = 11.sp)
          }
          OutlinedButton(
            onClick = { viewModel.generateCounterQr() },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Counter QR", fontSize = 11.sp)
          }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = {
              if (qrCodes.isNotEmpty()) {
                coroutineScope.launch {
                  val file = withContext(Dispatchers.IO) {
                    QrCodeGenerator.exportAllTablesA4Pdf(context, qrCodes, qrDesign) {
                      viewModel.getScannableQrUrl(it)
                    }
                  }
                  QrCodeGenerator.shareExportedFile(context, file, "application/pdf", "ELVORA All Table QRs (A4 PDF)")
                  viewModel.showMessage("Exported A4 PDF (${qrCodes.size} QRs)")
                }
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraCharcoal),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("All QRs A4 PDF", color = Color.White, fontSize = 11.sp)
          }
          Button(
            onClick = {
              if (qrCodes.isNotEmpty()) {
                coroutineScope.launch {
                  val file = withContext(Dispatchers.IO) {
                    QrCodeGenerator.exportAllTablesA4Pdf(context, qrCodes, qrDesign) {
                      viewModel.getScannableQrUrl(it)
                    }
                  }
                  QrCodeGenerator.printPdfFile(context, "ELVORA All Table QR Codes (A4)", file)
                }
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraBlue),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Icon(Icons.Default.Print, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Print A4 Sheet", color = Color.White, fontSize = 11.sp)
          }
        }
      }
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(listOf("ALL" to "All (${qrCodes.size})", "TABLE" to "Tables", "TAKEAWAY" to "Takeaway", "COUNTER" to "Counter")) { (key, label) ->
          FilterChip(
            selected = filterType == key,
            onClick = { filterType = key },
            label = { Text(label, fontSize = 12.sp) }
          )
        }
      }
    }

    if (filteredQrs.isEmpty()) {
      item {
        Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Text("No QR codes generated for this filter yet.", modifier = Modifier.padding(20.dp), color = ElvoraGrayText)
        }
      }
    } else {
      items(filteredQrs, key = { it.id }) { qr ->
        val scannableUrl = remember(qr, localNet, customBaseUrl) { viewModel.getScannableQrUrl(qr) }

        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.testTag("qr_code_card_${qr.tableNumber}")
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier
                  .size(88.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(Color.White)
                  .border(1.dp, ElvoraBorderColor, RoundedCornerShape(10.dp))
                  .clickable { enlargedQr = qr }
                  .padding(6.dp)
              ) {
                ScannableQrCodeCanvas(
                  content = scannableUrl,
                  qrColorHex = qrDesign.qrColorHex,
                  modifier = Modifier.fillMaxSize()
                )
              }

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  Surface(shape = RoundedCornerShape(6.dp), color = ElvoraCharcoal) {
                    Text(qr.tableNumber, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                  }
                  Surface(shape = RoundedCornerShape(6.dp), color = if (qr.isActive) ElvoraGreen.copy(alpha = 0.14f) else Color.Gray.copy(alpha = 0.2f)) {
                    Text(
                      if (qr.isActive) "ACTIVE" else "INACTIVE",
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                      color = if (qr.isActive) ElvoraGreen else ElvoraGrayText,
                      fontWeight = FontWeight.Bold,
                      fontSize = 10.sp
                    )
                  }
                }
                Text(qr.tableLabel, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("${qr.qrType} • ${qr.scanCount} scans", fontSize = 12.sp, color = ElvoraGrayText)
                Text(
                  scannableUrl.removePrefix("http://").removePrefix("https://"),
                  fontSize = 10.sp,
                  color = ElvoraBlue,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Switch(
                checked = qr.isActive,
                onCheckedChange = { viewModel.toggleQrActive(qr) }
              )
            }

            HorizontalDivider()

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              FilledTonalButton(
                onClick = { enlargedQr = qr },
                modifier = Modifier.weight(1f).height(36.dp).testTag("big_qr_button_${qr.tableNumber}"),
                contentPadding = PaddingValues(horizontal = 6.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElvoraPrimary.copy(alpha = 0.14f))
              ) {
                Icon(Icons.Default.QrCode2, contentDescription = "Big Scannable QR", tint = ElvoraPrimary, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Big QR", fontSize = 11.sp, color = ElvoraPrimary, fontWeight = FontWeight.Bold)
              }
              OutlinedButton(
                onClick = { viewModel.previewCustomerMenuFromOwner(qr) },
                modifier = Modifier.height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text("Preview", fontSize = 11.sp)
              }
              OutlinedButton(
                onClick = {
                  coroutineScope.launch {
                    val file = withContext(Dispatchers.IO) {
                      QrCodeGenerator.exportSingleQrPng(context, qr, qrDesign) { viewModel.getScannableQrUrl(it) }
                    }
                    QrCodeGenerator.shareExportedFile(context, file, "image/png", "ELVORA ${qr.tableNumber} QR PNG")
                    viewModel.showMessage("Exported PNG for ${qr.tableNumber}")
                  }
                },
                modifier = Modifier.height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) { Text("PNG", fontSize = 11.sp) }
              OutlinedButton(
                onClick = {
                  coroutineScope.launch {
                    val file = withContext(Dispatchers.IO) {
                      QrCodeGenerator.exportSingleQrPdf(context, qr, qrDesign) { viewModel.getScannableQrUrl(it) }
                    }
                    QrCodeGenerator.shareExportedFile(context, file, "application/pdf", "ELVORA ${qr.tableNumber} QR PDF")
                    viewModel.showMessage("Exported PDF for ${qr.tableNumber}")
                  }
                },
                modifier = Modifier.height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) { Text("PDF", fontSize = 11.sp) }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  coroutineScope.launch {
                    val file = withContext(Dispatchers.IO) {
                      QrCodeGenerator.exportSingleQrSvg(context, qr, qrDesign) { viewModel.getScannableQrUrl(it) }
                    }
                    QrCodeGenerator.shareExportedFile(context, file, "image/svg+xml", "ELVORA ${qr.tableNumber} QR SVG")
                    viewModel.showMessage("Exported SVG for ${qr.tableNumber}")
                  }
                },
                modifier = Modifier.height(36.dp),
                contentPadding = PaddingValues(horizontal = 10.dp)
              ) { Text("SVG", fontSize = 11.sp) }
              OutlinedButton(
                onClick = {
                  coroutineScope.launch {
                    val file = withContext(Dispatchers.IO) {
                      QrCodeGenerator.exportSingleQrPdf(context, qr, qrDesign) { viewModel.getScannableQrUrl(it) }
                    }
                    QrCodeGenerator.printPdfFile(context, "ELVORA ${qr.tableNumber} QR", file)
                  }
                },
                modifier = Modifier.weight(1f).height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Print QR", fontSize = 11.sp)
              }
              OutlinedButton(
                onClick = { viewModel.regenerateQrToken(qr) },
                modifier = Modifier.weight(1f).height(36.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
              ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("New Token", fontSize = 11.sp)
              }
            }
          }
        }
      }
    }
  }

  enlargedQr?.let { qr ->
    val fullUrl = viewModel.getScannableQrUrl(qr)
    Dialog(onDismissRequest = { enlargedQr = null }) {
      Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
      ) {
        Column(
          modifier = Modifier.padding(22.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Surface(shape = RoundedCornerShape(999.dp), color = ElvoraPrimary) {
            Text(
              "${qr.tableNumber} • ${qr.tableLabel}",
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 13.sp
            )
          }
          Text(
            "Scan with another mobile's Camera or QR app",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
          )
          Box(
            modifier = Modifier
              .size(256.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(Color.White)
              .border(2.dp, ElvoraBorderColor, RoundedCornerShape(16.dp))
              .padding(14.dp)
          ) {
            ScannableQrCodeCanvas(
              content = fullUrl,
              qrColorHex = "#111827",
              modifier = Modifier.fillMaxSize()
            )
          }
          Text(
            fullUrl,
            fontSize = 11.sp,
            color = ElvoraBlue,
            textAlign = TextAlign.Center
          )
          if (!isLiveForOtherPhones) {
            Text(
              "Tip: Connect both phones to the same Wi-Fi or Hotspot and tap Refresh IP so this QR opens on another phone.",
              fontSize = 11.sp,
              color = ElvoraPrimary,
              textAlign = TextAlign.Center
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = {
                clipboardManager.setText(AnnotatedString(fullUrl))
                viewModel.showMessage("Copied menu link for ${qr.tableNumber}")
              },
              modifier = Modifier.weight(1f).height(44.dp)
            ) {
              Icon(Icons.Default.ContentCopy, contentDescription = "Copy Link", modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Copy Link", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Button(
              onClick = { enlargedQr = null },
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraCharcoal),
              modifier = Modifier.weight(1f).height(44.dp)
            ) {
              Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }
  }

  if (showCustomUrlDialog) {
    var urlInput by remember { mutableStateOf(customBaseUrl.ifBlank { localNet.baseUrl.orEmpty() }) }
    AlertDialog(
      onDismissRequest = { showCustomUrlDialog = false },
      title = { Text("QR Scan Server URL", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Leave blank to automatically use your phone's Wi-Fi or Hotspot IP (http://<ip>:$serverPort).",
            fontSize = 12.sp,
            color = ElvoraGrayText
          )
          OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it },
            label = { Text("Base URL (e.g., http://192.168.1.45:8888)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.setCustomServerBaseUrl(urlInput)
            showCustomUrlDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) { Text("Apply", color = Color.White) }
      },
      dismissButton = {
        TextButton(onClick = {
          viewModel.setCustomServerBaseUrl("")
          showCustomUrlDialog = false
        }) { Text("Auto Wi-Fi IP") }
      }
    )
  }

  if (showTablePickerDialog) {
    AlertDialog(
      onDismissRequest = { showTablePickerDialog = false },
      title = { Text("Assign QR to Individual Table", fontWeight = FontWeight.Bold) },
      text = {
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          items(tables, key = { it.id }) { table ->
            Card(
              modifier = Modifier.fillMaxWidth().clickable {
                viewModel.generateQrForTable(table)
                showTablePickerDialog = false
              },
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
            ) {
              Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${table.tableNumber.ifBlank { "T-${table.id}" }} • ${table.tableName}", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("${table.capacity} seats", fontSize = 12.sp, color = ElvoraGrayText)
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showTablePickerDialog = false }) { Text("Close") }
      }
    )
  }
}

@Composable
private fun QrSettingsTab(viewModel: ElvoraViewModel) {
  val currentSettings by viewModel.qrSettings.collectAsState()

  var qrOrderingEnabled by remember(currentSettings) { mutableStateOf(currentSettings.qrOrderingEnabled) }
  var selfOrderingEnabled by remember(currentSettings) { mutableStateOf(currentSettings.selfOrderingEnabled) }
  var onlinePaymentEnabled by remember(currentSettings) { mutableStateOf(currentSettings.onlinePaymentEnabled) }
  var gatewayName by remember(currentSettings) { mutableStateOf(currentSettings.paymentGatewayName) }
  var allowGuestOrdering by remember(currentSettings) { mutableStateOf(currentSettings.allowGuestOrdering) }
  var minOrderStr by remember(currentSettings) { mutableStateOf(currentSettings.minimumOrderAmount.toInt().toString()) }
  var taxStr by remember(currentSettings) { mutableStateOf(currentSettings.taxRatePercent.toString().removeSuffix(".0")) }
  var serviceChargeStr by remember(currentSettings) { mutableStateOf(currentSettings.serviceChargePercent.toString().removeSuffix(".0")) }
  var customerNotifications by remember(currentSettings) { mutableStateOf(currentSettings.customerNotificationsEnabled) }
  var notificationSound by remember(currentSettings) { mutableStateOf(currentSettings.orderNotificationSoundEnabled) }
  var allowAdditionalOrders by remember(currentSettings) { mutableStateOf(currentSettings.allowAdditionalOrders) }
  var showSoldOutItems by remember(currentSettings) { mutableStateOf(currentSettings.showSoldOutItems) }
  var welcomeMessage by remember(currentSettings) { mutableStateOf(currentSettings.welcomeMessage) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    item {
      Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("QR & Customer Self-Ordering Controls", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
          QrSettingToggleRow("Enable QR Menu & Ordering", "Allow customers to scan table QR codes", qrOrderingEnabled) { qrOrderingEnabled = it }
          QrSettingToggleRow("Enable Customer Self-Ordering", "Turn off for view-only digital menu", selfOrderingEnabled) { selfOrderingEnabled = it }
          QrSettingToggleRow("Allow Guest Ordering", "Order without creating an account", allowGuestOrdering) { allowGuestOrdering = it }
          QrSettingToggleRow("Allow Additional Orders (Order More)", "Attach repeat orders to active table session", allowAdditionalOrders) { allowAdditionalOrders = it }
          QrSettingToggleRow("Show Sold Out Items", "Display out-of-stock dishes with Sold Out badge", showSoldOutItems) { showSoldOutItems = it }
        }
      }
    }

    item {
      Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Billing, Tax & Payment Gateway", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
          QrSettingToggleRow("Enable Online Payment", "Show Online Payment at customer checkout", onlinePaymentEnabled) { onlinePaymentEnabled = it }
          if (onlinePaymentEnabled) {
            OutlinedTextField(
              value = gatewayName,
              onValueChange = { gatewayName = it },
              label = { Text("Configured Payment Gateway") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = minOrderStr,
              onValueChange = { minOrderStr = it.filter { c -> c.isDigit() || c == '.' } },
              label = { Text("Min Order (${viewModel.currencySymbol})") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
              value = taxStr,
              onValueChange = { taxStr = it.filter { c -> c.isDigit() || c == '.' } },
              label = { Text("Tax %") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
              value = serviceChargeStr,
              onValueChange = { serviceChargeStr = it.filter { c -> c.isDigit() || c == '.' } },
              label = { Text("Service %") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
              singleLine = true,
              modifier = Modifier.weight(1f)
            )
          }
        }
      }
    }

    item {
      val soundState by viewModel.soundSettings.collectAsState()
      Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Table Alerts & Welcome Settings", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
          QrSettingToggleRow("Customer Order Notifications", "Notify dashboard, cashier & KDS on new QR order", customerNotifications) { customerNotifications = it }
          QrSettingToggleRow("Notification Sound Alert", "Play alert chime on order events", notificationSound) { notificationSound = it }
          QrSettingToggleRow(
            "Table Order Notification Sounds",
            "Play chime when new order arrives or order completes",
            soundState.soundSystemEnabled
          ) { enabled ->
            if (enabled) viewModel.enableSoundSystem()
            else viewModel.updateSoundSettings(soundState.copy(soundSystemEnabled = false))
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { viewModel.testNewOrderSound() },
              modifier = Modifier.weight(1f).height(44.dp).testTag("test_new_order_sound"),
              shape = RoundedCornerShape(10.dp),
              contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
              Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Test New Order", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = { viewModel.testOrderCompletedSound() },
              modifier = Modifier.weight(1f).height(44.dp).testTag("test_completed_sound"),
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
          OutlinedTextField(
            value = welcomeMessage,
            onValueChange = { welcomeMessage = it },
            label = { Text("Customer Menu Welcome Message") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }

    item {
      Button(
        onClick = {
          viewModel.saveQrSettings(
            QrOrderingSettingsEntity(
              restaurantId = viewModel.activeRestaurantId,
              qrOrderingEnabled = qrOrderingEnabled,
              selfOrderingEnabled = selfOrderingEnabled,
              onlinePaymentEnabled = onlinePaymentEnabled,
              paymentGatewayName = gatewayName.trim().ifBlank { "Fonepay / eSewa" },
              allowGuestOrdering = allowGuestOrdering,
              minimumOrderAmount = minOrderStr.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
              taxRatePercent = taxStr.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 13.0,
              serviceChargePercent = serviceChargeStr.toDoubleOrNull()?.coerceIn(0.0, 30.0) ?: 10.0,
              customerNotificationsEnabled = customerNotifications,
              orderNotificationSoundEnabled = notificationSound,
              allowAdditionalOrders = allowAdditionalOrders,
              showSoldOutItems = showSoldOutItems,
              welcomeMessage = welcomeMessage.trim()
            )
          )
        },
        modifier = Modifier.fillMaxWidth().height(50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
        shape = RoundedCornerShape(12.dp)
      ) {
        Text("Save QR Ordering Settings", color = Color.White, fontWeight = FontWeight.Bold)
      }
    }
  }
}

@Composable
private fun QrSettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
      Text(subtitle, fontSize = 11.sp, color = ElvoraGrayText)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
private fun QrOfflinePwaManagementTab(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val localNet by viewModel.localNetworkInfo.collectAsState()
  val serverPort by viewModel.localServerPort.collectAsState()
  val menuItems by viewModel.customerMenuItems.collectAsState()

  LazyColumn(
    modifier = Modifier.fillMaxSize().padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    item {
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Advanced Offline PWA & Local Server", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
          Text(
            "ELVORA's offline system allows customers to scan table QR codes and browse the complete menu even when internet connectivity is completely unavailable, via local Wi-Fi / Hotspot hosting.",
            color = Color.LightGray,
            fontSize = 12.sp
          )
        }
      }
    }

    item {
      Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Local Wi-Fi Server Status", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Server IP & Port", fontSize = 13.sp, color = ElvoraGrayText)
            Text(localNet.baseUrl ?: "http://127.0.0.1:$serverPort", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraBlue)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Network Interface", fontSize = 13.sp, color = ElvoraGrayText)
            Text(localNet.interfaceLabel, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraCharcoal)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Local Reachable", fontSize = 13.sp, color = ElvoraGrayText)
            Text(if (localNet.isLanReachable) "Active & Ready" else "Standby (Localhost)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = if (localNet.isLanReachable) ElvoraGreen else ElvoraYellow)
          }
          OutlinedButton(
            onClick = { viewModel.refreshServerNetwork() },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp)
          ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Refresh Local Wi-Fi Network Info")
          }
        }
      }
    }

    item {
      Card(shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Cached Menu & PWA Storage", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Cached Menu Catalog", fontSize = 13.sp, color = ElvoraGrayText)
            Text("${menuItems.size} items cached", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraGreen)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Storage Mechanism", fontSize = 13.sp, color = ElvoraGrayText)
            Text("IndexedDB + LocalStorage PWA Cache", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraCharcoal)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Offline Order Queue", fontSize = 13.sp, color = ElvoraGrayText)
            Text("Automatic Draft Sync Enabled", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraBlue)
          }
          Button(
            onClick = {
              viewModel.refreshServerNetwork()
              viewModel.showMessage("Menu cache synchronized successfully.")
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Default.Sync, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Synchronize Menu Cache Now", color = Color.White, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
