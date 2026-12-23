package app.octocon.app.utils

import android.content.Context
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream

actual val currentPlatform = DevicePlatform.Android

actual interface PlatformUtilities : CommonPlatformUtilities {
  val context: Context

  /**
   * Persist selected avatar bytes inside the app's private files directory.
   * Keep this implementation on the platform interface so every Android
   * PlatformUtilities implementation gets the same working local storage path.
   */
  override fun storeLocalAvatar(alterID: Int, bytes: ByteArray): String? =
    writeDownsampledAvatar(File(context.filesDir, "avatars/alter_$alterID.jpg"), bytes)

  override fun storeLocalChatAvatar(chatId: String, bytes: ByteArray): String? {
    val safeId = chatId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "chat" }
    return writeDownsampledChatAvatar(File(context.filesDir, "avatars/chat_$safeId.webp"), bytes)
  }

  override fun storeLocalSystemAvatar(bytes: ByteArray, fileName: String): String? {
    val safeName = fileName.substringAfterLast('/').substringAfterLast('\\')
      .replace(Regex("[^A-Za-z0-9._-]"), "_")
      .ifBlank { "system-avatar.jpg" }
    return writeDownsampledAvatar(File(context.filesDir, "avatars/system_$safeName"), bytes)
  }

  override fun invalidateLocalChatAvatarCache(chatId: String) {
    app.octocon.app.utils.invalidateLocalChatAvatarCache(chatId)
  }

  override fun deleteLocalChatAvatar(chatId: String) {
    invalidateLocalChatAvatarCache(chatId)
    runCatching {
      val safeId = chatId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "chat" }
      val root = File(context.filesDir, "avatars").canonicalFile
      // Remove the canonical chat avatar and any derived small/cache variants.
      root.listFiles()?.filter { file ->
        file.name == "chat_${safeId}.webp" ||
          file.name.startsWith("chat_${safeId}_") ||
          file.name.startsWith("chat_${safeId}.")
      }?.forEach { file ->
        runCatching {
          if (file.canonicalFile.parentFile == root) file.delete()
        }
      }
      // Also remove legacy small-avatar folders if this build has one.
      listOf("avatars_small", "avatar_cache").forEach { folderName ->
        val cacheRoot = File(context.filesDir, folderName).canonicalFile
        cacheRoot.listFiles()?.filter { it.name.contains(safeId) }?.forEach { file ->
          runCatching {
            if (file.canonicalFile.parentFile == cacheRoot) file.delete()
          }
        }
      }
    }
  }

  override fun deleteLocalChatMedia(uri: String) {
    runCatching {
      val raw = uri.removePrefix("file://")
      val file = File(raw).canonicalFile
      val mediaRoot = File(context.filesDir, "chat_media").canonicalFile
      // Only delete files directly owned by chat_media; never follow arbitrary URIs.
      if (file.parentFile == mediaRoot) file.delete()
    }
  }

  override fun deleteLocalAvatar(avatarPath: String) {
    invalidateLocalAvatarCacheForPath(avatarPath.removePrefix("file://"))
    val rawPath = avatarPath.removePrefix("file://")
    val file = File(rawPath).canonicalFile
    val avatarRoot = File(context.filesDir, "avatars").canonicalFile
    if (file.toPath().startsWith(avatarRoot.toPath())) file.delete()
  }
}

private fun writeDownsampledChatAvatar(destination: File, bytes: ByteArray): String? {
  return runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported image" }
    var sample = 1
    while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 768) sample *= 2
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply {
      inSampleSize = sample
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }) ?: error("Unable to decode chat avatar")
    val side = minOf(decoded.width, decoded.height)
    val square = Bitmap.createBitmap(decoded, (decoded.width - side) / 2, (decoded.height - side) / 2, side, side)
    try {
      val output = if (side > 320) Bitmap.createScaledBitmap(square, 320, 320, true) else square
      try {
        destination.parentFile?.mkdirs()
        val temporary = File(destination.parentFile, destination.name + ".tmp")
        FileOutputStream(temporary).use { stream ->
          val format = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R)
            Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP
          check(output.compress(format, 88, stream))
          stream.fd.sync()
        }
        if (!temporary.renameTo(destination)) {
          temporary.copyTo(destination, overwrite = true)
          temporary.delete()
        }
      } finally { if (output !== square) output.recycle() }
    } finally { square.recycle(); decoded.recycle() }
    "file://${destination.absolutePath}"
  }.getOrNull()
}

private fun writeDownsampledAvatar(destination: File, bytes: ByteArray): String? {
  return runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Unsupported image" }

    var sample = 1
    while (bounds.outWidth / (sample * 2) >= 256 && bounds.outHeight / (sample * 2) >= 256) {
      sample *= 2
    }
    val options = BitmapFactory.Options().apply {
      inSampleSize = sample
      inPreferredConfig = Bitmap.Config.RGB_565
    }
    val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
      ?: error("Unable to decode selected image")
    val scale = minOf(1f, 256f / maxOf(decoded.width, decoded.height))
    val output = if (scale < 1f) Bitmap.createScaledBitmap(
      decoded,
      (decoded.width * scale).toInt().coerceAtLeast(1),
      (decoded.height * scale).toInt().coerceAtLeast(1),
      true
    ) else decoded
    destination.parentFile?.mkdirs()
    val temporary = File(destination.parentFile, destination.name + ".tmp")
    FileOutputStream(temporary).use { stream ->
      check(output.compress(Bitmap.CompressFormat.JPEG, 86, stream)) { "Unable to encode avatar" }
      stream.fd.sync()
    }
    if (!temporary.renameTo(destination)) {
      temporary.copyTo(destination, overwrite = true)
      temporary.delete()
    }
    if (output !== decoded) output.recycle()
    decoded.recycle()
    "file://${destination.absolutePath}"
  }.getOrNull()
}

actual interface PlatformDelegate

actual object BuildConfig : BuildConfigInterface {
  var applicationContext: Context? = null

  override fun isDebug(): Boolean {
    if(applicationContext == null)
      return false

    return 0 != applicationContext!!.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE
  }
}
