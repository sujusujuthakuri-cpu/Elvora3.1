package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

data class RewardItem(
    val id: Long,
    val title: String,
    val description: String,
    val pointsCost: Int,
    val category: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoyaltyRewardsScreen(viewModel: ElvoraViewModel) {
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val activeCustomer = customers.firstOrNull() ?: com.example.data.CustomerEntity(
        name = "Sita Sharma",
        phone = "9801122334",
        email = "sita@example.com",
        address = "Lazimpat, Kathmandu",
        totalSpending = 4850.0,
        visitsCount = 6
    )

    var pointsBalance by remember { mutableStateOf((activeCustomer.totalSpending / 10.0).toInt().coerceAtLeast(450)) }
    var totalEarned by remember { mutableStateOf(pointsBalance + 120) }
    var totalRedeemed by remember { mutableStateOf(120) }

    val tier = when {
        pointsBalance >= 5000 -> "Platinum VIP"
        pointsBalance >= 1500 -> "Gold Member"
        pointsBalance >= 500 -> "Silver Member"
        else -> "Bronze Member"
    }

    val tierColor = when (tier) {
        "Platinum VIP" -> Color(0xFF673AB7)
        "Gold Member" -> ElvoraGold
        "Silver Member" -> Color(0xFF78909C)
        else -> ElvoraTerracotta
    }

    val nextTierPoints = when {
        pointsBalance >= 5000 -> 5000
        pointsBalance >= 1500 -> 5000
        pointsBalance >= 500 -> 1500
        else -> 500
    }
    val tierProgress = (pointsBalance.toFloat() / nextTierPoints.toFloat()).coerceIn(0f, 1f)

    val rewardsList = listOf(
        RewardItem(1, "Free Signature Cappuccino", "Enjoy a hot, rich barista-crafted cappuccino on your next visit.", 200, "Beverage", Icons.Default.Coffee),
        RewardItem(2, "20% Off Entire Bill", "Valid for dine-in or takeaway orders above Rs. 1,000.", 500, "Discount", Icons.Default.LocalOffer),
        RewardItem(3, "Chef's Special Dessert", "Choose any dessert from our bakery counter on the house.", 350, "Food", Icons.Default.Cake),
        RewardItem(4, "VIP Table Reservation", "Skip the waiting queue with priority VIP table booking.", 800, "Experience", Icons.Default.EventSeat),
        RewardItem(5, "Rs. 500 Cash Voucher", "Instant discount applied directly to your current or next order.", 1000, "Voucher", Icons.Default.CardGiftcard)
    )

    var redemptionMessage by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Customer Loyalty & Rewards", fontWeight = FontWeight.Bold) },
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
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElvoraForest, ElvoraPrimary, ElvoraCharcoal)
                                )
                            )
                            .padding(20.dp)
                            .fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            activeCustomer.name.take(1).uppercase(),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            fontSize = 18.sp
                                        )
                                    }
                                    Column {
                                        Text(activeCustomer.name, fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                                        Text(activeCustomer.phone, fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = tierColor
                                ) {
                                    Text(
                                        tier,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Available Points", fontSize = 11.sp, color = Color.White.copy(alpha = 0.7f))
                                    Text("$pointsBalance PTS", fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = Color.White)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Total Earned: $totalEarned", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                                    Text("Total Redeemed: $totalRedeemed", fontSize = 11.sp, color = Color.White.copy(alpha = 0.8f))
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Tier Progress to Next Level", fontSize = 10.sp, color = Color.White.copy(alpha = 0.8f))
                                    Text("${(tierProgress * 100).toInt()}%", fontSize = 10.sp, color = Color.White.copy(alpha = 0.8f))
                                }
                                LinearProgressIndicator(
                                    progress = { tierProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    color = ElvoraGold,
                                    trackColor = Color.White.copy(alpha = 0.2f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Redeemable Rewards", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
                    Text("Tap to redeem", fontSize = 12.sp, color = ElvoraGrayText)
                }
            }

            items(rewardsList, key = { it.id }) { reward ->
                val canAfford = pointsBalance >= reward.pointsCost
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(14.dp)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (canAfford) ElvoraForest.copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(reward.icon, contentDescription = null, tint = if (canAfford) ElvoraForest else Color.Gray, modifier = Modifier.size(24.dp))
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(reward.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Surface(shape = RoundedCornerShape(4.dp), color = ElvoraPrimary.copy(alpha = 0.12f)) {
                                    Text(reward.category, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                                }
                            }
                            Text(reward.description, fontSize = 12.sp, color = ElvoraGrayText)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("${reward.pointsCost} Points Required", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (canAfford) ElvoraTerracotta else Color.Gray)
                        }

                        Button(
                            onClick = {
                                if (canAfford) {
                                    pointsBalance -= reward.pointsCost
                                    totalRedeemed += reward.pointsCost
                                    redemptionMessage = "Successfully redeemed: ${reward.title}! Show this confirmation to your server."
                                    viewModel.showMessage("Successfully redeemed ${reward.title}!")
                                } else {
                                    viewModel.showMessage("Insufficient points. Earn more by placing orders!")
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (canAfford) ElvoraForest else Color.LightGray
                            ),
                            shape = RoundedCornerShape(8.dp),
                            enabled = canAfford
                        ) {
                            Text("Redeem", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        redemptionMessage?.let { msg ->
            AlertDialog(
                onDismissRequest = { redemptionMessage = null },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = ElvoraForest)
                        Text("Reward Redeemed!", fontWeight = FontWeight.Bold)
                    }
                },
                text = {
                    Text(msg, fontSize = 13.sp, lineHeight = 18.sp)
                },
                confirmButton = {
                    Button(
                        onClick = { redemptionMessage = null },
                        colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest)
                    ) {
                        Text("Awesome")
                    }
                }
            )
        }
    }
}
