package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LandingScreen(
  onRegisterClick: () -> Unit,
  onLoginClick: () -> Unit,
  onDemoClick: () -> Unit = {},
  onScanQrClick: () -> Unit = {}
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(
              painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_elvora_logo),
              contentDescription = "ELVORA Logo",
              modifier = Modifier.size(38.dp).clip(RoundedCornerShape(8.dp))
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text("ELVORA", fontWeight = FontWeight.Bold, fontSize = 20.sp, letterSpacing = 2.sp)
          }
        },
        actions = {
          TextButton(onClick = onLoginClick) {
            Text("Login", fontWeight = FontWeight.Bold, color = ElvoraCharcoal)
          }
          Spacer(modifier = Modifier.width(8.dp))
          Button(
            onClick = onRegisterClick,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 12.dp)
          ) {
            Text("Get Started Free", color = Color.White, fontWeight = FontWeight.Bold)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
      // Hero Section
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal),
          elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
          Column(modifier = Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            androidx.compose.foundation.Image(
              painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_elvora_logo),
              contentDescription = "ELVORA Front Page Logo",
              contentScale = androidx.compose.ui.layout.ContentScale.Crop,
              modifier = Modifier.size(96.dp).clip(RoundedCornerShape(20.dp))
            )
            Surface(shape = RoundedCornerShape(20.dp), color = ElvoraPrimary.copy(alpha = 0.2f)) {
              Text("🍽️ #1 Restaurant Management SaaS", modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Text(
              "Manage Your Restaurant Smarter with ELVORA.",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 28.sp,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Text(
              "Complete POS, QR Digital Menu, Customer Self-Ordering, Inventory, KDS, and Multi-Tenant Workspace.",
              color = Color.LightGray,
              fontSize = 14.sp,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Button(
              onClick = onRegisterClick,
              modifier = Modifier.height(50.dp).fillMaxWidth(0.85f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(12.dp)
            ) {
              Text("Get Started Free Today", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            }
            OutlinedButton(
              onClick = onDemoClick,
              modifier = Modifier.height(46.dp).fillMaxWidth(0.85f),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Default.PlayArrow, contentDescription = null, tint = ElvoraYellow)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Explore Live Demo (All Features)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
            }
            Button(
              onClick = onScanQrClick,
              modifier = Modifier.height(48.dp).fillMaxWidth(0.85f),
              colors = ButtonDefaults.buttonColors(containerColor = Color.White.copy(alpha = 0.14f)),
              shape = RoundedCornerShape(12.dp)
            ) {
              Icon(Icons.Default.QrCodeScanner, contentDescription = null, tint = Color.White)
              Spacer(modifier = Modifier.width(8.dp))
              Text("Customer QR Menu (Scan Table QR)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
            }
          }
        }
      }

      item {
        Text("Why ELVORA?", fontWeight = FontWeight.Bold, fontSize = 20.sp)
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          FeatureCard("Contactless QR Menu & Self-Ordering", "Guests scan table QR codes to customize dishes, order without registering, and track live status.", Icons.Default.QrCode2)
          FeatureCard("Smart POS & Orders", "Lightning fast dine-in, takeaway, and delivery orders with instant KOT printing.", Icons.Default.PointOfSale)
          FeatureCard("Automatic Ingredient Deductions", "Recipes automatically deduct stock quantities when orders are completed.", Icons.Default.Restaurant)
          FeatureCard("Staff Shift Handover & Cash Closing", "Track opening cash, cash sales, digital payments, and cash drawer differences.", Icons.Default.LockClock)
          FeatureCard("Multi-Tenant Cloud Workspace", "Isolated data for multiple restaurants with role-based staff permissions.", Icons.Default.Cloud)
        }
      }
    }
  }
}

@Composable
fun FeatureCard(title: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
  Card(
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(ElvoraPrimary.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = title, tint = ElvoraPrimary, modifier = Modifier.size(24.dp))
      }
      Column {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(description, fontSize = 13.sp, color = ElvoraGrayText)
      }
    }
  }
}
