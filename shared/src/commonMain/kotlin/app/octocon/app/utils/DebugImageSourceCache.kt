package app.octocon.app.utils

/** Session-only image source shared by local debug tools. */
object DebugImageSourceCache {
  var uris: List<String> = emptyList()
    private set
  var message: String? = null
    private set

  fun update(values: List<String>, status: String? = null) {
    uris = values.distinct()
    message = status
  }
}
