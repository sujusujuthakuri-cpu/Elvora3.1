package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.ActiveOrderNotification
import com.example.ui.components.*
import com.example.ui.screens.*
import com.example.payment.ElvoraFeature
import com.example.ui.theme.ElvoraTheme
import com.example.ui.viewmodel.ElvoraScreen
import com.example.ui.viewmodel.ElvoraViewModel
import com.example.ui.viewmodel.SaasAuthScreen

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      val viewModel: ElvoraViewModel = viewModel()

      var showQuickActionSheet by remember { mutableStateOf(false) }
      var showGlobalSearch by remember { mutableStateOf(false) }
      var showNotificationsDialog by remember { mutableStateOf(false) }
      var showQuickIncomeDialog by remember { mutableStateOf(false) }
      var showQuickExpenseDialog by remember { mutableStateOf(false) }
      var showQuickPurchaseDialog by remember { mutableStateOf(false) }

      ElvoraTheme(darkTheme = viewModel.isDarkMode) {
        val saasScreen = viewModel.saasAuthScreen

        fun handleActionRoute(key: String) {
          when (key) {
            "CreateOrder" -> viewModel.navigateTo(ElvoraScreen.CreateOrder)
            "QuickBilling" -> viewModel.navigateTo(ElvoraScreen.QuickBilling)
            "DeliveryOrder" -> viewModel.navigateTo(ElvoraScreen.DeliveryOrder)
            "Orders" -> viewModel.navigateTo(ElvoraScreen.Orders)
            "Tables" -> viewModel.navigateTo(ElvoraScreen.Tables)
            "Menu" -> viewModel.navigateTo(ElvoraScreen.Menu)
            "QrMenuHub" -> viewModel.navigateTo(ElvoraScreen.QrMenuHub)
            "CustomerMenuPreview" -> viewModel.navigateTo(ElvoraScreen.CustomerMenuPreview)
            "Inventory" -> viewModel.navigateTo(ElvoraScreen.Inventory)
            "LowStock" -> viewModel.navigateTo(ElvoraScreen.LowStock)
            "ShiftClosing" -> viewModel.navigateTo(ElvoraScreen.ShiftClosing)
            "Recipes" -> viewModel.navigateTo(ElvoraScreen.Recipes)
            "WasteTracker" -> viewModel.navigateTo(ElvoraScreen.WasteTracker)
            "KDS" -> viewModel.navigateTo(ElvoraScreen.KDS)
            "SoundSettings" -> viewModel.navigateTo(ElvoraScreen.SoundSettings)
            "Finance" -> viewModel.navigateTo(ElvoraScreen.Finance)
            "Customers" -> viewModel.navigateTo(ElvoraScreen.Customers)
            "Staff" -> viewModel.navigateTo(ElvoraScreen.Staff)
            "Reports" -> viewModel.navigateTo(ElvoraScreen.Reports)
            "Settings" -> viewModel.navigateTo(ElvoraScreen.Settings)
            "Support" -> viewModel.navigateTo(ElvoraScreen.Support)
            "Profile" -> viewModel.navigateTo(ElvoraScreen.Profile)
            "Subscription" -> viewModel.navigateTo(ElvoraScreen.Subscription)
            "MultiDeviceShare" -> viewModel.navigateTo(ElvoraScreen.MultiDeviceShare)
            "AddIncome" -> showQuickIncomeDialog = true
            "AddExpense" -> showQuickExpenseDialog = true
            "AddPurchase" -> showQuickPurchaseDialog = true
          }
        }

        Box(modifier = Modifier.fillMaxSize()) {
          when (saasScreen) {
            is SaasAuthScreen.Landing -> {
              LandingScreen(
                viewModel = viewModel,
                onRegisterClick = { viewModel.navigateSaas(SaasAuthScreen.Register) },
                onLoginClick = { viewModel.navigateSaas(SaasAuthScreen.Login) },
                onDemoClick = { viewModel.enterDemoWorkspace() },
                onSelectPlanClick = { plan ->
                  viewModel.selectSubscriptionPlan(plan)
                },
                onSuperAdminClick = { viewModel.navigateSaas(SaasAuthScreen.SuperAdmin) }
              )
            }
            is SaasAuthScreen.Register -> {
              BackHandler { viewModel.navigateSaas(SaasAuthScreen.Landing) }
              RegisterScreen(
                viewModel = viewModel,
                onBackClick = { viewModel.navigateSaas(SaasAuthScreen.Landing) },
                onLoginClick = { viewModel.navigateSaas(SaasAuthScreen.Login) }
              )
            }
            is SaasAuthScreen.EmailVerification -> {
              BackHandler { viewModel.navigateSaas(SaasAuthScreen.Register) }
              EmailVerificationScreen(
                viewModel = viewModel,
                onBackClick = { viewModel.navigateSaas(SaasAuthScreen.Register) }
              )
            }
            is SaasAuthScreen.RestaurantRegistration -> {
              BackHandler { viewModel.navigateSaas(SaasAuthScreen.EmailVerification) }
              RestaurantRegistrationScreen(
                viewModel = viewModel,
                onBackClick = { viewModel.navigateSaas(SaasAuthScreen.EmailVerification) }
              )
            }
            is SaasAuthScreen.SubscriptionPlan -> {
              BackHandler { viewModel.navigateSaas(SaasAuthScreen.RestaurantRegistration) }
              SubscriptionPlanScreen(
                onBackClick = { viewModel.navigateSaas(SaasAuthScreen.RestaurantRegistration) },
                onPlanSelected = { plan -> viewModel.selectSubscriptionPlan(plan) },
                viewModel = viewModel
              )
            }
            is SaasAuthScreen.Login -> {
              BackHandler { viewModel.navigateSaas(SaasAuthScreen.Landing) }
              LoginScreen(
                viewModel = viewModel,
                onBackClick = { viewModel.navigateSaas(SaasAuthScreen.Landing) },
                onRegisterClick = { viewModel.navigateSaas(SaasAuthScreen.Register) },
                onSuperAdminClick = { viewModel.navigateSaas(SaasAuthScreen.SuperAdmin) }
              )
            }
            is SaasAuthScreen.SuperAdmin -> {
              BackHandler { viewModel.navigateSaas(SaasAuthScreen.Login) }
              SuperAdminScreen(
                viewModel = viewModel,
                onBackToDashboard = { viewModel.navigateSaas(SaasAuthScreen.Login) }
              )
            }
            is SaasAuthScreen.MainApp -> {
              val mainContext = LocalContext.current
              val notificationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
              ) { }
              LaunchedEffect(Unit) {
                viewModel.attemptSilentGoogleSignIn(mainContext)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  val granted = ContextCompat.checkSelfPermission(
                    mainContext,
                    Manifest.permission.POST_NOTIFICATIONS
                  ) == PackageManager.PERMISSION_GRANTED
                  if (!granted) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                  }
                }
              }

              val currentScreen = viewModel.currentScreen
              BackHandler(enabled = currentScreen !is ElvoraScreen.Dashboard) {
                viewModel.navigateBack()
              }

              val screenTitle =
                when (currentScreen) {
                  is ElvoraScreen.Dashboard -> "Home"
                  is ElvoraScreen.Orders -> "Orders"
                  is ElvoraScreen.CreateOrder -> "Create Order"
                  is ElvoraScreen.QuickBilling -> "Quick Billing"
                  is ElvoraScreen.DeliveryOrder -> "Delivery Order"
                  is ElvoraScreen.Tables -> "Tables"
                  is ElvoraScreen.Menu -> "Menu"
                  is ElvoraScreen.Manage -> "Management Center"
                  is ElvoraScreen.Finance -> "Finance"
                  is ElvoraScreen.Inventory -> "Inventory"
                  is ElvoraScreen.LowStock -> "Low-Stock Alerts"
                  is ElvoraScreen.ShiftClosing -> "Shift Handover"
                  is ElvoraScreen.Recipes -> "Recipe Tracking"
                  is ElvoraScreen.WasteTracker -> "Waste & Expiry"
                  is ElvoraScreen.Customers -> "Customers"
                  is ElvoraScreen.Staff -> "Staff"
                  is ElvoraScreen.Reports -> "Analytics & Reports"
                  is ElvoraScreen.KDS -> "Kitchen Display"
                  is ElvoraScreen.SoundSettings -> "Order Notification Sounds"
                  is ElvoraScreen.Settings -> "Settings"
                  is ElvoraScreen.Support -> "Support"
                  is ElvoraScreen.LoyaltyRewards -> "Customer Loyalty & Rewards"
                  is ElvoraScreen.NepaliVideoTour -> "ELVORA Nepali Video Tour"
                  is ElvoraScreen.Profile -> "Profile"
                  is ElvoraScreen.Subscription -> "My Subscription"
                  is ElvoraScreen.QrMenuHub -> "QR Digital Menu & Ordering"
                  is ElvoraScreen.CustomerMenuPreview -> "Customer Menu Preview"
                  is ElvoraScreen.MultiDeviceShare -> "Multi-Device Access & Share"
                }

              val isRootTab =
                currentScreen is ElvoraScreen.Dashboard ||
                  currentScreen is ElvoraScreen.Orders ||
                  currentScreen is ElvoraScreen.Reports ||
                  currentScreen is ElvoraScreen.Manage

              Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                  if (isRootTab) {
                    RootTopAppBarWithAlerts(
                      viewModel = viewModel,
                      title = screenTitle,
                      isRevenueVisible = viewModel.isRevenueVisible,
                      onSearchClick = { showGlobalSearch = true },
                      onToggleRevenue = { viewModel.toggleRevenueVisibility() },
                      onProfileClick = { viewModel.navigateTo(ElvoraScreen.Profile) },
                      onNotificationClick = { showNotificationsDialog = true }
                    )
                  }
                },
                bottomBar = {
                  if (isRootTab) {
                    val routeName =
                      when (currentScreen) {
                        is ElvoraScreen.Dashboard -> "Dashboard"
                        is ElvoraScreen.Orders -> "Orders"
                        is ElvoraScreen.Reports -> "Reports"
                        is ElvoraScreen.Manage -> "Manage"
                        else -> "Dashboard"
                      }
                    ElvoraBottomNavigationBar(
                      currentRoute = routeName,
                      onNavigate = { route ->
                        when (route) {
                          "Dashboard" -> viewModel.navigateTo(ElvoraScreen.Dashboard)
                          "Orders" -> viewModel.navigateTo(ElvoraScreen.Orders)
                          "Reports" -> viewModel.navigateTo(ElvoraScreen.Reports)
                          "Manage" -> viewModel.navigateTo(ElvoraScreen.Manage)
                        }
                      },
                      onQuickActionClick = { showQuickActionSheet = true }
                    )
                  }
                }
              ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                  when (currentScreen) {
                    is ElvoraScreen.Dashboard -> DashboardScreen(viewModel)
                    is ElvoraScreen.Orders -> OrderManagementScreen(viewModel)
                    is ElvoraScreen.CreateOrder -> CreateOrderScreen(viewModel)
                    is ElvoraScreen.QuickBilling -> QuickBillingScreen(viewModel)
                    is ElvoraScreen.DeliveryOrder -> DeliveryOrderScreen(viewModel)
                    is ElvoraScreen.Tables -> TableManagementScreen(viewModel)
                    is ElvoraScreen.Menu -> MenuManagementScreen(viewModel)
                    is ElvoraScreen.Manage -> ManageDashboardScreen(viewModel)
                    is ElvoraScreen.Finance -> {
                      if (!viewModel.isFeatureUnlocked(ElvoraFeature.ADVANCED_FINANCE_PNL)) {
                        ComingSoonAdvancedFeatureScreen(
                          featureName = "Finance & P&L Suite",
                          onBackClick = { viewModel.navigateBack() },
                          onExplorePlans = { viewModel.navigateTo(ElvoraScreen.Subscription) }
                        )
                      } else {
                        FinanceScreen(viewModel)
                      }
                    }
                    is ElvoraScreen.Inventory -> InventoryScreen(viewModel)
                    is ElvoraScreen.LowStock -> LowStockScreen(viewModel)
                    is ElvoraScreen.ShiftClosing -> ShiftClosingScreen(viewModel)
                    is ElvoraScreen.Recipes -> {
                      if (!viewModel.isFeatureUnlocked(ElvoraFeature.RECIPE_COSTING_AUTO_DEDUCT)) {
                        ComingSoonAdvancedFeatureScreen(
                          featureName = "Recipe Costing & Auto Deduction",
                          onBackClick = { viewModel.navigateBack() },
                          onExplorePlans = { viewModel.navigateTo(ElvoraScreen.Subscription) }
                        )
                      } else {
                        RecipesScreen(viewModel)
                      }
                    }
                    is ElvoraScreen.WasteTracker -> {
                      if (!viewModel.isFeatureUnlocked(ElvoraFeature.WASTE_EXPIRY_TRACKING)) {
                        ComingSoonAdvancedFeatureScreen(
                          featureName = "Food Waste & Expiry Tracking",
                          onBackClick = { viewModel.navigateBack() },
                          onExplorePlans = { viewModel.navigateTo(ElvoraScreen.Subscription) }
                        )
                      } else {
                        WasteTrackerScreen(viewModel)
                      }
                    }
                    is ElvoraScreen.Customers -> CustomerScreen(viewModel)
                    is ElvoraScreen.Staff -> StaffScreen(viewModel)
                    is ElvoraScreen.Reports -> {
                      if (!viewModel.isFeatureUnlocked(ElvoraFeature.ADVANCED_ANALYTICS_REPORTS)) {
                        ComingSoonAdvancedFeatureScreen(
                          featureName = "Advanced Reports & Profit Analytics",
                          onBackClick = { viewModel.navigateBack() },
                          onExplorePlans = { viewModel.navigateTo(ElvoraScreen.Subscription) }
                        )
                      } else {
                        ReportsScreen(viewModel)
                      }
                    }
                    is ElvoraScreen.KDS -> KDSScreen(viewModel)
                    is ElvoraScreen.SoundSettings -> SoundSettingsScreen(viewModel)
                    is ElvoraScreen.Settings -> SettingsScreen(viewModel)
                    is ElvoraScreen.Support -> SupportScreen(viewModel)
                    is ElvoraScreen.LoyaltyRewards -> LoyaltyRewardsScreen(viewModel)
                    is ElvoraScreen.NepaliVideoTour -> ElvoraNepaliVideoTourScreen(viewModel)
                    is ElvoraScreen.Profile -> ProfileScreen(viewModel)
                    is ElvoraScreen.Subscription -> SubscriptionManagementScreen(viewModel)
                    is ElvoraScreen.QrMenuHub -> QrMenuHubScreen(viewModel)
                    is ElvoraScreen.CustomerMenuPreview -> CustomerMenuPreviewScreen(viewModel)
                    is ElvoraScreen.MultiDeviceShare -> MultiDeviceShareScreen(viewModel)
                  }
                }

                if (showQuickActionSheet) {
                  QuickActionBottomSheet(
                    onDismiss = { showQuickActionSheet = false },
                    onActionSelected = { key ->
                      showQuickActionSheet = false
                      handleActionRoute(key)
                    }
                  )
                }

                if (showGlobalSearch) {
                  GlobalSearchDialog(
                    onDismiss = { showGlobalSearch = false },
                    onNavigateTarget = { key ->
                      showGlobalSearch = false
                      handleActionRoute(key)
                    }
                  )
                }

                if (showNotificationsDialog) {
                  MainAppNotificationsDialogHost(
                    viewModel = viewModel,
                    onDismiss = { showNotificationsDialog = false }
                  )
                }

                if (showQuickIncomeDialog) {
                  QuickIncomeDialog(
                    currencySymbol = viewModel.currencySymbol,
                    onDismiss = { showQuickIncomeDialog = false },
                    onSave = { title, amt, method, notes ->
                      viewModel.addIncome(title, amt, method, notes)
                      showQuickIncomeDialog = false
                    }
                  )
                }

                if (showQuickExpenseDialog) {
                  QuickExpenseDialog(
                    currencySymbol = viewModel.currencySymbol,
                    onDismiss = { showQuickExpenseDialog = false },
                    onSave = { cat, amt, method, desc ->
                      viewModel.addExpense(cat, amt, method, desc)
                      showQuickExpenseDialog = false
                    }
                  )
                }

                if (showQuickPurchaseDialog) {
                  QuickPurchaseDialog(
                    currencySymbol = viewModel.currencySymbol,
                    onDismiss = { showQuickPurchaseDialog = false },
                    onSave = { supplier, itemName, qty, price, unit ->
                      viewModel.addPurchase(supplier, itemName, qty, price, unit)
                      showQuickPurchaseDialog = false
                    }
                  )
                }

                if (viewModel.showSetPasswordDialog) {
                  SetPasswordDialog(
                    onPasswordSet = { newPassword ->
                      viewModel.updateCurrentUserPassword(newPassword)
                    }
                  )
                }
              }
            }
          }

          OrderNotificationBannerOverlay(
            viewModel = viewModel,
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 42.dp, start = 16.dp, end = 16.dp)
          )

          ElvoraSnackbarOverlay(
            viewModel = viewModel,
            modifier = Modifier.align(Alignment.BottomCenter)
          )

          androidx.compose.animation.AnimatedVisibility(
            visible = viewModel.showLaunchSplash && saasScreen is SaasAuthScreen.Landing,
            exit = androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(320))
          ) {
            ElvoraLaunchSplashScreen(
              onFinish = { viewModel.dismissLaunchSplash() }
            )
          }
        }
      }
    }
  }
}

@Composable
private fun RootTopAppBarWithAlerts(
  viewModel: ElvoraViewModel,
  title: String,
  isRevenueVisible: Boolean,
  onSearchClick: () -> Unit,
  onToggleRevenue: () -> Unit,
  onProfileClick: () -> Unit,
  onNotificationClick: () -> Unit
) {
  val notificationSummary by viewModel.notificationSummary.collectAsStateWithLifecycle()
  ElvoraTopAppBar(
    title = title,
    notificationCount = notificationSummary.totalCount,
    isRevenueVisible = isRevenueVisible,
    onSearchClick = onSearchClick,
    onToggleRevenue = onToggleRevenue,
    onProfileClick = onProfileClick,
    onNotificationClick = onNotificationClick
  )
}

@Composable
private fun MainAppNotificationsDialogHost(
  viewModel: ElvoraViewModel,
  onDismiss: () -> Unit
) {
  val summary by viewModel.notificationSummary.collectAsStateWithLifecycle()
  NotificationsDialog(
    lowStockItems = summary.lowStockItems,
    delayedOrders = summary.delayedOrders,
    pendingShifts = summary.pendingShifts,
    activePosOrders = summary.activePosOrders,
    onDismiss = onDismiss,
    onOpenLowStock = {
      onDismiss()
      viewModel.navigateTo(ElvoraScreen.LowStock)
    },
    onOpenKds = {
      onDismiss()
      viewModel.navigateTo(ElvoraScreen.KDS)
    },
    onOpenShiftClosing = {
      onDismiss()
      viewModel.navigateTo(ElvoraScreen.ShiftClosing)
    },
    onOpenOrders = {
      onDismiss()
      viewModel.navigateTo(ElvoraScreen.Orders)
    }
  )
}

@Composable
private fun OrderNotificationBannerOverlay(
  viewModel: ElvoraViewModel,
  modifier: Modifier = Modifier
) {
  val activeNotification by viewModel.activeOrderNotification.collectAsStateWithLifecycle()
  LaunchedEffect(activeNotification) {
    if (activeNotification != null) {
      kotlinx.coroutines.delay(7500L)
      viewModel.dismissActiveNotification()
    }
  }

  androidx.compose.animation.AnimatedVisibility(
    visible = activeNotification != null,
    enter = androidx.compose.animation.slideInVertically(initialOffsetY = { -it }) + androidx.compose.animation.fadeIn(),
    exit = androidx.compose.animation.slideOutVertically(targetOffsetY = { -it }) + androidx.compose.animation.fadeOut(),
    modifier = modifier
  ) {
    activeNotification?.let { notif ->
      val isCompletion = notif.eventType.contains("Completed", ignoreCase = true)
      Card(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = com.example.ui.theme.ElvoraCharcoal),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("order_notification_banner")
          .clickable {
            viewModel.dismissActiveNotification()
            if (viewModel.saasAuthScreen is SaasAuthScreen.MainApp) {
              viewModel.navigateTo(ElvoraScreen.Orders)
            }
          }
      ) {
        Row(
          modifier = Modifier.padding(14.dp).fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
          ) {
            Image(
              painter = painterResource(id = R.drawable.ic_elvora_logo),
              contentDescription = "ELVORA Logo",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(42.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                .testTag("order_notification_logo")
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Surface(
                  shape = androidx.compose.foundation.shape.RoundedCornerShape(6.dp),
                  color = if (isCompletion) com.example.ui.theme.ElvoraGreen else com.example.ui.theme.ElvoraPrimary
                ) {
                  Text(
                    notif.tableNumber,
                    color = androidx.compose.ui.graphics.Color.White,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                  )
                }
                Text(
                  if (isCompletion) "Order Ready • ${notif.orderNumber}" else "New Order • ${notif.orderNumber}",
                  color = androidx.compose.ui.graphics.Color.White,
                  fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                  fontSize = 13.sp,
                  maxLines = 1,
                  overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
              }
              Text(
                "Food: ${notif.summary}",
                color = androidx.compose.ui.graphics.Color(0xFFF3EFE6),
                fontSize = 12.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                maxLines = 3,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
              )
            }
          }
          IconButton(onClick = { viewModel.dismissActiveNotification() }) {
            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = androidx.compose.ui.graphics.Color.White)
          }
        }
      }
    }
  }
}

@Composable
private fun ElvoraSnackbarOverlay(
  viewModel: ElvoraViewModel,
  modifier: Modifier = Modifier
) {
  val snackbarHostState = remember { SnackbarHostState() }
  val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()

  LaunchedEffect(uiMessage) {
    uiMessage?.let { msg ->
      snackbarHostState.showSnackbar(msg)
      viewModel.clearMessage()
    }
  }

  SnackbarHost(
    hostState = snackbarHostState,
    modifier = modifier
  )
}
