package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.InventoryItemEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InventoryScreen(viewModel: ElvoraViewModel) {
  val inventory by viewModel.inventory.collectAsStateWithLifecycle()
  var searchQuery by remember { mutableStateOf("") }
  var showDialog by remember { mutableStateOf(false) }
  var editingItem by remember { mutableStateOf<InventoryItemEntity?>(null) }

  var itemName by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("Grains") }
  var currentStock by remember { mutableStateOf("50") }
  var minStock by remember { mutableStateOf("10") }
  var unit by remember { mutableStateOf("Kg") }
  var unitPrice by remember { mutableStateOf("150") }
  var supplier by remember { mutableStateOf("Himalayan Agro") }
  var expiryDate by remember { mutableStateOf("2026-12-31") }

  fun openAddDialog() {
    editingItem = null
    itemName = ""
    category = "Grains"
    currentStock = "50"
    minStock = "10"
    unit = "Kg"
    unitPrice = "150"
    supplier = "Himalayan Agro"
    expiryDate = "2026-12-31"
    showDialog = true
  }

  fun openEditDialog(item: InventoryItemEntity) {
    editingItem = item
    itemName = item.itemName
    category = item.category
    currentStock = item.currentStock.toString()
    minStock = item.minStock.toString()
    unit = item.unit
    unitPrice = item.unitPrice.toString().removeSuffix(".0")
    supplier = item.supplierName
    expiryDate = item.expiryDate
    showDialog = true
  }

  val filteredInventory = remember(inventory, searchQuery) {
    if (searchQuery.isBlank()) inventory
    else inventory.filter {
      it.itemName.contains(searchQuery, ignoreCase = true) ||
        it.category.contains(searchQuery, ignoreCase = true) ||
        it.supplierName.contains(searchQuery, ignoreCase = true)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Inventory Management", fontWeight = FontWeight.Bold) },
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
            modifier = Modifier.padding(end = 12.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = "Add Stock", tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Item", color = Color.White, fontSize = 13.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search ingredients or suppliers...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      )
      Spacer(modifier = Modifier.height(12.dp))

      LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(filteredInventory, key = { it.id }) { item ->
          val isLowStock = item.currentStock <= item.minStock
          Card(
            modifier = Modifier.clickable { openEditDialog(item) },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(item.itemName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (isLowStock) {
                      Surface(shape = RoundedCornerShape(4.dp), color = ElvoraPrimary.copy(alpha = 0.15f)) {
                        Text("LOW STOCK", modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                      }
                    }
                  }
                  Text("${item.category} • Supplier: ${item.supplierName} • Exp: ${item.expiryDate}", fontSize = 12.sp, color = ElvoraGrayText)
                  Text("Stock: ${item.currentStock} ${item.unit} (Min: ${item.minStock}) • ${viewModel.currencySymbol} ${item.unitPrice}/${item.unit}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                  OutlinedButton(
                    onClick = { viewModel.adjustInventoryStock(item, -1) },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                  ) { Text("-1", fontSize = 12.sp) }
                  OutlinedButton(
                    onClick = { viewModel.adjustInventoryStock(item, +1) },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                  ) { Text("+1", fontSize = 12.sp) }
                  OutlinedButton(
                    onClick = { viewModel.adjustInventoryStock(item, +10) },
                    modifier = Modifier.height(32.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                  ) { Text("+10", fontSize = 12.sp) }
                }

                Row {
                  IconButton(onClick = { openEditDialog(item) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Item", tint = ElvoraBlue, modifier = Modifier.size(18.dp))
                  }
                  IconButton(onClick = { viewModel.deleteInventoryItem(item) }, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
                  }
                }
              }
            }
          }
        }
      }
    }

    if (showDialog) {
      AlertDialog(
        onDismissRequest = { showDialog = false },
        title = { Text(if (editingItem == null) "Add Inventory Item" else "Edit Inventory Item", fontWeight = FontWeight.Bold) },
        text = {
          Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(value = currentStock, onValueChange = { currentStock = it.filter { c -> c.isDigit() } }, label = { Text("Current Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(value = minStock, onValueChange = { minStock = it.filter { c -> c.isDigit() } }, label = { Text("Min Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(value = unitPrice, onValueChange = { unitPrice = it }, label = { Text("Unit Price") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = expiryDate, onValueChange = { expiryDate = it }, label = { Text("Expiry Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (itemName.isNotBlank()) {
                val target = editingItem
                val item = InventoryItemEntity(
                  id = target?.id ?: 0L,
                  itemName = itemName.trim(),
                  category = category.trim().ifBlank { "General" },
                  currentStock = currentStock.toIntOrNull() ?: 50,
                  minStock = minStock.toIntOrNull() ?: 10,
                  unit = unit.trim().ifBlank { "Kg" },
                  unitPrice = unitPrice.toDoubleOrNull() ?: 100.0,
                  supplierName = supplier.trim(),
                  expiryDate = expiryDate.trim().ifBlank { "2026-12-31" }
                )
                if (target == null) viewModel.addInventoryItem(item) else viewModel.updateInventoryItem(item)
                showDialog = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
          ) {
            Text(if (editingItem == null) "Add" else "Save", color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { showDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}
