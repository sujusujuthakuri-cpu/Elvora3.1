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
import com.example.data.MenuItemEntity
import com.example.ui.components.DishImage
import com.example.ui.components.FullPhotoViewerDialog
import com.example.ui.components.rememberPhotoPickerController
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuManagementScreen(viewModel: ElvoraViewModel) {
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
  val curr = viewModel.currencySymbol

  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("All") }
  var showPhotoGalleryMode by remember { mutableStateOf(false) }
  var previewingItem by remember { mutableStateOf<MenuItemEntity?>(null) }

  var showItemDialog by remember { mutableStateOf(false) }
  var editingItem by remember { mutableStateOf<MenuItemEntity?>(null) }

  var name by remember { mutableStateOf("") }
  var category by remember { mutableStateOf("Appetizers") }
  var price by remember { mutableStateOf("") }
  var prepMinutes by remember { mutableStateOf("10") }
  var description by remember { mutableStateOf("") }
  var imageUrl by remember { mutableStateOf("") }
  var isVeg by remember { mutableStateOf(true) }
  var isAvailable by remember { mutableStateOf(true) }
  var isFeatured by remember { mutableStateOf(false) }
  var sizesConfig by remember { mutableStateOf("") }
  var addonsConfig by remember { mutableStateOf("") }
  var extrasConfig by remember { mutableStateOf("") }
  var enableSpiceLevel by remember { mutableStateOf(false) }
  var enableSugarLevel by remember { mutableStateOf(false) }
  var enableIceLevel by remember { mutableStateOf(false) }
  var originalPrice by remember { mutableStateOf("") }
  var offerBadge by remember { mutableStateOf("") }
  var isCombo by remember { mutableStateOf(false) }

  val photoController = rememberPhotoPickerController(
    folder = "menu_photos",
    prefix = "dish",
    onPhotoSelected = { savedUri -> imageUrl = savedUri },
    onCameraError = { msg -> viewModel.showMessage(msg) }
  )

  val categories = remember(menuItems) {
    listOf("All") + (menuItems.map { it.category }.distinct().ifEmpty {
      listOf("Appetizers", "Main Course", "Breads", "Beverages", "Desserts")
    })
  }

  val filteredItems = remember(menuItems, searchQuery, selectedCategory) {
    menuItems.filter { item ->
      val matchesCat = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
      val matchesSearch = searchQuery.isBlank() ||
        item.name.contains(searchQuery, ignoreCase = true) ||
        item.category.contains(searchQuery, ignoreCase = true)
      matchesCat && matchesSearch
    }
  }

  fun openAddDialog() {
    editingItem = null
    name = ""
    category = if (selectedCategory == "All") "Appetizers" else selectedCategory
    price = ""
    prepMinutes = "10"
    description = ""
    imageUrl = ""
    isVeg = true
    isAvailable = true
    isFeatured = false
    sizesConfig = ""
    addonsConfig = ""
    extrasConfig = ""
    enableSpiceLevel = false
    enableSugarLevel = false
    enableIceLevel = false
    originalPrice = ""
    offerBadge = ""
    isCombo = false
    showItemDialog = true
  }

  fun openEditDialog(item: MenuItemEntity) {
    editingItem = item
    name = item.name
    category = item.category
    price = item.price.toString().removeSuffix(".0")
    prepMinutes = item.expectedPrepMinutes.toString()
    description = item.description
    imageUrl = item.imageUrl
    isVeg = item.isVeg
    isAvailable = item.isAvailable
    isFeatured = item.isFeatured
    sizesConfig = item.sizesConfig
    addonsConfig = item.addonsConfig
    extrasConfig = item.extrasConfig
    enableSpiceLevel = item.enableSpiceLevel
    enableSugarLevel = item.enableSugarLevel
    enableIceLevel = item.enableIceLevel
    originalPrice = if (item.originalPrice > 0.0) item.originalPrice.toString().removeSuffix(".0") else ""
    offerBadge = item.offerBadge
    isCombo = item.isCombo
    showItemDialog = true
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Menu Food & Photos", fontWeight = FontWeight.Bold) },
        navigationIcon = {
          IconButton(onClick = { viewModel.navigateBack() }) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        actions = {
          OutlinedButton(
            onClick = { viewModel.navigateTo(ElvoraScreen.QrMenuHub) },
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 4.dp).testTag("menu_qr_hub_button")
          ) {
            Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElvoraPrimary)
            Spacer(modifier = Modifier.width(4.dp))
            Text("QR Menu", fontSize = 12.sp, color = ElvoraPrimary, fontWeight = FontWeight.Bold)
          }
          IconButton(
            onClick = { showPhotoGalleryMode = !showPhotoGalleryMode },
            modifier = Modifier.testTag("toggle_menu_photos_view")
          ) {
            Icon(
              imageVector = if (showPhotoGalleryMode) Icons.Default.ViewList else Icons.Default.GridView,
              contentDescription = if (showPhotoGalleryMode) "List View" else "Show All Photos",
              tint = ElvoraPrimary
            )
          }
          IconButton(onClick = { viewModel.loadMissingDemoData() }) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "Load Demo Menu", tint = ElvoraPrimary)
          }
          Button(
            onClick = { openAddDialog() },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.padding(end = 12.dp).testTag("add_menu_item_button")
          ) {
            Icon(Icons.Default.Add, contentDescription = "Add Dish", tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Add Dish", color = Color.White, fontSize = 13.sp)
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Column(modifier = Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        OutlinedTextField(
          value = searchQuery,
          onValueChange = { searchQuery = it },
          placeholder = { Text("Search dishes or categories...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f)
        )
        FilledTonalButton(
          onClick = { showPhotoGalleryMode = !showPhotoGalleryMode },
          colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = if (showPhotoGalleryMode) ElvoraPrimary else MaterialTheme.colorScheme.surfaceVariant
          ),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.height(52.dp).testTag("menu_show_all_photos_btn"),
          contentPadding = PaddingValues(horizontal = 12.dp)
        ) {
          Icon(
            Icons.Default.PhotoLibrary,
            contentDescription = "Show All Photos",
            tint = if (showPhotoGalleryMode) Color.White else ElvoraPrimary,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            if (showPhotoGalleryMode) "List" else "Photos",
            color = if (showPhotoGalleryMode) Color.White else ElvoraPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
          )
        }
      }
      Spacer(modifier = Modifier.height(10.dp))

      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(categories, key = { it }) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat, fontSize = 12.sp) }
          )
        }
      }
      Spacer(modifier = Modifier.height(12.dp))

      if (filteredItems.isEmpty()) {
        Card(
          shape = RoundedCornerShape(16.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().padding(top = 16.dp).testTag("empty_menu_card")
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(
              Icons.Default.RestaurantMenu,
              contentDescription = null,
              tint = ElvoraPrimary,
              modifier = Modifier.size(54.dp)
            )
            Text(
              if (searchQuery.isNotBlank() || selectedCategory != "All") "No matching dishes found" else "Menu is currently empty",
              fontWeight = FontWeight.Bold,
              fontSize = 18.sp
            )
            Text(
              if (searchQuery.isNotBlank() || selectedCategory != "All") "Try searching with a different keyword or select 'All' categories."
              else "Populate your food list instantly with 20+ delicious dishes (Momos, Biryani, Pizzas, Burgers, Coffee, Combos & Desserts with full photo assets) or add custom dishes.",
              style = MaterialTheme.typography.bodyMedium,
              color = ElvoraGrayText,
              textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = { viewModel.loadMissingDemoData() },
                colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("load_demo_dishes_button")
              ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Load 20+ Dishes")
              }
              OutlinedButton(
                onClick = { openAddDialog() },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_dish_empty_button")
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add Dish")
              }
            }
            TextButton(
              onClick = { viewModel.navigateTo(ElvoraScreen.QrMenuHub) },
              modifier = Modifier.testTag("go_to_qr_menu_button")
            ) {
              Icon(Icons.Default.QrCode, contentDescription = null, modifier = Modifier.size(16.dp), tint = ElvoraPrimary)
              Spacer(Modifier.width(6.dp))
              Text("Go to Digital QR Menu & Table QRs", color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      } else if (showPhotoGalleryMode) {
        // Show All Food Photos Grid
        LazyVerticalGrid(
          columns = GridCells.Adaptive(minSize = 154.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize()
        ) {
          items(filteredItems, key = { it.id }) { item ->
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
              modifier = Modifier.clickable { previewingItem = item }
            ) {
              Column {
                Box(modifier = Modifier.fillMaxWidth().height(136.dp)) {
                  DishImage(
                    imageUrl = item.imageUrl,
                    contentDescription = item.name,
                    fallbackIconSize = 40.dp,
                    modifier = Modifier.fillMaxSize()
                  )
                  Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = ElvoraPrimary,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp)
                  ) {
                    Text(
                      "$curr ${String.format("%,.0f", item.price)}",
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp
                    )
                  }
                  IconButton(
                    onClick = { openEditDialog(item) },
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .padding(6.dp)
                      .size(30.dp)
                      .clip(CircleShape)
                      .background(Color.White.copy(alpha = 0.9f))
                  ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit Dish", tint = ElvoraBlue, modifier = Modifier.size(16.dp))
                  }
                }
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text("${item.category} • ${item.expectedPrepMinutes}m", fontSize = 11.sp, color = ElvoraGrayText)
                }
              }
            }
          }
        }
      } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          // Horizontal All Food Photos Strip
          item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text("All Dish Photos", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraGrayText)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filteredItems, key = { "photo_strip_${it.id}" }) { item ->
                  Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.width(108.dp).clickable { previewingItem = item }
                  ) {
                    Column(
                      modifier = Modifier.padding(7.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      DishImage(
                        imageUrl = item.imageUrl,
                        contentDescription = item.name,
                        fallbackIconSize = 24.dp,
                        modifier = Modifier
                          .size(64.dp)
                          .clip(RoundedCornerShape(10.dp))
                          .border(1.dp, ElvoraBorderColor, RoundedCornerShape(10.dp))
                      )
                      Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                      Text("$curr ${String.format("%,.0f", item.price)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                    }
                  }
                }
              }
            }
          }

          items(filteredItems, key = { it.id }) { item ->
            Card(
              modifier = Modifier.clickable { openEditDialog(item) }.testTag("menu_item_card_${item.id}"),
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
              Row(
                modifier = Modifier.padding(14.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                DishImage(
                  imageUrl = item.imageUrl,
                  contentDescription = item.name,
                  modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, ElvoraBorderColor, RoundedCornerShape(12.dp))
                    .clickable { previewingItem = item },
                  fallbackIconSize = 30.dp
                )

                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f, fill = false))
                    Surface(
                      shape = RoundedCornerShape(4.dp),
                      color = if (item.isVeg) ElvoraGreen.copy(alpha = 0.15f) else ElvoraPrimary.copy(alpha = 0.15f)
                    ) {
                      Text(
                        if (item.isVeg) "VEG" else "NON-VEG",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (item.isVeg) ElvoraGreen else ElvoraPrimary
                      )
                    }
                  }
                  Spacer(modifier = Modifier.height(2.dp))
                  Text(
                    "${item.category} • $curr ${String.format("%,.0f", item.price)} • ${item.expectedPrepMinutes}m",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ElvoraPrimary
                  )
                  if (item.description.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(item.description, fontSize = 12.sp, color = ElvoraGrayText, maxLines = 2)
                  }
                  Spacer(modifier = Modifier.height(6.dp))
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                      shape = RoundedCornerShape(4.dp),
                      color = if (item.isAvailable) ElvoraGreen.copy(alpha = 0.12f) else Color.Gray.copy(alpha = 0.2f)
                    ) {
                      Text(
                        if (item.isAvailable) "Available" else "Out of Stock",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.isAvailable) ElvoraGreen else ElvoraGrayText
                      )
                    }
                    if (item.isFeatured) {
                      Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = ElvoraYellow.copy(alpha = 0.18f)
                      ) {
                        Text(
                          "Featured",
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                          fontSize = 10.sp,
                          fontWeight = FontWeight.Bold,
                          color = ElvoraYellow
                        )
                      }
                    }
                  }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  if (searchQuery.isBlank() && selectedCategory == "All") {
                    Row {
                      IconButton(
                        onClick = { viewModel.moveMenuItemOrder(item, moveUp = true) },
                        modifier = Modifier.size(30.dp).testTag("move_dish_up_${item.id}")
                      ) {
                        Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Move Up", tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
                      }
                      IconButton(
                        onClick = { viewModel.moveMenuItemOrder(item, moveUp = false) },
                        modifier = Modifier.size(30.dp).testTag("move_dish_down_${item.id}")
                      ) {
                        Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Move Down", tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
                      }
                    }
                  }
                  Row {
                    IconButton(onClick = { openEditDialog(item) }, modifier = Modifier.size(34.dp)) {
                      Icon(Icons.Default.Edit, contentDescription = "Edit Dish", tint = ElvoraBlue, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { viewModel.deleteMenuItem(item) }, modifier = Modifier.size(34.dp)) {
                      Icon(Icons.Default.Delete, contentDescription = "Delete", tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    previewingItem?.let { item ->
      FullPhotoViewerDialog(
        title = item.name,
        subtitle = "${item.category} • ~${item.expectedPrepMinutes} min • ${item.description}",
        badgeText = "$curr ${String.format("%,.0f", item.price)}",
        imageUrl = item.imageUrl,
        isStaff = false,
        onEditClick = { openEditDialog(item) },
        onDismiss = { previewingItem = null }
      )
    }

    if (showItemDialog) {
      AlertDialog(
        onDismissRequest = { showItemDialog = false },
        title = {
          Text(if (editingItem == null) "Add & Customize Dish" else "Edit Menu Dish & Photo", fontWeight = FontWeight.Bold)
        },
        text = {
          Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // Camera & Gallery Photo Picker Preview
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              if (imageUrl.isNotBlank()) {
                DishImage(
                  imageUrl = imageUrl,
                  contentDescription = "Dish Photo Preview",
                  modifier = Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)),
                  fallbackIconSize = 26.dp
                )
              } else {
                Box(
                  modifier = Modifier
                    .size(68.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(ElvoraPrimary.copy(alpha = 0.12f)),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = ElvoraPrimary)
                }
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  Button(
                    onClick = { photoController.launchCamera() },
                    colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("dish_camera_photo_button")
                  ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Camera Photo", tint = Color.White, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Camera", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                  }
                  OutlinedButton(
                    onClick = { photoController.launchGallery() },
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f).testTag("pick_gallery_photo_button")
                  ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery Photo", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Gallery", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                  }
                }
                if (imageUrl.isNotBlank()) {
                  TextButton(
                    onClick = { imageUrl = "" },
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.height(26.dp)
                  ) {
                    Text("Remove Photo", fontSize = 11.sp, color = ElvoraPrimary)
                  }
                }
              }
            }

            OutlinedTextField(
              value = if (imageUrl.startsWith("https://")) imageUrl else "",
              onValueChange = { imageUrl = it.trim() },
              label = { Text("Or Paste Public HTTPS Image URL (Optional)") },
              placeholder = { Text("https://example.com/dish.jpg") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("dish_https_image_input")
            )

            OutlinedTextField(
              value = name,
              onValueChange = { name = it },
              label = { Text("Dish Name") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("dish_name_input")
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(listOf("Combo Offers", "Snacks", "Appetizers", "Main Course", "Coffee", "Beverages", "Desserts")) { quickCat ->
                FilterChip(
                  selected = category == quickCat,
                  onClick = {
                    category = quickCat
                    if (quickCat == "Combo Offers") isCombo = true
                  },
                  label = { Text(quickCat, fontSize = 11.sp) }
                )
              }
            }

            OutlinedTextField(
              value = category,
              onValueChange = { category = it },
              label = { Text("Category") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = price,
                onValueChange = { price = it },
                label = { Text("Price ($curr)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("dish_price_input")
              )
              OutlinedTextField(
                value = prepMinutes,
                onValueChange = { prepMinutes = it.filter { ch -> ch.isDigit() } },
                label = { Text("Prep (min)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
            }

            OutlinedTextField(
              value = description,
              onValueChange = { description = it },
              label = { Text("Description / Customization Notes") },
              modifier = Modifier.fillMaxWidth()
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Vegetarian", fontSize = 13.sp, fontWeight = FontWeight.Medium)
              Switch(checked = isVeg, onCheckedChange = { isVeg = it })
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Available in Menu", fontSize = 13.sp, fontWeight = FontWeight.Medium)
              Switch(checked = isAvailable, onCheckedChange = { isAvailable = it })
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text("Featured Dish", fontSize = 13.sp, fontWeight = FontWeight.Medium)
              Switch(checked = isFeatured, onCheckedChange = { isFeatured = it })
            }

            HorizontalDivider()
            Text("Dish Customizations & Add-ons", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
            OutlinedTextField(
              value = sizesConfig,
              onValueChange = { sizesConfig = it },
              label = { Text("Sizes (e.g. Regular:0,Large:80)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = addonsConfig,
              onValueChange = { addonsConfig = it },
              label = { Text("Add-ons (e.g. Extra Cheese:60)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
              value = extrasConfig,
              onValueChange = { extrasConfig = it },
              label = { Text("Extras (e.g. Spicy Achar:30)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Enable Spice Level", fontSize = 13.sp)
              Switch(checked = enableSpiceLevel, onCheckedChange = { enableSpiceLevel = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Enable Sugar Level", fontSize = 13.sp)
              Switch(checked = enableSugarLevel, onCheckedChange = { enableSugarLevel = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Enable Ice Level", fontSize = 13.sp)
              Switch(checked = enableIceLevel, onCheckedChange = { enableIceLevel = it })
            }
            HorizontalDivider()
            Text("Combo & Special Offer Pricing", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("Combo Meal Offer", fontSize = 13.sp, fontWeight = FontWeight.Medium)
              Switch(checked = isCombo, onCheckedChange = { isCombo = it })
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              OutlinedTextField(
                value = originalPrice,
                onValueChange = { originalPrice = it.filter { ch -> ch.isDigit() || ch == '.' } },
                label = { Text("Original Price") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
              OutlinedTextField(
                value = offerBadge,
                onValueChange = { offerBadge = it },
                label = { Text("Offer Tag (e.g. 20% OFF)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
              )
            }
          }
        },
        confirmButton = {
          Button(
            onClick = {
              val cleanName = name.trim()
              if (cleanName.isNotBlank()) {
                val target = editingItem
                val itemToSave = MenuItemEntity(
                  id = target?.id ?: 0L,
                  restaurantId = viewModel.activeRestaurantId,
                  name = cleanName,
                  category = category.trim().ifBlank { "Main Course" },
                  price = price.toDoubleOrNull() ?: 250.0,
                  description = description.trim(),
                  imageUrl = imageUrl,
                  isVeg = isVeg,
                  isAvailable = isAvailable,
                  isFeatured = isFeatured,
                  expectedPrepMinutes = prepMinutes.toIntOrNull()?.coerceAtLeast(1) ?: 10,
                  sizesConfig = sizesConfig.trim(),
                  addonsConfig = addonsConfig.trim(),
                  extrasConfig = extrasConfig.trim(),
                  enableSpiceLevel = enableSpiceLevel,
                  enableSugarLevel = enableSugarLevel,
                  enableIceLevel = enableIceLevel,
                  originalPrice = originalPrice.toDoubleOrNull() ?: 0.0,
                  offerBadge = offerBadge.trim(),
                  isCombo = isCombo,
                  sortOrder = target?.sortOrder ?: ((menuItems.maxOfOrNull { it.sortOrder } ?: menuItems.size) + 1)
                )
                if (target == null) {
                  viewModel.addMenuItem(itemToSave)
                } else {
                  viewModel.updateMenuItem(itemToSave)
                }
                showItemDialog = false
              }
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            modifier = Modifier.testTag("save_menu_item_button")
          ) {
            Text(if (editingItem == null) "Save Dish" else "Update Dish", color = Color.White)
          }
        },
        dismissButton = {
          TextButton(onClick = { showItemDialog = false }) { Text("Cancel") }
        }
      )
    }
  }
}
