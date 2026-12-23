package app.octocon.app.ui.model.main.settings

import app.octocon.app.ui.model.MainComponentContext
import app.octocon.app.ui.model.main.hometabs.LocalChatStore

interface SettingsDebugStressTestsComponent : app.octocon.app.ui.model.CommonInterface {
  val localChatStore: LocalChatStore
  fun navigateBack()
}
class SettingsDebugStressTestsComponentImpl(
  componentContext: MainComponentContext,
  private val popSelf: () -> Unit
) : SettingsDebugStressTestsComponent, MainComponentContext by componentContext {
  override fun navigateBack() = popSelf()
}
