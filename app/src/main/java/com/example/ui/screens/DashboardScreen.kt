package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.DishImage
import com.example.ui.theme.*
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import java.util.Calendar

@Composable
fun DashboardScreen(viewModel: ElvoraViewModel) {
  val orders by viewModel.orders.collectAsStateWithLifecycle()
  val inventory by viewModel.inventory.collectAsStateWithLifecycle()
  val transactions by viewModel.transactions.collectAsStateWithLifecycle()
  val wasteRecords by viewModel.wasteRecords.collectAsStateWithLifecycle()
  val tables by viewModel.tables.collectAsStateWithLifecycle()
  val menuItems by viewModel.menuItems.collectAsStateWithLifecycle()
  val recipes by viewModel.recipes.collectAsStateWithLifecycle()
  val soundSettings by viewModel.soundSettings.collectAsStateWithLifecycle()

  var showEditLayoutDialog by remember { mutableStateOf(false) }

  val curr = viewModel.currencySymbol
  val validOrders = remember(orders) { orders.filter { it.status != "Cancelled" } }
  val todaysSales = remember(validOrders) { validOrders.sumOf { it.totalAmount } }
  val extraIncome = remember(transactions) { transactions.filter { it.type == "Income" }.sumOf { it.amount } }
  val todaysPurchases = remember(transactions) { transactions.filter { it.type == "Purchase" }.sumOf { it.amount } }
  val todaysExpenses = remember(transactions) { transactions.filter { it.type == "Expense" }.sumOf { it.amount } }
  val todaysIncome = remember(todaysSales, extraIncome, todaysPurchases, todaysExpenses) {
    (todaysSales + extraIncome) - (todaysPurchases + todaysExpenses)
  }
  val dailyAvgSales = remember(validOrders, todaysSales) {
    if (validOrders.isEmpty()) 0.0 else todaysSales / validOrders.size.coerceAtLeast(1)
  }

  val lowStockCount = remember(inventory) { inventory.count { it.currentStock <= it.minStock } }
  val totalStockValue = remember(inventory) { inventory.sumOf { it.currentStock * it.unitPrice } }
  val totalWasteCost = remember(wasteRecords) { wasteRecords.sumOf { it.cost } }
  val purchaseCount = remember(transactions) { transactions.count { it.type == "Purchase" } }

  val activeOrders = remember(orders) { orders.count { it.status == "Active" } }
  val activeKots = remember(orders) { orders.count { it.status == "KOT" } }
  val readyOrders = remember(orders) { orders.count { it.status == "Ready" } }
  val completedOrders = remember(orders) { orders.count { it.status == "Completed" } }
  val activeGuests = remember(tables, activeOrders, activeKots) {
    tables.filter { it.status == "Occupied" }.sumOf { it.capacity }.coerceAtLeast(activeOrders + activeKots)
  }

  val dishOrderCounts = remember(orders) {
    val map = mutableMapOf<String, Int>()
    validOrders.forEach { order ->
      order.itemsSummary.split(",").forEach { token ->
        val trimmed = token.trim()
        val match = Regex("""^(\d+)x\s+(.+)$""").find(trimmed)
        if (match != null) {
          val q = match.groupValues[1].toIntOrNull() ?: 1
          val name = match.groupValues[2].trim().lowercase()
          map[name] = (map[name] ?: 0) + q
        }
      }
    }
    map
  }

  val orderDishes = remember(menuItems, dishOrderCounts) {
    menuItems.sortedByDescending { (dishOrderCounts[it.name.lowercase()] ?: 0) * 10 + if (it.isFeatured) 5 else 0 }.take(8)
  }

  val peakHourLabel = remember(orders) {
    if (orders.isEmpty()) "No data"
    else {
      val cal = Calendar.getInstance()
      val hourCounts = orders.groupingBy {
        cal.timeInMillis = it.timestamp
        cal.get(Calendar.HOUR_OF_DAY)
      }.eachCount()
      val peak = hourCounts.maxByOrNull { it.value }?.key ?: 12
      val amPm = if (peak >= 12) "PM" else "AM"
      val h12 = if (peak % 12 == 0) 12 else peak % 12
      "$h12:00 $amPm"
    }
  }

  val (greetingText, greetingIcon) = remember {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    when {
      hour < 12 -> "Good Morning" to Icons.Default.WbSunny
      hour < 17 -> "Good Afternoon" to Icons.Default.LightMode
      else -> "Good Evening" to Icons.Default.NightsStay
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)
  ) {
    // Personalized Greeting & Workspace Banner
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = ElvoraCharcoal)
      ) {
        Column(modifier = Modifier.padding(18.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
              Box(
                modifier = Modifier.size(40.dp).clip(CircleShape).background(ElvoraPrimary.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(greetingIcon, contentDescription = greetingText, tint = ElvoraYellow, modifier = Modifier.size(22.dp))
              }
              Column {
                Text("$greetingText, ${viewModel.currentUserName}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("${viewModel.activeRestaurantName} • ${viewModel.activeRestaurantCity}", color = Color.LightGray, fontSize = 12.sp)
              }
            }
            IconButton(
              onClick = { showEditLayoutDialog = true },
              modifier = Modifier.testTag("edit_dashboard_layout_button")
            ) {
              Icon(Icons.Default.Tune, contentDescription = "Edit Dashboard Layout", tint = Color.White)
            }
          }

          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { viewModel.navigateTo(ElvoraScreen.CreateOrder) },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("New Order", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
              onClick = { viewModel.navigateTo(ElvoraScreen.QuickBilling) },
              modifier = Modifier.weight(1f),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              shape = RoundedCornerShape(10.dp)
            ) {
              Icon(Icons.Default.PointOfSale, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Quick Bill", color = Color.White, fontSize = 13.sp)
            }
          }

          Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.White.copy(alpha = 0.09f),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { viewModel.navigateTo(ElvoraScreen.SoundSettings) }
              .testTag("dashboard_sound_banner")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                Icon(
                  if (soundSettings.soundSystemEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                  contentDescription = null,
                  tint = if (soundSettings.soundSystemEnabled) ElvoraGreen else ElvoraYellow,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  if (soundSettings.soundSystemEnabled) "Table Alerts Active • Chimes Enabled" else "Notification Sounds Paused",
                  color = Color.White,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              TextButton(
                onClick = {
                  if (soundSettings.soundSystemEnabled) viewModel.navigateTo(ElvoraScreen.SoundSettings)
                  else viewModel.enableSoundSystem()
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.height(30.dp)
              ) {
                Text(
                  if (soundSettings.soundSystemEnabled) "Sound Settings →" else "Enable Sound",
                  color = if (soundSettings.soundSystemEnabled) ElvoraYellow else ElvoraGreen,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold
                )
              }
            }
          }
        }
      }
    }

    // Low Stock Alert Banner
    if (viewModel.showLowStockBanner && lowStockCount > 0) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth().clickable { viewModel.navigateTo(ElvoraScreen.LowStock) },
          shape = RoundedCornerShape(12.dp),
          colors = CardDefaults.cardColors(containerColor = ElvoraPrimary.copy(alpha = 0.12f))
        ) {
          Row(
            modifier = Modifier.padding(14.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = ElvoraPrimary)
            Column(modifier = Modifier.weight(1f)) {
              Text("Smart Low-Stock Alert ($lowStockCount items)", fontWeight = FontWeight.Bold, color = ElvoraPrimary, fontSize = 14.sp)
              Text("Tap here to review minimum stock levels & quick reorder.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = ElvoraPrimary)
          }
        }
      }
    }

    // Financial KPIs
    if (viewModel.showFinancialKpis) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Financial Performance", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Finance) }) {
            Text("View P&L", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Reports) },
              title = "Today's Sales",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", todaysSales)}" else "$curr •••••",
              growth = "${validOrders.size} active/completed orders",
              icon = Icons.AutoMirrored.Filled.TrendingUp,
              iconColor = ElvoraGreen
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Reports) },
              title = "Avg Order Value",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", dailyAvgSales)}" else "$curr •••••",
              growth = "Live order average",
              icon = Icons.AutoMirrored.Filled.ShowChart,
              iconColor = ElvoraBlue
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Finance) },
              title = "Today's Purchases",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", todaysPurchases)}" else "$curr •••••",
              growth = "$purchaseCount purchase entries",
              icon = Icons.Default.ShoppingBag,
              iconColor = ElvoraYellow
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Finance) },
              title = "Net Income",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", todaysIncome)}" else "$curr •••••",
              growth = "After purchases & expenses",
              icon = Icons.Default.AccountBalanceWallet,
              iconColor = if (todaysIncome >= 0) ElvoraPurple else ElvoraPrimary
            )
          }
        }
      }
    }

    // Order KPIs
    if (viewModel.showOrderKpis) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Order & Kitchen KPIs", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Orders) }) {
            Text("All Orders", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          item {
            OrderKpiChip("Active Orders", activeOrders.toString(), ElvoraBlue, Icons.Default.Dining) {
              viewModel.navigateTo(ElvoraScreen.Orders)
            }
          }
          item {
            OrderKpiChip("Active KOTs", activeKots.toString(), ElvoraYellow, Icons.Default.Kitchen) {
              viewModel.navigateTo(ElvoraScreen.KDS)
            }
          }
          item {
            OrderKpiChip("Active Guests", activeGuests.toString(), ElvoraPurple, Icons.Default.Groups) {
              viewModel.navigateTo(ElvoraScreen.Tables)
            }
          }
          item {
            OrderKpiChip("Peak Hour", peakHourLabel, ElvoraPrimary, Icons.Default.Schedule) {
              viewModel.navigateTo(ElvoraScreen.Reports)
            }
          }
          item {
            OrderKpiChip("Ready", readyOrders.toString(), ElvoraGreen, Icons.Default.CheckCircle) {
              viewModel.navigateTo(ElvoraScreen.KDS)
            }
          }
          item {
            OrderKpiChip("Completed", completedOrders.toString(), ElvoraGreen, Icons.Default.DoneAll) {
              viewModel.navigateTo(ElvoraScreen.Orders)
            }
          }
        }
      }
    }

    // Order Dishes & Popular Menu Showcase
    if (viewModel.showOrderDishes) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Order Dishes & Popular Menu", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Menu) }) {
            Text("Full Menu", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        if (orderDishes.isEmpty()) {
          Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Text("No dishes in menu yet.", color = ElvoraGrayText)
              Button(onClick = { viewModel.loadMissingDemoData() }, colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)) {
                Text("Load Demo Menu", color = Color.White, fontSize = 12.sp)
              }
            }
          }
        } else {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(orderDishes, key = { it.id }) { dish ->
              val orderedQty = dishOrderCounts[dish.name.lowercase()] ?: 0
              Card(
                modifier = Modifier.width(172.dp).clickable { viewModel.preselectMenuItemForOrder(dish.id) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
              ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Box {
                    DishImage(
                      imageUrl = dish.imageUrl,
                      contentDescription = dish.name,
                      modifier = Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(10.dp)),
                      fallbackIconSize = 36.dp
                    )
                    Surface(
                      shape = RoundedCornerShape(6.dp),
                      color = if (orderedQty > 0) ElvoraPrimary else ElvoraCharcoal.copy(alpha = 0.85f),
                      modifier = Modifier.align(Alignment.TopStart).padding(6.dp)
                    ) {
                      Text(
                        if (orderedQty > 0) "$orderedQty ordered" else "${dish.expectedPrepMinutes}m",
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                      )
                    }
                  }
                  Text(dish.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  Text(dish.category, fontSize = 11.sp, color = ElvoraGrayText, maxLines = 1)
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("$curr ${String.format("%,.0f", dish.price)}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ElvoraPrimary)
                    FilledTonalButton(
                      onClick = { viewModel.preselectMenuItemForOrder(dish.id) },
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                      modifier = Modifier.height(28.dp),
                      colors = ButtonDefaults.filledTonalButtonColors(containerColor = ElvoraPrimary.copy(alpha = 0.14f))
                    ) {
                      Text("+ Order", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ElvoraPrimary)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Inventory KPIs
    if (viewModel.showInventoryKpis) {
      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
          Text("Inventory & Stock KPIs", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
          TextButton(onClick = { viewModel.navigateTo(ElvoraScreen.Inventory) }) {
            Text("Manage Stock", color = ElvoraPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.LowStock) },
              title = "Low Stock Items",
              amount = "$lowStockCount items",
              growth = if (lowStockCount > 0) "Needs reorder" else "Optimal levels",
              icon = Icons.Default.Warning,
              iconColor = if (lowStockCount > 0) ElvoraPrimary else ElvoraGreen
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Inventory) },
              title = "Current Stock Value",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", totalStockValue)}" else "$curr •••••",
              growth = "${inventory.size} tracked items",
              icon = Icons.Default.Inventory2,
              iconColor = ElvoraBlue
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.WasteTracker) },
              title = "Logged Waste Cost",
              amount = if (viewModel.isRevenueVisible) "$curr ${String.format("%,.0f", totalWasteCost)}" else "$curr •••••",
              growth = "${wasteRecords.size} waste entries",
              icon = Icons.Default.DeleteSweep,
              iconColor = ElvoraYellow
            )
            FinancialKpiCard(
              modifier = Modifier.weight(1f).clickable { viewModel.navigateTo(ElvoraScreen.Recipes) },
              title = "Active Recipes",
              amount = "${recipes.size} linked",
              growth = "Auto stock deduction",
              icon = Icons.Default.Receipt,
              iconColor = ElvoraGreen
            )
          }
        }
      }
    }

    // Standard Edition Modules
    if (viewModel.showQuickModules) {
      item {
        Text("ELVORA Standard Edition Modules", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = MaterialTheme.colorScheme.onBackground)
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Smart Low-Stock", icon = Icons.Default.Warning, color = ElvoraPrimary) {
              viewModel.navigateTo(ElvoraScreen.LowStock)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Shift Handover", icon = Icons.Default.LockClock, color = ElvoraGreen) {
              viewModel.navigateTo(ElvoraScreen.ShiftClosing)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Recipe Deductions", icon = Icons.Default.Receipt, color = ElvoraBlue) {
              viewModel.navigateTo(ElvoraScreen.Recipes)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Waste & Expiry", icon = Icons.Default.DeleteSweep, color = ElvoraYellow) {
              viewModel.navigateTo(ElvoraScreen.WasteTracker)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Kitchen & Delay KDS", icon = Icons.Default.Kitchen, color = ElvoraPurple) {
              viewModel.navigateTo(ElvoraScreen.KDS)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Table Management", icon = Icons.Default.TableRestaurant, color = ElvoraCharcoal) {
              viewModel.navigateTo(ElvoraScreen.Tables)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Menu Management", icon = Icons.Default.RestaurantMenu, color = ElvoraPrimary) {
              viewModel.navigateTo(ElvoraScreen.Menu)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Finance & P&L", icon = Icons.Default.AttachMoney, color = ElvoraGreen) {
              viewModel.navigateTo(ElvoraScreen.Finance)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "QR Menu & Codes", icon = Icons.Default.QrCode2, color = ElvoraPrimary) {
              viewModel.navigateTo(ElvoraScreen.QrMenuManager)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Settings & Config", icon = Icons.Default.Settings, color = ElvoraCharcoal) {
              viewModel.navigateTo(ElvoraScreen.Settings)
            }
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Customers", icon = Icons.Default.People, color = ElvoraBlue) {
              viewModel.navigateTo(ElvoraScreen.Customers)
            }
            QuickLinkCard(modifier = Modifier.weight(1f), title = "Reports & Analytics", icon = Icons.Default.BarChart, color = ElvoraGreen) {
              viewModel.navigateTo(ElvoraScreen.Reports)
            }
          }
        }
      }
    }
  }

  if (showEditLayoutDialog) {
    AlertDialog(
      onDismissRequest = { showEditLayoutDialog = false },
      title = { Text("Customize Home Dashboard", fontWeight = FontWeight.Bold) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          LayoutToggleRow("Low-Stock Alert Banner", viewModel.showLowStockBanner) { viewModel.showLowStockBanner = it }
          LayoutToggleRow("Financial KPIs", viewModel.showFinancialKpis) { viewModel.showFinancialKpis = it }
          LayoutToggleRow("Order & Kitchen KPIs", viewModel.showOrderKpis) { viewModel.showOrderKpis = it }
          LayoutToggleRow("Order Dishes & Popular Menu", viewModel.showOrderDishes) { viewModel.showOrderDishes = it }
          LayoutToggleRow("Inventory & Stock KPIs", viewModel.showInventoryKpis) { viewModel.showInventoryKpis = it }
          LayoutToggleRow("Standard Module Shortcuts", viewModel.showQuickModules) { viewModel.showQuickModules = it }
          HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
          OutlinedButton(
            onClick = {
              viewModel.loadMissingDemoData()
              showEditLayoutDialog = false
            },
            modifier = Modifier.fillMaxWidth()
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElvoraPrimary, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Load All Demo Data", color = ElvoraPrimary, fontWeight = FontWeight.Bold)
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            showEditLayoutDialog = false
            viewModel.showMessage("Dashboard layout updated.")
          },
          colors = ButtonDefaults.buttonColors(containerColor = ElvoraPrimary)
        ) { Text("Done", color = Color.White) }
      }
    )
  }
}

@Composable
private fun LayoutToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

@Composable
fun FinancialKpiCard(
  modifier: Modifier = Modifier,
  title: String,
  amount: String,
  growth: String,
  icon: ImageVector,
  iconColor: Color
) {
  Card(
    modifier = modifier,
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
        Text(title, fontSize = 12.sp, color = ElvoraGrayText, fontWeight = FontWeight.Medium)
        Box(
          modifier =
            Modifier.size(34.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(iconColor.copy(alpha = 0.15f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(icon, contentDescription = title, tint = iconColor, modifier = Modifier.size(18.dp))
        }
      }
      Spacer(modifier = Modifier.height(10.dp))
      Text(amount, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
      Spacer(modifier = Modifier.height(4.dp))
      Text(growth, fontSize = 11.sp, color = iconColor, fontWeight = FontWeight.SemiBold)
    }
  }
}

@Composable
fun OrderKpiChip(
  title: String,
  count: String,
  color: Color,
  icon: ImageVector,
  onClick: () -> Unit = {}
) {
  Card(
    modifier = Modifier.clickable { onClick() },
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier.size(32.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(18.dp))
      }
      Column {
        Text(count, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
        Text(title, fontSize = 11.sp, color = ElvoraGrayText)
      }
    }
  }
}

@Composable
fun QuickLinkCard(
  modifier: Modifier = Modifier,
  title: String,
  icon: ImageVector,
  color: Color,
  onClick: () -> Unit
) {
  Card(
    modifier = modifier.clickable { onClick() },
    shape = RoundedCornerShape(12.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
  ) {
    Row(
      modifier = Modifier.padding(14.dp).fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Box(
        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(icon, contentDescription = title, tint = color, modifier = Modifier.size(20.dp))
      }
      Text(title, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface)
    }
  }
}
