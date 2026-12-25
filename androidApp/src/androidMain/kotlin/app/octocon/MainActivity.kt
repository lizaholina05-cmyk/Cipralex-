package app.octocon

import android.content.Context
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.app.AlarmManager
import android.content.Intent
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.WindowManager
import android.view.FrameMetrics
import android.view.Window
import android.os.Handler
import android.os.Looper
import android.system.Os
import android.system.OsConstants
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.edit
import androidx.documentfile.provider.DocumentFile
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import app.octocon.app.AndroidAppWrapper
import app.octocon.app.Settings
import app.octocon.app.ui.model.RootComponent
import app.octocon.app.ui.model.RootComponentImpl
import app.octocon.app.utils.BuildConfig
import app.octocon.app.utils.ColorSchemeParams
import app.octocon.app.utils.ExitApplicationType
import app.octocon.app.utils.PlatformEvent
import app.octocon.app.utils.PlatformUtilities
import app.octocon.app.utils.LocalChatMedia
import app.octocon.app.utils.WebURLOpenBehavior
import app.octocon.app.utils.platformLog
import app.octocon.glance.FrontWidget
import app.octocon.glance.FrontWidgetWorker
import app.octocon.util.createSharedPreferences
import app.octocon.util.getSavedSettings
import com.arkivanov.decompose.defaultComponentContext
import com.google.firebase.messaging.FirebaseMessaging
import com.nimbusds.jose.EncryptionMethod
import com.nimbusds.jose.JWEAlgorithm
import com.nimbusds.jose.JWEHeader
import com.nimbusds.jose.JWEObject
import com.nimbusds.jose.Payload
import com.nimbusds.jose.crypto.RSAEncrypter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withContext
import java.security.GeneralSecurityException
import java.util.UUID
import java.security.KeyFactory
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val SETTINGS_KEY = "SERIALIZED_SETTINGS"
private const val ENCRYPTED_PREFS_FILE = "encrypted_prefs.txt"
private const val FRONT_NOTIFICATION_CHANNEL = "local_front_status"
private const val FRONT_NOTIFICATION_ID = 4101
private const val FRONT_CHANGE_NOTIFICATION_ID = 4102
// Process-lifetime scope for backup and file operations that must survive Activity recreation.
private val mainActivityBackgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
private const val FRONT_NOTIFICATION_PERMISSION_REQUEST = 4103

private val alphabet = listOf(
  'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'J', 'K', 'L', 'M',
  'N', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z',
  '2', '3', '4', '5', '6', '7', '8', '9'
)

class MainActivity : AppCompatActivity() {
  companion object {
    @Volatile private var crashHandlerInstalled = false
  }

  private fun installCrashLogger() {
    synchronized(MainActivity::class.java) {
      if (crashHandlerInstalled) return
      val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
      Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
        val stackTrace = java.io.StringWriter().also { writer ->
          throwable.printStackTrace(java.io.PrintWriter(writer))
        }.toString()
        val report = "\n=== ${java.time.Instant.now()} | thread=${thread.name} ===\n$stackTrace\n"
        runCatching { filesDir.resolve("crash_log.txt").appendText(report) }
        Log.e("CipraconCrash", "Uncaught exception on ${thread.name}: $stackTrace", throwable)
        previousHandler?.uncaughtException(thread, throwable)
      }
      crashHandlerInstalled = true
    }
  }
  private lateinit var context: Context
  private var rootComponent: RootComponent? = null
  private var journalReminderReceiverRegistered = false
  private val journalReminderClearedReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
      rootComponent?.api?.refreshLocalGlobalJournals()
    }
  }
  private var pendingJsonDocumentCallback: ((String) -> Unit)? = null
  private var pendingDebugAvatarFolderCallback: ((List<String>, String?) -> Unit)? = null
  private var pendingBackupImportCallback: ((String?) -> Unit)? = null
  private var pendingBackupExportCallback: ((String?) -> Unit)? = null
  private val selectedBackupArchive get() = filesDir.resolve("octocon-selected-backup.zip")

  private val createBackupDocumentLauncher =
    registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
      val callback = pendingBackupExportCallback
      pendingBackupExportCallback = null
      if (uri == null) {
        callback?.invoke(null)
      } else {
        mainActivityBackgroundScope.launch(Dispatchers.IO) {
          val result = runCatching {
            val archive = filesDir.resolve("octocon-export-backup.tmp.zip")
            buildBackupArchive(archive)
            try {
              contentResolver.openOutputStream(uri)?.use { output ->
                archive.inputStream().buffered().use { input -> input.copyTo(output) }
              } ?: error("Не удалось открыть выбранный файл для записи")
            } finally {
              archive.delete()
            }
            ""
          }.getOrElse { it.message ?: "Не удалось сохранить резервную копию." }
          withContext(Dispatchers.Main) { callback?.invoke(result) }
        }
      }
    }

  private val openBackupDocumentLauncher =
    registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      val callback = pendingBackupImportCallback
      pendingBackupImportCallback = null
      if (uri == null) {
        callback?.invoke(null)
      } else {
        mainActivityBackgroundScope.launch(Dispatchers.IO) {
          val result = runCatching {
            selectedBackupArchive.delete()
            contentResolver.openInputStream(uri)?.use { input ->
              java.io.FileOutputStream(selectedBackupArchive).use { output ->
                val buffer = ByteArray(32 * 1024)
                var total = 0L
                while (true) {
                  val count = input.read(buffer)
                  if (count < 0) break
                  total += count
                  require(total <= 512L * 1024L * 1024L) { "Архив превышает лимит 512 МБ." }
                  output.write(buffer, 0, count)
                }
              }
            } ?: error("Не удалось прочитать выбранный архив")
            val validationStage = validateBackupArchive(selectedBackupArchive)
            validationStage.deleteRecursively()
            ""
          }.getOrElse {
            selectedBackupArchive.delete()
            it.message ?: "Не удалось проверить резервную копию."
          }
          withContext(Dispatchers.Main) { callback?.invoke(result) }
        }
      }
    }

  private var debugAvatarTreeUri: Uri? = null
  private val openJsonDocumentLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      val callback = pendingJsonDocumentCallback
      mainActivityBackgroundScope.launch(Dispatchers.IO) {
        val content = runCatching { contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
        withContext(Dispatchers.Main) {
          if (content != null) callback?.invoke(content)
          else Toast.makeText(this@MainActivity, "Не удалось прочитать файл", Toast.LENGTH_SHORT).show()
        }
      }
    }
    pendingJsonDocumentCallback = null
  }

  private val openDebugAvatarFolderLauncher =
    registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
      val callback = pendingDebugAvatarFolderCallback
      pendingDebugAvatarFolderCallback = null
      if (treeUri == null) {
        callback?.invoke(emptyList(), "Выбор папки отменён.")
      } else {
        val permission = runCatching {
          contentResolver.takePersistableUriPermission(
            treeUri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
          )
        }.recoverCatching {
          contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (permission.isSuccess) debugAvatarTreeUri = treeUri
        if (permission.isFailure) {
          callback?.invoke(emptyList(), "Не удалось сохранить разрешение на чтение корневой папки: " + (permission.exceptionOrNull()?.message ?: "нет доступа"))
        } else {
          mainActivityBackgroundScope.launch(Dispatchers.IO) {
            val found = linkedSetOf<String>()
            val visited = mutableSetOf<String>()
            fun logFolderError(label: String, error: Throwable) {
              runCatching {
                val file = filesDir.resolve("crash_log.txt")
                file.appendText(
                  "\n[Тест аватарок / DocumentFile] $label; класс: ${error::class.java.name}; message: ${error.message}\n" +
                    error.stackTraceToString().takeLast(16_000) + "\n"
                )
              }
              Log.e("CipraconCrash", "[Тест аватарок / DocumentFile] $label; класс: ${error::class.java.name}; message: ${error.message}", error)
            }
            val result = runCatching {
              val hasPersistedReadPermission = contentResolver.persistedUriPermissions.any {
                it.uri == treeUri && it.isReadPermission
              }
              check(hasPersistedReadPermission) { "Нет treeUri в persistedUriPermissions: $treeUri" }
              // fromTreeUri вызывается ровно один раз — только для URI, возвращённого системным picker.
              val root = DocumentFile.fromTreeUri(this@MainActivity, treeUri)
                ?: error("DocumentFile не открыл корневой treeUri: $treeUri")
              fun visit(directory: DocumentFile) {
                val directoryKey = directory.uri.toString()
                if (!visited.add(directoryKey)) return
                val children = try {
                  directory.listFiles()
                } catch (error: Throwable) {
                  logFolderError("Не удалось перечислить папку $directoryKey", error)
                  return
                }
                children.forEach { child ->
                  try {
                    if (child.isDirectory) {
                      visit(child)
                    } else if (child.isFile) {
                      val childUri = child.uri
                      val name = child.name ?: childUri.lastPathSegment ?: "без имени"
                      val extension = name.substringAfterLast('.', "").lowercase()
                      if (extension in setOf("jpg", "jpeg", "png", "webp")) {
                        // Сохраняем ровно documentFile.uri; content:// вручную не собираем.
                        found.add(childUri.toString())
                      }
                    }
                  } catch (error: Throwable) {
                    val childName = runCatching { child.name ?: child.uri.toString() }.getOrDefault("неизвестный файл")
                    logFolderError("Не удалось обработать элемент $childName в $directoryKey", error)
                  }
                }
              }
              visit(root)
              found.toList()
            }
            withContext(Dispatchers.Main) {
              result.onSuccess { uris ->
                callback?.invoke(
                  uris,
                  if (uris.isEmpty()) "Не удалось прочитать изображения. Проверь разрешение корневой папки; подробности записаны в CipraconCrash."
                  else null
                )
              }.onFailure { error ->
                logFolderError("Ошибка обхода корневой папки $treeUri", error)
                callback?.invoke(emptyList(), "Не удалось прочитать папку: " + (error.message ?: "нет доступа"))
              }
            }
          }
        }
      }
    }

  private val sharedPreferences by lazy { createSharedPreferences(context) }

  private fun saveSettings(settings: Settings) {
    val previousDisableFrontNotification =
      getSavedSettings(sharedPreferences).disableFrontStatusNotification
    val json = settings.serialize()
    sharedPreferences.edit { putString(SETTINGS_KEY, json) }

    if (previousDisableFrontNotification != settings.disableFrontStatusNotification) {
      // Update only the persistent front-status notification; leave other notifications untouched.
      refreshFrontNotification()
    }
  }

  private val settings: Settings
    get() = getSavedSettings(sharedPreferences)

  private val platformEventFlow = MutableSharedFlow<PlatformEvent>(replay = 3)

  private fun isBackupRootFile(name: String): Boolean =
    name == "chats.json" || name == "chat_messages.json" ||
      name == "octocon-pk-member-map.json" || name == "octocon-pk-imported.json" ||
      name.matches(Regex("octocon-local-[A-Za-z0-9._-]+\\.json")) ||
      name.matches(Regex("system_avatar\\.[A-Za-z0-9]{1,8}"))

  private fun isBackupPathAllowed(path: String, directory: Boolean): Boolean {
    if (path.isBlank() || path.startsWith("/") || path.contains('\\') || path.contains(':')) return false
    val parts = path.split('/')
    if (parts.any { it.isBlank() || it == "." || it == ".." }) return false
    if (parts.size == 1) {
      return if (directory) parts[0] in setOf("avatars", "avatars_small", "chat_media", "chat_avatars", "avatars_backup")
      else isBackupRootFile(parts[0])
    }
    if (parts[0] !in setOf("avatars", "avatars_small", "chat_media", "chat_avatars", "avatars_backup")) return false
    return true
  }

  private fun buildBackupArchive(destination: java.io.File) {
    destination.parentFile?.mkdirs()
    destination.delete()
    java.util.zip.ZipOutputStream(java.io.BufferedOutputStream(destination.outputStream())).use { zip ->
      fun addFile(file: java.io.File, entry: String) {
        if (!file.isFile) return
        zip.putNextEntry(java.util.zip.ZipEntry(entry))
        file.inputStream().buffered().use { it.copyTo(zip) }
        zip.closeEntry()
      }
      filesDir.listFiles().orEmpty().forEach { file ->
        if (file.isFile && isBackupRootFile(file.name)) addFile(file, file.name)
      }
      listOf("avatars", "avatars_small", "chat_media", "chat_avatars", "avatars_backup").forEach { folder ->
        val root = filesDir.resolve(folder)
        root.walkTopDown().filter { it.isFile }.forEach { file ->
          addFile(file, folder + "/" + file.relativeTo(root).path.replace(java.io.File.separatorChar, '/'))
        }
      }
    }
    check(destination.isFile && destination.length() > 0L) { "Резервная копия пуста." }
  }

  private fun validateBackupArchive(archive: java.io.File): java.io.File {
    check(archive.isFile && archive.length() > 0L) { "Файл резервной копии пуст." }
    val stage = filesDir.resolve("backup-restore-stage")
    stage.deleteRecursively()
    check(stage.mkdirs() || stage.isDirectory) { "Не удалось подготовить проверку архива." }
    var totalBytes = 0L
    var entries = 0
    val seen = mutableSetOf<String>()
    try {
      java.util.zip.ZipInputStream(archive.inputStream().buffered()).use { zip ->
        while (true) {
          val entry = zip.nextEntry ?: break
          entries++
          require(entries <= 20_000) { "В архиве слишком много файлов." }
          val name = entry.name
          require(isBackupPathAllowed(name.removeSuffix("/"), entry.isDirectory)) {
            "Недопустимый путь в архиве: $name"
          }
          require(seen.add(name)) { "Повторяющийся файл в архиве: $name" }
          val target = stage.resolve(name).canonicalFile
          require(target.path.startsWith(stage.canonicalPath + java.io.File.separator)) {
            "Недопустимый путь в архиве: $name"
          }
          if (entry.isDirectory) {
            check(target.mkdirs() || target.isDirectory)
          } else {
            target.parentFile?.mkdirs()
            java.io.FileOutputStream(target).use { output ->
              val buffer = ByteArray(32 * 1024)
              while (true) {
                val count = zip.read(buffer)
                if (count < 0) break
                totalBytes += count
                require(totalBytes <= 512L * 1024L * 1024L) { "Распакованный архив превышает лимит 512 МБ." }
                output.write(buffer, 0, count)
              }
            }
            if (name.endsWith(".json", ignoreCase = true)) {
              val json = target.readText(Charsets.UTF_8)
              val tokener = org.json.JSONTokener(json)
              tokener.nextValue()
              check(tokener.nextClean() == '\u0000') { "В JSON-файле есть лишние данные: $name" }
            }
          }
          zip.closeEntry()
        }
      }
      check(stage.resolve("octocon-local-alters.json").isFile) {
        "В архиве нет обязательного файла octocon-local-alters.json."
      }
      check(stage.walkTopDown().any { it.isFile }) { "В архиве нет данных." }
      return stage
    } catch (error: Throwable) {
      stage.deleteRecursively()
      throw error
    }
  }

  private fun applyBackupArchive(archive: java.io.File) {
    val stage = validateBackupArchive(archive)
    val rollback = filesDir.resolve("backup-restore-rollback")
    rollback.deleteRecursively()
    check(rollback.mkdirs() || rollback.isDirectory)
    val targets = stage.walkTopDown().filter { it.isFile }.toList()
    val includedStatsReset = targets.any { it.relativeTo(stage).path == "octocon-local-stats-reset.json" }
    val touched = linkedSetOf<String>().apply {
      addAll(targets.map { it.relativeTo(stage).path })
      if (!includedStatsReset) add("octocon-local-stats-reset.json")
    }
    try {
      touched.forEach { relative ->
        val destination = filesDir.resolve(relative)
        check(!destination.exists() || destination.isFile) { "Путь назначения не является файлом: $relative" }
        if (destination.isFile) {
          val old = rollback.resolve(relative)
          old.parentFile?.mkdirs()
          destination.copyTo(old, overwrite = true)
        }
      }
      try {
        targets.forEach { staged ->
          val relative = staged.relativeTo(stage).path
          val destination = filesDir.resolve(relative)
          destination.parentFile?.mkdirs()
          val replacement = destination.resolveSibling(destination.name + ".restore-tmp")
          try {
            staged.copyTo(replacement, overwrite = true)
            check(replacement.renameTo(destination)) { "Не удалось заменить $relative" }
          } finally {
            replacement.delete()
          }
        }
        if (!includedStatsReset) {
          val staleStatsReset = filesDir.resolve("octocon-local-stats-reset.json")
          check(!staleStatsReset.exists() || staleStatsReset.delete()) {
            "Не удалось удалить отсутствующий в копии файл статистики."
          }
        }
      } catch (error: Throwable) {
        touched.forEach { relative ->
          val old = rollback.resolve(relative)
          val destination = filesDir.resolve(relative)
          if (old.isFile) {
            destination.parentFile?.mkdirs()
            old.copyTo(destination, overwrite = true)
          } else {
            destination.delete()
          }
        }
        throw error
      }
    } finally {
      stage.deleteRecursively()
      rollback.deleteRecursively()
    }
  }

  @OptIn(DelicateCoroutinesApi::class)
  private val platformUtilities = object : PlatformUtilities {
    override fun exitApplication(exitApplicationType: ExitApplicationType) {
      window.setFlags(
        WindowManager.LayoutParams.FLAG_SECURE,
        WindowManager.LayoutParams.FLAG_SECURE
      )
      finishAffinity()
    }

    override fun saveSettings(settings: Settings) {
      this@MainActivity.saveSettings(settings)
    }

    override fun areJournalReminderNotificationsEnabled(): Boolean =
      JournalReminderScheduler.areNotificationsEnabled(this@MainActivity)

    override fun openJournalReminderNotificationSettings() {
      val intent = Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(AndroidSettings.EXTRA_APP_PACKAGE, packageName)
      }
      runCatching { startActivity(intent) }
    }

    override fun canScheduleExactJournalReminders(): Boolean =
      JournalReminderScheduler.canScheduleExactAlarms(this@MainActivity)

    override fun openExactJournalReminderSettings() {
      val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).setData(Uri.parse("package:$packageName"))
      } else {
        Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
      }
      runCatching { startActivity(intent) }
    }

    override fun scheduleJournalReminder(entryID: String, triggerAtMillis: Long, exact: Boolean): Boolean =
      JournalReminderScheduler.schedule(this@MainActivity, entryID, triggerAtMillis, exact)

    override fun cancelJournalReminder(entryID: String) =
      JournalReminderScheduler.cancel(this@MainActivity, entryID)

    override fun rescheduleJournalReminders() =
      JournalReminderScheduler.rescheduleAll(this@MainActivity)

    override fun openJsonDocument(onDocumentContent: (String) -> Unit) {
      pendingJsonDocumentCallback = onDocumentContent
      openJsonDocumentLauncher.launch(arrayOf("application/json", "text/json", "text/plain"))
    }

    override fun selectDebugAvatarFolder(onResult: (List<String>, String?) -> Unit) {
      pendingDebugAvatarFolderCallback = onResult
      openDebugAvatarFolderLauncher.launch(null)
    }

    override fun readDebugAvatarImage(uri: String): ByteArray =
      contentResolver.openInputStream(Uri.parse(uri))?.use { it.readBytes() }
        ?: error("Не удалось прочитать изображение или отсутствует разрешение")

    override fun storeDebugChatMedia(uri: String): LocalChatMedia? = runCatching {
      val sourceUri = Uri.parse(uri)
      val mime = contentResolver.getType(sourceUri).orEmpty().lowercase()
      val isGif = mime == "image/gif" || sourceUri.lastPathSegment.orEmpty().lowercase().endsWith(".gif")
      val isWebp = mime == "image/webp" || sourceUri.lastPathSegment.orEmpty().lowercase().endsWith(".webp")
      val directory = filesDir.resolve("chat_media").apply { check(mkdirs() || isDirectory) }
      val extension = when { isGif -> "gif"; isWebp -> "webp"; else -> "jpg" }
      val destination = directory.resolve("msg_${UUID.randomUUID()}.$extension")
      val bytes = contentResolver.openInputStream(sourceUri)?.use { input ->
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
          val count = input.read(buffer)
          if (count < 0) break
          total += count
          require(total <= 80L * 1024L * 1024L) { "Файл слишком большой" }
          output.write(buffer, 0, count)
        }
        output.toByteArray()
      } ?: error("Не удалось прочитать изображение")
      require(bytes.isNotEmpty()) { "Пустой файл" }
      if (isGif || isWebp) destination.writeBytes(bytes) else {
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Повреждённое изображение" }
        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 1280) sample *= 2
        val bitmap = android.graphics.BitmapFactory.decodeByteArray(
          bytes, 0, bytes.size,
          android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
          }
        ) ?: error("Не удалось декодировать изображение")
        try {
          val scale = minOf(1f, 1280f / maxOf(bitmap.width, bitmap.height))
          val resized = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(
            bitmap, (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1), true
          ) else bitmap
          try {
            destination.outputStream().use { output ->
              check(resized.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, output))
            }
          } finally { if (resized !== bitmap) resized.recycle() }
        } finally { bitmap.recycle() }
      }
      LocalChatMedia("file://" + destination.absolutePath, when { isGif -> "GIF"; isWebp -> "WEBP"; else -> "IMAGE" })
    }.getOrNull()

    override fun debugFileExists(uri: String): Boolean? = runCatching {
      val path = Uri.parse(uri).path ?: return@runCatching false
      java.io.File(path).isFile
    }.getOrNull()

    override fun debugChatAvatarBackupExists(): Boolean =
      filesDir.resolve("avatars_backup/chats/chat_avatar_urls.json").isFile

    override fun debugCreateChatAvatarBackup(avatarUrlsJson: String): Boolean = runCatching {
      val root = filesDir.resolve("avatars_backup/chats")
      val mapping = root.resolve("chat_avatar_urls.json")
      if (mapping.isFile) return@runCatching true
      check(root.mkdirs() || root.isDirectory)
      val backup = root.resolve("chat_avatars")
      check(backup.mkdirs() || backup.isDirectory)
      filesDir.resolve("avatars").listFiles().orEmpty()
        .filter { it.isFile && it.name.startsWith("chat_") && it.name.endsWith(".webp") }
        .forEach { it.copyTo(backup.resolve(it.name), overwrite = true) }
      val temp = root.resolve("chat_avatar_urls.json.tmp")
      temp.writeText(avatarUrlsJson)
      check(temp.renameTo(mapping)) { "Не удалось атомарно сохранить chat_avatar_urls.json" }
      true
    }.getOrDefault(false)

    override fun debugRestoreChatAvatarFiles(): Boolean = runCatching {
      val root = filesDir.resolve("avatars_backup/chats")
      if (!root.resolve("chat_avatar_urls.json").isFile) return@runCatching false
      val destination = filesDir.resolve("avatars").apply { mkdirs() }
      destination.listFiles().orEmpty()
        .filter { it.isFile && it.name.startsWith("chat_") && it.name.endsWith(".webp") }
        .forEach { it.delete() }
      root.resolve("chat_avatars").listFiles().orEmpty()
        .filter { it.isFile && it.name.startsWith("chat_") && it.name.endsWith(".webp") }
        .forEach { it.copyTo(destination.resolve(it.name), overwrite = true) }
      true
    }.getOrDefault(false)

    override fun debugDeleteChatAvatarBackup() {
      val root = filesDir.resolve("avatars_backup/chats")
      root.resolve("chat_avatars").deleteRecursively()
      root.resolve("chat_avatar_urls.json").delete()
      root.resolve("chat_avatar_urls.json.tmp").delete()
      if (root.listFiles().isNullOrEmpty()) root.delete()
      val parent = filesDir.resolve("avatars_backup")
      if (parent.listFiles().isNullOrEmpty()) parent.delete()
    }

    private val debugFrameLock = Any()
    private val debugFrameDurations = mutableListOf<Long>()
    private var debugFrameListener: Window.OnFrameMetricsAvailableListener? = null
    private var debugFrameLabel = ""

    override fun startDebugFrameMetrics(label: String): Boolean {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return false
      synchronized(debugFrameLock) {
        if (debugFrameListener != null) return false
        debugFrameDurations.clear()
        debugFrameLabel = label
        val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
          synchronized(debugFrameLock) {
            debugFrameDurations.add(metrics.getMetric(FrameMetrics.TOTAL_DURATION))
          }
        }
        debugFrameListener = listener
        window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
      }
      return true
    }

    override fun stopDebugFrameMetrics(): String {
      val listener = synchronized(debugFrameLock) {
        val current = debugFrameListener
        debugFrameListener = null
        current
      } ?: return "Замер FPS не запущен."
      window.removeOnFrameMetricsAvailableListener(listener)
      val snapshot = synchronized(debugFrameLock) {
        debugFrameLabel to debugFrameDurations.toList().also { debugFrameDurations.clear() }
      }
      val samples = snapshot.second
      if (samples.isEmpty()) return "Замер «" + snapshot.first + "»: кадров не зарегистрировано."
      val sorted = samples.sorted()
      val average = samples.average() / 1_000_000.0
      val maximum = sorted.last() / 1_000_000.0
      val p95 = sorted[((sorted.size * 0.95).toInt()).coerceIn(0, sorted.lastIndex)] / 1_000_000.0
      val slow = samples.count { it > 16_600_000L }
      val severe = samples.count { it > 33_000_000L }
      val fps = if (average > 0) 1000.0 / average else 0.0
      val report = "Профиль: " + snapshot.first +
        "\nКадров: " + samples.size +
        "\nСредний кадр: " + String.format(java.util.Locale.US, "%.2f мс (≈ %.1f FPS)", average, fps) +
        "\nМаксимальный кадр: " + String.format(java.util.Locale.US, "%.2f мс", maximum) +
        "\nP95: " + String.format(java.util.Locale.US, "%.2f мс", p95) +
        "\nМедленные >16,6 мс: " + slow + " (" + (slow * 100.0 / samples.size).toInt() + "%)" +
        "\nОчень медленные >33 мс: " + severe
      filesDir.resolve("perf_log.txt").appendText("\n[" + snapshot.first + "] " + java.time.Instant.now() + "\n" + report + "\n")
      Log.i("CipraconPerf", report)
      return report
    }

    override fun debugBuildInfo(): String {
      val info = packageManager.getPackageInfo(packageName, 0)
      val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
      return "versionName=" + (info.versionName ?: "unknown") + "; versionCode=" + code + "; commit=unknown"
    }

    override fun debugStorageReport(): String {
      return listOf("avatars", "avatars_small", "chat_media", "chat_avatars").joinToString("\n") { name ->
        val files = filesDir.resolve(name).walkTopDown().filter { it.isFile }.toList()
        val bytes = files.sumOf { it.length() }
        name + ": " + files.size + " файлов, " +
          String.format(java.util.Locale.US, "%.2f КБ (%.2f МБ)", bytes / 1024.0, bytes / (1024.0 * 1024.0))
      }
    }

    override fun debugRoundTripBackup(): String {
      val root = filesDir.resolve("debug_backups")
      check(root.mkdirs() || root.isDirectory)
      val snapshot = root.resolve("round_trip_" + System.currentTimeMillis())
      val restored = snapshot.resolve("restored_copy")
      check(snapshot.mkdirs())
      val rootPath = root.canonicalPath + java.io.File.separator
      val sourceFiles = filesDir.walkTopDown().filter {
        it.isFile && !it.canonicalPath.startsWith(rootPath)
      }.toList()
      sourceFiles.forEach { source ->
        val destination = snapshot.resolve(source.relativeTo(filesDir).path)
        destination.parentFile?.mkdirs()
        source.copyTo(destination, overwrite = true)
      }
      val snapshotFiles = snapshot.walkTopDown().filter {
        it.isFile && !it.canonicalPath.startsWith(restored.canonicalPath + java.io.File.separator)
      }.toList()
      snapshotFiles.forEach { source ->
        val destination = restored.resolve(source.relativeTo(snapshot).path)
        destination.parentFile?.mkdirs()
        source.copyTo(destination, overwrite = true)
      }
      val original = sourceFiles.associateBy { it.relativeTo(filesDir).path }
      val copy = restored.walkTopDown().filter { it.isFile }
        .associateBy { it.relativeTo(restored).path }
      val mismatches = original.keys.union(copy.keys).filter { path ->
        val first = original[path]
        val second = copy[path]
        first == null || second == null || !first.readBytes().contentEquals(second.readBytes())
      }
      return "Изолированный backup round-trip: " + (if (mismatches.isEmpty()) "PASS" else "FAIL") +
        "\nФайлов скопировано: " + sourceFiles.size +
        "\nФайлов восстановлено в отдельную копию: " + copy.size +
        "\nРасхождений: " + mismatches.size +
        (if (mismatches.isEmpty()) "" else "\n" + mismatches.take(20).joinToString("\n")) +
        "\nИсходные пользовательские файлы не удалялись и не перезаписывались.\nПапка: " + snapshot.relativeTo(filesDir)
    }

    override fun sendDebugNotification(): Boolean {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
      ) return false
      return runCatching {
        val notification = NotificationCompat.Builder(this@MainActivity, FRONT_NOTIFICATION_CHANNEL)
          .setSmallIcon(R.drawable.ic_stat_name)
          .setContentTitle("Cipracon")
          .setContentText("Фронт: тест")
          .setPriority(NotificationCompat.PRIORITY_DEFAULT)
          .setAutoCancel(true)
          .build()
        NotificationManagerCompat.from(this@MainActivity).notify(4103, notification)
        true
      }.getOrDefault(false)
    }

    override fun simulateDebugCrash() {
      Handler(Looper.getMainLooper()).post {
        throw IllegalStateException("Cipracon debug crash simulation")
      }
    }

    override fun readLocalData(fileName: String): String? =
      runCatching { context.filesDir.resolve(fileName).takeIf { it.isFile }?.readText() }.getOrNull()

    override fun readLocalDataStrict(fileName: String): String? {
      val file = context.filesDir.resolve(fileName)
      if (!file.exists()) return null
      check(file.isFile) { "Локальный файл $fileName не является обычным файлом." }
      return file.readText()
    }

    override fun localDataRevision(fileName: String): String {
      val file = context.filesDir.resolve(fileName)
      if (!file.exists()) return "missing"
      check(file.isFile) { "Локальный файл $fileName не является обычным файлом." }
      val stat = Os.stat(file.absolutePath)
      return "${stat.st_dev}:${stat.st_ino}:${stat.st_size}:${stat.st_mtime}"
    }

    override fun readPerfLog(): String? = readLocalData("perf_log.txt")
    override fun clearPerfLog() = writeLocalData("perf_log.txt", "")

    override fun writeLocalData(fileName: String, contents: String) {
      val target = context.filesDir.resolve(fileName)
      val parent = target.parentFile ?: context.filesDir
      check(parent.isDirectory || parent.mkdirs()) {
        "Не удалось создать каталог для локального файла ${target.name}."
      }

      // Keep the temporary file beside the target so rename stays on the same filesystem.
      val temp = java.io.File.createTempFile(".${target.name}.", ".tmp", parent)
      try {
        java.io.FileOutputStream(temp).use { output ->
          output.write(contents.toByteArray(Charsets.UTF_8))
          output.fd.sync()
        }

        // POSIX rename atomically replaces an existing regular file on the same filesystem.
        Os.rename(temp.absolutePath, target.absolutePath)

        // Persist the directory entry where supported; the data file itself was already fsynced.
        runCatching {
          val directoryFd = Os.open(
            parent.absolutePath,
            OsConstants.O_RDONLY,
            0
          )
          try {
            Os.fsync(directoryFd)
          } finally {
            Os.close(directoryFd)
          }
        }.onFailure {
          Log.w("CipraconStorage", "Не удалось синхронизировать каталог локальных данных", it)
        }
      } finally {
        if (temp.exists()) temp.delete()
      }
    }

    private val fullBackupFile get() = context.filesDir.resolve("octocon-full-backup.zip")

    override fun localBackupInfo(): String? = fullBackupFile.takeIf { it.isFile }?.let {
      "Создана: " + java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(it.lastModified())) +
        "\nРазмер: " + android.text.format.Formatter.formatShortFileSize(context, it.length())
    }

    override fun createLocalBackup(): Boolean = runCatching {
      val temp = context.filesDir.resolve("octocon-full-backup.zip.tmp")
      buildBackupArchive(temp)
      val old = context.filesDir.resolve("octocon-full-backup.zip.old")
      if (fullBackupFile.exists()) check(fullBackupFile.renameTo(old))
      if (!temp.renameTo(fullBackupFile)) {
        old.takeIf { it.exists() }?.renameTo(fullBackupFile)
        error("Не удалось заменить резервную копию")
      }
      old.delete()
      true
    }.getOrDefault(false)

    override fun restoreLocalBackup(): Boolean {
      val restored = runCatching {
        check(fullBackupFile.isFile)
        applyBackupArchive(fullBackupFile)
        true
      }.getOrDefault(false)
      if (restored) JournalReminderScheduler.rescheduleAll(this@MainActivity)
      return restored
    }

    override fun exportLocalBackupToFile(onResult: (String?) -> Unit) {
      pendingBackupExportCallback = onResult
      val date = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
      createBackupDocumentLauncher.launch("cipracon-backup-$date.zip")
    }

    override fun selectLocalBackupFile(onResult: (String?) -> Unit) {
      pendingBackupImportCallback = onResult
      openBackupDocumentLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed"))
    }

    override fun restoreSelectedLocalBackup(onResult: (String?) -> Unit) {
      mainActivityBackgroundScope.launch(Dispatchers.IO) {
        val result = runCatching {
          check(selectedBackupArchive.isFile) { "Сначала выбери ZIP-файл." }
          applyBackupArchive(selectedBackupArchive)
          selectedBackupArchive.delete()
          JournalReminderScheduler.rescheduleAll(this@MainActivity)
          ""
        }.getOrElse { it.message ?: "Не удалось восстановить резервную копию." }
        withContext(Dispatchers.Main) { onResult(result) }
      }
    }

    override fun discardSelectedLocalBackup() {
      selectedBackupArchive.delete()
    }

    override fun deleteLocalBackup() {
      fullBackupFile.delete()
      context.filesDir.resolve("octocon-full-backup.zip.tmp").delete()
      context.filesDir.resolve("octocon-full-backup.zip.old").delete()
    }

    override fun shareJsonFile(fileName: String, contents: String): Boolean = runCatching {
      val values = android.content.ContentValues().apply {
        put(android.provider.MediaStore.Downloads.DISPLAY_NAME, fileName)
        put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/json")
        if (Build.VERSION.SDK_INT >= 29) put(android.provider.MediaStore.Downloads.RELATIVE_PATH, android.os.Environment.DIRECTORY_DOWNLOADS)
      }
      val uri = contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        ?: error("Не удалось создать файл экспорта")
      contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(contents) }
        ?: error("Не удалось записать файл экспорта")
      startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }, "Экспорт альтеров"))
      true
    }.getOrDefault(false)


    private fun prepareAvatarBytes(bytes: ByteArray): ByteArray {
      val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
      android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      check(bounds.outWidth > 0 && bounds.outHeight > 0) { "Не удалось декодировать аватар" }
      var sample = 1
      while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 1024) sample *= 2
      val decoded = android.graphics.BitmapFactory.decodeByteArray(
        bytes,
        0,
        bytes.size,
        android.graphics.BitmapFactory.Options().apply {
          inSampleSize = sample
          inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
        }
      ) ?: error("Не удалось декодировать аватар")
      val maxSide = maxOf(decoded.width, decoded.height)
      val scale = minOf(1f, 1024f / maxSide.coerceAtLeast(1))
      val resized = if (scale < 1f) {
        android.graphics.Bitmap.createScaledBitmap(
          decoded,
          (decoded.width * scale).toInt().coerceAtLeast(1),
          (decoded.height * scale).toInt().coerceAtLeast(1),
          true
        ).also { if (it !== decoded) decoded.recycle() }
      } else decoded
      return try {
        java.io.ByteArrayOutputStream().use { output ->
          val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.graphics.Bitmap.CompressFormat.WEBP_LOSSY
          } else {
            android.graphics.Bitmap.CompressFormat.WEBP
          }
          check(resized.compress(format, 92, output)) { "Не удалось сжать аватар" }
          output.toByteArray()
        }
      } finally {
        resized.recycle()
      }
    }

    private fun writeAvatarAtomically(file: java.io.File, bytes: ByteArray) {
      file.parentFile?.mkdirs()
      val temporary = file.resolveSibling("${file.name}.tmp")
      try {
        java.io.FileOutputStream(temporary).use { output ->
          output.write(bytes)
          output.fd.sync()
        }
        android.system.Os.rename(temporary.absolutePath, file.absolutePath)
      } finally {
        temporary.delete()
      }
    }

    override fun storeLocalAvatar(alterID: Int, bytes: ByteArray): String {
      val directory = context.filesDir.resolve("avatars").apply { mkdirs() }
      val file = directory.resolve("$alterID.webp")
      writeAvatarAtomically(file, prepareAvatarBytes(bytes))
      return "file://${file.absolutePath}"
    }

    override fun debugAvatarBackupExists(): Boolean =
      context.filesDir.resolve("avatars_backup/alters/avatar_urls.json").isFile

    override fun debugCreateAvatarBackup(avatarUrlsJson: String): Boolean = runCatching {
      val root = context.filesDir.resolve("avatars_backup/alters")
      val mapping = root.resolve("avatar_urls.json")
      if (mapping.isFile) return@runCatching true
      check(root.mkdirs() || root.isDirectory)
      val source = context.filesDir.resolve("avatars")
      source.listFiles().orEmpty()
        .filter { it.isFile && it.name.matches(Regex("\\d+\\.webp")) }
        .forEach { file -> file.copyTo(root.resolve(file.name), overwrite = true) }
      val temp = root.resolve("avatar_urls.json.tmp")
      temp.writeText(avatarUrlsJson)
      check(temp.renameTo(mapping)) { "Не удалось атомарно сохранить avatar_urls.json" }
      true
    }.getOrDefault(false)

    override fun debugRestoreAvatarFiles(): Boolean = runCatching {
      val backup = context.filesDir.resolve("avatars_backup/alters")
      if (!backup.resolve("avatar_urls.json").isFile) return@runCatching false
      val destination = context.filesDir.resolve("avatars").apply { mkdirs() }
      destination.listFiles().orEmpty()
        .filter { it.isFile && it.name.matches(Regex("\\d+\\.webp")) }
        .forEach { it.delete() }
      backup.listFiles().orEmpty()
        .filter { it.isFile && it.name.matches(Regex("\\d+\\.webp")) }
        .forEach { it.copyTo(destination.resolve(it.name), overwrite = true) }
      true
    }.getOrDefault(false)

    override fun debugDeleteAvatarBackup() {
      val backup = context.filesDir.resolve("avatars_backup/alters")
      backup.listFiles().orEmpty()
        .filter { it.isFile && (it.name.matches(Regex("\\d+\\.webp")) || it.name == "avatar_urls.json" || it.name == "avatar_urls.json.tmp") }
        .forEach { it.delete() }
      if (backup.listFiles().isNullOrEmpty()) backup.delete()
      val parent = context.filesDir.resolve("avatars_backup")
      if (parent.listFiles().isNullOrEmpty()) parent.delete()
    }

    override fun debugAvatarStorageReport(): String = runCatching {
      val directory = context.filesDir.resolve("avatars")
      val files = directory.listFiles().orEmpty().filter { it.isFile }
      val largest = files.maxByOrNull { it.length() }
      "Размер папки avatars: " + files.sumOf { it.length() } + " байт; файлов: " + files.size +
        "; самый большой: " + (largest?.name ?: "—") + " (" + (largest?.length() ?: 0) + " байт)"
    }.getOrDefault("Не удалось прочитать папку avatars")

    override fun debugAvatarMemoryReport(): String {
      val runtime = Runtime.getRuntime()
      return "Java heap: totalMemory=" + runtime.totalMemory() + " байт, freeMemory=" +
        runtime.freeMemory() + " байт; native heap=" + android.os.Debug.getNativeHeapAllocatedSize() + " байт"
    }

    override fun prepareDebugAvatarSquare(bytes: ByteArray): ByteArray {
      val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
      android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      check(bounds.outWidth > 0 && bounds.outHeight > 0) { "Повреждённое изображение: ${bounds.outWidth}x${bounds.outHeight}" }
      var sample = 1
      while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 384) sample *= 2
      val source = android.graphics.BitmapFactory.decodeByteArray(
        bytes, 0, bytes.size,
        android.graphics.BitmapFactory.Options().apply {
          inSampleSize = sample
          inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
        }
      ) ?: error("Не удалось декодировать изображение ${bounds.outWidth}x${bounds.outHeight}")
      try {
        val side = minOf(source.width, source.height)
        val square = android.graphics.Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        try {
          val output = java.io.ByteArrayOutputStream()
          check(square.compress(android.graphics.Bitmap.CompressFormat.WEBP, 85, output))
          return output.toByteArray()
        } finally { square.recycle() }
      } finally { source.recycle() }
    }

    override fun prepareDebugAvatarSquareFromUri(uri: String): ByteArray {
      val sourceUri = Uri.parse(uri)
      val fileName = runCatching {
        android.provider.DocumentsContract.getDocumentId(sourceUri).substringAfterLast(':')
      }.getOrNull()?.takeIf { it.isNotBlank() } ?: sourceUri.lastPathSegment ?: "неизвестный файл"
      return try {
        val treeUri = debugAvatarTreeUri
          ?: throw SecurityException("Не сохранён URI выбранной папки")
        val hasPersistedReadPermission = contentResolver.persistedUriPermissions.any {
          it.uri == treeUri && it.isReadPermission
        }
        check(hasPersistedReadPermission) { "Нет сохранённого read permission для папки: $treeUri" }

        // SAF-поток открывается ровно один раз; ограничиваем входной файл 80 MiB.
        val bytes = contentResolver.openInputStream(sourceUri)?.use { input ->
          val output = java.io.ByteArrayOutputStream()
          val buffer = ByteArray(32 * 1024)
          var total = 0L
          while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            require(total <= 80L * 1024L * 1024L) {
              "Файл $fileName превышает лимит 80 МБ"
            }
            output.write(buffer, 0, count)
          }
          output.toByteArray()
        } ?: throw java.io.FileNotFoundException("openInputStream вернул null для $fileName")
        require(bytes.isNotEmpty()) { "Файл $fileName пуст" }

        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        check(bounds.outWidth > 0 && bounds.outHeight > 0) {
          "Не удалось определить размеры $fileName: ${bounds.outWidth}x${bounds.outHeight}"
        }

        var sample = 1
        while (maxOf(bounds.outWidth / sample, bounds.outHeight / sample) > 384) sample *= 2
        val source = android.graphics.BitmapFactory.decodeByteArray(
          bytes, 0, bytes.size,
          android.graphics.BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = android.graphics.Bitmap.Config.RGB_565
          }
        ) ?: error("Не удалось декодировать $fileName")
        try {
          val side = minOf(source.width, source.height)
          val square = android.graphics.Bitmap.createBitmap(
            source, (source.width - side) / 2, (source.height - side) / 2, side, side
          )
          try {
            val output = java.io.ByteArrayOutputStream()
            check(square.compress(android.graphics.Bitmap.CompressFormat.WEBP, 85, output)) {
              "Не удалось закодировать $fileName в WEBP"
            }
            output.toByteArray()
          } finally {
            square.recycle()
          }
        } finally {
          source.recycle()
        }
      } catch (error: Throwable) {
        val detail = "Файл: $fileName; класс: ${error::class.java.name}; message: ${error.message}"
        runCatching {
          filesDir.resolve("crash_log.txt").appendText(
            "\n[Тест аватарок / DocumentFile] $detail\n${error.stackTraceToString().takeLast(16000)}\n"
          )
        }
        Log.e("CipraconCrash", detail, error)
        throw IllegalStateException(detail, error)
      }
    }

    override fun storeLocalSystemAvatar(bytes: ByteArray, fileName: String): String {
      val extension = fileName.substringAfterLast('.', "jpg").lowercase()
        .takeIf { it.matches(Regex("[a-z0-9]{1,5}")) } ?: "jpg"
      val file = context.filesDir.resolve("system_avatar.$extension")
      writeAvatarAtomically(file, prepareAvatarBytes(bytes))
      return "file://${file.absolutePath}"
    }

    override fun deleteLocalAvatar(avatarPath: String) {
      runCatching {
        val filename = avatarPath.substringBefore('?').substringAfterLast('/')
        context.filesDir.resolve("avatars").resolve(filename).delete()
      }
    }

    override fun showAlert(message: String) {
      Toast.makeText(this.context, message, Toast.LENGTH_SHORT).show()
    }

    override val context: Context
      get() = this@MainActivity

    override suspend fun recoveryCodeToJWE(recoveryCode: String): String {
      val publicKeyPEM =
        getString(R.string.public_key)
          .replace("-----BEGIN PUBLIC KEY-----", "")
          .replace("-----END PUBLIC KEY-----", "")
          .replace(System.lineSeparator(), "")

      val encodedKey = Base64.decode(publicKeyPEM, Base64.DEFAULT)
      val keyFactory = KeyFactory.getInstance("RSA")
      val keySpec = X509EncodedKeySpec(encodedKey)

      val publicKey = keyFactory.generatePublic(keySpec) as RSAPublicKey

      val header = JWEHeader.Builder(JWEAlgorithm.RSA_OAEP_256, EncryptionMethod.A256GCM)
        .contentType("text/plain")
        .build()

      val jweObject = JWEObject(header, Payload(recoveryCode))

      jweObject.encrypt(RSAEncrypter(publicKey))

      return jweObject.serialize()
    }

    override suspend fun generateRecoveryCode(): Pair<String, String> {
      val random = SecureRandom()
      val recoveryCode =
        List(16) { alphabet[random.nextInt(alphabet.size)] }
          .joinToString("")
          .chunked(4)
          .joinToString("-")

      return recoveryCode to recoveryCodeToJWE(recoveryCode)
    }

    override fun setupEncryptionKey(encryptionKey: String): Settings? {
      val keyPair = KeyStoreHelper.getKeyPair()
      val publicKey = keyPair.public
      val cipher =
        Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding", "AndroidKeyStoreBCWorkaround")
      cipher.init(Cipher.ENCRYPT_MODE, publicKey)

      val encryptedRecoveryCode = cipher.doFinal(encryptionKey.toByteArray())
      val newSettings = settings.copy(
        encryptedEncryptionKey = Base64.encodeToString(encryptedRecoveryCode, Base64.NO_WRAP)
      )
      saveSettings(newSettings)
      return newSettings
    }

    override fun getEncryptionKey(settings: Settings): String {
      val encryptedEncryptionKey = settings.encryptedEncryptionKey

      val keyPair = KeyStoreHelper.getKeyPair()
      val privateKey = keyPair.private

      val cipher =
        Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding", "AndroidKeyStoreBCWorkaround")
      cipher.init(Cipher.DECRYPT_MODE, privateKey)

      val decryptedEncryptionKey =
        cipher.doFinal(Base64.decode(encryptedEncryptionKey, Base64.DEFAULT))

      return String(decryptedEncryptionKey)
    }

    /*override fun decryptEncryptionKey(encryptedEncryptionKey: String): String {
      val keyPair = KeyStoreHelper.getKeyPair()
      val privateKey = keyPair.private

      val cipher = Cipher.getInstance("RSA/ECB/OAEPWithSHA-256AndMGF1Padding")
      cipher.init(Cipher.DECRYPT_MODE, privateKey)

      val encryptedBytes = Base64.decode(encryptedEncryptionKey, Base64.DEFAULT)
      val decryptedBytes = cipher.doFinal(encryptedBytes)

      return String(decryptedBytes)
    }*/

    override fun decryptEncryptionKey(encryptedEncryptionKey: String): String {
      return String(Base64.decode(encryptedEncryptionKey, Base64.DEFAULT))
    }

    override fun encryptData(data: String, settings: Settings): String {
      val iv = ByteArray(12) // GCM standard nonce length (12 bytes)
      SecureRandom().nextBytes(iv)

      val key = Base64.decode(this.getEncryptionKey(settings), Base64.DEFAULT)

      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      val secretKey = SecretKeySpec(key, "AES")
      val gcmSpec = GCMParameterSpec(128, iv)

      cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)

      val cipherText = cipher.doFinal(data.toByteArray())

      // Extract the authentication tag (last 16 bytes of the ciphertext in GCM mode)
      val tagLength = 16
      val tag = cipherText.copyOfRange(cipherText.size - tagLength, cipherText.size)
      val actualCiphertext = cipherText.copyOfRange(0, cipherText.size - tagLength)

      // Encode IV, ciphertext, and tag to Base64
      val ivBase64 = Base64.encodeToString(iv, Base64.DEFAULT)
      val ciphertextBase64 = Base64.encodeToString(actualCiphertext, Base64.DEFAULT)
      val tagBase64 = Base64.encodeToString(tag, Base64.DEFAULT)

      return "enc|$ivBase64|$ciphertextBase64|$tagBase64"
    }

    override fun decryptData(data: String, settings: Settings): String {
      val parts = data.split("|")

      require(data.startsWith("enc|") && parts.size == 4) { "Invalid encrypted data format" }

      val iv = Base64.decode(parts[1], Base64.DEFAULT)
      val cipherText = Base64.decode(parts[2], Base64.DEFAULT)
      val tag = Base64.decode(parts[3], Base64.DEFAULT)

      val key = Base64.decode(this.getEncryptionKey(settings), Base64.DEFAULT)

      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      val secretKey = SecretKeySpec(key, "AES")
      val gcmSpec = GCMParameterSpec(128, iv)

      cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)

      try {
        val finalText = String(cipher.doFinal(cipherText + tag))
        return finalText
      } catch(e: GeneralSecurityException) {
        throw IllegalStateException("Failed to decrypt data", e)
      }
    }

    override fun getPublicKey(): String {
      /*val keyPair = KeyStoreHelper.getKeyPair()
      val publicKey = keyPair.public
      return "-----BEGIN PUBLIC KEY-----\n${
        Base64.encodeToString(
          publicKey.encoded,
          Base64.NO_WRAP
        )
      }\n-----END PUBLIC KEY-----"*/
      TODO("Not yet implemented")
    }

    override fun openURL(
      url: String,
      colorSchemeParams: ColorSchemeParams,
      webURLOpenBehavior: WebURLOpenBehavior
    ) {
      CustomTabsIntent
        .Builder()
        .setShowTitle(true)
        .setDownloadButtonEnabled(false)
        .setBookmarksButtonEnabled(false)
        .setDefaultColorSchemeParams(
          CustomTabColorSchemeParams
            .Builder()
            .apply {
              colorSchemeParams.toolbarColor?.let { setToolbarColor(it) }
              colorSchemeParams.navigationBarColor?.let { setNavigationBarColor(it) }
              colorSchemeParams.secondaryToolbarColor?.let { setSecondaryToolbarColor(it) }
              colorSchemeParams.navigationBarDividerColor?.let { setNavigationBarDividerColor(it) }
            }
            .build()
        )
        .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
        .build()
        .launchUrl(this@MainActivity, url.toUri())
    }

    override fun updateFrontNotification(names: List<String>, frontChanged: Boolean) {
      sharedPreferences.edit { putString("LOCAL_FRONT_NAMES", names.joinToString("\\n")) }
      renderFrontNotification(names, frontChanged)
    }

    override fun performAdditionalPushNotificationSetup() {
      // No additional setup needed on Android
    }

    override fun updateWidgets(sessionInvalidated: Boolean) {
      mainActivityBackgroundScope.launch {
        val manager = GlanceAppWidgetManager(context)
        val widget = FrontWidget()
        val glanceIds = manager.getGlanceIds(widget.javaClass)
        glanceIds.forEach { glanceId ->
          updateAppWidgetState(context, glanceId) { prefs ->
            prefs.clear()
          }

          widget.update(context, glanceId)

          FrontWidgetWorker.enqueue(context, settings, glanceId, force = true)
        }
      }
    }
  }

  private fun createFrontNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = NotificationChannel(
        FRONT_NOTIFICATION_CHANNEL,
        "Фронт",
        NotificationManager.IMPORTANCE_LOW
      ).apply {
        description = "Текущий состав фронта"
        setShowBadge(false)
      }
      getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }
  }

  private fun refreshFrontNotification() {
    val names = runCatching { sharedPreferences.getString("LOCAL_FRONT_NAMES", null) }
      .onFailure { Log.e("CipraconSettings", "Не удалось открыть зашифрованные настройки уведомлений", it) }
      .getOrNull()
      ?.split("\\n")?.filter { it.isNotBlank() }.orEmpty()
    renderFrontNotification(names, frontChanged = false)
  }

  private fun renderFrontNotification(names: List<String>, frontChanged: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return

    val notificationManager = NotificationManagerCompat.from(this)
    val disablePersistentFrontNotification = runCatching {
      getSavedSettings(sharedPreferences).disableFrontStatusNotification
    }.onFailure {
      Log.e("CipraconSettings", "Не удалось прочитать настройки постоянного уведомления", it)
    }.getOrElse { return }
    if (disablePersistentFrontNotification) {
      notificationManager.cancel(FRONT_NOTIFICATION_ID)
    } else {
      val currentFront = if (names.isEmpty()) "Фронт: никого" else "Фронт: ${names.joinToString(", ")}"
      val ongoing = NotificationCompat.Builder(this, FRONT_NOTIFICATION_CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_name)
        .setContentTitle("Cipracon")
        .setContentText(currentFront)
        .setStyle(NotificationCompat.BigTextStyle().bigText(currentFront))
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .build()
      notificationManager.notify(FRONT_NOTIFICATION_ID, ongoing)
    }

    try {
      if (frontChanged) {
        val changeText = "Фронт изменён: ${if (names.isEmpty()) "никого нет" else names.joinToString(", ")}"
        val change = NotificationCompat.Builder(this, FRONT_NOTIFICATION_CHANNEL)
          .setSmallIcon(R.drawable.ic_stat_name)
          .setContentTitle("Cipracon")
          .setContentText(changeText)
          .setPriority(NotificationCompat.PRIORITY_DEFAULT)
          .setAutoCancel(true)
          .setOnlyAlertOnce(true)
          .build()
        NotificationManagerCompat.from(this).notify(FRONT_CHANGE_NOTIFICATION_ID, change)
      }
    } catch (_: SecurityException) {
      // Notification permission can be denied; local front tracking continues normally.
    }
  }

  private fun registerJournalReminderClearedReceiver() {
    if (journalReminderReceiverRegistered) return
    val filter = IntentFilter(JournalReminderScheduler.ACTION_REMINDER_CLEARED)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      registerReceiver(journalReminderClearedReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
    } else {
      @Suppress("DEPRECATION")
      registerReceiver(journalReminderClearedReceiver, filter)
    }
    journalReminderReceiverRegistered = true
  }

  override fun onResume() {
    super.onResume()
    refreshFrontNotification()
    platformUtilities.rescheduleJournalReminders()
    rootComponent?.api?.refreshLocalGlobalJournals()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val entryID = intent.getStringExtra(JournalReminderScheduler.EXTRA_ENTRY_ID)
    if (intent.action == JournalReminderScheduler.ACTION_OPEN_JOURNAL_ENTRY && !entryID.isNullOrBlank()) {
      rootComponent?.openJournalEntry(entryID)
    }
  }

  override fun onDestroy() {
    if (journalReminderReceiverRegistered) {
      runCatching { unregisterReceiver(journalReminderClearedReceiver) }
      journalReminderReceiverRegistered = false
    }
    super.onDestroy()
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    context = this@MainActivity

    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    installCrashLogger()

    WindowCompat.setDecorFitsSystemWindows(window, false)

    createFrontNotificationChannel()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), FRONT_NOTIFICATION_PERMISSION_REQUEST)
    }
    refreshFrontNotification()

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      setRecentsScreenshotEnabled(false)
    }

    val initialSettings: Settings = try {
      handleIntent(settings)
    } catch (error: Exception) {
      Log.e("CipraconSettings", "Не удалось открыть зашифрованные настройки. Файл настроек не изменялся.", error)
      Toast.makeText(
        this,
        "Не удалось открыть зашифрованные настройки. Они сохранены без изменений.",
        Toast.LENGTH_LONG
      ).show()
      finish()
      return
    }

    BuildConfig.applicationContext = context

    lifecycleScope.launch {
      try {
        withTimeout(10_000L) {
          val token = FirebaseMessaging.getInstance().token.await()
          platformEventFlow.emit(PlatformEvent.PushNotificationTokenReceived(token))
        }
      } catch (e: Exception) {
        Log.e("OCTOCON", "Failed to get Firebase token: $e")
      }
    }

    val notificationEntryID = intent.getStringExtra(JournalReminderScheduler.EXTRA_ENTRY_ID)
      ?.takeIf { intent.action == JournalReminderScheduler.ACTION_OPEN_JOURNAL_ENTRY && it.isNotBlank() }
    val root = RootComponentImpl(
      componentContext = defaultComponentContext(),
      coroutineContext = Dispatchers.Main.immediate,
      initialSettings = initialSettings,
      platformUtilities = platformUtilities,
      platformEventFlow = platformEventFlow,
      deepLinkURL = notificationEntryID?.let { "journal:$it" }
    )
    rootComponent = root
    registerJournalReminderClearedReceiver()

    setContent {
      AndroidAppWrapper(rootComponent = root)
    }
  }

  private fun handleIntent(settings: Settings): Settings {
    val appLinkData: Uri? = intent.data

    platformLog("OCTOCON", appLinkData?.path ?: "No path")

    return when (appLinkData?.path) {
      "/auh/token", "/deep/auth/token" -> {
        platformLog("/deep/auth/token hit!")
        val token = appLinkData.getQueryParameter("token")
        // val id = appLinkData.getQueryParameter("id")
        token?.let {
          val newSettings = settings.copy(token = it)
          saveSettings(newSettings)

          newSettings
        } ?: settings
      }

      "/link_success/discord", "/deep/link_success/discord" -> {
        platformLog("/deep/link_success/discord hit!")
        platformEventFlow.tryEmit(PlatformEvent.ExternallyHandleable.DiscordAccountLinked)
        settings
      }

      "/link_success/google", "/deep/link_success/google" -> {
        platformLog("/deep/link_success/google hit!")
        platformEventFlow.tryEmit(PlatformEvent.ExternallyHandleable.GoogleAccountLinked)
        settings
      }

      "/link_success/apple", "/deep/link_success/apple" -> {
        platformLog("/deep/link_success/google hit!")
        platformEventFlow.tryEmit(PlatformEvent.ExternallyHandleable.AppleAccountLinked)
        settings
      }

      else -> settings
    }

  }
}