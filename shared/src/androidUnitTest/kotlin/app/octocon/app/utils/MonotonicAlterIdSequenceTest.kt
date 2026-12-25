package app.octocon.app.utils

import kotlin.test.Test
import kotlin.test.assertEquals

class MonotonicAlterIdSequenceTest {
  @Test
  fun deletingTheLastAlterDoesNotReuseItsId() {
    val sequence = MonotonicAlterIdSequence(initialLastIssued = 41)
    val deletedAlterId = sequence.next()

    // The live alter list can now be empty; the persisted sequence still remembers 42.
    val restoredAfterRestart = MonotonicAlterIdSequence(initialLastIssued = sequence.lastIssued)
    val nextAlterId = restoredAfterRestart.next()

    assertEquals(42, deletedAlterId)
    assertEquals(43, nextAlterId)
  }

  @Test
  fun historyIdsAreObservedBeforeIssuingNewIds() {
    val sequence = MonotonicAlterIdSequence(initialLastIssued = 3)
    sequence.observe(17)
    assertEquals(18, sequence.next())
  }
}
