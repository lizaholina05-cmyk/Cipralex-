package app.octocon.app.ui.model.main.hometabs.journal

import app.octocon.app.api.APIState
import app.octocon.app.api.model.GlobalJournalEntry
import app.octocon.app.ui.model.CommonInterface
import app.octocon.app.ui.model.MainComponentContext
import app.octocon.app.ui.model.main.SaveState
import app.octocon.app.utils.colorRegex
import com.arkivanov.essenty.instancekeeper.InstanceKeeper
import com.arkivanov.essenty.instancekeeper.retainedInstance
import com.arkivanov.essenty.lifecycle.coroutines.coroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

sealed class JournalContentState {
  data object Initial : JournalContentState()
  data object Loading : JournalContentState()
  data class Ready(val content: String?) : JournalContentState()

  val ensureContent: String?
    get() = (this as Ready).content

}

interface JournalEntryViewComponent : CommonInterface {
  val entryID: String
  val model: Model

  fun attachAlter(alterID: Int)
  fun detachAlter(alterID: Int)

  fun commit()

  fun setReminder(reminderAt: Long?, exact: Boolean = false, onResult: (Boolean) -> Unit = {})

  fun navigateBack(trySave: Boolean = false)

  fun updateShowSnackbar(showSnackbar: (String) -> Unit)

  interface Model {
    val id: String
    val apiEntry: StateFlow<GlobalJournalEntry?>

    val saveState: StateFlow<SaveState>
    val title: StateFlow<String>
    val initialContentState: StateFlow<JournalContentState>
    val contentState: StateFlow<JournalContentState>
    val color: StateFlow<String?>
    val alters: StateFlow<List<Int>>
    val mealDate: StateFlow<LocalDate?>
    val mood: StateFlow<Int?>
    val reminderAt: StateFlow<Long?>

    val initialEntry: StateFlow<GlobalJournalEntry?>
    val isLoaded: StateFlow<Boolean>
    val showUnencryptedWarning: StateFlow<Boolean>
    val entryHasChanged: StateFlow<Boolean>

    fun updateSaveState(saveState: SaveState)
    fun updateTitle(title: String): Result<String>
    fun updateContent(content: String): Result<String>
    fun updateColor(color: String)
    fun updateMealDate(date: LocalDate?)
    fun updateMood(mood: Int?)
    fun markReminderScheduled(entry: GlobalJournalEntry)
    fun markReminderCancelled(entry: GlobalJournalEntry)
    fun markSaved(entry: GlobalJournalEntry)

    fun dismissUnencryptedWarning()

    fun revertChanges()
  }
}

class JournalEntryViewComponentImpl(
  componentContext: MainComponentContext,
  private val popSelf: () -> Unit,
  override val entryID: String
) : JournalEntryViewComponent, MainComponentContext by componentContext {
  val coroutineScope = coroutineScope(coroutineContext + SupervisorJob())

  private val apiEntry = api.globalJournals
    .map { journals ->
      if (journals !is APIState.Success) return@map null

      journals.ensureData.find { it.id == entryID }
    }
    .stateIn(coroutineScope, SharingStarted.Eagerly, null)

  private val _model = retainedInstance { ModelImpl(entryID, apiEntry, coroutineScope) }
  override val model: JournalEntryViewComponent.Model = _model

  init {
    coroutineScope.launch {
      apiEntry.collect {
        if(it == null) return@collect

        if(!model.isLoaded.value) {
          if(model.initialContentState.value != JournalContentState.Initial) return@collect
          // Guest journal entries are plain local text; no encryption or API fetch.
          _model.injectInitialEntry(it, it.content)
        } else {
          _model.reconcile(it)
        }
      }
    }

  }

  override fun attachAlter(alterID: Int) {
    if (!model.isLoaded.value) return
    api.attachAlterToGlobalJournalEntry(entryID, alterID)
  }

  override fun detachAlter(alterID: Int) {
    if (!model.isLoaded.value) return
    api.detachAlterFromGlobalJournalEntry(entryID, alterID)
  }

  private var pendingSaveEvent: (() -> Unit)? = null

  private fun tryExit(trySave: Boolean, onSave: () -> Unit) {
    if (trySave && model.entryHasChanged.value) {
      pendingSaveEvent = onSave
      commit()
    } else {
      onSave()
    }
  }

  override fun navigateBack(trySave: Boolean) = tryExit(trySave, popSelf)

  private var showSnackbar: ((String) -> Unit)? = null

  override fun updateShowSnackbar(showSnackbar: (String) -> Unit) {
    this.showSnackbar = showSnackbar
  }

  override fun setReminder(reminderAt: Long?, exact: Boolean, onResult: (Boolean) -> Unit) {
    if (!model.isLoaded.value) return
    coroutineScope.launch {
      val original = model.initialEntry.value
      if (original == null) {
        onResult(false)
        return@launch
      }

      if (reminderAt == null) {
        val updated = original.copy(
          reminderAt = null,
          updatedAt = kotlin.time.Clock.System.now()
        )
        val persisted = runCatching {
          api.updateLocalGlobalJournalEntry(updated)
          api.flushLocalGlobalJournals()
        }.isSuccess
        if (!persisted) {
          runCatching {
            api.updateLocalGlobalJournalEntry(original)
            api.flushLocalGlobalJournals()
          }
          model.markReminderCancelled(original)
          onResult(false)
          return@launch
        }
        platformUtilities.cancelJournalReminder(entryID)
        model.markReminderCancelled(updated)
        onResult(true)
        return@launch
      }

      if (model.contentState.value !is JournalContentState.Ready) {
        onResult(false)
        return@launch
      }
      val content = (model.contentState.value as JournalContentState.Ready).content
      val updated = original.copy(
        title = model.title.value,
        content = content,
        reminderAt = reminderAt,
        updatedAt = kotlin.time.Clock.System.now()
      )
      val persisted = runCatching {
        api.updateLocalGlobalJournalEntry(updated)
        api.flushLocalGlobalJournals()
      }.isSuccess
      if (!persisted) {
        runCatching {
          api.updateLocalGlobalJournalEntry(original)
          api.flushLocalGlobalJournals()
        }
        model.markReminderCancelled(original)
        onResult(false)
        return@launch
      }

      val scheduled = platformUtilities.scheduleJournalReminder(entryID, reminderAt, exact)
      if (!scheduled) {
        runCatching {
          api.updateLocalGlobalJournalEntry(original)
          api.flushLocalGlobalJournals()
        }
        model.markReminderCancelled(original)
        onResult(false)
        return@launch
      }
      model.markReminderScheduled(updated)
      onResult(true)
    }
  }

  override fun commit() {
    if (!model.isLoaded.value) return
    model.updateSaveState(SaveState.Saving)

    coroutineScope.launch {
      val original = model.initialEntry.value
      val content = (model.contentState.value as? JournalContentState.Ready)?.content
      if (original == null || model.contentState.value !is JournalContentState.Ready) {
        model.updateSaveState(SaveState.Error)
        return@launch
      }
      val updated = original.copy(
        title = model.title.value,
        content = content,
        color = model.color.value,
        alters = model.alters.value,
        mealDate = model.mealDate.value,
        mood = model.mood.value,
        moodDate = if (model.mood.value != original.mood) {
          if (model.mood.value == null) null else
            kotlin.time.Clock.System.now().toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault()).date
        } else original.moodDate,
        reminderAt = model.reminderAt.value,
        updatedAt = kotlin.time.Clock.System.now()
      )
      if (updated.title == original.title && updated.content == original.content &&
        updated.color == original.color && updated.alters == original.alters &&
        updated.mealDate == original.mealDate && updated.mood == original.mood &&
        updated.moodDate == original.moodDate && updated.reminderAt == original.reminderAt) {
        model.updateSaveState(SaveState.Saved)
        pendingSaveEvent?.invoke()
        pendingSaveEvent = null
        return@launch
      }
      api.updateLocalGlobalJournalEntry(updated)
      model.markSaved(updated)
      model.updateSaveState(SaveState.Saved)
      pendingSaveEvent?.invoke()
      pendingSaveEvent = null
    }
  }

  private class ModelImpl(
    entryID: String,
    override val apiEntry: StateFlow<GlobalJournalEntry?>,
    coroutineScope: CoroutineScope
  ) : JournalEntryViewComponent.Model, InstanceKeeper.Instance {
    override val id = entryID

    private val _saveState = MutableStateFlow(SaveState.NotSaved)
    override val saveState: StateFlow<SaveState> = _saveState
    private val _title = MutableStateFlow(apiEntry.value?.title ?: "")
    override val title: StateFlow<String> = _title
    private val _initialContentState = MutableStateFlow<JournalContentState>(JournalContentState.Initial)
    override val initialContentState: StateFlow<JournalContentState> = _initialContentState
    private val _contentState = MutableStateFlow<JournalContentState>(JournalContentState.Initial)
    override val contentState: StateFlow<JournalContentState> = _contentState
    private val _color = MutableStateFlow<String?>(apiEntry.value?.color)
    override val color: StateFlow<String?> = _color
    private val _alters = MutableStateFlow(emptyList<Int>())
    override val alters: StateFlow<List<Int>> = _alters
    private val _mealDate = MutableStateFlow(apiEntry.value?.mealDate)
    override val mealDate: StateFlow<LocalDate?> = _mealDate
    private val _mood = MutableStateFlow(apiEntry.value?.mood)
    override val mood: StateFlow<Int?> = _mood
    private val _reminderAt = MutableStateFlow(apiEntry.value?.reminderAt)
    override val reminderAt: StateFlow<Long?> = _reminderAt

    private val _initialEntry = MutableStateFlow<GlobalJournalEntry?>(null)
    override val initialEntry = _initialEntry
    private val _isLoaded = MutableStateFlow(false)
    override val isLoaded = _isLoaded

    private val _showUnencryptedWarning = MutableStateFlow(false)
    override val showUnencryptedWarning = _showUnencryptedWarning

    private val contentHasChanged = combine(
      title,
      initialContentState,
      contentState,
      color,
      initialEntry
    ) { title, initialContentState, contentState, color, initialEntry ->
      if (initialContentState !is JournalContentState.Ready || contentState !is JournalContentState.Ready) {
        return@combine false
      }

      if (initialEntry == null) return@combine false
      title != initialEntry.title ||
          contentState.content != initialContentState.content ||
          color != initialEntry.color
    }

    override val entryHasChanged = combine(
      contentHasChanged,
      mealDate,
      mood,
      alters,
      initialEntry
    ) { contentChanged, mealDate, mood, alters, initialEntry ->
      contentChanged || (initialEntry != null && (
        mealDate != initialEntry.mealDate ||
          mood != initialEntry.mood ||
          alters != initialEntry.alters
        ))
    }.stateIn(coroutineScope, SharingStarted.Eagerly, false)

    override fun updateSaveState(saveState: SaveState) {
      _saveState.value = saveState
    }

    override fun updateTitle(title: String): Result<String> {
      if (title.length > 99) return Result.failure(IllegalArgumentException("Title too long"))
      _title.value = title
      return Result.success(title)
    }

    override fun updateContent(content: String): Result<String> {
      if (_initialContentState.value !is JournalContentState.Ready) return Result.failure(IllegalStateException("Initial content not ready"))
      if (content.length > 29_999) return Result.failure(IllegalArgumentException("Content too long"))
      _contentState.value = JournalContentState.Ready(content.ifBlank { null })
      return Result.success(content)
    }

    override fun updateColor(color: String) {
      // Make sure it's a valid hex code (#000000 - #FFFFFF) with regex
      if (!(colorRegex matches color)) return
      _color.value = color
    }

    override fun updateMealDate(date: LocalDate?) {
      _mealDate.value = date
    }

    override fun updateMood(mood: Int?) {
      if (mood != null && mood !in 0..4) return
      _mood.value = mood
    }

    override fun markReminderScheduled(entry: GlobalJournalEntry) {
      _initialEntry.value = entry
      _reminderAt.value = entry.reminderAt
      _title.value = entry.title
      _initialContentState.value = JournalContentState.Ready(entry.content)
      _contentState.value = JournalContentState.Ready(entry.content)
    }

    override fun markReminderCancelled(entry: GlobalJournalEntry) {
      _initialEntry.value = entry
      _reminderAt.value = entry.reminderAt
    }

    override fun markSaved(entry: GlobalJournalEntry) {
      _initialEntry.value = entry
      _initialContentState.value = JournalContentState.Ready(entry.content)
      _contentState.value = JournalContentState.Ready(entry.content)
      _title.value = entry.title
      _color.value = entry.color
      _alters.value = entry.alters
      _mealDate.value = entry.mealDate
      _mood.value = entry.mood
      _reminderAt.value = entry.reminderAt
    }

    override fun dismissUnencryptedWarning() {
      _showUnencryptedWarning.value = false
    }

    fun displayUnencryptedWarning() {
      _showUnencryptedWarning.value = true
    }

    fun injectInitialEntry(entry: GlobalJournalEntry, plainContent: String?) {
      _initialEntry.value = entry
      _title.value = entry.title
      _initialContentState.value = JournalContentState.Ready(plainContent)
      _contentState.value = JournalContentState.Ready(plainContent)
      _color.value = entry.color
      _alters.value = entry.alters
      _mealDate.value = entry.mealDate
      _mood.value = entry.mood
      _reminderAt.value = entry.reminderAt
      _isLoaded.value = true
    }

    fun reconcile(newEntry: GlobalJournalEntry) {
      if (!isLoaded.value) return
      val previousInitialEntry = _initialEntry.value
      val mealHasUnsavedChanges =
        previousInitialEntry != null && _mealDate.value != previousInitialEntry.mealDate
      val moodHasUnsavedChanges =
        previousInitialEntry != null && _mood.value != previousInitialEntry.mood

      if (!mealHasUnsavedChanges) _mealDate.value = newEntry.mealDate
      if (!moodHasUnsavedChanges) _mood.value = newEntry.mood
      _alters.value = newEntry.alters
      // Update the saved baseline without overwriting an in-progress meal or mood draft.
      _initialEntry.value = previousInitialEntry?.copy(
        alters = newEntry.alters,
        mealDate = newEntry.mealDate,
        mood = newEntry.mood,
        reminderAt = newEntry.reminderAt
      )
      _reminderAt.value = newEntry.reminderAt
    }

    override fun revertChanges() {
      if (!isLoaded.value) return
      val entry = initialEntry.value ?: return
      val initialContent = _initialContentState.value as? JournalContentState.Ready ?: return
      _title.value = entry.title
      _contentState.value = JournalContentState.Ready(initialContent.content)
      _color.value = entry.color
      _alters.value = entry.alters
      _mealDate.value = entry.mealDate
      _mood.value = entry.mood
      _reminderAt.value = entry.reminderAt
    }

    }
}