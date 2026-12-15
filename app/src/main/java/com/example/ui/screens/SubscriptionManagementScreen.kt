package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SubscriptionPaymentEntity
import com.example.payment.ElvoraFeature
import com.example.payment.PaymentStatuses
import com.example.payment.SubscriptionPlanCatalog
import com.example.ui.components.PaymentEvidenceViewerDialog
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.QrPaymentVerificationDialog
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
  val invoices by viewModel.getInvoicesForActiveRestaurant().collectAsStateWithLifecycle(initialValue = emptyList())
  val plans by viewModel.allPlans.collectAsStateWithLifecycle(initialValue = emptyList())
  val entitlements by viewModel.activeSubscriptionEntitlements.collectAsStateWithLifecycle()

  var showUpgradeDialog by remember { mutableStateOf(false) }
  var showPaymentHistoryDialog by remember { mutableStateOf(false) }
  var selectedPlanName by remember { mutableStateOf(SubscriptionPlanCatalog.PLAN_STANDARD_12M) }
  var confirmationDialogMessage by remember { mutableStateOf<String?>(null) }
  var proofToView by remember { mutableStateOf<SubscriptionPaymentEntity?>(null) }
  var paymentAwaitingResubmit by remember { mutableStateOf<SubscriptionPaymentEntity?>(null) }

  val resubmitLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    val target = paymentAwaitingResubmit
    if (uri != null && target != null) {
      viewModel.resubmitPaymentProof(target, uri)
    }
    paymentAwaitingResubmit = null
  }

  val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }
  val dateTimeFormat = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
  val now = System.currentTimeMillis()
  val expiryMillis = sub?.expiryDateMillis ?: (now + 15L * 24L * 60L * 60L * 1000L)
  val remainingDays = ((expiryMillis - now) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
  val latestPayment = payments.firstOrNull()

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
                color = if (entitlements.isSubscriptionActive && remainingDays > 3) ElvoraGreen else Color(0xFFEF4444)
              ) {
                Text(
                  entitlements.statusLabel,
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
                  if (entitlements.isSubscriptionActive) "Remaining Time: $remainingDays Days Left in Current Cycle"
                  else entitlements.lockReason ?: "Subscription requires verified payment activation.",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                )
              }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  selectedPlanName = SubscriptionPlanCatalog.PLAN_STANDARD_12M
                  showUpgradeDialog = true
                },
                modifier = Modifier.weight(1f).height(46.dp).testTag("open_qr_upgrade_button"),
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pay via Bank QR", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
              }
              OutlinedButton(
                onClick = { showPaymentHistoryDialog = true },
                modifier = Modifier.weight(1f).height(46.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(10.dp)
              ) {
                Icon(Icons.Default.Receipt, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Invoices (${invoices.size})", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
              }
            }
          }
        }
      }

      // 2. Plan Entitlements & Feature Lock Status
      item {
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Active Feature Entitlements", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraForest)
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (entitlements.isAdvancedUnlocked) ElvoraGold.copy(alpha = 0.2f) else ElvoraForest.copy(alpha = 0.12f)
              ) {
                Text(
                  when {
                    !entitlements.isSubscriptionActive -> "Locked"
                    entitlements.isAdvancedUnlocked -> "Advanced Unlocked"
                    entitlements.isTrial -> "15-Day Free Trial"
                    else -> "Standard Only"
                  },
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (entitlements.isAdvancedUnlocked) Color(0xFF9A6700) else ElvoraForest,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }
            ElvoraFeature.entries.forEach { feature ->
              val unlocked = entitlements.isFeatureUnlocked(feature)
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                  Icon(
                    if (unlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
                    contentDescription = null,
                    tint = if (unlocked) ElvoraGreen else ElvoraGrayText,
                    modifier = Modifier.size(16.dp)
                  )
                  Text(feature.title, fontSize = 12.sp, color = if (unlocked) ElvoraCharcoal else ElvoraGrayText)
                }
                Text(
                  if (unlocked) "Unlocked" else if (feature.requiredTier.name == "ADVANCED") "Advanced Plan" else "Locked",
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold,
                  color = if (unlocked) ElvoraGreen else ElvoraTerracotta
                )
              }
            }
          }
        }
      }

      // 3. Payment Verification Status Tracker (All 6 Statuses)
      if (payments.isNotEmpty()) {
        item {
          Text("Payment Verification Status & Submissions", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraForest)
        }
        items(payments, key = { it.id }) { p ->
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier.fillMaxWidth().testTag("customer_payment_card_${p.id}")
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${p.planName} • NPR %,.0f".format(p.amountNpr), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraCharcoal)
                  Text("TX ID: ${p.transactionReference}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraForest)
                }
                PaymentStatusBadge(status = p.status)
              }
              Text("Submitted: ${dateTimeFormat.format(Date(p.submittedAtMillis))}", fontSize = 11.sp, color = ElvoraGrayText)
              if (p.adminNotes.isNotBlank()) {
                Text(p.adminNotes, fontSize = 11.sp, color = ElvoraCharcoal)
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (p.proofImageUrl.isNotBlank()) {
                  OutlinedButton(
                    onClick = { proofToView = p },
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                  ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("View Proof", fontSize = 11.sp)
                  }
                }
                if (p.requestedNewScreenshot || p.status == PaymentStatuses.PAYMENT_REJECTED) {
                  Button(
                    onClick = {
                      paymentAwaitingResubmit = p
                      resubmitLauncher.launch(arrayOf("image/jpeg", "image/png", "application/pdf"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold),
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                  ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(14.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Upload New Screenshot", fontSize = 11.sp, color = Color.White)
                  }
                }
              }
            }
          }
        }
      } else if (latestPayment == null) {
        item {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = ElvoraForest.copy(alpha = 0.06f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              "Ready to upgrade? Select Standard or Advanced below to pay via Machhapuchchhre Bank QR and submit your transaction reference for verification.",
              fontSize = 12.sp,
              color = ElvoraCharcoal,
              modifier = Modifier.padding(14.dp)
            )
          }
        }
      }

      // 4. Available Subscription Plans (Standard + Advanced)
      item {
        Text("Available ELVORA SaaS Plans", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ElvoraForest)
      }

      items(plans) { plan ->
        val isAdvanced = plan.planName.contains("Advanced", ignoreCase = true)
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(
            containerColor = if (isAdvanced) MaterialTheme.colorScheme.surface.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface
          ),
          border = if (isAdvanced) BorderStroke(1.dp, Color.Gray.copy(alpha = 0.4f)) else null,
          elevation = CardDefaults.cardElevation(defaultElevation = if (isAdvanced) 1.dp else 2.dp),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (isAdvanced) Text("🔒", fontSize = 14.sp)
                  Text(
                    plan.planName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = if (isAdvanced) Color.DarkGray else ElvoraForest
                  )
                  if (isAdvanced) {
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = Color.Gray.copy(alpha = 0.18f)
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                      ) {
                        Text("🔒", fontSize = 10.sp)
                        Text(
                          "COMING SOON",
                          fontSize = 10.sp,
                          fontWeight = FontWeight.Bold,
                          color = Color.DarkGray
                        )
                      }
                    }
                  }
                }
                Text(
                  if (isAdvanced) "Planned upcoming premium tier • Currently locked." else plan.description,
                  fontSize = 12.sp,
                  color = ElvoraGrayText
                )
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isAdvanced) Color.Gray.copy(alpha = 0.15f) else ElvoraGold.copy(alpha = 0.15f)
              ) {
                Text(
                  "NPR %,.0f".format(plan.priceNpr),
                  color = if (isAdvanced) Color.Gray else ElvoraGold,
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 15.sp,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
              }
            }

            HorizontalDivider(color = ElvoraBorderColor)

            Text(
              if (isAdvanced) "Features Included (Locked):" else "Features Included:",
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              color = if (isAdvanced) Color.Gray else ElvoraCharcoal
            )
            plan.featuresList.split(",").forEach { feat ->
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isAdvanced) {
                  Text("🔒", fontSize = 12.sp)
                  Text(feat.trim(), fontSize = 12.sp, color = Color.Gray)
                } else {
                  Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(14.dp))
                  Text(feat.trim(), fontSize = 12.sp, color = ElvoraCharcoal)
                }
              }
            }

            Button(
              onClick = {
                if (!isAdvanced) {
                  selectedPlanName = plan.planName
                  showUpgradeDialog = true
                }
              },
              enabled = !isAdvanced,
              modifier = Modifier.fillMaxWidth().height(42.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = if (isAdvanced) Color.LightGray else ElvoraForest,
                disabledContainerColor = Color(0xFFE0E0E0)
              ),
              shape = RoundedCornerShape(8.dp)
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isAdvanced) {
                  Text("🔒", fontSize = 12.sp)
                  Text("Coming Soon — Advanced Plan Locked", fontWeight = FontWeight.Bold, color = Color.DarkGray, fontSize = 13.sp)
                } else {
                  Text("Pay via Machhapuchchhre QR • ${plan.planName}", fontWeight = FontWeight.Bold, color = Color.White)
                }
              }
            }
          }
        }
      }
    }
  }

  if (showUpgradeDialog) {
    QrPaymentVerificationDialog(
      initialPlanName = selectedPlanName,
      viewModel = viewModel,
      onDismiss = { showUpgradeDialog = false },
      onSubmittedConfirmation = { msg ->
        showUpgradeDialog = false
        confirmationDialogMessage = msg
      }
    )
  }

  confirmationDialogMessage?.let { msg ->
    AlertDialog(
      onDismissRequest = { confirmationDialogMessage = null },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.Verified, contentDescription = null, tint = ElvoraForest)
          Text("Payment Verification", fontWeight = FontWeight.Bold)
        }
      },
      text = { Text(msg, fontSize = 13.sp, lineHeight = 19.sp) },
      confirmButton = {
        Button(
          onClick = { confirmationDialogMessage = null },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text("Done")
        }
      }
    )
  }

  proofToView?.let { target ->
    PaymentEvidenceViewerDialog(
      payment = target,
      onDismiss = { proofToView = null }
    )
  }

  if (showPaymentHistoryDialog) {
    AlertDialog(
      onDismissRequest = { showPaymentHistoryDialog = false },
      title = { Text("Payment & Invoice History", fontWeight = FontWeight.Bold) },
      text = {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(300.dp)) {
          if (invoices.isEmpty() && payments.isEmpty()) {
            item { Text("No payment or invoice history recorded yet.", color = ElvoraGrayText, fontSize = 13.sp) }
          }
          if (invoices.isNotEmpty()) {
            item { Text("Official Invoices", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElvoraForest) }
            items(invoices) { inv ->
              Card(shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = ElvoraForest.copy(alpha = 0.08f))) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(inv.invoiceNumber, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("NPR %,.0f".format(inv.amountNpr), fontWeight = FontWeight.Bold, color = ElvoraForest, fontSize = 12.sp)
                  }
                  Text("${inv.planName} • Valid until ${dateFormat.format(Date(inv.expiryDateMillis))}", fontSize = 11.sp, color = ElvoraGrayText)
                }
              }
            }
          }
          if (payments.isNotEmpty()) {
            item { Text("Submissions", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ElvoraForest) }
            items(payments) { p ->
              Card(shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = ElvoraCream)) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(p.planName, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("NPR %,.0f".format(p.amountNpr), fontWeight = FontWeight.Bold, color = ElvoraGold, fontSize = 13.sp)
                  }
                  Text("Method: ${p.paymentMethod} • Ref: ${p.transactionReference}", fontSize = 11.sp, color = ElvoraGrayText)
                  PaymentStatusBadge(status = p.status)
                }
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
