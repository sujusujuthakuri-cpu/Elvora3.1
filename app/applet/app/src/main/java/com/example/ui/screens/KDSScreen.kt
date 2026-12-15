package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KDSScreen(viewModel: ElvoraViewModel) {
    val orders by viewModel.orders.collectAsStateWithLifecycle()
    val soundSettings by viewModel.soundSettings.collectAsStateWithLifecycle()

    var selectedStation by remember { mutableStateOf("All Stations") }
    var selectedTab by remember { mutableStateOf("Active / KOT") }

    val stations = listOf("All Stations", "Main Kitchen", "Bar", "Bakery", "Grill")
    val tabs = listOf("Active / KOT", "Preparing", "Ready", "Completed")

    val filteredOrders = remember(orders, selectedStation, selectedTab) {
        orders.filter { order ->
            val matchesTab = when (selectedTab) {
                "Active / KOT" -> order.status == "Active" || order.status == "KOT"
                "Preparing" -> order.status == "Preparing"
                "Ready" -> order.status == "Ready"
                "Completed" -> order.status == "Completed"
                else -> true
            }
            // Station simulated matching based on items summary or station type
            val matchesStation = if (selectedStation == "All Stations") true else {
                when (selectedStation) {
                    "Bar" -> order.itemsSummary.contains("Coffee", true) || order.itemsSummary.contains("Beverage", true) || order.itemsSummary.contains("Mojito", true)
                    "Bakery" -> order.itemsSummary.contains("Momo", true) || order.itemsSummary.contains("Cake", true) || order.itemsSummary.contains("Pastry", true)
                    "Grill" -> order.itemsSummary.contains("Tandoori", true) || order.itemsSummary.contains("Burger", true) || order.itemsSummary.contains("Sizzler", true)
                    else -> true
                }
            }
            matchesTab && matchesStation
        }.sortedBy { it.timestamp }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kitchen Display System (KDS)", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (!soundSettings.soundSystemEnabled) viewModel.enableSoundSystem()
                            else viewModel.navigateTo(ElvoraScreen.SoundSettings)
                        }
                    ) {
                        Icon(
                            if (soundSettings.soundSystemEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.VolumeOff,
                            contentDescription = "Order Sound",
                            tint = if (soundSettings.soundSystemEnabled) ElvoraGreen else ElvoraPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            if (soundSettings.soundSystemEnabled) "Chime On" else "Enable Sound",
                            color = if (soundSettings.soundSystemEnabled) ElvoraGreen else ElvoraPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            // Station Routing Chips Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stations.forEach { station ->
                        val isSelected = selectedStation == station
                        FilterChip(
                            selected = isSelected,
                            onClick = { selectedStation = station },
                            label = { Text(station, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            // Tabs Bar
            ScrollableTabRow(
                selectedTabIndex = tabs.indexOf(selectedTab),
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = ElvoraPrimary
            ) {
                tabs.forEachIndexed { index, tab ->
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(tab, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            // Orders List
            if (filteredOrders.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Kitchen, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("No orders in '$selectedTab' for $selectedStation", color = ElvoraGrayText, fontSize = 15.sp)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredOrders, key = { it.id }) { order ->
                        val elapsedMinutes = ((System.currentTimeMillis() - order.timestamp) / 60000).toInt().coerceAtLeast(0)
                        val expectedPrep = order.prepDurationMinutes.coerceAtLeast(10)
                        val isDelayed = elapsedMinutes > expectedPrep

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isDelayed) ElvoraPrimary.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(order.orderNumber, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Surface(shape = RoundedCornerShape(6.dp), color = ElvoraPrimary.copy(alpha = 0.15f)) {
                                            Text(order.tableName, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                                        }
                                        Surface(shape = RoundedCornerShape(6.dp), color = ElvoraForest.copy(alpha = 0.15f)) {
                                            Text(order.orderType, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ElvoraForest)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (isDelayed) {
                                            Surface(shape = RoundedCornerShape(6.dp), color = ElvoraPrimary) {
                                                Text("DELAYED (${elapsedMinutes}m)", modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = when (order.status) {
                                                "Ready" -> ElvoraGreen.copy(alpha = 0.15f)
                                                "Preparing" -> ElvoraGold.copy(alpha = 0.15f)
                                                "Completed" -> Color.Gray.copy(alpha = 0.15f)
                                                else -> ElvoraYellow.copy(alpha = 0.15f)
                                            }
                                        ) {
                                            Text(
                                                order.status,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = when (order.status) {
                                                    "Ready" -> ElvoraGreen
                                                    "Preparing" -> ElvoraGold
                                                    "Completed" -> Color.Gray
                                                    else -> ElvoraYellow
                                                }
                                            )
                                        }
                                    }
                                }

                                Text("Elapsed: $elapsedMinutes mins (Expected: ${expectedPrep}m)", fontSize = 13.sp, color = if (isDelayed) ElvoraPrimary else ElvoraGrayText, fontWeight = FontWeight.SemiBold)
                                Text(order.itemsSummary, fontSize = 15.sp, fontWeight = FontWeight.Bold)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    when (order.status) {
                                        "Active", "KOT" -> {
                                            Button(
                                                onClick = { viewModel.updateOrderPrepStatus(order, "Preparing") },
                                                colors = ButtonDefaults.buttonColors(containerColor = ElvoraGold),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.HourglassTop, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Start Prep", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        "Preparing" -> {
                                            Button(
                                                onClick = { viewModel.updateOrderPrepStatus(order, "Ready") },
                                                colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Mark Ready", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        "Ready" -> {
                                            Button(
                                                onClick = { viewModel.updateOrderStatusWithRecipeDeduction(order, "Completed") },
                                                colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Icon(Icons.Default.DoneAll, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Serve & Complete", color = Color.White, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        else -> {
                                            Text("Order Completed", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ElvoraGrayText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
