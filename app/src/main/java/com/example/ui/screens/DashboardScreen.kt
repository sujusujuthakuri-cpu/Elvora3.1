package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.location.GoogleMapsLocationHelper
import com.example.payment.ElvoraFeature
import com.example.ui.components.DishImage
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import com.example.util.rememberLiveTimeGreeting
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val orders by viewModel.orders.collectAsStateWithLifecycle()
  val inventory by viewModel.inventory.collectAsStateWithLifecycle()
  val transactions by viewModel.transactions.collectAsStateWithLifecycle()
  val wasteRecords by viewModel.wasteRecords.collectAsStateWithLifecycle()
  val tables by viewModel.tables.collectAsStateWithLifecycle()
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
  val recipes by viewModel.recipes.collectAsStateWithLifecycle()
  val soundSettings by viewModel.soundSettings.collectAsStateWithLifecycle()
  val payments by viewModel.getPaymentsForActiveRestaurant().collectAsStateWithLifecycle(initialValue = emptyList())
  val entitlements by viewModel.activeSubscriptionEntitlements.collectAsStateWithLifecycle()

  var showEditLayoutDialog by remember { mutableStateOf(false) }

  val curr = viewModel.currencySymbol
  val validOrders = remember(orders) { orders.filter { it.status != "Cancelled" } }
  val todaysSales = remember(validOrders) { validOrders.sumOf { it.totalAmount } }
  val extraIncome = remember(transactions) { transactions.filter { it.type == "Income" }.sumOf { it.amount } }
  val todaysPurchases = remember(transactions) { transactions.filter { it.type == "Purchase" }.sumOf { it.amount } }
  val todaysExpenses = remember(transactions) { transactions.filter { it.type == "Expense" }.sumOf { it.amount } }
  val todaysIncome = remember(todaysSales, extraIncome, todaysPurchases, todaysExpenses) {
    (todaysSales + extraIncome) - (todaysPurchases + todaysExpenses)
  }
  val dailyAvgSales = remember(validOrders, todaysSales) {
    if (validOrders.isEmpty()) 0.0 else todaysSales / validOrders.size.coerceAtLeast(1)
  }

  val lowStockCount = remember(inventory) { inventory.count { it.currentStock <= it.minStock } }
  val totalStockValue = remember(inventory) { inventory.sumOf { it.currentStock * it.unitPrice } }
  val totalWasteCost = remember(wasteRecords) { wasteRecords.sumOf { it.cost } }
  val purchaseCount = remember(transactions) { transactions.count { it.type == "Purchase" } }

  val activeOrders = remember(orders) { orders.count { it.status == "Active" } }
  val activeKots = remember(orders) { orders.count { it.status == "KOT" } }
  val readyOrders = remember(orders) { orders.count { it.status == "Ready" } }
  val completedOrders = remember(orders) { orders.count { it.status == "Completed" } }
  val liveTableOrders = remember(orders) {
    orders.filter { it.status == "Active" || it.status == "KOT" || it.status == "Ready" }
      .sortedByDescending { it.timestamp }
      .take(6)
  }
  val activeGuests = remember(tables, activeOrders, activeKots) {
    tables.filter { it.status == "Occupied" }.sumOf { it.capacity }.coerceAtLeast(activeOrders + activeKots)
  }

  val dishOrderCounts = remember(orders) {
    val map = mutableMapOf<String, Int>()
    validOrders.forEach { order ->
      order.itemsSummary.split(",").forEach { token ->
        val trimmed = token.trim()
        val match = Regex("""^(\d+)x\s+(.+)$""").find(trimmed)
        if (match != null) {
          val q = match.groupValues[1].toIntOrNull() ?: 1
          val name = match.groupValues[2].trim().lowercase()
          map[name] = (map[name] ?: 0) + q
        }
      }
    }
    map
  }

  val orderDishes = remember(menuItems, dishOrderCounts) {
    menuItems.sortedByDescending { (dishOrderCounts[it.name.lowercase()] ?: 0) * 10 + if (it.isFeatured) 5 else 0 }.take(8)
  }

  val peakHourLabel = remember(orders) {
    if (orders.isEmpty()) "No data"
    else {
      val cal = Calendar.getInstance()
      val hourCounts = orders.groupingBy {
        cal.timeInMillis = it.timestamp
        cal.get(Calendar.HOUR_OF_DAY)
      }.eachCount()
      val peak = hourCounts.maxByOrNull { it.value }?.key ?: 12
      val amPm = if (peak >= 12) "PM" else "AM"
      val h12 = if (peak % 12 == 0) 12 else peak % 12
      "$h12:00 $amPm"
    }
  }

  val liveGreeting = rememberLiveTimeGreeting()

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background)
      .padding(16.dp)
      .testTag("dashboard_lazy_column"),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Personalized Greeting & Workspace Banner
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
      ) {
        Column(modifier = Modifier.padding(18.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
              Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(liveGreeting.accentColor.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(liveGreeting.icon, contentDescription = liveGreeting.greeting, tint = liveGreeting.accentColor, modifier = Modifier.size(22.dp))
              }
              Column {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Text(
                    "${liveGreeting.greeting}, ${viewModel.currentUserName}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).testTag("dashboard_greeting_text")
                  )
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = liveGreeting.accentColor.copy(alpha = 0.18f),
                    modifier = Modifier.testTag("dashboard_live_time_badge")
                  ) {
                    Text(
                      "${liveGreeting.formattedTime} Nepal",
                      color = liveGreeting.accentColor,
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                  }
                }
                Text(
                  "${viewModel.activeRestaurantName} • ${viewModel.activeRestaurantAddress.ifBlank { viewModel.activeRestaurantCity }}",
                  color = Color.LightGray,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
            IconButton(
              onClick = { showEditLayoutDialog = true },
              modifier = Modifier.testTag("edit_dashboard_layout_button")
            ) {
              Icon(Icons.Default.Tune, contentDescription = "Edit Dashboard Layout", tint = Color.White)
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.White.copy(alpha = 0.1f),
              modifier = Modifier.clickable {
                GoogleMapsLocationHelper.openInGoogleMaps(
                  context = context,
                  latitude = viewModel.activeRestaurantLatitude,
                  longitude = viewModel.activeRestaurantLongitude,
                  label = viewModel.activeRestaurantName,
                  customUrl = viewModel.activeRestaurantMapsUrl
                )
              }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(Icons.Default.Map, contentDescription = "Open Google Maps", tint = Color(0xFF93C5FD), modifier = Modifier.size(14.dp))
                Text("Google Map", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              }
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.White.copy(alpha = 0.1f),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable { viewModel.navigateTo(ElvoraScreen.Settings) }
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(Icons.Default.Phone, contentDescription = "Customize Number and Location", tint = ElvoraGreen, modifier = Modifier.size(14.dp))
                Text(viewModel.activeRestaurantPhone, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              }
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = ElvoraPrimary.copy(alpha = 0.28f),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable { viewModel.navigateTo(ElvoraScreen.MultiDeviceShare) }
                .testTag("dashboard_share_link_chip")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(Icons.Default.Share, contentDescription = "Share Multi-Device Link", tint = Color.White, modifier = Modifier.size(14.dp))
                Text("Share Link", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }

            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color(0xFFF59E0B).copy(alpha = 0.35f),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable { viewModel.navigateTo(ElvoraScreen.QrMenuHub) }
                .testTag("dashboard_qr_menu_chip")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(Icons.Default.QrCode, contentDescription = "Digital QR Menu", tint = Color.White, modifier = Modifier.size(14.dp))
                Text("QR Menu", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
              }
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { viewModel.navigateTo(ElvoraScreen.CreateOrder) },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("New Order", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = { viewModel.navigateTo(ElvoraScreen.QuickBilling) },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.PointOfSale, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Quick Bill", color = Color.White, fontSize = 13.sp)
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = 0.09f),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { viewModel.navigateTo(ElvoraScreen.SoundSettings) }
              .testTag("dashboard_sound_banner")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Icon(
                  if (soundSettings.soundSystemEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                  contentDescription = null,
                  tint = if (soundSettings.soundSystemEnabled) ElvoraGreen else ElvoraYellow,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  if (soundSettings.soundSystemEnabled) {
                    "Table Alerts Active • Chimes & Notifications On"
                  } else {
                    "Notification Sounds Paused"
                  },
                  color = Color.White,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              TextButton(
                onClick = {
                  if (soundSettings.soundSystemEnabled) viewModel.navigateTo(ElvoraScreen.SoundSettings)
                  else viewModel.enableSoundSystem()
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp)
              ) {
                Text(
                  if (soundSettings.soundSystemEnabled) "Sound Settings →" else "Enable Sound",
                  color = if (soundSettings.soundSystemEnabled) ElvoraYellow else ElvoraGreen,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }
        }
      }
    }

    // Digital QR Menu & Table QR Ordering Banner
    item {
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth().clickable { viewModel.navigateTo(ElvoraScreen.QrMenuHub) }.testTag("dashboard_qr_banner")
      ) {
        Row(
          modifier = Modifier.padding(14.dp).fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.weight(1f)) {
            Box(
              modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(ElvoraPrimary.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.QrCode2, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(26.dp))
            }
            Column {
              Text("Digital QR Menu & Table QRs", fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Text("Contactless customer ordering & live order intake", style = MaterialTheme.typography.bodySmall, color = ElvoraGrayText)
            }
          }
          Button(
            onClick = { viewModel.navigateTo(ElvoraScreen.QrMenuHub) },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.testTag("dashboard_view_qrs_button")
          ) {
            Text("View QRs", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    // RestroX-style Support Card (We're here to help you 🖐️ - Binita Gurung +977 9802853066 - WhatsApp & Call)
    item {
      val supportPhone = "+9779802853066"
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1D4ED8)), // Professional Blue Header
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth().testTag("restrox_support_card")
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
          // Header section
          Column(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Default.SupportAgent, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
              Text("ELVORA SUPPORT", color = Color.White.copy(alpha = 0.9f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            }
            Text("We're here to help you 🖐️", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
          }

          // White inner card body
          Surface(
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              // Support Agent Profile & Phone
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Box(modifier = Modifier.size(52.dp)) {
                  Surface(
                    shape = CircleShape,
                    color = ElvoraPrimary.copy(alpha = 0.15f),
                    modifier = Modifier.fillMaxSize()
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(Icons.Default.Person, contentDescription = "Binita Gurung", tint = ElvoraPrimary, modifier = Modifier.size(28.dp))
                    }
                  }
                  // Online green dot
                  Surface(
                    shape = CircleShape,
                    color = Color(0xFF10B981),
                    modifier = Modifier.size(14.dp).align(Alignment.BottomEnd)
                  ) {
                    Box(modifier = Modifier.border(2.dp, MaterialTheme.colorScheme.surface, CircleShape))
                  }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text("Binita Gurung", fontWeight = FontWeight.Bold, fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                  Text("+977 9802853066", fontSize = 14.sp, color = ElvoraGrayText, fontWeight = FontWeight.Medium)
                }
              }

              // Action buttons row (WhatsApp Chat + Phone Call)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                // WhatsApp Button (Green)
                Button(
                  onClick = {
                    val url = "https://wa.me/9779802853066?text=Hello%20Binita,%20I%20need%20help%20with%20my%20ELVORA%20Cafe%20Management%20App."
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)), // WhatsApp Green
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.weight(1f).height(50.dp).testTag("whatsapp_support_button"),
                  contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                  Icon(Icons.Default.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                  Spacer(Modifier.width(8.dp))
                  Text("Chat on WhatsApp", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }

                // Phone Call Button (Outlined Square)
                OutlinedButton(
                  onClick = {
                    runCatching {
                      context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$supportPhone")))
                    }
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.size(50.dp).testTag("call_support_button"),
                  contentPadding = PaddingValues(0.dp)
                ) {
                  Icon(Icons.Default.Phone, contentDescription = "Call Support", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                }
              }
            }
          }
        }
      }
    }

    // ALVORAZ SaaS Subscription Status & Trial Countdown Banner
    item {
      val sub by viewModel.getSubscriptionForActiveRestaurant().collectAsStateWithLifecycle(initialValue = null)
      val now = System.currentTimeMillis()
      val expiryMillis = sub?.expiryDateMillis ?: (now + 15L * 24L * 60L * 60L * 1000L)
      val remainingDays = ((expiryMillis - now) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
      val isExpired = now > expiryMillis
      val isTrial = sub?.status?.contains("Trial", ignoreCase = true) != false
      val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
          containerColor = when {
            isExpired -> Color(0xFFEF4444).copy(alpha = 0.12f)
            remainingDays <= 3L -> ElvoraTerracotta.copy(alpha = 0.12f)
            remainingDays <= 7L -> ElvoraGold.copy(alpha = 0.12f)
            else -> ElvoraForest.copy(alpha = 0.08f)
          }
        ),
        border = BorderStroke(
          1.dp,
          when {
            isExpired -> Color(0xFFEF4444)
            remainingDays <= 3L -> ElvoraTerracotta
            remainingDays <= 7L -> ElvoraGold
            else -> ElvoraForest.copy(alpha = 0.3f)
          }
        ),
        modifier = Modifier
          .fillMaxWidth()
          .clickable { viewModel.navigateTo(ElvoraScreen.Subscription) }
          .testTag("dashboard_subscription_banner")
      ) {
        Row(
          modifier = Modifier.padding(14.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                  if (isExpired) Color(0xFFEF4444) else if (remainingDays <= 3L) ElvoraTerracotta else ElvoraGold
                ),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                if (isExpired) Icons.Default.Warning else Icons.Default.WorkspacePremium,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
              )
            }
            Column {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                  if (isExpired) "Subscription Expired"
                  else if (isTrial) "Free Trial: $remainingDays Days Remaining"
                  else "${sub?.planName ?: "Standard"}: $remainingDays Days Left",
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp,
                  color = if (isExpired) Color(0xFFEF4444) else ElvoraCharcoal
                )
                if (!isExpired && remainingDays in 1L..7L) {
                  Surface(shape = RoundedCornerShape(4.dp), color = if (remainingDays <= 3) Color(0xFFEF4444) else ElvoraGold) {
                    Text(
                      if (remainingDays == 1L) "Expires Tomorrow" else "Expiring Soon",
                      fontSize = 9.sp,
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                  }
                }
              }
              Text(
                if (isExpired) "Your data is preserved safely. Renew to continue full access."
                else "Valid until ${dateFormat.format(Date(expiryMillis))} • Tap to view plans & invoices",
                fontSize = 11.sp,
                color = ElvoraGrayText
              )
              payments.firstOrNull()?.let { latestPay ->
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Text("Latest Payment:", fontSize = 10.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
                  PaymentStatusBadge(status = latestPay.status)
                }
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isExpired) Color(0xFFEF4444) else ElvoraForest
          ) {
            Text(
              if (isExpired) "Renew" else "Upgrade",
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
          }
        }
      }
    }

    // Low Stock Alert Banner
    if (viewModel.showLowStockBanner && lowStockCount > 0) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth().clickable { viewModel.navigateTo(ElvoraScreen.LowStock) },
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraPrimary.copy(alpha = 0.12f))
        ) {
          Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = ElvoraPrimary)
            Column(modifier = Modifier.weight(1f)) {
              Text("Smart Low-Stock Alert ($lowStockCount items)", fontWeight = FontWeight.Bold, color = ElvoraPrimary, fontSize = 14.sp)
              Text("Tap here to review minimum stock levels & quick reorder.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ElvoraPrimary)
          }
        }
      }
    }

    // Financial KPIs
    if (viewModel.showFinancialKpis) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Financial Performance", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Finance) }) {
            Text("View P&L 🔒", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Reports) },
              title = "Today's Sales",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", todaysSales)}" else "$curr •••••",
              growth = "${validOrders.size} active/completed orders",
              icon = Icons.AutoMirrored.Filled.TrendingUp,
              iconColor = ElvoraGreen
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Reports) },
              title = "Avg Order Value",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", dailyAvgSales)}" else "$curr •••••",
              growth = "Live order average",
              icon = Icons.AutoMirrored.Filled.ShowChart,
              iconColor = ElvoraBlue
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Finance) },
              title = "Today's Purchases",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", todaysPurchases)}" else "$curr •••••",
              growth = "$purchaseCount purchase entries",
              icon = Icons.Default.ShoppingBag,
              iconColor = ElvoraYellow
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Finance) },
              title = "Net Income",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", todaysIncome)}" else "$curr •••••",
              growth = "After purchases & expenses",
              icon = Icons.Default.AccountBalanceWallet,
              iconColor = if (todaysIncome >= 0) ElvoraPurple else ElvoraPrimary
            )
          }
        }
      }
    }

    // Order KPIs
    if (viewModel.showOrderKpis) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Order & Kitchen KPIs", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Orders) }) {
            Text("All Orders", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            OrderKpiChip("Active Orders", activeOrders.toString(), ElvoraBlue, Icons.Default.Dining) {
              viewModel.navigateTo(ElvoraScreen.Orders)
            }
          }
          item {
            OrderKpiChip("Active KOTs", activeKots.toString(), ElvoraYellow, Icons.Default.Kitchen) {
              viewModel.navigateTo(ElvoraScreen.KDS)
            }
          }
          item {
            OrderKpiChip("Active Guests", activeGuests.toString(), ElvoraPurple, Icons.Default.Groups) {
              viewModel.navigateTo(ElvoraScreen.Tables)
            }
          }
          item {
            OrderKpiChip("Peak Hour", peakHourLabel, ElvoraPrimary, Icons.Default.Schedule) {
              viewModel.navigateTo(ElvoraScreen.Reports)
            }
          }
          item {
            OrderKpiChip("Ready", readyOrders.toString(), ElvoraGreen, Icons.Default.CheckCircle) {
              viewModel.navigateTo(ElvoraScreen.KDS)
            }
          }
          item {
            OrderKpiChip("Completed", completedOrders.toString(), ElvoraGreen, Icons.Default.DoneAll) {
              viewModel.navigateTo(ElvoraScreen.Orders)
            }
          }
        }
      }

      if (liveTableOrders.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Live Table Food Orders", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = MaterialTheme.colorScheme.onBackground)
              TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Orders) }) {
                Text("View All", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
              }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              items(liveTableOrders, key = { it.id }) { liveOrder ->
                val statusAccent = when (liveOrder.status) {
                  "Ready" -> ElvoraGreen
                  "KOT" -> ElvoraYellow
                  else -> ElvoraBlue
                }
                Card(
                  modifier = Modifier
                    .width(235.dp)
                    .clickable {
                      viewModel.navigateTo(ElvoraScreen.KDS)
                    },
                  shape = RoundedCornerShape(12.dp),
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                  Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                      Surface(shape = RoundedCornerShape(6.dp), color = ElvoraCharcoal) {
                        Text(
                          liveOrder.tableName,
                          color = Color.White,
                          fontSize = 11.sp,
                          fontWeight = FontWeight.Bold,
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                      }
                      Surface(shape = RoundedCornerShape(6.dp), color = statusAccent.copy(alpha = 0.14f)) {
                        Text(
                          liveOrder.status,
                          color = statusAccent,
                          fontSize = 10.sp,
                          fontWeight = FontWeight.Bold,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                      }
                    }
                    Text(
                      "${liveOrder.orderNumber} • ${liveOrder.customerName}",
                      fontSize = 12.sp,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    Text(
                      "Food: ${liveOrder.itemsSummary}",
                      fontSize = 11.sp,
                      color = ElvoraGrayText,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Order Dishes & Popular Menu Showcase
    if (viewModel.showOrderDishes) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Order Dishes & Popular Menu", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Menu) }) {
            Text("Full Menu", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        if (orderDishes.isEmpty()) {
          Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("No dishes in menu yet.", color = ElvoraGrayText)
              Button(onClick = { viewModel.loadMissingDemoData() }, colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)) {
                Text("Load Demo Menu", color = Color.White, fontSize = 12.sp)
              }
            }
          }
        } else {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(orderDishes, key = { it.id }) { dish ->
              val orderedQty = dishOrderCounts[dish.name.lowercase()] ?: 0
              Card(
                modifier = Modifier.width(172.dp).clickable { viewModel.preselectMenuItemForOrder(dish.id) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Box {
                    DishImage(
                      imageUrl = dish.imageUrl,
                      contentDescription = dish.name,
                      modifier = Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(10.dp)),
                      fallbackIconSize = 36.dp
                    )
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = if (orderedQty > 0) ElvoraPrimary else ElvoraCharcoal.copy(alpha = 0.85f),
                      modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                      Text(
                        if (orderedQty > 0) "$orderedQty ordered" else "${dish.expectedPrepMinutes}m",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }
                  Text(dish.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(dish.category, fontSize = 11.sp, color = ElvoraGrayText, maxLines = 1)
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("$curr ${String.format("%,.0f", dish.price)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraPrimary)
                    FilledTonalButton(
                      onClick = { viewModel.preselectMenuItemForOrder(dish.id) },
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                      modifier = Modifier.height(28.dp),
                      colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElvoraPrimary.copy(alpha = 0.14f))
                    ) {
                      Text("+ Order", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Inventory KPIs
    if (viewModel.showInventoryKpis) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Inventory & Stock KPIs", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Inventory) }) {
            Text("Manage Stock", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.LowStock) },
              title = "Low Stock Items",
              amount = "$lowStockCount items",
              growth = if (lowStockCount > 0) "Needs reorder" else "Optimal levels",
              icon = Icons.Default.Warning,
              iconColor = if (lowStockCount > 0) ElvoraPrimary else ElvoraGreen
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Inventory) },
              title = "Current Stock Value",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", totalStockValue)}" else "$curr •••••",
              growth = "${inventory.size} tracked items",
              icon = Icons.Default.Inventory2,
              iconColor = ElvoraBlue
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.WasteTracker) },
              title = "Logged Waste Cost",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", totalWasteCost)}" else "$curr •••••",
              growth = "${wasteRecords.size} waste entries",
              icon = Icons.Default.DeleteSweep,
              iconColor = ElvoraYellow
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Recipes) },
              title = "Active Recipes",
              amount = "${recipes.size} linked",
              growth = "Auto stock deduction",
              icon = Icons.Default.Receipt,
              iconColor = ElvoraGreen
            )
          }
        }
      }
    }

    // Standard Edition Modules
    if (viewModel.showQuickModules) {
      item {
        Text("ELVORA Standard Edition Modules", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Smart Low-Stock", icon = Icons.Default.Warning, color = ElvoraPrimary) {
              viewModel.navigateTo(ElvoraScreen.LowStock)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Shift Handover", icon = Icons.Default.LockClock, color = ElvoraGreen) {
              viewModel.navigateTo(ElvoraScreen.ShiftClosing)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val recipesLocked = !entitlements.isFeatureUnlocked(ElvoraFeature.RECIPE_COSTING_AUTO_DEDUCT)
            val wasteLocked = !entitlements.isFeatureUnlocked(ElvoraFeature.WASTE_EXPIRY_TRACKING)
            QuickLinkCard(
              modifier = Modifier.weight(1f),
              title = if (recipesLocked) "Recipes 🔒 (Locked)" else "Recipe Deductions",
              icon = if (recipesLocked) Icons.Default.Lock else Icons.Default.Receipt,
              color = if (recipesLocked) ElvoraGrayText else ElvoraBlue
            ) {
              viewModel.navigateTo(ElvoraScreen.Recipes)
            }
            QuickLinkCard(
              modifier = Modifier.weight(1f),
              title = if (wasteLocked) "Waste 🔒 (Locked)" else "Waste & Expiry",
              icon = if (wasteLocked) Icons.Default.Lock else Icons.Default.DeleteSweep,
              color = if (wasteLocked) ElvoraGrayText else ElvoraYellow
            ) {
              viewModel.navigateTo(ElvoraScreen.WasteTracker)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Kitchen & Delay KDS", icon = Icons.Default.Kitchen, color = ElvoraPurple) {
              viewModel.navigateTo(ElvoraScreen.KDS)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Table Management", icon = Icons.Default.TableRestaurant, color = ElvoraCharcoal) {
              viewModel.navigateTo(ElvoraScreen.Tables)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Menu Food List", icon = Icons.Default.RestaurantMenu, color = ElvoraPrimary) {
              viewModel.navigateTo(ElvoraScreen.Menu)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Digital QR Menu & QRs", icon = Icons.Default.QrCode, color = ElvoraPurple) {
              viewModel.navigateTo(ElvoraScreen.QrMenuHub)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val financeLocked = !entitlements.isFeatureUnlocked(ElvoraFeature.ADVANCED_FINANCE_PNL)
            QuickLinkCard(
              modifier = Modifier.weight(1f),
              title = if (financeLocked) "Finance P&L 🔒 (Locked)" else "Finance & P&L",
              icon = if (financeLocked) Icons.Default.Lock else Icons.Default.AttachMoney,
              color = if (financeLocked) ElvoraGrayText else ElvoraGreen
            ) {
              viewModel.navigateTo(ElvoraScreen.Finance)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Order Chimes & Sound", icon = Icons.Default.NotificationsActive, color = ElvoraPrimary) {
              viewModel.navigateTo(ElvoraScreen.SoundSettings)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Multi-Device Share", icon = Icons.Default.Devices, color = ElvoraGreen) {
              viewModel.navigateTo(ElvoraScreen.MultiDeviceShare)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Settings & Config", icon = Icons.Default.Settings, color = ElvoraCharcoal) {
              viewModel.navigateTo(ElvoraScreen.Settings)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Staff & Payroll", icon = Icons.Default.Badge, color = ElvoraBlue) {
              viewModel.navigateTo(ElvoraScreen.Staff)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val reportsLocked = !entitlements.isFeatureUnlocked(ElvoraFeature.ADVANCED_ANALYTICS_REPORTS)
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Customers", icon = Icons.Default.People, color = ElvoraBlue) {
              viewModel.navigateTo(ElvoraScreen.Customers)
            }
            QuickLinkCard(
              modifier = Modifier.weight(1f),
              title = if (reportsLocked) "Reports 🔒 (Locked)" else "Reports & Analytics",
              icon = if (reportsLocked) Icons.Default.Lock else Icons.Default.BarChart,
              color = if (reportsLocked) ElvoraGrayText else ElvoraGreen
            ) {
              viewModel.navigateTo(ElvoraScreen.Reports)
            }
          }
        }
      }
    }
  }

  if (showEditLayoutDialog) {
    AlertDialog(
      onDismissRequest = { showEditLayoutDialog = false },
      title = { Text("Customize Home Dashboard", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          LayoutToggleRow("Low-Stock Alert Banner", viewModel.showLowStockBanner) { viewModel.showLowStockBanner = it }
          LayoutToggleRow("Financial KPIs", viewModel.showFinancialKpis) { viewModel.showFinancialKpis = it }
          LayoutToggleRow("Order & Kitchen KPIs", viewModel.showOrderKpis) { viewModel.showOrderKpis = it }
          LayoutToggleRow("Order Dishes & Popular Menu", viewModel.showOrderDishes) { viewModel.showOrderDishes = it }
          LayoutToggleRow("Inventory & Stock KPIs", viewModel.showInventoryKpis) { viewModel.showInventoryKpis = it }
          LayoutToggleRow("Standard Module Shortcuts", viewModel.showQuickModules) { viewModel.showQuickModules = it }
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          OutlinedButton(
            onClick = {
              viewModel.loadMissingDemoData()
              showEditLayoutDialog = false
            },
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Load All Demo Data", color = ElvoraPrimary, fontWeight = FontWeight.Bold)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showEditLayoutDialog = false
            viewModel.showMessage("Dashboard layout updated.")
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) { Text("Done", color = Color.White) }
      }
    )
  }
}

@Composable
private fun LayoutToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
fun FinancialKpiCard(
  modifier: Modifier = Modifier,
  title: String,
  amount: String,
  growth: String,
  icon: ImageVector,
  iconColor: Color
) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(title, fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.Medium)
        Box(
          modifier =
            Modifier.size(34.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(iconColor.copy(alpha = 0.15f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(icon, contentDescription = title, tint = iconColor, modifier = Modifier.size(18.dp))
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(amount, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
      Spacer(modifier = Modifier.height(4.dp))
      Text(growth, fontSize = 11.sp, color = iconColor, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
fun OrderKpiChip(
  title: String,
  count: String,
  color: Color,
  icon: ImageVector,
  onClick: () -> Unit = {}
) {
  Card(
    modifier = Modifier.clickable { onClick() },
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier.size(32.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(18.dp))
      }
      Column {
        Text(count, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(title, fontSize = 11.sp, color = ElvoraGrayText)
      }
    }
  }
}

@Composable
fun QuickLinkCard(
  modifier: Modifier = Modifier,
  title: String,
  icon: ImageVector,
  color: Color,
  onClick: () -> Unit
) {
  Card(
    modifier = modifier.clickable { onClick() },
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Row(
      modifier = Modifier.padding(14.dp).fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(20.dp))
      }
      Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
    }
  }
}
