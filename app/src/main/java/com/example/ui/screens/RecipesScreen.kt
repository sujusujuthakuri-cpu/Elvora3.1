package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RecipeItemEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipesScreen(viewModel: ElvoraViewModel) {
  val recipes by viewModel.recipes.collectAsState()
  val menuItems by viewModel.menuItems.collectAsState()
  val inventory by viewModel.inventory.collectAsState()
  var showAddDialog by remember { mutableStateOf(false) }

  var menuName by remember { mutableStateOf("") }
  var ingredientName by remember { mutableStateOf("") }
  var quantity by remember { mutableStateOf("0.25") }
  var unit by remember { mutableStateOf("Kg") }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Recipe & Ingredient Usage", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          Button(
            onClick = {
              menuName = menuItems.firstOrNull()?.name ?: "Chicken MoMo (Steam)"
              ingredientName = inventory.firstOrNull()?.itemName ?: "Chicken (Fresh)"
              unit = inventory.firstOrNull()?.unit ?: "Kg"
              showAddDialog = true
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 12.dp)
          ) {
            Icon(Icons.Default.Add, contentDescription = "Add Recipe", tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Recipe", color = Color.White, fontSize = 13.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      item {
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
          Column(modifier = Modifier.padding(16.dp)) {
            Text("Automatic Deduction Engine", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
            Spacer(modifier = Modifier.height(4.dp))
            Text("When an order status is marked as 'Completed', ELVORA automatically deducts the exact recipe quantities from inventory in real-time.", fontSize = 13.sp, color = ElvoraGrayText)
          }
        }
      }

      items(recipes) { recipe ->
        Card(
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
          Row(
            modifier = Modifier.padding(16.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(recipe.menuName, fontWeight = FontWeight.Bold, fontSize = 16.sp)
              Spacer(modifier = Modifier.height(4.dp))
              Text("Uses: ${recipe.quantity} ${recipe.unit} of ${recipe.ingredientName}", fontSize = 13.sp, color = ElvoraGrayText)
            }
            IconButton(onClick = { viewModel.deleteRecipe(recipe) }) {
              Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ElvoraGrayText)
            }
          }
        }
      }
    }

    if (showAddDialog) {
      AlertDialog(
        onDismissRequest = { showAddDialog = false },
        title = { Text("Link Recipe Ingredient", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (menuItems.isNotEmpty()) {
              Text("Select Dish", fontSize = 11.sp, color = ElvoraGrayText)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(menuItems) { m ->
                  FilterChip(selected = menuName == m.name, onClick = { menuName = m.name }, label = { Text(m.name, fontSize = 11.sp) })
                }
              }
            }
            OutlinedTextField(value = menuName, onValueChange = { menuName = it }, label = { Text("Menu Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            if (inventory.isNotEmpty()) {
              Text("Select Ingredient", fontSize = 11.sp, color = ElvoraGrayText)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(inventory) { inv ->
                  FilterChip(
                    selected = ingredientName == inv.itemName,
                    onClick = {
                      ingredientName = inv.itemName
                      unit = inv.unit
                    },
                    label = { Text(inv.itemName, fontSize = 11.sp) }
                  )
                }
              }
            }
            OutlinedTextField(value = ingredientName, onValueChange = { ingredientName = it }, label = { Text("Ingredient Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(value = quantity, onValueChange = { quantity = it }, label = { Text("Quantity") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
              OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (menuName.isNotBlank() && ingredientName.isNotBlank()) {
                viewModel.addRecipe(
                  RecipeItemEntity(
                    menuName = menuName.trim(),
                    ingredientName = ingredientName.trim(),
                    quantity = quantity.toDoubleOrNull() ?: 0.1,
                    unit = unit.trim().ifBlank { "Kg" }
                  )
                )
                showAddDialog = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
          ) {
            Text("Save Recipe", color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}
