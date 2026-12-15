package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.MenuItemEntity
import com.example.ui.components.DishImage
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

private data class PreviewConfigOption(val name: String, val deltaPrice: Double)

private data class PreviewCartEntry(
  val key: String,
  val item: MenuItemEntity,
  val unitPrice: Double,
  val quantity: Int,
  val customizationSummary: String
)

private fun parsePreviewOptions(raw: String): List<PreviewConfigOption> {
  if (raw.isBlank()) return emptyList()
  return raw.split(",").mapNotNull { token ->
    val clean = token.trim()
    if (clean.isBlank()) return@mapNotNull null
    val parts = clean.split(":")
    val label = parts[0].trim()
    val price = parts.getOrNull(1)?.trim()?.toDoubleOrNull() ?: 0.0
    if (label.isBlank()) null else PreviewConfigOption(label, price)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerMenuPreviewScreen(viewModel: ElvoraViewModel) {
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
  val tables by viewModel.tables.collectAsStateWithLifecycle()
  val orders by viewModel.orders.collectAsStateWithLifecycle()
  val cloudOrders by viewModel.cloudCustomerOrders.collectAsStateWithLifecycle()

  val curr = viewModel.currencySymbol
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("All") }
  var selectedQuickFilter by remember { mutableStateOf("All") } // All, Popular, Offers, Veg, Available
  var orderType by remember { mutableStateOf("Dine-in") }
  var selectedTableNumber by remember(tables) {
    mutableStateOf(
      tables.firstOrNull()?.let { it.tableNumber.ifBlank { it.tableName } } ?: "T-01"
    )
  }
  var selectedTableName by remember(tables) {
    mutableStateOf(
      tables.firstOrNull()?.tableName ?: "Table 1"
    )
  }

  var cart by remember { mutableStateOf<List<PreviewCartEntry>>(emptyList()) }
  var customizingItem by remember { mutableStateOf<MenuItemEntity?>(null) }
  var showCartSheet by remember { mutableStateOf(false) }

  var customerName by remember { mutableStateOf("") }
  var customerPhone by remember { mutableStateOf("") }
  var specialInstructions by remember { mutableStateOf("") }
  var paymentMethod by remember { mutableStateOf("Pay at Counter") }

  var submittedOrderNumber by remember { mutableStateOf<String?>(null) }
  var submittedCloudId by remember { mutableStateOf<String?>(null) }

  val categories = remember(menuItems) {
    listOf("All") + menuItems.map { it.category }.distinct()
  }

  val filteredItems = remember(menuItems, searchQuery, selectedCategory, selectedQuickFilter) {
    menuItems.filter { item ->
      val catMatch = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
      val searchMatch = searchQuery.isBlank() ||
        item.name.contains(searchQuery, ignoreCase = true) ||
        item.description.contains(searchQuery, ignoreCase = true) ||
        item.category.contains(searchQuery, ignoreCase = true)
      val quickMatch = when (selectedQuickFilter) {
        "Popular" -> item.isFeatured
        "Offers" -> item.isCombo || item.offerBadge.isNotBlank() || item.originalPrice > item.price
        "Veg" -> item.isVeg
        "Available" -> item.isAvailable
        else -> true
      }
      catMatch && searchMatch && quickMatch
    }
  }

  val totalQty = remember(cart) { cart.sumOf { it.quantity } }
  val subtotal = remember(cart) { cart.sumOf { it.unitPrice * it.quantity } }
  val taxAmount = remember(subtotal, viewModel.taxRatePercent) {
    subtotal * (viewModel.taxRatePercent.coerceIn(0.0, 50.0) / 100.0)
  }
  val grandTotal = subtotal + taxAmount

  val liveTrackedStatus = remember(submittedOrderNumber, submittedCloudId, orders, cloudOrders) {
    val cloud = submittedCloudId?.let { cid -> cloudOrders.firstOrNull { it.id == cid } }
    if (cloud != null) cloud.status
    else {
      val local = submittedOrderNumber?.let { num -> orders.firstOrNull { it.orderNumber == num } }
      local?.status ?: "Pending"
    }
  }

  fun addEntryToCart(item: MenuItemEntity, unitPrice: Double, qty: Int, customSummary: String) {
    if (!item.isAvailable) {
      viewModel.showMessage("${item.name} is currently unavailable.")
      return
    }
    val key = "${item.id}|$customSummary"
    val mutable = cart.toMutableList()
    val idx = mutable.indexOfFirst { it.key == key }
    if (idx >= 0) {
      val existing = mutable[idx]
      mutable[idx] = existing.copy(quantity = existing.quantity + qty)
    } else {
      mutable.add(PreviewCartEntry(key, item, unitPrice, qty, customSummary))
    }
    cart = mutable
    viewModel.showMessage("Added ${qty}x ${item.name} to order")
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Column {
            Text("Customer Digital Menu Preview", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Simulates live QR scan browser experience", fontSize = 11.sp, color = ElvoraGrayText)
          }
        },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.QrMenuHub) }) {
            Icon(Icons.Default.QrCode2, contentDescription = "QR Hub", tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("QR Hub", color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    bottomBar = {
      if (totalQty > 0) {
        Surface(
          color = ElvoraPrimary,
          shadowElevation = 10.dp,
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .clickable { showCartSheet = true }
            .testTag("preview_view_cart_bar")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.22f)) {
                Text(
                  "$totalQty",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                )
              }
              Column {
                Text("View Your Order", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(
                  if (orderType == "Takeaway") "Takeaway Counter" else selectedTableName,
                  color = Color.White.copy(alpha = 0.85f),
                  fontSize = 11.sp
                )
              }
            }
            Text(
              "$curr ${String.format("%,.0f", grandTotal)} →",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 15.sp
            )
          }
        }
      }
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .padding(padding)
        .fillMaxSize()
        .padding(horizontal = 16.dp),
      contentPadding = PaddingValues(vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Cafe Branding & Mode Banner
      item {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(viewModel.activeRestaurantName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                  "${viewModel.activeRestaurantAddress.ifBlank { viewModel.activeRestaurantCity }} • ${viewModel.activeRestaurantPhone}",
                  color = Color(0xFFD9CDBB),
                  fontSize = 11.sp
                )
              }
              Surface(shape = RoundedCornerShape(8.dp), color = ElvoraGreen.copy(alpha = 0.22f)) {
                Text(
                  "No Login Required",
                  color = Color(0xFFC8E6C9),
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
              }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = orderType == "Dine-in",
                onClick = { orderType = "Dine-in" },
                label = { Text("Dine-In Table", fontSize = 12.sp) }
              )
              FilterChip(
                selected = orderType == "Takeaway",
                onClick = { orderType = "Takeaway" },
                label = { Text("Takeaway / Counter", fontSize = 12.sp) }
              )
            }

            if (orderType == "Dine-in" && tables.isNotEmpty()) {
              LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(tables, key = { it.id }) { tbl ->
                  val tblCode = tbl.tableNumber.ifBlank { tbl.tableName }
                  FilterChip(
                    selected = selectedTableNumber == tblCode,
                    onClick = {
                      selectedTableNumber = tblCode
                      selectedTableName = tbl.tableName
                    },
                    label = { Text(tblCode, fontSize = 11.sp) }
                  )
                }
              }
            }
          }
        }
      }

      // Live Submitted Order Status Tracker Card
      submittedOrderNumber?.let { refNum ->
        item {
          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = ElvoraGreen.copy(alpha = 0.12f)),
            border = BorderStroke(1.dp, ElvoraGreen)
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Order Placed! Ref #$refNum", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraCharcoal)
                Text("Live Status: $liveTrackedStatus • Sent directly to ELVORA Kitchen", fontSize = 12.sp, color = ElvoraCharcoal)
              }
              TextButton(onClick = { submittedOrderNumber = null }) {
                Text("Dismiss", fontSize = 11.sp, color = ElvoraPrimary)
              }
            }
          }
        }
      }

      // Search & Filters
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search momo, coffee, combos...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search Menu") },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("preview_menu_search_input")
          )
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("All", "Popular", "Offers", "Veg", "Available")) { f ->
              FilterChip(
                selected = selectedQuickFilter == f,
                onClick = { selectedQuickFilter = f },
                label = { Text(f, fontSize = 11.sp) }
              )
            }
          }
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(categories, key = { it }) { cat ->
              FilterChip(
                selected = selectedCategory == cat,
                onClick = { selectedCategory = cat },
                label = { Text(cat, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
              )
            }
          }
        }
      }

      if (filteredItems.isEmpty()) {
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .padding(32.dp),
            contentAlignment = Alignment.Center
          ) {
            Text("No dishes match your filter.", color = ElvoraGrayText)
          }
        }
      } else {
        items(filteredItems, key = { it.id }) { item ->
          val hasCustomizations = item.sizesConfig.isNotBlank() ||
            item.addonsConfig.isNotBlank() ||
            item.extrasConfig.isNotBlank() ||
            item.enableSpiceLevel ||
            item.enableSugarLevel ||
            item.enableIceLevel

          Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
              .fillMaxWidth()
              .alpha(if (item.isAvailable) 1f else 0.62f)
              .clickable(enabled = item.isAvailable) {
                if (hasCustomizations) customizingItem = item
                else addEntryToCart(item, item.price, 1, "")
              }
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Box(modifier = Modifier.size(84.dp)) {
                DishImage(
                  imageUrl = item.imageUrl,
                  contentDescription = item.name,
                  fallbackIconSize = 32.dp,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, ElvoraBorderColor, RoundedCornerShape(12.dp))
                )
                if (item.offerBadge.isNotBlank() || item.isCombo) {
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ElvoraTerracotta,
                    modifier = Modifier
                      .align(Alignment.TopStart)
                      .padding(4.dp)
                  ) {
                    Text(
                      item.offerBadge.ifBlank { "COMBO" },
                      color = Color.White,
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                  }
                }
              }

              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier = Modifier
                      .size(9.dp)
                      .clip(CircleShape)
                      .background(if (item.isVeg) Color(0xFF16A34A) else Color(0xFFDC2626))
                  )
                  Text(
                    item.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                  )
                  if (item.isFeatured) {
                    Surface(shape = RoundedCornerShape(4.dp), color = ElvoraGold.copy(alpha = 0.2f)) {
                      Text("Popular", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ElvoraCharcoal, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                    }
                  }
                }
                if (item.description.isNotBlank()) {
                  Text(item.description, fontSize = 12.sp, color = ElvoraGrayText, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      "$curr ${String.format("%,.0f", item.price)}",
                      fontWeight = FontWeight.Bold,
                      fontSize = 14.sp,
                      color = ElvoraPrimary
                    )
                    if (item.originalPrice > item.price) {
                      Text(
                        "$curr ${String.format("%,.0f", item.originalPrice)}",
                        fontSize = 11.sp,
                        color = ElvoraGrayText,
                        textDecoration = TextDecoration.LineThrough
                      )
                    }
                  }

                  if (item.isAvailable) {
                    Button(
                      onClick = {
                        if (hasCustomizations) customizingItem = item
                        else addEntryToCart(item, item.price, 1, "")
                      },
                      colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                      shape = RoundedCornerShape(8.dp),
                      contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                      modifier = Modifier.height(34.dp)
                    ) {
                      Text(if (hasCustomizations) "Customize" else "+ Add", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                  } else {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.Gray.copy(alpha = 0.18f)) {
                      Text(
                        "Unavailable",
                        color = ElvoraGrayText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Customization Dialog
  customizingItem?.let { item ->
    val sizes = remember(item.sizesConfig) { parsePreviewOptions(item.sizesConfig) }
    val addons = remember(item.addonsConfig) { parsePreviewOptions(item.addonsConfig) }
    val extras = remember(item.extrasConfig) { parsePreviewOptions(item.extrasConfig) }

    var selectedSize by remember(item.id) { mutableStateOf(sizes.firstOrNull()) }
    var selectedAddons by remember(item.id) { mutableStateOf<Set<String>>(emptySet()) }
    var selectedExtras by remember(item.id) { mutableStateOf<Set<String>>(emptySet()) }
    var spice by remember(item.id) { mutableStateOf("Medium") }
    var sugar by remember(item.id) { mutableStateOf("Normal") }
    var ice by remember(item.id) { mutableStateOf("Normal") }
    var qty by remember(item.id) { mutableStateOf(1) }

    val customUnitPrice = item.price +
      (selectedSize?.deltaPrice ?: 0.0) +
      addons.filter { it.name in selectedAddons }.sumOf { it.deltaPrice } +
      extras.filter { it.name in selectedExtras }.sumOf { it.deltaPrice }

    AlertDialog(
      onDismissRequest = { customizingItem = null },
      title = { Text("Customize ${item.name}", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          if (sizes.isNotEmpty()) {
            Text("Size", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(sizes) { sz ->
                FilterChip(
                  selected = selectedSize?.name == sz.name,
                  onClick = { selectedSize = sz },
                  label = { Text(if (sz.deltaPrice > 0) "${sz.name} (+$curr${sz.deltaPrice.toInt()})" else sz.name, fontSize = 11.sp) }
                )
              }
            }
          }
          if (addons.isNotEmpty()) {
            Text("Add-ons", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            addons.forEach { a ->
              val checked = a.name in selectedAddons
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    selectedAddons = if (checked) selectedAddons - a.name else selectedAddons + a.name
                  },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Checkbox(checked = checked, onCheckedChange = {
                    selectedAddons = if (it) selectedAddons + a.name else selectedAddons - a.name
                  })
                  Text(a.name, fontSize = 12.sp)
                }
                Text("+$curr ${a.deltaPrice.toInt()}", fontSize = 12.sp, color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
              }
            }
          }
          if (extras.isNotEmpty()) {
            Text("Extras", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            extras.forEach { ex ->
              val checked = ex.name in selectedExtras
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    selectedExtras = if (checked) selectedExtras - ex.name else selectedExtras + ex.name
                  },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Checkbox(checked = checked, onCheckedChange = {
                    selectedExtras = if (it) selectedExtras + ex.name else selectedExtras - ex.name
                  })
                  Text(ex.name, fontSize = 12.sp)
                }
                Text("+$curr ${ex.deltaPrice.toInt()}", fontSize = 12.sp, color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
              }
            }
          }
          if (item.enableSpiceLevel) {
            Text("Spice Level", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("Mild", "Medium", "Hot").forEach { sp ->
                FilterChip(selected = spice == sp, onClick = { spice = sp }, label = { Text(sp, fontSize = 11.sp) })
              }
            }
          }
          if (item.enableSugarLevel) {
            Text("Sugar Level", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("No Sugar", "Less", "Normal").forEach { sg ->
                FilterChip(selected = sugar == sg, onClick = { sugar = sg }, label = { Text(sg, fontSize = 11.sp) })
              }
            }
          }
          if (item.enableIceLevel) {
            Text("Ice Level", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              listOf("No Ice", "Less", "Normal").forEach { ic ->
                FilterChip(selected = ice == ic, onClick = { ice = ic }, label = { Text(ic, fontSize = 11.sp) })
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text("Quantity", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedIconButton(
                onClick = { if (qty > 1) qty-- },
                modifier = Modifier.size(34.dp)
              ) { Icon(Icons.Default.Remove, contentDescription = "Decrease") }
              Text("$qty", fontWeight = FontWeight.Bold, fontSize = 15.sp)
              OutlinedIconButton(
                onClick = { qty++ },
                modifier = Modifier.size(34.dp)
              ) { Icon(Icons.Default.Add, contentDescription = "Increase") }
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val notes = buildList {
              selectedSize?.let { add(it.name) }
              if (selectedAddons.isNotEmpty()) addAll(selectedAddons)
              if (selectedExtras.isNotEmpty()) addAll(selectedExtras)
              if (item.enableSpiceLevel) add("Spice: $spice")
              if (item.enableSugarLevel) add("Sugar: $sugar")
              if (item.enableIceLevel) add("Ice: $ice")
            }.joinToString(", ")
            addEntryToCart(item, customUnitPrice, qty, notes)
            customizingItem = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) {
          Text("Add • $curr ${String.format("%,.0f", customUnitPrice * qty)}", color = Color.White)
        }
      },
      dismissButton = {
        TextButton(onClick = { customizingItem = null }) { Text("Cancel") }
      }
    )
  }

  // Cart & Checkout Dialog
  if (showCartSheet) {
    AlertDialog(
      onDismissRequest = { showCartSheet = false },
      title = { Text("Your Order (${totalQty} items)", fontWeight = FontWeight.Bold) },
      text = {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          cart.forEachIndexed { idx, entry ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${entry.quantity}x ${entry.item.name}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (entry.customizationSummary.isNotBlank()) {
                  Text(entry.customizationSummary, fontSize = 11.sp, color = ElvoraGrayText)
                }
                Text("$curr ${String.format("%,.0f", entry.unitPrice * entry.quantity)}", fontSize = 12.sp, color = ElvoraPrimary)
              }
              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = {
                    val m = cart.toMutableList()
                    if (entry.quantity <= 1) m.removeAt(idx) else m[idx] = entry.copy(quantity = entry.quantity - 1)
                    cart = m
                  },
                  modifier = Modifier.size(30.dp)
                ) { Icon(Icons.Default.RemoveCircleOutline, contentDescription = "Decrease", modifier = Modifier.size(18.dp)) }
                IconButton(
                  onClick = {
                    val m = cart.toMutableList()
                    m[idx] = entry.copy(quantity = entry.quantity + 1)
                    cart = m
                  },
                  modifier = Modifier.size(30.dp)
                ) { Icon(Icons.Default.AddCircleOutline, contentDescription = "Increase", modifier = Modifier.size(18.dp)) }
              }
            }
          }

          HorizontalDivider()
          OutlinedTextField(
            value = customerName,
            onValueChange = { customerName = it },
            label = { Text("Your Name (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = customerPhone,
            onValueChange = { customerPhone = it },
            label = { Text("Phone Number (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )
          OutlinedTextField(
            value = specialInstructions,
            onValueChange = { specialInstructions = it },
            label = { Text("Cooking Instructions (Optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
          )

          Text("Payment Preference", fontSize = 12.sp, fontWeight = FontWeight.Bold)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(listOf("Pay at Counter", "Pay at Table", "Online Payment")) { pm ->
              FilterChip(selected = paymentMethod == pm, onClick = { paymentMethod = pm }, label = { Text(pm, fontSize = 11.sp) })
            }
          }

          HorizontalDivider()
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Subtotal", fontSize = 12.sp, color = ElvoraGrayText)
            Text("$curr ${String.format("%,.2f", subtotal)}", fontSize = 12.sp)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("VAT (${viewModel.taxRatePercent.toInt()}%)", fontSize = 12.sp, color = ElvoraGrayText)
            Text("$curr ${String.format("%,.2f", taxAmount)}", fontSize = 12.sp)
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Grand Total", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("$curr ${String.format("%,.2f", grandTotal)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraPrimary)
          }
        }
      },
      confirmButton = {
        Button(
          enabled = cart.isNotEmpty(),
          onClick = {
            val lines = cart.map { e ->
              val cust = if (e.customizationSummary.isNotBlank()) " (${e.customizationSummary})" else ""
              "${e.quantity}x ${e.item.name}$cust"
            }
            viewModel.submitPreviewCustomerOrder(
              tableNumber = if (orderType == "Takeaway") "" else selectedTableNumber,
              tableName = if (orderType == "Takeaway") "Takeaway Counter" else selectedTableName,
              orderType = orderType,
              customerName = customerName,
              customerPhone = customerPhone,
              specialInstructions = specialInstructions,
              itemsLines = lines,
              subtotal = subtotal,
              discount = 0.0,
              tax = taxAmount,
              grandTotal = grandTotal,
              paymentMethod = paymentMethod
            ) { orderNum, cloudId ->
              submittedOrderNumber = orderNum
              submittedCloudId = cloudId
              cart = emptyList()
              specialInstructions = ""
              showCartSheet = false
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
          modifier = Modifier.testTag("preview_place_order_button")
        ) {
          Text("Place Order", color = Color.White, fontWeight = FontWeight.Bold)
        }
      },
      dismissButton = {
        TextButton(onClick = { showCartSheet = false }) { Text("Close") }
      }
    )
  }
}
