package app.octocon.app.ui.compose.screens.main.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.octocon.app.api.APIState
import app.octocon.app.api.model.ChatType
import app.octocon.app.ui.compose.LocalChildPanelsMode
import app.octocon.app.ui.compose.components.SettingsNavigationItem
import app.octocon.app.ui.compose.components.SettingsSection
import app.octocon.app.ui.compose.components.shared.CardGroupPosition
import app.octocon.app.ui.compose.components.shared.BackNavigationButton
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.model.main.hometabs.LocalChatStore
import app.octocon.app.ui.model.main.hometabs.LocalChatDiagnostics
import app.octocon.app.ui.model.main.settings.SettingsDebugComponent
import app.octocon.app.utils.compose
import app.octocon.app.utils.globalSerializer
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.decodeFromString
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.debug_title
import octoconapp.shared.generated.resources.debug_section_diagnostics
import octoconapp.shared.generated.resources.debug_section_logs
import octoconapp.shared.generated.resources.debug_section_tests
import octoconapp.shared.generated.resources.debug_scroll_profile
import octoconapp.shared.generated.resources.debug_scroll_profile_desc
import octoconapp.shared.generated.resources.debug_backup_test
import octoconapp.shared.generated.resources.debug_backup_test_desc
import octoconapp.shared.generated.resources.debug_copy_diagnostics
import octoconapp.shared.generated.resources.debug_copy_diagnostics_desc
import octoconapp.shared.generated.resources.debug_perf_log
import octoconapp.shared.generated.resources.debug_perf_log_desc
import octoconapp.shared.generated.resources.debug_error_log
import octoconapp.shared.generated.resources.debug_error_log_desc
import octoconapp.shared.generated.resources.debug_test_notification
import octoconapp.shared.generated.resources.debug_test_notification_desc
import octoconapp.shared.generated.resources.debug_simulate_crash
import octoconapp.shared.generated.resources.debug_simulate_crash_desc
import octoconapp.shared.generated.resources.debug_plural_kit_test
import octoconapp.shared.generated.resources.debug_plural_kit_test_desc
import octoconapp.shared.generated.resources.debug_chat_stress_test
import octoconapp.shared.generated.resources.debug_chat_stress_test_desc
import octoconapp.shared.generated.resources.debug_avatar_test
import octoconapp.shared.generated.resources.debug_avatar_test_desc
import octoconapp.shared.generated.resources.debug_start_3200
import octoconapp.shared.generated.resources.debug_start_long_chat
import octoconapp.shared.generated.resources.debug_stop_report
import octoconapp.shared.generated.resources.debug_copy
import octoconapp.shared.generated.resources.debug_clear
import octoconapp.shared.generated.resources.debug_close
import octoconapp.shared.generated.resources.debug_cancel
import octoconapp.shared.generated.resources.debug_crash_confirm_title
import octoconapp.shared.generated.resources.debug_crash_confirm_body
import octoconapp.shared.generated.resources.debug_crash_confirm_action
import octoconapp.shared.generated.resources.debug_scroll_profile_body
import octoconapp.shared.generated.resources.debug_scroll_started_3200
import octoconapp.shared.generated.resources.debug_scroll_started_chat
import octoconapp.shared.generated.resources.debug_scroll_start_failed
import octoconapp.shared.generated.resources.debug_log_empty
import octoconapp.shared.generated.resources.debug_log_cleared
import octoconapp.shared.generated.resources.debug_notification_sent
import octoconapp.shared.generated.resources.debug_notification_failed
import octoconapp.shared.generated.resources.debug_result_success
import octoconapp.shared.generated.resources.debug_result_failure
import octoconapp.shared.generated.resources.debug_result_fail_prefix
import octoconapp.shared.generated.resources.debug_copy_diagnostics_done
import octoconapp.shared.generated.resources.debug_scroll_profile_title
import octoconapp.shared.generated.resources.debug_scroll_profile_result
import octoconapp.shared.generated.resources.debug_plural_kit_title
import octoconapp.shared.generated.resources.debug_backup_title
import octoconapp.shared.generated.resources.debug_notification_title
import octoconapp.shared.generated.resources.debug_crash_log_title
import octoconapp.shared.generated.resources.debug_perf_log_title
import octoconapp.shared.generated.resources.debug_diagnostics_header
import octoconapp.shared.generated.resources.debug_alters_total
import octoconapp.shared.generated.resources.debug_archived_count
import octoconapp.shared.generated.resources.debug_groups_tags
import octoconapp.shared.generated.resources.debug_fronts_total
import octoconapp.shared.generated.resources.debug_fronts_active
import octoconapp.shared.generated.resources.debug_chats_total
import octoconapp.shared.generated.resources.debug_chats_direct
import octoconapp.shared.generated.resources.debug_chats_group
import octoconapp.shared.generated.resources.debug_messages_total
import octoconapp.shared.generated.resources.debug_current_front
import octoconapp.shared.generated.resources.debug_notifications
import octoconapp.shared.generated.resources.debug_notifications_on
import octoconapp.shared.generated.resources.debug_notifications_off
import octoconapp.shared.generated.resources.debug_local_settings
import octoconapp.shared.generated.resources.debug_alter_prefix
import octoconapp.shared.generated.resources.debug_security_level
import octoconapp.shared.generated.resources.debug_nobody
import octoconapp.shared.generated.resources.debug_test_import_duplicate
import octoconapp.shared.generated.resources.debug_test_import_no_duplicates
import octoconapp.shared.generated.resources.debug_before_counts_prefix
import octoconapp.shared.generated.resources.debug_before_fronts
import octoconapp.shared.generated.resources.debug_before_chats
import octoconapp.shared.generated.resources.debug_before_messages
import octoconapp.shared.generated.resources.debug_test_first_prefix
import octoconapp.shared.generated.resources.debug_test_first_groups
import octoconapp.shared.generated.resources.debug_test_first_fronts
import octoconapp.shared.generated.resources.debug_test_second_prefix
import octoconapp.shared.generated.resources.debug_test_second_groups
import octoconapp.shared.generated.resources.debug_test_second_fronts
import octoconapp.shared.generated.resources.debug_statistics_history_title
import octoconapp.shared.generated.resources.debug_statistics_history_desc
import octoconapp.shared.generated.resources.debug_statistics_history_days
import octoconapp.shared.generated.resources.debug_generate_front_history
import octoconapp.shared.generated.resources.debug_generate_meal_history
import octoconapp.shared.generated.resources.debug_generate_mood_history
import octoconapp.shared.generated.resources.debug_generate_all_history
import octoconapp.shared.generated.resources.debug_clear_statistics_history
import octoconapp.shared.generated.resources.debug_history_running

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsDebugScreen(component: SettingsDebugComponent) {
  val settingsData by component.settings.collectAsState()
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val chatStore = component.localChatStore
  val localChatLogEntries by LocalChatDiagnostics.entries.collectAsState()
  val alters by component.api.alters.collectAsState()
  val tags by component.api.tags.collectAsState()
  val fronts by component.api.fronts.collectAsState()
  val chats by chatStore.chats.collectAsState()
  val messages by chatStore.messages.collectAsState()

  val debugText = mapOf(
    "debug_title" to Res.string.debug_title.compose,
    "debug_section_diagnostics" to Res.string.debug_section_diagnostics.compose,
    "debug_section_logs" to Res.string.debug_section_logs.compose,
    "debug_section_tests" to Res.string.debug_section_tests.compose,
    "debug_scroll_profile" to Res.string.debug_scroll_profile.compose,
    "debug_scroll_profile_desc" to Res.string.debug_scroll_profile_desc.compose,
    "debug_backup_test" to Res.string.debug_backup_test.compose,
    "debug_backup_test_desc" to Res.string.debug_backup_test_desc.compose,
    "debug_copy_diagnostics" to Res.string.debug_copy_diagnostics.compose,
    "debug_copy_diagnostics_desc" to Res.string.debug_copy_diagnostics_desc.compose,
    "debug_perf_log" to Res.string.debug_perf_log.compose,
    "debug_perf_log_desc" to Res.string.debug_perf_log_desc.compose,
    "debug_error_log" to Res.string.debug_error_log.compose,
    "debug_error_log_desc" to Res.string.debug_error_log_desc.compose,
    "debug_test_notification" to Res.string.debug_test_notification.compose,
    "debug_test_notification_desc" to Res.string.debug_test_notification_desc.compose,
    "debug_simulate_crash" to Res.string.debug_simulate_crash.compose,
    "debug_simulate_crash_desc" to Res.string.debug_simulate_crash_desc.compose,
    "debug_plural_kit_test" to Res.string.debug_plural_kit_test.compose,
    "debug_plural_kit_test_desc" to Res.string.debug_plural_kit_test_desc.compose,
    "debug_chat_stress_test" to Res.string.debug_chat_stress_test.compose,
    "debug_chat_stress_test_desc" to Res.string.debug_chat_stress_test_desc.compose,
    "debug_avatar_test" to Res.string.debug_avatar_test.compose,
    "debug_avatar_test_desc" to Res.string.debug_avatar_test_desc.compose,
    "debug_start_3200" to Res.string.debug_start_3200.compose,
    "debug_start_long_chat" to Res.string.debug_start_long_chat.compose,
    "debug_stop_report" to Res.string.debug_stop_report.compose,
    "debug_copy" to Res.string.debug_copy.compose,
    "debug_clear" to Res.string.debug_clear.compose,
    "debug_close" to Res.string.debug_close.compose,
    "debug_cancel" to Res.string.debug_cancel.compose,
    "debug_crash_confirm_title" to Res.string.debug_crash_confirm_title.compose,
    "debug_crash_confirm_body" to Res.string.debug_crash_confirm_body.compose,
    "debug_crash_confirm_action" to Res.string.debug_crash_confirm_action.compose,
    "debug_scroll_profile_body" to Res.string.debug_scroll_profile_body.compose,
    "debug_scroll_started_3200" to Res.string.debug_scroll_started_3200.compose,
    "debug_scroll_started_chat" to Res.string.debug_scroll_started_chat.compose,
    "debug_scroll_start_failed" to Res.string.debug_scroll_start_failed.compose,
    "debug_log_empty" to Res.string.debug_log_empty.compose,
    "debug_log_cleared" to Res.string.debug_log_cleared.compose,
    "debug_notification_sent" to Res.string.debug_notification_sent.compose,
    "debug_notification_failed" to Res.string.debug_notification_failed.compose,
    "debug_result_success" to Res.string.debug_result_success.compose,
    "debug_result_failure" to Res.string.debug_result_failure.compose,
    "debug_result_fail_prefix" to Res.string.debug_result_fail_prefix.compose,
    "debug_copy_diagnostics_done" to Res.string.debug_copy_diagnostics_done.compose,
    "debug_scroll_profile_title" to Res.string.debug_scroll_profile_title.compose,
    "debug_scroll_profile_result" to Res.string.debug_scroll_profile_result.compose,
    "debug_plural_kit_title" to Res.string.debug_plural_kit_title.compose,
    "debug_backup_title" to Res.string.debug_backup_title.compose,
    "debug_notification_title" to Res.string.debug_notification_title.compose,
    "debug_crash_log_title" to Res.string.debug_crash_log_title.compose,
    "debug_perf_log_title" to Res.string.debug_perf_log_title.compose,
    "debug_diagnostics_header" to Res.string.debug_diagnostics_header.compose,
    "debug_alters_total" to Res.string.debug_alters_total.compose,
    "debug_archived_count" to Res.string.debug_archived_count.compose,
    "debug_groups_tags" to Res.string.debug_groups_tags.compose,
    "debug_fronts_total" to Res.string.debug_fronts_total.compose,
    "debug_fronts_active" to Res.string.debug_fronts_active.compose,
    "debug_chats_total" to Res.string.debug_chats_total.compose,
    "debug_chats_direct" to Res.string.debug_chats_direct.compose,
    "debug_chats_group" to Res.string.debug_chats_group.compose,
    "debug_messages_total" to Res.string.debug_messages_total.compose,
    "debug_current_front" to Res.string.debug_current_front.compose,
    "debug_notifications" to Res.string.debug_notifications.compose,
    "debug_notifications_on" to Res.string.debug_notifications_on.compose,
    "debug_notifications_off" to Res.string.debug_notifications_off.compose,
    "debug_local_settings" to Res.string.debug_local_settings.compose,
    "debug_alter_prefix" to Res.string.debug_alter_prefix.compose,
    "debug_security_level" to Res.string.debug_security_level.compose,
    "debug_nobody" to Res.string.debug_nobody.compose,
    "debug_test_import_duplicate" to Res.string.debug_test_import_duplicate.compose,
    "debug_test_import_no_duplicates" to Res.string.debug_test_import_no_duplicates.compose,
    "debug_before_counts_prefix" to Res.string.debug_before_counts_prefix.compose,
    "debug_before_fronts" to Res.string.debug_before_fronts.compose,
    "debug_before_chats" to Res.string.debug_before_chats.compose,
    "debug_before_messages" to Res.string.debug_before_messages.compose,
    "debug_test_first_prefix" to Res.string.debug_test_first_prefix.compose,
    "debug_test_first_groups" to Res.string.debug_test_first_groups.compose,
    "debug_test_first_fronts" to Res.string.debug_test_first_fronts.compose,
    "debug_test_second_prefix" to Res.string.debug_test_second_prefix.compose,
    "debug_test_second_groups" to Res.string.debug_test_second_groups.compose,
    "debug_test_second_fronts" to Res.string.debug_test_second_fronts.compose,
    "debug_statistics_history_title" to Res.string.debug_statistics_history_title.compose,
    "debug_statistics_history_desc" to Res.string.debug_statistics_history_desc.compose,
    "debug_statistics_history_days" to Res.string.debug_statistics_history_days.compose,
    "debug_generate_front_history" to Res.string.debug_generate_front_history.compose,
    "debug_generate_meal_history" to Res.string.debug_generate_meal_history.compose,
    "debug_generate_mood_history" to Res.string.debug_generate_mood_history.compose,
    "debug_generate_all_history" to Res.string.debug_generate_all_history.compose,
    "debug_clear_statistics_history" to Res.string.debug_clear_statistics_history.compose,
    "debug_history_running" to Res.string.debug_history_running.compose
  )


  var logKind by remember { mutableStateOf<String?>(null) }
  var logContent by remember { mutableStateOf("") }
  var reportTitle by remember { mutableStateOf("") }
  var reportContent by remember { mutableStateOf("") }
  var reportOpen by remember { mutableStateOf(false) }
  var profileOpen by remember { mutableStateOf(false) }
  var crashConfirm by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }
  var historyDays by remember { mutableStateOf(7) }
  var historyOpen by remember { mutableStateOf(false) }

  LaunchedEffect(chatStore) {
    LocalChatDiagnostics.log("SettingsDebugScreen", "loading diagnostics store=${chatStore.debugInstanceId}")
    chatStore.load("settings-debug-screen")
  }
  LaunchedEffect(localChatLogEntries, logKind) {
    if (logKind == "local_chat") {
      logContent = localChatLogEntries.joinToString("\n").ifBlank {
        "Пока нет записей. Воспроизведи переход Чаты → Профиль/Настройки, затем открой этот раздел снова."
      }
    }
  }

  fun showReport(title: String, body: String) {
    reportTitle = title
    reportContent = body
    reportOpen = true
  }

  fun runStatisticsHistory(action: String) {
    if (busy) return
    busy = true
    scope.launch {
      try {
        val result = when (action) {
          "fronts" -> "Создано интервалов фронта: ${component.api.debugGenerateFrontHistory(historyDays)}."
          "meals" -> "Создано записей еды: ${component.api.debugGenerateMealHistory(historyDays)}."
          "moods" -> "Создано записей настроения: ${component.api.debugGenerateMoodHistory(historyDays)}."
          "all" -> {
            val frontsCreated = component.api.debugGenerateFrontHistory(historyDays)
            val mealsCreated = component.api.debugGenerateMealHistory(historyDays)
            val moodsCreated = component.api.debugGenerateMoodHistory(historyDays)
            "Создана история за $historyDays дней. Интервалы фронта: $frontsCreated; записи еды: $mealsCreated; записи настроения: $moodsCreated."
          }
          "clear" -> {
            val removed = component.api.debugClearStatisticsHistory()
            "Удалено тестовых записей статистики: $removed. Настоящие записи дневника и тестовые альтеры не затронуты."
          }
          else -> "Неизвестная операция."
        }
        showReport(debugText.getValue("debug_statistics_history_title"), result)
      } catch (error: Throwable) {
        showReport(
          debugText.getValue("debug_statistics_history_title"),
          "Не удалось создать историю: ${error.message ?: error::class.simpleName ?: "ошибка"}"
        )
      } finally {
        busy = false
      }
    }
  }


  fun openLog(perf: Boolean) {
    logKind = if (perf) "perf" else "crash"
    val raw = if (perf) component.platformUtilities.readPerfLog().orEmpty()
      else component.platformUtilities.readCrashLog().orEmpty()
    logContent = if (raw.isBlank()) debugText.getValue("debug_log_empty") else raw.takeLast(50 * 1024)
  }

  fun diagnostics(): String {
    val alterList = (alters as? APIState.Success)?.data.orEmpty()
    val tagList = (tags as? APIState.Success)?.data.orEmpty()
    val frontList = (fronts as? APIState.Success)?.data.orEmpty()
    val activeFronts = frontList.filter { it.front.timeEnd == null }
    val generalCount = chats.count { it.type == ChatType.GENERAL }
    val directCount = chats.count { it.type == ChatType.DIRECT }
    val groupCount = chats.count { it.type == ChatType.GROUP }
    val currentFront = activeFronts.joinToString(", ") {
      val fullAlter = alterList.firstOrNull { alter -> alter.id == it.front.alterID }
      (it.alter.name ?: debugText.getValue("debug_alter_prefix") + it.alter.id) + debugText.getValue("debug_security_level") + (fullAlter?.securityLevel ?: "—") + ")"
    }.ifBlank { debugText.getValue("debug_nobody") }
    return buildString {
      appendLine(debugText.getValue("debug_diagnostics_header"))
      appendLine(component.platformUtilities.debugBuildInfo())
      appendLine(debugText.getValue("debug_alters_total") + alterList.size + debugText.getValue("debug_archived_count") + alterList.count { it.archived })
      appendLine(debugText.getValue("debug_groups_tags") + tagList.size)
      appendLine(debugText.getValue("debug_fronts_total") + frontList.size + debugText.getValue("debug_fronts_active") + activeFronts.size)
      appendLine(debugText.getValue("debug_chats_total") + generalCount + debugText.getValue("debug_chats_direct") + directCount + debugText.getValue("debug_chats_group") + groupCount)
      appendLine(debugText.getValue("debug_messages_total") + messages.size)
      appendLine(debugText.getValue("debug_current_front") + currentFront)
      appendLine(debugText.getValue("debug_notifications") + if (settingsData.showPushNotifications) debugText.getValue("debug_notifications_on") else debugText.getValue("debug_notifications_off"))
      
      appendLine(debugText.getValue("debug_local_settings") + component.api.token.value.isBlank())
      appendLine()
      appendLine(component.platformUtilities.debugStorageReport())
    }
  }

  fun runPluralKitSmokeTest() {
    if (busy) return
    busy = true
    scope.launch {
      val prefix = "cipracon-smoke-" + System.currentTimeMillis()
      val memberA = prefix + "-a"
      val memberB = prefix + "-b"
      val groupId = prefix + "-group"
      val switchId = prefix + "-switch"
      val files = listOf(
        "octocon-local-alters.json",
        "octocon-local-tags.json",
        "octocon-local-fronts.json",
        "octocon-local-system.json",
        "octocon-pk-member-map.json",
        "octocon-pk-imported.json"
      )
      val original = files.associateWith { component.platformUtilities.readLocalData(it) }.toMutableMap()
      if (original["octocon-local-system.json"] == null) {
        original["octocon-local-system.json"] = runCatching {
          globalSerializer.encodeToString(component.api.systemMe.value.ensureData)
        }.getOrNull()
      }
      val json = """
        {
          "system": {
            "members": [
              {"id":"$memberA","name":"Cipracon Smoke A","display_name":"Cipracon Smoke A","color":"FF8800","description":"Локальный smoke test A","pronouns":"they/them"},
              {"id":"$memberB","name":"Cipracon Smoke B","display_name":"Cipracon Smoke B","color":"4488FF","description":"Локальный smoke test B","pronouns":"she/her"},
              {"id":"$memberA","name":"Cipracon Smoke A duplicate","display_name":"Cipracon Smoke A duplicate","color":"FF8800"}
            ],
            "groups": [
              {"id":"$groupId","name":"Cipracon Smoke Group","display_name":"Cipracon Smoke Group","color":"55AA55","description":"Группа для локального теста","members":["$memberA","$memberB"]}
            ],
            "switches": [
              {"id":"$switchId","timestamp":"2026-12-20T12:00:00Z","members":["$memberA","$memberB"]}
            ]
          }
        }
      """.trimIndent()
      try {
        component.api.importPluralKitJson(json)
        withTimeout(12_000) {
          while (true) {
            val imported = component.platformUtilities.readLocalData("octocon-pk-imported.json")
              ?.let { runCatching { globalSerializer.decodeFromString<Set<String>>(it) }.getOrNull() }
              .orEmpty()
            if ("member:" + memberA in imported && "member:" + memberB in imported &&
              "group:" + groupId in imported && "switch:" + switchId in imported
            ) break
            delay(100)
          }
        }
        val firstAlters = component.api.alters.value.ensureData.count {
          it.name?.startsWith("Cipracon Smoke") == true
        }
        val firstGroups = component.api.tags.value.ensureData.count { it.id == "pk-group-" + groupId }
        val firstSwitches = component.api.fronts.value.ensureData.count {
          it.front.id.startsWith("pk-front-" + switchId)
        }

        val firstUpdatedAt = component.api.alters.value.ensureData.firstOrNull {
          it.name?.startsWith("Cipracon Smoke") == true
        }?.updatedAt
        component.api.importPluralKitJson(json)
        withTimeout(12_000) {
          while (component.api.alters.value.ensureData.firstOrNull {
              it.name?.startsWith("Cipracon Smoke") == true
            }?.updatedAt == firstUpdatedAt
          ) delay(100)
        }

        val secondAlters = component.api.alters.value.ensureData.count {
          it.name?.startsWith("Cipracon Smoke") == true
        }
        val secondGroups = component.api.tags.value.ensureData.count { it.id == "pk-group-" + groupId }
        val secondSwitches = component.api.fronts.value.ensureData.count {
          it.front.id.startsWith("pk-front-" + switchId)
        }
        val pass = firstAlters == 2 && firstGroups == 1 && firstSwitches == 2 &&
          secondAlters == firstAlters && secondGroups == firstGroups && secondSwitches == firstSwitches
        showReport(
          debugText.getValue("debug_plural_kit_test"),
          (if (pass) debugText.getValue("debug_result_success") else debugText.getValue("debug_result_failure")) + "\n" +
            debugText.getValue("debug_test_first_prefix") + firstAlters + "/2" +
            debugText.getValue("debug_test_first_groups") + firstGroups + "/1" +
            debugText.getValue("debug_test_first_fronts") + firstSwitches + "/2.\n" +
            debugText.getValue("debug_test_second_prefix") + secondAlters +
            debugText.getValue("debug_test_second_groups") + secondGroups +
            debugText.getValue("debug_test_second_fronts") + secondSwitches + ".\n" +
            debugText.getValue("debug_test_import_duplicate") + "\n" +
            debugText.getValue("debug_test_import_no_duplicates")
        )
      } catch (error: Throwable) {
        showReport(debugText.getValue("debug_plural_kit_test"), debugText.getValue("debug_result_fail_prefix") + (error.message ?: error::class.simpleName))
        component.platformUtilities.writeLocalData(
          "crash_log.txt",
          component.platformUtilities.readCrashLog().orEmpty() + "\n[PluralKit smoke] " + (error.message ?: "ошибка")
        )
      } finally {
        original.forEach { (name, value) ->
          val fallback = when (name) {
            "octocon-local-system.json" -> "{}"
            "octocon-pk-member-map.json" -> "{}"
            else -> "[]"
          }
          component.platformUtilities.writeLocalData(name, value ?: fallback)
        }
        runCatching { component.api.debugReloadLocalData() }
        busy = false
      }
    }
  }

  OctoScaffold(
    topBar = { topAppBarState, scrollBehavior, _ ->
      OctoTopBar(
        navigation = {
          if (LocalChildPanelsMode.current == ChildPanelsMode.SINGLE) BackNavigationButton { if (historyOpen) historyOpen = false else component.navigateBack() }
        },
        titleTextState = TitleTextState(if (historyOpen) debugText.getValue("debug_statistics_history_title") else debugText.getValue("debug_title")),
        topAppBarState = topAppBarState,
        scrollBehavior = scrollBehavior
      )
    },
    content = { _, _ ->
      LazyColumn(
        modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        SettingsSection(
          debugText.getValue("debug_section_diagnostics"),
          settingsData,
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_scroll_profile"),
              spotlightDescription = debugText.getValue("debug_scroll_profile_desc"),
              onClick = { profileOpen = true }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_backup_test"),
              spotlightDescription = debugText.getValue("debug_backup_test_desc"),
              onClick = {
                if (!busy) {
                  busy = true
                  val countSummary = debugText.getValue("debug_before_counts_prefix") + alters.ensureData.size +
                    debugText.getValue("debug_before_fronts") + fronts.ensureData.size +
                    debugText.getValue("debug_before_chats") + chats.size +
                    debugText.getValue("debug_before_messages") + messages.size + "."
                  scope.launch(Dispatchers.IO) {
                    val result = runCatching { component.platformUtilities.debugRoundTripBackup() }
                      .getOrElse { debugText.getValue("debug_result_fail_prefix") + (it.message ?: "ошибка копирования") }
                    withContext(Dispatchers.Main) {
                      busy = false
                      showReport(debugText.getValue("debug_backup_test"), countSummary + "\n" + result)
                      component.platformUtilities.appendPerfLog(countSummary + "\n" + result)
                    }
                  }
                }
              }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_copy_diagnostics"),
              spotlightDescription = debugText.getValue("debug_copy_diagnostics_desc"),
              onClick = {
                val summary = diagnostics()
                clipboard.setText(AnnotatedString(summary))
                showReport(debugText.getValue("debug_copy_diagnostics_done"), summary)
              }
            )
          },
        )
        SettingsSection(
          debugText.getValue("debug_section_logs"),
          settingsData,
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_perf_log"),
              spotlightDescription = debugText.getValue("debug_perf_log_desc"),
              onClick = { openLog(true) }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_error_log"),
              spotlightDescription = debugText.getValue("debug_error_log_desc"),
              onClick = { openLog(false) }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Логи локальных чатов",
              spotlightDescription = "Показывает создание экранов и хранилищ, повторные загрузки и переходы между разделами.",
              onClick = {
                logKind = "local_chat"
                logContent = localChatLogEntries.joinToString("\n").ifBlank {
                  "Пока нет записей. Воспроизведи переход Чаты → Профиль/Настройки, затем открой этот раздел снова."
                }
              }
            )
          },
        )
        SettingsSection(
          debugText.getValue("debug_section_tests"),
          settingsData,
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_test_notification"),
              spotlightDescription = debugText.getValue("debug_test_notification_desc"),
              onClick = {
                val sent = component.platformUtilities.sendDebugNotification()
                showReport(debugText.getValue("debug_test_notification"), if (sent) debugText.getValue("debug_notification_sent") else debugText.getValue("debug_notification_failed"))
              }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_simulate_crash"),
              spotlightDescription = debugText.getValue("debug_simulate_crash_desc"),
              onClick = { crashConfirm = true }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_plural_kit_test"),
              spotlightDescription = debugText.getValue("debug_plural_kit_test_desc"),
              onClick = { runPluralKitSmokeTest() }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_chat_stress_test"),
              spotlightDescription = debugText.getValue("debug_chat_stress_test_desc"),
              onClick = component::navigateToStressTests
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = debugText.getValue("debug_avatar_test"),
              spotlightDescription = debugText.getValue("debug_avatar_test_desc"),
              onClick = component::navigateToAvatarTest
            )
          }
        )
        if (!historyOpen) {
          item {
            SettingsNavigationItem(
              cardGroupPosition = CardGroupPosition.SINGLE,
              text = debugText.getValue("debug_statistics_history_title"),
              spotlightDescription = debugText.getValue("debug_statistics_history_desc"),
              onClick = { historyOpen = true }
            )
          }
        } else {
          item {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(debugText.getValue("debug_statistics_history_desc"), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
              Text(debugText.getValue("debug_statistics_history_days"))
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { historyDays = 7 }, enabled = !busy) {
                  Text(if (historyDays == 7) "[7 дней]" else "7 дней")
                }
                TextButton(onClick = { historyDays = 30 }, enabled = !busy) {
                  Text(if (historyDays == 30) "[30 дней]" else "30 дней")
                }
              }
              Button(onClick = { runStatisticsHistory("fronts") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(debugText.getValue("debug_generate_front_history"))
              }
              Button(onClick = { runStatisticsHistory("meals") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(debugText.getValue("debug_generate_meal_history"))
              }
              Button(onClick = { runStatisticsHistory("moods") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(debugText.getValue("debug_generate_mood_history"))
              }
              Button(onClick = { runStatisticsHistory("all") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(debugText.getValue("debug_generate_all_history"))
              }
              TextButton(onClick = { runStatisticsHistory("clear") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(debugText.getValue("debug_clear_statistics_history"))
              }
              if (busy) Text(debugText.getValue("debug_history_running"))
            }
          }
        }
      }
    }
  )

  if (profileOpen) {
    AlertDialog(
      onDismissRequest = { profileOpen = false },
      title = { Text(debugText.getValue("debug_scroll_profile")) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(debugText.getValue("debug_scroll_profile_body"))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
              val started = component.platformUtilities.startDebugFrameMetrics("3200 alters")
              showReport(debugText.getValue("debug_scroll_profile_title"), if (started) debugText.getValue("debug_scroll_started_3200") else debugText.getValue("debug_scroll_start_failed"))
            }) { Text(debugText.getValue("debug_start_3200")) }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
              val started = component.platformUtilities.startDebugFrameMetrics("1000 message chat")
              showReport(debugText.getValue("debug_scroll_profile_title"), if (started) debugText.getValue("debug_scroll_started_chat") else debugText.getValue("debug_scroll_start_failed"))
            }) { Text(debugText.getValue("debug_start_long_chat")) }
          }
          Button(onClick = {
            val result = component.platformUtilities.stopDebugFrameMetrics()
            component.platformUtilities.appendPerfLog(result)
            showReport(debugText.getValue("debug_scroll_profile_result"), result)
          }) { Text(debugText.getValue("debug_stop_report")) }
        }
      },
      confirmButton = { TextButton(onClick = { profileOpen = false }) { Text(debugText.getValue("debug_close")) } }
    )
  }

  if (logKind != null) {
    val perf = logKind == "perf"
    val localChat = logKind == "local_chat"
    AlertDialog(
      onDismissRequest = { logKind = null },
      title = { Text(when { localChat -> "Логи локальных чатов"; perf -> debugText.getValue("debug_perf_log"); else -> debugText.getValue("debug_error_log") }) },
      text = {
        SelectionContainer {
          LazyColumn(Modifier.padding(8.dp)) { item { Text(logContent) } }
        }
      },
      confirmButton = {
        TextButton(onClick = { clipboard.setText(AnnotatedString(logContent)) }) { Text(debugText.getValue("debug_copy")) }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(onClick = {
            when {
              localChat -> LocalChatDiagnostics.clear()
              perf -> component.platformUtilities.clearPerfLog()
              else -> component.platformUtilities.clearCrashLog()
            }
            logContent = debugText.getValue("debug_log_cleared")
          }) { Text(debugText.getValue("debug_clear")) }
          TextButton(onClick = { logKind = null }) { Text(debugText.getValue("debug_close")) }
        }
      }
    )
  }

  if (reportOpen) {
    AlertDialog(
      onDismissRequest = { reportOpen = false },
      title = { Text(reportTitle) },
      text = {
        SelectionContainer {
          LazyColumn(Modifier.padding(8.dp)) { item { Text(reportContent) } }
        }
      },
      confirmButton = {
        TextButton(onClick = { clipboard.setText(AnnotatedString(reportContent)) }) { Text(debugText.getValue("debug_copy")) }
      },
      dismissButton = { TextButton(onClick = { reportOpen = false }) { Text(debugText.getValue("debug_close")) } }
    )
  }

  if (crashConfirm) {
    AlertDialog(
      onDismissRequest = { crashConfirm = false },
      title = { Text(debugText.getValue("debug_crash_confirm_title")) },
      text = { Text(debugText.getValue("debug_crash_confirm_body")) },
      confirmButton = {
        TextButton(onClick = {
          crashConfirm = false
          component.platformUtilities.simulateDebugCrash()
        }) { Text(debugText.getValue("debug_crash_confirm_action")) }
      },
      dismissButton = { TextButton(onClick = { crashConfirm = false }) { Text(debugText.getValue("debug_cancel")) } }
    )
  }
}
