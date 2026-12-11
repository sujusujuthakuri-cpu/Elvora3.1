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
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionManagementScreen(viewModel: ElvoraViewModel) {
  val sub by viewModel.getSubscriptionForActiveRestaurant().collectAsStateWithLifecycle(initialValue = null)
  val payments by viewModel.getPaymentsForActiveRestaurant().collectAsStateWithLifecycle(initialValue = emptyList())
  val plans by viewModel.allPlans.collectAsStateWithLifecycle(initialValue = emptyList())

  var showUpgradeDialog by remember { mutableStateOf(false) }
  var showPaymentHistoryDialog by remember { mutableStateOf(false) }
  var selectedPlanForUpgrade by remember { mutableStateOf<com.example.data.SubscriptionPlanEntity?>(null) }
  var selectedPaymentMethod by remember { mutableStateOf("eSewa") }
  var transactionRef by remember { mutableStateOf("") }

  val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
  val now = System.currentTimeMillis()
  val expiryMillis = sub?.expiryDateMillis ?: (now + 15L * 24L * 60L * 60L * 1000L)
  val remainingDays = ((expiryMillis - now) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("My SaaS Subscription", fontWeight = FontWeight.Bold) },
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
    LazyColumn(
      modifier = Modifier
        .padding(padding)
        .fillMaxSize()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // 1. Current Subscription Status Card
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraForest),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
          Column(modifier = Modifier.padding(20.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ElvoraGold, modifier = Modifier.size(24.dp))
                Text(sub?.planName ?: "Free Trial (15 Days)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
              }
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (remainingDays > 3) ElvoraGreen else Color(0xFFEF4444)
              ) {
                Text(
                  sub?.status ?: "Active Trial",
                  color = Color.White,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
              }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Column {
                Text("Start Date", color = Color.LightGray, fontSize = 11.sp)
                Text(dateFormat.format(Date(sub?.startDateMillis ?: now)), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text("Expiry Date", color = Color.LightGray, fontSize = 11.sp)
                Text(dateFormat.format(Date(expiryMillis)), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
              }
            }

            Surface(
              shape = RoundedCornerShape(10.dp),
              color = Color.White.copy(alpha = 0.1f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = ElvoraGold, modifier = Modifier.size(20.dp))
                Text(
                  "Remaining Time: $remainingDays Days Left in Current Cycle",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp
                )
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { showUpgradeDialog = true },
                modifier = Modifier.weight(1f).height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.Upgrade, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Upgrade / Renew", fontWeight = FontWeight.Bold, color = Color.White)
              }
              OutlinedButton(
                onClick = { showPaymentHistoryDialog = true },
                modifier = Modifier.weight(1f).height(46.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.Receipt, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Invoices", fontWeight = FontWeight.Bold, color = Color.White)
              }
            }
          }
        }
      }

      // 2. Available Subscription Plans (Standard & Advanced)
      item {
        Text("Available ALVORAZ SaaS Plans", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ElvoraForest)
      }

      items(plans) { plan ->
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column {
                Text(plan.planName, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraForest)
                Text(plan.description, fontSize = 12.sp, color = ElvoraGrayText)
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = ElvoraGold.copy(alpha = 0.15f)
              ) {
                Text(
                  "NPR %,.0f".format(plan.priceNpr),
                  color = ElvoraGold,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 15.sp,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
              }
            }

            HorizontalDivider(color = ElvoraBorderColor)

            Text("Features Included:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraCharcoal)
            plan.featuresList.split(",").forEach { feat ->
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(14.dp))
                Text(feat.trim(), fontSize = 12.sp, color = ElvoraCharcoal)
              }
            }

            Button(
              onClick = {
                selectedPlanForUpgrade = plan
                showUpgradeDialog = true
              },
              modifier = Modifier.fillMaxWidth().height(42.dp),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
              shape = RoundedCornerShape(8.dp)
            ) {
              Text("Select ${plan.planName} (${plan.billingDurationMonths} Months)", fontWeight = FontWeight.Bold, color = Color.White)
            }
          }
        }
      }
    }
  }

  if (showUpgradeDialog) {
    AlertDialog(
      onDismissRequest = { showUpgradeDialog = false },
      title = { Text("Secure SaaS Subscription Payment") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val plan = selectedPlanForUpgrade ?: plans.firstOrNull()
          if (plan != null) {
            Text("Selected Plan: ${plan.planName} (${plan.billingDurationMonths} Months)", fontWeight = FontWeight.Bold)
            Text("Total Amount: NPR %,.0f".format(plan.priceNpr), color = ElvoraGold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
          }
          Text("Select Payment Gateway (Nepal):", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("eSewa", "Khalti", "Fonepay", "Bank Transfer").forEach { method ->
              FilterChip(
                selected = selectedPaymentMethod == method,
                onClick = { selectedPaymentMethod = method },
                label = { Text(method, fontSize = 11.sp) }
              )
            }
          }
          OutlinedTextField(
            value = transactionRef,
            onValueChange = { transactionRef = it },
            label = { Text("Transaction Reference / Voucher ID") },
            placeholder = { Text("e.g. ESW-984123-REF") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          Text("Secure manual payment verification will activate your subscription instantly upon admin approval.", fontSize = 11.sp, color = ElvoraGrayText)
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val plan = selectedPlanForUpgrade ?: plans.firstOrNull()
            if (plan != null) {
              viewModel.submitSubscriptionPayment(
                planName = plan.planName,
                amountNpr = plan.priceNpr,
                durationMonths = plan.billingDurationMonths,
                paymentMethod = selectedPaymentMethod,
                transactionRef = transactionRef.ifBlank { "NPR-PAY-${(1000..9999).random()}" }
              )
              showUpgradeDialog = false
              transactionRef = ""
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text("Submit Payment & Activate")
        }
      },
      dismissButton = {
        TextButton(onClick = { showUpgradeDialog = false }) {
          Text("Cancel")
        }
      }
    )
  }

  if (showPaymentHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showPaymentHistoryDialog = false },
      title = { Text("Payment & Invoice History") },
      text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(300.dp)) {
          if (payments.isEmpty()) {
            item { Text("No payment history recorded yet.", color = ElvoraGrayText, fontSize = 13.sp) }
          }
          items(payments) { p ->
            Card(shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = ElvoraCream)) {
              Column(modifier = Modifier.padding(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                  Text(p.planName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  Text("NPR %,.0f".format(p.amountNpr), fontWeight = FontWeight.Bold, color = ElvoraGold, fontSize = 13.sp)
                }
                Text("Method: ${p.paymentMethod} • Ref: ${p.transactionReference}", fontSize = 11.sp, color = ElvoraGrayText)
                Text("Status: ${p.status}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (p.status == "Approved") ElvoraGreen else ElvoraYellow)
              }
            }
          }
        }
      },
      confirmButton = {
        Button(onClick = { showPaymentHistoryDialog = false }) {
          Text("Close")
        }
      }
    )
  }
}
