package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.ElvoraScreen
import androidx.compose.ui.unit.sp
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.qr.QrCodeGenerator
import com.example.data.TableEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableManagementScreen(viewModel: ElvoraViewModel) {
  val context = LocalContext.current
  val tables by viewModel.tables.collectAsStateWithLifecycle()
  var selectedArea by remember { mutableStateOf("All") }

  var showTableDialog by remember { mutableStateOf(false) }
  var editingTable by remember { mutableStateOf<TableEntity?>(null) }
  var selectedTableForQr by remember { mutableStateOf<TableEntity?>(null) }

  var tableNumberInput by remember { mutableStateOf("") }
  var tableNameInput by remember { mutableStateOf("") }
  var capacityInput by remember { mutableStateOf("4") }
  var areaInput by remember { mutableStateOf("Main Hall") }
  var statusInput by remember { mutableStateOf("Available") }

  val areas = remember(tables) {
    listOf("All") + tables.map { it.area.ifBlank { "Main Hall" } }.distinct()
  }

  val filteredTables = remember(tables, selectedArea) {
    if (selectedArea == "All") tables else tables.filter { it.area.ifBlank { "Main Hall" } == selectedArea }
  }

  fun openAddDialog() {
    editingTable = null
    val nextNum = tables.size + 1
    tableNumberInput = "T-%02d".format(nextNum)
    tableNameInput = "Table $nextNum"
    capacityInput = "4"
    areaInput = if (selectedArea == "All") "Main Hall" else selectedArea
    statusInput = "Available"
    showTableDialog = true
  }

  fun openEditDialog(table: TableEntity) {
    editingTable = table
    tableNumberInput = table.tableNumber.ifBlank { "T-${table.id}" }
    tableNameInput = table.tableName
    capacityInput = table.capacity.toString()
    areaInput = table.area.ifBlank { "Main Hall" }
    statusInput = table.status
    showTableDialog = true
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Table Management", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          OutlinedButton(
            onClick = { viewModel.navigateTo(ElvoraScreen.QrMenuHub) },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 8.dp).testTag("qr_menu_hub_button")
          ) {
            Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("QR QRs", fontSize = 13.sp)
          }
          Button(
            onClick = { openAddDialog() },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 12.dp).testTag("add_table_button")
          ) {
            Icon(Icons.Default.Add, contentDescription = "Add Table", tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Table", color = Color.White, fontSize = 13.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TableStatusLegend("Available", ElvoraGreen)
        TableStatusLegend("Occupied", ElvoraPrimary)
        TableStatusLegend("Reserved", ElvoraYellow)
      }
      Spacer(modifier = Modifier.height(12.dp))

      // Dining Area / Space Filter Chips
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(areas, key = { it }) { area ->
          FilterChip(
            selected = selectedArea == area,
            onClick = { selectedArea = area },
            label = { Text(area, fontSize = 12.sp) }
          )
        }
      }
      Spacer(modifier = Modifier.height(12.dp))

      if (filteredTables.isEmpty()) {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(Icons.Default.TableRestaurant, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(54.dp))
            Text("No tables configured yet", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
              "Add tables to generate QR codes for customer table ordering, or load default demo tables (Main Hall, Garden, Patio, VIP & Rooftop).",
              style = MaterialTheme.typography.bodyMedium,
              color = ElvoraGrayText,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { viewModel.loadMissingDemoData() },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("load_demo_tables_button")
              ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Load 12 Tables")
              }
              OutlinedButton(
                onClick = { openAddDialog() },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_table_empty_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Table")
              }
            }
          }
        }
      } else {
        LazyVerticalGrid(
          columns = GridCells.Fixed(2),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          items(filteredTables, key = { it.id }) { table ->
            val statusColor = when (table.status) {
              "Available" -> ElvoraGreen
              "Occupied" -> ElvoraPrimary
              else -> ElvoraYellow
            }
            val displayNumber = table.tableNumber.ifBlank { "T-%02d".format(table.id) }

            Card(
              modifier = Modifier.clickable { openEditDialog(table) }.testTag("table_card_${table.id}"),
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
              Column(modifier = Modifier.padding(14.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(ElvoraCharcoal)
                      .padding(horizontal = 8.dp, vertical = 4.dp)
                  ) {
                    Text(displayNumber, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  }
                  Surface(shape = RoundedCornerShape(6.dp), color = statusColor.copy(alpha = 0.15f)) {
                    Text(
                      table.status,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                      fontSize = 11.sp,
                      fontWeight = FontWeight.Bold,
                      color = statusColor
                    )
                  }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(table.tableName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("${table.area.ifBlank { "Main Hall" }} • ${table.capacity} Seats", fontSize = 12.sp, color = ElvoraGrayText)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  OutlinedButton(
                    onClick = {
                      val nextStatus = when (table.status) {
                        "Available" -> "Occupied"
                        "Occupied" -> "Reserved"
                        else -> "Available"
                      }
                      viewModel.updateTableStatus(table, nextStatus)
                    },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                  ) {
                    Text("Status", fontSize = 11.sp)
                  }
                  Row {
                    IconButton(
                      onClick = { selectedTableForQr = table },
                      modifier = Modifier.size(32.dp).testTag("table_qr_button_${table.id}")
                    ) {
                      Icon(Icons.Default.QrCode, contentDescription = "View Table QR", tint = ElvoraPrimary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { openEditDialog(table) }, modifier = Modifier.size(32.dp)) {
                      Icon(Icons.Default.Edit, contentDescription = "Customize Table", tint = ElvoraBlue, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = { viewModel.deleteTable(table) }, modifier = Modifier.size(32.dp)) {
                      Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ElvoraGrayText, modifier = Modifier.size(16.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    selectedTableForQr?.let { table ->
      val tableNum = table.tableNumber.ifBlank { table.tableName }
      val qrUrl = viewModel.getTableQrUrl(tableNum)
      val qrBitmap = remember(qrUrl) {
        runCatching {
          QrCodeGenerator.generateStyledQrBitmap(
            url = qrUrl,
            sizePx = 400,
            style = com.example.qr.QrDesignStyle.ROYAL_GOLD,
            includeCenterEmblem = false
          )
        }.getOrNull()
      }

      AlertDialog(
        onDismissRequest = { selectedTableForQr = null },
        title = {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.QrCode, contentDescription = null, tint = ElvoraPrimary)
            Text("QR Code: Table $tableNum", fontWeight = FontWeight.Bold)
          }
        },
        text = {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (qrBitmap != null) {
              Image(
                bitmap = qrBitmap.asImageBitmap(),
                contentDescription = "QR for Table $tableNum",
                modifier = Modifier.size(200.dp).clip(RoundedCornerShape(12.dp))
              )
            }
            Text(
              "Area: ${table.area} • Capacity: ${table.capacity} Seats • Status: ${table.status}",
              style = MaterialTheme.typography.bodySmall,
              color = ElvoraGrayText
            )
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            ) {
              Text(
                qrUrl,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(8.dp),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedButton(
                onClick = {
                  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                  cm.setPrimaryClip(ClipData.newPlainText("Table QR URL", qrUrl))
                  viewModel.showMessage("Copied Table $tableNum QR link.")
                },
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", fontSize = 12.sp)
              }
              Button(
                onClick = {
                  runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qrUrl)))
                  }
                },
                modifier = Modifier.weight(1f)
              ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Preview", fontSize = 12.sp)
              }
            }
          }
        },
        confirmButton = {
          TextButton(onClick = { selectedTableForQr = null }) {
            Text("Close")
          }
        }
      )
    }

    if (showTableDialog) {
      AlertDialog(
        onDismissRequest = { showTableDialog = false },
        title = { Text(if (editingTable == null) "Add New Table" else "Customize Table", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
              value = tableNumberInput,
              onValueChange = { tableNumberInput = it },
              label = { Text("Table Number (e.g. T-11)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("table_number_input")
            )
            OutlinedTextField(
              value = tableNameInput,
              onValueChange = { tableNameInput = it },
              label = { Text("Table Name (e.g. Window Booth)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("table_name_input")
            )
            OutlinedTextField(
              value = capacityInput,
              onValueChange = { capacityInput = it.filter { ch -> ch.isDigit() } },
              label = { Text("Seating Capacity") },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = areaInput,
              onValueChange = { areaInput = it },
              label = { Text("Dining Area (Main Hall, Patio, VIP)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            if (editingTable != null) {
              Text("Table Status", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ElvoraGrayText)
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Available", "Occupied", "Reserved").forEach { st ->
                  FilterChip(
                    selected = statusInput == st,
                    onClick = { statusInput = st },
                    label = { Text(st, fontSize = 11.sp) }
                  )
                }
              }
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              val cleanNumber = tableNumberInput.trim()
              val cleanName = tableNameInput.trim().ifBlank { cleanNumber }
              val cleanCap = capacityInput.toIntOrNull()?.coerceAtLeast(1) ?: 4
              val cleanArea = areaInput.trim().ifBlank { "Main Hall" }
              if (cleanNumber.isNotBlank() || cleanName.isNotBlank()) {
                val target = editingTable
                if (target == null) {
                  viewModel.addTable(
                    tableNumber = cleanNumber.ifBlank { "T-${tables.size + 1}" },
                    tableName = cleanName,
                    capacity = cleanCap,
                    area = cleanArea
                  )
                } else {
                  viewModel.updateTable(
                    target.copy(
                      tableNumber = cleanNumber.ifBlank { target.tableNumber },
                      tableName = cleanName,
                      capacity = cleanCap,
                      area = cleanArea,
                      status = statusInput
                    )
                  )
                }
                showTableDialog = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            modifier = Modifier.testTag("save_table_button")
          ) {
            Text(if (editingTable == null) "Add Table" else "Save Changes", color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { showTableDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}

@Composable
fun TableStatusLegend(title: String, color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    Box(modifier = Modifier.size(10.dp).background(color, RoundedCornerShape(50)))
    Text(title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ElvoraGrayText)
  }
}
