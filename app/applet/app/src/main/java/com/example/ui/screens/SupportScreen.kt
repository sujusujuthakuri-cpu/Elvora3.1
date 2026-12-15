package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

data class SupportAgent(
    val id: Long,
    val name: String,
    val role: String,
    val phone: String,
    val whatsapp: String,
    val email: String,
    val isOnline: Boolean,
    val department: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportScreen(viewModel: ElvoraViewModel) {
    val context = LocalContext.current
    var showAddAgentDialog by remember { mutableStateOf(false) }
    var showFaqDialog by remember { mutableStateOf(false) }
    var showReleaseNotesDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var feedbackText by remember { mutableStateOf("") }

    var agentsList = remember {
        mutableStateListOf(
            SupportAgent(1, "Aayush Bishwakarma", "Senior Technical Specialist", "+9779841234567", "+9779841234567", "aayush@elvora.com", true, "Technical Support"),
            SupportAgent(2, "Pooja Shrestha", "Customer Success Lead", "+9779813445566", "+9779813445566", "pooja@elvora.com", true, "Onboarding & Billing"),
            SupportAgent(3, "Sujan Maharjan", "Enterprise Sales Director", "+9779851099887", "+9779851099887", "sujan@elvora.com", true, "Sales & Partnerships"),
            SupportAgent(4, "Kriti Thapa", "Hardware & KDS Specialist", "+9779801122334", "+9779801122334", "kriti@elvora.com", false, "Hardware Setup")
        )
    }

    var newName by remember { mutableStateOf("") }
    var newRole by remember { mutableStateOf("") }
    var newPhone by remember { mutableStateOf("") }
    var newDept by remember { mutableStateOf("Technical Support") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ELVORA Support Center", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddAgentDialog = true }) {
                        Icon(Icons.Default.PersonAdd, contentDescription = "Add Agent", tint = ElvoraPrimary)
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
            // Header Banner Card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(ElvoraPrimary, ElvoraForest, ElvoraCharcoal)
                                )
                            )
                            .padding(20.dp)
                            .fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    "24/7 Dedicated Support",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            Text("We're Here to Help You", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, color = Color.White)
                            Text("Get instant assistance via WhatsApp, direct telephone helpline, or connect with our sales and technical specialists.", fontSize = 13.sp, color = Color.White.copy(alpha = 0.9.toFloat()))
                        }
                    }
                }
            }

            // Quick Help Actions
            item {
                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Quick Assistance", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
                        SupportRow(Icons.Default.Book, "Documentation, FAQs & Tutorials", "View Standard Edition & QR Menu Guide") {
                            showFaqDialog = true
                        }
                        HorizontalDivider()
                        SupportRow(Icons.Default.NewReleases, "Release Notes & Updates", "v2.5 — Support Center, KDS & Loyalty Active") {
                            showReleaseNotesDialog = true
                        }
                        HorizontalDivider()
                        SupportRow(Icons.Default.Feedback, "Send Product Feedback", "Share ideas with the ELVORA team") {
                            showFeedbackDialog = true
                        }
                    }
                }
            }

            // Support Agents & Sales Team Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Support & Sales Experts", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
                    Text("${agentsList.size} Available", fontSize = 12.sp, color = ElvoraGrayText)
                }
            }

            // Agents Cards
            items(agentsList, key = { it.id }) { agent ->
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(ElvoraForest.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        agent.name.take(1).uppercase(),
                                        fontWeight = FontWeight.Bold,
                                        color = ElvoraForest,
                                        fontSize = 18.sp
                                    )
                                }
                                Column {
                                    Text(agent.name, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                    Text(agent.role, fontSize = 12.sp, color = ElvoraGrayText)
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (agent.isOnline) ElvoraGreen.copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    if (agent.isOnline) "Online" else "Away",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (agent.isOnline) ElvoraGreen else Color.Gray
                                )
                            }
                        }

                        Text("Department: ${agent.department}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraPrimary)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // WhatsApp Button (Green)
                            Button(
                                onClick = {
                                    val waUrl = "https://wa.me/${agent.whatsapp.replace("+", "")}?text=Hello%20${agent.name},%20I%20need%20assistance%20with%20ELVORA%20Cafe%20Management."
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(waUrl))
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        viewModel.showMessage("WhatsApp contact: ${agent.whatsapp}")
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Icon(Icons.Default.Chat, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("WhatsApp", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }

                            // Telephone Call Button
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${agent.phone}"))
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        viewModel.showMessage("Call: ${agent.phone}")
                                    }
                                },
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(40.dp)
                            ) {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Call", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Add Agent Dialog
        if (showAddAgentDialog) {
            AlertDialog(
                onDismissRequest = { showAddAgentDialog = false },
                title = { Text("Add Support or Sales Contact", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Agent Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newRole,
                            onValueChange = { newRole = it },
                            label = { Text("Role / Title") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = newPhone,
                            onValueChange = { newPhone = it },
                            label = { Text("Phone / WhatsApp Number") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (newName.isNotBlank() && newPhone.isNotBlank()) {
                                agentsList.add(
                                    SupportAgent(
                                        id = (agentsList.maxOfOrNull { it.id } ?: 0L) + 1L,
                                        name = newName,
                                        role = newRole.ifBlank { "Support Specialist" },
                                        phone = newPhone,
                                        whatsapp = newPhone,
                                        email = "support@elvora.com",
                                        isOnline = true,
                                        department = "Technical Support"
                                    )
                                )
                                newName = ""
                                newRole = ""
                                newPhone = ""
                                showAddAgentDialog = false
                                viewModel.showMessage("New support contact added successfully.")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
                    ) {
                        Text("Add Contact", color = Color.White)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showAddAgentDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showFaqDialog) {
            AlertDialog(
                onDismissRequest = { showFaqDialog = false },
                title = { Text("ELVORA Quick Guide & FAQs", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("1. Digital QR Menu: Generate printable standalone table QR codes from Management > QR Codes. Customers scan with phone camera to open the menu in Chrome instantly without login.", fontSize = 13.sp)
                        Text("2. Kitchen Display System (KDS): Orders flow in real-time across stations (Main Kitchen, Bar, Bakery, Grill) with delay timer alerts and audio chimes.", fontSize = 13.sp)
                        Text("3. Customer Loyalty & Rewards: Customers earn points on every order to redeem for free beverages, discounts, and VIP reservations.", fontSize = 13.sp)
                        Text("4. Support Center: Connect instantly via WhatsApp or phone with our 24/7 technical and sales team.", fontSize = 13.sp)
                    }
                },
                confirmButton = {
                    Button(onClick = { showFaqDialog = false }, colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)) {
                        Text("Got it", color = Color.White)
                    }
                }
            )
        }

        if (showReleaseNotesDialog) {
            AlertDialog(
                onDismissRequest = { showReleaseNotesDialog = false },
                title = { Text("ELVORA v2.5 — Up to Date", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Your app is running the latest version (v2.5 Professional SaaS).", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ElvoraGreen)
                        Text("• ELVORA Support Center with WhatsApp & Phone Hub\n• Customer Loyalty & Tier Rewards System\n• Multi-Station Kitchen Display System (KDS)\n• Professional QR Table & Menu Ordering", fontSize = 13.sp)
                    }
                },
                confirmButton = { TextButton(onClick = { showReleaseNotesDialog = false }) { Text("Close") } }
            )
        }

        if (showFeedbackDialog) {
            AlertDialog(
                onDismissRequest = { showFeedbackDialog = false },
                title = { Text("Send Feedback", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = feedbackText,
                        onValueChange = { feedbackText = it },
                        label = { Text("How can we improve ELVORA?") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (feedbackText.isNotBlank()) {
                                feedbackText = ""
                                showFeedbackDialog = false
                                viewModel.showMessage("Thank you! Your feedback has been submitted.")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                        enabled = feedbackText.isNotBlank()
                    ) { Text("Submit", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { showFeedbackDialog = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
fun SupportRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = title, tint = ElvoraPrimary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(subtitle, fontSize = 13.sp, color = ElvoraGrayText)
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
    }
}
