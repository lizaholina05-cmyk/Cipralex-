package app.octocon.app.utils

import app.octocon.app.api.model.MyFront
import kotlin.time.Instant

/**
 * Deterministic local fixtures used by the debug tools and JVM tests.
 * No generated fixture is sent to a service.
 */
object DebugTestDataFactory {
  val colors = listOf(
    "#E57373", "#BA68C8", "#7986CB", "#4FC3F7",
    "#4DB6AC", "#81C784", "#DCE775", "#FFB74D"
  )

  fun frontIntervals(alterIds: List<Int>, days: Int, startEpochMillis: Long): List<MyFront> {
    require(alterIds.size >= 3)
    require(days == 7 || days == 30)
    val ids = alterIds.take(3)
    val count = days * 3
    return (0 until count).map { index ->
      val dayOffset = (index / 3).toLong() * 24L * 60L * 60L * 1000L
      val slotOffset = (index % 3).toLong() * 1_000L
      val start = startEpochMillis + dayOffset + slotOffset
      val end = Instant.fromEpochMilliseconds(start + 1_000L)
      MyFront(
        id = "debug-front-" + days + "-" + index,
        alterID = ids[index % ids.size],
        timeStart = Instant.fromEpochMilliseconds(start),
        timeEnd = end,
        userID = "local-guest"
      )
    }
  }
}
