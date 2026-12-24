package app.octocon.app.ui.model.main.hometabs.alters.alterview

import app.octocon.app.ui.model.CommonInterface
import app.octocon.app.ui.model.MainComponentContext
import app.octocon.app.ui.model.interfaces.ImageCropper
import app.octocon.app.ui.model.main.hometabs.alters.AlterViewComponent
import app.octocon.app.utils.DevicePlatform
import com.arkivanov.essenty.instancekeeper.retainedInstance
import com.mr0xf00.easycrop.core.crop.forceSquareCropState

interface AlterViewBasicInfoComponent : CommonInterface {
  val model: AlterViewComponent.Model

  val imageCropper: ImageCropper?

  fun navigateToTagView(tagID: String)
}

class AlterViewBasicInfoComponentImpl(
  componentContext: MainComponentContext,
  override val model: AlterViewComponent.Model,
  val navigateToTagViewFun: (String) -> Unit
) : AlterViewBasicInfoComponent, MainComponentContext by componentContext {
  override val imageCropper = if(!DevicePlatform.usesNativeImageCropper) {
    retainedInstance {
      ImageCropper(cropStateGenerator = ::forceSquareCropState, coroutineScope = api.avatarScope)
    }
  } else null

  override fun navigateToTagView(tagID: String) {
    navigateToTagViewFun(tagID)
  }
}