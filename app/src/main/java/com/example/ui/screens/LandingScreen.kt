package com.example.ui.screens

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
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.RestaurantSubscriptionEntity
import com.example.data.SubscriptionPaymentEntity
import com.example.data.SubscriptionPlanEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel
import com.example.util.rememberLiveTimeGreeting
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LandingScreen(
  viewModel: ElvoraViewModel? = null,
  onRegisterClick: () -> Unit,
  onLoginClick: () -> Unit,
  onDemoClick: () -> Unit = {},
  onScanQrClick: () -> Unit = {},
  onSelectPlanClick: (String) -> Unit = {},
  onSuperAdminClick: () -> Unit = {}
) {
  val liveGreeting = rememberLiveTimeGreeting()
  val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

  // Flow subscription states if viewModel is available
  val activeSub: RestaurantSubscriptionEntity? = viewModel?.let { vm ->
    vm.getSubscriptionForActiveRestaurant().collectAsStateWithLifecycle(initialValue = null).value
  }
  val paymentHistory: List<SubscriptionPaymentEntity> = viewModel?.let { vm ->
    vm.getPaymentsForActiveRestaurant().collectAsStateWithLifecycle(initialValue = emptyList()).value
  } ?: emptyList()

  val now = System.currentTimeMillis()
  val expiryMillis = activeSub?.expiryDateMillis ?: (now + 15L * 24L * 60L * 60L * 1000L)
  val remainingDays = ((expiryMillis - now) / (1000L * 60L * 60L * 24L)).coerceAtLeast(0L)
  val isExpired = now > expiryMillis

  // Front page interactive subscription dialog states
  var showSubscriptionCheckout by remember { mutableStateOf(false) }
  var showSubscriptionStatusDialog by remember { mutableStateOf(false) }
  var selectedPlanForCheckout by remember { mutableStateOf("Standard 12M") }
  var selectedPaymentMethod by remember { mutableStateOf("eSewa") }
  var transactionRefInput by remember { mutableStateOf("") }
  var restaurantNameInput by remember { mutableStateOf(viewModel?.activeRestaurantName ?: "My Restaurant") }
  var showSuccessCheckoutMessage by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = ElvoraCream,
              modifier = Modifier
                .size(40.dp)
                .border(1.dp, ElvoraGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            ) {
              Image(
                painter = painterResource(id = R.drawable.ic_elvora_logo),
                contentDescription = "ALVORAZ Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(3.dp)
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text("ALVORAZ", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, letterSpacing = 2.sp, maxLines = 1)
              Text("Official SaaS Edition", fontSize = 10.sp, color = ElvoraGold, fontWeight = FontWeight.Bold)
            }
          }
        },
        actions = {
          // Direct Subscription Button on Front Page Top Bar
          OutlinedButton(
            onClick = { showSubscriptionCheckout = true },
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            border = BorderStroke(1.dp, ElvoraGold),
            modifier = Modifier.padding(end = 4.dp)
          ) {
            Icon(Icons.Default.WorkspacePremium, contentDescription = "Subscription", tint = ElvoraGold, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Subscription", color = ElvoraForest, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }

          TextButton(onClick = onLoginClick) {
            Text("Login", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
          }
          Spacer(modifier = Modifier.width(2.dp))
          Button(
            onClick = onRegisterClick,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.padding(end = 8.dp)
          ) {
            Text("Get Started", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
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
        .padding(horizontal = 20.dp, vertical = 16.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
      // 1. Hero Showcase Section
      item {
        Card(
          shape = RoundedCornerShape(22.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal),
          elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
        ) {
          Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Surface(
              shape = RoundedCornerShape(26.dp),
              color = ElvoraCream,
              shadowElevation = 6.dp,
              modifier = Modifier
                .size(110.dp)
                .border(2.dp, ElvoraGold.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
            ) {
              Image(
                painter = painterResource(id = R.drawable.ic_elvora_logo),
                contentDescription = "ALVORAZ Front Page Logo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(10.dp)
              )
            }

            Text(
              "ALVORAZ",
              color = Color.White,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 28.sp,
              letterSpacing = 5.sp,
              textAlign = TextAlign.Center
            )

            // Live Time & Greeting Badge
            Surface(
              shape = RoundedCornerShape(20.dp),
              color = liveGreeting.accentColor.copy(alpha = 0.18f),
              modifier = Modifier.testTag("landing_greeting_badge")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  liveGreeting.icon,
                  contentDescription = liveGreeting.greeting,
                  tint = liveGreeting.accentColor,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  "${liveGreeting.greeting} • Nepal ${liveGreeting.formattedTime}",
                  color = Color.White,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }

            Surface(shape = RoundedCornerShape(20.dp), color = ElvoraForest.copy(alpha = 0.35f)) {
              Text(
                "🍽️ Complete Restaurant Management & QR Ordering SaaS",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                color = ElvoraGold,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
              )
            }

            Text(
              "Manage Your Restaurant Smarter.",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 22.sp,
              textAlign = TextAlign.Center
            )

            Text(
              "The all-in-one luxury hospitality SaaS platform: POS, Live KDS, QR Digital Menus, Table Ordering, Real-Time Inventory, Shift Handover, and Nepal Gateways.",
              color = Color.LightGray,
              fontSize = 13.sp,
              textAlign = TextAlign.Center,
              lineHeight = 18.sp
            )

            // Direct Front-Page Subscription & Trial Quick Actions
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = ElvoraForest.copy(alpha = 0.45f)),
              border = BorderStroke(1.dp, ElvoraGold.copy(alpha = 0.5f)),
              modifier = Modifier.fillMaxWidth()
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ElvoraGold, modifier = Modifier.size(18.dp))
                    Text("Official SaaS Subscription", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  }
                  Surface(shape = RoundedCornerShape(12.dp), color = ElvoraGold) {
                    Text("Nepal NPR", color = ElvoraCharcoal, fontWeight = FontWeight.ExtraBold, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                  }
                }
                Text(
                  "15-Day Free Trial (NPR 0) • 6M Plan (NPR 6,580) • 12M Plan (NPR 11,999)",
                  color = ElvoraCream,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.SemiBold
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Button(
                    onClick = { showSubscriptionCheckout = true },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                  ) {
                    Icon(Icons.Default.CreditCard, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Subscribe Now", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                  }
                  OutlinedButton(
                    onClick = { showSubscriptionStatusDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(38.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                  ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("My Status & Invoices", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                  }
                }
              }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Primary Navigation Buttons
            Button(
              onClick = onRegisterClick,
              modifier = Modifier.height(50.dp).fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text("Get Started Free (15-Day Free Trial)", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
            }

            Button(
              onClick = onScanQrClick,
              modifier = Modifier.height(46.dp).fillMaxWidth(),
              colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.12f)),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Customer QR Menu (Scan Table QR)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
            }

            TextButton(onClick = onSuperAdminClick) {
              Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = ElvoraGold, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Platform Owner & Super Admin Console", color = ElvoraGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }

      // 2. High Impact Trust Badges & Platform Statistics
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          FrontPageStatCard(modifier = Modifier.weight(1f), "15 Days", "Free Trial", "Zero Payment Needed", ElvoraForest)
          FrontPageStatCard(modifier = Modifier.weight(1f), "NPR 0", "Commission", "Direct Customer Orders", ElvoraGold)
          FrontPageStatCard(modifier = Modifier.weight(1f), "99.9%", "Reliability", "Offline-First Sync", ElvoraSage)
        }
      }

      // 3. Official SaaS Subscription Plans Section
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column {
              Text("Official SaaS Subscription Plans", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ElvoraForest)
              Text("Transparent pricing in Nepalese Rupees (NPR). Scale effortlessly.", fontSize = 13.sp, color = ElvoraGrayText)
            }
          }
        }
      }

      // Plan 1: 15-Day Free Trial
      item {
        FrontPagePlanCard(
          badge = "Zero Risk — Instant Activation",
          badgeColor = ElvoraForest,
          title = "ALVORAZ Standard — 15-Day Trial",
          duration = "15 Days Free",
          priceNpr = "NPR 0",
          subtitle = "Available to every new restaurant registration. Single-use trial.",
          features = listOf(
            "Full POS Billing & Live KDS",
            "Unlimited Table QR Menus & Mobile Orders",
            "Live Ingredient Deductions & Inventory",
            "Shift Handover Cash Balancing",
            "Your data is never deleted after expiry"
          ),
          buttonText = "Start 15-Day Free Trial",
          isHighlighted = false,
          onSelect = {
            onSelectPlanClick("Free Trial")
          }
        )
      }

      // Plan 2: Standard 6 Months
      item {
        FrontPagePlanCard(
          badge = "Semi-Annual Subscription",
          badgeColor = ElvoraGold,
          title = "ALVORAZ Standard (6 Months)",
          duration = "6 Months Validity",
          priceNpr = "NPR 6,580",
          subtitle = "Ideal for established cafes, restaurants and bars.",
          features = listOf(
            "Complete POS, Tables & Quick Billing",
            "Unlimited QR Table Digital Menus",
            "Automatic Recipe & Stock Deductions",
            "Kitchen Display System (KDS)",
            "Staff Shift Handover & Security",
            "Nepal Gateway Support (eSewa, Khalti, Fonepay)"
          ),
          buttonText = "Subscribe 6-Month (NPR 6,580)",
          isHighlighted = false,
          onSelect = {
            selectedPlanForCheckout = "Standard"
            showSubscriptionCheckout = true
          }
        )
      }

      // Plan 3: Standard 12 Months (Best Value)
      item {
        FrontPagePlanCard(
          badge = "Most Popular • Save 25%",
          badgeColor = ElvoraTerracotta,
          title = "ALVORAZ Standard (12 Months)",
          duration = "12 Months (1 Full Year)",
          priceNpr = "NPR 11,999",
          subtitle = "Best value annual subscription for thriving hospitality businesses.",
          features = listOf(
            "Everything in Standard 6 Months",
            "365 Days Uninterrupted Live Service",
            "Automatic Expiration Calculation & Renewal Alerts",
            "Downloadable Invoices & Verified Receipts",
            "Priority WhatsApp & Phone Technical Support"
          ),
          buttonText = "Subscribe 12-Month (NPR 11,999)",
          isHighlighted = true,
          onSelect = {
            selectedPlanForCheckout = "Standard 12M"
            showSubscriptionCheckout = true
          }
        )
      }

      // Plan 4: Advanced 12 Months
      item {
        FrontPagePlanCard(
          badge = "Multi-Branch & Enterprise",
          badgeColor = ElvoraForest,
          title = "ALVORAZ Advanced (12 Months)",
          duration = "12 Months Validity",
          priceNpr = "NPR 19,999",
          subtitle = "For hotel dining, restaurant chains and luxury hospitality venues.",
          features = listOf(
            "Everything in Standard 12 Months",
            "Multi-Branch Centralized Operations",
            "AI Analytics & Predictive Sales Forecasting",
            "Advanced Waste & Ingredient Cost Optimization",
            "Dedicated Account Manager & 24/7 Priority Support"
          ),
          buttonText = "Subscribe Advanced (NPR 19,999)",
          isHighlighted = false,
          onSelect = {
            selectedPlanForCheckout = "Advanced"
            showSubscriptionCheckout = true
          }
        )
      }

      // 4. Accepted Payment Gateways in Nepal
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Accepted Payment Gateways in Nepal", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraForest)
            Text("Instant manual payment verification or direct digital wallet transfers:", fontSize = 12.sp, color = ElvoraGrayText)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              PaymentMethodBadge(modifier = Modifier.weight(1f), "eSewa", Color(0xFF60BB46))
              PaymentMethodBadge(modifier = Modifier.weight(1f), "Khalti", Color(0xFF5C2D91))
              PaymentMethodBadge(modifier = Modifier.weight(1f), "Fonepay", Color(0xFFE21B23))
              PaymentMethodBadge(modifier = Modifier.weight(1f), "Bank Wire", ElvoraForest)
            }
          }
        }
      }

      // 5. Complete All-Module Feature Matrix ("All in Front Page")
      item {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("All ALVORAZ Platform Features", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ElvoraForest)
          Text("Everything you need to operate a modern, efficient, and profitable dining business.", fontSize = 13.sp, color = ElvoraGrayText)
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          FeatureCard(
            "Contactless QR Menu & Table Self-Ordering",
            "Guests scan table QR codes, explore photo-rich categories, customize spices/options, and order without app download.",
            Icons.Default.QrCode2
          )
          FeatureCard(
            "High-Speed POS & Quick Billing",
            "Lightning fast dine-in, takeaway, and delivery orders with automated split checks, KOT generation, and discounts.",
            Icons.Default.PointOfSale
          )
          FeatureCard(
            "Live Kitchen Display System (KDS)",
            "Paperless kitchen display with preparation timers, order completion chimes, and automatic status updates.",
            Icons.Default.Kitchen
          )
          FeatureCard(
            "Table & Floor Layout Management",
            "Real-time visual table statuses: Available, Occupied, and Reserved with guest headcount tracking.",
            Icons.Default.TableBar
          )
          FeatureCard(
            "Automatic Ingredient & Recipe Deductions",
            "Recipes automatically deduct raw inventory stock when orders are completed, preventing unexpected shortages.",
            Icons.Default.Restaurant
          )
          FeatureCard(
            "Staff Shift Handover & Cash Balancing",
            "Track opening cash, cash sales, digital collections, and cash drawer discrepancies with end-of-shift receipts.",
            Icons.Default.LockClock
          )
          FeatureCard(
            "Live Nepal Time & Real-Time Greetings",
            "Displays accurate Nepal Standard Time (UTC+5:45) with customized morning, afternoon, and evening greetings.",
            Icons.Default.AccessTime
          )
          FeatureCard(
            "Smart Sound & Professional Voice Alerts",
            "Configurable kitchen chimes and voice announcements for new orders, waiter table calls, and bill requests.",
            Icons.Default.VolumeUp
          )
          FeatureCard(
            "Multi-Tenant SaaS & Role Permissions",
            "Secure multi-restaurant architecture with isolated databases and role controls (Owner, Manager, Cashier, Chef).",
            Icons.Default.Cloud
          )
        }
      }

      // 6. Hardware & Environment Compatibility
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraForest.copy(alpha = 0.06f)),
          border = BorderStroke(1.dp, ElvoraForest.copy(alpha = 0.2f))
        ) {
          Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(Icons.Default.Devices, contentDescription = null, tint = ElvoraForest)
              Text("Hardware & Platform Compatibility", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraForest)
            }
            Text(
              "• Android Phones, Tablets & POS Touchscreens\n• 58mm & 80mm Bluetooth / Wi-Fi Thermal Receipt Printers\n• Works with local Wi-Fi / Hotspot without relying on slow internet\n• Local SQLite Room Database ensures data preservation",
              fontSize = 12.sp,
              color = ElvoraCharcoal,
              lineHeight = 18.sp
            )
          }
        }
      }

      // 7. Frequently Asked Questions
      item {
        Text("Frequently Asked Questions", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ElvoraForest)
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          FaqCard("Do I need to pay anything during the 15-day free trial?", "No. The 15-day free trial is completely free with no payment required during registration. You can explore all features immediately.")
          FaqCard("What happens to my restaurant data if my subscription expires?", "Your data is 100% preserved. ALVORAZ never deletes your menu, past orders, sales reports, or customer histories. When you renew, full functionality resumes immediately.")
          FaqCard("How does payment verification work in Nepal?", "You can transfer via eSewa, Khalti, Fonepay, or direct Bank Transfer. Enter your transaction reference code upon checkout, and our Super Admin approves and activates your plan.")
        }
      }

      // 8. Bottom CTA Bar
      item {
        Card(
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraForest),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
          Column(
            modifier = Modifier.padding(22.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Text("Ready to Elevate Your Restaurant?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text("Join top dining establishments across Nepal using ALVORAZ today.", color = ElvoraGold, fontSize = 12.sp, textAlign = TextAlign.Center)
            Button(
              onClick = onRegisterClick,
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold),
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
              Text("Register Restaurant Free", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
          }
        }
      }

      // Footer
      item {
        Column(
          modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Text("ALVORAZ Hospitality SaaS Platform", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraCharcoal)
          Text("Kathmandu, Nepal • Built for International Fine Dining Standards", fontSize = 11.sp, color = ElvoraGrayText)
        }
      }
    }
  }

  // DIALOG 1: Interactive Front-Page Subscription Checkout Modal
  if (showSubscriptionCheckout) {
    val amountNpr = when (selectedPlanForCheckout) {
      "Standard" -> 6580.0
      "Standard 12M" -> 11999.0
      "Advanced" -> 19999.0
      else -> 0.0
    }
    val durationMonths = when (selectedPlanForCheckout) {
      "Standard" -> 6
      "Standard 12M" -> 12
      "Advanced" -> 12
      else -> 0
    }

    AlertDialog(
      onDismissRequest = { showSubscriptionCheckout = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ElvoraGold)
          Text("ALVORAZ SaaS Checkout", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text("Select Plan:", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
              selected = selectedPlanForCheckout == "Free Trial",
              onClick = { selectedPlanForCheckout = "Free Trial" },
              label = { Text("15D Trial", fontSize = 11.sp) }
            )
            FilterChip(
              selected = selectedPlanForCheckout == "Standard",
              onClick = { selectedPlanForCheckout = "Standard" },
              label = { Text("6M (NPR 6.5k)", fontSize = 11.sp) }
            )
            FilterChip(
              selected = selectedPlanForCheckout == "Standard 12M",
              onClick = { selectedPlanForCheckout = "Standard 12M" },
              label = { Text("12M (NPR 12k)", fontSize = 11.sp) }
            )
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = ElvoraForest.copy(alpha = 0.08f),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(selectedPlanForCheckout, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraForest)
                Text(
                  if (amountNpr == 0.0) "NPR 0 (Free)" else "NPR %,.0f".format(amountNpr),
                  fontWeight = FontWeight.ExtraBold,
                  color = ElvoraGold,
                  fontSize = 15.sp
                )
              }
              Text(
                if (amountNpr == 0.0) "15 Days full platform trial with zero commitment."
                else "$durationMonths Months full multi-tenant workspace with cloud backup.",
                fontSize = 11.sp,
                color = ElvoraGrayText
              )
            }
          }

          if (amountNpr > 0.0) {
            Text("Payment Gateway (Nepal):", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("eSewa", "Khalti", "Fonepay", "Bank Wire").forEach { method ->
                FilterChip(
                  selected = selectedPaymentMethod == method,
                  onClick = { selectedPaymentMethod = method },
                  label = { Text(method, fontSize = 11.sp) }
                )
              }
            }

            Surface(shape = RoundedCornerShape(8.dp), color = ElvoraGold.copy(alpha = 0.12f)) {
              Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  when (selectedPaymentMethod) {
                    "eSewa" -> "eSewa ID: 9841234567 (ALVORAZ Nepal)"
                    "Khalti" -> "Khalti ID: 9841234567 (ALVORAZ Support)"
                    "Fonepay" -> "Fonepay Merchant: ALVORAZ Fine Dining"
                    else -> "Nabil Bank A/C: 0100017500123 (ALVORAZ Pvt Ltd)"
                  },
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = ElvoraCharcoal
                )
                Text("Transfer NPR %,.0f then enter the Transaction Reference ID below.".format(amountNpr), fontSize = 10.sp, color = ElvoraGrayText)
              }
            }

            OutlinedTextField(
              value = transactionRefInput,
              onValueChange = { transactionRefInput = it },
              label = { Text("Transaction Reference ID / Voucher") },
              placeholder = { Text("e.g. ESW-781923") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
          }

          OutlinedTextField(
            value = restaurantNameInput,
            onValueChange = { restaurantNameInput = it },
            label = { Text("Restaurant / Workspace Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (amountNpr == 0.0) {
              onSelectPlanClick("Free Trial")
              showSubscriptionCheckout = false
            } else {
              val ref = transactionRefInput.ifBlank { "NPR-ALV-${(1000..9999).random()}" }
              if (viewModel != null) {
                viewModel.submitSubscriptionPayment(
                  planName = selectedPlanForCheckout,
                  amountNpr = amountNpr,
                  durationMonths = durationMonths,
                  paymentMethod = selectedPaymentMethod,
                  transactionRef = ref
                )
              }
              showSubscriptionCheckout = false
              showSuccessCheckoutMessage = true
              transactionRefInput = ""
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text(if (amountNpr == 0.0) "Activate Free Trial" else "Submit Payment (NPR %,.0f)".format(amountNpr), fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSubscriptionCheckout = false }) {
          Text("Cancel")
        }
      }
    )
  }

  // DIALOG 2: Front-Page Subscription Status & Invoices
  if (showSubscriptionStatusDialog) {
    AlertDialog(
      onDismissRequest = { showSubscriptionStatusDialog = false },
      title = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = ElvoraForest)
          Text("My Subscription & Invoices", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Card(
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = ElvoraForest)
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(activeSub?.planName ?: "ALVORAZ Standard", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = if (isExpired) Color(0xFFEF4444) else if (remainingDays <= 3) ElvoraTerracotta else ElvoraGold
                ) {
                  Text(
                    if (isExpired) "Expired" else activeSub?.status ?: "Free Trial Active",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                  )
                }
              }
              Text(
                if (isExpired) "Expired on ${dateFormat.format(Date(expiryMillis))}"
                else "$remainingDays days remaining • Valid until ${dateFormat.format(Date(expiryMillis))}",
                color = ElvoraCream,
                fontSize = 11.sp
              )
            }
          }

          Text("Payment & Invoice Records:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
          if (paymentHistory.isEmpty()) {
            Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), modifier = Modifier.fillMaxWidth()) {
              Box(modifier = Modifier.padding(16.dp), contentAlignment = Alignment.Center) {
                Text("No payment submissions yet. You are currently on the 15-day Free Trial.", fontSize = 11.sp, color = ElvoraGrayText, textAlign = TextAlign.Center)
              }
            }
          } else {
            LazyColumn(modifier = Modifier.height(180.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              items(paymentHistory) { p ->
                Card(shape = RoundedCornerShape(8.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                  Column(modifier = Modifier.padding(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                      Text(p.planName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                      Text("NPR %,.0f".format(p.amountNpr), fontWeight = FontWeight.Bold, color = ElvoraGold, fontSize = 12.sp)
                    }
                    Text("Gateway: ${p.paymentMethod} • Ref: ${p.transactionReference}", fontSize = 10.sp, color = ElvoraGrayText)
                    Text("Status: ${p.status}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (p.status == "Approved") ElvoraGreen else ElvoraYellow)
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showSubscriptionStatusDialog = false
            showSubscriptionCheckout = true
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text("Upgrade / Renew")
        }
      },
      dismissButton = {
        TextButton(onClick = { showSubscriptionStatusDialog = false }) {
          Text("Close")
        }
      }
    )
  }

  // DIALOG 3: Payment Submitted Confirmation
  if (showSuccessCheckoutMessage) {
    AlertDialog(
      onDismissRequest = { showSuccessCheckoutMessage = false },
      title = { Text("Payment Submitted!", fontWeight = FontWeight.Bold) },
      text = {
        Text("Your subscription payment has been successfully recorded and sent to the ALVORAZ Super Admin for instant verification. Thank you for choosing ALVORAZ!")
      },
      confirmButton = {
        Button(
          onClick = { showSuccessCheckoutMessage = false },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
        ) {
          Text("Done")
        }
      }
    )
  }
}

@Composable
fun FrontPageStatCard(modifier: Modifier = Modifier, title: String, subtitle: String, caption: String, color: Color) {
  Card(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = color)
      Text(subtitle, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ElvoraCharcoal)
      Spacer(modifier = Modifier.height(2.dp))
      Text(caption, fontSize = 9.sp, color = ElvoraGrayText, textAlign = TextAlign.Center)
    }
  }
}

@Composable
fun FrontPagePlanCard(
  badge: String,
  badgeColor: Color,
  title: String,
  duration: String,
  priceNpr: String,
  subtitle: String,
  features: List<String>,
  buttonText: String,
  isHighlighted: Boolean,
  onSelect: () -> Unit
) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(
      containerColor = if (isHighlighted) ElvoraForest.copy(alpha = 0.04f) else MaterialTheme.colorScheme.surface
    ),
    border = BorderStroke(
      width = if (isHighlighted) 2.dp else 1.dp,
      color = if (isHighlighted) ElvoraTerracotta else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isHighlighted) 4.dp else 2.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(shape = RoundedCornerShape(20.dp), color = badgeColor.copy(alpha = 0.15f)) {
          Text(badge, color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
        }
        Text(duration, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraSage)
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
      ) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraCharcoal, modifier = Modifier.weight(1f))
        Text(priceNpr, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = if (isHighlighted) ElvoraTerracotta else ElvoraForest)
      }

      Text(subtitle, fontSize = 12.sp, color = ElvoraGrayText)

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        features.forEach { feat ->
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Default.Check, contentDescription = null, tint = ElvoraGreen, modifier = Modifier.size(14.dp))
            Text(feat, fontSize = 12.sp, color = ElvoraCharcoal)
          }
        }
      }

      Button(
        onClick = onSelect,
        colors = ButtonDefaults.buttonColors(
          containerColor = if (isHighlighted) ElvoraTerracotta else ElvoraForest
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth().height(44.dp)
      ) {
        Text(buttonText, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 13.sp)
      }
    }
  }
}

@Composable
fun PaymentMethodBadge(modifier: Modifier = Modifier, name: String, color: Color) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = color.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
  ) {
    Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
      Text(name, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = color)
    }
  }
}

@Composable
fun FaqCard(question: String, answer: String) {
  Card(
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Text(question, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraForest)
      Text(answer, fontSize = 12.sp, color = ElvoraGrayText, lineHeight = 16.sp)
    }
  }
}

@Composable
fun FeatureCard(title: String, description: String, icon: ImageVector) {
  Card(
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Row(
      modifier = Modifier.padding(14.dp).fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Box(
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(ElvoraForest.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = title, tint = ElvoraForest, modifier = Modifier.size(22.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraCharcoal)
        Spacer(modifier = Modifier.height(2.dp))
        Text(description, fontSize = 12.sp, color = ElvoraGrayText, lineHeight = 16.sp)
      }
    }
  }
}
