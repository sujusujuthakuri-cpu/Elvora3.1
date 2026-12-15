package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CustomerEntity
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerScreen(viewModel: ElvoraViewModel) {
  val customers by viewModel.customers.collectAsStateWithLifecycle()
  var searchQuery by remember { mutableStateOf("") }
  var showDialog by remember { mutableStateOf(false) }
  var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

  var name by remember { mutableStateOf("") }
  var phone by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var address by remember { mutableStateOf("") }

  fun openAdd() {
    editingCustomer = null
    name = ""
    phone = ""
    email = ""
    address = ""
    showDialog = true
  }

  fun openEdit(c: CustomerEntity) {
    editingCustomer = c
    name = c.name
    phone = c.phone
    email = c.email
    address = c.address
    showDialog = true
  }

  val filtered = remember(customers, searchQuery) {
    if (searchQuery.isBlank()) customers
    else customers.filter {
      it.name.contains(searchQuery, ignoreCase = true) ||
        it.phone.contains(searchQuery, ignoreCase = true) ||
        it.email.contains(searchQuery, ignoreCase = true)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Customer Directory", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          IconButton(onClick = { viewModel.navigateTo(ElvoraScreen.LoyaltyRewards) }) {
            Icon(Icons.Default.CardGiftcard, contentDescription = "Loyalty & Rewards", tint = ElvoraGold)
          }
          Button(
            onClick = { openAdd() },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 12.dp)
          ) {
            Icon(Icons.Default.PersonAdd, contentDescription = "Add Customer", tint = Color.White, modifier = Modifier.size(18.dp))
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
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search customers by name or phone...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
      )
      Spacer(modifier = Modifier.height(12.dp))

      LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items(filtered, key = { it.id }) { customer ->
          Card(
            modifier = Modifier.clickable { openEdit(customer) },
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
          ) {
            Row(
              modifier = Modifier.padding(16.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(customer.name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Text("Phone: ${customer.phone} • Email: ${customer.email}", fontSize = 12.sp, color = ElvoraGrayText)
                Spacer(modifier = Modifier.height(4.dp))
                Text("Address: ${customer.address} • Spend: ${viewModel.currencySymbol} ${customer.totalSpending}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ElvoraPrimary)
              }
              Row {
                IconButton(onClick = { openEdit(customer) }, modifier = Modifier.size(34.dp)) {
                  Icon(Icons.Default.Edit, contentDescription = "Edit Customer", tint = ElvoraBlue, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { viewModel.deleteCustomer(customer) }, modifier = Modifier.size(34.dp)) {
                  Icon(Icons.Default.Delete, contentDescription = "Delete Customer", tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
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
        title = { Text(if (editingCustomer == null) "Add Customer" else "Edit Customer", fontWeight = FontWeight.Bold) },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") }, singleLine = true, modifier = Modifier.fillMaxWidth())
          }
        },
        confirmButton = {
          Button(
            onClick = {
              if (name.isNotBlank()) {
                val target = editingCustomer
                if (target == null) {
                  viewModel.addCustomer(CustomerEntity(name = name.trim(), phone = phone.trim(), email = email.trim(), address = address.trim()))
                } else {
                  viewModel.updateCustomer(target.copy(name = name.trim(), phone = phone.trim(), email = email.trim(), address = address.trim()))
                }
                showDialog = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
          ) {
            Text(if (editingCustomer == null) "Add" else "Save", color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { showDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}
