package app.octocon.app.ui.model.main.hometabs

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Small in-memory diagnostic buffer visible from Settings > Debug.
 * Keeps only the latest 500 events so diagnostics cannot grow without bound.
 */
object LocalChatDiagnostics {
  private const val MAX_ENTRIES = 500
  private var sequence = 0
  private val _entries = MutableStateFlow<List<String>>(emptyList())
  val entries: StateFlow<List<String>> = _entries

  fun log(source: String, message: String) {
    sequence += 1
    val entry = "[${sequence}] [${source}] ${message}"
    _entries.value = (_entries.value + entry).takeLast(MAX_ENTRIES)
    println(entry)
  }

  fun clear() {
    _entries.value = emptyList()
  }

  fun snapshot(): String = _entries.value.joinToString("\n")
}
