package com.example

import com.example.util.DayPhase
import com.example.util.TimeGreetingHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class TimeGreetingUnitTest {

  @Test
  fun `greeting transitions automatically across all 24 hours`() {
    for (hour in 0..23) {
      val greeting = TimeGreetingHelper.greetingForHour(hour)
      val phase = TimeGreetingHelper.resolveDayPhase(hour)
      when (hour) {
        in 5..11 -> {
          assertEquals("Hour $hour should be Good Morning", "Good Morning", greeting)
          assertEquals(DayPhase.MORNING, phase)
        }
        in 12..16 -> {
          assertEquals("Hour $hour should be Good Afternoon", "Good Afternoon", greeting)
          assertEquals(DayPhase.AFTERNOON, phase)
        }
        in 17..21 -> {
          assertEquals("Hour $hour should be Good Evening", "Good Evening", greeting)
          assertEquals(DayPhase.EVENING, phase)
        }
        else -> {
          assertEquals("Hour $hour should be Good Night", "Good Night", greeting)
          assertEquals(DayPhase.NIGHT, phase)
        }
      }
    }
  }

  @Test
  fun `fromTimestamp formats morning and evening times cleanly`() {
    val tz = TimeZone.getTimeZone("Asia/Kathmandu")
    val cal = Calendar.getInstance(tz).apply {
      set(2026, Calendar.DECEMBER, 11, 8, 15, 0)
      set(Calendar.MILLISECOND, 0)
    }
    val morningInfo = TimeGreetingHelper.fromTimestamp(cal.timeInMillis, Calendar.getInstance(tz), Locale.US)
    assertEquals("Good Morning", morningInfo.greeting)
    assertEquals(DayPhase.MORNING, morningInfo.phase)
    assertEquals("8:15 AM", morningInfo.formattedTime)

    cal.set(Calendar.HOUR_OF_DAY, 19)
    cal.set(Calendar.MINUTE, 45)
    val eveningInfo = TimeGreetingHelper.fromTimestamp(cal.timeInMillis, Calendar.getInstance(tz), Locale.US)
    assertEquals("Good Evening", eveningInfo.greeting)
    assertEquals(DayPhase.EVENING, eveningInfo.phase)
    assertEquals("7:45 PM", eveningInfo.formattedTime)
  }

  @Test
  fun `millisUntilNextMinute targets next minute boundary`() {
    val at10Sec = 1_700_000_000_000L + 10_000L // :10 past minute
    val delayMs = TimeGreetingHelper.millisUntilNextMinute(at10Sec)
    assertTrue(delayMs in 250L..60_050L)
  }
}
