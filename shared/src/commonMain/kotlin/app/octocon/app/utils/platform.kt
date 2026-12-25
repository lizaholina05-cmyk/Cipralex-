package app.octocon.app.utils

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.toArgb
import app.octocon.app.Settings
import com.mikepenz.aboutlibraries.Libs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import octoconapp.shared.generated.resources.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi

class ColorSchemeParams(
  val toolbarColor: Int?,
  val navigationBarColor: Int?,
  val secondaryToolbarColor: Int?,
  val navigationBarDividerColor: Int?
)

expect val currentPlatform: DevicePlatform

enum class DevicePlatform(
  val displayName: String,
  val internalName: String,
  val usesNativeImageCropper: Boolean,
  val hasPushNotifications: Boolean,
  val isDarwin: Boolean,
  val isMobile: Boolean
) {
  Android(
    displayName = "Android",
    internalName = "android",
    usesNativeImageCropper = false,
    hasPushNotifications = true,
    isDarwin = false,
    isMobile = true
  ),

  @Suppress("EnumEntryName")
  iOS(
    displayName = "iOS",
    internalName = "ios",
    usesNativeImageCropper = true,
    hasPushNotifications = true,
    isDarwin = true,
    isMobile = true
  ),

  Wasm(
    displayName = "Web",
    internalName = "wasm",
    usesNativeImageCropper = false,
    hasPushNotifications = false,
    isDarwin = false,
    isMobile = false
  ),

  Desktop(
    displayName = "Desktop",
    internalName = "desktop",
    usesNativeImageCropper = false,
    hasPushNotifications = false,
    isDarwin = false,
    isMobile = false
  );

  val isAndroid: Boolean
    inline get() = this == Android
  val isiOS
    inline get() = this == iOS
  val isWasm
    inline get() = this == Wasm
  val isDesktop
    inline get() = this == Desktop

  @Suppress("unused")
  companion object {
    val displayName: String
      inline get() = currentPlatform.displayName

    val internalName: String
      inline get() = currentPlatform.internalName

    val usesNativeImageCropper: Boolean
      inline get() = currentPlatform.usesNativeImageCropper

    val hasPushNotifications: Boolean
      inline get() = currentPlatform.hasPushNotifications

    val isDarwin: Boolean
      inline get() = currentPlatform.isDarwin

    val isMobile: Boolean
      inline get() = currentPlatform.isMobile

    val isAndroid: Boolean
      inline get() = currentPlatform.isAndroid

    val isiOS: Boolean
      inline get() = currentPlatform.isiOS

    val isWasm: Boolean
      inline get() = currentPlatform.isWasm

    val isDesktop: Boolean
      inline get() = currentPlatform.isDesktop
  }
}

enum class WebURLOpenBehavior {
  NewTab,
  SameTab,
  PopupWindow
}

enum class ExitApplicationType {
  QuickExit,
  ForcedRestart
}

interface CommonPlatformUtilities {
  fun openJsonDocument(onDocumentContent: (String) -> Unit) = Unit
  fun readLocalData(fileName: String): String? = null
  /** Strict read for critical stores: distinguishes a missing file from an unreadable one. */
  fun readLocalDataStrict(fileName: String): String? = readLocalData(fileName)
  /** Stable file revision token, or null when the platform cannot provide one cheaply. */
  fun localDataRevision(fileName: String): String? = null
  fun writeLocalData(fileName: String, contents: String) = Unit
  fun localBackupInfo(): String? = null
  fun createLocalBackup(): Boolean = false
  fun restoreLocalBackup(): Boolean = false
  /** Null result means the system document picker was cancelled; empty string means success. */
  fun exportLocalBackupToFile(onResult: (String?) -> Unit) = onResult("Экспорт резервной копии недоступен на этой платформе.")
  fun selectLocalBackupFile(onResult: (String?) -> Unit) = onResult("Импорт резервной копии недоступен на этой платформе.")
  fun restoreSelectedLocalBackup(onResult: (String?) -> Unit) = onResult("Импорт резервной копии недоступен на этой платформе.")
  fun discardSelectedLocalBackup() = Unit
  fun deleteLocalBackup() = Unit
  fun shareJsonFile(fileName: String, contents: String): Boolean = false
  fun storeLocalAvatar(alterID: Int, bytes: ByteArray): String? = null
  fun storeLocalSystemAvatar(bytes: ByteArray, fileName: String): String? = null
  fun storeLocalChatAvatar(chatId: String, bytes: ByteArray): String? = null
  fun deleteLocalChatAvatar(chatId: String) = Unit
  fun invalidateLocalChatAvatarCache(chatId: String) = Unit
  fun deleteLocalChatMedia(uri: String) = Unit
  fun deleteLocalAvatar(avatarPath: String) = Unit
  fun debugAvatarBackupExists(): Boolean = false
  fun debugCreateAvatarBackup(avatarUrlsJson: String): Boolean = false
  fun debugRestoreAvatarFiles(): Boolean = false
  fun debugDeleteAvatarBackup() = Unit
  fun debugAvatarStorageReport(): String = "Недоступно на этой платформе"
  fun debugAvatarMemoryReport(): String = "Недоступно на этой платформе"
  fun prepareDebugAvatarSquare(bytes: ByteArray): ByteArray = bytes
  fun prepareDebugAvatarSquareFromUri(uri: String): ByteArray = prepareDebugAvatarSquare(readDebugAvatarImage(uri))
  fun selectDebugAvatarFolder(onResult: (List<String>, String?) -> Unit) =
    onResult(emptyList(), "Выбор папки доступен только на Android")
  fun readDebugAvatarImage(uri: String): ByteArray =
    error("Чтение изображений из папки недоступно на этой платформе")
  fun storeDebugChatMedia(uri: String): LocalChatMedia? = null
  fun debugFileExists(uri: String): Boolean? = null
  fun debugChatAvatarBackupExists(): Boolean = false
  fun debugCreateChatAvatarBackup(avatarUrlsJson: String): Boolean = false
  fun debugRestoreChatAvatarFiles(): Boolean = false
  fun debugDeleteChatAvatarBackup() = Unit
  fun readCrashLog(): String? = readLocalData("crash_log.txt")
  fun clearCrashLog() = writeLocalData("crash_log.txt", "")
  fun readPerfLog(): String? = readLocalData("perf_log.txt")
  fun clearPerfLog() = writeLocalData("perf_log.txt", "")
  fun appendPerfLog(entry: String) {
    writeLocalData("perf_log.txt", (readPerfLog().orEmpty() + "\n" + entry).takeLast(512 * 1024))
  }
  fun startDebugFrameMetrics(label: String): Boolean = false
  fun stopDebugFrameMetrics(): String = "FrameMetrics недоступен на этой платформе."
  fun debugBuildInfo(): String = "Версия/commit недоступны на этой платформе."
  fun debugStorageReport(): String = "Размеры filesDir недоступны на этой платформе."
  fun debugRoundTripBackup(): String = "Изолированный backup доступен только на Android."
  fun sendDebugNotification(): Boolean = false
  fun simulateDebugCrash() = Unit

  fun exitApplication(exitApplicationType: ExitApplicationType)

  fun saveSettings(settings: Settings)

  fun showAlert(message: String)

  suspend fun recoveryCodeToJWE(recoveryCode: String): String
  suspend fun generateRecoveryCode(): Pair<String, String>
  fun setupEncryptionKey(encryptionKey: String): Settings?
  fun getEncryptionKey(settings: Settings): String

  fun decryptEncryptionKey(encryptedEncryptionKey: String): String

  fun encryptData(data: String, settings: Settings): String
  fun decryptData(data: String, settings: Settings): String

  fun getPublicKey(): String

  fun openURL(
    url: String,
    colorSchemeParams: ColorSchemeParams,
    webURLOpenBehavior: WebURLOpenBehavior = WebURLOpenBehavior.NewTab
  )

  fun updateWidgets(sessionInvalidated: Boolean = false)

  // Android-only local journal reminders. Defaults keep other targets source-compatible.
  fun areJournalReminderNotificationsEnabled(): Boolean = true
  fun openJournalReminderNotificationSettings() = Unit
  fun canScheduleExactJournalReminders(): Boolean = true
  fun openExactJournalReminderSettings() = Unit
  fun scheduleJournalReminder(entryID: String, triggerAtMillis: Long, exact: Boolean): Boolean = false
  fun cancelJournalReminder(entryID: String) = Unit
  fun rescheduleJournalReminders() = Unit

  // Android can surface the local front state without requiring a network connection.
  fun updateFrontNotification(names: List<String>, frontChanged: Boolean) = Unit

  fun performAdditionalPushNotificationSetup()
}

expect interface PlatformUtilities : CommonPlatformUtilities

expect interface PlatformDelegate

val composeColorSchemeParams
  @Composable
  get() = ColorSchemeParams(
    toolbarColor = MaterialTheme.colorScheme.surfaceContainerHigh.toArgb(),
    navigationBarColor = MaterialTheme.colorScheme.surfaceContainerHigh.toArgb(),
    secondaryToolbarColor = MaterialTheme.colorScheme.surfaceContainerHigh.toArgb(),
    navigationBarDividerColor = MaterialTheme.colorScheme.outlineVariant.toArgb()
  )

sealed interface PlatformEvent {
  sealed class ExternallyHandleable : PlatformEvent {
    data object DiscordAccountLinked :
      ExternallyHandleable() {
      override fun handle(platformUtilities: PlatformUtilities) {
        platformUtilities.showAlert("Your Discord account was successfully linked!")
      }
    }

    data object GoogleAccountLinked :
      ExternallyHandleable() {
      override fun handle(platformUtilities: PlatformUtilities) {
        platformUtilities.showAlert("Your Google account was successfully linked!")
      }
    }

    data object AppleAccountLinked :
      ExternallyHandleable() {
      override fun handle(platformUtilities: PlatformUtilities) {
        platformUtilities.showAlert("Your Apple account was successfully linked!")
      }
    }

    abstract fun handle(platformUtilities: PlatformUtilities)
  }

  class PushNotificationTokenReceived(val token: String) : PlatformEvent

  class LoginTokenReceived(val token: String) : PlatformEvent
}

/**
 * Creates a State<Libs?> that holds the [Libs] as loaded by the [libraries].
 *
 * @see Libs
 */
@Composable
fun rememberLibraries(
  libraries: ByteArray,
): State<Libs?> = rememberLibraries {
  libraries.decodeToString()
}

/**
 * Creates a State<Libs?> that holds the [Libs] as loaded by the [block].
 *
 * @see Libs
 */
@OptIn(ExperimentalResourceApi::class)
@Composable
fun rememberLibraries(
  block: suspend () -> String = { Res.readBytes("files/aboutlibraries.json").decodeToString() },
): State<Libs?> {
  return produceState<Libs?>(initialValue = null) {
    value = withContext(Dispatchers.Default) {
      Libs.Builder()
        .withJson(block())
        .build()
    }
  }
}

interface BuildConfigInterface {
  fun isDebug(): Boolean
}

expect object BuildConfig : BuildConfigInterface