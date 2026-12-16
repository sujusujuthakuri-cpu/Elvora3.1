package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import com.example.R
import com.example.data.StaffEntity
import com.example.location.GoogleMapsLocationHelper
import com.example.ui.components.StaffAvatar
import com.example.ui.components.rememberPhotoPickerController
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import com.example.ui.viewmodel.SaasAuthScreen

@Composable
fun ManageDashboardScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val restaurants by viewModel.allRestaurants.collectAsState()
  var showInviteDialog by remember { mutableStateOf(false) }
  var showSwitchBusinessDialog by remember { mutableStateOf(false) }

  var inviteName by remember { mutableStateOf("") }
  var inviteEmail by remember { mutableStateOf("") }
  var invitePhone by remember { mutableStateOf("") }
  var inviteRole by remember { mutableStateOf("Waiter") }
  var inviteSalary by remember { mutableStateOf("25000") }
  var invitePhotoUrl by remember { mutableStateOf("") }

  val invitePhotoController = rememberPhotoPickerController(
    folder = "staff_photos",
    prefix = "staff",
    onPhotoSelected = { invitePhotoUrl = it },
    onCameraError = { viewModel.showMessage(it) }
  )

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Business Profile Card
    item {
      Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
      ) {
        Column(modifier = Modifier.padding(20.dp).fillMaxWidth()) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
              Image(
                painter = painterResource(id = R.drawable.ic_elvora_logo),
                contentDescription = "ELVORA Logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(48.dp).clip(CircleShape)
              )
              Column {
                Text(viewModel.activeRestaurantName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("${viewModel.activeRestaurantPlan} Edition • Active", color = ElvoraGreen, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
              }
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.DarkGray,
              modifier = Modifier.clickable { showSwitchBusinessDialog = true }
            ) {
              Text("Switch", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
          }
          Spacer(modifier = Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.White.copy(alpha = 0.1f),
              modifier = Modifier.weight(1f).clickable {
                GoogleMapsLocationHelper.openInGoogleMaps(
                  context = context,
                  latitude = viewModel.activeRestaurantLatitude,
                  longitude = viewModel.activeRestaurantLongitude,
                  label = viewModel.activeRestaurantName,
                  customUrl = viewModel.activeRestaurantMapsUrl
                )
              }
            ) {
              Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = "Open Google Maps", tint = Color(0xFF93C5FD), modifier = Modifier.size(15.dp))
                Text(
                  viewModel.activeRestaurantAddress.ifBlank { viewModel.activeRestaurantCity },
                  color = Color.White,
                  fontSize = 11.sp,
                  maxLines = 1
                )
              }
            }
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = Color.White.copy(alpha = 0.1f),
              modifier = Modifier.clickable {
                GoogleMapsLocationHelper.dialPhoneNumber(context, viewModel.activeRestaurantPhone)
              }
            ) {
              Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Icon(Icons.Default.Phone, contentDescription = "Call Number", tint = ElvoraGreen, modifier = Modifier.size(14.dp))
                Text(viewModel.activeRestaurantPhone, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              }
            }
          }
          Spacer(modifier = Modifier.height(12.dp))
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { showInviteDialog = true },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(8.dp)
            ) {
              Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Invite Staff", color = Color.White, fontSize = 13.sp)
            }
            OutlinedButton(
              onClick = { viewModel.navigateTo(ElvoraScreen.Settings) },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              shape = RoundedCornerShape(8.dp)
            ) {
              Icon(Icons.Default.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Settings", color = Color.White, fontSize = 13.sp)
            }
          }
        }
      }
    }

    // Management Sections
    item {
      Text("Management Modules", fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ManagementSectionCard("My Location, Number & Google Map", Icons.Default.LocationOn, Color(0xFF1A73E8)) {
          viewModel.navigateTo(ElvoraScreen.Settings)
        }
        ManagementSectionCard("Multi-Device Access & Share Link", Icons.Default.Share, ElvoraGreen) {
          viewModel.navigateTo(ElvoraScreen.MultiDeviceShare)
        }
        ManagementSectionCard("Table & Order Notification Sounds", Icons.AutoMirrored.Filled.VolumeUp, ElvoraPrimary) {
          viewModel.navigateTo(ElvoraScreen.SoundSettings)
        }
        ManagementSectionCard("Digital QR Menu & Ordering Hub", Icons.Default.QrCode2, ElvoraPrimary) {
          viewModel.selectedQrTableNumberFilter = null
          viewModel.navigateTo(ElvoraScreen.QrMenuHub)
        }
        ManagementSectionCard("Customer Digital Menu Preview", Icons.Default.PhoneAndroid, ElvoraGold) {
          viewModel.navigateTo(ElvoraScreen.CustomerMenuPreview)
        }
        ManagementSectionCard("Menu & Photo Customization", Icons.Default.RestaurantMenu, ElvoraPrimary) {
          viewModel.navigateTo(ElvoraScreen.Menu)
        }
        ManagementSectionCard("Table & Space Management", Icons.Default.TableRestaurant, ElvoraBlue) {
          viewModel.navigateTo(ElvoraScreen.Tables)
        }
        ManagementSectionCard("Finance & P&L Management", Icons.Default.AttachMoney, ElvoraGreen, isLocked = true) {
          viewModel.navigateTo(ElvoraScreen.Finance)
        }
        ManagementSectionCard("Inventory & Stock Management", Icons.Default.Inventory2, ElvoraYellow) {
          viewModel.navigateTo(ElvoraScreen.Inventory)
        }
        ManagementSectionCard("Smart Low-Stock & Reorder", Icons.Default.Warning, ElvoraPrimary) {
          viewModel.navigateTo(ElvoraScreen.LowStock)
        }
        ManagementSectionCard("Staff Shift Handover & Cash Closing", Icons.Default.LockClock, ElvoraGreen) {
          viewModel.navigateTo(ElvoraScreen.ShiftClosing)
        }
        ManagementSectionCard("Recipe Ingredient Consumption", Icons.Default.Receipt, ElvoraBlue, isLocked = true) {
          viewModel.navigateTo(ElvoraScreen.Recipes)
        }
        ManagementSectionCard("Food Waste & Expiry Tracker", Icons.Default.DeleteSweep, ElvoraYellow, isLocked = true) {
          viewModel.navigateTo(ElvoraScreen.WasteTracker)
        }
        ManagementSectionCard("Kitchen Display System (KDS)", Icons.Default.Kitchen, ElvoraPurple) {
          viewModel.navigateTo(ElvoraScreen.KDS)
        }
        ManagementSectionCard("Staff & Payroll Management", Icons.Default.Badge, ElvoraGreen) {
          viewModel.navigateTo(ElvoraScreen.Staff)
        }
        ManagementSectionCard("Customer Directory", Icons.Default.People, ElvoraBlue) {
          viewModel.navigateTo(ElvoraScreen.Customers)
        }
        ManagementSectionCard("Reports & Analytics", Icons.Default.BarChart, ElvoraBlue, isLocked = true) {
          viewModel.navigateTo(ElvoraScreen.Reports)
        }
        ManagementSectionCard("User Profile & Security", Icons.Default.Person, ElvoraPurple) {
          viewModel.navigateTo(ElvoraScreen.Profile)
        }
        ManagementSectionCard("Support & FAQs", Icons.Default.Help, ElvoraCharcoal) {
          viewModel.navigateTo(ElvoraScreen.Support)
        }
        ManagementSectionCard("My SaaS Subscription", Icons.Default.WorkspacePremium, ElvoraGold) {
          viewModel.navigateTo(ElvoraScreen.Subscription)
        }
        if (viewModel.isSuperAdmin) {
          ManagementSectionCard("SaaS Super Admin Console", Icons.Default.AdminPanelSettings, ElvoraPrimary) {
            viewModel.navigateSaas(SaasAuthScreen.SuperAdmin)
          }
        }
        ManagementSectionCard("Sign Out", Icons.AutoMirrored.Filled.ExitToApp, ElvoraPrimary) {
          viewModel.logout()
        }
      }
    }
  }

  if (showInviteDialog) {
    AlertDialog(
      onDismissRequest = { showInviteDialog = false },
      title = { Text("Add Staff Member & Photo", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StaffAvatar(
              photoUrl = invitePhotoUrl,
              name = inviteName.ifBlank { "Staff" },
              role = inviteRole,
              modifier = Modifier.size(56.dp).clip(CircleShape)
            )
            OutlinedButton(onClick = { invitePhotoController.launchCamera() }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Camera", fontSize = 11.sp)
            }
            OutlinedButton(onClick = { invitePhotoController.launchGallery() }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("Gallery", fontSize = 11.sp)
            }
          }
          OutlinedTextField(value = inviteName, onValueChange = { inviteName = it }, label = { Text("Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = inviteSalary, onValueChange = { inviteSalary = it }, label = { Text("Monthly Salary (${viewModel.currencySymbol})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = inviteEmail, onValueChange = { inviteEmail = it }, label = { Text("Staff Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          OutlinedTextField(value = invitePhone, onValueChange = { invitePhone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          Text("Assign Role", fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Waiter", "Cashier", "Chef", "Manager").forEach { r ->
              FilterChip(selected = inviteRole == r, onClick = { inviteRole = r }, label = { Text(r, fontSize = 11.sp) })
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            if (inviteName.isNotBlank() && inviteEmail.isNotBlank()) {
              viewModel.addStaff(
                StaffEntity(
                  name = inviteName.trim(),
                  role = inviteRole,
                  phone = invitePhone.trim().ifBlank { "9800000000" },
                  email = inviteEmail.trim(),
                  salary = inviteSalary.toDoubleOrNull() ?: 25000.0,
                  photoUrl = invitePhotoUrl
                )
              )
              inviteName = ""
              inviteEmail = ""
              invitePhone = ""
              inviteSalary = "25000"
              invitePhotoUrl = ""
              showInviteDialog = false
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          enabled = inviteName.isNotBlank() && inviteEmail.isNotBlank()
        ) {
          Text("Add Staff", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { showInviteDialog = false }) { Text("Cancel") }
      }
    )
  }

  if (showSwitchBusinessDialog) {
    AlertDialog(
      onDismissRequest = { showSwitchBusinessDialog = false },
      title = { Text("Switch Restaurant Workspace", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (restaurants.isEmpty()) {
            Text(viewModel.activeRestaurantName, fontWeight = FontWeight.SemiBold)
          } else {
            restaurants.forEach { rest ->
              val isActive = rest.id == viewModel.activeRestaurantId
              Card(
                modifier = Modifier.fillMaxWidth().clickable {
                  viewModel.switchRestaurant(rest)
                  showSwitchBusinessDialog = false
                },
                colors = CardDefaults.cardColors(
                  containerColor = if (isActive) ElvoraPrimary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                )
              ) {
                Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  Column {
                    Text(rest.restaurantName, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("${rest.city} • ${rest.subscriptionPlan}", fontSize = 12.sp, color = ElvoraGrayText)
                  }
                  if (isActive) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Active", tint = ElvoraPrimary)
                  }
                }
              }
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = {
          showSwitchBusinessDialog = false
          viewModel.navigateSaas(SaasAuthScreen.RestaurantRegistration)
        }) {
          Text("+ Register New Branch", color = ElvoraPrimary, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSwitchBusinessDialog = false }) { Text("Close") }
      }
    )
  }
}

@Composable
fun ManagementSectionCard(
  title: String,
  icon: ImageVector,
  color: Color,
  isLocked: Boolean = false,
  onClick: () -> Unit
) {
  Card(
    modifier = Modifier.fillMaxWidth().clickable { onClick() },
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(
      containerColor = if (isLocked) MaterialTheme.colorScheme.surface.copy(alpha = 0.75f) else MaterialTheme.colorScheme.surface
    ),
    elevation = CardDefaults.cardElevation(defaultElevation = if (isLocked) 1.dp else 1.dp)
  ) {
    Row(
      modifier = Modifier.padding(16.dp).fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (isLocked) Color.Gray.copy(alpha = 0.15f) else color.copy(alpha = 0.15f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            if (isLocked) Icons.Default.Lock else icon,
            contentDescription = title,
            tint = if (isLocked) Color.Gray else color,
            modifier = Modifier.size(22.dp)
          )
        }
        Column {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              title,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp,
              color = if (isLocked) Color.DarkGray else MaterialTheme.colorScheme.onSurface
            )
            if (isLocked) {
              Text("🔒", fontSize = 12.sp)
            }
          }
          if (isLocked) {
            Text("Coming Soon • Advanced Plan (Locked)", fontSize = 11.sp, color = Color.Gray, fontWeight = FontWeight.SemiBold)
          }
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (isLocked) {
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = Color.Gray.copy(alpha = 0.15f)
          ) {
            Text(
              "LOCKED",
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              color = Color.DarkGray
            )
          }
        }
        Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ElvoraGrayText)
      }
    }
  }
}
