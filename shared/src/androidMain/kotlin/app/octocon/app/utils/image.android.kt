package app.octocon.app.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.aspectRatio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import com.mr0xf00.easycrop.core.images.ImageSrc
import com.mr0xf00.easycrop.core.images.toImageSrc
import io.github.vinceglb.filekit.PlatformFile
import io.github.vinceglb.filekit.dialogs.uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream

/*actual fun newDiskCache(platformContext: PlatformContext): DiskCache? {
  return DiskCache.Builder()
    .directory(platformContext.cacheDir.resolve("image_cache"))
    .build()
}*/

/*actual val platformImageFilePickerType: FilePickerFileType = FilePickerFileType.Custom(
  listOf(
    "image/png",
    "image/jpeg",
    "image/jpg",
    "image/webp",
    "image/gif"
  )
)*/

actual suspend fun platformFileToImageSrc(
  file: PlatformFile,
  platformUtilities: PlatformUtilities
): ImageSrc? = file.uri.toImageSrc(platformUtilities.context)

actual fun directlyCompressImage(
  file: PlatformFile,
  platformUtilities: PlatformUtilities
): ByteArray? {
  val inputStream = platformUtilities.context.contentResolver.openInputStream(file.uri)
  return BitmapFactory
    .decodeStream(inputStream)
    ?.compressAsWebP()
}

actual fun cropImageNatively(
  file: PlatformFile,
  platformUtilities: PlatformUtilities,
  onCompressionStart: () -> Unit,
  onImageReady: (ByteArray) -> Unit,
  onCanceled: () -> Unit,
  coroutineScope: CoroutineScope
) = Unit

actual suspend fun ImageBitmap.compress(): ByteArray =
  this.asAndroidBitmap().compressAsWebP()

fun Bitmap.compressAsWebP(): ByteArray {
  val out = ByteArrayOutputStream()
  val compressionFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    Bitmap.CompressFormat.WEBP_LOSSLESS
  } else {
    Bitmap.CompressFormat.WEBP
  }
  this.compress(compressionFormat, 100, out)
  return out.toByteArray()
}

private object LocalAvatarBitmapCache {
  private const val MAX_DECODED_SIDE = 1024
  private val diskScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val memory = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
  }
  private val diskFilesBySource = mutableMapOf<String, MutableSet<String>>()

  fun invalidate(sourcePath: String) {
    val canonicalPath = runCatching { File(sourcePath).canonicalPath }.getOrDefault(File(sourcePath).absolutePath)
    val cachedFiles = synchronized(diskFilesBySource) { diskFilesBySource.remove(canonicalPath).orEmpty().toList() }
    cachedFiles.forEach { path -> runCatching { File(path).delete() } }
    val context = BuildConfig.applicationContext
    if (context != null) {
      val cacheKey = MessageDigest.getInstance("SHA-256").digest(canonicalPath.toByteArray()).joinToString("") { "%02x".format(it) }
      runCatching { File(File(context.cacheDir, "avatars_small"), "$cacheKey.png").delete() }
    }
    synchronized(memory) {
      memory.snapshot().keys.filter { it.startsWith("${canonicalPath}:") }.forEach { memory.remove(it) }
    }
  }

  suspend fun load(url: String): ImageBitmap? = withContext(Dispatchers.IO) {
    val context = BuildConfig.applicationContext ?: return@withContext null
    val sourcePath = runCatching { Uri.parse(url).path }.getOrNull()
      ?.takeIf { it.isNotBlank() } ?: return@withContext null
    val source = File(sourcePath)
    repeat(3) { if (!source.isFile) delay(150) }
    if (!source.isFile) return@withContext null
    val key = "${source.absolutePath}:${source.length()}:${source.lastModified()}:$url"
    val cacheDir = File(context.cacheDir, "avatars_small").apply { mkdirs() }
    val canonicalPath = runCatching { source.canonicalPath }.getOrDefault(source.absolutePath)
    val cacheMaterial = if (source.name.startsWith("chat_") && source.parentFile?.name == "avatars") canonicalPath else key
    val cacheKey = MessageDigest.getInstance("SHA-256").digest("$cacheMaterial:avatar-v2:$MAX_DECODED_SIDE".toByteArray()).joinToString("") { "%02x".format(it) }
    val cached = File(cacheDir, "$cacheKey.png")
    synchronized(diskFilesBySource) {
      diskFilesBySource.getOrPut(canonicalPath) { mutableSetOf() }.add(cached.absolutePath)
    }
    val bitmap = synchronized(memory) { memory.get(key) } ?: run {
      val cachedBitmap = if (cached.isFile) {
        runCatching { BitmapFactory.decodeFile(cached.absolutePath) }.getOrNull()
      } else null
      if (cached.isFile && cachedBitmap == null) {
        runCatching { cached.delete() }
      }
      val decoded = cachedBitmap ?: run {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        var sourceBitmap: Bitmap? = null
        repeat(3) { attempt ->
          val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
          BitmapFactory.decodeFile(source.absolutePath, bounds)
          if (bounds.outWidth > 0 && bounds.outHeight > 0) {
            var sample = 1
            while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > MAX_DECODED_SIDE) sample *= 2
            sourceBitmap = runCatching {
              BitmapFactory.decodeFile(source.absolutePath, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
              })
            }.getOrNull()
          }
          if (sourceBitmap == null && attempt < 2) delay(150)
        }
        sourceBitmap ?: return@withContext null
      }
      synchronized(memory) { memory.put(key, decoded) }
      if (cachedBitmap == null) {
        diskScope.launch {
          val temporary = File(cacheDir, "${cached.name}.${System.nanoTime()}.tmp")
          runCatching {
            temporary.outputStream().use { output ->
              check(decoded.compress(Bitmap.CompressFormat.PNG, 100, output))
              output.fd.sync()
            }
            android.system.Os.rename(temporary.absolutePath, cached.absolutePath)
          }.onFailure { temporary.delete() }
        }
      }
      decoded
    }
    bitmap.asImageBitmap()
  }
}

internal fun invalidateLocalAvatarCacheForPath(path: String) {
  LocalAvatarBitmapCache.invalidate(path)
}

internal fun invalidateLocalChatAvatarCache(chatId: String) {
  val safeId = chatId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "chat" }
  val context = BuildConfig.applicationContext ?: return
  invalidateLocalAvatarCacheForPath(File(context.filesDir, "avatars/chat_$safeId.webp").absolutePath)
}

actual suspend fun loadLocalAvatarImage(url: String): ImageBitmap? =
  LocalAvatarBitmapCache.load(url)


private object LocalChatMediaBitmapCache {
  private val memory = object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
  }

  suspend fun load(uri: String, maxSide: Int): ImageBitmap? = withContext(Dispatchers.IO) {
    val path = runCatching { Uri.parse(uri).path }.getOrNull()?.takeIf { it.isNotBlank() } ?: return@withContext null
    val file = File(path)
    if (!file.isFile || file.length() <= 0L || file.length() > 80L * 1024L * 1024L) return@withContext null
    val key = "${file.absolutePath}:${file.length()}:${file.lastModified()}:$maxSide"
    val bitmap = synchronized(memory) { memory.get(key) } ?: run {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(file.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0 || bounds.outWidth.toLong() * bounds.outHeight.toLong() > 100_000_000L) return@withContext null
      var sample = 1
      while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > maxSide.coerceAtLeast(64)) sample *= 2
      val decoded = runCatching { BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }) }.getOrNull() ?: return@withContext null
      synchronized(memory) { memory.put(key, decoded) }
      decoded
    }
    bitmap.asImageBitmap()
  }
}

actual suspend fun loadLocalChatMediaImage(uri: String, maxSide: Int): ImageBitmap? =
  LocalChatMediaBitmapCache.load(uri, maxSide)

actual suspend fun saveLocalChatMedia(file: PlatformFile, platformUtilities: PlatformUtilities): LocalChatMedia? = withContext(Dispatchers.IO) {
  runCatching {
    val context = platformUtilities.context
    val sourceUri = file.uri
    val mime = context.contentResolver.getType(sourceUri).orEmpty().lowercase()
    val sourceName = sourceUri.lastPathSegment.orEmpty().lowercase()
    val isGif = mime == "image/gif" || sourceName.endsWith(".gif")
    val isWebp = mime == "image/webp" || sourceName.endsWith(".webp")
    val directory = File(context.filesDir, "chat_media").apply { check(mkdirs() || isDirectory) }
    val id = generateUUID().replace(Regex("[^A-Za-z0-9_-]"), "")
    val destination = File(directory, "msg_${id}.${when { isGif -> "gif"; isWebp -> "webp"; else -> "jpg" }}")
    val temporary = File(directory, destination.name + ".tmp")
    val sourceTemp = File(directory, ".${id}.source")
    try {
      context.contentResolver.openInputStream(sourceUri).use { input ->
        requireNotNull(input) { "Не удалось открыть изображение" }
        sourceTemp.outputStream().use { output ->
          val buffer = ByteArray(32 * 1024)
          var total = 0L
          while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 80L * 1024L * 1024L) { "Файл изображения слишком большой" }
            output.write(buffer, 0, count)
          }
        }
      }
      if (isGif || isWebp) {
        sourceTemp.copyTo(temporary, overwrite = true)
      } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceTemp.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0 && bounds.outWidth.toLong() * bounds.outHeight.toLong() <= 100_000_000L) {
          "Повреждённое или слишком большое изображение"
        }
        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 1280) sample *= 2
        val bitmap = BitmapFactory.decodeFile(sourceTemp.absolutePath, BitmapFactory.Options().apply {
          inSampleSize = sample
          inPreferredConfig = Bitmap.Config.ARGB_8888
        }) ?: error("Не удалось декодировать изображение")
        try {
          val scale = minOf(1f, 1280f / maxOf(bitmap.width, bitmap.height))
          val resized = if (scale < 1f) Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1), true
          ) else bitmap
          try {
            temporary.outputStream().use { output ->
              check(resized.compress(Bitmap.CompressFormat.JPEG, 85, output))
            }
          } finally {
            if (resized !== bitmap) resized.recycle()
          }
        } finally {
          bitmap.recycle()
        }
      }
      check(temporary.renameTo(destination)) { "Не удалось сохранить изображение" }
      LocalChatMedia("file://${destination.absolutePath}", when { isGif -> "GIF"; isWebp -> "WEBP"; else -> "IMAGE" })
    } finally {
      sourceTemp.delete()
      temporary.delete()
    }
  }.getOrNull()
}


@Composable
actual fun LocalChatAnimatedMedia(
  uri: String,
  modifier: androidx.compose.ui.Modifier,
  contentScale: androidx.compose.ui.layout.ContentScale
) {
  val drawable by produceState<Drawable?>(null, uri) {
    value = withContext(Dispatchers.IO) {
      runCatching {
        val path = Uri.parse(uri).path ?: return@runCatching null
        val file = File(path)
        if (!file.isFile || file.length() <= 0L || file.length() > 80L * 1024L * 1024L) return@runCatching null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
          ImageDecoder.decodeDrawable(ImageDecoder.createSource(file)) { decoder, info, _ ->
            val width = info.size.width
            val height = info.size.height
            val scale = minOf(1f, 1280f / maxOf(width, height))
            if (scale < 1f) decoder.setTargetSize(
              (width * scale).toInt().coerceAtLeast(1),
              (height * scale).toInt().coerceAtLeast(1)
            )
          }
        } else {
          BitmapFactory.decodeFile(file.absolutePath)?.let { bitmap ->
            android.graphics.drawable.BitmapDrawable(null, bitmap)
          }
        }
      }.getOrNull()
    }
  }
  val currentDrawable = drawable
  val scaleType = if (contentScale == androidx.compose.ui.layout.ContentScale.Crop) {
    ImageView.ScaleType.CENTER_CROP
  } else ImageView.ScaleType.FIT_CENTER
  DisposableEffect(currentDrawable) {
    onDispose { (currentDrawable as? AnimatedImageDrawable)?.stop() }
  }
  if (currentDrawable != null) {
    AndroidView(
      modifier = modifier.aspectRatio(
        (currentDrawable.intrinsicWidth.toFloat() / currentDrawable.intrinsicHeight.coerceAtLeast(1)).coerceIn(.35f, 3f)
      ),
      factory = { context ->
        ImageView(context).apply {
          this.scaleType = scaleType
          setImageDrawable(currentDrawable)
          (currentDrawable as? AnimatedImageDrawable)?.start()
        }
      },
      update = { view ->
        view.scaleType = scaleType
        if (view.drawable !== currentDrawable) view.setImageDrawable(currentDrawable)
        (currentDrawable as? AnimatedImageDrawable)?.start()
      },
      onRelease = { view ->
        (view.drawable as? AnimatedImageDrawable)?.stop()
        view.setImageDrawable(null)
      }
    )
  } else {
    val bitmap by produceState<ImageBitmap?>(null, uri) {
      value = loadLocalChatMediaImage(uri, 1280)
    }
    val loadedBitmap = bitmap
    if (loadedBitmap != null) {
      androidx.compose.foundation.Image(
        loadedBitmap, null, modifier.aspectRatio(loadedBitmap.width.toFloat() / loadedBitmap.height), contentScale = contentScale
      )
    }
  }
}
