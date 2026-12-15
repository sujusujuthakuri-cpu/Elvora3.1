package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.QrPaymentVerificationDialog
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import com.example.ui.viewmodel.SaasAuthScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionPlanScreen(
  onBackClick: () -> Unit,
  onPlanSelected: (String) -> Unit,
  viewModel: ElvoraViewModel? = null
) {
  var selectedPlan by remember { mutableStateOf("Free Trial") }
  var showQrCheckoutForPlan by remember { mutableStateOf<String?>(null) }
  var confirmationMessage by remember { mutableStateOf<String?>(null) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Select ELVORA Edition", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Official Restaurant SaaS Pricing (Nepal)", fontSize = 11.sp, color = ElvoraGold)
          }
        },
        navigationIcon = {
          IconButton(onClick = onBackClick) {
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
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraForest),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
          Row(
            modifier = Modifier.padding(18.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Box(
              modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(ElvoraGold.copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ElvoraGold, modifier = Modifier.size(28.dp))
            }
            Column {
              Text("Hospitality SaaS Architecture", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
              Text("All essential modules included. Upgrade or renew anytime.", color = ElvoraGold, fontSize = 12.sp)
            }
          }
        }
      }

      // 1. 15-Day Free Trial Plan
      item {
        AlvorazPlanSelectionCard(
          badge = "Zero Payment Required",
          title = "ELVORA Standard — Free Trial",
          duration = "15 Days Free",
          priceFormatted = "NPR 0",
          description = "Full platform access for 15 days. Single-use trial for new restaurants. Never deletes data upon expiration.",
          features = listOf(
            "Instant activation without payment",
            "Full POS Billing & Live KDS",
            "Table, Takeaway & Delivery Management",
            "Inventory & Recipe Tracking",
            "Shift Handover & Financial Reports"
          ),
          isSelected = selectedPlan == "Free Trial",
          onClick = { selectedPlan = "Free Trial" }
        )
      }

      // 2. Standard 6 Months (NPR 6,580)
      item {
        AlvorazPlanSelectionCard(
          badge = "Semi-Annual Billing",
          title = "ELVORA Standard (6 Months)",
          duration = "6 Months Validity",
          priceFormatted = "NPR 6,580",
          description = "Complete restaurant management package with continuous updates and automatic cloud backups.",
          features = listOf(
            "Complete POS, Tables & Quick Billing",
            "Full Menu & Category Customization",
            "Ingredient & Low-Stock Alerts",
            "Kitchen Display System (KDS)",
            "Staff Roles & Audit Logs",
            "Nepal Gateway Support (eSewa, Khalti, Fonepay)"
          ),
          isSelected = selectedPlan == "Standard",
          onClick = { selectedPlan = "Standard" }
        )
      }

      // 3. Standard 12 Months (NPR 11,999 - Best Value)
      item {
        AlvorazPlanSelectionCard(
          badge = "Best Value — Save 25%",
          badgeColor = ElvoraTerracotta,
          title = "ELVORA Standard (12 Months)",
          duration = "12 Months Validity (1 Year)",
          priceFormatted = "NPR 11,999",
          description = "Most popular annual plan for thriving restaurants and cafes across Nepal.",
          features = listOf(
            "Everything in Standard 6 Months",
            "Full 365 Days Uninterrupted Service",
            "Automatic Expiry Calculation & Reminders",
            "Downloadable Tax Invoices & Payment Receipts",
            "Priority Technical & WhatsApp Support"
          ),
          isSelected = selectedPlan == "Standard 12M",
          onClick = { selectedPlan = "Standard 12M" }
        )
      }

      // 4. Advanced Subscription (Coming Soon - Locked)
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
          border = BorderStroke(1.dp, Color.Gray.copy(alpha = 0.4f)),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Gray.copy(alpha = 0.15f)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Text("🔒", fontSize = 12.sp)
                  Text(
                    text = "COMING SOON",
                    color = Color.DarkGray,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                  )
                }
              }
              Text("NPR 19,999", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.Gray)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
              Column {
                Text("ELVORA Advanced Subscription", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.DarkGray)
                Text("12 Months Validity (Locked)", fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
              }
            }
            Text("Unlocks Advanced Reports & Analytics, Automated Recipe Costing, Waste Tracking, and Finance P&L.", fontSize = 12.sp, color = ElvoraGrayText, lineHeight = 16.sp)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              listOf(
                "Everything in Standard 12 Months",
                "Advanced Analytics & Profit Reports 🔒",
                "Automated Recipe Costing & Stock Deduction 🔒",
                "Food Waste & Expiry Loss Tracking 🔒",
                "Multi-Period Finance & P&L Suite 🔒"
              ).forEach { feat ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Text("🔒", fontSize = 12.sp)
                  Text(feat, fontSize = 12.sp, color = Color.Gray)
                }
              }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Button(
              onClick = {},
              enabled = false,
              modifier = Modifier.fillMaxWidth().height(44.dp),
              colors = ButtonDefaults.buttonColors(containerColor = Color.LightGray),
              shape = RoundedCornerShape(10.dp)
            ) {
              Text("Coming Soon — Advanced Plan Locked", fontWeight = FontWeight.Bold, color = Color.DarkGray, fontSize = 13.sp)
            }
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(6.dp))
        Button(
          onClick = {
            if (selectedPlan == "Free Trial") {
              onPlanSelected(selectedPlan)
            } else if (selectedPlan != "Advanced") {
              if (viewModel != null) {
                showQrCheckoutForPlan = selectedPlan
              } else {
                onPlanSelected(selectedPlan)
              }
            }
          },
          enabled = selectedPlan != "Advanced",
          modifier = Modifier.fillMaxWidth().height(52.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
          shape = RoundedCornerShape(12.dp)
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.Check, contentDescription = null, tint = Color.White)
            Text(
              if (selectedPlan == "Free Trial") "Activate 15-Day Free Trial"
              else "Pay via Machhapuchchhre QR ($selectedPlan)",
              fontWeight = FontWeight.Bold,
              color = Color.White,
              fontSize = 15.sp
            )
          }
        }
      }
    }
  }

  showQrCheckoutForPlan?.let { planForPay ->
    QrPaymentVerificationDialog(
      initialPlanName = planForPay,
      viewModel = viewModel,
      onDismiss = { showQrCheckoutForPlan = null },
      onSubmittedConfirmation = { msg ->
        showQrCheckoutForPlan = null
        confirmationMessage = msg
      }
    )
  }

  confirmationMessage?.let { msg ->
    AlertDialog(
      onDismissRequest = { confirmationMessage = null },
      title = { Text("Payment Verification", fontWeight = FontWeight.Bold) },
      text = { Text(msg, fontSize = 13.sp, lineHeight = 19.sp) },
      confirmButton = {
        Button(
          onClick = {
            confirmationMessage = null
            viewModel?.let { vm ->
              vm.navigateTo(ElvoraScreen.Subscription)
              vm.navigateSaas(SaasAuthScreen.MainApp)
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text("View Status")
        }
      }
    )
  }
}

@Composable
fun AlvorazPlanSelectionCard(
  badge: String,
  badgeColor: Color = ElvoraGold,
  title: String,
  duration: String,
  priceFormatted: String,
  description: String,
  features: List<String>,
  isSelected: Boolean,
  onClick: () -> Unit
) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onClick() },
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(
      containerColor = if (isSelected) ElvoraForest.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surface
    ),
    border = BorderStroke(
      width = if (isSelected) 2.dp else 1.dp,
      color = if (isSelected) ElvoraForest else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 4.dp else 1.dp)
  ) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = badgeColor.copy(alpha = 0.15f)
        ) {
          Text(
            text = badge,
            color = badgeColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
          )
        }
        if (isSelected) {
          Surface(
            shape = CircleShape,
            color = ElvoraForest,
            modifier = Modifier.size(24.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
      ) {
        Column {
          Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraCharcoal)
          Text(duration, fontSize = 12.sp, color = ElvoraSage, fontWeight = FontWeight.SemiBold)
        }
        Text(priceFormatted, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ElvoraForest)
      }

      Text(description, fontSize = 12.sp, color = ElvoraGrayText, lineHeight = 16.sp)

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        features.forEach { feat ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Default.Check, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(14.dp))
            Text(feat, fontSize = 12.sp, color = ElvoraCharcoal)
          }
        }
      }
    }
  }
}
