package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminScreen(
  viewModel: ElvoraViewModel,
  onBackToDashboard: () -> Unit
) {
  val restaurants by viewModel.allRestaurants.collectAsState()
  val users by viewModel.allUsers.collectAsState()
  var searchQuery by remember { mutableStateOf("") }

  val filteredRestaurants = remember(restaurants, searchQuery) {
    if (searchQuery.isBlank()) restaurants
    else restaurants.filter {
      it.restaurantName.contains(searchQuery, ignoreCase = true) ||
        it.city.contains(searchQuery, ignoreCase = true) ||
        it.subscriptionPlan.contains(searchQuery, ignoreCase = true)
    }
  }

  val activeSubs = restaurants.count { it.subscriptionStatus == "Active" }
  val estMrr = restaurants.filter { it.subscriptionStatus == "Active" }.sumOf {
    when (it.subscriptionPlan) {
      "Standard" -> 2500.0
      "Professional" -> 5000.0
      "Enterprise" -> 10000.0
      else -> 0.0
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("ELVORA Super Admin Panel", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = onBackToDashboard) {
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
        Card(
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
        ) {
          Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
            Text("Platform Owner Control Center", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(modifier = Modifier.height(4.dp))
            Text("Managing multi-tenant restaurant subscriptions & SaaS revenue.", color = Color.LightGray, fontSize = 13.sp)
          }
        }
      }

      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          AdminKpiCard(modifier = Modifier.weight(1f), "Registered Clients", "${users.size}", ElvoraBlue)
          AdminKpiCard(modifier = Modifier.weight(1f), "Restaurants", "${restaurants.size}", ElvoraGreen)
        }
      }

      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          AdminKpiCard(modifier = Modifier.weight(1f), "Active Subs", "$activeSubs", ElvoraYellow)
          AdminKpiCard(modifier = Modifier.weight(1f), "Monthly MRR", "${viewModel.currencySymbol} ${String.format("%,.0f", estMrr)}", ElvoraPrimary)
        }
      }

      item {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search restaurants, city, or plan...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth()
        )
      }

      item {
        Text("Registered Restaurants (${filteredRestaurants.size}) — Tap status to toggle", fontWeight = FontWeight.Bold, fontSize = 15.sp)
      }

      items(filteredRestaurants) { rest ->
        Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
          Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(rest.restaurantName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
              Text("${rest.city} • ${rest.restaurantType} • Plan: ${rest.subscriptionPlan}", fontSize = 12.sp, color = ElvoraGrayText)
            }
            Surface(
              modifier = Modifier.clickable { viewModel.toggleRestaurantStatus(rest) },
              shape = RoundedCornerShape(6.dp),
              color = if (rest.subscriptionStatus == "Active") ElvoraGreen.copy(alpha = 0.15f) else ElvoraPrimary.copy(alpha = 0.15f)
            ) {
              Text(
                rest.subscriptionStatus,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (rest.subscriptionStatus == "Active") ElvoraGreen else ElvoraPrimary
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun AdminKpiCard(modifier: Modifier = Modifier, title: String, value: String, color: Color) {
  Card(modifier = modifier, shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
    Column(modifier = Modifier.padding(16.dp)) {
      Text(title, fontSize = 12.sp, color = ElvoraGrayText)
      Spacer(modifier = Modifier.height(6.dp))
      Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
    }
  }
}
