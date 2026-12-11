package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.ElvoraGold
import com.example.ui.theme.ElvoraYellow
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class DayPhase {
  MORNING,
  AFTERNOON,
  EVENING,
  NIGHT
}

data class TimeGreetingInfo(
  val greeting: String,
  val phase: DayPhase,
  val phaseLabel: String,
  val formattedTime: String,
  val timeZoneLabel: String,
  val icon: ImageVector,
  val accentColor: Color
)

object TimeGreetingHelper {

  val NEPAL_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Kathmandu")

  fun resolveDayPhase(hourOfDay: Int): DayPhase {
    val normalizedHour = ((hourOfDay % 24) + 24) % 24
    return when (normalizedHour) {
      in 5..11 -> DayPhase.MORNING
      in 12..16 -> DayPhase.AFTERNOON
      in 17..21 -> DayPhase.EVENING
      else -> DayPhase.NIGHT
    }
  }

  fun greetingForHour(hourOfDay: Int): String {
    return when (resolveDayPhase(hourOfDay)) {
      DayPhase.MORNING -> "Good Morning"
      DayPhase.AFTERNOON -> "Good Afternoon"
      DayPhase.EVENING -> "Good Evening"
      DayPhase.NIGHT -> "Good Night"
    }
  }

  fun phaseLabelForHour(hourOfDay: Int): String {
    return when (resolveDayPhase(hourOfDay)) {
      DayPhase.MORNING -> "Morning"
      DayPhase.AFTERNOON -> "Afternoon"
      DayPhase.EVENING -> "Evening"
      DayPhase.NIGHT -> "Night"
    }
  }

  fun iconForPhase(phase: DayPhase): ImageVector {
    return when (phase) {
      DayPhase.MORNING -> Icons.Default.WbSunny
      DayPhase.AFTERNOON -> Icons.Default.LightMode
      DayPhase.EVENING -> Icons.Default.NightsStay
      DayPhase.NIGHT -> Icons.Default.Bedtime
    }
  }

  fun accentColorForPhase(phase: DayPhase): Color {
    return when (phase) {
      DayPhase.MORNING -> ElvoraYellow
      DayPhase.AFTERNOON -> ElvoraGold
      DayPhase.EVENING -> Color(0xFFF59E0B)
      DayPhase.NIGHT -> Color(0xFF93C5FD)
    }
  }

  fun millisUntilNextMinute(timeMillis: Long): Long {
    val remainder = timeMillis % 60_000L
    return (60_000L - remainder + 50L).coerceIn(250L, 60_050L)
  }

  fun fromTimestamp(
    timeMillis: Long,
    calendar: Calendar = Calendar.getInstance(NEPAL_TIME_ZONE),
    locale: Locale = Locale.getDefault()
  ): TimeGreetingInfo {
    val nepalCal = Calendar.getInstance(NEPAL_TIME_ZONE).apply {
      timeInMillis = timeMillis
    }
    val hour = nepalCal.get(Calendar.HOUR_OF_DAY)
    val phase = resolveDayPhase(hour)
    val formatter = SimpleDateFormat("h:mm a", locale).apply {
      timeZone = NEPAL_TIME_ZONE
    }
    return TimeGreetingInfo(
      greeting = greetingForHour(hour),
      phase = phase,
      phaseLabel = phaseLabelForHour(hour),
      formattedTime = formatter.format(Date(timeMillis)),
      timeZoneLabel = "NPT (UTC+5:45)",
      icon = iconForPhase(phase),
      accentColor = accentColorForPhase(phase)
    )
  }
}

@Composable
fun rememberLiveTimeGreeting(): TimeGreetingInfo {
  var currentTimeMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val lifecycleOwner = LocalLifecycleOwner.current

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        currentTimeMillis = System.currentTimeMillis()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  LaunchedEffect(Unit) {
    while (true) {
      val now = System.currentTimeMillis()
      currentTimeMillis = now
      delay(TimeGreetingHelper.millisUntilNextMinute(now))
    }
  }

  return remember(currentTimeMillis / 60_000L) {
    TimeGreetingHelper.fromTimestamp(currentTimeMillis)
  }
}
