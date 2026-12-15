package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PaymentAuditLogEntity
import com.example.data.RestaurantTenantEntity
import com.example.data.SubscriptionPaymentEntity
import com.example.payment.PaymentStatuses
import com.example.payment.SubscriptionPlanCatalog
import com.example.ui.components.PaymentEvidenceViewerDialog
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminScreen(
  viewModel: ElvoraViewModel,
  onBackToDashboard: () -> Unit
) {
  val restaurants by viewModel.allRestaurants.collectAsStateWithLifecycle(initialValue = emptyList())
  val users by viewModel.allUsers.collectAsStateWithLifecycle(initialValue = emptyList())
  val subscriptions by viewModel.allSubscriptions.collectAsStateWithLifecycle(initialValue = emptyList())
  val payments by viewModel.allSubscriptionPayments.collectAsStateWithLifecycle(initialValue = emptyList())
  val plans by viewModel.allPlans.collectAsStateWithLifecycle(initialValue = emptyList())
  val auditLogs by viewModel.allPaymentAuditLogs.collectAsStateWithLifecycle(initialValue = emptyList())

  var selectedTab by remember { mutableIntStateOf(0) }
  var searchQuery by remember { mutableStateOf("") }
  var paymentFilterStatus by remember { mutableStateOf("All") }
  var paymentSearchQuery by remember { mutableStateOf("") }
  var showBankConfigPanel by remember { mutableStateOf(false) }
  var showAuditHistoryDialog by remember { mutableStateOf(false) }
  var showWebhookTestDialog by remember { mutableStateOf(false) }

  // Dialog states
  var trialExtensionRestaurantId by remember { mutableStateOf<Long?>(null) }
  var selectedRestaurantForStatusChange by remember { mutableStateOf<RestaurantTenantEntity?>(null) }
  var selectedPaymentForProof by remember { mutableStateOf<SubscriptionPaymentEntity?>(null) }
  var selectedPaymentForDetails by remember { mutableStateOf<SubscriptionPaymentEntity?>(null) }
  var selectedPaymentToReject by remember { mutableStateOf<SubscriptionPaymentEntity?>(null) }
  var selectedPaymentForNewScreenshot by remember { mutableStateOf<SubscriptionPaymentEntity?>(null) }
  var rejectReason by remember { mutableStateOf("") }
  var screenshotRequestNote by remember { mutableStateOf("") }

  val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
  val dateTimeFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
  val now = System.currentTimeMillis()

  val activeSubs = subscriptions.count { it.status.startsWith("Active", ignoreCase = true) }
  val activeTrials = subscriptions.count { it.status.contains("Trial", ignoreCase = true) }
  val pendingPayments = payments.filter { PaymentStatuses.isPendingAction(it.status) }
  val verifiedRevenueNpr = payments.filter { PaymentStatuses.isApproved(it.status) }.sumOf { it.amountNpr }
  val bankConfig = remember { viewModel.getBankConfigStatus() }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("ELVORA Super Admin Panel", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("SaaS Subscription & Payment Verification", fontSize = 11.sp, color = ElvoraGold)
          }
        },
        navigationIcon = {
          IconButton(onClick = onBackToDashboard) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(
          containerColor = MaterialTheme.colorScheme.surface,
          titleContentColor = MaterialTheme.colorScheme.onSurface
        )
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .padding(padding)
        .fillMaxSize()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // 1. Executive Control Banner
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraForest),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
          Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("ELVORA Executive Control Center", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  "Machhapuchchhre Bank QR Verification & Subscription Security",
                  color = ElvoraGold,
                  fontSize = 12.sp
                )
              }
              Surface(
                shape = CircleShape,
                color = ElvoraGold.copy(alpha = 0.2f),
                modifier = Modifier.size(42.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Default.VerifiedUser, contentDescription = "Verified Control", tint = ElvoraGold)
                }
              }
            }
          }
        }
      }

      // 2. High Level KPI Metric Grid
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          AdminMetricCard(
            modifier = Modifier.weight(1f),
            title = "Restaurants",
            value = "${restaurants.size}",
            color = ElvoraForest,
            subtitle = "${users.size} Users"
          )
          AdminMetricCard(
            modifier = Modifier.weight(1f),
            title = "Active Subs",
            value = "$activeSubs",
            color = ElvoraGreen,
            subtitle = "$activeTrials Trials"
          )
        }
      }

      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          AdminMetricCard(
            modifier = Modifier.weight(1f),
            title = "Pending Verifications",
            value = "${pendingPayments.size}",
            color = if (pendingPayments.isNotEmpty()) Color(0xFFEF4444) else ElvoraSage,
            subtitle = if (bankConfig.isBankApiConfigured) "Bank API + Manual" else "Admin Manual Queue"
          )
          AdminMetricCard(
            modifier = Modifier.weight(1f),
            title = "Verified Revenue",
            value = "NPR %,.0f".format(verifiedRevenueNpr),
            color = ElvoraGold,
            subtitle = "${auditLogs.size} Audit Events"
          )
        }
      }

      // 3. Navigation Tabs
      item {
        TabRow(
          selectedTabIndex = selectedTab,
          containerColor = MaterialTheme.colorScheme.surface,
          contentColor = ElvoraForest
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Tenants & Subs", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            modifier = Modifier.testTag("admin_payments_tab"),
            text = {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Payments", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                if (pendingPayments.isNotEmpty()) {
                  Surface(
                    shape = CircleShape,
                    color = Color(0xFFEF4444),
                    modifier = Modifier.size(16.dp)
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text("${pendingPayments.size}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                  }
                }
              }
            }
          )
          Tab(
            selected = selectedTab == 2,
            onClick = { selectedTab = 2 },
            text = { Text("SaaS Plans", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
          )
        }
      }

      // 4. Tab Contents
      if (selectedTab == 0) {
        // Tab 0: Tenants & Subscriptions
        item {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search restaurant name, city, plan...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElvoraForest) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
          )
        }

        val filteredRestaurants = restaurants.filter {
          if (searchQuery.isBlank()) true
          else it.restaurantName.contains(searchQuery, ignoreCase = true) ||
            it.city.contains(searchQuery, ignoreCase = true) ||
            it.subscriptionPlan.contains(searchQuery, ignoreCase = true)
        }

        items(filteredRestaurants) { rest ->
          val sub = subscriptions.firstOrNull { it.restaurantId == rest.id }
          val expiryMillis = sub?.expiryDateMillis ?: (now + 15L * 24L * 60L * 60L * 1000L)
          val daysLeft = ((expiryMillis - now) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
          val isExpired = now > expiryMillis

          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(rest.restaurantName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                  Text("${rest.city} • ${rest.phone}", fontSize = 12.sp, color = ElvoraGrayText)
                }
                Surface(
                  shape = RoundedCornerShape(8.dp),
                  color = when {
                    isExpired -> Color(0xFFEF4444).copy(alpha = 0.15f)
                    sub?.status?.contains("Trial", ignoreCase = true) == true -> ElvoraGold.copy(alpha = 0.15f)
                    else -> ElvoraGreen.copy(alpha = 0.15f)
                  }
                ) {
                  Text(
                    text = if (isExpired) "Expired" else sub?.status ?: rest.subscriptionStatus,
                    color = when {
                      isExpired -> Color(0xFFEF4444)
                      sub?.status?.contains("Trial", ignoreCase = true) == true -> ElvoraGold
                      else -> ElvoraGreen
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                  )
                }
              }

              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Plan: ${sub?.planName ?: rest.subscriptionPlan}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                  if (isExpired) "Expired on ${dateFormat.format(Date(expiryMillis))}"
                  else "$daysLeft days remaining (${dateFormat.format(Date(expiryMillis))})",
                  fontSize = 12.sp,
                  color = if (isExpired) Color(0xFFEF4444) else if (daysLeft <= 3) ElvoraTerracotta else ElvoraSage
                )
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                  onClick = { trialExtensionRestaurantId = rest.id },
                  modifier = Modifier.weight(1f),
                  shape = RoundedCornerShape(8.dp),
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                  Icon(Icons.Default.AddAlarm, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElvoraForest)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Extend Trial", fontSize = 11.sp, color = ElvoraForest)
                }

                OutlinedButton(
                  onClick = { selectedRestaurantForStatusChange = rest },
                  modifier = Modifier.weight(1f),
                  shape = RoundedCornerShape(8.dp),
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                  Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = ElvoraForest)
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Edit Status", fontSize = 11.sp, color = ElvoraForest)
                }

                Button(
                  onClick = { viewModel.toggleRestaurantStatus(rest) },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = if (rest.subscriptionStatus == "Active") Color(0xFFDC2626) else ElvoraGreen
                  ),
                  shape = RoundedCornerShape(8.dp),
                  contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                  Text(if (rest.subscriptionStatus == "Active") "Suspend" else "Activate", fontSize = 11.sp, color = Color.White)
                }
              }
            }
          }
        }
      } else if (selectedTab == 1) {
        // Tab 1: Admin Payment Management & Verification Dashboard
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedButton(
              onClick = { showBankConfigPanel = !showBankConfigPanel },
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(if (showBankConfigPanel) "Hide Bank Config" else "Bank API Config", fontSize = 11.sp)
            }
            OutlinedButton(
              onClick = { showAuditHistoryDialog = true },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.weight(1f).testTag("admin_audit_history_button")
            ) {
              Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(15.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Audit & History (${auditLogs.size})", fontSize = 11.sp)
            }
          }
        }

        if (showBankConfigPanel) {
          item {
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, ElvoraForest.copy(alpha = 0.2f))
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text("Machhapuchchhre Bank API & Webhook Secrets", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraForest)
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (bankConfig.isBankApiConfigured) ElvoraGreen.copy(alpha = 0.15f) else ElvoraGold.copy(alpha = 0.18f)
                  ) {
                    Text(
                      if (bankConfig.isBankApiConfigured) "API Ready" else "Manual Fallback Active",
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (bankConfig.isBankApiConfigured) ElvoraGreen else Color(0xFF9A6700),
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                  }
                }
                Text(
                  "Configure these credentials in AI Studio Secrets (.env) to enable live server-side verification, signed webhooks, and confirmation emails:",
                  fontSize = 11.sp,
                  color = ElvoraGrayText
                )
                bankConfig.statusItems().forEach { (key, configured) ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(key, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    Text(
                      if (configured) "Configured" else "Not Set",
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = if (configured) ElvoraGreen else ElvoraTerracotta
                    )
                  }
                }
                OutlinedButton(
                  onClick = { showWebhookTestDialog = true },
                  modifier = Modifier.fillMaxWidth(),
                  shape = RoundedCornerShape(8.dp)
                ) {
                  Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(15.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text("Validate Signed Bank Webhook", fontSize = 12.sp)
                }
              }
            }
          }
        }

        // Search & Filter chips
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
              value = paymentSearchQuery,
              onValueChange = { paymentSearchQuery = it },
              placeholder = { Text("Search customer, email, TX ID, restaurant...") },
              leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = ElvoraForest) },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth()
            )
            val statusChips = listOf("All") + PaymentStatuses.allStatuses
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              statusChips.forEach { st ->
                FilterChip(
                  selected = paymentFilterStatus == st,
                  onClick = { paymentFilterStatus = st },
                  label = { Text(st, fontSize = 11.sp) }
                )
              }
            }
          }
        }

        val filteredPayments = payments.filter { p ->
          val normStatus = PaymentStatuses.normalize(p.status)
          val matchesStatus = paymentFilterStatus == "All" || normStatus == paymentFilterStatus
          val q = paymentSearchQuery.trim()
          val matchesQuery = q.isBlank() ||
            p.customerName.contains(q, ignoreCase = true) ||
            p.customerEmail.contains(q, ignoreCase = true) ||
            p.restaurantName.contains(q, ignoreCase = true) ||
            p.transactionReference.contains(q, ignoreCase = true) ||
            p.planName.contains(q, ignoreCase = true)
          matchesStatus && matchesQuery
        }

        if (filteredPayments.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
              Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                Text("No payment records match the current filter.", color = ElvoraGrayText, fontSize = 14.sp)
              }
            }
          }
        } else {
          items(filteredPayments, key = { it.id }) { payment ->
            val normStatus = PaymentStatuses.normalize(payment.status)
            val canActOnPayment = !PaymentStatuses.isApproved(payment.status) &&
              normStatus != PaymentStatuses.DUPLICATE_TRANSACTION

            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
              modifier = Modifier.testTag("admin_payment_card_${payment.id}")
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.Top
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      payment.customerName.ifBlank { payment.restaurantName },
                      fontWeight = FontWeight.Bold,
                      fontSize = 15.sp
                    )
                    Text(
                      payment.customerEmail.ifBlank { "Restaurant: ${payment.restaurantName}" },
                      fontSize = 11.sp,
                      color = ElvoraGrayText
                    )
                    Text(
                      "Plan: ${payment.planName} (${payment.billingDurationMonths} Months) • ${payment.restaurantName}",
                      fontSize = 12.sp,
                      color = ElvoraForest,
                      fontWeight = FontWeight.SemiBold
                    )
                  }
                  PaymentStatusBadge(payment.status)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("Amount: NPR %,.0f".format(payment.amountNpr), fontWeight = FontWeight.Bold, color = ElvoraGold, fontSize = 14.sp)
                  Text(payment.paymentMethod, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ElvoraCharcoal)
                }

                Text("Transaction ID: ${payment.transactionReference}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraCharcoal)
                Text(
                  "Paid: ${dateTimeFormat.format(Date(payment.paymentDateTimeMillis))} • Submitted: ${dateTimeFormat.format(Date(payment.submittedAtMillis))}",
                  fontSize = 11.sp,
                  color = ElvoraGrayText
                )

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = if (payment.proofFileName.isNotBlank()) "Proof: ${payment.proofFileName}" else "Proof: Not attached",
                    fontSize = 11.sp,
                    color = if (payment.proofImageUrl.isNotBlank()) ElvoraForest else ElvoraTerracotta,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when {
                      payment.fraudRiskScore >= 50 -> Color(0xFFEF4444).copy(alpha = 0.14f)
                      payment.fraudRiskScore >= 20 -> ElvoraGold.copy(alpha = 0.16f)
                      else -> ElvoraGreen.copy(alpha = 0.14f)
                    }
                  ) {
                    Text(
                      "Risk ${payment.fraudRiskScore}/100",
                      fontSize = 10.sp,
                      fontWeight = FontWeight.Bold,
                      color = when {
                        payment.fraudRiskScore >= 50 -> Color(0xFFDC2626)
                        payment.fraudRiskScore >= 20 -> Color(0xFF9A6700)
                        else -> ElvoraGreen
                      },
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                  }
                }

                if (payment.fraudFlags.isNotBlank()) {
                  Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFEF4444).copy(alpha = 0.08f),
                    modifier = Modifier.fillMaxWidth()
                  ) {
                    Text(
                      "Fraud Checks: ${payment.fraudFlags}",
                      fontSize = 11.sp,
                      color = Color(0xFFB91C1C),
                      modifier = Modifier.padding(8.dp)
                    )
                  }
                }

                if (payment.adminNotes.isNotBlank()) {
                  Text("Verification Note: ${payment.adminNotes}", fontSize = 11.sp, color = ElvoraGrayText)
                }

                // Secondary row: View Screenshot, Details, Bank Re-check
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  OutlinedButton(
                    onClick = { selectedPaymentForProof = payment },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                  ) {
                    Icon(Icons.Default.Image, contentDescription = "View Screenshot", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("View Proof", fontSize = 11.sp, maxLines = 1)
                  }

                  OutlinedButton(
                    onClick = { selectedPaymentForDetails = payment },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                  ) {
                    Icon(Icons.Default.Info, contentDescription = "View Details", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Details", fontSize = 11.sp, maxLines = 1)
                  }

                  OutlinedButton(
                    onClick = { viewModel.retryBankApiVerification(payment) },
                    enabled = !PaymentStatuses.isApproved(payment.status),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                  ) {
                    Icon(Icons.Default.Sync, contentDescription = "Re-check Bank API", modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Bank Check", fontSize = 11.sp, maxLines = 1)
                  }
                }

                // Primary Admin Verification Decision Controls
                if (canActOnPayment) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Button(
                      onClick = { viewModel.approveSubscriptionPayment(payment) },
                      colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
                      shape = RoundedCornerShape(8.dp),
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                      modifier = Modifier.weight(1f).testTag("admin_verify_payment_button_${payment.id}")
                    ) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Verify Payment", fontSize = 11.sp)
                    }

                    OutlinedButton(
                      onClick = {
                        screenshotRequestNote = ""
                        selectedPaymentForNewScreenshot = payment
                      },
                      shape = RoundedCornerShape(8.dp),
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                      modifier = Modifier.weight(0.9f)
                    ) {
                      Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("New Proof", fontSize = 11.sp)
                    }

                    OutlinedButton(
                      onClick = {
                        rejectReason = ""
                        selectedPaymentToReject = payment
                      },
                      shape = RoundedCornerShape(8.dp),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                      contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                      modifier = Modifier.weight(0.75f).testTag("admin_reject_payment_button_${payment.id}")
                    ) {
                      Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(14.dp))
                      Spacer(modifier = Modifier.width(4.dp))
                      Text("Reject", fontSize = 11.sp)
                    }
                  }
                }
              }
            }
          }
        }
      } else {
        // Tab 2: SaaS Plans Configuration (includes 15-Day Free Trial, Standard, Standard 12M, Advanced)
        item {
          Text("Official ELVORA SaaS Plans & Feature Matrix", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        items(plans) { plan ->
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              val isAdv = plan.planName.contains("Advanced", ignoreCase = true)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (isAdv) Text("🔒", fontSize = 14.sp)
                  Text(plan.planName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = if (isAdv) Color.DarkGray else ElvoraForest)
                  if (isAdv) {
                    Surface(shape = RoundedCornerShape(4.dp), color = Color.Gray.copy(alpha = 0.2f)) {
                      Text("COMING SOON", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                  }
                }
                Text("NPR %,.0f / ${plan.billingDurationMonths} Mo".format(plan.priceNpr), fontWeight = FontWeight.Bold, color = if (isAdv) Color.Gray else ElvoraGold, fontSize = 15.sp)
              }
              Text(if (isAdv) "Planned upcoming enterprise suite • Currently locked." else plan.description, fontSize = 12.sp, color = ElvoraGrayText)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
              Text(if (isAdv) "Included Features (Locked):" else "Included Features:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
              plan.featuresList.split(",").forEach { feat ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (isAdv) {
                    Text("🔒", fontSize = 12.sp)
                    Text(feat.trim(), fontSize = 12.sp, color = Color.Gray)
                  } else {
                    Icon(Icons.Default.Check, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(14.dp))
                    Text(feat.trim(), fontSize = 12.sp)
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Dialog: View Payment Screenshot / PDF
  if (selectedPaymentForProof != null) {
    PaymentEvidenceViewerDialog(
      payment = selectedPaymentForProof!!,
      onDismiss = { selectedPaymentForProof = null }
    )
  }

  // Dialog: View Full Transaction Details & Per-Payment Audit Log
  if (selectedPaymentForDetails != null) {
    val p = selectedPaymentForDetails!!
    val paymentLogs = auditLogs.filter { it.paymentId == p.id || it.transactionReference == p.transactionReference }
    AlertDialog(
      onDismissRequest = { selectedPaymentForDetails = null },
      title = { Text("Transaction Details #${p.id}", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          PaymentStatusBadge(p.status)
          DetailLine("Customer", p.customerName.ifBlank { p.restaurantName })
          DetailLine("Email", p.customerEmail.ifBlank { "—" })
          DetailLine("Restaurant", p.restaurantName)
          DetailLine("Plan", "${p.planName} (${p.billingDurationMonths} Months)")
          DetailLine("Submitted Amount", "NPR %,.2f".format(p.amountNpr))
          DetailLine("Verified Amount", if (p.verifiedAmountNpr > 0.0) "NPR %,.2f".format(p.verifiedAmountNpr) else "Pending")
          DetailLine("Transaction ID", p.transactionReference)
          DetailLine("Bank Reference", p.bankVerificationRef.ifBlank { "Pending" })
          DetailLine("Bank Status", p.bankTransactionStatus.ifBlank { "Awaiting Check" })
          DetailLine("Receiving Account", p.receivingAccount.ifBlank { "Merchant Default" })
          DetailLine("Verification Source", p.verificationSource)
          DetailLine("Webhook Verified", if (p.webhookVerified) "Yes (HMAC-SHA256)" else "No")
          DetailLine("Email Confirmation", p.emailConfirmationStatus.ifBlank { "Not dispatched yet" })
          DetailLine("Proof File", p.proofFileName.ifBlank { "None" })
          if (p.proofFileHashSha256.isNotBlank()) {
            DetailLine("Proof SHA-256", p.proofFileHashSha256.take(32) + "...")
          }
          DetailLine("Fraud Risk Score", "${p.fraudRiskScore}/100")
          if (p.fraudFlags.isNotBlank()) {
            DetailLine("Fraud Flags", p.fraudFlags)
          }

          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          Text("Audit Log (${paymentLogs.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraForest)
          if (paymentLogs.isEmpty()) {
            Text("No audit entries recorded yet.", fontSize = 11.sp, color = ElvoraGrayText)
          } else {
            paymentLogs.forEach { log ->
              AuditLogRow(log = log, dateTimeFormat = dateTimeFormat)
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = { selectedPaymentForDetails = null }, colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)) {
          Text("Close")
        }
      }
    )
  }

  // Dialog: Global Payment History & Audit Log
  if (showAuditHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showAuditHistoryDialog = false },
      title = { Text("Payment Audit Log & History", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (auditLogs.isEmpty()) {
            Text("No verification actions recorded yet.", fontSize = 12.sp, color = ElvoraGrayText)
          } else {
            auditLogs.take(40).forEach { log ->
              AuditLogRow(log = log, dateTimeFormat = dateTimeFormat)
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = { showAuditHistoryDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)) {
          Text("Done")
        }
      }
    )
  }

  // Dialog: Signed Webhook Verification Test
  if (showWebhookTestDialog) {
    var payloadJson by remember { mutableStateOf("") }
    var signatureHex by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showWebhookTestDialog = false },
      title = { Text("Validate Signed Bank Webhook", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Paste the raw webhook JSON body and X-Signature HMAC-SHA256 hex digest:",
            fontSize = 11.sp,
            color = ElvoraGrayText
          )
          OutlinedTextField(
            value = payloadJson,
            onValueChange = { payloadJson = it },
            label = { Text("Webhook JSON Payload") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = signatureHex,
            onValueChange = { signatureHex = it },
            label = { Text("HMAC-SHA256 Signature (Hex)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.processPaymentWebhook(payloadJson, signatureHex)
            showWebhookTestDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text("Verify Webhook")
        }
      },
      dismissButton = {
        TextButton(onClick = { showWebhookTestDialog = false }) { Text("Cancel") }
      }
    )
  }

  // Dialog: Request New Screenshot
  if (selectedPaymentForNewScreenshot != null) {
    val p = selectedPaymentForNewScreenshot!!
    AlertDialog(
      onDismissRequest = { selectedPaymentForNewScreenshot = null },
      title = { Text("Request New Payment Proof", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Ask ${p.customerName.ifBlank { p.restaurantName }} to upload a clearer receipt for ${p.transactionReference}.")
          OutlinedTextField(
            value = screenshotRequestNote,
            onValueChange = { screenshotRequestNote = it },
            label = { Text("Instructions for Customer") },
            placeholder = { Text("e.g. Transaction ID is blurry, please upload clear receipt or bank PDF.") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.requestNewPaymentScreenshot(p, screenshotRequestNote)
            selectedPaymentForNewScreenshot = null
            screenshotRequestNote = ""
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text("Send Request")
        }
      },
      dismissButton = {
        TextButton(onClick = { selectedPaymentForNewScreenshot = null }) { Text("Cancel") }
      }
    )
  }

  // Dialog: Trial Extension
  if (trialExtensionRestaurantId != null) {
    val restId = trialExtensionRestaurantId!!
    val rest = restaurants.firstOrNull { it.id == restId }
    AlertDialog(
      onDismissRequest = { trialExtensionRestaurantId = null },
      title = { Text("Extend Promotional Trial", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Add promotional free trial days for '${rest?.restaurantName ?: "Restaurant"}'.")
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                viewModel.extendTrial(restId, 7)
                trialExtensionRestaurantId = null
              },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
            ) { Text("+7 Days") }
            Button(
              onClick = {
                viewModel.extendTrial(restId, 15)
                trialExtensionRestaurantId = null
              },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
            ) { Text("+15 Days") }
            Button(
              onClick = {
                viewModel.extendTrial(restId, 30)
                trialExtensionRestaurantId = null
              },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
            ) { Text("+30 Days") }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { trialExtensionRestaurantId = null }) { Text("Cancel") }
      }
    )
  }

  // Dialog: Status Change
  if (selectedRestaurantForStatusChange != null) {
    val rest = selectedRestaurantForStatusChange!!
    var newPlan by remember { mutableStateOf(rest.subscriptionPlan) }
    var newStatus by remember { mutableStateOf(rest.subscriptionStatus) }

    AlertDialog(
      onDismissRequest = { selectedRestaurantForStatusChange = null },
      title = { Text("Update Subscription for ${rest.restaurantName}", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Select Plan Tier:")
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf(
              SubscriptionPlanCatalog.PLAN_STANDARD_6M,
              SubscriptionPlanCatalog.PLAN_STANDARD_12M,
              SubscriptionPlanCatalog.PLAN_ADVANCED
            ).forEach { planOption ->
              FilterChip(
                selected = newPlan == planOption,
                onClick = { newPlan = planOption },
                label = { Text(planOption, fontSize = 11.sp) }
              )
            }
          }

          Text("Select Status:")
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            val activeLabel = if (newPlan == SubscriptionPlanCatalog.PLAN_ADVANCED) "Active – Advanced" else "Active – Standard"
            listOf(activeLabel, "Free Trial", "Pending Verification", "Expired", "Suspended").forEach { st ->
              FilterChip(
                selected = newStatus == st || (st.startsWith("Active") && newStatus.startsWith("Active")),
                onClick = { newStatus = st },
                label = { Text(st, fontSize = 11.sp) }
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.setRestaurantSubscriptionStatus(rest.id, newStatus, newPlan)
            selectedRestaurantForStatusChange = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) { Text("Save Changes") }
      },
      dismissButton = {
        TextButton(onClick = { selectedRestaurantForStatusChange = null }) { Text("Cancel") }
      }
    )
  }

  // Dialog: Reject Payment
  if (selectedPaymentToReject != null) {
    val p = selectedPaymentToReject!!
    AlertDialog(
      onDismissRequest = { selectedPaymentToReject = null },
      title = { Text("Reject Payment Verification", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Rejecting payment #${p.id} for ${p.customerName.ifBlank { p.restaurantName }} (NPR %,.0f)".format(p.amountNpr))
          OutlinedTextField(
            value = rejectReason,
            onValueChange = { rejectReason = it },
            label = { Text("Reason for Rejection") },
            placeholder = { Text("e.g. Transaction ID not found in Machhapuchchhre Bank records") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.rejectSubscriptionPayment(p, rejectReason.ifBlank { "Transaction verification failed" })
            selectedPaymentToReject = null
            rejectReason = ""
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
        ) { Text("Confirm Reject") }
      },
      dismissButton = {
        TextButton(onClick = { selectedPaymentToReject = null }) { Text("Cancel") }
      }
    )
  }
}

@Composable
private fun DetailLine(label: String, value: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    Text(label, fontSize = 11.sp, color = ElvoraGrayText, modifier = Modifier.weight(0.42f))
    Text(value, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ElvoraCharcoal, modifier = Modifier.weight(0.58f))
  }
}

@Composable
private fun AuditLogRow(log: PaymentAuditLogEntity, dateTimeFormat: SimpleDateFormat) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(log.action, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElvoraForest)
        Text(dateTimeFormat.format(Date(log.timestamp)), fontSize = 10.sp, color = ElvoraGrayText)
      }
      Text("${log.previousStatus} -> ${log.newStatus} (${log.actorName})", fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
      if (log.details.isNotBlank()) {
        Text(log.details, fontSize = 10.sp, color = ElvoraCharcoal)
      }
    }
  }
}

@Composable
fun AdminMetricCard(modifier: Modifier = Modifier, title: String, value: String, color: Color, subtitle: String) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Text(title, fontSize = 11.sp, color = ElvoraGrayText)
      Spacer(modifier = Modifier.height(4.dp))
      Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
      Spacer(modifier = Modifier.height(2.dp))
      Text(subtitle, fontSize = 10.sp, color = ElvoraForest)
    }
  }
}
