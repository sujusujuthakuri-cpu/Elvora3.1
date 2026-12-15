package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.InventoryItemEntity
import com.example.data.OrderEntity
import com.example.data.ShiftClosingEntity
import com.example.ui.theme.*

@Composable
fun DishImage(
  imageUrl: String,
  contentDescription: String,
  modifier: Modifier = Modifier,
  fallbackIconSize: Dp = 28.dp
) {
  val bundledResId = when (imageUrl) {
    "res:img_dish_momo" -> R.drawable.img_dish_momo
    "res:img_dish_biryani" -> R.drawable.img_dish_biryani
    "res:img_dish_thali" -> R.drawable.img_dish_thali
    "res:img_dish_beverage" -> R.drawable.img_dish_beverage
    else -> null
  }
  when {
    bundledResId != null -> {
      Image(
        painter = painterResource(id = bundledResId),
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
      )
    }
    imageUrl.isNotBlank() -> {
      val context = LocalContext.current
      val request = remember(imageUrl, context) {
        ImageRequest.Builder(context)
          .data(imageUrl)
          .crossfade(true)
          .build()
      }
      AsyncImage(
        model = request,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = modifier
      )
    }
    else -> {
      Box(
        modifier = modifier.background(ElvoraPrimary.copy(alpha = 0.08f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          Icons.Default.Restaurant,
          contentDescription = contentDescription,
          tint = ElvoraPrimary,
          modifier = Modifier.size(fallbackIconSize)
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ElvoraTopAppBar(
  title: String,
  notificationCount: Int,
  isRevenueVisible: Boolean,
  onSearchClick: () -> Unit,
  onToggleRevenue: () -> Unit,
  onProfileClick: () -> Unit,
  onNotificationClick: () -> Unit
) {
  TopAppBar(
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
          painter = painterResource(id = R.drawable.ic_elvora_logo),
          contentDescription = "ELVORA Logo",
          modifier = Modifier.size(36.dp).clip(RoundedCornerShape(8.dp))
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column {
          Text("ELVORA", fontWeight = FontWeight.Bold, fontSize = 17.sp, letterSpacing = 1.5.sp)
          Text(title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
      }
    },
    actions = {
      IconButton(onClick = onSearchClick, modifier = Modifier.testTag("search_top_button")) {
        Icon(Icons.Default.Search, contentDescription = "Search")
      }
      IconButton(onClick = onToggleRevenue, modifier = Modifier.testTag("toggle_revenue_button")) {
        Icon(
          imageVector = if (isRevenueVisible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
          contentDescription = "Toggle Revenue Visibility"
        )
      }
      IconButton(onClick = onNotificationClick, modifier = Modifier.testTag("notification_button")) {
        BadgeBox(badgeChildCount = notificationCount) {
          Icon(Icons.Default.Notifications, contentDescription = "Notifications")
        }
      }
      IconButton(onClick = onProfileClick, modifier = Modifier.testTag("profile_top_button")) {
        Box(
          modifier =
            Modifier.size(32.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            Icons.Default.Person,
            contentDescription = "User Profile",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
          )
        }
      }
    },
    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
  )
}

@Composable
fun BadgeBox(badgeChildCount: Int, content: @Composable () -> Unit) {
  Box(contentAlignment = Alignment.TopEnd) {
    content()
    if (badgeChildCount > 0) {
      Box(
        modifier =
          Modifier.offset(x = 4.dp, y = (-4).dp)
            .size(16.dp)
            .clip(CircleShape)
            .background(ElvoraPrimary),
        contentAlignment = Alignment.Center
      ) {
        Text(
          if (badgeChildCount > 9) "9+" else badgeChildCount.toString(),
          fontSize = 9.sp,
          color = Color.White,
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}

@Composable
fun ElvoraBottomNavigationBar(
  currentRoute: String,
  onNavigate: (String) -> Unit,
  onQuickActionClick: () -> Unit
) {
  NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
    NavigationBarItem(
      icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
      label = { Text("Home") },
      selected = currentRoute == "Dashboard",
      onClick = { onNavigate("Dashboard") }
    )
    NavigationBarItem(
      icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = "Order") },
      label = { Text("Order") },
      selected = currentRoute == "Orders",
      onClick = { onNavigate("Orders") }
    )
    NavigationBarItem(
      icon = {
        Box(
          modifier =
            Modifier.size(44.dp)
              .clip(CircleShape)
              .background(ElvoraPrimary),
          contentAlignment = Alignment.Center
        ) {
          Icon(Icons.Default.Add, contentDescription = "Quick Actions", tint = Color.White)
        }
      },
      label = { Text("Quick", fontWeight = FontWeight.Bold) },
      selected = false,
      onClick = onQuickActionClick
    )
    NavigationBarItem(
      icon = {
        BadgedBox(
          badge = {
            Surface(
              shape = RoundedCornerShape(4.dp),
              color = Color.Gray.copy(alpha = 0.2f)
            ) {
              Text("🔒", fontSize = 9.sp)
            }
          }
        ) {
          Icon(Icons.Default.BarChart, contentDescription = "Analytics")
        }
      },
      label = { Text("Analytics 🔒") },
      selected = currentRoute == "Reports",
      onClick = { onNavigate("Reports") }
    )
    NavigationBarItem(
      icon = { Icon(Icons.Default.Dashboard, contentDescription = "Manage") },
      label = { Text("Manage") },
      selected = currentRoute == "Manage",
      onClick = { onNavigate("Manage") }
    )
  }
}

private data class QuickActionItem(
  val id: String,
  val title: String,
  val subtitle: String,
  val icon: ImageVector,
  val color: Color
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionBottomSheet(
  onDismiss: () -> Unit,
  onActionSelected: (String) -> Unit
) {
  var searchQuery by remember { mutableStateOf("") }

  val actions = remember {
    listOf(
      QuickActionItem("CreateOrder", "Create New Order (Dine-in / POS)", "Select table, add dishes & send KOT", Icons.Default.AddShoppingCart, ElvoraPrimary),
      QuickActionItem("SoundSettings", "Table & Order Notification Sounds", "Configure table chimes, volume & notification alerts", Icons.Default.NotificationsActive, ElvoraPrimary),
      QuickActionItem("QuickBilling", "Quick Billing & Counter POS", "Instant checkout & print receipt", Icons.Default.PointOfSale, ElvoraBlue),
      QuickActionItem("DeliveryOrder", "Delivery Order Dispatch", "Dispatch rider with delivery fee", Icons.Default.DeliveryDining, ElvoraPurple),
      QuickActionItem("AddIncome", "Record Other Income", "Log catering, tips, or misc income", Icons.Default.TrendingUp, ElvoraGreen),
      QuickActionItem("AddExpense", "Record Expense", "Log rent, utility, or staff expense", Icons.Default.MoneyOff, ElvoraPrimary),
      QuickActionItem("AddPurchase", "Record Purchase & Stock In", "Add supplier purchase & restock", Icons.Default.ShoppingBag, ElvoraYellow),
      QuickActionItem("Menu", "Customize Menu & Dish Photos", "Add dishes or pick gallery photo", Icons.Default.RestaurantMenu, ElvoraPrimary),
      QuickActionItem("QrMenuHub", "QR Digital Menu & Ordering Hub", "Generate table QRs, PNG/PDF & live orders", Icons.Default.QrCode2, ElvoraPrimary),
      QuickActionItem("CustomerMenuPreview", "Preview Customer Digital Menu", "Test mobile QR menu & ordering flow", Icons.Default.PhoneAndroid, ElvoraGold),
      QuickActionItem("Tables", "Customize Tables & Areas", "Edit table numbers, seats & zones", Icons.Default.TableRestaurant, ElvoraBlue),
      QuickActionItem("LowStock", "Smart Low-Stock Reorder", "View shortages & reorder items", Icons.Default.Warning, ElvoraPrimary),
      QuickActionItem("ShiftClosing", "Staff Shift Handover & Closing", "Count cash drawer & close shift", Icons.Default.LockClock, ElvoraGreen),
      QuickActionItem("KDS", "Kitchen KDS & Delay Alerts", "Monitor prep times & ready tickets", Icons.Default.Kitchen, ElvoraPurple),
      QuickActionItem("WasteTracker", "Log Food Waste & Expiry 🔒", "Coming Soon – Advanced Feature (Locked)", Icons.Default.Lock, Color.Gray),
      QuickActionItem("Customers", "Customer Directory", "Add or manage regular guests", Icons.Default.People, ElvoraBlue),
      QuickActionItem("Staff", "Staff & Payroll", "Add staff, roles & attendance", Icons.Default.Badge, ElvoraGreen)
    )
  }

  val filtered = remember(searchQuery, actions) {
    if (searchQuery.isBlank()) actions
    else actions.filter {
      it.title.contains(searchQuery, ignoreCase = true) ||
        it.subtitle.contains(searchQuery, ignoreCase = true)
    }
  }

  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Text(
        "ELVORA Quick Action Center",
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        color = MaterialTheme.colorScheme.onSurface
      )
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search quick actions...") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("quick_action_search")
      )
      HorizontalDivider()
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 420.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        filtered.forEach { item ->
          QuickActionRow(
            icon = item.icon,
            title = item.title,
            subtitle = item.subtitle,
            color = item.color,
            onClick = { onActionSelected(item.id) }
          )
        }
      }
    }
  }
}

@Composable
fun QuickActionRow(
  icon: ImageVector,
  title: String,
  subtitle: String = "",
  color: Color = MaterialTheme.colorScheme.primary,
  onClick: () -> Unit
) {
  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable { onClick() }
        .padding(vertical = 10.dp, horizontal = 8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier =
        Modifier.size(42.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(color.copy(alpha = 0.14f)),
      contentAlignment = Alignment.Center
    ) {
      Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(22.dp))
    }
    Spacer(modifier = Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
      if (subtitle.isNotBlank()) {
        Text(subtitle, fontSize = 12.sp, color = ElvoraGrayText)
      }
    }
    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
  }
}

@Composable
fun GlobalSearchDialog(
  onDismiss: () -> Unit,
  onNavigateTarget: (String) -> Unit
) {
  var query by remember { mutableStateOf("") }
  val destinations = remember {
    listOf(
      "CreateOrder" to "Create New Order (POS)",
      "QuickBilling" to "Quick Billing & Receipt",
      "DeliveryOrder" to "Delivery Orders",
      "Orders" to "Order Management",
      "Tables" to "Tables & Dining Areas",
      "Menu" to "Menu Customization & Dish Photos",
      "QrMenuHub" to "QR Digital Menu & Code Generator",
      "CustomerMenuPreview" to "Customer Digital Menu Preview",
      "Inventory" to "Inventory & Stock",
      "LowStock" to "Smart Low-Stock Alerts",
      "Recipes" to "Recipe Ingredient Tracking",
      "ShiftClosing" to "Staff Shift Handover & Cash Closing",
      "WasteTracker" to "Food Waste & Expiry Tracker",
      "KDS" to "Kitchen Display System (KDS)",
      "SoundSettings" to "Order Notification & Sound Alerts",
      "Finance" to "Finance & P&L Transactions",
      "Customers" to "Customer Directory",
      "Staff" to "Staff & Payroll",
      "Reports" to "Reports & Analytics",
      "Settings" to "Settings & Tax Configuration",
      "Support" to "Support, FAQs & Help Desk",
      "Profile" to "User Profile & Account"
    )
  }
  val filtered = remember(query) {
    if (query.isBlank()) destinations
    else destinations.filter { it.second.contains(query, ignoreCase = true) || it.first.contains(query, ignoreCase = true) }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Search ELVORA", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = query,
          onValueChange = { query = it },
          placeholder = { Text("Type module, POS, stock, KDS...") },
          leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth()
        )
        Column(
          modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          filtered.forEach { (key, label) ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onNavigateTarget(key) }
                .padding(horizontal = 10.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
              Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ElvoraGrayText, modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    }
  )
}

@Composable
fun NotificationsDialog(
  lowStockItems: List<InventoryItemEntity>,
  delayedOrders: List<OrderEntity>,
  pendingShifts: List<ShiftClosingEntity>,
  activePosOrders: List<OrderEntity> = emptyList(),
  onDismiss: () -> Unit,
  onOpenLowStock: () -> Unit,
  onOpenKds: () -> Unit,
  onOpenShiftClosing: () -> Unit,
  onOpenOrders: () -> Unit = {}
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Image(
          painter = painterResource(id = R.drawable.ic_elvora_logo),
          contentDescription = "ELVORA Logo",
          contentScale = ContentScale.Crop,
          modifier = Modifier.size(30.dp).clip(RoundedCornerShape(8.dp))
        )
        Text("Notifications & Alerts", fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(
        modifier = Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (
          lowStockItems.isEmpty() &&
          delayedOrders.isEmpty() &&
          pendingShifts.isEmpty() &&
          activePosOrders.isEmpty()
        ) {
          Text("You are all caught up! No active alerts.", color = ElvoraGrayText, fontSize = 14.sp)
        } else {
          activePosOrders.forEach { order ->
            Card(
              modifier = Modifier.fillMaxWidth().clickable { onOpenOrders() },
              colors = CardDefaults.cardColors(containerColor = ElvoraBlue.copy(alpha = 0.10f)),
              shape = RoundedCornerShape(10.dp)
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Restaurant, contentDescription = null, tint = ElvoraBlue, modifier = Modifier.padding(top = 2.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(5.dp), color = ElvoraCharcoal) {
                      Text(order.tableName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    Text("${order.orderNumber} (${order.status})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraBlue)
                  }
                  Text("Food: ${order.itemsSummary}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
              }
            }
          }
          delayedOrders.forEach { order ->
            Card(
              modifier = Modifier.fillMaxWidth().clickable { onOpenKds() },
              colors = CardDefaults.cardColors(containerColor = ElvoraYellow.copy(alpha = 0.15f)),
              shape = RoundedCornerShape(10.dp)
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Schedule, contentDescription = null, tint = ElvoraYellow, modifier = Modifier.padding(top = 2.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(5.dp), color = ElvoraCharcoal) {
                      Text(order.tableName, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                    Text("Delayed Kitchen ${order.orderNumber}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                  }
                  Text("Food: ${order.itemsSummary}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                  Text("Waiting > 12m • Tap for Kitchen Display", fontSize = 11.sp, color = ElvoraGrayText)
                }
              }
            }
          }
          lowStockItems.forEach { item ->
            Card(
              modifier = Modifier.fillMaxWidth().clickable { onOpenLowStock() },
              colors = CardDefaults.cardColors(containerColor = ElvoraPrimary.copy(alpha = 0.1f)),
              shape = RoundedCornerShape(10.dp)
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = ElvoraPrimary)
                Column(modifier = Modifier.weight(1f)) {
                  Text("${item.itemName} Running Low", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraPrimary)
                  Text("Only ${item.currentStock} ${item.unit} left (Min: ${item.minStock})", fontSize = 12.sp)
                }
              }
            }
          }
          pendingShifts.forEach { shift ->
            Card(
              modifier = Modifier.fillMaxWidth().clickable { onOpenShiftClosing() },
              colors = CardDefaults.cardColors(containerColor = ElvoraBlue.copy(alpha = 0.12f)),
              shape = RoundedCornerShape(10.dp)
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.LockClock, contentDescription = null, tint = ElvoraBlue)
                Column(modifier = Modifier.weight(1f)) {
                  Text("Shift Report Pending Review", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ElvoraBlue)
                  Text("Submitted by ${shift.staffName}", fontSize = 12.sp)
                }
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text("Close") }
    }
  )
}

@Composable
fun QuickIncomeDialog(
  currencySymbol: String,
  onDismiss: () -> Unit,
  onSave: (title: String, amount: Double, method: String, notes: String) -> Unit
) {
  var title by remember { mutableStateOf("") }
  var amount by remember { mutableStateOf("") }
  var method by remember { mutableStateOf("Cash") }
  var notes by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Other Income", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Income Source (e.g. Catering)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("Cash", "Card", "Esewa", "Fonepay").forEach { pm ->
            FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm, fontSize = 11.sp) })
          }
        }
        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val parsed = amount.toDoubleOrNull() ?: 0.0
          if (title.isNotBlank() && parsed > 0) {
            onSave(title.trim(), parsed, method, notes.trim())
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = ElvoraGreen),
        enabled = title.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0
      ) { Text("Save Income", color = Color.White) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
  )
}

@Composable
fun QuickExpenseDialog(
  currencySymbol: String,
  onDismiss: () -> Unit,
  onSave: (category: String, amount: Double, method: String, description: String) -> Unit
) {
  var category by remember { mutableStateOf("Utilities") }
  var amount by remember { mutableStateOf("") }
  var method by remember { mutableStateOf("Cash") }
  var description by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Expense", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("Utilities", "Rent", "Staff", "Repair").forEach { cat ->
            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat, fontSize = 11.sp) })
          }
        }
        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Expense Category") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          listOf("Cash", "Card", "Bank").forEach { pm ->
            FilterChip(selected = method == pm, onClick = { method = pm }, label = { Text(pm, fontSize = 11.sp) })
          }
        }
        OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val parsed = amount.toDoubleOrNull() ?: 0.0
          if (category.isNotBlank() && parsed > 0) {
            onSave(category.trim(), parsed, method, description.trim())
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
        enabled = category.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0
      ) { Text("Save Expense", color = Color.White) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
  )
}

@Composable
fun QuickPurchaseDialog(
  currencySymbol: String,
  onDismiss: () -> Unit,
  onSave: (supplier: String, itemName: String, qty: Int, unitPrice: Double, unit: String) -> Unit
) {
  var supplier by remember { mutableStateOf("") }
  var itemName by remember { mutableStateOf("") }
  var qty by remember { mutableStateOf("10") }
  var unitPrice by remember { mutableStateOf("") }
  var unit by remember { mutableStateOf("Kg") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Record Purchase & Stock In", fontWeight = FontWeight.Bold) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = supplier, onValueChange = { supplier = it }, label = { Text("Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = itemName, onValueChange = { itemName = it }, label = { Text("Ingredient / Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(value = qty, onValueChange = { qty = it.filter { c -> c.isDigit() } }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
          OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Unit") }, singleLine = true, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(value = unitPrice, onValueChange = { unitPrice = it }, label = { Text("Unit Price ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val parsedQty = qty.toIntOrNull() ?: 0
          val parsedPrice = unitPrice.toDoubleOrNull() ?: 0.0
          if (itemName.isNotBlank() && parsedQty > 0 && parsedPrice >= 0) {
            onSave(supplier.ifBlank { "Local Supplier" }, itemName.trim(), parsedQty, parsedPrice, unit.ifBlank { "Pieces" })
          }
        },
        colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
        enabled = itemName.isNotBlank() && (qty.toIntOrNull() ?: 0) > 0
      ) { Text("Save Purchase", color = Color.White) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComingSoonAdvancedFeatureScreen(
  featureName: String,
  onBackClick: () -> Unit,
  onExplorePlans: () -> Unit
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🔒", fontSize = 16.sp)
            Text(featureName, fontWeight = FontWeight.Bold)
          }
        },
        navigationIcon = {
          IconButton(onClick = onBackClick) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
      )
    },
    containerColor = MaterialTheme.colorScheme.background
  ) { padding ->
    Box(
      modifier = Modifier
        .padding(padding)
        .fillMaxSize()
        .padding(20.dp),
      contentAlignment = Alignment.Center
    ) {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.Gray.copy(alpha = 0.3f)),
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 500.dp)
      ) {
        Column(
          modifier = Modifier.padding(28.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          Surface(
            shape = CircleShape,
            color = Color.Gray.copy(alpha = 0.15f),
            modifier = Modifier.size(72.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text("🔒", fontSize = 32.sp)
            }
          }

          Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Gray.copy(alpha = 0.18f)
          ) {
            Text(
              "COMING SOON • ADVANCED TIER",
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
              fontWeight = FontWeight.Bold,
              fontSize = 11.sp,
              color = Color.DarkGray
            )
          }

          Text(
            "Coming Soon – Advanced Features",
            fontWeight = FontWeight.ExtraBold,
            fontSize = 20.sp,
            color = ElvoraCharcoal,
            textAlign = TextAlign.Center
          )

          Text(
            "$featureName is part of the upcoming ELVORA Advanced Subscription. This exclusive module is currently locked and will be made available upon the official release of the Advanced plan.",
            fontSize = 13.sp,
            color = ElvoraGrayText,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
          )

          Spacer(modifier = Modifier.height(6.dp))

          Button(
            onClick = onExplorePlans,
            colors = ButtonDefaults.buttonColors(containerColor = ElvoraForest),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
          ) {
            Text("View Subscription Plans", fontWeight = FontWeight.Bold, color = Color.White)
          }

          OutlinedButton(
            onClick = onBackClick,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().height(44.dp)
          ) {
            Text("Back to Dashboard", color = ElvoraPrimary, fontWeight = FontWeight.SemiBold)
          }
        }
      }
    }
  }
}

