package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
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
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(viewModel: ElvoraViewModel) {
  var name by remember { mutableStateOf(viewModel.currentUserName) }
  var email by remember { mutableStateOf(viewModel.currentUserEmail) }
  var role by remember { mutableStateOf(viewModel.currentUserRole) }
  var phone by remember { mutableStateOf(viewModel.currentUserPhone) }
  var showQrDialog by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("User Profile & Security", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = { showQrDialog = true }) {
            Icon(Icons.Default.QrCode2, contentDescription = "Business QR")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(
      modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      item {
        Spacer(modifier = Modifier.height(6.dp))
        Box(
          modifier = Modifier.size(80.dp).clip(CircleShape).background(ElvoraPrimary),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.Person, contentDescription = null, tint = Color.White, modifier = Modifier.size(46.dp))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(name, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text("$role • ${viewModel.activeRestaurantName}", fontSize = 13.sp, color = ElvoraGrayText)
      }

      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Personal Information", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = ElvoraPrimary)
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = role, onValueChange = { role = it }, label = { Text("Role & Permissions") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
        }
      }

      item {
        Button(
          onClick = {
            viewModel.updateProfile(name, email, phone, role)
            viewModel.navigateBack()
          },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          shape = RoundedCornerShape(10.dp)
        ) {
          Text("Save Profile Changes", fontWeight = FontWeight.Bold, color = Color.White)
        }
      }

      item {
        Button(
          onClick = { viewModel.navigateTo(ElvoraScreen.Subscription) },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
          shape = RoundedCornerShape(10.dp)
        ) {
          Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = ElvoraGold)
          Spacer(modifier = Modifier.width(8.dp))
          Text("My SaaS Subscription & Invoices", fontWeight = FontWeight.Bold, color = Color.White)
        }
      }

      item {
        OutlinedButton(
          onClick = { viewModel.openSetPasswordModal() },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(10.dp)
        ) {
          Icon(Icons.Default.Lock, contentDescription = null, tint = ElvoraPrimary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Update Account Password", fontWeight = FontWeight.Bold, color = ElvoraPrimary)
        }
      }

      item {
        OutlinedButton(
          onClick = { viewModel.logout() },
          modifier = Modifier.fillMaxWidth().height(48.dp),
          shape = RoundedCornerShape(10.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = ElvoraPrimary)
        ) {
          Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = ElvoraPrimary)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Sign Out", fontWeight = FontWeight.Bold, color = ElvoraPrimary)
        }
      }
    }

    if (showQrDialog) {
      AlertDialog(
        onDismissRequest = { showQrDialog = false },
        title = { Text("Workspace Digital ID", fontWeight = FontWeight.Bold) },
        text = {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            Box(
              modifier = Modifier.size(140.dp).background(ElvoraPrimary.copy(alpha = 0.1f), RoundedCornerShape(16.dp)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Default.QrCode2, contentDescription = "QR Code", tint = ElvoraPrimary, modifier = Modifier.size(110.dp))
            }
            Text(viewModel.activeRestaurantName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("ID: ELVORA-${viewModel.activeRestaurantId} • ${viewModel.activeRestaurantPlan} Plan", fontSize = 12.sp, color = ElvoraGrayText)
          }
        },
        confirmButton = {
          TextButton(onClick = { showQrDialog = false }) { Text("Done") }
        }
      )
    }
  }
}
