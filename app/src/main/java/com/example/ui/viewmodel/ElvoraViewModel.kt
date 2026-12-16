package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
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
import com.example.cloud.*
import com.example.data.*
import com.example.location.GoogleMapsLocationHelper
import com.example.payment.*
import com.example.qr.QrDesignStyle
import com.example.qr.QrUrlValidator
import com.example.ui.theme.AlvorazThemeManager
import com.example.ui.theme.ThemeModeOption
import com.example.util.PasswordHasher
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.SecureRandom
import java.util.UUID

@Immutable
data class NotificationAlertsSummary(
  val lowStockItems: List<InventoryItemEntity> = emptyList(),
  val delayedOrders: List<OrderEntity> = emptyList(),
  val pendingShifts: List<ShiftClosingEntity> = emptyList(),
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
  object LoyaltyRewards : ElvoraScreen()
  object NepaliVideoTour : ElvoraScreen()
  object Profile : ElvoraScreen()
  object Subscription : ElvoraScreen()
  object QrMenuHub : ElvoraScreen()
  object CustomerMenuPreview : ElvoraScreen()
  object MultiDeviceShare : ElvoraScreen()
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

  private val db = ElvoraDatabase.getDatabase(application)
  private val repository = ElvoraRepository(db.elvoraDao(), db.saasDao(), db.subscriptionDao(), db)
  private val bankVerifier = MachhapuchchhreBankVerifier()
  private val cloudSyncRepository = ElvoraCloudSyncRepository(application)
  private val qrSecureRandom = SecureRandom()

  private val _firebaseGoogleUser = MutableStateFlow<FirebaseUser?>(FirebaseGoogleAuthHelper.currentUser(application))
  val firebaseGoogleUser: StateFlow<FirebaseUser?> = _firebaseGoogleUser.asStateFlow()

  private val _cloudSyncState = MutableStateFlow<CloudSyncUiState>(
    if (FirebaseGoogleAuthHelper.currentUser(application) != null) CloudSyncUiState.Idle else CloudSyncUiState.NotSignedIn
  )
  val cloudSyncState: StateFlow<CloudSyncUiState> = _cloudSyncState.asStateFlow()

  private val _cloudOrdersError = MutableStateFlow<String?>(null)
  val cloudOrdersError: StateFlow<String?> = _cloudOrdersError.asStateFlow()

  var qrPublicBaseUrl by mutableStateOf(loadValidatedQrBaseUrl())
    private set
  var activeRestaurantToken by mutableStateOf("elvora-1")
    private set
  var lastCloudSyncMillis by mutableStateOf(uiPrefs.getLong("last_cloud_sync_millis", 0L))
    private set
  var selectedQrTableNumberFilter by mutableStateOf<String?>(null)
  var lastPreviewSubmittedOrderNumber by mutableStateOf<String?>(null)
    private set
  var lastPreviewSubmittedCloudId by mutableStateOf<String?>(null)
    private set

  var cloudWorkspaceRole by mutableStateOf("Owner")
    private set
  var accessibleCloudWorkspaces by mutableStateOf<List<CloudRestaurantWorkspace>>(emptyList())
    private set
  var isMultiDeviceSyncing by mutableStateOf(false)
    private set
  var lastMultiDeviceSyncSummary by mutableStateOf<CloudMultiDeviceSyncSummary?>(null)
    private set
  private var workspaceRealtimeJob: kotlinx.coroutines.Job? = null
  private val cloudIngestingLock = java.util.concurrent.atomic.AtomicBoolean(false)

  fun getShareablePortalUrl(): String =
    QrUrlValidator.buildPlatformPortalUrl(qrPublicBaseUrl, activeRestaurantToken)
      .getOrElse { "${QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL}/manage.html" }

  fun dismissActiveNotification() {
    _activeOrderNotification.value = null
  }

  private val announcedNewKeys = mutableSetOf<String>()
  private val announcedCompletedKeys = mutableSetOf<String>()

  private var posWatcherInitialized = false
  private val knownPosOrderStatuses = mutableMapOf<Long, String>()
  private var cloudOrdersWatcherInitialized = false
  private val knownCloudOrderIds = mutableSetOf<String>()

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

  var showLaunchSplash by mutableStateOf(true)
    private set

  fun dismissLaunchSplash() {
    showLaunchSplash = false
  }

  var saasAuthScreen by mutableStateOf<SaasAuthScreen>(SaasAuthScreen.Landing)
    private set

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
    if (gatedFeature != null && gatedFeature.requiredTier == ElvoraPlanTier.ADVANCED) {
      showMessage("Coming Soon – Advanced Features: ${gatedFeature.title} is locked and will be available in the upcoming ELVORA Advanced Subscription.")
      currentScreen = ElvoraScreen.Subscription
      return
    }
    if (gatedFeature != null && !isFeatureUnlocked(gatedFeature)) {
      showMessage("${gatedFeature.title} requires an active verified Standard or Free Trial subscription.")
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
  var selectedQrDesignStyle by mutableStateOf(QrDesignStyle.ROYAL_GOLD)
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
  fun getRememberedLoginPassword(): String = if (isRememberMeEnabled()) (uiPrefs.getString("remembered_password", "") ?: "") else ""

  fun isRememberMeEnabled(): Boolean = uiPrefs.getBoolean("remember_me", false)

  fun saveRememberedLoginEmail(emailOrPhone: String, remember: Boolean) {
    uiPrefs.edit()
      .putBoolean("remember_me", remember)
      .putString("remembered_email", if (remember) emailOrPhone.trim() else "")
      .apply()
  }

  fun saveRememberedLoginCredentials(emailOrPhone: String, password: String, remember: Boolean) {
    uiPrefs.edit()
      .putBoolean("remember_me", remember)
      .putString("remembered_email", if (remember) emailOrPhone.trim() else "")
      .putString("remembered_password", if (remember) password else "")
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
    // Real-time POS / Kitchen Display Orders watcher
    viewModelScope.launch {
      repository.allOrders
        .catch { /* Keep launch scope resilient on transient DB errors */ }
        .collect { list ->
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
            if (prevStatus == null) {
              knownPosOrderStatuses[order.id] = order.status
              val isFreshOrder = order.timestamp >= (viewModelStartTime - 5000L)
              if (isFreshOrder && announcedNewKeys.add("POS_${order.id}")) {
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
              if (announcedCompletedKeys.add("POS_${order.id}")) {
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

    // Real-time Firestore QR Customer Orders watcher
    viewModelScope.launch {
      cloudCustomerOrders
        .collect { cloudOrders ->
          runCatching {
            if (!cloudOrdersWatcherInitialized) {
              cloudOrdersWatcherInitialized = true
              cloudOrders.forEach { knownCloudOrderIds.add(it.id) }
              return@collect
            }
            for (order in cloudOrders) {
              if (knownCloudOrderIds.add(order.id) &&
                order.status.equals("Pending", ignoreCase = true) &&
                announcedNewKeys.add("CLOUD_${order.id}")
              ) {
                val parsed = if (order.itemsLines.isNotEmpty()) {
                  OrderNotificationFormatter.parseItemsSummary(order.itemsLines.joinToString(", "))
                } else {
                  OrderNotificationFormatter.parseItemsSummary(order.itemsSummary)
                }
                dispatchNewOrderAnnouncement(
                  orderNumber = order.orderNumber.ifBlank { "QR" },
                  tableNumber = order.tableName.ifBlank { order.tableNumber.ifBlank { "QR Menu" } },
                  orderType = order.orderType,
                  items = parsed
                )
              }
            }
            if (knownCloudOrderIds.size > 500) {
              val keep = knownCloudOrderIds.toList().takeLast(250)
              knownCloudOrderIds.clear()
              knownCloudOrderIds.addAll(keep)
            }
            trimTrackingCachesIfNeeded()
          }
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

    val statusLabel = when {
      !settings.soundSystemEnabled || !settings.newOrderSoundEnabled -> "Muted (Disabled)"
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

    val statusLabel = when {
      !settings.soundSystemEnabled || !settings.completedOrderSoundEnabled -> "Muted (Disabled)"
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

  val qrCodes: StateFlow<List<QrCodeEntity>> =
    snapshotFlow { activeRestaurantId }
      .flatMapLatest { restId -> repository.getQrCodesForRestaurant(restId) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val qrOrderLinks: StateFlow<List<QrOrderLinkEntity>> =
    repository.allQrOrderLinks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val cloudCustomerOrders: StateFlow<List<CloudCustomerOrder>> =
    _firebaseGoogleUser
      .flatMapLatest { user ->
        if (user == null || user.uid.isBlank()) {
          _cloudOrdersError.value = null
          flowOf(emptyList())
        } else {
          cloudSyncRepository.observeCustomerOrdersForUser(user.uid).map { res ->
            res.fold(
              onSuccess = { list ->
                _cloudOrdersError.value = null
                list
              },
              onFailure = { err ->
                _cloudOrdersError.value = err.message ?: "Could not load live QR orders."
                emptyList()
              }
            )
          }
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

  val authorizedMembers: StateFlow<List<CloudAuthorizedMember>> =
    combine(_firebaseGoogleUser, snapshotFlow { activeRestaurantToken }) { user, token ->
      user to token
    }
      .flatMapLatest { (user, token) ->
        if (user == null || user.uid.isBlank() || token.isBlank()) {
          flowOf(emptyList())
        } else {
          cloudSyncRepository.observeAuthorizedMembers(token, user.uid)
        }
      }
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

  val notificationSummary: StateFlow<NotificationAlertsSummary> =
    combine(
      inventory,
      orders,
      shiftClosings,
      snapshotFlow { notificationsEnabled }
    ) { invList, orderList, shiftList, enabled ->
      val now = System.currentTimeMillis()
      val lowStock = invList.filter { it.currentStock <= it.minStock }
      val delayed = orderList.filter {
        (it.status == "Active" || it.status == "KOT") &&
          ((now - it.timestamp) / 60000L) > 12L
      }
      val pending = shiftList.filter { it.status == "Submitted" }
      val delayedIds = delayed.map { it.id }.toSet()
      val activePos = orderList.filter { ord ->
        (ord.status == "Active" || ord.status == "KOT" || ord.status == "Ready") &&
          ord.id !in delayedIds
      }
      val total = if (enabled) lowStock.size + delayed.size + pending.size + activePos.size else 0
      NotificationAlertsSummary(
        lowStockItems = lowStock,
        delayedOrders = delayed,
        pendingShifts = pending,
        activePosOrders = activePos,
        totalCount = total
      )
    }
      .flowOn(Dispatchers.Default)
      .distinctUntilChanged()
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), NotificationAlertsSummary())

  init {
    val savedThemeName = uiPrefs.getString("theme_mode", ThemeModeOption.LIGHT.name)
    val savedMode = runCatching { ThemeModeOption.valueOf(savedThemeName ?: "LIGHT") }
      .getOrDefault(ThemeModeOption.LIGHT)
    AlvorazThemeManager.changeThemeMode(savedMode)
    isDarkMode = savedMode == ThemeModeOption.DARK

    soundEngine.updateSettings(_soundSettings.value)
    startRealTimeOrderSoundWatchers()
    val initialRestId = activeRestaurantId
    viewModelScope.launch {
      try {
        val rest = withContext(Dispatchers.IO) {
          repository.getRestaurantById(initialRestId)
        }
        rest?.let { applyRestaurantToSession(it) }
        ensureDefaultQrCodesForActiveRestaurantInternal()
      } catch (_: Exception) {
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    soundEngine.shutdown()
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

  fun attemptSilentGoogleSignIn(context: Context) {
    if (_firebaseGoogleUser.value != null) {
      if (workspaceRealtimeJob == null) {
        attachWorkspaceRealtimeListeners()
      }
      return
    }
    viewModelScope.launch {
      val result = FirebaseGoogleAuthHelper.trySilentGoogleSignIn(context)
      result.getOrNull()?.let { user ->
        _firebaseGoogleUser.value = user
        _cloudSyncState.value = CloudSyncUiState.Idle
        cloudOrdersWatcherInitialized = false
        knownCloudOrderIds.clear()
        attachWorkspaceRealtimeListeners()
      }
    }
  }

  fun signInWithFirebaseGoogle(
    context: Context,
    navigateToDashboardOnSuccess: Boolean = true,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
  ) {
    viewModelScope.launch {
      val result = FirebaseGoogleAuthHelper.signInInteractiveWithGoogle(context)
      result.fold(
        onSuccess = { firebaseUser ->
          val googleEmail = firebaseUser.email?.trim()?.takeIf { it.isNotBlank() }
            ?: "${firebaseUser.uid}@google.elvora"
          val displayName = firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: googleEmail.substringBefore("@")
          var user = repository.getUserByEmail(googleEmail)
          if (user == null) {
            repository.insertUser(
              TenantUserEntity(
                fullName = displayName,
                email = googleEmail,
                phone = firebaseUser.phoneNumber ?: "+9779800000000",
                country = "Nepal",
                passwordHash = PasswordHasher.hashPassword(UUID.randomUUID().toString()),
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
            currentUserRole = if (user.isSuperAdmin) "Owner / Super Admin" else "Restaurant Owner"
            isPasswordSet = true
            val userRest = repository.getRestaurantForOwner(user.id) ?: repository.getFirstRestaurant()
            if (userRest != null) {
              applyRestaurantToSession(userRest)
            }
            if (navigateToDashboardOnSuccess) {
              currentScreen = ElvoraScreen.Dashboard
              saasAuthScreen = SaasAuthScreen.MainApp
            }
          }
          _firebaseGoogleUser.value = firebaseUser
          _cloudSyncState.value = CloudSyncUiState.Idle
          cloudOrdersWatcherInitialized = false
          knownCloudOrderIds.clear()
          ensureDefaultQrCodesForActiveRestaurantInternal()
          syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
          attachWorkspaceRealtimeListeners()
          syncFullWorkspaceToCloudInternal(silent = true)
          onResult(true, "Connected Google account ($googleEmail)!")
        },
        onFailure = { err ->
          val msg = if (err is androidx.credentials.exceptions.GetCredentialCancellationException) {
            "Google Sign-In was cancelled. Please select a Google account to sync cloud menus and QR orders."
          } else {
            err.message ?: "Google Sign-In failed. Please try again."
          }
          onResult(false, msg)
        }
      )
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

  fun registerWithPhoneAndPassword(
    phone: String,
    password: String,
    confirmPassword: String,
    fullName: String = "",
    onResult: (Boolean, String) -> Unit
  ) {
    val cleanPhone = phone.trim()
    val phoneDigits = cleanPhone.filter { it.isDigit() }
    if (phoneDigits.length !in 7..15) {
      onResult(false, "Please enter a valid phone number (7–15 digits).")
      return
    }
    if (password.length < 6) {
      onResult(false, "Password must be at least 6 characters.")
      return
    }
    if (password != confirmPassword) {
      onResult(false, "Passwords do not match.")
      return
    }

    viewModelScope.launch {
      val existingPhone = repository.getUserByPhone(cleanPhone)
      if (existingPhone != null) {
        onResult(false, "An account with this phone number already exists. Please sign in.")
        return@launch
      }

      val displayName = fullName.trim().ifBlank { "Owner ${phoneDigits.takeLast(4)}" }
      val syntheticEmail = "phone_${phoneDigits}@elvora.local"
      val hashedPassword = PasswordHasher.hashPassword(password)
      val newUserId = repository.insertUser(
        TenantUserEntity(
          fullName = displayName,
          email = syntheticEmail,
          phone = cleanPhone,
          country = "Nepal",
          passwordHash = hashedPassword,
          isVerified = true,
          isSuperAdmin = false
        )
      )

      val restName = if (fullName.isNotBlank()) "${displayName}'s Cafe" else "ELVORA Cafe"
      val token = "elvora-${phoneDigits.takeLast(4)}-${(100..999).random()}"
      val newRest = RestaurantTenantEntity(
        ownerId = newUserId,
        restaurantName = restName,
        restaurantType = "Cafe",
        phone = cleanPhone,
        email = syntheticEmail,
        city = "Kathmandu",
        address = "Main Street",
        currency = "NPR (Rs.)",
        subscriptionPlan = SubscriptionPlanCatalog.PLAN_FREE_TRIAL,
        subscriptionStatus = "Active",
        restaurantToken = token,
        coverImageUrl = "res:img_restaurant_cover"
      )
      val newRestId = repository.insertRestaurant(newRest)
      val now = System.currentTimeMillis()
      val fifteenDays = 15L * 24L * 60L * 60L * 1000L
      repository.insertSubscription(
        RestaurantSubscriptionEntity(
          restaurantId = newRestId,
          planName = SubscriptionPlanCatalog.PLAN_FREE_TRIAL,
          status = "Free Trial",
          startDateMillis = now,
          expiryDateMillis = now + fifteenDays,
          billingDurationMonths = 0,
          priceNpr = 0.0,
          autoRenew = false
        )
      )

      pendingUserId = newUserId
      pendingRestaurantId = newRestId
      isAuthenticated = true
      currentUserId = newUserId
      currentUserName = displayName
      currentUserEmail = syntheticEmail
      currentUserPhone = cleanPhone
      currentUserRole = "Restaurant Owner"
      isSuperAdmin = false
      isPasswordSet = true
      showSetPasswordDialog = false
      saveRememberedLoginEmail(cleanPhone, true)

      val createdRestaurant = repository.getRestaurantById(newRestId) ?: newRest.copy(id = newRestId)
      applyRestaurantToSession(createdRestaurant)

      currentScreen = ElvoraScreen.Dashboard
      saasAuthScreen = SaasAuthScreen.MainApp
      onResult(true, "Account created! Welcome to ELVORA.")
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
    if (newPassword.length < 6) {
      onResult(false, "Password must be at least 6 characters.")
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
    if (newPassword.length < 6) {
      showMessage("Password must be at least 6 characters.")
      return
    }
    viewModelScope.launch {
      val user = (if (currentUserId > 0) repository.getUserById(currentUserId) else null)
        ?: repository.getUserByEmail(currentUserEmail)
        ?: repository.getUserByPhone(currentUserPhone)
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
      val oldPhone = currentUserPhone
      currentUserName = name.trim().ifBlank { currentUserName }
      currentUserEmail = email.trim().ifBlank { currentUserEmail }
      currentUserPhone = phone.trim().ifBlank { currentUserPhone }
      currentUserRole = role.trim().ifBlank { currentUserRole }
      val user = (if (currentUserId > 0) repository.getUserById(currentUserId) else null)
        ?: repository.getUserByEmail(oldEmail)
        ?: repository.getUserByPhone(oldPhone)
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
      }
      if (_firebaseGoogleUser.value != null) {
        syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      }
      showMessage("Settings, location & custom number saved.")
    }
  }

  fun switchRestaurant(restaurant: RestaurantTenantEntity) {
    applyRestaurantToSession(restaurant)
    if (_firebaseGoogleUser.value != null) {
      attachWorkspaceRealtimeListeners()
    }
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
    activeRestaurantToken = restaurant.restaurantToken.ifBlank {
      QrUrlValidator.sanitizeToken("${restaurant.restaurantName}-${restaurant.id}", "elvora-${restaurant.id}")
    }
    currencyLabel = restaurant.currency
    currencySymbol = when {
      restaurant.currency.contains("USD", ignoreCase = true) || restaurant.currency.contains("$") -> "$"
      restaurant.currency.contains("EUR", ignoreCase = true) -> "€"
      restaurant.currency.contains("INR", ignoreCase = true) -> "₹"
      else -> "Rs."
    }
    viewModelScope.launch {
      ensureDefaultQrCodesForActiveRestaurantInternal()
    }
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
    workspaceRealtimeJob?.cancel()
    workspaceRealtimeJob = null
    isAuthenticated = false
    isSuperAdmin = false
    pendingAuthRedirect = null
    currentUserId = 0L
    currentScreen = ElvoraScreen.Dashboard
    saasAuthScreen = SaasAuthScreen.Landing
    cloudOrdersWatcherInitialized = false
    knownCloudOrderIds.clear()
    accessibleCloudWorkspaces = emptyList()
    cloudWorkspaceRole = "Owner"
    _cloudOrdersError.value = null
    _firebaseGoogleUser.value = null
    _cloudSyncState.value = CloudSyncUiState.NotSignedIn
    viewModelScope.launch(kotlinx.coroutines.NonCancellable) {
      FirebaseGoogleAuthHelper.signOutSafely(getApplication())
    }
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
      val tx = TransactionEntity(type = "Income", title = fullTitle, amount = amount, paymentMethod = paymentMethod)
      val newId = repository.insertTransaction(tx)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertTransactionToCloud(activeRestaurantToken, tx.copy(id = newId))
      }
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
      val tx = TransactionEntity(type = "Expense", title = desc, amount = amount, paymentMethod = paymentMethod)
      val newId = repository.insertTransaction(tx)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertTransactionToCloud(activeRestaurantToken, tx.copy(id = newId))
      }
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
      val tx = TransactionEntity(type = "Purchase", title = "Purchase from $supplier ($itemName x$qty)", amount = total, paymentMethod = "Cash")
      val txId = repository.insertTransaction(tx)
      val existing = repository.allInventory.first().find { it.itemName.equals(itemName.trim(), ignoreCase = true) }
      val syncedInv = if (existing != null) {
        val updated = existing.copy(currentStock = existing.currentStock + qty, unitPrice = unitPrice, supplierName = supplier)
        repository.updateInventory(updated)
        updated
      } else {
        val created = InventoryItemEntity(
          itemName = itemName.trim(),
          category = "General",
          currentStock = qty,
          minStock = 5,
          unit = unit,
          unitPrice = unitPrice,
          supplierName = supplier
        )
        val invId = repository.insertInventory(created)
        created.copy(id = invId)
      }
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertTransactionToCloud(activeRestaurantToken, tx.copy(id = txId))
        cloudSyncRepository.upsertInventoryToCloud(activeRestaurantToken, syncedInv)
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
      val tx = TransactionEntity(
        type = "Purchase",
        title = "Reorder: ${item.itemName} ($reorderQty ${item.unit})",
        amount = (item.unitPrice * reorderQty).coerceAtLeast(0.0),
        paymentMethod = "Cash"
      )
      val txId = repository.insertTransaction(tx)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertInventoryToCloud(activeRestaurantToken, updated)
        cloudSyncRepository.upsertTransactionToCloud(activeRestaurantToken, tx.copy(id = txId))
      }
      showMessage("Reordered $reorderQty ${item.unit} of ${item.itemName}.")
    }
  }

  fun adjustInventoryStock(item: InventoryItemEntity, delta: Int) {
    viewModelScope.launch {
      val newStock = (item.currentStock + delta).coerceAtLeast(0)
      val updated = item.copy(currentStock = newStock)
      repository.updateInventory(updated)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertInventoryToCloud(activeRestaurantToken, updated)
      }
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
      applyOrderStatusLocally(order, newStatus)
      val link = repository.getOrderLinkByLocalId(order.id)
      if (link != null && _firebaseGoogleUser.value != null) {
        val cloudStatus = when (newStatus) {
          "Active" -> "Accepted"
          "KOT" -> "Preparing"
          "Ready" -> "Ready"
          "Completed" -> "Completed"
          "Cancelled" -> "Cancelled"
          else -> newStatus
        }
        cloudSyncRepository.updateCustomerOrderStatus(link.cloudOrderId, cloudStatus)
      }
      showMessage("Order ${order.orderNumber} marked as $newStatus.")
    }
  }

  private suspend fun applyOrderStatusLocally(order: OrderEntity, newStatus: String) {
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
            if (_firebaseGoogleUser.value != null) {
              cloudSyncRepository.upsertInventoryToCloud(activeRestaurantToken, updatedInv)
            }
          }
        }
      }
      val currentTables = repository.getTablesForRestaurant(activeRestaurantId).first()
      val linkedTable = currentTables.find {
        order.tableName.contains(it.tableName, ignoreCase = true) ||
          (it.tableNumber.isNotBlank() && order.tableName.contains(it.tableNumber, ignoreCase = true))
      }
      if (linkedTable != null && linkedTable.status == "Occupied") {
        val availTable = linkedTable.copy(status = "Available")
        repository.updateTable(availTable)
        if (_firebaseGoogleUser.value != null) {
          cloudSyncRepository.upsertTableToCloud(activeRestaurantToken, availTable)
        }
      }
    } else if (newStatus == "Cancelled" && order.status != "Cancelled") {
      val currentTables = repository.getTablesForRestaurant(activeRestaurantId).first()
      val linkedTable = currentTables.find {
        order.tableName.contains(it.tableName, ignoreCase = true) ||
          (it.tableNumber.isNotBlank() && order.tableName.contains(it.tableNumber, ignoreCase = true))
      }
      if (linkedTable != null && linkedTable.status == "Occupied") {
        val availTable = linkedTable.copy(status = "Available")
        repository.updateTable(availTable)
        if (_firebaseGoogleUser.value != null) {
          cloudSyncRepository.upsertTableToCloud(activeRestaurantToken, availTable)
        }
      }
    }
    val updatedOrder = order.copy(status = newStatus)
    repository.updateOrder(updatedOrder)
    if (_firebaseGoogleUser.value != null) {
      cloudSyncRepository.upsertPosOrderToCloud(activeRestaurantToken, updatedOrder)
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
      val newTable = TableEntity(
        restaurantId = activeRestaurantId,
        tableNumber = tableNumber,
        tableName = tableName,
        capacity = capacity,
        area = area
      )
      val newId = repository.insertTable(newTable)
      ensureDefaultQrCodesForActiveRestaurantInternal()
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertTableToCloud(activeRestaurantToken, newTable.copy(id = newId))
      }
      showMessage("Table $tableNumber added.")
    }
  }

  fun updateTable(table: TableEntity) {
    viewModelScope.launch {
      repository.updateTable(table)
      ensureDefaultQrCodesForActiveRestaurantInternal()
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertTableToCloud(activeRestaurantToken, table)
      }
      showMessage("Table ${table.tableNumber.ifBlank { table.tableName }} updated.")
    }
  }

  fun updateTableStatus(table: TableEntity, newStatus: String) {
    viewModelScope.launch {
      val updated = table.copy(status = newStatus)
      repository.updateTable(updated)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertTableToCloud(activeRestaurantToken, updated)
      }
    }
  }

  fun deleteTable(table: TableEntity) {
    viewModelScope.launch {
      repository.deleteTable(table)
      val existingQrs = repository.getQrCodesForRestaurantOnce(activeRestaurantId)
      existingQrs.filter { it.qrType == "TABLE" && it.tableId == table.id }.forEach {
        repository.deleteQrCode(it)
      }
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.deleteTableFromCloud(activeRestaurantToken, table.id)
      }
      showMessage("Table removed.")
    }
  }

  fun addMenuItem(item: MenuItemEntity) {
    viewModelScope.launch {
      repository.insertMenuItem(item.copy(restaurantId = activeRestaurantId))
      if (_firebaseGoogleUser.value != null) {
        syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      }
      showMessage("${item.name} added to menu.")
    }
  }

  fun updateMenuItem(item: MenuItemEntity) {
    viewModelScope.launch {
      repository.updateMenuItem(item.copy(restaurantId = activeRestaurantId))
      if (_firebaseGoogleUser.value != null) {
        syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      }
      showMessage("${item.name} updated.")
    }
  }

  fun deleteMenuItem(item: MenuItemEntity) {
    viewModelScope.launch {
      repository.deleteMenuItem(item)
      if (_firebaseGoogleUser.value != null) {
        syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      }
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
      val orderId = repository.insertOrder(scopedOrder)
      val saleTx = TransactionEntity(
        type = "Sale",
        title = "Order #${scopedOrder.orderNumber} Payment",
        amount = scopedOrder.totalAmount,
        paymentMethod = scopedOrder.paymentMethod
      )
      val txId = repository.insertTransaction(saleTx)
      var occTable: TableEntity? = null
      if (scopedOrder.orderType == "Dine-in") {
        val currentTables = repository.getTablesForRestaurant(activeRestaurantId).first()
        val linkedTable = currentTables.find {
          scopedOrder.tableName.contains(it.tableName, ignoreCase = true) ||
            (it.tableNumber.isNotBlank() && scopedOrder.tableName.contains(it.tableNumber, ignoreCase = true))
        }
        if (linkedTable != null) {
          occTable = linkedTable.copy(status = "Occupied")
          repository.updateTable(occTable)
        }
      }
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertPosOrderToCloud(activeRestaurantToken, scopedOrder.copy(id = orderId))
        cloudSyncRepository.upsertTransactionToCloud(activeRestaurantToken, saleTx.copy(id = txId))
        occTable?.let { cloudSyncRepository.upsertTableToCloud(activeRestaurantToken, it) }
      }
      showMessage("Order ${scopedOrder.orderNumber} placed!")
    }
  }

  fun deleteOrder(order: OrderEntity) {
    viewModelScope.launch {
      repository.deleteOrder(order)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.deletePosOrderFromCloud(activeRestaurantToken, order.id)
      }
      showMessage("Order ${order.orderNumber} deleted.")
    }
  }

  fun addInventoryItem(item: InventoryItemEntity) {
    viewModelScope.launch {
      val newId = repository.insertInventory(item)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertInventoryToCloud(activeRestaurantToken, item.copy(id = newId))
      }
      showMessage("${item.itemName} added to inventory.")
    }
  }

  fun updateInventoryItem(item: InventoryItemEntity) {
    viewModelScope.launch {
      repository.updateInventory(item)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertInventoryToCloud(activeRestaurantToken, item)
      }
      showMessage("${item.itemName} updated.")
    }
  }

  fun deleteInventoryItem(item: InventoryItemEntity) {
    viewModelScope.launch {
      repository.deleteInventory(item)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.deleteInventoryFromCloud(activeRestaurantToken, item.id)
      }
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
      val newId = repository.insertCustomer(customer)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertCustomerToCloud(activeRestaurantToken, customer.copy(id = newId))
      }
      showMessage("Customer ${customer.name} saved.")
    }
  }

  fun updateCustomer(customer: CustomerEntity) {
    viewModelScope.launch {
      repository.updateCustomer(customer)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertCustomerToCloud(activeRestaurantToken, customer)
      }
      showMessage("Customer ${customer.name} updated.")
    }
  }

  fun deleteCustomer(customer: CustomerEntity) {
    viewModelScope.launch {
      repository.deleteCustomer(customer)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.deleteCustomerFromCloud(activeRestaurantToken, customer.id)
      }
      showMessage("Customer removed.")
    }
  }

  fun addStaff(staff: StaffEntity) {
    viewModelScope.launch {
      val newId = repository.insertStaff(staff)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertStaffToCloud(activeRestaurantToken, staff.copy(id = newId))
      }
      showMessage("${staff.name} added to staff.")
    }
  }

  fun updateStaff(staff: StaffEntity) {
    viewModelScope.launch {
      repository.updateStaff(staff)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.upsertStaffToCloud(activeRestaurantToken, staff)
      }
      showMessage("${staff.name} updated.")
    }
  }

  fun deleteStaff(staff: StaffEntity) {
    viewModelScope.launch {
      repository.deleteStaff(staff)
      if (_firebaseGoogleUser.value != null) {
        cloudSyncRepository.deleteStaffFromCloud(activeRestaurantToken, staff.id)
      }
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
        showMessage("Demo dishes, orders & records loaded!")
      }
      ensureDefaultQrCodesForActiveRestaurantInternal()
    }
  }

  // =====================================================================
  // QR DIGITAL MENU, CLOUD SYNC & LIVE CUSTOMER ORDERING
  // =====================================================================

  private fun loadValidatedQrBaseUrl(): String {
    val saved = uiPrefs.getString("qr_public_base_url", QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL)
      ?: QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL
    return QrUrlValidator.validatePublicMenuBaseUrl(saved)
      .getOrDefault(QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL)
  }

  private fun generateHighEntropyQrToken(prefix: String): String {
    val bytes = ByteArray(8)
    qrSecureRandom.nextBytes(bytes)
    val hex = bytes.joinToString("") { "%02x".format(it) }
    return "${prefix}_$hex"
  }

  private suspend fun ensureActiveRestaurantToken(): RestaurantTenantEntity? {
    val rest = repository.getRestaurantById(activeRestaurantId)
      ?: repository.getFirstRestaurant()
      ?: return null
    val existingToken = rest.restaurantToken.trim()
    val cleanToken = if (existingToken.length >= 2) {
      QrUrlValidator.sanitizeToken(existingToken, "elvora-${rest.id}")
    } else {
      QrUrlValidator.sanitizeToken("${rest.restaurantName}-${rest.id}", "elvora-${rest.id}")
    }
    val finalRest = if (cleanToken != rest.restaurantToken) {
      rest.copy(restaurantToken = cleanToken).also { repository.updateRestaurant(it) }
    } else {
      rest
    }
    activeRestaurantToken = finalRest.restaurantToken
    return finalRest
  }

  fun ensureDefaultQrCodesForActiveRestaurant() {
    viewModelScope.launch {
      ensureDefaultQrCodesForActiveRestaurantInternal()
    }
  }

  private suspend fun ensureDefaultQrCodesForActiveRestaurantInternal(): List<QrCodeEntity> {
    val rest = ensureActiveRestaurantToken()
    val restId = rest?.id ?: activeRestaurantId
    val restToken = rest?.restaurantToken ?: QrUrlValidator.sanitizeToken(activeRestaurantToken, "elvora-$restId")
    val safeBaseUrl = QrUrlValidator.validatePublicMenuBaseUrl(qrPublicBaseUrl)
      .getOrDefault(QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL)

    val existingQrs = repository.getQrCodesForRestaurantOnce(restId).toMutableList()
    val tablesList = repository.getTablesForRestaurant(restId).first()
    val now = System.currentTimeMillis()

    // Ensure 1 Restaurant-Wide QR exists
    val existingMain = existingQrs.firstOrNull { it.qrType == "RESTAURANT_MENU" }
    if (existingMain == null) {
      val token = generateHighEntropyQrToken("menu")
      val url = QrUrlValidator.buildQrMenuUrl(safeBaseUrl, restToken, token, null)
        .getOrElse { "$safeBaseUrl/?r=$restToken&q=$token" }
      val newMain = QrCodeEntity(
        restaurantId = restId,
        qrToken = token,
        qrType = "RESTAURANT_MENU",
        tableId = 0L,
        tableNumber = "",
        tableName = "All Menu (Restaurant-Wide)",
        area = "Entrance / Counter",
        targetUrl = url,
        isActive = true,
        createdAtMillis = now,
        updatedAtMillis = now
      )
      val id = repository.insertQrCode(newMain)
      existingQrs.add(newMain.copy(id = id))
    } else {
      val expectedUrl = QrUrlValidator.buildQrMenuUrl(safeBaseUrl, restToken, existingMain.qrToken, null)
        .getOrDefault(existingMain.targetUrl)
      if (expectedUrl != existingMain.targetUrl) {
        val updated = existingMain.copy(targetUrl = expectedUrl, updatedAtMillis = now)
        repository.updateQrCode(updated)
      }
    }

    // Ensure 1 QR per Table exists
    tablesList.forEach { table ->
      val tblNum = table.tableNumber.trim().ifBlank { "T-%02d".format(table.id) }
      val existingTableQr = existingQrs.firstOrNull {
        it.qrType == "TABLE" && (it.tableId == table.id || it.tableNumber.equals(tblNum, ignoreCase = true))
      }
      if (existingTableQr == null) {
        val token = generateHighEntropyQrToken("tbl")
        val url = QrUrlValidator.buildQrMenuUrl(safeBaseUrl, restToken, token, tblNum)
          .getOrElse { "$safeBaseUrl/?r=$restToken&q=$token&t=$tblNum" }
        val newTblQr = QrCodeEntity(
          restaurantId = restId,
          qrToken = token,
          qrType = "TABLE",
          tableId = table.id,
          tableNumber = tblNum,
          tableName = table.tableName.ifBlank { "Table $tblNum" },
          area = table.area.ifBlank { "Main Hall" },
          targetUrl = url,
          isActive = true,
          createdAtMillis = now,
          updatedAtMillis = now
        )
        val id = repository.insertQrCode(newTblQr)
        existingQrs.add(newTblQr.copy(id = id))
      } else {
        val expectedUrl = QrUrlValidator.buildQrMenuUrl(safeBaseUrl, restToken, existingTableQr.qrToken, tblNum)
          .getOrDefault(existingTableQr.targetUrl)
        val expectedName = table.tableName.ifBlank { "Table $tblNum" }
        val expectedArea = table.area.ifBlank { "Main Hall" }
        if (existingTableQr.targetUrl != expectedUrl ||
          existingTableQr.tableNumber != tblNum ||
          existingTableQr.tableName != expectedName ||
          existingTableQr.area != expectedArea
        ) {
          repository.updateQrCode(
            existingTableQr.copy(
              tableId = table.id,
              tableNumber = tblNum,
              tableName = expectedName,
              area = expectedArea,
              targetUrl = expectedUrl,
              updatedAtMillis = now
            )
          )
        }
      }
    }

    return repository.getQrCodesForRestaurantOnce(restId)
  }

  fun generateOrSyncAllTableQrs(syncToCloudIfSignedIn: Boolean = true) {
    viewModelScope.launch {
      val qrs = ensureDefaultQrCodesForActiveRestaurantInternal()
      val tableCount = qrs.count { it.qrType == "TABLE" }
      if (syncToCloudIfSignedIn && _firebaseGoogleUser.value != null) {
        syncCatalogAndQrsToCloudInternal(silentIfNoMenu = false)
      } else {
        showMessage("Generated & validated public HTTPS QR codes ($tableCount tables + restaurant menu).")
      }
    }
  }

  fun regenerateQrCode(qr: QrCodeEntity) {
    viewModelScope.launch {
      val rest = ensureActiveRestaurantToken()
      val restToken = rest?.restaurantToken ?: activeRestaurantToken
      val newToken = generateHighEntropyQrToken(if (qr.qrType == "TABLE") "tbl" else "menu")
      val tblParam = qr.tableNumber.takeIf { qr.qrType == "TABLE" && it.isNotBlank() }
      val newUrl = QrUrlValidator.buildQrMenuUrl(qrPublicBaseUrl, restToken, newToken, tblParam)
        .getOrElse {
          showMessage(it.message ?: "Invalid public HTTPS URL.")
          return@launch
        }
      val updated = qr.copy(
        qrToken = newToken,
        targetUrl = newUrl,
        isActive = true,
        updatedAtMillis = System.currentTimeMillis()
      )
      repository.updateQrCode(updated)
      if (_firebaseGoogleUser.value != null) {
        syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      }
      showMessage("Regenerated QR code for ${qr.tableName}. Old printed QR disabled.")
    }
  }

  fun toggleQrCodeActive(qr: QrCodeEntity) {
    viewModelScope.launch {
      val updated = qr.copy(isActive = !qr.isActive, updatedAtMillis = System.currentTimeMillis())
      repository.updateQrCode(updated)
      if (_firebaseGoogleUser.value != null) {
        val restToken = ensureActiveRestaurantToken()?.restaurantToken ?: activeRestaurantToken
        val res = cloudSyncRepository.upsertQrCodeToCloud(restToken, updated)
        if (res.isFailure) {
          syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
        }
      }
      showMessage(if (updated.isActive) "${qr.tableName} QR activated." else "${qr.tableName} QR deactivated.")
    }
  }

  fun updateQrPublicBaseUrl(rawUrl: String, onResult: (Boolean, String) -> Unit = { _, _ -> }) {
    val validation = QrUrlValidator.validatePublicMenuBaseUrl(rawUrl)
    validation.fold(
      onSuccess = { validUrl ->
        qrPublicBaseUrl = validUrl
        uiPrefs.edit().putString("qr_public_base_url", validUrl).apply()
        viewModelScope.launch {
          ensureDefaultQrCodesForActiveRestaurantInternal()
          if (_firebaseGoogleUser.value != null) {
            syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
          }
          val msg = "Public QR web menu URL set to $validUrl"
          showMessage(msg)
          onResult(true, msg)
        }
      },
      onFailure = { err ->
        val msg = err.message ?: "Invalid public HTTPS URL."
        showMessage(msg)
        onResult(false, msg)
      }
    )
  }

  fun resetQrPublicBaseUrlToDefault(onResult: (Boolean, String) -> Unit = { _, _ -> }) {
    updateQrPublicBaseUrl(QrUrlValidator.DEFAULT_PUBLIC_MENU_BASE_URL, onResult)
  }

  fun syncCatalogAndQrsToCloud(silentIfNoMenu: Boolean = false) {
    viewModelScope.launch {
      syncCatalogAndQrsToCloudInternal(silentIfNoMenu)
    }
  }

  private suspend fun syncCatalogAndQrsToCloudInternal(silentIfNoMenu: Boolean) {
    val user = _firebaseGoogleUser.value
    if (user == null) {
      _cloudSyncState.value = CloudSyncUiState.NotSignedIn
      if (!silentIfNoMenu) {
        showMessage("Connect Google Sign-In in the QR Hub to publish your menu & QRs to the cloud.")
      }
      return
    }
    _cloudSyncState.value = CloudSyncUiState.Syncing
    val rest = ensureActiveRestaurantToken()
    if (rest == null) {
      val msg = "No active restaurant profile found."
      _cloudSyncState.value = CloudSyncUiState.Error(msg)
      if (!silentIfNoMenu) showMessage(msg)
      return
    }
    val qrs = ensureDefaultQrCodesForActiveRestaurantInternal()
    val tablesList = repository.getTablesForRestaurant(rest.id).first()
    val menuList = repository.getMenuItemsForRestaurantOnce(rest.id)

    val result = cloudSyncRepository.syncRestaurantCatalogAndQrs(
      restaurant = rest,
      restaurantToken = rest.restaurantToken,
      currencySymbol = currencySymbol,
      taxRatePercent = taxRatePercent,
      publicBaseUrl = qrPublicBaseUrl,
      tables = tablesList,
      menuItems = menuList,
      qrCodes = qrs
    )
    result.fold(
      onSuccess = { summary ->
        val now = System.currentTimeMillis()
        lastCloudSyncMillis = now
        uiPrefs.edit().putLong("last_cloud_sync_millis", now).apply()
        _cloudSyncState.value = CloudSyncUiState.Synced(
          syncedAtMillis = now,
          itemCount = summary.syncedMenuItems,
          qrCount = summary.syncedQrCodes
        )
        if (!silentIfNoMenu) {
          showMessage("Synced ${summary.syncedMenuItems} dishes & ${summary.syncedQrCodes} QR codes to ELVORA Cloud!")
        }
      },
      onFailure = { err ->
        val msg = err.message ?: "Cloud sync failed."
        _cloudSyncState.value = CloudSyncUiState.Error(msg)
        if (!silentIfNoMenu) showMessage(msg)
      }
    )
  }

  fun moveMenuItemOrder(item: MenuItemEntity, moveUp: Boolean) {
    viewModelScope.launch {
      val allItems = repository.getMenuItemsForRestaurantOnce(activeRestaurantId).toMutableList()
      if (allItems.size < 2) return@launch
      val normalized = allItems.mapIndexed { idx, m ->
        val order = idx + 1
        if (m.sortOrder != order) m.copy(sortOrder = order) else m
      }.toMutableList()
      val idx = normalized.indexOfFirst { it.id == item.id }
      if (idx == -1) return@launch
      val targetIdx = if (moveUp) idx - 1 else idx + 1
      if (targetIdx !in normalized.indices) return@launch

      val a = normalized[idx]
      val b = normalized[targetIdx]
      val swappedA = a.copy(sortOrder = b.sortOrder)
      val swappedB = b.copy(sortOrder = a.sortOrder)
      normalized[idx] = swappedB
      normalized[targetIdx] = swappedA

      normalized.forEach { m -> repository.updateMenuItem(m) }
      if (_firebaseGoogleUser.value != null && _cloudSyncState.value is CloudSyncUiState.Synced) {
        syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      }
    }
  }

  fun acceptCloudQrOrder(cloudOrder: CloudCustomerOrder, prepMinutes: Int = 15) {
    viewModelScope.launch {
      val existingLink = repository.getOrderLinkByCloudId(cloudOrder.id)
      val cleanPrep = prepMinutes.coerceIn(5, 120)
      if (existingLink == null) {
        val displayTable = cloudOrder.tableName.ifBlank { cloudOrder.tableNumber.ifBlank { "QR Counter" } }
        val orderNumber = cloudOrder.orderNumber.ifBlank { "QR-${(1000..9999).random()}" }
        val localOrder = OrderEntity(
          restaurantId = activeRestaurantId,
          orderNumber = orderNumber,
          orderType = if (cloudOrder.orderType.equals("Takeaway", ignoreCase = true)) "Takeaway" else "Dine-in",
          tableName = displayTable,
          customerName = cloudOrder.customerName.ifBlank { "QR Guest" },
          itemsSummary = cloudOrder.itemsSummary.ifBlank { cloudOrder.itemsLines.joinToString(", ") },
          totalAmount = cloudOrder.grandTotal.coerceAtLeast(0.0),
          discount = cloudOrder.discount.coerceAtLeast(0.0),
          tax = cloudOrder.tax.coerceAtLeast(0.0),
          status = "KOT",
          paymentMethod = cloudOrder.paymentMethod.ifBlank { "Pay at Counter" },
          prepDurationMinutes = cleanPrep
        )
        val localId = repository.insertOrder(localOrder)
        repository.insertQrOrderLink(
          QrOrderLinkEntity(
            localOrderId = localId,
            cloudOrderId = cloudOrder.id,
            restaurantToken = cloudOrder.restaurantToken
          )
        )
        repository.insertTransaction(
          TransactionEntity(
            type = "Sale",
            title = "QR Order #$orderNumber Payment",
            amount = localOrder.totalAmount,
            paymentMethod = localOrder.paymentMethod
          )
        )
        if (localOrder.orderType == "Dine-in") {
          val currentTables = repository.getTablesForRestaurant(activeRestaurantId).first()
          val linkedTable = currentTables.find {
            displayTable.contains(it.tableName, ignoreCase = true) ||
              (it.tableNumber.isNotBlank() && displayTable.contains(it.tableNumber, ignoreCase = true))
          }
          if (linkedTable != null) {
            repository.updateTable(linkedTable.copy(status = "Occupied"))
          }
        }
      }
      val cloudRes = cloudSyncRepository.updateCustomerOrderStatus(
        cloudOrderId = cloudOrder.id,
        newStatus = "Accepted",
        prepMinutes = cleanPrep
      )
      cloudRes.fold(
        onSuccess = { showMessage("Order ${cloudOrder.orderNumber} accepted & sent to Kitchen (KDS)!") },
        onFailure = { err -> showMessage(err.message ?: "Accepted locally; cloud status update failed.") }
      )
    }
  }

  fun rejectCloudQrOrder(cloudOrder: CloudCustomerOrder, reason: String) {
    viewModelScope.launch {
      val existingLink = repository.getOrderLinkByCloudId(cloudOrder.id)
      if (existingLink != null) {
        val localOrder = repository.getOrdersForRestaurant(activeRestaurantId).first()
          .firstOrNull { it.id == existingLink.localOrderId }
        if (localOrder != null) {
          applyOrderStatusLocally(localOrder, "Cancelled")
        }
      }
      val res = cloudSyncRepository.updateCustomerOrderStatus(
        cloudOrderId = cloudOrder.id,
        newStatus = "Rejected",
        rejectionReason = reason.ifBlank { "Item currently unavailable" }
      )
      res.fold(
        onSuccess = { showMessage("QR Order ${cloudOrder.orderNumber} rejected.") },
        onFailure = { err -> showMessage(err.message ?: "Failed to reject cloud order.") }
      )
    }
  }

  fun advanceCloudQrOrderStatus(cloudOrder: CloudCustomerOrder, nextStatus: String) {
    viewModelScope.launch {
      val res = cloudSyncRepository.updateCustomerOrderStatus(
        cloudOrderId = cloudOrder.id,
        newStatus = nextStatus
      )
      val existingLink = repository.getOrderLinkByCloudId(cloudOrder.id)
      if (existingLink != null) {
        val localOrder = repository.getOrdersForRestaurant(activeRestaurantId).first()
          .firstOrNull { it.id == existingLink.localOrderId }
        if (localOrder != null) {
          val localTarget = when (nextStatus) {
            "Accepted" -> "Active"
            "Preparing" -> "KOT"
            "Ready" -> "Ready"
            "Completed" -> "Completed"
            "Rejected", "Cancelled" -> "Cancelled"
            else -> nextStatus
          }
          applyOrderStatusLocally(localOrder, localTarget)
        }
      }
      res.fold(
        onSuccess = { showMessage("Order ${cloudOrder.orderNumber} marked as $nextStatus.") },
        onFailure = { err -> showMessage(err.message ?: "Failed to update cloud order.") }
      )
    }
  }

  fun submitPreviewCustomerOrder(
    tableNumber: String,
    tableName: String,
    orderType: String,
    customerName: String,
    customerPhone: String,
    specialInstructions: String,
    itemsLines: List<String>,
    subtotal: Double,
    discount: Double,
    tax: Double,
    grandTotal: Double,
    paymentMethod: String,
    qrToken: String = "IN_APP_PREVIEW",
    onSubmitted: (orderNumber: String, cloudOrderId: String?) -> Unit
  ) {
    viewModelScope.launch {
      val rest = ensureActiveRestaurantToken()
      val orderNumber = "QR-${(1000..9999).random()}"
      val itemsSummary = itemsLines.joinToString(", ") +
        if (specialInstructions.isNotBlank()) " [Note: ${specialInstructions.trim()}]" else ""
      val displayTable = if (orderType == "Takeaway") "Takeaway Counter" else tableName.ifBlank { tableNumber.ifBlank { "Counter" } }

      val localOrder = OrderEntity(
        restaurantId = activeRestaurantId,
        orderNumber = orderNumber,
        orderType = orderType,
        tableName = displayTable,
        customerName = customerName.trim().ifBlank { "QR Guest" },
        itemsSummary = itemsSummary,
        totalAmount = grandTotal.coerceAtLeast(0.0),
        discount = discount.coerceAtLeast(0.0),
        tax = tax.coerceAtLeast(0.0),
        status = "Active",
        paymentMethod = paymentMethod.ifBlank { "Pay at Counter" },
        prepDurationMinutes = 15
      )
      val localOrderId = repository.insertOrder(localOrder)
      repository.insertTransaction(
        TransactionEntity(
          type = "Sale",
          title = "QR Preview Order #$orderNumber",
          amount = localOrder.totalAmount,
          paymentMethod = localOrder.paymentMethod
        )
      )
      if (orderType == "Dine-in") {
        val currentTables = repository.getTablesForRestaurant(activeRestaurantId).first()
        val linkedTable = currentTables.find {
          displayTable.contains(it.tableName, ignoreCase = true) ||
            (it.tableNumber.isNotBlank() && displayTable.contains(it.tableNumber, ignoreCase = true))
        }
        if (linkedTable != null) {
          repository.updateTable(linkedTable.copy(status = "Occupied"))
        }
      }

      var cloudOrderId: String? = null
      val ownerUid = _firebaseGoogleUser.value?.uid
      if (!ownerUid.isNullOrBlank()) {
        val cloudRes = cloudSyncRepository.submitCustomerOrderToCloud(
          restaurantToken = rest?.restaurantToken ?: activeRestaurantToken,
          ownerUid = ownerUid,
          localRestaurantId = activeRestaurantId,
          qrId = qrToken,
          orderNumber = orderNumber,
          tableNumber = tableNumber,
          tableName = displayTable,
          orderType = orderType,
          customerName = customerName.trim(),
          customerPhone = customerPhone.trim(),
          specialInstructions = specialInstructions.trim(),
          itemsSummary = itemsSummary,
          itemsLines = itemsLines,
          subtotal = subtotal,
          discount = discount,
          tax = tax,
          grandTotal = grandTotal,
          paymentMethod = paymentMethod,
          source = "IN_APP_PREVIEW"
        )
        cloudRes.getOrNull()?.let { cId ->
          cloudOrderId = cId
          repository.insertQrOrderLink(
            QrOrderLinkEntity(
              localOrderId = localOrderId,
              cloudOrderId = cId,
              restaurantToken = rest?.restaurantToken ?: activeRestaurantToken
            )
          )
        }
      }
      lastPreviewSubmittedOrderNumber = orderNumber
      lastPreviewSubmittedCloudId = cloudOrderId
      showMessage("Test order $orderNumber placed successfully!")
      onSubmitted(orderNumber, cloudOrderId)
    }
  }

  // =========================================================================
  // MULTI-DEVICE ACCESS, RBAC TEAM INVITES & REAL-TIME SYNC ENGINE
  // =========================================================================

  fun authorizeMultiDeviceEmail(
    email: String,
    name: String,
    role: String,
    onResult: (Boolean, String) -> Unit = { _, _ -> }
  ) {
    viewModelScope.launch {
      if (_firebaseGoogleUser.value == null) {
        val msg = "Connect Google Sign-In first to authorize multi-device users."
        showMessage(msg)
        onResult(false, msg)
        return@launch
      }
      // Ensure workspace doc exists in Firestore before creating authorized_emails
      syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      val res = cloudSyncRepository.authorizeStaffEmail(
        restaurantToken = activeRestaurantToken,
        restaurantName = activeRestaurantName,
        email = email,
        name = name,
        role = role
      )
      res.fold(
        onSuccess = {
          syncFullWorkspaceToCloudInternal(silent = true)
          val msg = "Authorized ${email.trim().lowercase()} as $role for multi-device access."
          showMessage(msg)
          onResult(true, msg)
        },
        onFailure = { err ->
          val msg = err.message ?: "Could not authorize user."
          showMessage(msg)
          onResult(false, msg)
        }
      )
    }
  }

  fun revokeMultiDeviceEmail(member: CloudAuthorizedMember) {
    viewModelScope.launch {
      val res = cloudSyncRepository.revokeStaffEmail(
        restaurantToken = activeRestaurantToken,
        email = member.email,
        claimedUid = member.claimedUid
      )
      res.fold(
        onSuccess = { showMessage("Revoked multi-device access for ${member.email}.") },
        onFailure = { err -> showMessage(err.message ?: "Failed to revoke access.") }
      )
    }
  }

  fun syncFullWorkspaceToCloud(silent: Boolean = false) {
    viewModelScope.launch {
      syncFullWorkspaceToCloudInternal(silent)
    }
  }

  private suspend fun syncFullWorkspaceToCloudInternal(silent: Boolean) {
    if (_firebaseGoogleUser.value == null) {
      if (!silent) showMessage("Connect Google Sign-In to sync across devices.")
      return
    }
    if (isMultiDeviceSyncing) return
    isMultiDeviceSyncing = true
    try {
      syncCatalogAndQrsToCloudInternal(silentIfNoMenu = true)
      val tablesList = repository.getTablesForRestaurant(activeRestaurantId).first()
      val ordersList = repository.getOrdersForRestaurant(activeRestaurantId).first()
      val invList = repository.allInventory.first()
      val stfList = repository.allStaff.first()
      val custList = repository.allCustomers.first()
      val txList = repository.allTransactions.first()

      val res = cloudSyncRepository.syncWorkspaceEntitiesToCloud(
        restaurantToken = activeRestaurantToken,
        tables = tablesList,
        orders = ordersList,
        inventory = invList,
        staff = stfList,
        customers = custList,
        transactions = txList
      )
      res.fold(
        onSuccess = { summary ->
          lastMultiDeviceSyncSummary = summary
          val now = System.currentTimeMillis()
          lastCloudSyncMillis = now
          uiPrefs.edit().putLong("last_cloud_sync_millis", now).apply()
          if (!silent) {
            showMessage("Synced ${summary.tablesSynced} tables, ${summary.ordersSynced} orders & ${summary.inventorySynced} stock items to all devices.")
          }
        },
        onFailure = { err ->
          if (!silent) showMessage(err.message ?: "Multi-device sync failed.")
        }
      )
    } finally {
      isMultiDeviceSyncing = false
    }
  }

  fun switchToCloudWorkspace(workspace: CloudRestaurantWorkspace) {
    viewModelScope.launch {
      val allLocal = repository.allRestaurants.first()
      var local = allLocal.firstOrNull { it.restaurantToken.equals(workspace.restaurantToken, ignoreCase = true) }
      if (local == null) {
        val insertedId = repository.insertRestaurant(
          RestaurantTenantEntity(
            ownerId = currentUserId.coerceAtLeast(1L),
            restaurantName = workspace.restaurantName.ifBlank { "ELVORA Workspace" },
            restaurantType = workspace.restaurantType.ifBlank { "Cafe" },
            phone = workspace.phone,
            email = currentUserEmail,
            city = workspace.city.ifBlank { "Kathmandu" },
            address = workspace.address,
            currency = workspace.currency.ifBlank { "NPR (Rs.)" },
            subscriptionPlan = "Standard",
            subscriptionStatus = "Active",
            restaurantToken = workspace.restaurantToken,
            googleMapsUrl = workspace.googleMapsUrl
          )
        )
        local = repository.getRestaurantById(insertedId)
      }
      if (workspace.publicBaseUrl.isNotBlank()) {
        QrUrlValidator.validatePublicMenuBaseUrl(workspace.publicBaseUrl).getOrNull()?.let { valid ->
          qrPublicBaseUrl = valid
          uiPrefs.edit().putString("qr_public_base_url", valid).apply()
        }
      }
      local?.let { applyRestaurantToSession(it) }
      attachWorkspaceRealtimeListeners()
      showMessage("Switched to cloud workspace ${workspace.restaurantName}")
    }
  }

  private fun attachWorkspaceRealtimeListeners() {
    val user = _firebaseGoogleUser.value ?: return
    workspaceRealtimeJob?.cancel()
    workspaceRealtimeJob = viewModelScope.launch {
      // 1. Auto-claim any pending staff invites for this verified email
      runCatching {
        cloudSyncRepository.claimInvitesForSignedInUser(user.uid, user.email, user.isEmailVerified)
      }

      // 2. Discover accessible cloud workspaces and resolve role
      val spacesRes = runCatching { cloudSyncRepository.discoverAccessibleWorkspaces(user.uid) }.getOrNull()
      val spaces = spacesRes?.getOrNull().orEmpty()
      accessibleCloudWorkspaces = spaces
      val matchedSpace = spaces.firstOrNull { it.restaurantToken.equals(activeRestaurantToken, ignoreCase = true) }
        ?: spaces.firstOrNull()
      if (matchedSpace != null) {
        cloudWorkspaceRole = if (matchedSpace.ownerUid == user.uid) {
          "Owner"
        } else {
          matchedSpace.memberRoles[user.uid] ?: "Waiter"
        }
      } else {
        cloudWorkspaceRole = "Owner"
      }

      val token = activeRestaurantToken
      if (token.isBlank()) return@launch

      // 3. Real-time Tables sync from Cloud -> Room
      launch {
        cloudSyncRepository.observeWorkspaceTables(token, user.uid).collect { cloudTables ->
          if (cloudTables.isEmpty()) return@collect
          val localTables = repository.getTablesForRestaurant(activeRestaurantId).first()
          for (ct in cloudTables) {
            val match = localTables.firstOrNull {
              (ct.localTableId > 0L && it.id == ct.localTableId) ||
                it.tableNumber.equals(ct.tableNumber, ignoreCase = true)
            }
            if (match != null) {
              if (match.status != ct.status || match.tableName != ct.tableName || match.capacity != ct.capacity || match.area != ct.area) {
                repository.updateTable(
                  match.copy(
                    tableNumber = ct.tableNumber,
                    tableName = ct.tableName,
                    capacity = ct.capacity,
                    area = ct.area,
                    status = ct.status,
                    currentOrderId = ct.currentOrderId
                  )
                )
              }
            } else {
              repository.insertTable(
                TableEntity(
                  restaurantId = activeRestaurantId,
                  tableNumber = ct.tableNumber,
                  tableName = ct.tableName,
                  capacity = ct.capacity,
                  area = ct.area,
                  status = ct.status,
                  currentOrderId = ct.currentOrderId
                )
              )
            }
          }
        }
      }

      // 4. Real-time POS & KDS Orders sync from Cloud -> Room
      launch {
        cloudSyncRepository.observeWorkspacePosOrders(token, user.uid).collect { cloudOrders ->
          if (cloudOrders.isEmpty()) return@collect
          val localOrders = repository.getOrdersForRestaurant(activeRestaurantId).first()
          for (co in cloudOrders) {
            val match = localOrders.firstOrNull {
              (co.localOrderId > 0L && it.id == co.localOrderId) ||
                it.orderNumber.equals(co.orderNumber, ignoreCase = true)
            }
            if (match != null) {
              if (match.status != co.status || match.itemsSummary != co.itemsSummary || match.totalAmount != co.totalAmount) {
                repository.updateOrder(
                  match.copy(
                    orderType = co.orderType,
                    tableName = co.tableName,
                    customerName = co.customerName,
                    itemsSummary = co.itemsSummary,
                    totalAmount = co.totalAmount,
                    discount = co.discount,
                    tax = co.tax,
                    status = co.status,
                    paymentMethod = co.paymentMethod,
                    prepDurationMinutes = co.prepDurationMinutes,
                    isDelayed = co.delayed
                  )
                )
              }
            } else {
              repository.insertOrder(
                OrderEntity(
                  restaurantId = activeRestaurantId,
                  orderNumber = co.orderNumber,
                  orderType = co.orderType,
                  tableName = co.tableName,
                  customerName = co.customerName,
                  itemsSummary = co.itemsSummary,
                  totalAmount = co.totalAmount,
                  discount = co.discount,
                  tax = co.tax,
                  status = co.status,
                  paymentMethod = co.paymentMethod,
                  timestamp = co.timestampMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                  startTime = co.startTimeMillis.takeIf { it > 0L } ?: System.currentTimeMillis(),
                  prepDurationMinutes = co.prepDurationMinutes,
                  isDelayed = co.delayed
                )
              )
            }
          }
        }
      }

      // 5. Real-time Inventory sync from Cloud -> Room
      launch {
        cloudSyncRepository.observeWorkspaceInventory(token, user.uid).collect { cloudInv ->
          if (cloudInv.isEmpty()) return@collect
          val localInv = repository.allInventory.first()
          for (ci in cloudInv) {
            val match = localInv.firstOrNull {
              (ci.localInventoryId > 0L && it.id == ci.localInventoryId) ||
                it.itemName.equals(ci.itemName, ignoreCase = true)
            }
            if (match != null) {
              if (match.currentStock != ci.currentStock || match.minStock != ci.minStock || match.unitPrice != ci.unitPrice) {
                repository.updateInventory(
                  match.copy(
                    itemName = ci.itemName,
                    category = ci.category,
                    currentStock = ci.currentStock,
                    minStock = ci.minStock,
                    unit = ci.unit,
                    unitPrice = ci.unitPrice,
                    supplierName = ci.supplierName,
                    expiryDate = ci.expiryDate
                  )
                )
              }
            } else {
              repository.insertInventory(
                InventoryItemEntity(
                  itemName = ci.itemName,
                  category = ci.category,
                  currentStock = ci.currentStock,
                  minStock = ci.minStock,
                  unit = ci.unit,
                  unitPrice = ci.unitPrice,
                  supplierName = ci.supplierName,
                  expiryDate = ci.expiryDate
                )
              )
            }
          }
        }
      }

      // 6. Privileged Staff Roster sync (Owner / Manager)
      if (cloudWorkspaceRole == "Owner" || cloudWorkspaceRole == "Manager") {
        launch {
          cloudSyncRepository.observeWorkspaceStaff(token, user.uid).collect { cloudStaff ->
            if (cloudStaff.isEmpty()) return@collect
            val localStaff = repository.allStaff.first()
            for (cs in cloudStaff) {
              val match = localStaff.firstOrNull {
                (cs.localStaffId > 0L && it.id == cs.localStaffId) ||
                  (cs.email.isNotBlank() && it.email.equals(cs.email, ignoreCase = true)) ||
                  it.name.equals(cs.name, ignoreCase = true)
              }
              if (match != null) {
                if (match.status != cs.status || match.attendance != cs.attendance || match.role != cs.role || match.salary != cs.salary) {
                  repository.updateStaff(
                    match.copy(
                      name = cs.name,
                      role = cs.role,
                      phone = cs.phone,
                      email = cs.email,
                      status = cs.status,
                      salary = cs.salary,
                      attendance = cs.attendance
                    )
                  )
                }
              } else {
                repository.insertStaff(
                  StaffEntity(
                    name = cs.name,
                    role = cs.role,
                    phone = cs.phone,
                    email = cs.email,
                    status = cs.status,
                    salary = cs.salary,
                    attendance = cs.attendance
                  )
                )
              }
            }
          }
        }
      }

      // 7. Customer Directory & Finance sync (Owner / Manager / Cashier)
      if (cloudWorkspaceRole in listOf("Owner", "Manager", "Cashier")) {
        launch {
          cloudSyncRepository.observeWorkspaceCustomers(token, user.uid).collect { cloudCust ->
            if (cloudCust.isEmpty()) return@collect
            val localCust = repository.allCustomers.first()
            for (cc in cloudCust) {
              val match = localCust.firstOrNull {
                (cc.localCustomerId > 0L && it.id == cc.localCustomerId) ||
                  (cc.phone.isNotBlank() && it.phone == cc.phone) ||
                  it.name.equals(cc.name, ignoreCase = true)
              }
              if (match != null) {
                if (match.totalSpending != cc.totalSpending || match.visitsCount != cc.visitsCount || match.name != cc.name) {
                  repository.updateCustomer(
                    match.copy(
                      name = cc.name,
                      phone = cc.phone,
                      email = cc.email,
                      address = cc.address,
                      totalSpending = cc.totalSpending,
                      visitsCount = cc.visitsCount
                    )
                  )
                }
              } else {
                repository.insertCustomer(
                  CustomerEntity(
                    name = cc.name,
                    phone = cc.phone,
                    email = cc.email,
                    address = cc.address,
                    totalSpending = cc.totalSpending,
                    visitsCount = cc.visitsCount
                  )
                )
              }
            }
          }
        }

        launch {
          cloudSyncRepository.observeWorkspaceTransactions(token, user.uid).collect { cloudTx ->
            if (cloudTx.isEmpty()) return@collect
            val localTx = repository.allTransactions.first()
            for (ctx in cloudTx) {
              val match = localTx.firstOrNull {
                (ctx.localTxId > 0L && it.id == ctx.localTxId) ||
                  (it.title == ctx.title && it.amount == ctx.amount && kotlin.math.abs(it.date - ctx.dateMillis) < 5000L)
              }
              if (match == null) {
                repository.insertTransaction(
                  TransactionEntity(
                    type = ctx.type,
                    title = ctx.title,
                    amount = ctx.amount,
                    paymentMethod = ctx.paymentMethod,
                    date = ctx.dateMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
                  )
                )
              }
            }
          }
        }
      }
    }
  }
}
