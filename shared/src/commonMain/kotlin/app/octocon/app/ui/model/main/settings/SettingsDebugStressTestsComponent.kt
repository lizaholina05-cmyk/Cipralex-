package app.octocon.app.ui.model.main.settings

import app.octocon.app.ui.model.MainComponentContext

interface SettingsDebugStressTestsComponent : app.octocon.app.ui.model.CommonInterface {
  fun navigateBack()
}
class SettingsDebugStressTestsComponentImpl(
  componentContext: MainComponentContext,
  private val popSelf: () -> Unit
) : SettingsDebugStressTestsComponent, MainComponentContext by componentContext {
  override fun navigateBack() = popSelf()
}
