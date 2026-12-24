package app.octocon.app.statistics

import app.octocon.app.api.model.MyFront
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
}
