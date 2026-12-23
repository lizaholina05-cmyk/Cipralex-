package app.octocon.app.utils

import androidx.compose.ui.graphics.ImageBitmap

import com.mr0xf00.easycrop.core.images.ImageSrc
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.CoroutineScope

expect suspend fun platformFileToImageSrc(file: PlatformFile, platformUtilities: PlatformUtilities): ImageSrc?
expect fun directlyCompressImage(file: PlatformFile, platformUtilities: PlatformUtilities): ByteArray?
expect fun cropImageNatively(
  file: PlatformFile,
  platformUtilities: PlatformUtilities,
  onCompressionStart: () -> Unit,
  onImageReady: (ByteArray) -> Unit,
  onCanceled: () -> Unit,
  coroutineScope: CoroutineScope
)

expect suspend fun ImageBitmap.compress(): ByteArray
/** Loads a local avatar after bounded-size decoding on platforms that support it. */
expect suspend fun loadLocalAvatarImage(url: String): ImageBitmap?


/** A media file copied into the app-private local chat storage. */
data class LocalChatMedia(val uri: String, val type: String)

expect suspend fun saveLocalChatMedia(file: PlatformFile, platformUtilities: PlatformUtilities): LocalChatMedia?
expect suspend fun loadLocalChatMediaImage(uri: String, maxSide: Int = 320): ImageBitmap?


/** Android-backed animated image view; only active while its LazyColumn item is composed. */
@androidx.compose.runtime.Composable
expect fun LocalChatAnimatedMedia(
  uri: String,
  modifier: androidx.compose.ui.Modifier,
  contentScale: androidx.compose.ui.layout.ContentScale
)
