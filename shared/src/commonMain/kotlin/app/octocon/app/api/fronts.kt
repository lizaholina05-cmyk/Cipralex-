package app.octocon.app.api

import app.octocon.app.api.model.MyFront
import app.octocon.app.ui.compose.screens.main.hometabs.FrontHistoryItem
import app.octocon.app.ui.compose.screens.main.hometabs.FrontHistoryTimeType
import app.octocon.app.utils.monthDays
import kotlinx.datetime.Month
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime

fun clusterFrontData(
  fronts: List<MyFront>,
  includeMonth: Int,
  includeYear: Int? = null
): List<Pair<Triple<Int, Month, Int>, MutableList<FrontHistoryItem>>> {
  val map = mutableMapOf<Triple<Int, Month, Int>, MutableList<FrontHistoryItem>>()
  val zone = TimeZone.currentSystemDefault()
  val now = kotlin.time.Clock.System.now()
  fronts.sortedByDescending { it.timeStart }.forEach { front ->
    val start = front.timeStart.toLocalDateTime(zone)
    val end = (front.timeEnd ?: now).toLocalDateTime(zone)
    if (end < start) return@forEach
    var year = start.year
    var month = start.month
    var day = start.dayOfMonth
    while (true) {
      if (month.number == includeMonth && (includeYear == null || year == includeYear)) {
        val key = Triple(day, month, year)
        val type = when {
          start.year == end.year && start.month == end.month && start.dayOfMonth == end.dayOfMonth -> FrontHistoryTimeType.PARTIAL
          year == start.year && month == start.month && day == start.dayOfMonth -> FrontHistoryTimeType.INFINITIVE_END
          year == end.year && month == end.month && day == end.dayOfMonth -> FrontHistoryTimeType.INFINITIVE_START
          else -> FrontHistoryTimeType.ALL_DAY
        }
        map.getOrPut(key) { mutableListOf() }.add(
          FrontHistoryItem(front.id, front.alterID, front.comment, start, end, type, front.timeEnd == null)
        )
      }
      if (year == end.year && month == end.month && day == end.dayOfMonth) break
      day += 1
      if (day > monthDays(year, month)) {
        day = 1
        month = Month.entries[(month.ordinal + 1) % 12]
        if (month == Month.JANUARY) year += 1
      }
    }
  }
  return map.map { (day, items) ->
    day to items.sortedWith(
      compareByDescending<FrontHistoryItem> { it.isActive }
        .thenByDescending { it.timeStarted }
    ).toMutableList()
  }.sortedWith(compareBy({ it.first.third }, { it.first.second }, { it.first.first })).reversed()
}
