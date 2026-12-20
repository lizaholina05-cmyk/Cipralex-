package app.octocon.app.ui.compose.screens.main.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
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
import app.octocon.app.ui.compose.components.shared.BackNavigationButton
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.model.main.hometabs.LocalChatStore
import app.octocon.app.ui.model.main.settings.SettingsDebugComponent
import app.octocon.app.utils.globalSerializer
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.decodeFromString

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsDebugScreen(component: SettingsDebugComponent) {
  val settingsData by component.settings.collectAsState()
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val chatStore = remember { LocalChatStore(component.platformUtilities) }
  val alters by component.api.alters.collectAsState()
  val tags by component.api.tags.collectAsState()
  val fronts by component.api.fronts.collectAsState()
  val chats by chatStore.chats.collectAsState()
  val messages by chatStore.messages.collectAsState()

  var logKind by remember { mutableStateOf<String?>(null) }
  var logContent by remember { mutableStateOf("") }
  var reportTitle by remember { mutableStateOf("") }
  var reportContent by remember { mutableStateOf("") }
  var reportOpen by remember { mutableStateOf(false) }
  var profileOpen by remember { mutableStateOf(false) }
  var crashConfirm by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(false) }

  LaunchedEffect(chatStore) { chatStore.load() }

  fun showReport(title: String, body: String) {
    reportTitle = title
    reportContent = body
    reportOpen = true
  }

  fun openLog(perf: Boolean) {
    logKind = if (perf) "perf" else "crash"
    val raw = if (perf) component.platformUtilities.readPerfLog().orEmpty()
      else component.platformUtilities.readCrashLog().orEmpty()
    logContent = if (raw.isBlank()) "Записей нет." else raw.takeLast(50 * 1024)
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
      (it.alter.name ?: "Альтер " + it.alter.id) + " (уровень " + (fullAlter?.securityLevel ?: "—") + ")"
    }.ifBlank { "никого" }
    return buildString {
      appendLine("Cipracon diagnostics")
      appendLine(component.platformUtilities.debugBuildInfo())
      appendLine("Альтеры: всего " + alterList.size + ", архивированных " + alterList.count { it.archived })
      appendLine("Группы/теги: " + tagList.size)
      appendLine("Фронты: " + frontList.size + ", активных " + activeFronts.size)
      appendLine("Чаты: общий " + generalCount + ", личные " + directCount + ", группы " + groupCount)
      appendLine("Сообщения: " + messages.size)
      appendLine("Текущий фронт: " + currentFront)
      appendLine("Уведомления: " + if (settingsData.showPushNotifications) "включены" else "выключены")
      appendLine("Singlet mode: " + settingsData.isSinglet)
      appendLine("Локальные настройки: token пустой=" + component.api.token.value.isBlank())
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
          "Тест импорта PluralKit",
          "Результат: " + if (pass) "PASS" else "FAIL" +
            "\nПервый импорт: альтеров " + firstAlters + "/2, групп " + firstGroups + "/1, записей фронта " + firstSwitches + "/2." +
            "\nПовторный импорт: альтеров " + secondAlters + ", групп " + secondGroups + ", записей фронта " + secondSwitches + "." +
            "\nПовторяющийся элемент участника в тестовом JSON: 1." +
            "\nПовторный импорт не должен создавать дубли."
        )
      } catch (error: Throwable) {
        showReport("Тест импорта PluralKit", "FAIL: " + (error.message ?: error::class.simpleName))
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
          if (LocalChildPanelsMode.current == ChildPanelsMode.SINGLE) BackNavigationButton(component::navigateBack)
        },
        titleTextState = TitleTextState("Отладка"),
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
          "Диагностика",
          settingsData,
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Профиль прокрутки (FPS/jank)",
              spotlightDescription = "FrameMetrics: запусти замер, прокрути нужный экран и останови запись",
              onClick = { profileOpen = true }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Тест бэкапа (round-trip)",
              spotlightDescription = "Создаёт резервную копию filesDir и восстанавливает её в отдельную временную копию без удаления исходных данных",
              onClick = {
                if (!busy) {
                  busy = true
                  val countSummary = "До теста: альтеров " + alters.ensureData.size +
                    ", фронтов " + fronts.ensureData.size +
                    ", чатов " + chats.size + ", сообщений " + messages.size + "."
                  scope.launch(Dispatchers.IO) {
                    val result = runCatching { component.platformUtilities.debugRoundTripBackup() }
                      .getOrElse { "FAIL: " + (it.message ?: "ошибка копирования") }
                    withContext(Dispatchers.Main) {
                      busy = false
                      showReport("Тест бэкапа (round-trip)", countSummary + "\n" + result)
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
              text = "Copy diagnostics",
              spotlightDescription = "Собирает локальную сводку и копирует её в буфер обмена",
              onClick = {
                val summary = diagnostics()
                clipboard.setText(AnnotatedString(summary))
                showReport("Диагностика скопирована", summary)
              }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Лог производительности (CipraconPerf)",
              spotlightDescription = "Последние 50 КБ perf_log.txt",
              onClick = { openLog(true) }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Лог ошибок (CipraconCrash)",
              spotlightDescription = "Последние 50 КБ crash_log.txt",
              onClick = { openLog(false) }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Тестовое уведомление",
              spotlightDescription = "Показывает локальное уведомление Cipracon / Фронт: тест",
              onClick = {
                val sent = component.platformUtilities.sendDebugNotification()
                showReport("Тестовое уведомление", if (sent) "Уведомление отправлено локально." else "Не удалось показать уведомление. Проверь разрешение на уведомления Android.")
              }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Симулировать краш",
              spotlightDescription = "После подтверждения приложение завершится; stacktrace будет записан crash handler",
              onClick = { crashConfirm = true }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Тест импорта PluralKit",
              spotlightDescription = "Импортирует встроенный тестовый JSON дважды и восстанавливает исходные локальные JSON-файлы",
              onClick = { runPluralKitSmokeTest() }
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Стресс-тесты локального чата",
              spotlightDescription = "Нагрузочные тесты, проверка целостности и очистка тестовых данных",
              onClick = component::navigateToStressTests
            )
          },
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Тест аватарок",
              spotlightDescription = "Проверка скорости и расхода памяти при назначении множества аватарок",
              onClick = component::navigateToAvatarTest
            )
          }
        )
      }
    }
  )

  if (profileOpen) {
    AlertDialog(
      onDismissRequest = { profileOpen = false },
      title = { Text("Профиль прокрутки (FPS/jank)") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("Нажми «Старт», закрой это окно, перейди к нужному списку (3200 альтеров или длинному чату на 1000 сообщений), прокрути его, вернись сюда и нажми «Стоп». Замер выполняется на уровне Android Window и продолжает собираться при переходе между экранами.")
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
              val started = component.platformUtilities.startDebugFrameMetrics("3200 alters")
              showReport("Профиль прокрутки", if (started) "Запись началась. Перейди к списку 3200 альтеров, прокрути и вернись для остановки." else "Не удалось начать запись. Возможно, замер уже идёт или Android ниже API 24.")
            }) { Text("Старт: 3200 альтеров") }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
              val started = component.platformUtilities.startDebugFrameMetrics("1000 message chat")
              showReport("Профиль прокрутки", if (started) "Запись началась. Перейди в длинный чат, прокрути и вернись для остановки." else "Не удалось начать запись. Возможно, замер уже идёт или Android ниже API 24.")
            }) { Text("Старт: длинный чат") }
          }
          Button(onClick = {
            val result = component.platformUtilities.stopDebugFrameMetrics()
            component.platformUtilities.appendPerfLog(result)
            showReport("Результат FPS/jank", result)
          }) { Text("Стоп и отчёт") }
        }
      },
      confirmButton = { TextButton(onClick = { profileOpen = false }) { Text("Закрыть") } }
    )
  }

  if (logKind != null) {
    val perf = logKind == "perf"
    AlertDialog(
      onDismissRequest = { logKind = null },
      title = { Text(if (perf) "Лог производительности (CipraconPerf)" else "Лог ошибок (CipraconCrash)") },
      text = {
        SelectionContainer {
          LazyColumn(Modifier.padding(8.dp)) { item { Text(logContent) } }
        }
      },
      confirmButton = {
        TextButton(onClick = { clipboard.setText(AnnotatedString(logContent)) }) { Text("Скопировать") }
      },
      dismissButton = {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          TextButton(onClick = {
            if (perf) component.platformUtilities.clearPerfLog() else component.platformUtilities.clearCrashLog()
            logContent = "Лог очищен."
          }) { Text("Очистить") }
          TextButton(onClick = { logKind = null }) { Text("Закрыть") }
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
        TextButton(onClick = { clipboard.setText(AnnotatedString(reportContent)) }) { Text("Скопировать") }
      },
      dismissButton = { TextButton(onClick = { reportOpen = false }) { Text("Закрыть") } }
    )
  }

  if (crashConfirm) {
    AlertDialog(
      onDismissRequest = { crashConfirm = false },
      title = { Text("Симулировать краш?") },
      text = { Text("Приложение немедленно завершится. После следующего запуска открой «Лог ошибок», чтобы проверить stacktrace в crash_log.txt. Сначала сохрани важные изменения.") },
      confirmButton = {
        TextButton(onClick = {
          crashConfirm = false
          component.platformUtilities.simulateDebugCrash()
        }) { Text("Да, завершить приложение") }
      },
      dismissButton = { TextButton(onClick = { crashConfirm = false }) { Text("Отмена") } }
    )
  }
}
