package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ElvoraSoundNotificationEngine
import com.example.audio.ElvoraSystemNotificationHelper
import com.example.audio.OrderNotificationFormatter
import com.example.audio.SoundNotificationHistoryItem
import com.example.audio.SoundSettingsPreferences
import com.example.audio.SoundSettingsState
import com.example.audio.ActiveOrderNotification
import com.example.data.*
import com.example.location.GoogleMapsLocationHelper
import com.example.payment.*
import com.example.server.ElvoraLocalMenuServer
import com.example.server.LocalNetworkInfo
import com.example.server.QrServerUrlHelper
import com.example.ui.theme.AlvorazThemeManager
import com.example.ui.theme.ThemeModeOption
import com.example.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Immutable
data class NotificationAlertsSummary(
  val lowStockItems: List<InventoryItemEntity> = emptyList(),
  val delayedOrders: List<OrderEntity> = emptyList(),
  val pendingShifts: List<ShiftClosingEntity> = emptyList(),
  val newQrOrders: List<CustomerOrderEntity> = emptyList(),
  val newQrOrderItemSummaries: Map<Long, String> = emptyMap(),
  val activePosOrders: List<OrderEntity> = emptyList(),
  val totalCount: Int = 0
)

sealed class SaasAuthScreen {
  object Landing : SaasAuthScreen()
  object Register : SaasAuthScreen()
  object EmailVerification : SaasAuthScreen()
  object RestaurantRegistration : SaasAuthScreen()
  object SubscriptionPlan : SaasAuthScreen()
  object Login : SaasAuthScreen()
  object SuperAdmin : SaasAuthScreen()
  object MainApp : SaasAuthScreen()
  object CustomerMenu : SaasAuthScreen()
}

sealed class CustomerSubScreen {
  object Menu : CustomerSubScreen()
  object Cart : CustomerSubScreen()
  object Checkout : CustomerSubScreen()
  object Confirmation : CustomerSubScreen()
  object Tracking : CustomerSubScreen()
}

sealed class ElvoraScreen {
  object Dashboard : ElvoraScreen()
  object Orders : ElvoraScreen()
  object CreateOrder : ElvoraScreen()
  object QuickBilling : ElvoraScreen()
  object DeliveryOrder : ElvoraScreen()
  object Tables : ElvoraScreen()
  object Menu : ElvoraScreen()
  object Manage : ElvoraScreen()
  object QrMenuManager : ElvoraScreen()
  object Finance : ElvoraScreen()
  object Inventory : ElvoraScreen()
  object LowStock : ElvoraScreen()
  object ShiftClosing : ElvoraScreen()
  object Recipes : ElvoraScreen()
  object WasteTracker : ElvoraScreen()
  object Customers : ElvoraScreen()
  object Staff : ElvoraScreen()
  object Reports : ElvoraScreen()
  object KDS : ElvoraScreen()
  object SoundSettings : ElvoraScreen()
  object Settings : ElvoraScreen()
  object Support : ElvoraScreen()
  object Profile : ElvoraScreen()
  object Subscription : ElvoraScreen()
}

@OptIn(ExperimentalCoroutinesApi::class)
class ElvoraViewModel(application: Application) : AndroidViewModel(application) {
  private val soundPrefs = SoundSettingsPreferences(application)
  private val uiPrefs = application.getSharedPreferences("elvora_ui_prefs", Context.MODE_PRIVATE)
  private val soundEngine = ElvoraSoundNotificationEngine(application)
  private val viewModelStartTime = System.currentTimeMillis()

  private val _soundSettings = MutableStateFlow(soundPrefs.load())
  val soundSettings: StateFlow<SoundSettingsState> = _soundSettings.asStateFlow()

  private val _soundHistory = MutableStateFlow<List<SoundNotificationHistoryItem>>(emptyList())
  val soundHistory: StateFlow<List<SoundNotificationHistoryItem>> = _soundHistory.asStateFlow()

  private val _activeOrderNotification = MutableStateFlow<ActiveOrderNotification?>(null)
  val activeOrderNotification: StateFlow<ActiveOrderNotification?> = _activeOrderNotification.asStateFlow()

  private val _localNetworkInfo = MutableStateFlow(
    LocalNetworkInfo(
      ipAddress = null,
      baseUrl = null,
      isLanReachable = false,
      interfaceLabel = "Starting server...",
      hintMessage = "Starting local menu server..."
    )
  )
  val localNetworkInfo: StateFlow<LocalNetworkInfo> = _localNetworkInfo.asStateFlow()

  private val _localServerPort = MutableStateFlow(QrServerUrlHelper.DEFAULT_PORT)
  val localServerPort: StateFlow<Int> = _localServerPort.asStateFlow()

  private val _customServerBaseUrl = MutableStateFlow("")
  val customServerBaseUrl: StateFlow<String> = _customServerBaseUrl.asStateFlow()

  private val db = ElvoraDatabase.getDatabase(application)
  private val repository = ElvoraRepository(db.elvoraDao(), db.saasDao(), db.qrDao(), db.subscriptionDao(), db)
  private val bankVerifier = MachhapuchchhreBankVerifier()
  private val localMenuServer = ElvoraLocalMenuServer(application, repository) { info, port ->
    _localNetworkInfo.value = info
    _localServerPort.value = port
  }

  fun dismissActiveNotification() {
    _activeOrderNotification.value = null
  }

  fun refreshServerNetwork() {
    localMenuServer.refreshNetworkInfo()
    val info = _localNetworkInfo.value
    showMessage(
      if (info.isLanReachable && info.baseUrl != null) {
        "Live Scan Server ready: ${info.baseUrl}"
      } else {
        info.interfaceLabel
      }
    )
  }

  fun setCustomServerBaseUrl(url: String) {
    _customServerBaseUrl.value = url.trim().trimEnd('/')
    showMessage(
      if (_customServerBaseUrl.value.isBlank()) {
        "Switched back to automatic Wi-Fi/Hotspot IP."
      } else {
        "Custom QR scan server URL updated."
      }
    )
  }

  fun getEffectiveServerBaseUrl(): String? {
    return _customServerBaseUrl.value.takeIf { it.isNotBlank() } ?: _localNetworkInfo.value.baseUrl
  }

  fun getScannableQrUrl(qr: RestaurantQrCodeEntity): String {
    return QrServerUrlHelper.buildScannableUrl(
      qr = qr,
      serverBaseUrl = _localNetworkInfo.value.baseUrl,
      customBaseUrl = _customServerBaseUrl.value
    )
  }

  private var customerWatcherInitialized = false
  private val knownCustomerOrderStatuses = mutableMapOf<Long, String>()
  private val announcedNewKeys = mutableSetOf<String>()
  private val announcedCompletedKeys = mutableSetOf<String>()

  private var posWatcherInitialized = false
  private val knownPosOrderStatuses = mutableMapOf<Long, String>()

  private fun trimTrackingCachesIfNeeded() {
    if (announcedNewKeys.size > 500) {
      val keep = announcedNewKeys.toList().takeLast(250)
      announcedNewKeys.clear()
      announcedNewKeys.addAll(keep)
    }
    if (announcedCompletedKeys.size > 500) {
      val keep = announcedCompletedKeys.toList().takeLast(250)
      announcedCompletedKeys.clear()
      announcedCompletedKeys.addAll(keep)
    }
    if (knownCustomerOrderStatuses.size > 500) {
      val drop = knownCustomerOrderStatuses.keys.take(250)
      drop.forEach { knownCustomerOrderStatuses.remove(it) }
    }
    if (knownPosOrderStatuses.size > 500) {
      val drop = knownPosOrderStatuses.keys.take(250)
      drop.forEach { knownPosOrderStatuses.remove(it) }
    }
  }

  // Pending Onboarding & Reset State (initialized before init and flows)
  var pendingVerificationEmail by mutableStateOf("")
    private set
  var pendingOtp by mutableStateOf("")
    private set
  private var pendingResetTarget by mutableStateOf("")
  private var pendingResetOtp by mutableStateOf("")
  private var pendingResetExpiresAt by mutableStateOf(0L)
  private var pendingUserId by mutableStateOf(0L)
  private var pendingRestaurantId by mutableStateOf(0L)

  // Authentication Session Gate
  var isAuthenticated by mutableStateOf(false)
    private set
  private var pendingAuthRedirect: SaasAuthScreen? = null

  // Customer-Facing QR Menu State (initialized before init and flows)
  var customerRestaurant by mutableStateOf<RestaurantTenantEntity?>(null)
    private set
  var customerQrCode by mutableStateOf<RestaurantQrCodeEntity?>(null)
    private set
  var customerQrSettings by mutableStateOf<QrOrderingSettingsEntity?>(null)
    private set
  var customerActiveSession by mutableStateOf<DiningSessionEntity?>(null)
    private set
  var customerSubView by mutableStateOf<CustomerSubScreen>(CustomerSubScreen.Menu)
    private set
  var customerCart by mutableStateOf<List<CustomerCartLine>>(emptyList())
    private set
  var customerPromoCode by mutableStateOf("")
    private set
  var customerDiscountAmount by mutableDoubleStateOf(0.0)
    private set
  var activeCustomerOrderId by mutableStateOf<Long?>(null)
    private set
  var isPlacingCustomerOrder by mutableStateOf(false)
    private set
  var customerOrderError by mutableStateOf<String?>(null)
    private set
  var lastPlacedCustomerOrder by mutableStateOf<CustomerOrderEntity?>(null)
    private set

  var showLaunchSplash by mutableStateOf(true)
    private set

  fun dismissLaunchSplash() {
    showLaunchSplash = false
  }

  var saasAuthScreen by mutableStateOf<SaasAuthScreen>(SaasAuthScreen.Landing)
    private set

  private var returnToMainAppFromCustomer by mutableStateOf(false)

  private var previousScreen by mutableStateOf<ElvoraScreen>(ElvoraScreen.Dashboard)
  var currentScreen by mutableStateOf<ElvoraScreen>(ElvoraScreen.Dashboard)
    private set

  fun navigateSaas(screen: SaasAuthScreen) {
    if (screen is SaasAuthScreen.SuperAdmin && (!isAuthenticated || !isSuperAdmin)) {
      pendingAuthRedirect = SaasAuthScreen.SuperAdmin
      saasAuthScreen = SaasAuthScreen.Login
      showMessage("Please sign in with an Administrator account to access Super Admin Console.")
      return
    }
    if (screen !is SaasAuthScreen.Login) {
      pendingAuthRedirect = null
    }
    saasAuthScreen = screen
  }

  fun navigateTo(screen: ElvoraScreen) {
    val gatedFeature = requiredFeatureForScreen(screen)
    if (gatedFeature != null && !isFeatureUnlocked(gatedFeature)) {
      val needed = if (gatedFeature.requiredTier == ElvoraPlanTier.ADVANCED) {
        "Advanced"
      } else {
        "Standard or Free Trial"
      }
      showMessage("${gatedFeature.title} requires an active verified $needed subscription.")
      currentScreen = ElvoraScreen.Subscription
      return
    }
    if (screen != currentScreen) {
      if (currentScreen is ElvoraScreen.Dashboard ||
        currentScreen is ElvoraScreen.Orders ||
        currentScreen is ElvoraScreen.Reports ||
        currentScreen is ElvoraScreen.Manage
      ) {
        previousScreen = currentScreen
      }
      currentScreen = screen
    }
  }

  fun navigateBack(): Boolean {
    return if (currentScreen !is ElvoraScreen.Dashboard) {
      val target =
        if (currentScreen is ElvoraScreen.Orders ||
          currentScreen is ElvoraScreen.Reports ||
          currentScreen is ElvoraScreen.Manage
        ) {
          ElvoraScreen.Dashboard
        } else if (previousScreen != currentScreen) {
          previousScreen
        } else {
          ElvoraScreen.Dashboard
        }
      currentScreen = target
      true
    } else {
      false
    }
  }

  // UI Snackbar feedback
  private val _uiMessage = MutableStateFlow<String?>(null)
  val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

  fun showMessage(message: String) {
    _uiMessage.value = message
  }

  fun clearMessage() {
    _uiMessage.value = null
  }

  // Theme & Visibility
  var isDarkMode by mutableStateOf(false)
    private set
  var isRevenueVisible by mutableStateOf(uiPrefs.getBoolean("revenue_visible", true))
    private set
  var isPasswordSet by mutableStateOf(true)
    private set
  var showSetPasswordDialog by mutableStateOf(false)
    private set

  fun setThemeMode(mode: ThemeModeOption) {
    AlvorazThemeManager.changeThemeMode(mode)
    isDarkMode = mode == ThemeModeOption.DARK
    uiPrefs.edit().putString("theme_mode", mode.name).apply()
  }

  fun toggleDarkMode() {
    val next = if (AlvorazThemeManager.themeMode == ThemeModeOption.DARK) {
      ThemeModeOption.LIGHT
    } else {
      ThemeModeOption.DARK
    }
    setThemeMode(next)
  }

  fun toggleRevenueVisibility() {
    isRevenueVisible = !isRevenueVisible
    uiPrefs.edit().putBoolean("revenue_visible", isRevenueVisible).apply()
  }

  fun getRememberedLoginEmail(): String = uiPrefs.getString("remembered_email", "") ?: ""

  fun isRememberMeEnabled(): Boolean = uiPrefs.getBoolean("remember_me", false)

  fun saveRememberedLoginEmail(emailOrPhone: String, remember: Boolean) {
    uiPrefs.edit()
      .putBoolean("remember_me", remember)
      .putString("remembered_email", if (remember) emailOrPhone.trim() else "")
      .apply()
  }

  fun openSetPasswordModal() {
    showSetPasswordDialog = true
  }

  fun dismissSetPasswordModal() {
    showSetPasswordDialog = false
  }

  // Dashboard Widget Layout Toggles
  var showLowStockBanner by mutableStateOf(uiPrefs.getBoolean("show_low_stock_banner", true))
  var showFinancialKpis by mutableStateOf(uiPrefs.getBoolean("show_financial_kpis", true))
  var showOrderKpis by mutableStateOf(uiPrefs.getBoolean("show_order_kpis", true))
  var showOrderDishes by mutableStateOf(uiPrefs.getBoolean("show_order_dishes", true))
  var showInventoryKpis by mutableStateOf(uiPrefs.getBoolean("show_inventory_kpis", true))
  var showQuickModules by mutableStateOf(uiPrefs.getBoolean("show_quick_modules", true))

  fun persistDashboardLayoutToggles() {
    uiPrefs.edit()
      .putBoolean("show_low_stock_banner", showLowStockBanner)
      .putBoolean("show_financial_kpis", showFinancialKpis)
      .putBoolean("show_order_kpis", showOrderKpis)
      .putBoolean("show_order_dishes", showOrderDishes)
      .putBoolean("show_inventory_kpis", showInventoryKpis)
      .putBoolean("show_quick_modules", showQuickModules)
      .apply()
  }

  var preselectedMenuItemId by mutableStateOf<Long?>(null)
    private set

  fun preselectMenuItemForOrder(menuItemId: Long) {
    preselectedMenuItemId = menuItemId
    navigateTo(ElvoraScreen.CreateOrder)
  }

  fun consumePreselectedMenuItem(): Long? {
    val id = preselectedMenuItemId
    preselectedMenuItemId = null
    return id
  }

  // Active User Session & Business Settings
  var currentUserId by mutableStateOf(1L)
    private set
  var currentUserName by mutableStateOf("Bishwas Ayush")
    private set
  var currentUserEmail by mutableStateOf("bishwasaayush7@gmail.com")
    private set
  var currentUserPhone by mutableStateOf("9841234567")
    private set
  var currentUserRole by mutableStateOf("Administrator / Owner")
    private set
  var isSuperAdmin by mutableStateOf(false)
    private set

  var activeRestaurantId by mutableStateOf(1L)
    private set
  var activeRestaurantName by mutableStateOf("ELVORA Fine Dining & Bar")
    private set
  var activeRestaurantCity by mutableStateOf("Kathmandu")
    private set
  var activeRestaurantPhone by mutableStateOf("9841234567")
    private set
  var activeRestaurantAddress by mutableStateOf("Durbar Marg, Kathmandu")
    private set
  var activeRestaurantLatitude by mutableDoubleStateOf(27.7116)
    private set
  var activeRestaurantLongitude by mutableDoubleStateOf(85.3156)
    private set
  var activeRestaurantMapsUrl by mutableStateOf("https://www.google.com/maps/search/?api=1&query=27.7116,85.3156")
    private set
  var activeRestaurantPlan by mutableStateOf("Standard")
    private set
  var currencyLabel by mutableStateOf("NPR (Rs.)")
    private set
  var currencySymbol by mutableStateOf("Rs.")
    private set
  var taxRatePercent by mutableDoubleStateOf(13.0)
    private set
  var notificationsEnabled by mutableStateOf(true)
    private set

  fun updateSoundSettings(updated: SoundSettingsState) {
    _soundSettings.value = updated
    soundPrefs.save(updated)
    soundEngine.updateSettings(updated)
  }

  fun enableSoundSystem() {
    soundEngine.unlockAudio()
    val updated = _soundSettings.value.copy(soundSystemEnabled = true)
    updateSoundSettings(updated)
    showMessage("Table notification sound enabled.")
  }

  fun testNewOrderSound() {
    val settings = _soundSettings.value
    val effectiveSettings = if (!settings.soundSystemEnabled || !settings.newOrderSoundEnabled) {
      soundEngine.unlockAudio()
      settings.copy(soundSystemEnabled = true, newOrderSoundEnabled = true)
    } else {
      settings
    }
    val sampleItems = "2x Chicken MoMo, 1x Masala Chai"
    soundEngine.playNewOrderSound(
      tableNumber = "Table 5",
      orderType = "Dine-in",
      itemsSummary = sampleItems,
      settings = effectiveSettings
    )
    if (notificationsEnabled) {
      ElvoraSystemNotificationHelper.postOrderNotification(
        context = getApplication(),
        eventType = "New Order",
        tableNumber = "Table 5",
        orderNumber = "TEST-01",
        itemsSummary = sampleItems,
        settings = effectiveSettings
      )
    }
    _activeOrderNotification.value = ActiveOrderNotification(
      eventType = "New Order",
      tableNumber = "Table 5",
      orderNumber = "TEST-01",
      summary = sampleItems
    )
    recordSoundHistory(
      SoundNotificationHistoryItem(
        eventType = "New Order",
        orderNumber = "TEST-01",
        tableNumber = "Table 5",
        itemsSummary = sampleItems,
        status = "Notification Played"
      )
    )
    showMessage("New Order Alert • Table 5: $sampleItems")
  }

  fun testOrderCompletedSound() {
    val settings = _soundSettings.value
    val effectiveSettings = if (!settings.soundSystemEnabled || !settings.completedOrderSoundEnabled) {
      soundEngine.unlockAudio()
      settings.copy(soundSystemEnabled = true, completedOrderSoundEnabled = true)
    } else {
      settings
    }
    val sampleItems = "2x Chicken MoMo, 1x Masala Chai"
    soundEngine.playOrderCompletedSound(
      tableNumber = "Table 5",
      orderType = "Dine-in",
      itemsSummary = sampleItems,
      settings = effectiveSettings
    )
    if (notificationsEnabled) {
      ElvoraSystemNotificationHelper.postOrderNotification(
        context = getApplication(),
        eventType = "Order Completed",
        tableNumber = "Table 5",
        orderNumber = "TEST-02",
        itemsSummary = sampleItems,
        settings = effectiveSettings
      )
    }
    _activeOrderNotification.value = ActiveOrderNotification(
      eventType = "Order Completed",
      tableNumber = "Table 5",
      orderNumber = "TEST-02",
      summary = sampleItems
    )
    recordSoundHistory(
      SoundNotificationHistoryItem(
        eventType = "Order Completed",
        orderNumber = "TEST-02",
        tableNumber = "Table 5",
        itemsSummary = sampleItems,
        status = "Notification Played"
      )
    )
    showMessage("Order Completed • Table 5: $sampleItems")
  }

  fun replaySoundHistoryItem(item: SoundNotificationHistoryItem) {
    soundEngine.unlockAudio()
    val settings = _soundSettings.value.copy(
      soundSystemEnabled = true,
      newOrderSoundEnabled = true,
      completedOrderSoundEnabled = true
    )
    if (item.eventType.contains("Completed", ignoreCase = true)) {
      soundEngine.playOrderCompletedSound(
        tableNumber = item.tableNumber,
        orderType = "Dine-in",
        itemsSummary = item.itemsSummary,
        settings = settings
      )
    } else {
      soundEngine.playNewOrderSound(
        tableNumber = item.tableNumber,
        orderType = "Dine-in",
        itemsSummary = item.itemsSummary,
        settings = settings
      )
    }
    _activeOrderNotification.value = ActiveOrderNotification(
      eventType = item.eventType,
      tableNumber = item.tableNumber,
      orderNumber = item.orderNumber,
      summary = item.itemsSummary
    )
    showMessage("Replaying alert for ${item.tableNumber}: ${item.itemsSummary}")
  }

  fun clearSoundHistory() {
    _soundHistory.value = emptyList()
  }

  private fun recordSoundHistory(entry: SoundNotificationHistoryItem) {
    _soundHistory.value = (listOf(entry) + _soundHistory.value).take(60)
  }

  private fun startRealTimeOrderSoundWatchers() {
    // 1. Real-time Customer QR Orders watcher (instant detection on new QR orders & completions)
    viewModelScope.launch {
      repository.allCustomerOrders.collect { list ->
        if (!customerWatcherInitialized) {
          customerWatcherInitialized = true
          list.forEach { order ->
            knownCustomerOrderStatuses[order.id] = order.status
            announcedNewKeys.add("CUST_${order.id}")
            order.posOrderId?.let { announcedNewKeys.add("POS_$it") }
            if (order.status == "Completed") {
              announcedCompletedKeys.add("CUST_${order.id}")
              order.posOrderId?.let { announcedCompletedKeys.add("POS_$it") }
            }
          }
          return@collect
        }

        val ordered = list.sortedBy { it.createdAt }
        for (order in ordered) {
          val prevStatus = knownCustomerOrderStatuses[order.id]
          if (prevStatus == null) {
            knownCustomerOrderStatuses[order.id] = order.status
            val isFreshOrder = order.createdAt >= (viewModelStartTime - 5000L)
            if (isFreshOrder && announcedNewKeys.add("CUST_${order.id}")) {
              order.posOrderId?.let { announcedNewKeys.add("POS_$it") }
              if (order.restaurantId == activeRestaurantId || order.restaurantId == customerRestaurant?.id) {
                var dbItems = repository.getCustomerOrderItemsOnce(order.id)
                var retries = 0
                while (dbItems.isEmpty() && retries < 5) {
                  delay(80L)
                  dbItems = repository.getCustomerOrderItemsOnce(order.id)
                  retries++
                }
                val itemPairs = dbItems.map { it.quantity to it.itemName }
                dispatchNewOrderAnnouncement(
                  orderNumber = order.orderNumber,
                  tableNumber = order.tableNumber,
                  orderType = order.orderType,
                  items = itemPairs
                )
              }
            } else {
              announcedNewKeys.add("CUST_${order.id}")
              order.posOrderId?.let { announcedNewKeys.add("POS_$it") }
            }
            if (order.status == "Completed") {
              announcedCompletedKeys.add("CUST_${order.id}")
              order.posOrderId?.let { announcedCompletedKeys.add("POS_$it") }
            }
          } else if (prevStatus != "Completed" && order.status == "Completed") {
            knownCustomerOrderStatuses[order.id] = order.status
            if (announcedCompletedKeys.add("CUST_${order.id}")) {
              order.posOrderId?.let { announcedCompletedKeys.add("POS_$it") }
              if (order.restaurantId == activeRestaurantId || order.restaurantId == customerRestaurant?.id) {
                val dbItems = repository.getCustomerOrderItemsOnce(order.id)
                val itemPairs = dbItems.map { it.quantity to it.itemName }
                dispatchOrderCompletedAnnouncement(
                  orderNumber = order.orderNumber,
                  tableNumber = order.tableNumber,
                  orderType = order.orderType,
                  items = itemPairs
                )
              }
            }
          } else {
            knownCustomerOrderStatuses[order.id] = order.status
          }
        }
        trimTrackingCachesIfNeeded()
      }
    }

    // 2. Real-time POS / Kitchen Display Orders watcher (handles KDS & manual POS orders without repeating QR orders)
    viewModelScope.launch {
      repository.allOrders.collect { list ->
        if (!posWatcherInitialized) {
          posWatcherInitialized = true
          list.forEach { order ->
            knownPosOrderStatuses[order.id] = order.status
            announcedNewKeys.add("POS_${order.id}")
            if (order.status == "Completed") {
              announcedCompletedKeys.add("POS_${order.id}")
            }
          }
          return@collect
        }

        val ordered = list.sortedBy { it.timestamp }
        for (order in ordered) {
          val prevStatus = knownPosOrderStatuses[order.id]
          val isQrSyncedOrder = order.orderNumber.startsWith("QR-")
          if (prevStatus == null) {
            knownPosOrderStatuses[order.id] = order.status
            val isFreshOrder = order.timestamp >= (viewModelStartTime - 5000L)
            if (!isQrSyncedOrder && isFreshOrder && announcedNewKeys.add("POS_${order.id}")) {
              if (order.restaurantId == activeRestaurantId) {
                val parsed = OrderNotificationFormatter.parseItemsSummary(order.itemsSummary)
                dispatchNewOrderAnnouncement(
                  orderNumber = order.orderNumber,
                  tableNumber = order.tableName,
                  orderType = order.orderType,
                  items = parsed
                )
              }
            } else {
              announcedNewKeys.add("POS_${order.id}")
            }
            if (order.status == "Completed") {
              announcedCompletedKeys.add("POS_${order.id}")
            }
          } else if (prevStatus != "Completed" && order.status == "Completed") {
            knownPosOrderStatuses[order.id] = order.status
            if (!isQrSyncedOrder && announcedCompletedKeys.add("POS_${order.id}")) {
              if (order.restaurantId == activeRestaurantId) {
                val parsed = OrderNotificationFormatter.parseItemsSummary(order.itemsSummary)
                dispatchOrderCompletedAnnouncement(
                  orderNumber = order.orderNumber,
                  tableNumber = order.tableName,
                  orderType = order.orderType,
                  items = parsed
                )
              }
            }
          } else {
            knownPosOrderStatuses[order.id] = order.status
          }
        }
        trimTrackingCachesIfNeeded()
      }
    }
  }

  private fun dispatchNewOrderAnnouncement(
    orderNumber: String,
    tableNumber: String,
    orderType: String,
    items: List<Pair<Int, String>>
  ) {
    val settings = _soundSettings.value
    val displayTable = tableNumber.trim().ifBlank { orderType.ifBlank { "Counter" } }
    val summary = OrderNotificationFormatter.formatItemsForDisplay(items)
    val isCustomerScreen = saasAuthScreen is SaasAuthScreen.CustomerMenu
    val blockedByCustomerScreen = isCustomerScreen && !settings.announceCustomerScreen

    val statusLabel = when {
      !settings.soundSystemEnabled || !settings.newOrderSoundEnabled -> "Muted (Disabled)"
      blockedByCustomerScreen -> "Muted (Customer Screen)"
      else -> {
        soundEngine.playNewOrderSound(
          tableNumber = displayTable,
          orderType = orderType,
          itemsSummary = summary,
          settings = settings
        )
        if (notificationsEnabled) {
          ElvoraSystemNotificationHelper.postOrderNotification(
            context = getApplication(),
            eventType = "New Order",
            tableNumber = displayTable,
            orderNumber = orderNumber,
            itemsSummary = summary,
            settings = settings
          )
        }
        _activeOrderNotification.value = ActiveOrderNotification(
          eventType = "New Order",
          tableNumber = displayTable,
          orderNumber = orderNumber,
          summary = summary
        )
        "Played"
      }
    }

    recordSoundHistory(
      SoundNotificationHistoryItem(
        eventType = "New Order",
        orderNumber = orderNumber,
        tableNumber = displayTable,
        itemsSummary = summary,
        status = statusLabel
      )
    )
  }

  private fun dispatchOrderCompletedAnnouncement(
    orderNumber: String,
    tableNumber: String,
    orderType: String,
    items: List<Pair<Int, String>> = emptyList()
  ) {
    val settings = _soundSettings.value
    val displayTable = tableNumber.trim().ifBlank { orderType.ifBlank { "Counter" } }
    val summary = if (items.isEmpty()) {
      "Order Completed"
    } else {
      OrderNotificationFormatter.formatItemsForDisplay(items)
    }
    val isCustomerScreen = saasAuthScreen is SaasAuthScreen.CustomerMenu
    val blockedByCustomerScreen = isCustomerScreen && !settings.announceCustomerScreen

    val statusLabel = when {
      !settings.soundSystemEnabled || !settings.completedOrderSoundEnabled -> "Muted (Disabled)"
      blockedByCustomerScreen -> "Muted (Customer Screen)"
      else -> {
        soundEngine.playOrderCompletedSound(
          tableNumber = displayTable,
          orderType = orderType,
          itemsSummary = summary,
          settings = settings
        )
        if (notificationsEnabled) {
          ElvoraSystemNotificationHelper.postOrderNotification(
            context = getApplication(),
            eventType = "Order Completed",
            tableNumber = displayTable,
            orderNumber = orderNumber,
            itemsSummary = summary,
            settings = settings
          )
        }
        _activeOrderNotification.value = ActiveOrderNotification(
          eventType = "Order Completed",
          tableNumber = displayTable,
          orderNumber = orderNumber,
          summary = summary
        )
        "Played"
      }
    }

    recordSoundHistory(
      SoundNotificationHistoryItem(
        eventType = "Order Completed",
        orderNumber = orderNumber,
        tableNumber = displayTable,
        itemsSummary = summary,
        status = statusLabel
      )
    )
  }

  // Multi-Tenant Scoped Restaurant Flows (SQL-filtered & lifecycle-scoped)
  val tables: StateFlow<List<TableEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getTablesForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val menuItems: StateFlow<List<MenuItemEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getMenuItemsForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val orders: StateFlow<List<OrderEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getOrdersForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val inventory: StateFlow<List<InventoryItemEntity>> =
    repository.allInventory.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val recipes: StateFlow<List<RecipeItemEntity>> =
    repository.allRecipes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val shiftClosings: StateFlow<List<ShiftClosingEntity>> =
    repository.allShiftClosings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val wasteRecords: StateFlow<List<WasteRecordEntity>> =
    repository.allWasteRecords.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val transactions: StateFlow<List<TransactionEntity>> =
    repository.allTransactions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val customers: StateFlow<List<CustomerEntity>> =
    repository.allCustomers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val staffList: StateFlow<List<StaffEntity>> =
    repository.allStaff.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val allRestaurants: StateFlow<List<RestaurantTenantEntity>> =
    repository.allRestaurants.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val allUsers: StateFlow<List<TenantUserEntity>> =
    repository.allUsers.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  // SaaS Subscription & Payment Flows
  val allPlans: StateFlow<List<SubscriptionPlanEntity>> =
    repository.allSubscriptionPlans.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val allSubscriptions: StateFlow<List<RestaurantSubscriptionEntity>> =
    repository.allSubscriptions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val allSubscriptionPayments: StateFlow<List<SubscriptionPaymentEntity>> =
    repository.allSubscriptionPayments.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val allPaymentAuditLogs: StateFlow<List<PaymentAuditLogEntity>> =
    repository.allPaymentAuditLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val activeSubscriptionEntitlements: StateFlow<SubscriptionEntitlements> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getSubscriptionFlow(restId) }
      .map { sub -> SubscriptionPlanCatalog.computeEntitlements(sub) }
      .stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        SubscriptionPlanCatalog.computeEntitlements(null)
      )

  var isSubmittingPayment by mutableStateOf(false)
    private set

  fun getBankConfigStatus(): BankCredentialsConfig = bankVerifier.getConfigStatus()

  fun getAuditLogsForPayment(paymentId: Long): Flow<List<PaymentAuditLogEntity>> =
    repository.getAuditLogsForPayment(paymentId)

  fun requiredFeatureForScreen(screen: ElvoraScreen): ElvoraFeature? = when (screen) {
    ElvoraScreen.Reports -> ElvoraFeature.ADVANCED_ANALYTICS_REPORTS
    ElvoraScreen.Recipes -> ElvoraFeature.RECIPE_COSTING_AUTO_DEDUCT
    ElvoraScreen.WasteTracker -> ElvoraFeature.WASTE_EXPIRY_TRACKING
    ElvoraScreen.Finance -> ElvoraFeature.ADVANCED_FINANCE_PNL
    ElvoraScreen.CreateOrder,
    ElvoraScreen.QuickBilling,
    ElvoraScreen.DeliveryOrder,
    ElvoraScreen.Orders -> ElvoraFeature.POS_BILLING
    ElvoraScreen.KDS -> ElvoraFeature.KDS
    ElvoraScreen.QrMenuManager -> ElvoraFeature.QR_MENU_ORDERING
    ElvoraScreen.Tables -> ElvoraFeature.TABLES
    ElvoraScreen.Inventory,
    ElvoraScreen.LowStock -> ElvoraFeature.INVENTORY_BASIC
    ElvoraScreen.ShiftClosing -> ElvoraFeature.SHIFT_HANDOVER
    ElvoraScreen.Staff -> ElvoraFeature.STAFF_ROLES
    ElvoraScreen.Customers -> ElvoraFeature.CUSTOMERS
    else -> null
  }

  fun isFeatureUnlocked(feature: ElvoraFeature): Boolean {
    return activeSubscriptionEntitlements.value.isFeatureUnlocked(feature)
  }

  fun getSubscriptionForActiveRestaurant(): Flow<RestaurantSubscriptionEntity?> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getSubscriptionFlow(restId) }

  fun getPaymentsForActiveRestaurant(): Flow<List<SubscriptionPaymentEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getPaymentsForRestaurant(restId) }

  fun getInvoicesForActiveRestaurant(): Flow<List<SubscriptionInvoiceEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getInvoicesForRestaurant(restId) }

  // QR Management & Customer Ordering Flows (multi-tenant scoped to activeRestaurantId)
  val allAvailableQrCodes: StateFlow<List<RestaurantQrCodeEntity>> =
    repository.allQrCodes.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val qrCodes: StateFlow<List<RestaurantQrCodeEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getQrCodesForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val qrDesign: StateFlow<QrDesignEntity> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId ->
        repository.getQrDesignFlow(restId).map { it ?: DemoDataProvider.demoQrDesign(restId, activeRestaurantName) }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DemoDataProvider.demoQrDesign())

  val qrSettings: StateFlow<QrOrderingSettingsEntity> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId ->
        repository.getQrSettingsFlow(restId).map { it ?: DemoDataProvider.demoQrSettings(restId) }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DemoDataProvider.demoQrSettings())

  val diningSessions: StateFlow<List<DiningSessionEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getDiningSessionsForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val customerOrders: StateFlow<List<CustomerOrderEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getCustomerOrdersForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val allCustomerOrderItems: StateFlow<List<CustomerOrderItemEntity>> =
    repository.allCustomerOrderItems.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val allOrderCustomizations: StateFlow<List<OrderCustomizationEntity>> =
    repository.allOrderCustomizations.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val qrScanLogs: StateFlow<List<QrScanLogEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getScanLogsForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val notificationSummary: StateFlow<NotificationAlertsSummary> =
    combine(
      combine(inventory, orders, shiftClosings) { invList, orderList, shiftList ->
        Triple(invList, orderList, shiftList)
      },
      combine(customerOrders, allCustomerOrderItems, snapshotFlow { notificationsEnabled }) { qrOrderList, qrItems, enabled ->
        Triple(qrOrderList, qrItems, enabled)
      }
    ) { left, right ->
      val (invList, orderList, shiftList) = left
      val (qrOrderList, qrItems, enabled) = right
      val now = System.currentTimeMillis()
      val lowStock = invList.filter { it.currentStock <= it.minStock }
      val delayed = orderList.filter {
        (it.status == "Active" || it.status == "KOT") &&
          ((now - it.timestamp) / 60000L) > 12L
      }
      val pending = shiftList.filter { it.status == "Submitted" }
      val newQr = qrOrderList.filter { it.status == "Order Placed" }
      val qrItemsGrouped = qrItems.groupBy { it.customerOrderId }
      val qrItemSummaries = newQr.associate { qrOrd ->
        val lines = qrItemsGrouped[qrOrd.id].orEmpty()
        val text = if (lines.isEmpty()) {
          "Tap to view ordered items"
        } else {
          lines.joinToString(", ") { "${it.quantity}x ${it.itemName}" }
        }
        qrOrd.id to text
      }
      val newQrNumbers = newQr.map { it.orderNumber }.toSet()
      val delayedIds = delayed.map { it.id }.toSet()
      val activePos = orderList.filter { ord ->
        (ord.status == "Active" || ord.status == "KOT" || ord.status == "Ready") &&
          ord.orderNumber !in newQrNumbers &&
          ord.id !in delayedIds
      }
      val total = if (enabled) lowStock.size + delayed.size + pending.size + newQr.size + activePos.size else 0
      NotificationAlertsSummary(
        lowStockItems = lowStock,
        delayedOrders = delayed,
        pendingShifts = pending,
        newQrOrders = newQr,
        newQrOrderItemSummaries = qrItemSummaries,
        activePosOrders = activePos,
        totalCount = total
      )
    }
      .flowOn(Dispatchers.Default)
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationAlertsSummary())

  val customerMenuItems: StateFlow<List<MenuItemEntity>> =
    snapshotFlow { customerRestaurant?.id }
      .flatMapLatest { restId ->
        if (restId == null) flowOf(emptyList()) else repository.getMenuItemsForRestaurant(restId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val customerTrackedOrder: StateFlow<CustomerOrderEntity?> =
    snapshotFlow { activeCustomerOrderId }
      .flatMapLatest { orderId ->
        if (orderId == null) flowOf(null) else repository.getCustomerOrderFlow(orderId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

  val customerTrackedOrderHistory: StateFlow<List<CustomerOrderStatusHistoryEntity>> =
    snapshotFlow { activeCustomerOrderId }
      .flatMapLatest { orderId ->
        if (orderId == null) flowOf(emptyList()) else repository.getStatusHistoryFlow(orderId)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val customerSessionOrders: StateFlow<List<CustomerOrderEntity>> =
    snapshotFlow { Pair(customerRestaurant?.id, customerQrCode?.tableNumber) }
      .flatMapLatest { (restId, tblNum) ->
        if (restId == null || tblNum == null) flowOf(emptyList())
        else repository.getActiveCustomerOrdersForTable(restId, tblNum)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  init {
    val savedThemeName = uiPrefs.getString("theme_mode", ThemeModeOption.LIGHT.name)
    val savedMode = runCatching { ThemeModeOption.valueOf(savedThemeName ?: "LIGHT") }
      .getOrDefault(ThemeModeOption.LIGHT)
    AlvorazThemeManager.changeThemeMode(savedMode)
    isDarkMode = savedMode == ThemeModeOption.DARK

    localMenuServer.start()
    soundEngine.updateSettings(_soundSettings.value)
    startRealTimeOrderSoundWatchers()
    val initialRestId = activeRestaurantId
    viewModelScope.launch {
      try {
        val rest = withContext(Dispatchers.IO) {
          repository.getRestaurantById(initialRestId)
        }
        rest?.let { applyRestaurantToSession(it) }
      } catch (_: Exception) {
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    localMenuServer.stop()
    soundEngine.shutdown()
  }

  fun openCustomerSubView(sub: CustomerSubScreen) {
    customerOrderError = null
    customerSubView = sub
  }

  fun scanQrAndOpenCustomerMenu(
    urlOrToken: String,
    fromOwnerPreview: Boolean = false,
    onError: (String) -> Unit = {}
  ) {
    viewModelScope.launch {
      when (val res = repository.resolveQrUrlOrTokens(urlOrToken)) {
        is QrScanResolution.Success -> {
          val previousRestId = customerRestaurant?.id
          val previousTable = customerQrCode?.tableNumber
          if (previousRestId != res.restaurant.id || previousTable != res.qrCode.tableNumber) {
            customerCart = emptyList()
            customerPromoCode = ""
            customerDiscountAmount = 0.0
          }
          customerRestaurant = res.restaurant
          customerQrCode = res.qrCode
          customerQrSettings = res.settings
          customerActiveSession = res.activeSession
          customerOrderError = null
          customerSubView = CustomerSubScreen.Menu
          returnToMainAppFromCustomer = fromOwnerPreview
          saasAuthScreen = SaasAuthScreen.CustomerMenu
        }
        is QrScanResolution.Disabled -> {
          onError(res.message)
          showMessage(res.message)
        }
        is QrScanResolution.NotFound -> {
          onError(res.message)
          showMessage(res.message)
        }
      }
    }
  }

  fun previewCustomerMenuFromOwner(qr: RestaurantQrCodeEntity) {
    scanQrAndOpenCustomerMenu(qr.qrUrl, fromOwnerPreview = true)
  }

  fun exitCustomerMenu() {
    customerOrderError = null
    saasAuthScreen = if (returnToMainAppFromCustomer) {
      SaasAuthScreen.MainApp
    } else {
      SaasAuthScreen.Landing
    }
    returnToMainAppFromCustomer = false
  }

  fun addToCustomerCart(line: CustomerCartLine) {
    customerCart = customerCart + line
    showMessage("Added ${line.menuItem.name} to cart")
  }

  fun updateCustomerCartLine(updated: CustomerCartLine) {
    customerCart = customerCart.map { if (it.cartLineId == updated.cartLineId) updated else it }
    showMessage("Updated ${updated.menuItem.name} options")
  }

  fun incrementCartLine(cartLineId: String) {
    customerCart = customerCart.map {
      if (it.cartLineId == cartLineId) it.copy(quantity = it.quantity + 1) else it
    }
  }

  fun decrementCartLine(cartLineId: String) {
    customerCart = customerCart.mapNotNull {
      if (it.cartLineId == cartLineId) {
        if (it.quantity <= 1) null else it.copy(quantity = it.quantity - 1)
      } else it
    }
  }

  fun removeCartLine(cartLineId: String) {
    customerCart = customerCart.filterNot { it.cartLineId == cartLineId }
  }

  fun applyCustomerPromoCode(code: String): Pair<Boolean, String> {
    val clean = code.trim().uppercase()
    val subtotal = customerCart.sumOf { it.lineTotal }
    return when (clean) {
      "ELVORA10" -> {
        customerPromoCode = clean
        customerDiscountAmount = (subtotal * 0.10).coerceAtLeast(0.0)
        true to "10% discount applied!"
      }
      "WELCOME50" -> {
        customerPromoCode = clean
        customerDiscountAmount = 50.0.coerceAtMost(subtotal)
        true to "Rs. 50 off applied!"
      }
      "" -> {
        customerPromoCode = ""
        customerDiscountAmount = 0.0
        true to "Promo code cleared."
      }
      else -> false to "Invalid promo code. Try ELVORA10 or WELCOME50."
    }
  }

  fun placeCustomerOrder(
    customerName: String,
    customerPhone: String,
    specialInstructions: String,
    paymentMethod: String,
    submissionKey: String
  ) {
    if (isPlacingCustomerOrder) return
    val rest = customerRestaurant ?: return
    val qr = customerQrCode ?: return

    isPlacingCustomerOrder = true
    customerOrderError = null
    val orderedCartSnapshot = customerCart.toList()

    viewModelScope.launch {
      try {
        val result = repository.placeCustomerOrder(
          restaurantId = rest.id,
          qrCode = qr,
          cartLines = orderedCartSnapshot,
          customerName = customerName,
          customerPhone = customerPhone,
          orderSpecialInstructions = specialInstructions,
          paymentMethod = paymentMethod,
          discountAmount = customerDiscountAmount,
          submissionKey = submissionKey
        )
        if (result.success && result.customerOrder != null) {
          lastPlacedCustomerOrder = result.customerOrder
          activeCustomerOrderId = result.customerOrder.id
          customerCart = emptyList()
          customerPromoCode = ""
          customerDiscountAmount = 0.0
          customerSubView = CustomerSubScreen.Confirmation
          triggerOrderNotificationAlert(result.customerOrder, orderedCartSnapshot)
        } else {
          customerOrderError = result.message
          showMessage(result.message)
        }
      } finally {
        isPlacingCustomerOrder = false
      }
    }
  }

  private fun triggerOrderNotificationAlert(
    order: CustomerOrderEntity,
    orderedLines: List<CustomerCartLine>
  ) {
    val settings = customerQrSettings ?: qrSettings.value
    if (settings.customerNotificationsEnabled && notificationsEnabled) {
      val itemsSummary = orderedLines.joinToString(", ") { "${it.quantity}x ${it.menuItem.name}" }
      showMessage("New Order ${order.orderNumber} (${order.tableNumber}): $itemsSummary")
    }
    // Chime sound, top banner with ELVORA logo, and push notification are dispatched
    // automatically by startRealTimeOrderSoundWatchers() upon DB commit.
  }

  fun trackCustomerOrder(orderId: Long) {
    activeCustomerOrderId = orderId
    customerSubView = CustomerSubScreen.Tracking
  }

  fun startOrderMore() {
    customerOrderError = null
    customerSubView = CustomerSubScreen.Menu
  }

  // --- Owner QR Management Actions ---
  fun generateQrForTable(table: TableEntity) {
    viewModelScope.launch {
      val qr = repository.generateQrForTable(activeRestaurantId, table, forceRegenerate = false)
      showMessage("QR ready for ${qr.tableNumber} (${qr.tableLabel})")
    }
  }

  fun generateAllTableQrs() {
    viewModelScope.launch {
      val count = repository.generateQrForAllTables(activeRestaurantId)
      showMessage("Generated QR codes for all $count tables.")
    }
  }

  fun generateTakeawayQr() {
    viewModelScope.launch {
      repository.generateSpecialQr(activeRestaurantId, "TAKEAWAY")
      showMessage("Takeaway QR code generated.")
    }
  }

  fun generateCounterQr() {
    viewModelScope.launch {
      repository.generateSpecialQr(activeRestaurantId, "COUNTER")
      showMessage("Counter Order QR code generated.")
    }
  }

  fun regenerateQrToken(qr: RestaurantQrCodeEntity) {
    viewModelScope.launch {
      repository.regenerateQrToken(qr)
      showMessage("New secure QR token generated for ${qr.tableNumber}.")
    }
  }

  fun toggleQrActive(qr: RestaurantQrCodeEntity) {
    viewModelScope.launch {
      repository.toggleQrActive(qr)
      val state = if (!qr.isActive) "activated" else "deactivated"
      showMessage("QR for ${qr.tableNumber} $state.")
    }
  }

  fun saveQrDesign(design: QrDesignEntity) {
    viewModelScope.launch {
      repository.saveQrDesign(design.copy(restaurantId = activeRestaurantId))
      showMessage("QR design template '${design.templateName}' saved.")
    }
  }

  fun saveQrSettings(settings: QrOrderingSettingsEntity) {
    viewModelScope.launch {
      val scoped = settings.copy(restaurantId = activeRestaurantId)
      repository.saveQrSettings(scoped)
      taxRatePercent = scoped.taxRatePercent
      if (customerRestaurant?.id == activeRestaurantId) {
        customerQrSettings = scoped
      }
      showMessage("QR ordering settings saved.")
    }
  }

  fun updateCustomerOrderStatus(order: CustomerOrderEntity, newStatus: String, note: String = "") {
    viewModelScope.launch {
      repository.updateCustomerOrderStatus(order, newStatus, updatedBy = currentUserName, note = note)
      showMessage("${order.orderNumber} updated to $newStatus")
    }
  }

  fun closeDiningSession(session: DiningSessionEntity) {
    viewModelScope.launch {
      repository.closeDiningSession(session)
      showMessage("Session ${session.sessionCode} closed & table freed.")
    }
  }

  // Authentication & SaaS Onboarding
  fun login(emailOrPhone: String, password: String, onResult: (Boolean, String) -> Unit) {
    val cleanInput = emailOrPhone.trim()
    if (cleanInput.isBlank() || password.isBlank()) {
      onResult(false, "Please enter your email/phone and password.")
      return
    }
    viewModelScope.launch {
      val user = repository.getUserByEmailOrPhone(cleanInput)
      if (user != null) {
        if (PasswordHasher.verifyPassword(password, user.passwordHash)) {
          if (!PasswordHasher.isHashed(user.passwordHash)) {
            repository.updateUser(user.copy(passwordHash = PasswordHasher.hashPassword(password)))
          }
          isAuthenticated = true
          currentUserId = user.id
          currentUserName = user.fullName
          currentUserEmail = user.email
          currentUserPhone = user.phone
          isSuperAdmin = user.isSuperAdmin
          currentUserRole = if (user.isSuperAdmin) "Owner / Super Admin" else "Restaurant Owner"
          isPasswordSet = user.passwordHash.isNotBlank()
          showSetPasswordDialog = user.passwordHash.isBlank()
          val userRest = repository.getRestaurantForOwner(user.id)
            ?: repository.getFirstRestaurant()
          if (userRest != null) {
            applyRestaurantToSession(userRest)
          }
          val redirect = pendingAuthRedirect
          pendingAuthRedirect = null
          if (redirect is SaasAuthScreen.SuperAdmin) {
            if (user.isSuperAdmin) {
              saasAuthScreen = SaasAuthScreen.SuperAdmin
              onResult(true, "Welcome back, Super Admin ${user.fullName}!")
            } else {
              currentScreen = ElvoraScreen.Dashboard
              saasAuthScreen = SaasAuthScreen.MainApp
              onResult(true, "Signed in as ${user.fullName}. Super Admin privileges required for Admin Console.")
            }
          } else {
            currentScreen = ElvoraScreen.Dashboard
            saasAuthScreen = SaasAuthScreen.MainApp
            onResult(true, "Welcome back, ${user.fullName}!")
          }
        } else {
          onResult(false, "Incorrect password. Please try again.")
        }
      } else {
        onResult(false, "Account not found. Please check your credentials or register.")
      }
    }
  }

  fun loginWithGoogle(onResult: (Boolean, String) -> Unit) {
    viewModelScope.launch {
      val googleEmail = "google.user@elvora.app"
      var user = repository.getUserByEmail(googleEmail)
      if (user == null) {
        repository.insertUser(
          TenantUserEntity(
            fullName = "Google Account User",
            email = googleEmail,
            phone = "+9779800000000",
            country = "Nepal",
            passwordHash = PasswordHasher.hashPassword("google_oauth_secure"),
            isVerified = true,
            isSuperAdmin = false
          )
        )
        user = repository.getUserByEmail(googleEmail)
      }
      if (user != null) {
        isAuthenticated = true
        currentUserId = user.id
        currentUserName = user.fullName
        currentUserEmail = user.email
        currentUserPhone = user.phone
        isSuperAdmin = user.isSuperAdmin
        currentUserRole = "Restaurant Owner"
        isPasswordSet = true
        val userRest = repository.getRestaurantForOwner(user.id) ?: repository.getFirstRestaurant()
        if (userRest != null) {
          applyRestaurantToSession(userRest)
        }
        currentScreen = ElvoraScreen.Dashboard
        saasAuthScreen = SaasAuthScreen.MainApp
        onResult(true, "Signed in successfully with Google account!")
      } else {
        onResult(false, "Google Sign-In failed. Please try again.")
      }
    }
  }

  fun registerUser(
    fullName: String,
    email: String,
    phone: String,
    country: String,
    password: String,
    onResult: (Boolean, String) -> Unit
  ) {
    viewModelScope.launch {
      val cleanEmail = email.trim()
      val cleanPhone = phone.trim()
      val existingEmail = repository.getUserByEmail(cleanEmail)
      if (existingEmail != null) {
        onResult(false, "An account with this email already exists.")
        return@launch
      }
      val existingPhone = repository.getUserByPhone(cleanPhone)
      if (existingPhone != null) {
        onResult(false, "An account with this mobile number already exists.")
        return@launch
      }
      val hashedPassword = PasswordHasher.hashPassword(password)
      val newUserId = repository.insertUser(
        TenantUserEntity(
          fullName = fullName.trim(),
          email = cleanEmail,
          phone = cleanPhone,
          country = country.trim().ifBlank { "Nepal" },
          passwordHash = hashedPassword,
          isVerified = false,
          isSuperAdmin = false
        )
      )
      pendingUserId = newUserId
      pendingVerificationEmail = cleanEmail
      pendingOtp = (1000..9999).random().toString()
      currentUserId = newUserId
      currentUserName = fullName.trim()
      currentUserEmail = cleanEmail
      currentUserPhone = cleanPhone
      currentUserRole = "Restaurant Owner"
      isSuperAdmin = false
      isAuthenticated = false
      saasAuthScreen = SaasAuthScreen.EmailVerification
      onResult(true, "Verification OTP sent to $cleanEmail")
    }
  }

  fun verifyOtp(enteredOtp: String, onResult: (Boolean, String) -> Unit) {
    val cleanOtp = enteredOtp.trim()
    if (pendingOtp.isNotBlank() && cleanOtp == pendingOtp) {
      pendingOtp = ""
      viewModelScope.launch {
        val user = repository.getUserByEmail(pendingVerificationEmail)
        if (user != null) {
          repository.updateUser(user.copy(isVerified = true))
        }
        isAuthenticated = true
        saasAuthScreen = SaasAuthScreen.RestaurantRegistration
        onResult(true, "Email verified successfully!")
      }
    } else {
      onResult(false, "Invalid OTP code. Please check and try again.")
    }
  }

  fun resendOtp(): String {
    pendingOtp = (1000..9999).random().toString()
    showMessage("New verification OTP generated: $pendingOtp")
    return pendingOtp
  }

  fun registerRestaurant(
    name: String,
    type: String,
    phone: String,
    email: String,
    city: String,
    address: String,
    currency: String,
    latitude: Double = 27.7116,
    longitude: Double = 85.3156,
    googleMapsUrl: String = "",
    onResult: () -> Unit
  ) {
    viewModelScope.launch {
      val ownerId = if (pendingUserId > 0) pendingUserId else currentUserId
      val slug = name.trim().lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(16).ifBlank { "elvora" }
      val cleanPhone = phone.trim().ifBlank { currentUserPhone }
      val cleanCity = city.trim().ifBlank { "Kathmandu" }
      val cleanAddress = address.trim()
      val parsedCoords = GoogleMapsLocationHelper.parseCoordinatesFromGoogleMapsUrl(googleMapsUrl)
      val finalLat = parsedCoords?.first ?: latitude
      val finalLng = parsedCoords?.second ?: longitude
      val finalMapsUrl = GoogleMapsLocationHelper.buildGoogleMapsUrl(
        latitude = finalLat,
        longitude = finalLng,
        query = listOf(cleanAddress, cleanCity).filter { it.isNotBlank() }.joinToString(", "),
        customUrl = googleMapsUrl
      )
      val newId = repository.insertRestaurant(
        RestaurantTenantEntity(
          ownerId = ownerId,
          restaurantName = name.trim(),
          restaurantType = type.trim().ifBlank { "Restaurant" },
          phone = cleanPhone,
          email = email.trim().ifBlank { currentUserEmail },
          city = cleanCity,
          address = cleanAddress,
          currency = currency.trim().ifBlank { "NPR (Rs.)" },
          subscriptionPlan = "Standard",
          subscriptionStatus = "Active",
          restaurantToken = "$slug-${(100..999).random()}",
          coverImageUrl = "res:img_restaurant_cover",
          latitude = finalLat,
          longitude = finalLng,
          googleMapsUrl = finalMapsUrl
        )
      )
      val now = System.currentTimeMillis()
      val fifteenDays = 15L * 24L * 60L * 60L * 1000L
      repository.insertSubscription(
        RestaurantSubscriptionEntity(
          restaurantId = newId,
          planName = "Free Trial",
          status = "Free Trial",
          startDateMillis = now,
          expiryDateMillis = now + fifteenDays,
          billingDurationMonths = 0,
          priceNpr = 0.0,
          autoRenew = false
        )
      )
      repository.saveQrDesign(DemoDataProvider.demoQrDesign(newId, name.trim()))
      repository.saveQrSettings(DemoDataProvider.demoQrSettings(newId))
      pendingRestaurantId = newId
      activeRestaurantId = newId
      activeRestaurantName = name.trim()
      activeRestaurantCity = cleanCity
      activeRestaurantPhone = cleanPhone
      activeRestaurantAddress = cleanAddress
      activeRestaurantLatitude = finalLat
      activeRestaurantLongitude = finalLng
      activeRestaurantMapsUrl = finalMapsUrl
      currencyLabel = currency.trim().ifBlank { "NPR (Rs.)" }
      currencySymbol = if (currencyLabel.contains("USD")) "$" else "Rs."
      saasAuthScreen = SaasAuthScreen.SubscriptionPlan
      onResult()
    }
  }

  fun selectSubscriptionPlan(plan: String) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val isFreeTrial = plan.equals(SubscriptionPlanCatalog.PLAN_FREE_TRIAL, ignoreCase = true)
      val rest = repository.getRestaurantById(activeRestaurantId)
      val sub = repository.getSubscriptionForRestaurantOnce(activeRestaurantId)

      if (isFreeTrial) {
        val fifteenDays = 15L * 24L * 60L * 60L * 1000L
        val expiry = now + fifteenDays
        activeRestaurantPlan = SubscriptionPlanCatalog.PLAN_FREE_TRIAL
        if (rest != null) {
          repository.updateRestaurant(rest.copy(subscriptionPlan = SubscriptionPlanCatalog.PLAN_FREE_TRIAL, subscriptionStatus = "Active"))
        }
        if (sub != null) {
          repository.updateSubscription(
            sub.copy(
              planName = SubscriptionPlanCatalog.PLAN_FREE_TRIAL,
              status = "Free Trial",
              expiryDateMillis = expiry,
              billingDurationMonths = 0,
              priceNpr = 0.0
            )
          )
        } else {
          repository.insertSubscription(
            RestaurantSubscriptionEntity(
              restaurantId = activeRestaurantId,
              planName = SubscriptionPlanCatalog.PLAN_FREE_TRIAL,
              status = "Free Trial",
              startDateMillis = now,
              expiryDateMillis = expiry,
              billingDurationMonths = 0,
              priceNpr = 0.0
            )
          )
        }
        currentScreen = ElvoraScreen.Dashboard
        saasAuthScreen = SaasAuthScreen.MainApp
        showMessage("ELVORA 15-Day Free Trial activated!")
      } else {
        // Paid plans NEVER activate before payment verification
        val alreadyVerified = sub != null &&
          sub.planName.equals(plan, ignoreCase = true) &&
          sub.status.startsWith("Active", ignoreCase = true) &&
          sub.expiryDateMillis > now
        if (alreadyVerified) {
          activeRestaurantPlan = plan
          currentScreen = ElvoraScreen.Dashboard
          saasAuthScreen = SaasAuthScreen.MainApp
          showMessage("Active verified $plan subscription resumed.")
        } else {
          if (sub == null) {
            repository.insertSubscription(
              RestaurantSubscriptionEntity(
                restaurantId = activeRestaurantId,
                planName = plan,
                status = PaymentStatuses.PENDING_VERIFICATION,
                startDateMillis = now,
                expiryDateMillis = now,
                billingDurationMonths = SubscriptionPlanCatalog.durationMonthsForPlan(plan),
                priceNpr = SubscriptionPlanCatalog.expectedPriceForPlan(plan) ?: 0.0
              )
            )
          }
          currentScreen = ElvoraScreen.Subscription
          saasAuthScreen = SaasAuthScreen.MainApp
          showMessage("Complete Machhapuchchhre Bank QR payment to activate $plan.")
        }
      }
    }
  }

  private fun notifyPaymentSuccessful(payment: SubscriptionPaymentEntity) {
    val settings = _soundSettings.value
    if (settings.soundSystemEnabled) {
      soundEngine.playOrderCompletedSound(
        tableNumber = "ELVORA Billing",
        orderType = "Subscription",
        itemsSummary = "${payment.planName} Activated (NPR %,.0f)".format(payment.amountNpr),
        settings = settings
      )
    }
    if (notificationsEnabled) {
      ElvoraSystemNotificationHelper.postOrderNotification(
        context = getApplication(),
        eventType = "Order Completed",
        tableNumber = "Payment Successful",
        orderNumber = payment.transactionReference.ifBlank { "SUB-${payment.id}" },
        itemsSummary = "${payment.planName} Activated • NPR %,.0f".format(payment.amountNpr),
        settings = settings
      )
    }
    _activeOrderNotification.value = ActiveOrderNotification(
      eventType = "Order Completed",
      tableNumber = "Payment Successful",
      orderNumber = payment.transactionReference,
      summary = "${payment.planName} Subscription Activated (NPR %,.0f)".format(payment.amountNpr)
    )
  }

  fun submitQrSubscriptionPayment(
    customerName: String,
    customerEmail: String,
    planName: String,
    submittedAmountNpr: Double,
    transactionRef: String,
    paymentDateTimeMillis: Long,
    proofUri: Uri?,
    paymentMethod: String = "Machhapuchchhre Bank QR",
    onComplete: (QrPaymentSubmissionOutcome) -> Unit = {}
  ) {
    if (isSubmittingPayment) return
    val cleanName = customerName.trim()
    val cleanEmail = customerEmail.trim()
    val cleanTx = transactionRef.trim()

    if (cleanName.isBlank()) {
      showMessage("Customer Name is required.")
      return
    }
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
      showMessage("Registered Email Address is required.")
      return
    }
    if (cleanTx.isBlank()) {
      showMessage("Transaction ID / Payment Reference Code is required.")
      return
    }
    if (proofUri == null) {
      showMessage("Please upload a JPG, JPEG, PNG, or PDF payment screenshot/receipt.")
      return
    }

    isSubmittingPayment = true
    viewModelScope.launch {
      try {
        val expectedAmount = SubscriptionPlanCatalog.expectedPriceForPlan(planName) ?: submittedAmountNpr
        val durationMonths = SubscriptionPlanCatalog.durationMonthsForPlan(planName)

        val storedProof = withContext(Dispatchers.IO) {
          PaymentEvidenceManager.storeAndValidateProofFromUri(
            context = getApplication(),
            uri = proofUri,
            transactionRef = cleanTx,
            submittedAmountNpr = submittedAmountNpr,
            expectedPlanAmountNpr = expectedAmount,
            paymentDateTimeMillis = paymentDateTimeMillis
          )
        }

        if (!storedProof.success) {
          showMessage(storedProof.errorMessage)
          return@launch
        }

        val outcome = repository.submitAndVerifyQrPayment(
          restaurantId = activeRestaurantId,
          restaurantName = activeRestaurantName.ifBlank { cleanName },
          customerName = cleanName,
          customerEmail = cleanEmail,
          planName = planName,
          submittedAmountNpr = submittedAmountNpr,
          durationMonths = durationMonths,
          paymentMethod = paymentMethod,
          transactionRef = cleanTx,
          paymentDateTimeMillis = paymentDateTimeMillis,
          proofLocalPath = storedProof.localFilePath,
          proofFileName = storedProof.fileName,
          proofMimeType = storedProof.mimeType,
          proofFileHashSha256 = storedProof.sha256Hash,
          fraudResult = storedProof.fraudAnalysis,
          bankVerifier = bankVerifier
        )

        if (outcome.activatedSubscription && outcome.savedPayment.restaurantId == activeRestaurantId) {
          activeRestaurantPlan = outcome.savedPayment.planName
          notifyPaymentSuccessful(outcome.savedPayment)
        }
        onComplete(outcome)
        showMessage(
          if (outcome.activatedSubscription) {
            "Payment Successful! ${outcome.savedPayment.planName} activated."
          } else {
            "Your payment has been submitted successfully. We are verifying your transaction. Your subscription will activate after successful payment verification."
          }
        )
      } finally {
        isSubmittingPayment = false
      }
    }
  }

  fun resubmitPaymentProof(
    payment: SubscriptionPaymentEntity,
    proofUri: Uri,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
  ) {
    viewModelScope.launch {
      val expectedAmount = SubscriptionPlanCatalog.expectedPriceForPlan(payment.planName) ?: payment.amountNpr
      val storedProof = withContext(Dispatchers.IO) {
        PaymentEvidenceManager.storeAndValidateProofFromUri(
          context = getApplication(),
          uri = proofUri,
          transactionRef = payment.transactionReference,
          submittedAmountNpr = payment.amountNpr,
          expectedPlanAmountNpr = expectedAmount,
          paymentDateTimeMillis = payment.paymentDateTimeMillis
        )
      }
      if (!storedProof.success) {
        showMessage(storedProof.errorMessage)
        onResult(false, storedProof.errorMessage)
        return@launch
      }
      repository.resubmitProofScreenshot(
        payment = payment,
        proofLocalPath = storedProof.localFilePath,
        proofFileName = storedProof.fileName,
        proofMimeType = storedProof.mimeType,
        proofFileHashSha256 = storedProof.sha256Hash,
        fraudResult = storedProof.fraudAnalysis,
        actorName = currentUserEmail.ifBlank { currentUserName }
      )
      val msg = "New payment proof uploaded for verification."
      showMessage(msg)
      onResult(true, msg)
    }
  }

  fun submitSubscriptionPayment(
    planName: String,
    amountNpr: Double,
    durationMonths: Int,
    paymentMethod: String,
    transactionRef: String
  ) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val cleanTx = transactionRef.trim()
      val fraud = PaymentFraudAnalyzer.analyzeEvidence(
        fileBytes = null,
        declaredMimeType = "",
        transactionRef = cleanTx,
        submittedAmountNpr = amountNpr,
        expectedPlanAmountNpr = SubscriptionPlanCatalog.expectedPriceForPlan(planName) ?: amountNpr,
        paymentDateTimeMillis = now
      )
      val outcome = repository.submitAndVerifyQrPayment(
        restaurantId = activeRestaurantId,
        restaurantName = activeRestaurantName,
        customerName = currentUserName,
        customerEmail = currentUserEmail,
        planName = planName,
        submittedAmountNpr = amountNpr,
        durationMonths = durationMonths,
        paymentMethod = paymentMethod,
        transactionRef = cleanTx,
        paymentDateTimeMillis = now,
        proofLocalPath = "",
        proofFileName = "",
        proofMimeType = "",
        proofFileHashSha256 = "",
        fraudResult = fraud,
        bankVerifier = bankVerifier
      )
      if (outcome.activatedSubscription) {
        activeRestaurantPlan = outcome.savedPayment.planName
        notifyPaymentSuccessful(outcome.savedPayment)
      }
      showMessage(outcome.userMessage)
    }
  }

  fun approveSubscriptionPayment(
    payment: SubscriptionPaymentEntity,
    adminNotes: String = "Verified & Approved by Super Admin"
  ) {
    if (!isAuthenticated || !isSuperAdmin) {
      showMessage("Unauthorized: Super Admin authentication required.")
      return
    }
    viewModelScope.launch {
      val outcome = repository.adminApprovePaymentManually(
        payment = payment,
        adminName = currentUserName.ifBlank { "Super Admin" },
        adminNotes = adminNotes,
        bankVerifier = bankVerifier
      )
      if (outcome.activatedSubscription) {
        if (payment.restaurantId == activeRestaurantId) {
          activeRestaurantPlan = payment.planName
        }
        notifyPaymentSuccessful(outcome.savedPayment)
      }
      showMessage(outcome.userMessage)
    }
  }

  fun rejectSubscriptionPayment(
    payment: SubscriptionPaymentEntity,
    reason: String = "Verification failed"
  ) {
    if (!isAuthenticated || !isSuperAdmin) {
      showMessage("Unauthorized: Super Admin authentication required.")
      return
    }
    viewModelScope.launch {
      repository.adminRejectPayment(
        payment = payment,
        adminName = currentUserName.ifBlank { "Super Admin" },
        reason = reason
      )
      showMessage("Payment #${payment.id} marked as ${PaymentStatuses.PAYMENT_REJECTED}: $reason")
    }
  }

  fun requestNewPaymentScreenshot(
    payment: SubscriptionPaymentEntity,
    note: String
  ) {
    if (!isAuthenticated || !isSuperAdmin) {
      showMessage("Unauthorized: Super Admin authentication required.")
      return
    }
    viewModelScope.launch {
      repository.adminRequestNewScreenshot(
        payment = payment,
        adminName = currentUserName.ifBlank { "Super Admin" },
        note = note
      )
      showMessage("Requested new payment screenshot for ${payment.transactionReference}.")
    }
  }

  fun retryBankApiVerification(payment: SubscriptionPaymentEntity) {
    if (!isAuthenticated || !isSuperAdmin) {
      showMessage("Unauthorized: Super Admin authentication required.")
      return
    }
    viewModelScope.launch {
      val outcome = repository.verifyExistingPaymentWithBankApi(
        payment = payment,
        bankVerifier = bankVerifier,
        actorName = "Admin Bank API Re-check (${currentUserName.ifBlank { "Admin" }})"
      )
      if (outcome.activatedSubscription) {
        if (payment.restaurantId == activeRestaurantId) {
          activeRestaurantPlan = outcome.savedPayment.planName
        }
        notifyPaymentSuccessful(outcome.savedPayment)
      }
      showMessage(outcome.userMessage)
    }
  }

  fun processPaymentWebhook(
    rawPayloadJson: String,
    providedSignatureHex: String,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
  ) {
    viewModelScope.launch {
      val (ok, msg) = repository.processSignedPaymentWebhook(
        rawPayloadJson = rawPayloadJson,
        providedSignatureHex = providedSignatureHex,
        bankVerifier = bankVerifier
      )
      if (ok) {
        val parsed = bankVerifier.parseWebhookPayload(rawPayloadJson)
        val p = parsed?.transactionId?.let { repository.getActiveOrPendingPaymentByTransactionRef(it) }
        if (p != null && PaymentStatuses.isApproved(p.status)) {
          if (p.restaurantId == activeRestaurantId) activeRestaurantPlan = p.planName
          notifyPaymentSuccessful(p)
        }
      }
      showMessage(msg)
      onResult(ok, msg)
    }
  }

  fun extendTrial(restaurantId: Long, additionalDays: Int) {
    if (!isAuthenticated || !isSuperAdmin) {
      showMessage("Unauthorized: Super Admin authentication required.")
      return
    }
    if (additionalDays <= 0) {
      showMessage("Trial extension days must be positive.")
      return
    }
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val currentSub = repository.getSubscriptionForRestaurantOnce(restaurantId)
      val baseTime = if (currentSub != null && currentSub.expiryDateMillis > now) {
        currentSub.expiryDateMillis
      } else {
        now
      }
      val extraMillis = additionalDays.toLong() * 24L * 60L * 60L * 1000L
      val newExpiry = baseTime + extraMillis

      val updatedSub = (currentSub ?: RestaurantSubscriptionEntity(
        restaurantId = restaurantId,
        planName = "Free Trial",
        status = "Free Trial",
        startDateMillis = now,
        expiryDateMillis = newExpiry
      )).copy(
        status = "Free Trial",
        expiryDateMillis = newExpiry
      )

      if (currentSub != null) {
        repository.updateSubscription(updatedSub)
      } else {
        repository.insertSubscription(updatedSub)
      }

      val rest = repository.getRestaurantById(restaurantId)
      if (rest != null) {
        repository.updateRestaurant(rest.copy(subscriptionStatus = "Active"))
      }

      showMessage("Promotional trial extended by $additionalDays days!")
    }
  }

  fun setRestaurantSubscriptionStatus(restaurantId: Long, newStatus: String, planName: String) {
    if (!isAuthenticated || !isSuperAdmin) {
      showMessage("Unauthorized: Super Admin authentication required.")
      return
    }
    viewModelScope.launch {
      val currentSub = repository.getSubscriptionForRestaurantOnce(restaurantId)
      if (currentSub != null) {
        repository.updateSubscription(
          currentSub.copy(
            status = newStatus,
            planName = planName
          )
        )
      }
      val rest = repository.getRestaurantById(restaurantId)
      if (rest != null) {
        repository.updateRestaurant(
          rest.copy(
            subscriptionStatus = if (newStatus.startsWith("Active")) "Active" else newStatus,
            subscriptionPlan = planName
          )
        )
      }
      showMessage("Updated subscription to $newStatus ($planName)")
    }
  }

  fun requestPasswordResetOtp(
    emailOrPhone: String,
    onResult: (Boolean, String, String?) -> Unit
  ) {
    val cleanInput = emailOrPhone.trim()
    if (cleanInput.isBlank()) {
      onResult(false, "Please enter your registered email or phone number.", null)
      return
    }
    viewModelScope.launch {
      val user = repository.getUserByEmailOrPhone(cleanInput)
      if (user == null) {
        onResult(false, "No account found for '$cleanInput'.", null)
      } else {
        val code = (100000..999999).random().toString()
        pendingResetTarget = cleanInput
        pendingResetOtp = code
        pendingResetExpiresAt = System.currentTimeMillis() + 10L * 60L * 1000L
        onResult(true, "6-digit verification code sent.", code)
      }
    }
  }

  fun resetPasswordByEmail(
    emailOrPhone: String,
    enteredOtp: String,
    newPassword: String,
    onResult: (Boolean, String) -> Unit
  ) {
    val cleanTarget = emailOrPhone.trim()
    val cleanOtp = enteredOtp.trim()
    if (pendingResetOtp.isBlank() ||
      !cleanTarget.equals(pendingResetTarget, ignoreCase = true) ||
      cleanOtp != pendingResetOtp ||
      System.currentTimeMillis() > pendingResetExpiresAt
    ) {
      onResult(false, "Invalid or expired reset verification code.")
      return
    }
    if (newPassword.length < 8) {
      onResult(false, "Password must be at least 8 characters.")
      return
    }
    viewModelScope.launch {
      val user = repository.getUserByEmailOrPhone(cleanTarget)
      if (user == null) {
        onResult(false, "No account found for '$cleanTarget'.")
      } else {
        repository.updateUser(user.copy(passwordHash = PasswordHasher.hashPassword(newPassword)))
        pendingResetOtp = ""
        pendingResetTarget = ""
        pendingResetExpiresAt = 0L
        onResult(true, "Password updated successfully! You can now sign in.")
      }
    }
  }

  fun updateCurrentUserPassword(newPassword: String) {
    if (newPassword.length < 8) {
      showMessage("Password must be at least 8 characters.")
      return
    }
    viewModelScope.launch {
      val user = repository.getUserByEmail(currentUserEmail)
      if (user != null) {
        repository.updateUser(user.copy(passwordHash = PasswordHasher.hashPassword(newPassword)))
      }
      isPasswordSet = true
      showSetPasswordDialog = false
      showMessage("Account password secured successfully.")
    }
  }

  fun updateProfile(name: String, email: String, phone: String, role: String) {
    viewModelScope.launch {
      val oldEmail = currentUserEmail
      currentUserName = name.trim().ifBlank { currentUserName }
      currentUserEmail = email.trim().ifBlank { currentUserEmail }
      currentUserPhone = phone.trim().ifBlank { currentUserPhone }
      currentUserRole = role.trim().ifBlank { currentUserRole }
      val user = repository.getUserByEmail(oldEmail)
      if (user != null) {
        repository.updateUser(
          user.copy(
            fullName = currentUserName,
            email = currentUserEmail,
            phone = currentUserPhone
          )
        )
      }
      showMessage("Profile updated successfully.")
    }
  }

  fun updateSettings(
    businessName: String,
    currency: String,
    taxInput: String,
    pushEnabled: Boolean,
    phone: String = activeRestaurantPhone,
    address: String = activeRestaurantAddress,
    city: String = activeRestaurantCity,
    latitude: Double = activeRestaurantLatitude,
    longitude: Double = activeRestaurantLongitude,
    googleMapsUrl: String = activeRestaurantMapsUrl
  ) {
    viewModelScope.launch {
      val cleanName = businessName.trim().ifBlank { activeRestaurantName }
      val cleanCurr = currency.trim().ifBlank { currencyLabel }
      val cleanPhone = phone.trim().ifBlank { activeRestaurantPhone }
      val cleanAddress = address.trim().ifBlank { activeRestaurantAddress }
      val cleanCity = city.trim().ifBlank { activeRestaurantCity }
      val parsedTax = taxInput.replace("%", "").replace("VAT", "", ignoreCase = true).trim().toDoubleOrNull() ?: taxRatePercent
      val parsedCoords = GoogleMapsLocationHelper.parseCoordinatesFromGoogleMapsUrl(googleMapsUrl)
      val finalLat = if (GoogleMapsLocationHelper.hasValidCoordinates(latitude, longitude)) {
        latitude
      } else {
        parsedCoords?.first ?: activeRestaurantLatitude
      }
      val finalLng = if (GoogleMapsLocationHelper.hasValidCoordinates(latitude, longitude)) {
        longitude
      } else {
        parsedCoords?.second ?: activeRestaurantLongitude
      }
      val finalMapsUrl = GoogleMapsLocationHelper.buildGoogleMapsUrl(
        latitude = finalLat,
        longitude = finalLng,
        query = listOf(cleanAddress, cleanCity).filter { it.isNotBlank() }.joinToString(", "),
        customUrl = googleMapsUrl
      )

      activeRestaurantName = cleanName
      activeRestaurantPhone = cleanPhone
      activeRestaurantAddress = cleanAddress
      activeRestaurantCity = cleanCity
      activeRestaurantLatitude = finalLat
      activeRestaurantLongitude = finalLng
      activeRestaurantMapsUrl = finalMapsUrl
      currencyLabel = cleanCurr
      currencySymbol = when {
        cleanCurr.contains("USD", ignoreCase = true) || cleanCurr.contains("$") -> "$"
        cleanCurr.contains("EUR", ignoreCase = true) -> "€"
        cleanCurr.contains("INR", ignoreCase = true) -> "₹"
        else -> "Rs."
      }
      taxRatePercent = parsedTax.coerceIn(0.0, 50.0)
      notificationsEnabled = pushEnabled
      val rest = repository.getRestaurantById(activeRestaurantId)
      if (rest != null) {
        val updatedRest = rest.copy(
          restaurantName = cleanName,
          currency = cleanCurr,
          phone = cleanPhone,
          address = cleanAddress,
          city = cleanCity,
          latitude = finalLat,
          longitude = finalLng,
          googleMapsUrl = finalMapsUrl
        )
        repository.updateRestaurant(updatedRest)
        if (customerRestaurant?.id == activeRestaurantId) {
          customerRestaurant = updatedRest
        }
      }
      val currentQrSettings = repository.getOrCreateQrSettings(activeRestaurantId)
      repository.saveQrSettings(currentQrSettings.copy(taxRatePercent = taxRatePercent))
      showMessage("Settings, location & custom number saved.")
    }
  }

  fun switchRestaurant(restaurant: RestaurantTenantEntity) {
    applyRestaurantToSession(restaurant)
    showMessage("Switched workspace to ${restaurant.restaurantName}")
  }

  private fun applyRestaurantToSession(restaurant: RestaurantTenantEntity) {
    activeRestaurantId = restaurant.id
    activeRestaurantName = restaurant.restaurantName
    activeRestaurantCity = restaurant.city
    activeRestaurantPhone = restaurant.phone
    activeRestaurantAddress = restaurant.address
    activeRestaurantLatitude = restaurant.latitude
    activeRestaurantLongitude = restaurant.longitude
    activeRestaurantMapsUrl = GoogleMapsLocationHelper.buildGoogleMapsUrl(
      latitude = restaurant.latitude,
      longitude = restaurant.longitude,
      query = listOf(restaurant.address, restaurant.city).filter { it.isNotBlank() }.joinToString(", "),
      customUrl = restaurant.googleMapsUrl
    )
    activeRestaurantPlan = restaurant.subscriptionPlan
    currencyLabel = restaurant.currency
    currencySymbol = if (restaurant.currency.contains("USD", ignoreCase = true)) "$" else "Rs."
  }

  fun toggleRestaurantStatus(restaurant: RestaurantTenantEntity) {
    if (!isAuthenticated || !isSuperAdmin) {
      showMessage("Unauthorized: Super Admin authentication required.")
      return
    }
    viewModelScope.launch {
      val nextStatus = if (restaurant.subscriptionStatus == "Active") "Suspended" else "Active"
      repository.updateRestaurant(restaurant.copy(subscriptionStatus = nextStatus))
      showMessage("${restaurant.restaurantName} marked as $nextStatus")
    }
  }

  fun logout() {
    isAuthenticated = false
    isSuperAdmin = false
    pendingAuthRedirect = null
    currentUserId = 0L
    currentScreen = ElvoraScreen.Dashboard
    saasAuthScreen = SaasAuthScreen.Landing
    showMessage("Signed out of ELVORA.")
  }

  // Quick Action & Finance Submissions
  fun addIncome(title: String, amount: Double, paymentMethod: String, notes: String) {
    if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
      showMessage("Income amount must be greater than zero.")
      return
    }
    viewModelScope.launch {
      val fullTitle = if (notes.isNotBlank()) "$title ($notes)" else title
      repository.insertTransaction(
        TransactionEntity(type = "Income", title = fullTitle, amount = amount, paymentMethod = paymentMethod)
      )
      showMessage("Income of $currencySymbol ${String.format("%,.0f", amount)} recorded.")
    }
  }

  fun addExpense(category: String, amount: Double, paymentMethod: String, description: String) {
    if (amount <= 0.0 || amount.isNaN() || amount.isInfinite()) {
      showMessage("Expense amount must be greater than zero.")
      return
    }
    viewModelScope.launch {
      val desc = if (description.isNotBlank()) "$category: $description" else category
      repository.insertTransaction(
        TransactionEntity(type = "Expense", title = desc, amount = amount, paymentMethod = paymentMethod)
      )
      showMessage("Expense of $currencySymbol ${String.format("%,.0f", amount)} recorded.")
    }
  }

  fun addPurchase(supplier: String, itemName: String, qty: Int, unitPrice: Double, unit: String = "Pieces") {
    if (qty <= 0 || unitPrice < 0.0 || unitPrice.isNaN()) {
      showMessage("Purchase quantity must be positive and price cannot be negative.")
      return
    }
    viewModelScope.launch {
      val total = qty * unitPrice
      repository.insertTransaction(
        TransactionEntity(type = "Purchase", title = "Purchase from $supplier ($itemName x$qty)", amount = total, paymentMethod = "Cash")
      )
      val existing = repository.allInventory.first().find { it.itemName.equals(itemName.trim(), ignoreCase = true) }
      if (existing != null) {
        repository.updateInventory(existing.copy(currentStock = existing.currentStock + qty, unitPrice = unitPrice, supplierName = supplier))
      } else {
        repository.insertInventory(
          InventoryItemEntity(
            itemName = itemName.trim(),
            category = "General",
            currentStock = qty,
            minStock = 5,
            unit = unit,
            unitPrice = unitPrice,
            supplierName = supplier
          )
        )
      }
      showMessage("Purchase recorded & stock updated for $itemName.")
    }
  }

  fun reorderStockItem(item: InventoryItemEntity, reorderQty: Int) {
    if (reorderQty <= 0) {
      showMessage("Reorder quantity must be positive.")
      return
    }
    viewModelScope.launch {
      val updated = item.copy(currentStock = item.currentStock + reorderQty)
      repository.updateInventory(updated)
      repository.insertTransaction(
        TransactionEntity(
          type = "Purchase",
          title = "Reorder: ${item.itemName} ($reorderQty ${item.unit})",
          amount = (item.unitPrice * reorderQty).coerceAtLeast(0.0),
          paymentMethod = "Cash"
        )
      )
      showMessage("Reordered $reorderQty ${item.unit} of ${item.itemName}.")
    }
  }

  fun adjustInventoryStock(item: InventoryItemEntity, delta: Int) {
    viewModelScope.launch {
      val newStock = (item.currentStock + delta).coerceAtLeast(0)
      repository.updateInventory(item.copy(currentStock = newStock))
      showMessage("${item.itemName} stock updated to $newStock ${item.unit}.")
    }
  }

  fun submitShiftClosing(
    openingCash: Double,
    cashSales: Double,
    digitalSales: Double,
    expenses: Double,
    actualCash: Double,
    staffName: String
  ) {
    viewModelScope.launch {
      val expectedCash = openingCash + cashSales - expenses
      val cashDifference = actualCash - expectedCash
      repository.insertShiftClosing(
        ShiftClosingEntity(
          openingCash = openingCash,
          cashSales = cashSales,
          digitalSales = digitalSales,
          expenses = expenses,
          expectedCash = expectedCash,
          actualCash = actualCash,
          cashDifference = cashDifference,
          staffName = staffName,
          status = "Submitted"
        )
      )
      showMessage("Shift closing report submitted.")
    }
  }

  fun approveShiftClosing(shift: ShiftClosingEntity) {
    viewModelScope.launch {
      repository.insertShiftClosing(shift.copy(status = "Approved"))
      showMessage("Shift report by ${shift.staffName} approved.")
    }
  }

  fun updateOrderStatusWithRecipeDeduction(order: OrderEntity, newStatus: String) {
    viewModelScope.launch {
      if (newStatus == "Completed" && order.status != "Completed") {
        val currentRecipes = repository.allRecipes.first()
        val currentInv = repository.allInventory.first().toMutableList()
        currentRecipes.forEach { recipe ->
          if (order.itemsSummary.contains(recipe.menuName, ignoreCase = true)) {
            val invIndex = currentInv.indexOfFirst { it.itemName.equals(recipe.ingredientName, ignoreCase = true) }
            if (invIndex >= 0) {
              val invItem = currentInv[invIndex]
              val newStock = (invItem.currentStock - recipe.quantity).toInt().coerceAtLeast(0)
              val updatedInv = invItem.copy(currentStock = newStock)
              currentInv[invIndex] = updatedInv
              repository.updateInventory(updatedInv)
            }
          }
        }
        val currentTables = repository.getTablesForRestaurant(activeRestaurantId).first()
        val linkedTable = currentTables.find {
          order.tableName.contains(it.tableName, ignoreCase = true) ||
            (it.tableNumber.isNotBlank() && order.tableName.contains(it.tableNumber, ignoreCase = true))
        }
        if (linkedTable != null && linkedTable.status == "Occupied") {
          repository.updateTable(linkedTable.copy(status = "Available"))
        }
      }
      repository.updateOrder(order.copy(status = newStatus))
      repository.syncCustomerOrderFromPosOrder(order.id, newStatus)
      showMessage("Order ${order.orderNumber} marked as $newStatus.")
    }
  }

  fun recordWaste(
    itemName: String,
    quantity: Double,
    unit: String,
    reason: String,
    cost: Double,
    staffName: String
  ) {
    viewModelScope.launch {
      repository.insertWasteRecord(
        WasteRecordEntity(
          itemName = itemName,
          quantity = quantity,
          unit = unit,
          reason = reason,
          cost = cost,
          staffName = staffName
        )
      )
      val invItem = repository.allInventory.first().find { it.itemName.equals(itemName, ignoreCase = true) }
      if (invItem != null) {
        val newStock = (invItem.currentStock - quantity).toInt().coerceAtLeast(0)
        repository.updateInventory(invItem.copy(currentStock = newStock))
      }
      showMessage("Waste logged for $itemName.")
    }
  }

  fun updateOrderPrepStatus(order: OrderEntity, newStatus: String) {
    updateOrderStatusWithRecipeDeduction(order, newStatus)
  }

  fun addTable(tableNumber: String, tableName: String, capacity: Int, area: String = "Main Hall") {
    viewModelScope.launch {
      val id = repository.insertTable(
        TableEntity(
          restaurantId = activeRestaurantId,
          tableNumber = tableNumber,
          tableName = tableName,
          capacity = capacity,
          area = area
        )
      )
      // Automatically prepare table QR record if desired or keep table ready for QR generation
      showMessage("Table $tableNumber added.")
    }
  }

  fun updateTable(table: TableEntity) {
    viewModelScope.launch {
      repository.updateTable(table)
      showMessage("Table ${table.tableNumber.ifBlank { table.tableName }} updated.")
    }
  }

  fun updateTableStatus(table: TableEntity, newStatus: String) {
    viewModelScope.launch { repository.updateTable(table.copy(status = newStatus)) }
  }

  fun deleteTable(table: TableEntity) {
    viewModelScope.launch {
      repository.deleteTable(table)
      showMessage("Table removed.")
    }
  }

  fun addMenuItem(item: MenuItemEntity) {
    viewModelScope.launch {
      repository.insertMenuItem(item.copy(restaurantId = activeRestaurantId))
      showMessage("${item.name} added to menu.")
    }
  }

  fun updateMenuItem(item: MenuItemEntity) {
    viewModelScope.launch {
      repository.updateMenuItem(item.copy(restaurantId = activeRestaurantId))
      showMessage("${item.name} updated.")
    }
  }

  fun deleteMenuItem(item: MenuItemEntity) {
    viewModelScope.launch {
      repository.deleteMenuItem(item)
      showMessage("${item.name} removed from menu.")
    }
  }

  fun createOrder(order: OrderEntity) {
    viewModelScope.launch {
      val cleanDiscount = order.discount.coerceAtLeast(0.0)
      val cleanTax = order.tax.coerceAtLeast(0.0)
      val cleanTotal = order.totalAmount.coerceAtLeast(0.0)
      val scopedOrder = order.copy(
        restaurantId = activeRestaurantId,
        discount = cleanDiscount,
        tax = cleanTax,
        totalAmount = cleanTotal
      )
      repository.insertOrder(scopedOrder)
      repository.insertTransaction(
        TransactionEntity(
          type = "Sale",
          title = "Order #${scopedOrder.orderNumber} Payment",
          amount = scopedOrder.totalAmount,
          paymentMethod = scopedOrder.paymentMethod
        )
      )
      if (scopedOrder.orderType == "Dine-in") {
        val currentTables = repository.getTablesForRestaurant(activeRestaurantId).first()
        val linkedTable = currentTables.find {
          scopedOrder.tableName.contains(it.tableName, ignoreCase = true) ||
            (it.tableNumber.isNotBlank() && scopedOrder.tableName.contains(it.tableNumber, ignoreCase = true))
        }
        if (linkedTable != null) {
          repository.updateTable(linkedTable.copy(status = "Occupied"))
        }
      }
      showMessage("Order ${scopedOrder.orderNumber} placed!")
    }
  }

  fun deleteOrder(order: OrderEntity) {
    viewModelScope.launch {
      repository.deleteOrder(order)
      showMessage("Order ${order.orderNumber} deleted.")
    }
  }

  fun addInventoryItem(item: InventoryItemEntity) {
    viewModelScope.launch {
      repository.insertInventory(item)
      showMessage("${item.itemName} added to inventory.")
    }
  }

  fun updateInventoryItem(item: InventoryItemEntity) {
    viewModelScope.launch {
      repository.updateInventory(item)
      showMessage("${item.itemName} updated.")
    }
  }

  fun deleteInventoryItem(item: InventoryItemEntity) {
    viewModelScope.launch {
      repository.deleteInventory(item)
      showMessage("${item.itemName} removed.")
    }
  }

  fun addRecipe(recipe: RecipeItemEntity) {
    viewModelScope.launch {
      repository.insertRecipe(recipe)
      showMessage("Recipe linked for ${recipe.menuName}.")
    }
  }

  fun deleteRecipe(recipe: RecipeItemEntity) {
    viewModelScope.launch { repository.deleteRecipe(recipe) }
  }

  fun addCustomer(customer: CustomerEntity) {
    viewModelScope.launch {
      repository.insertCustomer(customer)
      showMessage("Customer ${customer.name} saved.")
    }
  }

  fun updateCustomer(customer: CustomerEntity) {
    viewModelScope.launch {
      repository.updateCustomer(customer)
      showMessage("Customer ${customer.name} updated.")
    }
  }

  fun deleteCustomer(customer: CustomerEntity) {
    viewModelScope.launch {
      repository.deleteCustomer(customer)
      showMessage("Customer removed.")
    }
  }

  fun addStaff(staff: StaffEntity) {
    viewModelScope.launch {
      repository.insertStaff(staff)
      showMessage("${staff.name} added to staff.")
    }
  }

  fun updateStaff(staff: StaffEntity) {
    viewModelScope.launch {
      repository.updateStaff(staff)
      showMessage("${staff.name} updated.")
    }
  }

  fun deleteStaff(staff: StaffEntity) {
    viewModelScope.launch {
      repository.deleteStaff(staff)
      showMessage("Staff member removed.")
    }
  }

  fun enterDemoWorkspace() {
    isAuthenticated = true
    currentUserName = "ELVORA Demo Manager"
    currentUserEmail = "demo@elvora.com"
    currentUserPhone = "9800000000"
    currentUserRole = "Owner / Demo Workspace"
    isSuperAdmin = false
    currentScreen = ElvoraScreen.Dashboard
    saasAuthScreen = SaasAuthScreen.MainApp
    viewModelScope.launch {
      val activeRest = repository.getRestaurantById(activeRestaurantId)
        ?: repository.getFirstRestaurant()
      if (activeRest != null) {
        applyRestaurantToSession(activeRest)
      }
    }
    loadMissingDemoData(showToast = false)
    showMessage("Loaded ELVORA Live Demo Workspace!")
  }

  fun loadMissingDemoData(showToast: Boolean = true) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val existingTables = repository.getTablesForRestaurant(activeRestaurantId).first()
        .map { it.tableNumber.ifBlank { it.tableName } }.toSet()
      DemoDataProvider.demoTables(activeRestaurantId).forEach { t ->
        if (t.tableNumber !in existingTables && t.tableName !in existingTables) {
          repository.insertTable(t)
        }
      }

      val existingMenus = repository.getMenuItemsForRestaurantOnce(activeRestaurantId)
        .map { it.name.lowercase() }.toSet()
      DemoDataProvider.demoMenuItems()
        .filter { it.restaurantId == activeRestaurantId }
        .forEach { m ->
          if (m.name.lowercase() !in existingMenus) {
            repository.insertMenuItem(m)
          }
        }

      repository.generateQrForAllTables(activeRestaurantId)
      repository.generateSpecialQr(activeRestaurantId, "TAKEAWAY")
      repository.generateSpecialQr(activeRestaurantId, "COUNTER")

      val existingInv = repository.allInventory.first().map { it.itemName.lowercase() }.toSet()
      DemoDataProvider.demoInventory().forEach { inv ->
        if (inv.itemName.lowercase() !in existingInv) {
          repository.insertInventory(inv)
        }
      }

      val existingRecipes = repository.allRecipes.first().map { "${it.menuName}|${it.ingredientName}".lowercase() }.toSet()
      DemoDataProvider.demoRecipes().forEach { r ->
        if ("${r.menuName}|${r.ingredientName}".lowercase() !in existingRecipes) {
          repository.insertRecipe(r)
        }
      }

      val existingOrders = repository.getOrdersForRestaurant(activeRestaurantId).first().map { it.orderNumber }.toSet()
      DemoDataProvider.demoOrders(now).forEach { o ->
        if (o.orderNumber !in existingOrders && activeRestaurantId == 1L) {
          repository.insertOrder(o)
        }
      }

      val existingTx = repository.allTransactions.first().map { it.title }.toSet()
      DemoDataProvider.demoTransactions(now).forEach { tx ->
        if (tx.title !in existingTx) {
          repository.insertTransaction(tx)
        }
      }

      if (repository.allShiftClosings.first().isEmpty()) {
        DemoDataProvider.demoShiftClosings(now).forEach { repository.insertShiftClosing(it) }
      }
      if (repository.allWasteRecords.first().isEmpty()) {
        DemoDataProvider.demoWasteRecords(now).forEach { repository.insertWasteRecord(it) }
      }

      val existingCustomers = repository.allCustomers.first().map { it.name.lowercase() }.toSet()
      DemoDataProvider.demoCustomers().forEach { c ->
        if (c.name.lowercase() !in existingCustomers) {
          repository.insertCustomer(c)
        }
      }

      val existingStaff = repository.allStaff.first().map { it.name.lowercase() }.toSet()
      DemoDataProvider.demoStaff().forEach { s ->
        if (s.name.lowercase() !in existingStaff) {
          repository.insertStaff(s)
        }
      }

      if (showToast) {
        showMessage("Demo dishes, QR codes, orders & records loaded!")
      }
    }
  }
}
