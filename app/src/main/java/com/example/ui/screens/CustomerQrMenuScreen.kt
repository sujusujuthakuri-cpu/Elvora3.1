package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.*
import com.example.location.GoogleMapsLocationHelper
import com.example.ui.components.DishImage
import com.example.ui.theme.*
import com.example.ui.viewmodel.CustomerSubScreen
import com.example.ui.viewmodel.ElvoraViewModel
import com.example.util.rememberLiveTimeGreeting

private val CustomerBgColor = Color(0xFFF7F7F7)

@Composable
fun CustomerSelfOrderingHost(
  viewModel: ElvoraViewModel,
  onScanAnotherQr: (() -> Unit)? = null
) {
  val subScreen = viewModel.customerSubView
  when (subScreen) {
    is CustomerSubScreen.Menu -> CustomerQrMenuScreen(viewModel, onScanAnotherQr = onScanAnotherQr)
    is CustomerSubScreen.Cart -> CustomerCartScreen(viewModel)
    is CustomerSubScreen.Checkout -> CustomerCheckoutScreen(viewModel)
    is CustomerSubScreen.Confirmation -> CustomerOrderConfirmationScreen(viewModel)
    is CustomerSubScreen.Tracking -> CustomerOrderTrackingScreen(viewModel)
  }
}

@Composable
fun CustomerQrMenuScreen(
  viewModel: ElvoraViewModel,
  onScanAnotherQr: (() -> Unit)? = null
) {
  val context = LocalContext.current
  val liveGreeting = rememberLiveTimeGreeting()
  val restaurant = viewModel.customerRestaurant
  val qrCode = viewModel.customerQrCode
  val settings = viewModel.customerQrSettings ?: DemoDataProvider.demoQrSettings()
  val menuItems by viewModel.customerMenuItems.collectAsStateWithLifecycle()
  val sessionOrders by viewModel.customerSessionOrders.collectAsStateWithLifecycle()
  val cart = viewModel.customerCart

  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by remember { mutableStateOf("All") }
  var customizingDish by remember { mutableStateOf<MenuItemEntity?>(null) }

  val curr = if (restaurant?.currency?.contains("USD", ignoreCase = true) == true) "$" else "Rs."

  val baseCategories = listOf(
    "All", "Breakfast", "Coffee", "Tea", "Cold Drinks", "Snacks", "Pizza", "Burgers", "Main Course", "Desserts"
  )
  val categories = remember(menuItems) {
    val itemCats = menuItems.map { it.category }.distinct()
    (baseCategories + itemCats).distinct()
  }

  val visibleMenuItems = remember(menuItems, settings.showSoldOutItems) {
    if (settings.showSoldOutItems) menuItems else menuItems.filter { it.isAvailable }
  }

  val featuredItems = remember(visibleMenuItems) {
    visibleMenuItems.filter { it.isFeatured && it.isAvailable }
  }
  val popularItems = remember(visibleMenuItems) {
    visibleMenuItems.filter { it.isAvailable }.take(5)
  }

  val filteredItems = remember(visibleMenuItems, selectedCategory, searchQuery) {
    visibleMenuItems.filter { item ->
      val catMatch = selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
      val searchMatch = searchQuery.isBlank() ||
        item.name.contains(searchQuery, ignoreCase = true) ||
        item.description.contains(searchQuery, ignoreCase = true) ||
        item.category.contains(searchQuery, ignoreCase = true)
      catMatch && searchMatch
    }
  }

  val cartCount by remember { derivedStateOf { cart.sumOf { it.quantity } } }
  val cartSubtotal by remember { derivedStateOf { cart.sumOf { it.lineTotal } } }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(CustomerBgColor)
      .statusBarsPadding()
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 760.dp)
        .align(Alignment.TopCenter)
    ) {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = if (cartCount > 0) 96.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Hero Cover Header with Restaurant Logo, Name, Table Badge & Welcome Message
        item {
          Box(modifier = Modifier.fillMaxWidth().height(215.dp)) {
            val coverUrl = restaurant?.coverImageUrl.orEmpty()
            if (coverUrl.isNotBlank() && coverUrl != "res:img_restaurant_cover") {
              coil.compose.AsyncImage(
                model = coverUrl,
                contentDescription = restaurant?.restaurantName ?: "Restaurant Cover",
                contentScale = ContentScale.Crop,
                placeholder = painterResource(id = R.drawable.img_restaurant_cover),
                error = painterResource(id = R.drawable.img_restaurant_cover),
                modifier = Modifier.fillMaxSize()
              )
            } else {
              Image(
                painter = painterResource(id = R.drawable.img_restaurant_cover),
                contentDescription = restaurant?.restaurantName ?: "Restaurant Cover",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
              )
            }
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.55f), Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.85f))
                  )
                )
            )

            // Top bar actions
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier.clickable { viewModel.exitCustomerMenu() }
              ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit Menu", tint = Color.White, modifier = Modifier.size(16.dp))
                  Spacer(modifier = Modifier.width(4.dp))
                  Text("Exit", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                if (onScanAnotherQr != null) {
                  Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                      .clickable { onScanAnotherQr() }
                      .testTag("customer_rescan_qr")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                      Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Another QR", tint = Color.White, modifier = Modifier.size(15.dp))
                      Text("Scan QR", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                  }
                }

                Surface(shape = RoundedCornerShape(20.dp), color = ElvoraPrimary) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                  ) {
                    Icon(Icons.Default.TableRestaurant, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text(
                      qrCode?.let { if (it.qrType == "TABLE") "Table ${it.tableNumber}" else it.tableLabel } ?: "Table Menu",
                      color = Color.White,
                      fontWeight = FontWeight.Bold,
                      fontSize = 12.sp
                    )
                  }
                }
              }
            }

            // Bottom Restaurant Info
            Row(
              modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Image(
                painter = painterResource(id = R.drawable.ic_elvora_logo),
                contentDescription = "ELVORA Logo",
                modifier = Modifier
                  .size(56.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .border(2.dp, Color.White, RoundedCornerShape(14.dp))
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  restaurant?.restaurantName ?: "ELVORA Restaurant",
                  color = Color.White,
                  fontWeight = FontWeight.Bold,
                  fontSize = 19.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  "${restaurant?.restaurantType ?: "Restaurant"} • ${restaurant?.address ?: ""}",
                  color = Color.LightGray,
                  fontSize = 12.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }

        // Welcome Banner & Live Session Tracking Bar
        item {
          Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Card(
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = Color.White),
              elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(modifier = Modifier.size(34.dp).clip(CircleShape).background(ElvoraPrimary.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                  Icon(liveGreeting.icon, contentDescription = liveGreeting.greeting, tint = ElvoraPrimary, modifier = Modifier.size(18.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    "${liveGreeting.greeting}! • ${liveGreeting.formattedTime}",
                    fontSize = 12.sp,
                    color = ElvoraPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("customer_greeting_text")
                  )
                  Text(
                    settings.welcomeMessage.ifBlank { "Welcome! Tap any dish to customize and order." },
                    fontSize = 12.sp,
                    color = ElvoraCharcoal,
                    fontWeight = FontWeight.Medium
                  )
                  if (!settings.selfOrderingEnabled) {
                    Text("View-Only Digital Menu Mode", fontSize = 11.sp, color = ElvoraPrimary, fontWeight = FontWeight.Bold)
                  }
                }
              }
            }

            if (restaurant != null && (restaurant.address.isNotBlank() || restaurant.phone.isNotBlank())) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White,
                  shadowElevation = 1.dp,
                  modifier = Modifier
                    .weight(1f)
                    .clickable {
                      GoogleMapsLocationHelper.openInGoogleMaps(
                        context = context,
                        latitude = restaurant.latitude,
                        longitude = restaurant.longitude,
                        label = restaurant.restaurantName,
                        customUrl = restaurant.googleMapsUrl
                      )
                    }
                    .testTag("customer_open_google_maps")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(Icons.Default.Map, contentDescription = "Open Google Maps", tint = Color(0xFF1A73E8), modifier = Modifier.size(16.dp))
                    Text(
                      restaurant.address.ifBlank { restaurant.city },
                      fontSize = 11.sp,
                      fontWeight = FontWeight.SemiBold,
                      color = ElvoraCharcoal,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f)
                    )
                    Text("Map", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A73E8))
                  }
                }

                if (restaurant.phone.isNotBlank()) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    shadowElevation = 1.dp,
                    modifier = Modifier
                      .clickable { GoogleMapsLocationHelper.dialPhoneNumber(context, restaurant.phone) }
                      .testTag("customer_call_restaurant")
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                      Icon(Icons.Default.Phone, contentDescription = "Call Restaurant", tint = ElvoraGreen, modifier = Modifier.size(15.dp))
                      Text(restaurant.phone, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElvoraGreen)
                    }
                  }
                }
              }
            }

            if (sessionOrders.isNotEmpty()) {
              val latestOrder = sessionOrders.first()
              Card(
                modifier = Modifier.fillMaxWidth().clickable { viewModel.trackCustomerOrder(latestOrder.id) },
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp).fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = ElvoraYellow, modifier = Modifier.size(18.dp))
                    Column {
                      Text("${sessionOrders.size} Active Table Order(s)", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                      Text("Latest: ${latestOrder.orderNumber} • ${latestOrder.status}", color = Color.LightGray, fontSize = 11.sp)
                    }
                  }
                  Text("Track Live →", color = ElvoraYellow, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
              }
            }
          }
        }

        // Search Bar
        item {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search dishes, coffee, momo, pizza...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            trailingIcon = {
              if (searchQuery.isNotBlank()) {
                IconButton(onClick = { searchQuery = "" }) {
                  Icon(Icons.Default.Clear, contentDescription = "Clear search")
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
              focusedContainerColor = Color.White,
              unfocusedContainerColor = Color.White
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).testTag("customer_menu_search")
          )
        }

        // Category Filter Chips
        item {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            items(categories, key = { it }) { cat ->
              val isSelected = selectedCategory == cat
              FilterChip(
                selected = isSelected,
                onClick = { selectedCategory = cat },
                label = { Text(cat, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = ElvoraPrimary,
                  selectedLabelColor = Color.White,
                  containerColor = Color.White,
                  labelColor = ElvoraCharcoal
                )
              )
            }
          }
        }

        // Featured Dishes Carousel (shown when on "All" and not searching)
        if (selectedCategory == "All" && searchQuery.isBlank() && featuredItems.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                "Featured Picks",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = ElvoraCharcoal,
                modifier = Modifier.padding(horizontal = 16.dp)
              )
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                items(featuredItems, key = { "feat_${it.id}" }) { item ->
                  FeaturedCustomerDishCard(
                    item = item,
                    curr = curr,
                    canOrder = settings.selfOrderingEnabled && item.isAvailable,
                    onClick = { customizingDish = item }
                  )
                }
              }
            }
          }
        }

        // Popular Food Row
        if (selectedCategory == "All" && searchQuery.isBlank() && popularItems.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                "Popular Dishes",
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = ElvoraCharcoal,
                modifier = Modifier.padding(horizontal = 16.dp)
              )
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                items(popularItems, key = { "pop_${it.id}" }) { item ->
                  AssistChip(
                    onClick = { if (item.isAvailable) customizingDish = item },
                    label = { Text("${item.name} • $curr ${String.format("%.0f", item.price)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                    leadingIcon = { Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = Color.White)
                  )
                }
              }
            }
          }
        }

        // Main Menu Section Header
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              if (selectedCategory == "All") "Full Menu (${filteredItems.size})" else "$selectedCategory (${filteredItems.size})",
              fontWeight = FontWeight.Bold,
              fontSize = 17.sp,
              color = ElvoraCharcoal
            )
          }
        }

        if (filteredItems.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              shape = RoundedCornerShape(14.dp),
              colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
              Column(modifier = Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.SearchOff, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(40.dp))
                Spacer(modifier = Modifier.height(6.dp))
                Text("No matching dishes found", color = ElvoraGrayText, fontWeight = FontWeight.Medium)
              }
            }
          }
        } else {
          items(filteredItems, key = { it.id }) { item ->
            CustomerMenuFoodCard(
              item = item,
              curr = curr,
              canOrder = settings.selfOrderingEnabled && item.isAvailable,
              onSelect = { if (item.isAvailable) customizingDish = item }
            )
          }
        }
      }
    }

    // Sticky Bottom Floating Cart Button
    AnimatedVisibility(
      visible = cartCount > 0 && settings.selfOrderingEnabled,
      enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .widthIn(max = 720.dp)
        .navigationBarsPadding()
        .padding(16.dp)
    ) {
      Button(
        onClick = { viewModel.openCustomerSubView(CustomerSubScreen.Cart) },
        colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
        shape = RoundedCornerShape(16.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 8.dp),
        modifier = Modifier.fillMaxWidth().height(56.dp).testTag("sticky_cart_button")
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.22f)) {
              Text(
                cartCount.toString(),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
              )
            }
            Text("View Cart", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$curr ${String.format("%,.0f", cartSubtotal)}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Icon(Icons.Default.ShoppingCartCheckout, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
          }
        }
      }
    }
  }

  customizingDish?.let { dish ->
    FoodCustomizationSheet(
      dish = dish,
      curr = curr,
      canOrder = settings.selfOrderingEnabled && dish.isAvailable,
      initialLine = null,
      onDismiss = { customizingDish = null },
      onConfirm = { cartLine ->
        viewModel.addToCustomerCart(cartLine)
        customizingDish = null
      }
    )
  }
}

@Composable
private fun FeaturedCustomerDishCard(
  item: MenuItemEntity,
  curr: String,
  canOrder: Boolean,
  onClick: () -> Unit
) {
  Card(
    modifier = Modifier.width(185.dp).clickable { onClick() },
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color.White),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Box {
        DishImage(
          imageUrl = item.imageUrl,
          contentDescription = item.name,
          modifier = Modifier.fillMaxWidth().height(108.dp).clip(RoundedCornerShape(12.dp)),
          fallbackIconSize = 34.dp
        )
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = ElvoraPrimary,
          modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
        ) {
          Text("FEATURED", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
        }
      }
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        VegNonVegDot(item.isVeg)
        Text(item.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraCharcoal, maxLines = 1, overflow = TextOverflow.Ellipsis)
      }
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("$curr ${String.format("%,.0f", item.price)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraPrimary)
        if (canOrder) {
          Surface(shape = RoundedCornerShape(8.dp), color = ElvoraPrimary.copy(alpha = 0.12f)) {
            Text("+ Add", modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = ElvoraPrimary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
          }
        }
      }
    }
  }
}

@Composable
private fun CustomerMenuFoodCard(
  item: MenuItemEntity,
  curr: String,
  canOrder: Boolean,
  onSelect: () -> Unit
) {
  val hasCustomOptions = remember(item) {
    item.sizesConfig.isNotBlank() ||
      item.addonsConfig.isNotBlank() ||
      item.extrasConfig.isNotBlank() ||
      item.enableSpiceLevel ||
      item.enableSugarLevel ||
      item.enableIceLevel
  }

  Card(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp)
      .alpha(if (item.isAvailable) 1f else 0.65f)
      .clickable(enabled = item.isAvailable) { onSelect() }
      .testTag("customer_food_card_${item.id}"),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = Color.White),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Row(
      modifier = Modifier.padding(12.dp).fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          VegNonVegDot(item.isVeg)
          Text(
            if (item.isVeg) "VEG" else "NON-VEG",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (item.isVeg) ElvoraGreen else ElvoraPrimary
          )
          Surface(
            shape = RoundedCornerShape(4.dp),
            color = if (item.isAvailable) ElvoraGreen.copy(alpha = 0.12f) else Color.Gray.copy(alpha = 0.2f)
          ) {
            Text(
              if (item.isAvailable) "Available" else "Sold Out",
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = if (item.isAvailable) ElvoraGreen else ElvoraGrayText
            )
          }
        }
        Text(item.name, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraCharcoal)
        if (item.description.isNotBlank()) {
          Text(item.description, fontSize = 12.sp, color = ElvoraGrayText, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("$curr ${String.format("%,.0f", item.price)}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ElvoraPrimary)
          Text("• ${item.expectedPrepMinutes} mins", fontSize = 11.sp, color = ElvoraGrayText)
          if (hasCustomOptions) {
            Text("• Customizable", fontSize = 11.sp, color = ElvoraBlue, fontWeight = FontWeight.Medium)
          }
        }
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        DishImage(
          imageUrl = item.imageUrl,
          contentDescription = item.name,
          modifier = Modifier.size(86.dp).clip(RoundedCornerShape(12.dp)),
          fallbackIconSize = 30.dp
        )
        if (canOrder) {
          Button(
            onClick = onSelect,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.height(32.dp).testTag("add_food_btn_${item.id}")
          ) {
            Text(if (hasCustomOptions) "Customize" else "+ Add", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
          }
        } else if (!item.isAvailable) {
          Text("Sold Out", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElvoraGrayText)
        }
      }
    }
  }
}

@Composable
private fun VegNonVegDot(isVeg: Boolean) {
  val color = if (isVeg) ElvoraGreen else ElvoraPrimary
  Box(
    modifier = Modifier
      .size(14.dp)
      .border(1.5.dp, color, RoundedCornerShape(3.dp)),
    contentAlignment = Alignment.Center
  ) {
    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color))
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodCustomizationSheet(
  dish: MenuItemEntity,
  curr: String,
  canOrder: Boolean,
  initialLine: CustomerCartLine?,
  onDismiss: () -> Unit,
  onConfirm: (CustomerCartLine) -> Unit
) {
  val sizes = remember(dish.sizesConfig) { MenuCustomizationParser.parseOptionPairs(dish.sizesConfig) }
  val addons = remember(dish.addonsConfig) { MenuCustomizationParser.parseOptionPairs(dish.addonsConfig) }
  val extras = remember(dish.extrasConfig) { MenuCustomizationParser.parseOptionPairs(dish.extrasConfig) }

  var selectedSize by remember(dish.id, initialLine) {
    mutableStateOf(initialLine?.selectedSize ?: sizes.firstOrNull())
  }
  var selectedAddons by remember(dish.id, initialLine) {
    mutableStateOf(initialLine?.selectedAddons ?: emptyList())
  }
  var selectedExtras by remember(dish.id, initialLine) {
    mutableStateOf(initialLine?.selectedExtras ?: emptyList())
  }
  var spiceLevel by remember(dish.id, initialLine) {
    mutableStateOf(initialLine?.spiceLevel ?: if (dish.enableSpiceLevel) "Medium" else null)
  }
  var sugarLevel by remember(dish.id, initialLine) {
    mutableStateOf(initialLine?.sugarLevel ?: if (dish.enableSugarLevel) "Normal" else null)
  }
  var iceLevel by remember(dish.id, initialLine) {
    mutableStateOf(initialLine?.iceLevel ?: if (dish.enableIceLevel) "Regular Ice" else null)
  }
  var quantity by remember(dish.id, initialLine) { mutableIntStateOf(initialLine?.quantity ?: 1) }
  var specialInstructions by remember(dish.id, initialLine) {
    mutableStateOf(initialLine?.specialInstructions ?: "")
  }

  val unitExtra = (selectedSize?.extraPrice ?: 0.0) +
    selectedAddons.sumOf { it.extraPrice } +
    selectedExtras.sumOf { it.extraPrice }
  val totalPrice = (dish.price + unitExtra) * quantity

  ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      DishImage(
        imageUrl = dish.imageUrl,
        contentDescription = dish.name,
        modifier = Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(16.dp)),
        fallbackIconSize = 48.dp
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            VegNonVegDot(dish.isVeg)
            Text(dish.category, fontSize = 11.sp, color = ElvoraGrayText, fontWeight = FontWeight.SemiBold)
          }
          Text(dish.name, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ElvoraCharcoal)
        }
        Text("$curr ${String.format("%,.0f", dish.price)}", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = ElvoraPrimary)
      }

      if (dish.description.isNotBlank()) {
        Text(dish.description, fontSize = 13.sp, color = ElvoraGrayText)
      }

      // Only show options configured by the restaurant!
      if (sizes.isNotEmpty()) {
        HorizontalDivider()
        Text("Select Size", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          sizes.forEach { opt ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .clickable { selectedSize = opt }
                .padding(vertical = 6.dp, horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = selectedSize == opt, onClick = { selectedSize = opt })
                Text(opt.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
              }
              Text(
                if (opt.extraPrice > 0) "+$curr ${String.format("%.0f", opt.extraPrice)}" else "Included",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (opt.extraPrice > 0) ElvoraPrimary else ElvoraGrayText
              )
            }
          }
        }
      }

      if (addons.isNotEmpty()) {
        HorizontalDivider()
        Text("Add-ons (Optional)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        addons.forEach { opt ->
          val checked = selectedAddons.any { it.name == opt.name }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable {
                selectedAddons = if (checked) selectedAddons.filterNot { it.name == opt.name } else selectedAddons + opt
              }
              .padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = checked,
                onCheckedChange = { isChecked ->
                  selectedAddons = if (isChecked) selectedAddons + opt else selectedAddons.filterNot { it.name == opt.name }
                }
              )
              Text(opt.name, fontSize = 14.sp)
            }
            Text("+$curr ${String.format("%.0f", opt.extraPrice)}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ElvoraPrimary)
          }
        }
      }

      if (extras.isNotEmpty()) {
        HorizontalDivider()
        Text("Extras", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        extras.forEach { opt ->
          val checked = selectedExtras.any { it.name == opt.name }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .clickable {
                selectedExtras = if (checked) selectedExtras.filterNot { it.name == opt.name } else selectedExtras + opt
              }
              .padding(vertical = 4.dp, horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = checked,
                onCheckedChange = { isChecked ->
                  selectedExtras = if (isChecked) selectedExtras + opt else selectedExtras.filterNot { it.name == opt.name }
                }
              )
              Text(opt.name, fontSize = 14.sp)
            }
            Text(
              if (opt.extraPrice > 0) "+$curr ${String.format("%.0f", opt.extraPrice)}" else "Free",
              fontSize = 13.sp,
              fontWeight = FontWeight.SemiBold,
              color = ElvoraPrimary
            )
          }
        }
      }

      if (dish.enableSpiceLevel) {
        HorizontalDivider()
        Text("Spice Level", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(listOf("Mild", "Medium", "Spicy", "Extra Hot")) { lvl ->
            FilterChip(selected = spiceLevel == lvl, onClick = { spiceLevel = lvl }, label = { Text(lvl, fontSize = 12.sp) })
          }
        }
      }

      if (dish.enableSugarLevel) {
        HorizontalDivider()
        Text("Sugar Level", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(listOf("No Sugar", "Less Sugar", "Normal", "Extra Sweet")) { lvl ->
            FilterChip(selected = sugarLevel == lvl, onClick = { sugarLevel = lvl }, label = { Text(lvl, fontSize = 12.sp) })
          }
        }
      }

      if (dish.enableIceLevel) {
        HorizontalDivider()
        Text("Ice Level", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(listOf("No Ice", "Less Ice", "Regular Ice", "Extra Ice")) { lvl ->
            FilterChip(selected = iceLevel == lvl, onClick = { iceLevel = lvl }, label = { Text(lvl, fontSize = 12.sp) })
          }
        }
      }

      if (canOrder) {
        OutlinedTextField(
          value = specialInstructions,
          onValueChange = { specialInstructions = it },
          label = { Text("Special Instructions (e.g. Less oil, no onion)") },
          singleLine = true,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().testTag("food_special_instructions")
        )

        Row(
          modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .border(1.dp, ElvoraBorderColor, RoundedCornerShape(12.dp)),
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(onClick = { if (quantity > 1) quantity-- }) {
              Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
            }
            Text(quantity.toString(), fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.padding(horizontal = 6.dp))
            IconButton(onClick = { quantity++ }) {
              Icon(Icons.Default.Add, contentDescription = "Increase quantity")
            }
          }

          Button(
            onClick = {
              onConfirm(
                CustomerCartLine(
                  cartLineId = initialLine?.cartLineId ?: java.util.UUID.randomUUID().toString(),
                  menuItem = dish,
                  quantity = quantity,
                  selectedSize = selectedSize,
                  selectedAddons = selectedAddons,
                  selectedExtras = selectedExtras,
                  spiceLevel = spiceLevel,
                  sugarLevel = sugarLevel,
                  iceLevel = iceLevel,
                  specialInstructions = specialInstructions.trim()
                )
              )
            },
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).height(50.dp).testTag("confirm_add_to_cart")
          ) {
            Text(
              "${if (initialLine == null) "Add to Cart" else "Update"} • $curr ${String.format("%,.0f", totalPrice)}",
              color = Color.White,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp
            )
          }
        }
      }
    }
  }
}
