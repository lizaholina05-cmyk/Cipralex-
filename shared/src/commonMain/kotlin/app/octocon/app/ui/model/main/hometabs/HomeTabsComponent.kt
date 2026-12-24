package app.octocon.app.ui.model.main.hometabs

import app.octocon.app.ui.model.MainComponentContext
import app.octocon.app.ui.model.interfaces.SettingsInterface
import app.octocon.app.ui.model.interfaces.ApiInterface
import app.octocon.app.utils.PlatformUtilities
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.lifecycle.Lifecycle
import kotlinx.serialization.Serializable

interface HomeTabsComponent {
  val stack: Value<ChildStack<*, Child>>

  val settings: SettingsInterface

  fun navigateToAlters()
  fun navigateToHistory()
  fun navigateToChats()
  fun navigateToJournal()
  fun openJournalEntry(entryID: String)

  val onCurrentTabPressed: (() -> Unit)?
  fun updateOnCurrentTabPressed(onCurrentTabPressed: () -> Unit)

  sealed interface Child {
    class AltersChild(val component: AltersComponent) : Child
    class FrontHistoryChild(val component: FrontHistoryComponent) : Child
    class ChatsChild(val api: ApiInterface, val platformUtilities: PlatformUtilities, val store: LocalChatStore) : Child
    class JournalChild(val component: JournalComponent) : Child
  }
}

class HomeTabsComponentImpl(
  componentContext: MainComponentContext,
  navigator: StackNavigation<Config>,
  private val navigationWrapper: (Config) -> Unit,
  private val navigateToCustomFieldsFun: () -> Unit,
  private val initialJournalEntryID: String? = null
) : HomeTabsComponent, MainComponentContext by componentContext {
  private val _stack =
    childStack(
      source = navigator,
      serializer = Config.serializer(),
      initialStack = { listOf(
        when {
          initialJournalEntryID != null -> Config.Journal
          settings.data.value.isSinglet -> Config.Chats
          else -> Config.Alters
        }
      ) },
      handleBackButton = false,
      childFactory = ::child,
    )

  override val stack: Value<ChildStack<*, HomeTabsComponent.Child>> = _stack

  init {
    lifecycle.subscribe(object : Lifecycle.Callbacks {
      private fun navigateToChatsIfNecessary() {
        if (settings.data.value.isSinglet && _stack.value.active.configuration != Config.Journal) {
          navigationWrapper(Config.Chats)
        }
      }

      override fun onStart() = navigateToChatsIfNecessary()
      override fun onResume() = navigateToChatsIfNecessary()
    })
  }

  override var onCurrentTabPressed: (() -> Unit)? = null

  override fun updateOnCurrentTabPressed(onCurrentTabPressed: () -> Unit) {
    this.onCurrentTabPressed = onCurrentTabPressed
  }

  override fun navigateToAlters() = navigationWrapper(Config.Alters)
  override fun navigateToHistory() = navigationWrapper(Config.FrontHistory)
  override fun navigateToChats() = navigationWrapper(Config.Chats)
  override fun navigateToJournal() = navigationWrapper(Config.Journal)

  override fun openJournalEntry(entryID: String) {
    if (entryID.isBlank()) return
    navigationWrapper(Config.Journal)
    val journal = stack.value.active.instance as? HomeTabsComponent.Child.JournalChild
    journal?.component?.navigateToJournalEntryView(entryID)
  }

  private fun child(config: Config, componentContext: MainComponentContext): HomeTabsComponent.Child {
    return when (config) {
      Config.Alters ->
        HomeTabsComponent.Child.AltersChild(
          AltersComponentImpl(
            componentContext = componentContext,
            navigateToCustomFieldsFun = navigateToCustomFieldsFun
          )
        )

      Config.FrontHistory ->
        HomeTabsComponent.Child.FrontHistoryChild(
          FrontHistoryComponentImpl(componentContext = componentContext)
        )

      Config.Chats ->
        HomeTabsComponent.Child.ChatsChild(api, platformUtilities, localChatStore)

      Config.Journal ->
        HomeTabsComponent.Child.JournalChild(
          JournalComponentImpl(
            componentContext = componentContext,
            initialEntryID = initialJournalEntryID
          )
        )
    }
  }


  @Serializable
  sealed interface Config {
    @Serializable
    data object Alters : Config

    @Serializable
    data object FrontHistory : Config

    @Serializable
    data object Chats : Config

    @Serializable
    data object Journal : Config
  }
}