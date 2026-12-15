package com.example.audio

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class SoundSettingsState(
  val soundSystemEnabled: Boolean = true,
  val newOrderSoundEnabled: Boolean = true,
  val completedOrderSoundEnabled: Boolean = true,
  val newOrderChimeStyle: String = "Sweet Himalayan Chime",
  val completedOrderChimeStyle: String = "Warm Completion Bell",
  val volumePercent: Int = 95,
  val announceCustomerScreen: Boolean = true,
  val systemNotificationEnabled: Boolean = true
)

data class SoundNotificationHistoryItem(
  val id: String = UUID.randomUUID().toString(),
  val eventType: String, // "New Order" or "Order Completed"
  val orderNumber: String,
  val tableNumber: String,
  val itemsSummary: String,
  val status: String,
  val timestamp: Long = System.currentTimeMillis()
)

data class ActiveOrderNotification(
  val id: String = UUID.randomUUID().toString(),
  val eventType: String, // "New Order" or "Order Completed"
  val tableNumber: String,
  val orderNumber: String,
  val summary: String,
  val timestamp: Long = System.currentTimeMillis()
)

object OrderNotificationFormatter {

  fun formatTablePhrase(tableNumber: String, orderType: String = "Dine-in"): String {
    val clean = tableNumber.trim()
    val upper = clean.uppercase()
    return when {
      upper.contains("TAKEAWAY") || orderType.equals("Takeaway", ignoreCase = true) -> "Takeaway Counter"
      upper.contains("COUNTER") || orderType.equals("Counter", ignoreCase = true) -> "Self-Order Counter"
      upper.contains("DELIVERY") || orderType.equals("Delivery", ignoreCase = true) -> "Delivery Desk"
      clean.isBlank() -> "Counter"
      else -> {
        val numberPart = Regex("(\\d+)").find(clean)?.groupValues?.get(1)
        val tableNum = numberPart?.toIntOrNull()?.toString() ?: clean
        "Table $tableNum"
      }
    }
  }

  fun parseItemsSummary(summary: String): List<Pair<Int, String>> {
    if (summary.isBlank()) return emptyList()
    return summary.split(",")
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .mapNotNull { token ->
        val cleanToken = token.substringBefore("[").trim()
        val match = Regex("^(\\d+)\\s*[xX×]\\s*(.+)$").find(cleanToken)
        if (match != null) {
          val qty = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: 1
          val name = match.groupValues[2].trim()
          qty to name
        } else if (cleanToken.isNotBlank()) {
          1 to cleanToken
        } else {
          null
        }
      }
  }

  fun formatItemsForDisplay(items: List<Pair<Int, String>>): String {
    if (items.isEmpty()) return "Order Items"
    return items.joinToString(", ") { "${it.first}x ${it.second}" }
  }

  fun formatNotificationTitle(
    isCompletion: Boolean,
    tableNumber: String,
    orderNumber: String
  ): String {
    val cleanTable = tableNumber.trim().ifBlank { "Counter" }
    return if (isCompletion) {
      "ELVORA • Order Ready ($cleanTable • $orderNumber)"
    } else {
      "ELVORA • New Order ($cleanTable • $orderNumber)"
    }
  }

  fun formatNotificationBody(
    isCompletion: Boolean,
    tableNumber: String,
    itemsSummary: String
  ): String {
    val cleanTable = tableNumber.trim().ifBlank { "Counter" }
    val cleanItems = itemsSummary.trim().ifBlank { "Order items ready for review" }
    return if (isCompletion) {
      "$cleanTable ready: $cleanItems"
    } else {
      "$cleanTable ordered: $cleanItems"
    }
  }
}

object ElvoraSystemNotificationHelper {
  const val CHANNEL_ID = "elvora_order_alerts"
  private const val CHANNEL_NAME = "ELVORA Order Alerts"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    try {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
      if (manager.getNotificationChannel(CHANNEL_ID) != null) return
      val chimeUri = Uri.parse("android.resource://${context.packageName}/${R.raw.elvora_chime_sweet}")
      val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
      val channel = NotificationChannel(
        CHANNEL_ID,
        CHANNEL_NAME,
        NotificationManager.IMPORTANCE_HIGH
      ).apply {
        description = "Instant chime & food alerts for incoming table and POS orders"
        enableVibration(true)
        setSound(chimeUri, attrs)
      }
      manager.createNotificationChannel(channel)
    } catch (_: Throwable) {
    }
  }

  fun postOrderNotification(
    context: Context,
    eventType: String,
    tableNumber: String,
    orderNumber: String,
    itemsSummary: String,
    settings: SoundSettingsState
  ) {
    if (!settings.systemNotificationEnabled) return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val granted = ContextCompat.checkSelfPermission(
          context,
          Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return
      }

      ensureChannel(context)

      val cleanTable = tableNumber.trim().ifBlank { "Counter" }
      val cleanItems = itemsSummary.trim().ifBlank { "Order items ready for review" }
      val isCompletion = eventType.contains("Completed", ignoreCase = true)
      val title = OrderNotificationFormatter.formatNotificationTitle(isCompletion, cleanTable, orderNumber)
      val body = OrderNotificationFormatter.formatNotificationBody(isCompletion, cleanTable, cleanItems)

      val logoBitmap = try {
        BitmapFactory.decodeResource(context.resources, R.drawable.ic_elvora_logo)
      } catch (_: Throwable) {
        null
      }

      val launchIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val pendingIntent = PendingIntent.getActivity(
        context,
        orderNumber.hashCode(),
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val builder = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(
          NotificationCompat.BigTextStyle()
            .setBigContentTitle(title)
            .bigText("Table: $cleanTable\nOrder: $orderNumber\nFood Ordered: $cleanItems")
        )
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)

      if (logoBitmap != null) {
        builder.setLargeIcon(logoBitmap)
      }

      if (settings.soundSystemEnabled && settings.volumePercent > 0) {
        builder.setDefaults(NotificationCompat.DEFAULT_VIBRATE)
      }

      val notificationId = (orderNumber + eventType).hashCode()
      NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    } catch (_: Throwable) {
    }
  }
}

class SoundSettingsPreferences(context: Context) {
  private val prefs: SharedPreferences =
    context.applicationContext.getSharedPreferences("elvora_sound_settings", Context.MODE_PRIVATE)

  fun load(): SoundSettingsState {
    return SoundSettingsState(
      soundSystemEnabled = prefs.getBoolean("sound_system_enabled", true),
      newOrderSoundEnabled = prefs.getBoolean("new_order_sound_enabled", true),
      completedOrderSoundEnabled = prefs.getBoolean("completed_order_sound_enabled", true),
      newOrderChimeStyle = prefs.getString("new_order_chime_style", "Sweet Himalayan Chime")
        ?: "Sweet Himalayan Chime",
      completedOrderChimeStyle = prefs.getString("completed_order_chime_style", "Warm Completion Bell")
        ?: "Warm Completion Bell",
      volumePercent = prefs.getInt("volume_percent", 95).coerceIn(0, 100),
      announceCustomerScreen = prefs.getBoolean("announce_customer_screen", true),
      systemNotificationEnabled = prefs.getBoolean("system_notification_enabled", true)
    )
  }

  fun save(state: SoundSettingsState) {
    prefs.edit()
      .putBoolean("sound_system_enabled", state.soundSystemEnabled)
      .putBoolean("new_order_sound_enabled", state.newOrderSoundEnabled)
      .putBoolean("completed_order_sound_enabled", state.completedOrderSoundEnabled)
      .putString("new_order_chime_style", state.newOrderChimeStyle)
      .putString("completed_order_chime_style", state.completedOrderChimeStyle)
      .putInt("volume_percent", state.volumePercent.coerceIn(0, 100))
      .putBoolean("announce_customer_screen", state.announceCustomerScreen)
      .putBoolean("system_notification_enabled", state.systemNotificationEnabled)
      .apply()
  }
}

class ElvoraSoundNotificationEngine(context: Context) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private val queueExecutor = Executors.newSingleThreadExecutor()
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

  @Volatile private var isShutdown = false
  @Volatile private var currentSettings = SoundSettingsState()

  init {
    queueExecutor.execute {
      try {
        if (!isShutdown) {
          ensureStreamVolumeUnmuted()
          ElvoraSystemNotificationHelper.ensureChannel(appContext)
        }
      } catch (_: Throwable) {
      }
    }
  }

  fun updateSettings(settings: SoundSettingsState) {
    currentSettings = settings
  }

  fun unlockAudio(): Boolean {
    queueExecutor.execute {
      if (isShutdown) return@execute
      ensureStreamVolumeUnmuted()
      val focus = requestTransientMediaFocus()
      try {
        playChime(isCompletion = false, settings = currentSettings)
      } finally {
        abandonMediaFocus(focus)
      }
    }
    return true
  }

  private fun ensureStreamVolumeUnmuted() {
    val am = audioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
      }
      val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
      val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
      if (curVol <= 1) {
        val target = (maxVol * 0.90f).toInt().coerceAtLeast(1)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
      }
    } catch (_: Throwable) {
    }
  }

  fun playNewOrderSound(
    tableNumber: String = "",
    orderType: String = "Dine-in",
    itemsSummary: String = "",
    settings: SoundSettingsState = currentSettings
  ) {
    currentSettings = settings
    if (!settings.soundSystemEnabled || !settings.newOrderSoundEnabled || settings.volumePercent <= 0) return
    queueExecutor.execute {
      if (isShutdown) return@execute
      ensureStreamVolumeUnmuted()
      val focus = requestTransientMediaFocus()
      try {
        playChime(isCompletion = false, settings = settings)
      } finally {
        abandonMediaFocus(focus)
      }
    }
  }

  fun playOrderCompletedSound(
    tableNumber: String = "",
    orderType: String = "Dine-in",
    itemsSummary: String = "",
    settings: SoundSettingsState = currentSettings
  ) {
    currentSettings = settings
    if (!settings.soundSystemEnabled || !settings.completedOrderSoundEnabled || settings.volumePercent <= 0) return
    queueExecutor.execute {
      if (isShutdown) return@execute
      ensureStreamVolumeUnmuted()
      val focus = requestTransientMediaFocus()
      try {
        playChime(isCompletion = true, settings = settings)
      } finally {
        abandonMediaFocus(focus)
      }
    }
  }

  private fun playRawResource(resId: Int, volumeGain: Float): Boolean {
    val latch = CountDownLatch(1)
    var success = false
    mainHandler.post {
      try {
        ensureStreamVolumeUnmuted()
        val mp = MediaPlayer.create(appContext, resId)
        if (mp != null) {
          val vol = volumeGain.coerceIn(0.1f, 1.0f)
          mp.setVolume(vol, vol)
          mp.setOnCompletionListener { player ->
            try { player.release() } catch (_: Exception) {}
            latch.countDown()
          }
          mp.setOnErrorListener { player, _, _ ->
            try { player.release() } catch (_: Exception) {}
            latch.countDown()
            true
          }
          mp.start()
          success = true
        } else {
          latch.countDown()
        }
      } catch (_: Exception) {
        latch.countDown()
      }
    }
    try {
      latch.await(6L, TimeUnit.SECONDS)
    } catch (_: InterruptedException) {
    }
    return success
  }

  fun playChime(isCompletion: Boolean, settings: SoundSettingsState) {
    val style = if (isCompletion) settings.completedOrderChimeStyle else settings.newOrderChimeStyle
    if (settings.volumePercent <= 0) return

    val chimeRes = when {
      !isCompletion && style == "Sweet Himalayan Chime" -> R.raw.elvora_chime_sweet
      !isCompletion && style == "Crisp Double Bell" -> R.raw.elvora_chime_bell
      !isCompletion -> R.raw.elvora_chime_sweet
      isCompletion && style == "Warm Completion Bell" -> R.raw.elvora_chime_completed
      isCompletion && style == "Success Triad Bell" -> R.raw.elvora_chime_completed
      else -> R.raw.elvora_chime_completed
    }

    val vol = (settings.volumePercent / 100f).coerceIn(0.1f, 1.0f)
    playRawResource(chimeRes, vol)
  }

  private fun requestTransientMediaFocus(): AudioFocusRequest? {
    val am = audioManager ?: return null
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_NOTIFICATION)
              .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
              .build()
          )
          .build()
        am.requestAudioFocus(req)
        req
      } else {
        @Suppress("DEPRECATION")
        am.requestAudioFocus(
          null,
          AudioManager.STREAM_MUSIC,
          AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
        )
        null
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun abandonMediaFocus(req: AudioFocusRequest?) {
    val am = audioManager ?: return
    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && req != null) {
        am.abandonAudioFocusRequest(req)
      }
    } catch (_: Exception) {
    }
  }

  fun shutdown() {
    isShutdown = true
    try {
      queueExecutor.shutdownNow()
    } catch (_: Exception) {
    }
  }
}
