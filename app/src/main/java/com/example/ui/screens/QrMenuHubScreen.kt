package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudCustomerOrder
import com.example.cloud.CloudSyncUiState
import com.example.data.QrCodeEntity
import com.example.qr.QrCodeGenerator
import com.example.qr.QrDesignStyle
import com.example.qr.QrUrlValidator
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrMenuHubScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val qrCodes by viewModel.qrCodes.collectAsStateWithLifecycle()
  val cloudOrders by viewModel.cloudCustomerOrders.collectAsStateWithLifecycle()
  val cloudOrdersError by viewModel.cloudOrdersError.collectAsStateWithLifecycle()
  val googleUser by viewModel.firebaseGoogleUser.collectAsStateWithLifecycle()
  val syncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()

  var selectedTab by remember { mutableStateOf(0) } // 0 = QR Codes, 1 = Live QR Orders
  var baseUrlDraft by remember(viewModel.qrPublicBaseUrl) { mutableStateOf(viewModel.qrPublicBaseUrl) }
  var baseUrlError by remember { mutableStateOf<String?>(null) }
  var isExporting by remember { mutableStateOf(false) }

  var fullscreenQr by remember { mutableStateOf<QrCodeEntity?>(null) }
  var regenerateConfirmQr by remember { mutableStateOf<QrCodeEntity?>(null) }
  var acceptingOrder by remember { mutableStateOf<CloudCustomerOrder?>(null) }
  var rejectingOrder by remember { mutableStateOf<CloudCustomerOrder?>(null) }
  var rejectReasonInput by remember { mutableStateOf("Item currently unavailable") }
  var selectedPrepMinutes by remember { mutableStateOf(15) }

  val pendingOrdersCount = remember(cloudOrders) {
    cloudOrders.count { it.status.equals("Pending", ignoreCase = true) }
  }

  val tableFilter = viewModel.selectedQrTableNumberFilter
  val filteredQrCodes = remember(qrCodes, tableFilter) {
    if (tableFilter.isNullOrBlank()) qrCodes
    else qrCodes.filter {
      it.tableNumber.equals(tableFilter, ignoreCase = true) ||
        it.tableName.contains(tableFilter, ignoreCase = true) ||
        it.qrType == "RESTAURANT_MENU"
    }
  }

  LaunchedEffect(Unit) {
    viewModel.ensureDefaultQrCodesForActiveRestaurant()
  }

  fun copyLinkToClipboard(url: String, label: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ELVORA QR Menu URL", url))
    viewModel.showMessage("Copied $label HTTPS link to clipboard.")
  }

  fun openUrlInBrowser(url: String) {
    val validation = QrUrlValidator.validatePublicMenuBaseUrl(
      url.substringBefore("?").trimEnd('/')
    )
    if (validation.isFailure) {
      viewModel.showMessage(validation.exceptionOrNull()?.message ?: "Invalid public HTTPS URL.")
      return
    }
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }.onFailure {
      viewModel.showMessage("No web browser available to open link.")
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("QR Digital Menu & Ordering", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(
              viewModel.activeRestaurantName,
              fontSize = 11.sp,
              color = ElvoraGrayText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = {
              viewModel.selectedQrTableNumberFilter = null
              viewModel.navigateBack()
            },
            modifier = Modifier.testTag("qr_hub_back_button")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          TextButton(
            onClick = { viewModel.navigateTo(ElvoraScreen.CustomerMenuPreview) },
            modifier = Modifier.testTag("qr_hub_preview_button")
          ) {
            Icon(Icons.Default.PhoneAndroid, contentDescription = "Preview", tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Preview", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
          IconButton(
            onClick = { viewModel.syncCatalogAndQrsToCloud(silentIfNoMenu = false) },
            modifier = Modifier.testTag("qr_hub_sync_action")
          ) {
            Icon(Icons.Default.CloudUpload, contentDescription = "Sync Menu & QRs to Cloud", tint = ElvoraPrimary)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Column(
      modifier = Modifier
        .padding(padding)
        .fillMaxSize()
    ) {
      // Cloud Connection & Sync Status Card
      CloudSyncStatusBanner(
        googleEmail = googleUser?.email,
        syncState = syncState,
        lastSyncMillis = viewModel.lastCloudSyncMillis,
        menuCount = menuItems.size,
        qrCount = qrCodes.size,
        onConnectGoogle = {
          viewModel.signInWithFirebaseGoogle(context, navigateToDashboardOnSuccess = false) { _, msg ->
            viewModel.showMessage(msg)
          }
        },
        onSyncNow = { viewModel.syncCatalogAndQrsToCloud(silentIfNoMenu = false) }
      )

      // Tab Switcher
      TabRow(
        selectedTabIndex = selectedTab,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = ElvoraPrimary
      ) {
        Tab(
          selected = selectedTab == 0,
          onClick = { selectedTab = 0 },
          modifier = Modifier.testTag("qr_tab_codes"),
          text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(17.dp))
              Text("QR Codes (${qrCodes.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
          }
        )
        Tab(
          selected = selectedTab == 1,
          onClick = { selectedTab = 1 },
          modifier = Modifier.testTag("qr_tab_live_orders"),
          text = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(17.dp))
              Text("Live QR Orders", fontWeight = FontWeight.Bold, fontSize = 13.sp)
              if (pendingOrdersCount > 0) {
                Surface(shape = CircleShape, color = ElvoraPrimary) {
                  Text(
                    pendingOrdersCount.toString(),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                  )
                }
              }
            }
          }
        )
      }

      if (selectedTab == 0) {
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
          contentPadding = PaddingValues(vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (!tableFilter.isNullOrBlank()) {
            item {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = ElvoraGold.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    "Filtered for Table: $tableFilter",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ElvoraCharcoal
                  )
                  TextButton(
                    onClick = { viewModel.selectedQrTableNumberFilter = null },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.height(28.dp)
                  ) {
                    Text("Show All", fontSize = 11.sp, color = ElvoraPrimary, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }

          // Public HTTPS Base URL Configuration Card
          item {
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, ElvoraBorderColor)
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(18.dp))
                  Text("Public HTTPS Web Menu Destination", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Text(
                  "Every QR opens directly in Chrome or Safari without installing an app or customer login. Private IPs, localhost, and temporary preview links are automatically blocked.",
                  fontSize = 11.sp,
                  color = ElvoraGrayText
                )
                OutlinedTextField(
                  value = baseUrlDraft,
                  onValueChange = {
                    baseUrlDraft = it
                    baseUrlError = null
                  },
                  label = { Text("Public HTTPS Base URL") },
                  singleLine = true,
                  isError = baseUrlError != null,
                  supportingText = baseUrlError?.let { err ->
                    { Text(err, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
                  },
                  modifier = Modifier
                    .fillMaxWidth()
                    .testTag("qr_public_base_url_input")
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Button(
                    onClick = {
                      viewModel.updateQrPublicBaseUrl(baseUrlDraft) { ok, msg ->
                        baseUrlError = if (ok) null else msg
                      }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("save_qr_base_url_button")
                  ) {
                    Text("Validate & Apply URL", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                  }
                  OutlinedButton(
                    onClick = {
                      baseUrlDraft = QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL
                      baseUrlError = null
                      viewModel.resetQrPublicBaseUrlToDefault()
                    },
                    shape = RoundedCornerShape(8.dp)
                  ) {
                    Text("Default", fontSize = 12.sp)
                  }
                }
                OutlinedButton(
                  onClick = { viewModel.navigateTo(ElvoraScreen.MultiDeviceShare) },
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("qr_hub_share_portal_button")
                ) {
                  Icon(Icons.Default.Share, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Share Multi-Device Staff & Owner Portal Link", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }

          // Quick Bulk QR Generation & Printable Batch PDF Export
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Button(
                onClick = { viewModel.generateOrSyncAllTableQrs(syncToCloudIfSignedIn = true) },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraCharcoal),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("generate_all_table_qrs_button")
              ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Generate All QRs", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
              OutlinedButton(
                enabled = qrCodes.isNotEmpty() && !isExporting,
                onClick = {
                  scope.launch {
                    isExporting = true
                    try {
                      val exportRes = QrCodeGenerator.exportQrPdf(
                        context = context,
                        qrList = qrCodes,
                        restaurantName = viewModel.activeRestaurantName,
                        filePrefix = "ELVORA_All_Table_QRs"
                      )
                      viewModel.showMessage("Saved printable PDF: ${exportRes.downloadsDisplayPath}")
                      QrCodeGenerator.shareExportedFile(
                        context = context,
                        file = exportRes.internalFile,
                        mimeType = "application/pdf",
                        chooserTitle = "Print or Share All ELVORA QR Codes"
                      )
                    } catch (e: Exception) {
                      viewModel.showMessage(e.message ?: "Could not export PDF.")
                    } finally {
                      isExporting = false
                    }
                  }
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                  .weight(1f)
                  .testTag("export_all_qrs_pdf_button")
              ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = "Export All QRs PDF", tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isExporting) "Exporting..." else "Print All PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
              }
            }
          }

          // Premium QR Design Style Selector & Real Decodability Badge
          item {
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, ElvoraBorderColor)
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(18.dp))
                    Text("Premium Standee QR Style", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  }
                  Surface(shape = RoundedCornerShape(6.dp), color = ElvoraGreen.copy(alpha = 0.15f)) {
                    Row(
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(12.dp))
                      Text("100% Real Scannable", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElvoraGreen)
                    }
                  }
                }
                Text(
                  "Choose a professional luxury theme for your table standee posters and PDF print sheets. All QRs are encoded with Error Correction Level H and verified for instant camera scanability.",
                  fontSize = 11.sp,
                  color = ElvoraGrayText
                )
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  val styles = listOf(
                    QrDesignStyle.ROYAL_GOLD to "Royal Gold",
                    QrDesignStyle.TERRACOTTA_BISTRO to "Terracotta",
                    QrDesignStyle.EMERALD_MODERN to "Emerald",
                    QrDesignStyle.CLASSIC_ESPRESSO to "Espresso"
                  )
                  styles.forEach { (st, label) ->
                    val selected = viewModel.selectedQrDesignStyle == st
                    FilterChip(
                      selected = selected,
                      onClick = { viewModel.selectedQrDesignStyle = st },
                      label = { Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                      modifier = Modifier.weight(1f)
                    )
                  }
                }
              }
            }
          }

          if (filteredQrCodes.isEmpty()) {
            item {
              Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(44.dp))
                  Text("No QR codes generated yet", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                  Text(
                    "Tap Generate All QRs above to create your restaurant-wide and table-specific QR codes.",
                    fontSize = 12.sp,
                    color = ElvoraGrayText
                  )
                }
              }
            }
          } else {
            items(filteredQrCodes, key = { it.id }) { qr ->
              QrCodeManagementCard(
                qr = qr,
                isExporting = isExporting,
                currentStyle = viewModel.selectedQrDesignStyle,
                onPreviewClick = { fullscreenQr = qr },
                onCopyClick = { copyLinkToClipboard(qr.targetUrl, qr.tableName) },
                onOpenBrowserClick = { openUrlInBrowser(qr.targetUrl) },
                onDownloadPngClick = {
                  scope.launch {
                    isExporting = true
                    try {
                      val res = QrCodeGenerator.exportQrPng(context, qr, viewModel.activeRestaurantName, style = viewModel.selectedQrDesignStyle)
                      viewModel.showMessage("Saved PNG to ${res.downloadsDisplayPath}")
                      QrCodeGenerator.shareExportedFile(
                        context = context,
                        file = res.internalFile,
                        mimeType = "image/png",
                        chooserTitle = "Save or Share ${qr.tableName} QR Poster (PNG)"
                      )
                    } catch (e: Exception) {
                      viewModel.showMessage(e.message ?: "PNG export failed.")
                    } finally {
                      isExporting = false
                    }
                  }
                },
                onDownloadPdfClick = {
                  scope.launch {
                    isExporting = true
                    try {
                      val res = QrCodeGenerator.exportQrPdf(
                        context = context,
                        qrList = listOf(qr),
                        restaurantName = viewModel.activeRestaurantName,
                        filePrefix = "ELVORA_QR_${qr.tableNumber.ifBlank { "Menu" }}",
                        style = viewModel.selectedQrDesignStyle
                      )
                      viewModel.showMessage("Saved PDF to ${res.downloadsDisplayPath}")
                      QrCodeGenerator.shareExportedFile(
                        context = context,
                        file = res.internalFile,
                        mimeType = "application/pdf",
                        chooserTitle = "Print or Share ${qr.tableName} QR Poster (PDF)"
                      )
                    } catch (e: Exception) {
                      viewModel.showMessage(e.message ?: "PDF export failed.")
                    } finally {
                      isExporting = false
                    }
                  }
                },
                onToggleActive = { viewModel.toggleQrCodeActive(qr) },
                onRegenerate = { regenerateConfirmQr = qr }
              )
            }
          }
        }
      } else {
        // Tab 2: Real-Time Cloud Customer QR Orders Dashboard
        LazyColumn(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
          contentPadding = PaddingValues(vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (googleUser == null) {
            item {
              Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = ElvoraGold.copy(alpha = 0.14f)),
                border = BorderStroke(1.dp, ElvoraGold)
              ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  Text("Connect Google Sign-In for Live Cloud Orders", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                  Text(
                    "Customer orders submitted from phones scanning your QR codes arrive here in real time with table chime alerts once Google Sign-In is connected.",
                    fontSize = 12.sp,
                    color = ElvoraCharcoal
                  )
                  Button(
                    onClick = {
                      viewModel.signInWithFirebaseGoogle(context, navigateToDashboardOnSuccess = false) { _, msg ->
                        viewModel.showMessage(msg)
                      }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("orders_tab_connect_google_button")
                  ) {
                    Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sign in with Google", color = Color.White, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }

          if (!cloudOrdersError.isNullOrBlank()) {
            item {
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFFDC2626).copy(alpha = 0.12f),
                modifier = Modifier.fillMaxWidth()
              ) {
                Text(
                  "Cloud Listener Error: $cloudOrdersError",
                  color = Color(0xFF991B1B),
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier.padding(12.dp)
                )
              }
            }
          }

          if (cloudOrders.isEmpty()) {
            item {
              Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(48.dp))
                  Text("No incoming QR orders yet", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                  Text(
                    "Test the experience anytime using Preview Menu to place a live test order, or scan a synced QR from any mobile browser.",
                    fontSize = 12.sp,
                    color = ElvoraGrayText
                  )
                  OutlinedButton(
                    onClick = { viewModel.navigateTo(ElvoraScreen.CustomerMenuPreview) },
                    shape = RoundedCornerShape(10.dp)
                  ) {
                    Text("Open Customer Menu Preview", fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                  }
                }
              }
            }
          } else {
            items(cloudOrders, key = { it.id }) { order ->
              CloudQrOrderCard(
                order = order,
                currencySymbol = viewModel.currencySymbol,
                onAcceptClick = {
                  selectedPrepMinutes = 15
                  acceptingOrder = order
                },
                onRejectClick = {
                  rejectReasonInput = "Item currently unavailable"
                  rejectingOrder = order
                },
                onAdvanceStatus = { next -> viewModel.advanceCloudQrOrderStatus(order, next) }
              )
            }
          }
        }
      }
    }
  }

  // Full-Screen Branded Poster Preview Dialog
  fullscreenQr?.let { qr ->
    val posterBitmap = remember(qr.targetUrl, qr.qrToken, qr.tableName, viewModel.activeRestaurantName) {
      QrCodeGenerator.createBrandedPosterBitmap(qr, viewModel.activeRestaurantName, 720, 960).asImageBitmap()
    }
    AlertDialog(
      onDismissRequest = { fullscreenQr = null },
      title = {
        Text(qr.tableName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
      },
      text = {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Image(
            bitmap = posterBitmap,
            contentDescription = "Printable Standee Poster for ${qr.tableName}",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 360.dp)
              .clip(RoundedCornerShape(12.dp))
              .border(1.dp, ElvoraBorderColor, RoundedCornerShape(12.dp))
          )
          Text(
            qr.targetUrl,
            fontSize = 11.sp,
            color = ElvoraGrayText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      },
      confirmButton = {
        Button(
          onClick = { openUrlInBrowser(qr.targetUrl) },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) {
          Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text("Test in Browser", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { fullscreenQr = null }) { Text("Close") }
      }
    )
  }

  // Regenerate QR Confirmation Dialog
  regenerateConfirmQr?.let { qr ->
    AlertDialog(
      onDismissRequest = { regenerateConfirmQr = null },
      title = { Text("Regenerate QR Code?", fontWeight = FontWeight.Bold) },
      text = {
        Text(
          "This generates a new secure token for ${qr.tableName}. Any old printed QR stickers for this slot will immediately stop working once synced.",
          fontSize = 13.sp
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.regenerateQrCode(qr)
            regenerateConfirmQr = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) {
          Text("Regenerate Now", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { regenerateConfirmQr = null }) { Text("Cancel") }
      }
    )
  }

  // Accept Cloud Order + Prep Time Dialog
  acceptingOrder?.let { order ->
    AlertDialog(
      onDismissRequest = { acceptingOrder = null },
      title = { Text("Accept QR Order ${order.orderNumber}", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Table: ${order.tableName.ifBlank { order.tableNumber.ifBlank { order.orderType } }}", fontWeight = FontWeight.SemiBold)
          Text(order.itemsSummary, fontSize = 13.sp, color = ElvoraGrayText)
          Text("Estimated Preparation Time:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(10, 15, 20, 30).forEach { mins ->
              FilterChip(
                selected = selectedPrepMinutes == mins,
                onClick = { selectedPrepMinutes = mins },
                label = { Text("${mins}m", fontSize = 12.sp) }
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.acceptCloudQrOrder(order, prepMinutes = selectedPrepMinutes)
            acceptingOrder = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen)
        ) {
          Text("Send to Kitchen (KDS)", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { acceptingOrder = null }) { Text("Cancel") }
      }
    )
  }

  // Reject Cloud Order Dialog
  rejectingOrder?.let { order ->
    AlertDialog(
      onDismissRequest = { rejectingOrder = null },
      title = { Text("Reject QR Order ${order.orderNumber}", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Let the customer know why this order could not be accepted:", fontSize = 12.sp, color = ElvoraGrayText)
          OutlinedTextField(
            value = rejectReasonInput,
            onValueChange = { rejectReasonInput = it },
            label = { Text("Reason") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.rejectCloudQrOrder(order, rejectReasonInput)
            rejectingOrder = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
        ) {
          Text("Reject Order", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { rejectingOrder = null }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun CloudSyncStatusBanner(
  googleEmail: String?,
  syncState: CloudSyncUiState,
  lastSyncMillis: Long,
  menuCount: Int,
  qrCount: Int,
  onConnectGoogle: () -> Unit,
  onSyncNow: () -> Unit
) {
  val fmt = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }
  Surface(
    color = ElvoraCharcoal,
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(if (googleEmail != null) ElvoraGreen else ElvoraGold)
          )
          Column {
            Text(
              if (googleEmail != null) "Google Connected: $googleEmail"
              else "Google Sign-In Required for Cloud QR Sync",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 12.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            val statusSub = when (syncState) {
              is CloudSyncUiState.Syncing -> "Syncing $menuCount dishes & $qrCount QRs to Firestore..."
              is CloudSyncUiState.Synced -> "Cloud Live • ${syncState.itemCount} dishes, ${syncState.qrCount} QRs • ${fmt.format(Date(syncState.syncedAtMillis))}"
              is CloudSyncUiState.Error -> "Sync Issue: ${syncState.message}"
              is CloudSyncUiState.Idle -> {
                if (lastSyncMillis > 0L) "Last synced: ${fmt.format(Date(lastSyncMillis))} • Tap Sync Cloud after edits"
                else "Tap Sync Cloud to publish $menuCount dishes & $qrCount QRs live"
              }
              is CloudSyncUiState.NotSignedIn -> "Sign in with Google so customer phones load your live menu & submit orders"
            }
            Text(
              statusSub,
              color = Color(0xFFD9CDBB),
              fontSize = 11.sp,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
        Spacer(modifier = Modifier.width(8.dp))
        if (googleEmail == null) {
          Button(
            onClick = onConnectGoogle,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold, contentColor = ElvoraCharcoal),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("qr_hub_connect_google_button")
          ) {
            Text("Sign In", fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        } else {
          Button(
            onClick = onSyncNow,
            enabled = syncState !is CloudSyncUiState.Syncing,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary, contentColor = Color.White),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.testTag("qr_hub_sync_now_button")
          ) {
            if (syncState is CloudSyncUiState.Syncing) {
              CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
            } else {
              Text("Sync Cloud", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QrCodeManagementCard(
  qr: QrCodeEntity,
  isExporting: Boolean,
  currentStyle: QrDesignStyle = QrDesignStyle.ROYAL_GOLD,
  onPreviewClick: () -> Unit,
  onCopyClick: () -> Unit,
  onOpenBrowserClick: () -> Unit,
  onDownloadPngClick: () -> Unit,
  onDownloadPdfClick: () -> Unit,
  onToggleActive: () -> Unit,
  onRegenerate: () -> Unit
) {
  val qrBitmap = remember(qr.targetUrl, currentStyle) {
    QrCodeGenerator.generateStyledQrBitmap(qr.targetUrl, 360, style = currentStyle, includeCenterEmblem = true).asImageBitmap()
  }
  val isMain = qr.qrType == "RESTAURANT_MENU"

  Card(
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, if (isMain) ElvoraGold.copy(alpha = 0.6f) else ElvoraBorderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("qr_card_${qr.qrToken}")
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(92.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .border(1.dp, ElvoraBorderColor, RoundedCornerShape(10.dp))
            .clickable { onPreviewClick() }
            .padding(6.dp),
          contentAlignment = Alignment.Center
        ) {
          Image(
            bitmap = qrBitmap,
            contentDescription = "QR Code for ${qr.tableName}",
            modifier = Modifier.fillMaxSize()
          )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = if (isMain) ElvoraGold.copy(alpha = 0.2f) else ElvoraPrimary.copy(alpha = 0.14f)
            ) {
              Text(
                if (isMain) "RESTAURANT MENU" else "TABLE ${qr.tableNumber}",
                color = if (isMain) ElvoraCharcoal else ElvoraPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
              )
            }
            Switch(
              checked = qr.isActive,
              onCheckedChange = { onToggleActive() },
              modifier = Modifier.testTag("qr_active_switch_${qr.qrToken}")
            )
          }

          Text(qr.tableName, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
          if (qr.area.isNotBlank()) {
            Text("${qr.area} • ${if (qr.isActive) "Active & Scannable" else "Deactivated"}", fontSize = 11.sp, color = if (qr.isActive) ElvoraGreen else ElvoraGrayText)
          }
          Text(
            qr.targetUrl,
            fontSize = 11.sp,
            color = ElvoraGrayText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        OutlinedButton(
          onClick = onCopyClick,
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Default.ContentCopy, contentDescription = "Copy Link", modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Copy", fontSize = 11.sp)
        }
        OutlinedButton(
          onClick = onOpenBrowserClick,
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open in Browser", modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("Open", fontSize = 11.sp)
        }
        OutlinedButton(
          onClick = onDownloadPngClick,
          enabled = !isExporting,
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Default.Image, contentDescription = "Save PNG", modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("PNG", fontSize = 11.sp)
        }
        OutlinedButton(
          onClick = onDownloadPdfClick,
          enabled = !isExporting,
          shape = RoundedCornerShape(8.dp),
          contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(Icons.Default.PictureAsPdf, contentDescription = "Save PDF", modifier = Modifier.size(14.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text("PDF", fontSize = 11.sp)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        TextButton(
          onClick = onPreviewClick,
          contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp)
        ) {
          Icon(Icons.Default.ZoomOutMap, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElvoraPrimary)
          Spacer(modifier = Modifier.width(4.dp))
          Text("Poster Preview", fontSize = 11.sp, color = ElvoraPrimary, fontWeight = FontWeight.Bold)
        }
        TextButton(
          onClick = onRegenerate,
          contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
          modifier = Modifier.height(30.dp)
        ) {
          Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElvoraTerracotta)
          Spacer(modifier = Modifier.width(4.dp))
          Text("Regenerate QR", fontSize = 11.sp, color = ElvoraTerracotta, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun CloudQrOrderCard(
  order: CloudCustomerOrder,
  currencySymbol: String,
  onAcceptClick: () -> Unit,
  onRejectClick: () -> Unit,
  onAdvanceStatus: (String) -> Unit
) {
  val statusColor = when (order.status) {
    "Pending" -> ElvoraPrimary
    "Accepted" -> ElvoraGold
    "Preparing" -> Color(0xFFD97706)
    "Ready" -> ElvoraGreen
    "Completed" -> Color(0xFF047857)
    "Rejected", "Cancelled" -> Color(0xFFDC2626)
    else -> ElvoraGrayText
  }

  Card(
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, if (order.status == "Pending") ElvoraPrimary else ElvoraBorderColor),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("cloud_order_card_${order.id}")
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(order.orderNumber.ifBlank { "QR Order" }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          Surface(shape = RoundedCornerShape(6.dp), color = ElvoraCharcoal) {
            Text(
              order.tableName.ifBlank { order.tableNumber.ifBlank { order.orderType } },
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
            )
          }
        }
        Surface(shape = RoundedCornerShape(6.dp), color = statusColor.copy(alpha = 0.14f)) {
          Text(
            order.status,
            color = statusColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
          )
        }
      }

      if (order.customerName.isNotBlank() || order.customerPhone.isNotBlank()) {
        Text(
          "Guest: ${order.customerName.ifBlank { "Walk-in QR" }}${if (order.customerPhone.isNotBlank()) " • ${order.customerPhone}" else ""}",
          fontSize = 12.sp,
          color = ElvoraGrayText
        )
      }

      if (order.itemsLines.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          order.itemsLines.forEach { line ->
            Text("• $line", fontSize = 13.sp, fontWeight = FontWeight.Medium)
          }
        }
      } else {
        Text(order.itemsSummary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
      }

      if (order.specialInstructions.isNotBlank()) {
        Surface(shape = RoundedCornerShape(8.dp), color = ElvoraGold.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
          Text(
            "Note: ${order.specialInstructions}",
            fontSize = 12.sp,
            color = ElvoraCharcoal,
            modifier = Modifier.padding(8.dp)
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            "$currencySymbol ${String.format("%,.2f", order.grandTotal)}",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = ElvoraPrimary
          )
          Text("${order.paymentMethod} • ${order.source}", fontSize = 11.sp, color = ElvoraGrayText)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          when (order.status) {
            "Pending" -> {
              OutlinedButton(
                onClick = onRejectClick,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
              ) {
                Text("Reject", fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
              Button(
                onClick = onAcceptClick,
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
              ) {
                Text("Accept -> KOT", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
            "Accepted" -> {
              Button(
                onClick = { onAdvanceStatus("Preparing") },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
              ) {
                Text("Preparing", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
            "Preparing" -> {
              Button(
                onClick = { onAdvanceStatus("Ready") },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
              ) {
                Text("Mark Ready", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
            "Ready" -> {
              Button(
                onClick = { onAdvanceStatus("Completed") },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraCharcoal),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
              ) {
                Text("Complete", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
          }
        }
      }
    }
  }
}
