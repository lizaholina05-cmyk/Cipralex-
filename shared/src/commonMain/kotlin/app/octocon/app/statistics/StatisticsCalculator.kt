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
  val moodValue: Int?,
  val mealMarked: Boolean
)

data class StatisticsResult(
  val startDate: LocalDate,
  val endDate: LocalDate,
  val days: List<StatisticsDay>,
  val frontMillisByAlter: Map<Int, Long>,
  val sharedFrontMillisByAlter: Map<Int, Long>,
  val messagesByAlter: Map<Int, Int>,
  val messagesByChat: Map<String, Int>,
  val journalEntriesByAlter: Map<Int, Int>,
  val totalMessages: Int,
  val moodByDay: Map<LocalDate, Int>,
  val moodByMonth: Map<String, Int>,
  val mostFrequentMood: Int?,
  val moodEntryCount: Int,
  val mealDays: Set<LocalDate>
)

/**
 * Pure local-data aggregation. Call from Dispatchers.Default for large histories.
 * Raw front totals retain full time per alter; shared totals divide each simultaneous segment equally.
 */
object StatisticsCalculator {
  /** Integer percentages using the largest-remainder method; non-zero shares may round to 0. */
  fun roundedSharePercentages(shares: Map<Int, Long>): Map<Int, Int> {
    val positive = shares.filterValues { it > 0L }
    val total = positive.values.sum()
    if (total <= 0L) return emptyMap()
    val exact = positive.mapValues { (_, value) -> value.toDouble() * 100.0 / total.toDouble() }
    val floors = exact.mapValues { (_, value) -> kotlin.math.floor(value).toInt() }
    var remaining = 100 - floors.values.sum()
    val order = exact.entries.sortedWith(
      compareByDescending<Map.Entry<Int, Double>> { it.value - kotlin.math.floor(it.value) }
        .thenBy { it.key }
    )
    val result = floors.toMutableMap()
    order.take(remaining.coerceAtLeast(0)).forEach { result[it.key] = (result[it.key] ?: 0) + 1 }
    return result
  }

  fun calculate(
    fronts: List<MyFront>,
    messages: List<MessageEntity>,
    journals: List<GlobalJournalEntry>,
    period: StatisticsPeriod,
    now: Instant,
    zone: TimeZone,
    resetAt: Instant? = null,
    existingAlterIds: Set<Int>? = null
  ): StatisticsResult {
    // null means the alter list has not loaded yet; never interpret that as all alters deleted.
    val validFronts = if (existingAlterIds == null) fronts else fronts.filter { it.alterID in existingAlterIds }
    val validMessages = if (existingAlterIds == null) messages else messages.filter { it.senderAlterId in existingAlterIds }
    val today = now.toLocalDateTime(zone).date
    val resetMillis = resetAt?.toEpochMilliseconds()
    val resetDate = resetAt?.toLocalDateTime(zone)?.date
    val nowMillis = now.toEpochMilliseconds()

    val earliestCandidates = buildList {
      validFronts.forEach { front ->
        val start = maxOf(front.timeStart.toEpochMilliseconds(), resetMillis ?: Long.MIN_VALUE)
        if (start <= nowMillis) add(Instant.fromEpochMilliseconds(start).toLocalDateTime(zone).date)
      }
      validMessages.forEach { message ->
        if (message.createdAt <= nowMillis && (resetMillis == null || message.createdAt >= resetMillis)) {
          add(Instant.fromEpochMilliseconds(message.createdAt).toLocalDateTime(zone).date)
        }
      }
      journals.forEach { entry ->
        entry.mealDate?.takeIf { resetDate == null || it >= resetDate }?.let(::add)
        entry.moodDate?.takeIf { resetDate == null || it >= resetDate }?.let(::add)
        val inserted = entry.insertedAt.toLocalDateTime(zone).date
        if (resetMillis == null || entry.insertedAt.toEpochMilliseconds() >= resetMillis) add(inserted)
      }
    }
    val earliest = earliestCandidates.minOrNull() ?: (resetDate ?: today)
    val twelveMonthsAgo = today.minus(DatePeriod(months = 12))
    val allTimeStart = maxOf(maxOf(earliest, twelveMonthsAgo), resetDate ?: LocalDate(1, 1, 1))
    val startDate = period.days?.let { today.minus(DatePeriod(days = it - 1)) } ?: allTimeStart
    val effectiveStartDate = if (period == StatisticsPeriod.ALL_TIME) maxOf(startDate, resetDate ?: LocalDate(1, 1, 1)) else startDate
    val endExclusive = today.plus(DatePeriod(days = 1))
    val startMillis = maxOf(effectiveStartDate.atStartOfDayIn(zone).toEpochMilliseconds(), resetMillis ?: Long.MIN_VALUE)
    val endMillis = minOf(endExclusive.atStartOfDayIn(zone).toEpochMilliseconds(), nowMillis)

    val intervalsByAlter = validFronts.mapNotNull { front ->
      val start = maxOf(front.timeStart.toEpochMilliseconds(), startMillis, resetMillis ?: Long.MIN_VALUE)
      val end = (front.timeEnd ?: now).toEpochMilliseconds().coerceAtMost(endMillis)
      if (end <= start) null else Triple(front.alterID, start, end)
    }.groupBy { it.first }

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

    // Split the timeline at every interval boundary and divide each segment equally
    // between distinct alters active for that whole segment.
    val allIntervals = intervalsByAlter.values.flatten()
    val boundaries = allIntervals.flatMap { listOf(it.second, it.third) }.distinct().sorted()
    val sharedFrontTotals = mutableMapOf<Int, Long>()
    boundaries.zipWithNext().forEach { (segmentStart, segmentEnd) ->
      val duration = segmentEnd - segmentStart
      if (duration <= 0L) return@forEach
      val activeAlters = intervalsByAlter.filterValues { intervals ->
        intervals.any { it.second <= segmentStart && it.third >= segmentEnd }
      }.keys.sorted()
      if (activeAlters.isEmpty()) return@forEach
      val baseShare = duration / activeAlters.size
      var remainder = duration % activeAlters.size
      activeAlters.forEach { alterId ->
        val share = baseShare + if (remainder-- > 0L) 1L else 0L
        sharedFrontTotals[alterId] = (sharedFrontTotals[alterId] ?: 0L) + share
      }
    }

    val messagesByDay = mutableMapOf<LocalDate, MutableMap<Int, Int>>()
    val messagesByChat = mutableMapOf<String, Int>()
    var totalMessages = 0
    validMessages.forEach { message ->
      if (message.createdAt < startMillis || message.createdAt > nowMillis ||
        (resetMillis != null && message.createdAt < resetMillis)) return@forEach
      val date = Instant.fromEpochMilliseconds(message.createdAt).toLocalDateTime(zone).date
      if (date < effectiveStartDate || date >= endExclusive) return@forEach
      messagesByDay.getOrPut(date) { mutableMapOf() }
        .let { it[message.senderAlterId] = (it[message.senderAlterId] ?: 0) + 1 }
      messagesByChat[message.chatId] = (messagesByChat[message.chatId] ?: 0) + 1
      totalMessages++
    }

    val validMoodEntries = journals.filter { entry ->
      entry.mood != null && entry.moodDate != null &&
        entry.moodDate!! >= effectiveStartDate && entry.moodDate!! < endExclusive &&
        (resetDate == null || entry.moodDate!! >= resetDate) &&
        (resetMillis == null || entry.insertedAt.toEpochMilliseconds() >= resetMillis)
    }
    fun mostFrequentMood(entries: List<GlobalJournalEntry>): Int? {
      if (entries.isEmpty()) return null
      val counts = entries.mapNotNull { it.mood?.toInt()?.coerceIn(0, 4) }.groupingBy { it }.eachCount()
      val maxCount = counts.values.maxOrNull() ?: return null
      val latestEntryByMood = entries
        .filter { it.mood != null }
        .groupBy { it.mood!!.toInt().coerceIn(0, 4) }
        .mapValues { (_, moodEntries) ->
          moodEntries.maxWithOrNull(compareBy<GlobalJournalEntry> { it.moodDate!! }.thenBy { it.updatedAt })!!
        }
      val tiedMoods = counts.filterValues { it == maxCount }.keys
      return tiedMoods.maxWithOrNull(
        compareBy<Int> { latestEntryByMood[it]!!.moodDate!! }
          .thenBy { latestEntryByMood[it]!!.updatedAt }
      )
    }
    val moodsByDay = validMoodEntries.groupBy { it.moodDate!! }
      .mapValues { (_, entries) -> mostFrequentMood(entries)!! }
    val moodsByMonth = validMoodEntries.groupBy { it.moodDate!!.toString().take(7) }
      .mapValues { (_, entries) -> mostFrequentMood(entries)!! }
    val mostFrequentMood = mostFrequentMood(validMoodEntries)
    val mealDays = journals.filter { entry ->
      val date = entry.mealDate
      date != null && date >= effectiveStartDate && date < endExclusive &&
        (resetDate == null || date >= resetDate) &&
        (resetMillis == null || entry.insertedAt.toEpochMilliseconds() >= resetMillis)
    }.mapNotNull { it.mealDate }.toSet()

    val journalEntriesByAlter = journals.filter {
      val insertedMillis = it.insertedAt.toEpochMilliseconds()
      val date = it.insertedAt.toLocalDateTime(zone).date
      insertedMillis >= startMillis && insertedMillis <= nowMillis &&
        date >= effectiveStartDate && date < endExclusive &&
        (resetMillis == null || insertedMillis >= resetMillis)
    }.flatMap { entry ->
      entry.alters.distinct().filter { existingAlterIds == null || it in existingAlterIds }
    }.groupingBy { it }.eachCount()

    val days = buildList {
      var date = effectiveStartDate
      while (date < endExclusive) {
        val dailyMessages = messagesByDay[date].orEmpty()
        add(StatisticsDay(
          date = date,
          frontMillisByAlter = frontByDay[date].orEmpty(),
          messagesByAlter = dailyMessages,
          messageCount = dailyMessages.values.sum(),
          moodValue = moodsByDay[date],
          mealMarked = date in mealDays
        ))
        date = date.plus(DatePeriod(days = 1))
      }
    }

    return StatisticsResult(
      startDate = effectiveStartDate,
      endDate = today,
      days = days,
      frontMillisByAlter = frontTotals,
      sharedFrontMillisByAlter = sharedFrontTotals,
      messagesByAlter = messagesByDay.values.flatMap { it.entries }
        .groupBy({ it.key }, { it.value }).mapValues { it.value.sum() },
      messagesByChat = messagesByChat,
      journalEntriesByAlter = journalEntriesByAlter,
      totalMessages = totalMessages,
      moodByDay = moodsByDay,
      moodByMonth = moodsByMonth,
      mostFrequentMood = mostFrequentMood,
      moodEntryCount = validMoodEntries.size,
      mealDays = mealDays
    )
  }
}
