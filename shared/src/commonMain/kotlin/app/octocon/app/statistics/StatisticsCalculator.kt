package app.octocon.app.statistics

import app.octocon.app.api.model.GlobalJournalEntry
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.api.model.MyFront
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

enum class StatisticsPeriod(val days: Int?) {
  SEVEN_DAYS(7),
  THIRTY_DAYS(30),
  ALL_TIME(null)
}

data class StatisticsDay(
  val date: LocalDate,
  val frontMillisByAlter: Map<Int, Long>,
  val messagesByAlter: Map<Int, Int>,
  val messageCount: Int,
  val moodAverage: Double?,
  val mealMarked: Boolean
)

data class StatisticsResult(
  val startDate: LocalDate,
  val endDate: LocalDate,
  val days: List<StatisticsDay>,
  val frontMillisByAlter: Map<Int, Long>,
  val messagesByAlter: Map<Int, Int>,
  val messagesByChat: Map<String, Int>,
  val journalEntriesByAlter: Map<Int, Int>,
  val totalMessages: Int,
  val moodByDay: Map<LocalDate, Double>,
  val mostFrequentMood: Int?,
  val mealDays: Set<LocalDate>
)

/**
 * Pure local-data aggregation. Call from Dispatchers.Default for large histories.
 * Simultaneous alters each receive the full overlapping duration.
 */
object StatisticsCalculator {
  fun calculate(
    fronts: List<MyFront>,
    messages: List<MessageEntity>,
    journals: List<GlobalJournalEntry>,
    period: StatisticsPeriod,
    now: Instant,
    zone: TimeZone
  ): StatisticsResult {
    val today = now.toLocalDateTime(zone).date
    val earliest = buildList {
      fronts.forEach { add(it.timeStart.toLocalDateTime(zone).date) }
      messages.forEach { add(Instant.fromEpochMilliseconds(it.createdAt).toLocalDateTime(zone).date) }
      journals.forEach { entry ->
        entry.mealDate?.let(::add)
        entry.moodDate?.let(::add)
      }
    }.minOrNull() ?: today
    val startDate = period.days?.let { today.minus(DatePeriod(days = it - 1)) } ?: earliest
    val endExclusive = today.plus(DatePeriod(days = 1))
    val startMillis = startDate.atStartOfDayIn(zone).toEpochMilliseconds()
    val nowMillis = now.toEpochMilliseconds()
    val endMillis = minOf(endExclusive.atStartOfDayIn(zone).toEpochMilliseconds(), nowMillis)

    val intervalsByAlter = fronts
      .mapNotNull { front ->
        val start = front.timeStart.toEpochMilliseconds().coerceAtLeast(startMillis)
        val end = (front.timeEnd ?: now).toEpochMilliseconds().coerceAtMost(endMillis)
        if (end <= start) null else Triple(front.alterID, start, end)
      }
      .groupBy { it.first }

    val frontByDay = mutableMapOf<LocalDate, MutableMap<Int, Long>>()
    val frontTotals = mutableMapOf<Int, Long>()
    intervalsByAlter.forEach { (alterId, intervals) ->
      val sorted = intervals.sortedBy { it.second }
      var mergedStart: Long? = null
      var mergedEnd = Long.MIN_VALUE
      fun addMerged(start: Long, end: Long) {
        var cursor = start
        while (cursor < end) {
          val date = Instant.fromEpochMilliseconds(cursor).toLocalDateTime(zone).date
          val nextDay = date.plus(DatePeriod(days = 1)).atStartOfDayIn(zone).toEpochMilliseconds()
          val segmentEnd = minOf(end, nextDay)
          val duration = segmentEnd - cursor
          frontByDay.getOrPut(date) { mutableMapOf() }
            .let { it[alterId] = (it[alterId] ?: 0L) + duration }
          frontTotals[alterId] = (frontTotals[alterId] ?: 0L) + duration
          cursor = segmentEnd
        }
      }
      sorted.forEach { (_, start, end) ->
        if (mergedStart == null) {
          mergedStart = start
          mergedEnd = end
        } else if (start <= mergedEnd) {
          mergedEnd = maxOf(mergedEnd, end)
        } else {
          addMerged(mergedStart!!, mergedEnd)
          mergedStart = start
          mergedEnd = end
        }
      }
      if (mergedStart != null) addMerged(mergedStart!!, mergedEnd)
    }

    val messagesByDay = mutableMapOf<LocalDate, MutableMap<Int, Int>>()
    val messagesByChat = mutableMapOf<String, Int>()
    var totalMessages = 0
    messages.forEach { message ->
      val date = Instant.fromEpochMilliseconds(message.createdAt).toLocalDateTime(zone).date
      if (date < startDate || date >= endExclusive || message.createdAt > nowMillis) return@forEach
      messagesByDay.getOrPut(date) { mutableMapOf() }
        .let { it[message.senderAlterId] = (it[message.senderAlterId] ?: 0) + 1 }
      messagesByChat[message.chatId] = (messagesByChat[message.chatId] ?: 0) + 1
      totalMessages++
    }

    val moodsByDay = journals
      .filter { it.mood != null && it.moodDate != null && it.moodDate >= startDate && it.moodDate < endExclusive }
      .groupBy { it.moodDate!! }
      .mapValues { (_, entries) -> entries.mapNotNull { it.mood }.average() }
    val mostFrequentMood = moodsByDay.values
      .map { it.toInt().coerceIn(0, 4) }
      .groupingBy { it }.eachCount()
      .maxWithOrNull(compareBy<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })?.key
    val mealDays = journals.mapNotNull { it.mealDate }
      .filter { it >= startDate && it < endExclusive }.toSet()

    val journalEntriesByAlter = journals
      .filter {
        val date = it.insertedAt.toLocalDateTime(zone).date
        date >= startDate && date < endExclusive
      }
      .flatMap { it.alters.distinct() }
      .groupingBy { it }.eachCount()


    val days = buildList {
      var date = startDate
      while (date < endExclusive) {
        val dailyMessages = messagesByDay[date].orEmpty()
        add(
          StatisticsDay(
            date = date,
            frontMillisByAlter = frontByDay[date].orEmpty(),
            messagesByAlter = dailyMessages,
            messageCount = dailyMessages.values.sum(),
            moodAverage = moodsByDay[date],
            mealMarked = date in mealDays
          )
        )
        date = date.plus(DatePeriod(days = 1))
      }
    }

    return StatisticsResult(
      startDate = startDate,
      endDate = today,
      days = days,
      frontMillisByAlter = frontTotals,
      messagesByAlter = messagesByDay.values.flatMap { it.entries }
        .groupBy({ it.key }, { it.value }).mapValues { it.value.sum() },
      messagesByChat = messagesByChat,
      journalEntriesByAlter = journalEntriesByAlter,
      totalMessages = totalMessages,
      moodByDay = moodsByDay,
      mostFrequentMood = mostFrequentMood,
      mealDays = mealDays
    )
  }
}
