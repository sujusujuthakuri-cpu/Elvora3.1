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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.TableEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableManagementScreen(viewModel: ElvoraViewModel) {
  val tables by viewModel.tables.collectAsStateWithLifecycle()
  var selectedArea by remember { mutableStateOf("All") }

  var showTableDialog by remember { mutableStateOf(false) }
  var editingTable by remember { mutableStateOf<TableEntity?>(null) }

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
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("No tables in this area yet. Tap Add Table to create one.", color = ElvoraGrayText)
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
                      onClick = {
                        viewModel.selectedQrTableNumberFilter = displayNumber
                        viewModel.navigateTo(ElvoraScreen.QrMenuHub)
                      },
                      modifier = Modifier.size(32.dp).testTag("table_qr_button_${table.id}")
                    ) {
                      Icon(Icons.Default.QrCode2, contentDescription = "Table QR Code", tint = ElvoraPrimary, modifier = Modifier.size(17.dp))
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
