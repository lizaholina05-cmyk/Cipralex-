package app.octocon.app.ui.model.main.settings

import app.octocon.app.ui.model.CommonInterface
import app.octocon.app.ui.model.MainComponentContext
import app.octocon.app.ui.model.main.hometabs.LocalChatStore

interface SettingsDebugComponent : CommonInterface {
  val localChatStore: LocalChatStore
  fun navigateBack()
  fun navigateToStressTests()
  fun navigateToAvatarTest()
}
class SettingsDebugComponentImpl(
  componentContext: MainComponentContext,
  private val popSelf: () -> Unit,
  private val stress: () -> Unit,
  private val avatars: () -> Unit
) : SettingsDebugComponent, MainComponentContext by componentContext {
  override fun navigateBack() = popSelf()
  override fun navigateToStressTests() = stress()
  override fun navigateToAvatarTest() = avatars()
}

interface SettingsDebugAvatarTestComponent : CommonInterface {
  fun navigateBack()
}
class SettingsDebugAvatarTestComponentImpl(
  componentContext: MainComponentContext,
  private val popSelf: () -> Unit
) : SettingsDebugAvatarTestComponent, MainComponentContext by componentContext {
  override fun navigateBack() = popSelf()
}
