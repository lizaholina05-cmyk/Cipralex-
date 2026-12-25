package app.octocon.app.statistics

import app.octocon.app.api.model.MyFront
import app.octocon.app.api.model.GlobalJournalEntry
import app.octocon.app.api.model.MessageEntity
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Instant

class StatisticsCalculatorTest {
  private val zone = TimeZone.UTC
  private val now = Instant.parse("2026-12-24T12:00:00Z")

  private fun front(id: String, alter: Int, start: String, end: String? = null) = MyFront(
    id = id,
    alterID = alter,
    timeStart = Instant.parse(start),
    timeEnd = end?.let(Instant::parse),
    userID = "local"
  )

  @Test
  fun splitsFrontIntervalAcrossMidnight() {
    val result = StatisticsCalculator.calculate(
      fronts = listOf(front("a", 1, "2026-12-23T23:00:00Z", "2026-12-24T02:00:00Z")),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone
    )
    assertEquals(60 * 60 * 1000L, result.days.first { it.date.toString() == "2026-12-23" }.frontMillisByAlter[1])
    assertEquals(2 * 60 * 60 * 1000L, result.days.first { it.date.toString() == "2026-12-24" }.frontMillisByAlter[1])
  }

  @Test
  fun countsOpenFrontUntilNow() {
    val result = StatisticsCalculator.calculate(
      fronts = listOf(front("open", 7, "2026-12-24T09:30:00Z")),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone
    )
    assertEquals(150 * 60 * 1000L, result.frontMillisByAlter[7])
  }

  @Test
  fun simultaneousAltersEachReceiveFullDuration() {
    val result = StatisticsCalculator.calculate(
      fronts = listOf(
        front("one", 1, "2026-12-24T10:00:00Z", "2026-12-24T11:00:00Z"),
        front("two", 2, "2026-12-24T10:00:00Z", "2026-12-24T11:00:00Z")
      ),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone
    )
    assertEquals(60 * 60 * 1000L, result.frontMillisByAlter[1])
    assertEquals(60 * 60 * 1000L, result.frontMillisByAlter[2])
  }


  @Test
  fun simultaneousFrontTimeIsDividedEquallyBetweenTwoAndThreeAlters() {
    val result = StatisticsCalculator.calculate(
      fronts = listOf(
        front("two-a", 1, "2026-12-24T09:00:00Z", "2026-12-24T10:00:00Z"),
        front("two-b", 2, "2026-12-24T09:00:00Z", "2026-12-24T10:00:00Z"),
        front("three-a", 3, "2026-12-24T10:00:00Z", "2026-12-24T11:00:00Z"),
        front("three-b", 4, "2026-12-24T10:00:00Z", "2026-12-24T11:00:00Z"),
        front("three-c", 5, "2026-12-24T10:00:00Z", "2026-12-24T11:00:00Z")
      ),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone
    )

    // Full, unshared time remains available to cards and daily bars.
    (1..5).forEach { assertEquals(60 * 60 * 1000L, result.frontMillisByAlter[it]) }
    // The donut receives 30 minutes per alter in a two-way overlap,
    // and 20 minutes per alter in a three-way overlap.
    assertEquals(30 * 60 * 1000L, result.sharedFrontMillisByAlter[1])
    assertEquals(30 * 60 * 1000L, result.sharedFrontMillisByAlter[2])
    (3..5).forEach { assertEquals(20 * 60 * 1000L, result.sharedFrontMillisByAlter[it]) }
  }

  @Test
  fun apportionedPercentagesUseLargestRemaindersAndSumToOneHundred() {
    val percentages = StatisticsCalculator.roundedSharePercentages(mapOf(1 to 1L, 2 to 1L, 3 to 1L))
    assertEquals(mapOf(1 to 34, 2 to 33, 3 to 33), percentages)
    assertEquals(100, percentages.values.sum())
  }

  @Test
  fun emptyInputReturnsEmptyStatisticsDaysForSelectedPeriod() {
    val result = StatisticsCalculator.calculate(
      fronts = emptyList(),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone
    )
    assertTrue(result.frontMillisByAlter.isEmpty())
    assertEquals(0, result.totalMessages)
    assertTrue(result.mealDays.isEmpty())
    assertEquals(1, result.days.size)
  }

  @Test
  fun overlappingIntervalsForSameAlterAreNotDoubleCounted() {
    val result = StatisticsCalculator.calculate(
      fronts = listOf(
        front("one", 4, "2026-12-24T09:00:00Z", "2026-12-24T10:30:00Z"),
        front("two", 4, "2026-12-24T10:00:00Z", "2026-12-24T11:00:00Z")
      ),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone
    )
    assertEquals(2 * 60 * 60 * 1000L, result.frontMillisByAlter[4])
  }

  private fun mood(id: String, value: Int, date: String, updatedAt: String = "${date}T12:00:00Z") = GlobalJournalEntry(
    id = id, title = "Mood", locked = false, pinned = false,
    insertedAt = Instant.parse("${date}T12:00:00Z"),
    updatedAt = Instant.parse(updatedAt),
    userId = "local", alters = emptyList(),
    mood = value, moodDate = LocalDate.parse(date)
  )

  @Test
  fun resetClipsFrontIntervalsAndExcludesEarlierData() {
    val result = StatisticsCalculator.calculate(
      fronts = listOf(front("before-reset", 1, "2026-12-24T08:00:00Z", "2026-12-24T11:00:00Z")),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone,
      resetAt = Instant.parse("2026-12-24T10:00:00Z")
    )
    assertEquals(60 * 60 * 1000L, result.frontMillisByAlter[1])
    assertEquals("2026-12-24", result.startDate.toString())
  }

  @Test
  fun allTimeWindowIsLimitedToTwelveMonths() {
    val result = StatisticsCalculator.calculate(
      fronts = listOf(front("old", 1, "2025-01-01T10:00:00Z", "2025-01-01T11:00:00Z")),
      messages = emptyList(),
      journals = emptyList(),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone
    )
    assertEquals("2025-12-24", result.startDate.toString())
    assertTrue(result.days.none { it.date.toString() == "2025-01-01" })
    assertTrue(result.frontMillisByAlter.isEmpty())
  }

  @Test
  fun mostFrequentMoodUsesEntriesAndBreaksTiesByLatestMoodDate() {
    val journals = listOf(
      mood("a", 0, "2026-12-20"),
      mood("b", 0, "2026-12-21"),
      mood("c", 2, "2026-12-22"),
      mood("d", 2, "2026-12-23"),
      mood("e", 4, "2026-12-24")
    )
    val result = StatisticsCalculator.calculate(
      fronts = emptyList(), messages = emptyList(), journals = journals,
      period = StatisticsPeriod.ALL_TIME, now = now, zone = zone
    )
    assertEquals(2, result.mostFrequentMood)
    assertEquals(5, result.moodEntryCount)
  }

  @Test
  fun periodMoodTiePrefersLaterMoodDateBeforeUpdatedAt() {
    val journals = listOf(
      mood("older-date", 1, "2026-12-22", "2026-12-24T11:00:00Z"),
      mood("newer-date", 3, "2026-12-23", "2026-12-20T08:00:00Z")
    )
    val result = StatisticsCalculator.calculate(
      fronts = emptyList(), messages = emptyList(), journals = journals,
      period = StatisticsPeriod.ALL_TIME, now = now, zone = zone
    )
    assertEquals(3, result.mostFrequentMood)
  }

  @Test
  fun mostFrequentMoodForDayUsesEntryCountAndLatestUpdatedAtForTies() {
    val journals = listOf(
      mood("a", 1, "2026-12-23", "2026-12-23T09:00:00Z"),
      mood("b", 1, "2026-12-23", "2026-12-23T10:00:00Z"),
      mood("c", 3, "2026-12-23", "2026-12-23T11:00:00Z"),
      mood("d", 3, "2026-12-23", "2026-12-23T12:00:00Z")
    )
    val result = StatisticsCalculator.calculate(
      fronts = emptyList(), messages = emptyList(), journals = journals,
      period = StatisticsPeriod.ALL_TIME, now = now, zone = zone
    )
    assertEquals(3, result.moodByDay[LocalDate.parse("2026-12-23")])
    assertEquals(3, result.mostFrequentMood)
  }

  @Test
  fun monthlyMoodUsesAllEntriesRatherThanAverageOfDailyValues() {
    val journals = listOf(
      mood("a", 0, "2026-12-20"),
      mood("b", 0, "2026-12-20"),
      mood("c", 0, "2026-12-20"),
      mood("d", 4, "2026-12-21")
    )
    val result = StatisticsCalculator.calculate(
      fronts = emptyList(), messages = emptyList(), journals = journals,
      period = StatisticsPeriod.ALL_TIME, now = now, zone = zone
    )
    assertEquals(0, result.moodByMonth["2026-12"])
  }

  @Test
  fun deletedAlterIsExcludedFromEveryAlterScopedStatisticButNotSystemMoodOrMeals() {
    val journal = GlobalJournalEntry(
      id = "journal", title = "Entry", locked = false, pinned = false,
      insertedAt = Instant.parse("2026-12-24T10:00:00Z"),
      updatedAt = Instant.parse("2026-12-24T10:00:00Z"),
      userId = "local", alters = listOf(1, 99),
      mealDate = LocalDate.parse("2026-12-24"),
      mood = 4, moodDate = LocalDate.parse("2026-12-24")
    )
    val messages = listOf(
      MessageEntity("valid", "chat-valid", 1, "Existing", "hello", now.toEpochMilliseconds()),
      MessageEntity("deleted", "chat-deleted", 99, "Deleted", "hello", now.toEpochMilliseconds())
    )
    val result = StatisticsCalculator.calculate(
      fronts = listOf(
        front("existing", 1, "2026-12-24T09:00:00Z", "2026-12-24T10:00:00Z"),
        front("deleted", 99, "2026-12-24T10:00:00Z", "2026-12-24T11:00:00Z")
      ),
      messages = messages,
      journals = listOf(journal),
      period = StatisticsPeriod.ALL_TIME,
      now = now,
      zone = zone,
      existingAlterIds = setOf(1)
    )

    assertEquals(setOf(1), result.frontMillisByAlter.keys)
    assertEquals(setOf(1), result.sharedFrontMillisByAlter.keys)
    assertEquals(setOf(1), result.messagesByAlter.keys)
    assertEquals(mapOf("chat-valid" to 1), result.messagesByChat)
    assertEquals(1, result.totalMessages)
    assertEquals(mapOf(1 to 1), result.journalEntriesByAlter)
    assertEquals(1, result.moodEntryCount)
    assertEquals(setOf(LocalDate.parse("2026-12-24")), result.mealDays)
  }

}
