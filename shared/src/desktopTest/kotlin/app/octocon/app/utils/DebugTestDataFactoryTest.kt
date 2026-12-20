package app.octocon.app.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull

class DebugTestDataFactoryTest {
  @Test
  fun frontIntervalsAreUniqueAndSecondPrecise() {
    val fronts = DebugTestDataFactory.frontIntervals(listOf(1, 2, 3), 7, 1_700_000_000_000L)
    assertEquals(21, fronts.size)
    assertEquals(fronts.size, fronts.map { it.id }.distinct().size)
    assertEquals(listOf(1, 2, 3, 1, 2, 3), fronts.take(6).map { it.alterID })
    assertEquals(1_000L, fronts[1].timeStart.toEpochMilliseconds() - fronts[0].timeStart.toEpochMilliseconds())
    assertEquals(fronts[1].timeStart, fronts[0].timeEnd)
    assertNotNull(fronts.last().timeEnd)
  }

  @Test
  fun supportsThirtyDays() {
    val fronts = DebugTestDataFactory.frontIntervals(listOf(4, 5, 6), 30, 0L)
    assertEquals(90, fronts.size)
    assertNotEquals(fronts.first().id, fronts.last().id)
  }
}
