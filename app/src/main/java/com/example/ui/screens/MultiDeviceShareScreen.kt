package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudSyncUiState
import com.example.qr.QrCodeGenerator
import com.example.qr.QrUrlValidator
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MultiDeviceShareScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val googleUser by viewModel.firebaseGoogleUser.collectAsStateWithLifecycle()
  val syncState by viewModel.cloudSyncState.collectAsStateWithLifecycle()
  val authorizedMembers by viewModel.authorizedMembers.collectAsStateWithLifecycle()

  val portalUrl = remember(viewModel.qrPublicBaseUrl, viewModel.activeRestaurantToken) {
    viewModel.getShareablePortalUrl()
  }
  val shareMessage = remember(viewModel.activeRestaurantName, portalUrl) {
    QrUrlValidator.buildPortalShareMessage(viewModel.activeRestaurantName, portalUrl)
  }
  val qrBitmap = remember(portalUrl, viewModel.selectedQrDesignStyle) {
    runCatching {
      QrCodeGenerator.generateStyledQrBitmap(
        url = portalUrl,
        sizePx = 560,
        style = viewModel.selectedQrDesignStyle,
        includeCenterEmblem = false
      )
    }.getOrNull()
  }

  var baseUrlDraft by remember(viewModel.qrPublicBaseUrl) { mutableStateOf(viewModel.qrPublicBaseUrl) }
  var baseUrlError by remember { mutableStateOf<String?>(null) }

  var showAuthorizeDialog by remember { mutableStateOf(false) }
  var inviteName by remember { mutableStateOf("") }
  var inviteEmail by remember { mutableStateOf("") }
  var inviteRole by remember { mutableStateOf("Manager") }
  var inviteError by remember { mutableStateOf<String?>(null) }

  fun copyPortalUrl() {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("ELVORA Multi-Device HTTPS Link", portalUrl))
    viewModel.showMessage("Copied public HTTPS portal link to clipboard.")
  }

  fun shareSystemChooser() {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, "ELVORA Workspace Access — ${viewModel.activeRestaurantName}")
      putExtra(Intent.EXTRA_TEXT, shareMessage)
    }
    runCatching {
      context.startActivity(Intent.createChooser(sendIntent, "Share ELVORA Public HTTPS Link"))
    }.onFailure {
      copyPortalUrl()
    }
  }

  fun shareWhatsApp() {
    val waIntent = Intent(Intent.ACTION_VIEW, Uri.parse(QrUrlValidator.buildWhatsAppShareUrl(shareMessage)))
    runCatching {
      context.startActivity(waIntent)
    }.onFailure {
      shareSystemChooser()
    }
  }

  fun shareMessenger() {
    val messengerIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      setPackage("com.facebook.orca")
      putExtra(Intent.EXTRA_TEXT, shareMessage)
    }
    runCatching {
      context.startActivity(messengerIntent)
    }.onFailure {
      shareSystemChooser()
    }
  }

  fun shareSms() {
    val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse(QrUrlValidator.buildSmsShareUri(shareMessage)))
    runCatching {
      context.startActivity(smsIntent)
    }.onFailure {
      shareSystemChooser()
    }
  }

  fun openInBrowser() {
    val baseCheck = QrUrlValidator.validatePublicMenuBaseUrl(portalUrl.substringBefore("/manage"))
    if (baseCheck.isFailure) {
      viewModel.showMessage(baseCheck.exceptionOrNull()?.message ?: "Invalid HTTPS link.")
      return
    }
    runCatching {
      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl)))
    }.onFailure {
      viewModel.showMessage("No browser installed on this device.")
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Multi-Device Access & Share", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(
              "${viewModel.activeRestaurantName} • Role: ${viewModel.cloudWorkspaceRole}",
              fontSize = 11.sp,
              color = ElvoraGrayText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = { viewModel.navigateBack() },
            modifier = Modifier.testTag("multi_device_back_button")
          ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = { viewModel.syncFullWorkspaceToCloud(silent = false) },
            enabled = !viewModel.isMultiDeviceSyncing,
            modifier = Modifier.testTag("multi_device_sync_top_button")
          ) {
            Icon(
              Icons.Default.CloudSync,
              contentDescription = "Sync All Devices",
              tint = ElvoraPrimary
            )
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Box(
      modifier = Modifier
        .padding(padding)
        .fillMaxSize(),
      contentAlignment = Alignment.TopCenter
    ) {
      LazyColumn(
        modifier = Modifier
          .widthIn(max = 760.dp)
          .fillMaxSize()
          .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // 1. Hero Public HTTPS Portal Card
        item {
          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                  modifier = Modifier.weight(1f)
                ) {
                  Box(
                    modifier = Modifier
                      .size(42.dp)
                      .clip(CircleShape)
                      .background(ElvoraGreen.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(Icons.Default.Devices, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(22.dp))
                  }
                  Column {
                    Text(
                      "Public HTTPS Platform Link",
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                      fontSize = 16.sp
                    )
                    Text(
                      "Android • iPhone • iPad • Laptop • Desktop",
                      color = Color.LightGray,
                      fontSize = 11.sp
                    )
                  }
                }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = ElvoraGreen.copy(alpha = 0.2f)
                ) {
                  Text(
                    "HTTPS",
                    color = ElvoraGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                  )
                }
              }

              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color.White.copy(alpha = 0.09f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { copyPortalUrl() }
                  .testTag("portal_https_url_box")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Text(
                    portalUrl,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                  )
                  Icon(
                    Icons.Default.ContentCopy,
                    contentDescription = "Copy Link",
                    tint = ElvoraGold,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }

              Text(
                "No Google Play Store install required. Team members open this HTTPS link in Chrome or Safari and sign in with an authorized account. Customer QR menus stay completely separate on /.",
                color = Color(0xFFD6D3D1),
                fontSize = 11.sp,
                lineHeight = 16.sp
              )
            }
          }
        }

        // 2. Working Share Link Actions Card
        item {
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, ElvoraBorderColor),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Share, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(20.dp))
                Text("Share Access Link", fontWeight = FontWeight.Bold, fontSize = 15.sp)
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = { copyPortalUrl() },
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("copy_portal_link_button")
                ) {
                  Icon(Icons.Default.ContentCopy, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Copy Link", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                FilledTonalButton(
                  onClick = { shareSystemChooser() },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("native_share_portal_button")
                ) {
                  Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Share Sheet", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShareChannelTile(
                  label = "WhatsApp",
                  icon = Icons.Default.Chat,
                  tint = ElvoraGreen,
                  testTag = "share_whatsapp_button",
                  modifier = Modifier.weight(1f),
                  onClick = { shareWhatsApp() }
                )
                ShareChannelTile(
                  label = "Messenger",
                  icon = Icons.AutoMirrored.Filled.Send,
                  tint = ElvoraBlue,
                  testTag = "share_messenger_button",
                  modifier = Modifier.weight(1f),
                  onClick = { shareMessenger() }
                )
                ShareChannelTile(
                  label = "SMS",
                  icon = Icons.Default.Sms,
                  tint = ElvoraGold,
                  testTag = "share_sms_button",
                  modifier = Modifier.weight(1f),
                  onClick = { shareSms() }
                )
                ShareChannelTile(
                  label = "Browser",
                  icon = Icons.AutoMirrored.Filled.OpenInNew,
                  tint = ElvoraPrimary,
                  testTag = "open_portal_browser_button",
                  modifier = Modifier.weight(1f),
                  onClick = { openInBrowser() }
                )
              }
            }
          }
        }

        // 3. Scannable QR Code for Instant Phone Login
        if (qrBitmap != null) {
          item {
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, ElvoraBorderColor),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White,
                  border = BorderStroke(1.dp, ElvoraBorderColor),
                  modifier = Modifier.size(116.dp)
                ) {
                  Image(
                    bitmap = qrBitmap.asImageBitmap(),
                    contentDescription = "Scannable QR Code for ELVORA Management Portal",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(6.dp)
                  )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("Scan to Open on Another Phone", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                  Text(
                    "Point any Android or iPhone camera at this QR code to launch ELVORA directly in Chrome or Safari and sign in securely.",
                    fontSize = 11.sp,
                    color = ElvoraGrayText,
                    lineHeight = 15.sp
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ElvoraPrimary.copy(alpha = 0.1f)
                  ) {
                    Text(
                      "Workspace: ${viewModel.activeRestaurantToken}",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = ElvoraPrimary,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }
              }
            }
          }
        }

        // 4. Multi-Provider Public HTTPS Domain Configuration
        item {
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, ElvoraBorderColor),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.Public, contentDescription = null, tint = ElvoraBlue, modifier = Modifier.size(20.dp))
                Text("Public HTTPS Hosting Domain", fontWeight = FontWeight.Bold, fontSize = 15.sp)
              }
              Text(
                "Host ELVORA on Firebase Hosting, Cloudflare Pages, Netlify, Vercel, Cloud Run, or your own custom HTTPS domain. Localhost, private IPs, and temporary dev URLs are strictly blocked.",
                fontSize = 11.sp,
                color = ElvoraGrayText
              )

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                listOf(
                  "Firebase Hosting" to QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL,
                  "Cloudflare Pages" to "https://elvora-cafe.pages.dev",
                  "Netlify" to "https://elvora-cafe.netlify.app",
                  "Vercel" to "https://elvora-cafe.vercel.app"
                ).forEach { (providerLabel, presetUrl) ->
                  val isSelected = baseUrlDraft.trimEnd('/').equals(presetUrl, ignoreCase = true)
                  FilterChip(
                    selected = isSelected,
                    onClick = {
                      baseUrlDraft = presetUrl
                      baseUrlError = null
                    },
                    label = { Text(providerLabel, fontSize = 12.sp) },
                    modifier = Modifier.heightIn(min = 48.dp)
                  )
                }
              }

              OutlinedTextField(
                value = baseUrlDraft,
                onValueChange = {
                  baseUrlDraft = it
                  baseUrlError = null
                },
                label = { Text("Public HTTPS Base URL") },
                placeholder = { Text("https://elvora.yourcafe.com") },
                singleLine = true,
                isError = baseUrlError != null,
                supportingText = baseUrlError?.let { err ->
                  { Text(err, color = MaterialTheme.colorScheme.error, fontSize = 11.sp) }
                },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("multi_device_base_url_input")
              )

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                  onClick = {
                    viewModel.updateQrPublicBaseUrl(baseUrlDraft) { ok, msg ->
                      baseUrlError = if (ok) null else msg
                    }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("multi_device_apply_url_button")
                ) {
                  Text("Apply HTTPS Domain", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
                OutlinedButton(
                  onClick = {
                    baseUrlDraft = QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL
                    baseUrlError = null
                    viewModel.resetQrPublicBaseUrlToDefault()
                  },
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier.heightIn(min = 48.dp)
                ) {
                  Text("Reset Default", fontSize = 12.sp)
                }
              }
            }
          }
        }

        // 5. Real-Time Cloud Sync & Workspace Switcher Card
        item {
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, ElvoraBorderColor),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Default.Sync, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(20.dp))
                  Text("Multi-Device Cloud Sync", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                if (googleUser != null) {
                  Surface(shape = RoundedCornerShape(8.dp), color = ElvoraGreen.copy(alpha = 0.14f)) {
                    Text(
                      "Connected",
                      color = ElvoraGreen,
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                  }
                }
              }

              if (googleUser == null) {
                Text(
                  "Connect Google Sign-In to synchronize orders, kitchen display, tables, menu, inventory, staff, and customers across all phones and browsers in real time.",
                  fontSize = 12.sp,
                  color = ElvoraGrayText
                )
                Button(
                  onClick = {
                    viewModel.signInWithFirebaseGoogle(context, navigateToDashboardOnSuccess = false) { _, msg ->
                      viewModel.showMessage(msg)
                    }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("multi_device_connect_google_button")
                ) {
                  Icon(Icons.Default.AccountCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Connect Google Sign-In", color = Color.White, fontWeight = FontWeight.Bold)
                }
              } else {
                Text(
                  "Signed in as ${googleUser?.email ?: "Authorized User"} • Role: ${viewModel.cloudWorkspaceRole}",
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold
                )
                val syncStatusLine = when (val st = syncState) {
                  is CloudSyncUiState.Syncing -> "Synchronizing catalog & operational records..."
                  is CloudSyncUiState.Synced -> {
                    val ts = SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()).format(Date(st.syncedAtMillis))
                    "Last synced $ts • ${st.itemCount} menu items • ${st.qrCount} QRs"
                  }
                  is CloudSyncUiState.Error -> "Sync warning: ${st.message}"
                  else -> "Live Firestore sync active on this workspace"
                }
                Text(syncStatusLine, fontSize = 11.sp, color = ElvoraGrayText)

                viewModel.lastMultiDeviceSyncSummary?.let { summary ->
                  Text(
                    "Cloud snapshot: ${summary.tablesSynced} tables • ${summary.ordersSynced} orders • ${summary.inventorySynced} stock • ${summary.staffSynced} staff • ${summary.customersSynced} customers",
                    fontSize = 11.sp,
                    color = ElvoraGreen,
                    fontWeight = FontWeight.Medium
                  )
                }

                Button(
                  onClick = { viewModel.syncFullWorkspaceToCloud(silent = false) },
                  enabled = !viewModel.isMultiDeviceSyncing,
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraCharcoal),
                  shape = RoundedCornerShape(10.dp),
                  modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("multi_device_sync_now_button")
                ) {
                  Icon(Icons.Default.CloudUpload, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    if (viewModel.isMultiDeviceSyncing) "Syncing Devices..." else "Sync All Devices Now",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                  )
                }

                if (viewModel.accessibleCloudWorkspaces.isNotEmpty()) {
                  HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                  Text("Accessible Cloud Workspaces", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  viewModel.accessibleCloudWorkspaces.forEach { ws ->
                    val isCurrent = ws.restaurantToken.equals(viewModel.activeRestaurantToken, ignoreCase = true)
                    Surface(
                      shape = RoundedCornerShape(10.dp),
                      color = if (isCurrent) ElvoraPrimary.copy(alpha = 0.1f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                      border = if (isCurrent) BorderStroke(1.dp, ElvoraPrimary) else null,
                      modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                          if (!isCurrent) viewModel.switchToCloudWorkspace(ws)
                        }
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                      ) {
                        Column(modifier = Modifier.weight(1f)) {
                          Text(ws.restaurantName.ifBlank { ws.restaurantToken }, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                          Text("${ws.city.ifBlank { "Workspace" }} • Token: ${ws.restaurantToken}", fontSize = 11.sp, color = ElvoraGrayText)
                        }
                        if (isCurrent) {
                          Text("Active", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        } else {
                          Text("Switch", color = ElvoraBlue, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }

        // 6. Authorized Multi-Device Team Access Card
        item {
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, ElvoraBorderColor),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(20.dp))
                  Text("Authorized Multi-Device Team", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
                Button(
                  onClick = {
                    inviteName = ""
                    inviteEmail = ""
                    inviteRole = "Manager"
                    inviteError = null
                    showAuthorizeDialog = true
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                  shape = RoundedCornerShape(8.dp),
                  modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("authorize_device_user_button")
                ) {
                  Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Authorize", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
              }
              Text(
                "Only verified emails listed here (or the workspace owner) can sign in on another phone, tablet, or browser to access this cafe's live data.",
                fontSize = 11.sp,
                color = ElvoraGrayText
              )
            }
          }
        }

        if (authorizedMembers.isEmpty()) {
          item {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, ElvoraBorderColor),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                if (googleUser == null) "Connect Google Sign-In to view and manage authorized team members."
                else "No additional staff emails authorized yet. Tap Authorize to add a Manager, Cashier, Chef, or Waiter.",
                fontSize = 12.sp,
                color = ElvoraGrayText,
                modifier = Modifier.padding(16.dp)
              )
            }
          }
        } else {
          items(authorizedMembers, key = { it.id }) { member ->
            val isActive = member.status.equals("Active", ignoreCase = true)
            Card(
              shape = RoundedCornerShape(12.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, ElvoraBorderColor),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      member.name.ifBlank { member.email },
                      fontWeight = FontWeight.Bold,
                      fontSize = 14.sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Surface(shape = RoundedCornerShape(6.dp), color = ElvoraBlue.copy(alpha = 0.14f)) {
                      Text(
                        member.role,
                        color = ElvoraBlue,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }
                  Text(member.email, fontSize = 12.sp, color = ElvoraGrayText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(
                    if (isActive) {
                      if (member.claimedUid.isNotBlank()) "Active • Verified on device" else "Active • Pending first sign-in"
                    } else {
                      "Revoked"
                    },
                    fontSize = 11.sp,
                    color = if (isActive) ElvoraGreen else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                  )
                }
                if (isActive) {
                  OutlinedButton(
                    onClick = { viewModel.revokeMultiDeviceEmail(member) },
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                  ) {
                    Text("Revoke", fontSize = 12.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showAuthorizeDialog) {
    AlertDialog(
      onDismissRequest = { showAuthorizeDialog = false },
      title = { Text("Authorize Multi-Device User", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = inviteName,
            onValueChange = { inviteName = it },
            label = { Text("Team Member Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("authorize_name_input")
          )
          OutlinedTextField(
            value = inviteEmail,
            onValueChange = {
              inviteEmail = it
              inviteError = null
            },
            label = { Text("Google / Work Email") },
            placeholder = { Text("cashier@yourcafe.com") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            singleLine = true,
            isError = inviteError != null,
            supportingText = inviteError?.let { err -> { Text(err, fontSize = 11.sp) } },
            modifier = Modifier.fillMaxWidth().testTag("authorize_email_input")
          )
          Text("Assign Workspace Role", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraGrayText)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf("Manager", "Cashier", "Chef", "Waiter").forEach { roleOption ->
              FilterChip(
                selected = inviteRole == roleOption,
                onClick = { inviteRole = roleOption },
                label = { Text(roleOption, fontSize = 12.sp) },
                modifier = Modifier.heightIn(min = 48.dp)
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val cleanEmail = inviteEmail.trim().lowercase()
            if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
              inviteError = "Enter a valid email address."
              return@Button
            }
            viewModel.authorizeMultiDeviceEmail(
              email = cleanEmail,
              name = inviteName.trim().ifBlank { cleanEmail.substringBefore("@") },
              role = inviteRole
            ) { ok, msg ->
              if (ok) {
                showAuthorizeDialog = false
              } else {
                inviteError = msg
              }
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          modifier = Modifier.heightIn(min = 48.dp).testTag("confirm_authorize_user_button")
        ) {
          Text("Authorize Email", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showAuthorizeDialog = false },
          modifier = Modifier.heightIn(min = 48.dp)
        ) {
          Text("Cancel")
        }
      }
    )
  }
}

@Composable
private fun ShareChannelTile(
  label: String,
  icon: ImageVector,
  tint: Color,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(10.dp),
    color = tint.copy(alpha = 0.1f),
    border = BorderStroke(1.dp, tint.copy(alpha = 0.25f)),
    modifier = modifier
      .heightIn(min = 64.dp)
      .clip(RoundedCornerShape(10.dp))
      .clickable { onClick() }
      .testTag(testTag)
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
      Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
  }
}
