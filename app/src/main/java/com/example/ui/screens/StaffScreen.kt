package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.StaffEntity
import com.example.ui.components.FullPhotoViewerDialog
import com.example.ui.components.StaffAvatar
import com.example.ui.components.rememberPhotoPickerController
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffScreen(viewModel: ElvoraViewModel) {
  val staffList by viewModel.staffList.collectAsStateWithLifecycle()
  val curr = viewModel.currencySymbol

  var searchQuery by remember { mutableStateOf("") }
  var showPhotoGalleryMode by remember { mutableStateOf(false) }
  var previewingStaff by remember { mutableStateOf<StaffEntity?>(null) }
  var showDialog by remember { mutableStateOf(false) }
  var editingStaff by remember { mutableStateOf<StaffEntity?>(null) }

  var name by remember { mutableStateOf("") }
  var role by remember { mutableStateOf("Waiter") }
  var phone by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var salary by remember { mutableStateOf("25000") }
  var attendance by remember { mutableStateOf("Present") }
  var photoUrl by remember { mutableStateOf("") }

  val photoController = rememberPhotoPickerController(
    folder = "staff_photos",
    prefix = "staff",
    onPhotoSelected = { savedUri -> photoUrl = savedUri },
    onCameraError = { msg -> viewModel.showMessage(msg) }
  )

  fun openAdd() {
    editingStaff = null
    name = ""
    role = "Waiter"
    phone = ""
    email = ""
    salary = "25000"
    attendance = "Present"
    photoUrl = ""
    showDialog = true
  }

  fun openEdit(s: StaffEntity) {
    editingStaff = s
    name = s.name
    role = s.role
    phone = s.phone
    email = s.email
    salary = s.salary.toString().removeSuffix(".0")
    attendance = s.attendance
    photoUrl = s.photoUrl
    showDialog = true
  }

  val filtered = remember(staffList, searchQuery) {
    if (searchQuery.isBlank()) staffList
    else staffList.filter {
      it.name.contains(searchQuery, ignoreCase = true) ||
        it.role.contains(searchQuery, ignoreCase = true) ||
        it.phone.contains(searchQuery, ignoreCase = true)
    }
  }

  val totalMonthlyPayroll = remember(staffList) { staffList.sumOf { it.salary } }
  val presentCount = remember(staffList) { staffList.count { it.attendance == "Present" } }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Staff, Photos & Salary", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(
            onClick = { viewModel.navigateTo(ElvoraScreen.MultiDeviceShare) },
            modifier = Modifier.testTag("staff_multi_device_share_button")
          ) {
            Icon(
              imageVector = Icons.Default.Devices,
              contentDescription = "Multi-Device Access & Share",
              tint = ElvoraGreen
            )
          }
          IconButton(
            onClick = { showPhotoGalleryMode = !showPhotoGalleryMode },
            modifier = Modifier.testTag("toggle_staff_photos_view")
          ) {
            Icon(
              imageVector = if (showPhotoGalleryMode) Icons.Default.ViewList else Icons.Default.GridView,
              contentDescription = if (showPhotoGalleryMode) "List View" else "Show All Photos",
              tint = ElvoraPrimary
            )
          }
          Button(
            onClick = { openAdd() },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 12.dp).testTag("add_staff_button")
          ) {
            Icon(Icons.Default.PersonAdd, contentDescription = "Add Staff", tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add", color = Color.White, fontSize = 13.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
      // Payroll & Photos Summary Card
      Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal),
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(14.dp).fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column {
            Text("Monthly Staff Payroll", fontSize = 11.sp, color = Color.LightGray)
            Text(
              "$curr ${String.format("%,.0f", totalMonthlyPayroll)}/mo",
              fontSize = 19.sp,
              fontWeight = FontWeight.Bold,
              color = Color.White
            )
            Text(
              "${staffList.size} staff • $presentCount present • ${staffList.count { it.photoUrl.isNotBlank() }} with photo",
              fontSize = 11.sp,
              color = Color.LightGray
            )
          }
          FilledTonalButton(
            onClick = { showPhotoGalleryMode = !showPhotoGalleryMode },
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("staff_show_all_photos_btn")
          ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(if (showPhotoGalleryMode) "List View" else "All Photos", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search staff by name, role or phone...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Staff") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      )
      Spacer(modifier = Modifier.height(10.dp))

      if (filtered.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("No staff found. Tap Add to add a team member with photo & salary.", color = ElvoraGrayText)
        }
      } else if (showPhotoGalleryMode) {
        // Show All Staff Photos + Salary Grid
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 152.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize()
        ) {
          items(filtered, key = { it.id }) { staff ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
              modifier = Modifier.clickable { previewingStaff = staff }
            ) {
              Column {
                Box(modifier = Modifier.fillMaxWidth().height(144.dp)) {
                  StaffAvatar(
                    photoUrl = staff.photoUrl,
                    name = staff.name,
                    role = staff.role,
                    initialsFontSize = 32,
                    modifier = Modifier.fillMaxSize()
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                  ) {
                    Text(
                      "$curr ${String.format("%,.0f", staff.salary)}/mo",
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp
                    )
                  }
                  IconButton(
                    onClick = { openEdit(staff) },
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(6.dp)
                      .size(30.dp)
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.9f))
                  ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Staff", tint = ElvoraBlue, modifier = Modifier.size(16.dp))
                  }
                }
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(staff.name, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("${staff.role} • ${staff.attendance}", fontSize = 11.sp, color = ElvoraGrayText)
                }
              }
            }
          }
        }
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          // Horizontal All Staff Photos & Salary Strip
          if (filtered.isNotEmpty()) {
            item {
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Team Photos & Salary", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraGrayText)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                  items(filtered, key = { "strip_${it.id}" }) { staff ->
                    Card(
                      shape = RoundedCornerShape(12.dp),
                      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                      modifier = Modifier
                        .width(108.dp)
                        .clickable { previewingStaff = staff }
                    ) {
                      Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        StaffAvatar(
                          photoUrl = staff.photoUrl,
                          name = staff.name,
                          role = staff.role,
                          initialsFontSize = 20,
                          modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, ElvoraPrimary.copy(alpha = 0.4f), CircleShape)
                        )
                        Text(staff.name, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("$curr ${String.format("%,.0f", staff.salary)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraGreen)
                      }
                    }
                  }
                }
              }
            }
          }

          items(filtered, key = { it.id }) { staff ->
            Card(
              modifier = Modifier.clickable { openEdit(staff) }.testTag("staff_card_${staff.id}"),
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  StaffAvatar(
                    photoUrl = staff.photoUrl,
                    name = staff.name,
                    role = staff.role,
                    initialsFontSize = 22,
                    modifier = Modifier
                      .size(66.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .border(1.dp, ElvoraBorderColor, RoundedCornerShape(14.dp))
                      .clickable { previewingStaff = staff }
                  )

                  Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                      Text(staff.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                      Surface(shape = RoundedCornerShape(4.dp), color = ElvoraBlue.copy(alpha = 0.15f)) {
                        Text(staff.role, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraBlue)
                      }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("${staff.phone}${if (staff.email.isNotBlank()) " • ${staff.email}" else ""}", fontSize = 12.sp, color = ElvoraGrayText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                      Surface(shape = RoundedCornerShape(6.dp), color = ElvoraGreen.copy(alpha = 0.14f)) {
                        Text(
                          "Salary: $curr ${String.format("%,.0f", staff.salary)}/mo",
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                          fontSize = 12.sp,
                          fontWeight = FontWeight.Bold,
                          color = ElvoraGreen
                        )
                      }
                      Text(
                        staff.attendance,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (staff.attendance == "Present") ElvoraGreen else ElvoraYellow
                      )
                    }
                  }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                  OutlinedButton(
                    onClick = {
                      val nextAtt = if (staff.attendance == "Present") "On Leave" else "Present"
                      val nextStatus = if (nextAtt == "Present") "Active" else "On Leave"
                      viewModel.updateStaff(staff.copy(attendance = nextAtt, status = nextStatus))
                    },
                    modifier = Modifier.height(34.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                  ) {
                    Text(if (staff.attendance == "Present") "Mark Leave" else "Mark Present", fontSize = 11.sp)
                  }

                  Row {
                    IconButton(onClick = { openEdit(staff) }, modifier = Modifier.size(36.dp)) {
                      Icon(Icons.Default.Edit, contentDescription = "Edit Staff", tint = ElvoraBlue, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.deleteStaff(staff) }, modifier = Modifier.size(36.dp)) {
                      Icon(Icons.Default.Delete, contentDescription = "Delete Staff", tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    previewingStaff?.let { s ->
      FullPhotoViewerDialog(
        title = s.name,
        subtitle = "${s.role} • ${s.phone} • ${s.attendance}",
        badgeText = "Salary: $curr ${String.format("%,.0f", s.salary)}/mo",
        imageUrl = s.photoUrl,
        isStaff = true,
        staffRole = s.role,
        onEditClick = { openEdit(s) },
        onDismiss = { previewingStaff = null }
      )
    }

    if (showDialog) {
      AlertDialog(
        onDismissRequest = { showDialog = false },
        title = { Text(if (editingStaff == null) "Add Staff & Photo" else "Edit Staff, Photo & Salary", fontWeight = FontWeight.Bold) },
        text = {
          Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // Staff Photo Picker + Camera Capture
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              StaffAvatar(
                photoUrl = photoUrl,
                name = name.ifBlank { "Staff" },
                role = role,
                initialsFontSize = 24,
                modifier = Modifier
                  .size(72.dp)
                  .clip(CircleShape)
                  .border(1.5.dp, ElvoraPrimary.copy(alpha = 0.4f), CircleShape)
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Button(
                    onClick = { photoController.launchCamera() },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("staff_camera_photo_button")
                  ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Camera Photo", tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Camera", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                  }
                  OutlinedButton(
                    onClick = { photoController.launchGallery() },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("staff_gallery_photo_button")
                  ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery Photo", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Gallery", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                }
                if (photoUrl.isNotBlank()) {
                  TextButton(
                    onClick = { photoUrl = "" },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.height(26.dp)
                  ) {
                    Text("Remove Photo", fontSize = 11.sp, color = ElvoraPrimary)
                  }
                }
              }
            }

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Staff Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Text("Role", fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(listOf("Chef", "Waiter", "Cashier", "Manager", "Bartender")) { r ->
                FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r, fontSize = 11.sp) })
              }
            }

            OutlinedTextField(value = salary, onValueChange = { salary = it }, label = { Text("Monthly Salary ($curr)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              listOf("Present", "On Leave").forEach { att ->
                FilterChip(selected = attendance == att, onClick = { attendance = att }, label = { Text(att, fontSize = 11.sp) })
              }
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (name.isNotBlank()) {
                val target = editingStaff
                val parsedSal = salary.toDoubleOrNull() ?: 25000.0
                val nextStatus = if (attendance == "Present") "Active" else "On Leave"
                if (target == null) {
                  viewModel.addStaff(
                    StaffEntity(
                      name = name.trim(),
                      role = role,
                      phone = phone.trim(),
                      email = email.trim(),
                      status = nextStatus,
                      salary = parsedSal,
                      attendance = attendance,
                      photoUrl = photoUrl
                    )
                  )
                } else {
                  viewModel.updateStaff(
                    target.copy(
                      name = name.trim(),
                      role = role,
                      phone = phone.trim(),
                      email = email.trim(),
                      status = nextStatus,
                      salary = parsedSal,
                      attendance = attendance,
                      photoUrl = photoUrl
                    )
                  )
                }
                showDialog = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
          ) {
            Text(if (editingStaff == null) "Add Staff" else "Save Changes", color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { showDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}
