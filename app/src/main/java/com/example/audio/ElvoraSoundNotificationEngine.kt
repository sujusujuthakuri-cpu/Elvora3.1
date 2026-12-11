package com.example.audio

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Handler
import android.os.Looper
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
  val announceCustomerScreen: Boolean = true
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

object ProfessionalVoiceAnnouncementFormatter {

  private val englishNumberWords = mapOf(
    1 to "one", 2 to "two", 3 to "three", 4 to "four", 5 to "five",
    6 to "six", 7 to "seven", 8 to "eight", 9 to "nine", 10 to "ten",
    11 to "eleven", 12 to "twelve", 13 to "thirteen", 14 to "fourteen", 15 to "fifteen",
    16 to "sixteen", 17 to "seventeen", 18 to "eighteen", 19 to "nineteen", 20 to "twenty"
  )

  private val nepaliDigits = charArrayOf('०', '१', '२', '३', '४', '५', '६', '७', '८', '९')

  fun toDevanagariDigits(value: String): String {
    return buildString {
      for (ch in value) {
        if (ch in '0'..'9') append(nepaliDigits[ch - '0']) else append(ch)
      }
    }
  }

  fun formatTablePhrase(tableNumber: String, orderType: String): String {
    val clean = tableNumber.trim()
    val upper = clean.uppercase()
    return when {
      upper.contains("TAKEAWAY") || orderType.equals("Takeaway", ignoreCase = true) -> "Takeaway Counter"
      upper.contains("COUNTER") || orderType.equals("Counter", ignoreCase = true) -> "Self-Order Counter"
      upper.contains("DELIVERY") || orderType.equals("Delivery", ignoreCase = true) -> "Delivery Desk"
      else -> {
        val numberPart = Regex("(\\d+)").find(clean)?.groupValues?.get(1)
        val spokenNum = numberPart?.toIntOrNull()?.toString() ?: clean
        "Table $spokenNum"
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
      announceCustomerScreen = prefs.getBoolean("announce_customer_screen", true)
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
      if (!isShutdown) ensureStreamVolumeUnmuted()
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
    } catch (_: Exception) {
    }
  }

  fun playNewOrderSound(tableNumber: String = "", settings: SoundSettingsState = currentSettings) {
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

  fun playOrderCompletedSound(tableNumber: String = "", settings: SoundSettingsState = currentSettings) {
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
      latch.await(8L, TimeUnit.SECONDS)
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
              .setUsage(AudioAttributes.USAGE_MEDIA)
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
