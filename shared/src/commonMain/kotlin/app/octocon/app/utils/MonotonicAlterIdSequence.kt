package app.octocon.app.utils

/**
 * Monotonic local alter IDs. Persist [lastIssued] independently of the live alter list
 * so deleting the highest-ID alter can never make its identifier available again.
 */
internal class MonotonicAlterIdSequence(initialLastIssued: Int = 0) {
  var lastIssued: Int = initialLastIssued.coerceAtLeast(0)
    private set

  fun observe(id: Int) {
    if (id > lastIssued) lastIssued = id
  }

  fun next(): Int {
    check(lastIssued < Int.MAX_VALUE) { "No alter IDs remain." }
    lastIssued += 1
    return lastIssued
  }
}
