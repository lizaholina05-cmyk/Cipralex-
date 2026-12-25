package app.octocon.app.utils

import app.octocon.app.api.model.MyFront
import kotlin.time.Instant
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/**
 * Deterministic local fixtures used by the debug tools and JVM tests.
 * No generated fixture is sent to a service.
 */
object DebugTestDataFactory {
  val colors = listOf(
    "#E57373", "#BA68C8", "#7986CB", "#4FC3F7",
    "#4DB6AC", "#81C784", "#DCE775", "#FFB74D"
  )

  fun frontIntervals(alterIds: List<Int>, days: Int, startEpochMillis: Long, nowEpochMillis: Long = Long.MAX_VALUE): List<MyFront> {
    require(alterIds.size >= 3)
    require(days == 7 || days == 30)
    val ids = alterIds.take(3)
    val zone = TimeZone.currentSystemDefault()
    val startDate = Instant.fromEpochMilliseconds(startEpochMillis).toLocalDateTime(zone).date
    val now = nowEpochMillis
    return buildList {
      repeat(days) { dayIndex ->
        val date = startDate.plus(DatePeriod(days = dayIndex))
        val dayStart = date.atStartOfDayIn(zone).toEpochMilliseconds()
        val dayEnd = date.plus(DatePeriod(days = 1)).atStartOfDayIn(zone).toEpochMilliseconds()
        repeat(3) { slot ->
          val seed = dayIndex * 17 + slot * 31
          // Keep each interval within the test's four-hour limit, while assigning
          // exactly one interval to each alter every day.
          val duration = (90 + ((seed * 37 + 83) % 151)) * 60_000L
          val minute = when (slot) {
            0 -> 7 * 60 + seed % 25
            1 -> 12 * 60 + seed % 25
            else -> 17 * 60 + seed % 25
          }
          var start = (dayStart + minute * 60_000L).coerceAtMost(dayEnd - 60_000L)
          var end = (start + duration).coerceAtMost(dayEnd)
          if (dayEnd > now && dayStart <= now) {
            val hoursAgo = (8 - slot * 3).coerceAtLeast(1)
            start = (now - hoursAgo * 60 * 60 * 1000L).coerceAtLeast(dayStart)
            end = minOf(start + duration, now, dayEnd)
            if (end <= start) {
              start = (now - duration).coerceAtLeast(dayStart)
              end = now
            }
          }
          add(MyFront(
            id = "debug-front-$days-$dayIndex-$slot",
            alterID = ids[slot],
            timeStart = Instant.fromEpochMilliseconds(start),
            timeEnd = Instant.fromEpochMilliseconds(end),
            userID = "local-guest"
          ))
        }
      }
    }
  }
}
