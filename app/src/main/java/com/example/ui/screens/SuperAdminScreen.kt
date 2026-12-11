package com.example.ui.screens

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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.RestaurantSubscriptionEntity
import com.example.data.SubscriptionPaymentEntity
import com.example.data.SubscriptionPlanEntity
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

  var selectedTab by remember { mutableIntStateOf(0) }
  var searchQuery by remember { mutableStateOf("") }

  // Dialog states
  var trialExtensionRestaurantId by remember { mutableStateOf<Long?>(null) }
  var selectedRestaurantForStatusChange by remember { mutableStateOf<com.example.data.RestaurantTenantEntity?>(null) }
  var selectedPaymentToReject by remember { mutableStateOf<SubscriptionPaymentEntity?>(null) }
  var rejectReason by remember { mutableStateOf("") }

  val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
  val now = System.currentTimeMillis()

  val activeSubs = subscriptions.count { it.status.startsWith("Active", ignoreCase = true) }
  val activeTrials = subscriptions.count { it.status.contains("Trial", ignoreCase = true) }
  val expiredSubs = subscriptions.count { it.status.contains("Expired", ignoreCase = true) || it.expiryDateMillis < now }
  val pendingPayments = payments.filter { it.status == "Pending" }

  val estAnnualRevenueNpr = payments.filter { it.status == "Approved" }.sumOf { it.amountNpr }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("ALVORAZ Super Admin Panel", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("SaaS Subscription & Multi-Tenant Control", fontSize = 11.sp, color = ElvoraGold)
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
              Column {
                Text("ALVORAZ Executive Control Center", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Live Subscription Health & Nepal Payment Verifications", color = ElvoraGold, fontSize = 12.sp)
              }
              Surface(
                shape = CircleShape,
                color = ElvoraGold.copy(alpha = 0.2f),
                modifier = Modifier.size(42.dp)
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = ElvoraGold)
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
            subtitle = "eSewa / Khalti / Fonepay"
          )
          AdminMetricCard(
            modifier = Modifier.weight(1f),
            title = "Total Processed",
            value = "NPR %,.0f".format(estAnnualRevenueNpr),
            color = ElvoraGold,
            subtitle = "Verified Revenue"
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

              // Admin Action Buttons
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
        // Tab 1: Payment Verification Queue
        if (payments.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(12.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
              Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                Text("No payment submissions recorded yet.", color = ElvoraGrayText, fontSize = 14.sp)
              }
            }
          }
        } else {
          item {
            Text(
              "Manual Payment Verifications (Nepal Gateway & Wire)",
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
              color = ElvoraForest
            )
          }

          items(payments) { payment ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
              Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column {
                    Text(payment.restaurantName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Plan: ${payment.planName} (${payment.billingDurationMonths} Months)", fontSize = 12.sp, color = ElvoraForest)
                  }
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when (payment.status) {
                      "Approved" -> ElvoraGreen.copy(alpha = 0.15f)
                      "Rejected" -> Color(0xFFEF4444).copy(alpha = 0.15f)
                      else -> ElvoraGold.copy(alpha = 0.15f)
                    }
                  ) {
                    Text(
                      payment.status,
                      color = when (payment.status) {
                        "Approved" -> ElvoraGreen
                        "Rejected" -> Color(0xFFEF4444)
                        else -> ElvoraGold
                      },
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                  }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text("Amount: NPR %,.0f".format(payment.amountNpr), fontWeight = FontWeight.Bold, color = ElvoraGold, fontSize = 14.sp)
                  Text("Method: ${payment.paymentMethod}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }

                Text("Ref / Trans ID: ${payment.transactionReference}", fontSize = 12.sp, color = ElvoraCharcoal)
                Text("Submitted: ${dateFormat.format(Date(payment.submittedAtMillis))}", fontSize = 11.sp, color = ElvoraGrayText)

                if (payment.adminNotes.isNotBlank()) {
                  Text("Notes: ${payment.adminNotes}", fontSize = 11.sp, color = ElvoraGrayText)
                }

                if (payment.status == "Pending") {
                  Spacer(modifier = Modifier.height(4.dp))
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                      onClick = { viewModel.approveSubscriptionPayment(payment) },
                      colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
                      shape = RoundedCornerShape(8.dp),
                      modifier = Modifier.weight(1f)
                    ) {
                      Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Approve & Activate", fontSize = 12.sp)
                    }

                    OutlinedButton(
                      onClick = { selectedPaymentToReject = payment },
                      shape = RoundedCornerShape(8.dp),
                      colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFDC2626)),
                      modifier = Modifier.weight(1f)
                    ) {
                      Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text("Reject", fontSize = 12.sp)
                    }
                  }
                }
              }
            }
          }
        }
      } else {
        // Tab 2: SaaS Plans Configuration
        item {
          Text("Official ALVORAZ SaaS Plans & Feature Matrix", fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }

        items(plans) { plan ->
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(plan.planName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraForest)
                Text("NPR %,.0f / ${plan.billingDurationMonths} Mo".format(plan.priceNpr), fontWeight = FontWeight.Bold, color = ElvoraGold, fontSize = 15.sp)
              }
              Text(plan.description, fontSize = 12.sp, color = ElvoraGrayText)
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
              Text("Included Features:", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
              plan.featuresList.split(",").forEach { feat ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
            ) {
              Text("+7 Days")
            }
            Button(
              onClick = {
                viewModel.extendTrial(restId, 15)
                trialExtensionRestaurantId = null
              },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
            ) {
              Text("+15 Days")
            }
            Button(
              onClick = {
                viewModel.extendTrial(restId, 30)
                trialExtensionRestaurantId = null
              },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
            ) {
              Text("+30 Days")
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { trialExtensionRestaurantId = null }) {
          Text("Cancel")
        }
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
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = newPlan == "Standard",
              onClick = { newPlan = "Standard" },
              label = { Text("Standard") }
            )
            FilterChip(
              selected = newPlan == "Standard 12M",
              onClick = { newPlan = "Standard 12M" },
              label = { Text("Standard 12M") }
            )
            FilterChip(
              selected = newPlan == "Advanced",
              onClick = { newPlan = "Advanced" },
              label = { Text("Advanced") }
            )
          }

          Text("Select Status:")
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = newStatus == "Active",
              onClick = { newStatus = "Active" },
              label = { Text("Active") }
            )
            FilterChip(
              selected = newStatus == "Free Trial",
              onClick = { newStatus = "Free Trial" },
              label = { Text("Free Trial") }
            )
            FilterChip(
              selected = newStatus == "Expired",
              onClick = { newStatus = "Expired" },
              label = { Text("Expired") }
            )
            FilterChip(
              selected = newStatus == "Suspended",
              onClick = { newStatus = "Suspended" },
              label = { Text("Suspended") }
            )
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
        ) {
          Text("Save Changes")
        }
      },
      dismissButton = {
        TextButton(onClick = { selectedRestaurantForStatusChange = null }) {
          Text("Cancel")
        }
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
          Text("Rejecting payment #${p.id} for ${p.restaurantName} (NPR %,.0f)".format(p.amountNpr))
          OutlinedTextField(
            value = rejectReason,
            onValueChange = { rejectReason = it },
            label = { Text("Reason for Rejection") },
            placeholder = { Text("e.g. Transaction ID not found on bank/eSewa statement") },
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.rejectSubscriptionPayment(p, rejectReason.ifBlank { "Invalid transaction ref" })
            selectedPaymentToReject = null
            rejectReason = ""
          },
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
        ) {
          Text("Confirm Reject")
        }
      },
      dismissButton = {
        TextButton(onClick = { selectedPaymentToReject = null }) {
          Text("Cancel")
        }
      }
    )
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
