package app.octocon.app.ui.compose.screens.main.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import app.octocon.app.ui.compose.LocalChildPanelsMode
import app.octocon.app.ui.compose.components.shared.BackNavigationButton
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.model.main.hometabs.LocalChatStore
import app.octocon.app.ui.model.main.settings.SettingsDebugStressTestsComponent
import app.octocon.app.utils.globalSerializer
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlin.time.measureTime

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsDebugStressTestsScreen(component: SettingsDebugStressTestsComponent) {
  val store = remember { LocalChatStore(component.platformUtilities) }
  val messages by store.messages.collectAsState()
  val chats by store.chats.collectAsState()
  val alters by component.api.alters.collectAsState()
  val scope = rememberCoroutineScope()
  var confirmAction by remember { mutableStateOf<String?>(null) }
  var messageCount by remember { mutableStateOf(100) }
  var alterCount by remember { mutableStateOf(100) }
  var frontDays by remember { mutableStateOf(7) }
  var chatCount by remember { mutableStateOf(50) }
  var running by remember { mutableStateOf(false) }
  var report by remember { mutableStateOf("Тесты ещё не запускались.") }
  LaunchedEffect(store) { store.load() }
  val senders = alters.ensureData.map { it.id to (it.name ?: "Альтер ${it.id}") }
  val actualSenders = senders.ifEmpty { listOf(0 to "Тест") }

  fun runConfirmed(action: String) {
    confirmAction = null
    if (running) return
    running = true
    scope.launch {
      var problems: List<String> = emptyList()
      var elapsed = kotlin.time.Duration.ZERO
      try {
        when (action) {
          "bulk" -> elapsed = measureTime { store.debugInsertMessages(messageCount, actualSenders) }
          "single" -> {
            store.debugEnsureStressChat()
            elapsed = measureTime {
              repeat(200) { index ->
                val sender = actualSenders[index % actualSenders.size]
                store.send("debug-stress", sender.first, sender.second,
                  "Обычная отправка №${index + 1}: проверка последовательной записи в локальное хранилище.")
              }
            }
          }
          "chats" -> elapsed = measureTime { store.debugCreateChats(chatCount, actualSenders) }
          "integrity" -> elapsed = measureTime { problems = store.debugIntegrityProblems() }
          "delete" -> elapsed = measureTime { store.debugDeleteData() }
          "alters" -> elapsed = measureTime { component.api.debugGenerateAlters(alterCount) }
          "fronts" -> elapsed = measureTime {
            val generated = component.api.debugGenerateFrontHistory(frontDays)
            problems = listOf("Создано интервалов: " + generated)
          }
          "reload" -> {
            val apiReport = component.api.debugReloadLocalData()
            store.load()
            problems = listOf(apiReport)
          }
          "smoke" -> {
            val before = store.messages.value.size
            store.debugEnsureStressChat()
            store.send("debug-stress", actualSenders.first().first, actualSenders.first().second, "Smoke test message")
            val persisted = component.platformUtilities.readLocalData("chat_messages.json").orEmpty()
            val chatPass = persisted.contains("Smoke test message") && store.messages.value.size == before + 1
            val created = component.api.debugGenerateAlters(100)
            val altersJson = component.platformUtilities.readLocalData("octocon-local-alters.json").orEmpty()
            val alterPass = altersJson.contains("Тестовый альтер")
            problems = listOf(
              "Чат: " + if (chatPass) "PASS" else "FAIL",
              "Альтер: " + if (alterPass && created == 100) "PASS" else "FAIL"
            )
          }
        }
        val countMessages = store.messages.value.size
        val countChats = store.chats.value.size
        val jsonSize = component.platformUtilities.readLocalData("chat_messages.json")?.length
          ?: globalSerializer.encodeToString(store.messages.value).length
        val detail = when (action) {
          "single" -> "Время на сообщение: ${(elapsed.inWholeNanoseconds / 200.0 / 1_000_000.0)} мс"
          "integrity" -> if (problems.isEmpty()) "Всё в порядке" else problems.joinToString("\n")
          "delete" -> "Удалены только чаты и сообщения с id debug-*."
          "alters" -> "Создано тестовых альтеров: " + alterCount + " (цвета и 8 тестовых групп)."
          "fronts" -> problems.joinToString("\n")
          "reload" -> problems.joinToString("\n")
          "smoke" -> problems.joinToString("\n")
          else -> "Операция завершена."
        }
        report = buildString {
          appendLine("Тест: ${when(action) { "bulk" -> "Добавить сообщения"; "single" -> "Отправить по одному"; "chats" -> "Создать чаты"; "integrity" -> "Проверить целостность"; else -> "Удалить тестовые данные" }}")
          appendLine("Время: ${elapsed.inWholeMilliseconds} мс")
          appendLine("Сообщений в хранилище: $countMessages")
          appendLine("Чатов в хранилище: $countChats")
          appendLine("Размер chat_messages.json: $jsonSize символов")
          append(detail)
        }
      } catch (error: Throwable) {
        report = "Ошибка теста: ${error.message ?: error::class.simpleName}"
      } finally {
        running = false
      }
    }
  }

  OctoScaffold(
    topBar = { topAppBarState, scrollBehavior, _ ->
      OctoTopBar(
        navigation = {
          if (LocalChildPanelsMode.current == ChildPanelsMode.SINGLE) BackNavigationButton(component::navigateBack)
        },
        titleTextState = TitleTextState("Стресс-тесты локального чата"),
        topAppBarState = topAppBarState,
        scrollBehavior = scrollBehavior
      )
    },
    content = { _, _ ->
      LazyColumn(
        modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Все создаваемые объекты изолированы префиксом debug-. Обычные чаты и сообщения тесты не удаляют и не изменяют.")

            Text("Создать альтеров: $alterCount")
            RowButtons(
              first = "100", second = "1000", third = "3200",
              selected = alterCount.toString(),
              onSelect = { alterCount = it.toInt() }
            )
            Button(onClick = { confirmAction = "alters" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Создать $alterCount альтеров") }
            Text("История фронта: $frontDays дней")
            RowButtons(
              first = "7", second = "30", third = null,
              selected = frontDays.toString(),
              onSelect = { frontDays = it.toInt() }
            )
            Button(onClick = { confirmAction = "fronts" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Сгенерировать историю фронта") }
            Button(onClick = { confirmAction = "smoke" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Прогнать смоук-тесты") }
            Button(onClick = { confirmAction = "reload" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Reload from disk") }
            Text("Добавить сообщений: $messageCount")
            RowButtons(
              first = "100", second = "1000", third = "10000",
              selected = messageCount.toString(),
              onSelect = { messageCount = it.toInt() }
            )
            Button(onClick = { confirmAction = "bulk" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Добавить сообщения") }
            Spacer(Modifier.height(4.dp))
            Button(onClick = { confirmAction = "single" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Отправить по одному (200)") }
            Text("Создать чаты: $chatCount")
            RowButtons(
              first = "50", second = "200", third = null,
              selected = chatCount.toString(),
              onSelect = { chatCount = it.toInt() }
            )
            Button(onClick = { confirmAction = "chats" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Создать чаты") }
            Button(onClick = { confirmAction = "integrity" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Проверить целостность") }
            Button(onClick = { confirmAction = "delete" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Удалить тестовые данные") }
            if (running) Text("Выполняется тест…", color = MaterialTheme.colorScheme.primary)
            Text("Последний отчёт", style = MaterialTheme.typography.titleMedium)
            Text(report, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    }
  )

  confirmAction?.let { action ->
    val title = when(action) {
      "bulk" -> "Добавить сообщения?"
      "single" -> "Отправить 200 сообщений?"
      "chats" -> "Создать тестовые чаты?"
      "integrity" -> "Проверить целостность?"
      "alters" -> "Создать тестовых альтеров?"
      "fronts" -> "Сгенерировать историю фронта?"
      "reload" -> "Перечитать локальные данные?"
      "smoke" -> "Прогнать локальные смоук-тесты?"
      else -> "Удалить тестовые данные?"
    }
    AlertDialog(
      onDismissRequest = { confirmAction = null },
      title = { Text(title) },
      text = { Text(
        if (action == "delete") "Будут удалены только тестовые объекты с префиксом debug-. Реальные данные не затрагиваются."
        else if (action == "alters") "Будут добавлены $alterCount тестовых альтеров и тестовые группы. Существующие записи не удаляются."
        else "Операция работает только с локальными данными устройства."
      ) },
      confirmButton = { TextButton(onClick = { runConfirmed(action) }) { Text("Продолжить") } },
      dismissButton = { TextButton(onClick = { confirmAction = null }) { Text("Отмена") } }
    )
  }
}

@Composable
private fun RowButtons(
  first: String,
  second: String,
  third: String?,
  selected: String,
  onSelect: (String) -> Unit
) {
  androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOfNotNull(first, second, third).forEach { value ->
      TextButton(onClick = { onSelect(value) }) {
        Text(if (selected == value) "[$value]" else value)
      }
    }
  }
}
