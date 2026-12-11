package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionPlanScreen(
  onBackClick: () -> Unit,
  onPlanSelected: (String) -> Unit
) {
  var selectedPlan by remember { mutableStateOf("Standard") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Select Subscription Plan", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBackClick) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      item {
        Text("Choose ELVORA Edition", fontWeight = FontWeight.Bold, fontSize = 22.sp)
        Text("All standard features included. Scale as your restaurant grows.", fontSize = 13.sp, color = ElvoraGrayText)
      }

      item {
        PlanCard("Free Trial", "Rs. 0 / 14 days", "1 Restaurant, POS, 5 Tables, Basic Reports", selectedPlan == "Free Trial") {
          selectedPlan = "Free Trial"
        }
      }
      item {
        PlanCard("Standard", "Rs. 2,500 / month", "Full POS, Inventory, KDS, Shift Handover, Waste Tracking", selectedPlan == "Standard") {
          selectedPlan = "Standard"
        }
      }
      item {
        PlanCard("Professional", "Rs. 5,000 / month", "Multi-branch, Advanced Analytics, Priority Support", selectedPlan == "Professional") {
          selectedPlan = "Professional"
        }
      }
      item {
        PlanCard("Enterprise", "Rs. 10,000 / month", "Unlimited branches, Dedicated Account Manager, Custom API", selectedPlan == "Enterprise") {
          selectedPlan = "Enterprise"
        }
      }

      item {
        Button(
          onClick = { onPlanSelected(selectedPlan) },
          modifier = Modifier.fillMaxWidth().height(50.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(12.dp)
        ) {
          Text("Proceed with $selectedPlan Plan", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
        }
      }
    }
  }
}

@Composable
fun PlanCard(title: String, price: String, features: String, isSelected: Boolean, onClick: () -> Unit) {
  Card(
    modifier = Modifier.fillMaxWidth().clickable { onClick() },
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = if (isSelected) ElvoraPrimary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface),
    border = if (isSelected) BorderStroke(2.dp, ElvoraPrimary) else null,
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(modifier = Modifier.padding(20.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(price, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(features, fontSize = 13.sp, color = ElvoraGrayText)
    }
  }
}
