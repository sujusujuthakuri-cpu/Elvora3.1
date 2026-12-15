package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  var showFaqDialog by remember { mutableStateOf(false) }
  var showReleaseNotesDialog by remember { mutableStateOf(false) }
  var showFeedbackDialog by remember { mutableStateOf(false) }
  var feedbackText by remember { mutableStateOf("") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Support & Information", fontWeight = FontWeight.Bold) },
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
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("About ELVORA", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            Text("ELVORA (E L V O R A) Restaurant Management System v2.4", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Standard & SaaS POS solution built for modern restaurants, cafes, bakeries, and bars.", fontSize = 13.sp, color = ElvoraGrayText)
          }
        }
      }

      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Support & Help Desk", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            SupportRow(Icons.Default.Email, "Email Support", "support@elvora.com") {
              val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:support@elvora.com")
                putExtra(Intent.EXTRA_SUBJECT, "ELVORA Support Request (${viewModel.activeRestaurantName})")
              }
              try {
                context.startActivity(intent)
              } catch (_: Exception) {
                viewModel.showMessage("Contact us at support@elvora.com")
              }
            }
            HorizontalDivider()
            SupportRow(Icons.Default.Phone, "Helpline (Nepal)", "+977-1-4567890") {
              val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+97714567890"))
              try {
                context.startActivity(intent)
              } catch (_: Exception) {
                viewModel.showMessage("Helpline: +977-1-4567890")
              }
            }
            HorizontalDivider()
            SupportRow(Icons.Default.VideoLibrary, "ELVORA App Video Tour (Nepali Voice)", "Pure Nepali voice narration & app walkthrough") {
                viewModel.navigateTo(ElvoraScreen.NepaliVideoTour)
            }
            HorizontalDivider()
            SupportRow(Icons.Default.Book, "Documentation, FAQs & Tutorials", "View Standard Edition Guide") {
              showFaqDialog = true
            }
            HorizontalDivider()
            SupportRow(Icons.Default.NewReleases, "Release Notes & Updates", "v2.4 — All Standard features active") {
              showReleaseNotesDialog = true
            }
            HorizontalDivider()
            SupportRow(Icons.Default.Feedback, "Send Product Feedback", "Share ideas with the ELVORA team") {
              showFeedbackDialog = true
            }
          }
        }
      }
    }

    if (showFaqDialog) {
      AlertDialog(
        onDismissRequest = { showFaqDialog = false },
        title = { Text("ELVORA Quick Guide & FAQs", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("1. Automatic Recipe Deduction: Link ingredients under Management > Recipe Ingredient Consumption. Marking an order Completed deducts stock automatically.", fontSize = 13.sp)
            Text("2. Smart Low-Stock Alerts: Set minimum thresholds in Inventory. Any item at or below minimum appears in Low-Stock Alerts for 1-tap reorder.", fontSize = 13.sp)
            Text("3. Menu Photo Customization: Tap any dish in Menu Management to upload a photo directly from your gallery.", fontSize = 13.sp)
            Text("4. Shift Handover: Cashiers count drawer cash in Shift Handover to log variance for managers.", fontSize = 13.sp)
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
        title = { Text("ELVORA v2.4 — Up to Date", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Your app is running the latest version (v2.4 Standard & SaaS).", fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = ElvoraGreen)
            Text("• Smart Low-Stock & 1-Tap Reorder\n• Staff Shift Handover & Manager Review\n• Recipe Auto-Deduction Engine\n• Kitchen KDS Delay Alerts\n• Gallery Dish Photos & Table Numbers", fontSize = 13.sp)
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
fun SupportRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 6.dp),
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
