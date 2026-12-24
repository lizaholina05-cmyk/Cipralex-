package app.octocon.app.ui.compose.screens.main.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.style.TextOverflow
import app.octocon.app.ui.compose.LocalChildPanelsMode
import app.octocon.app.ui.compose.components.shared.BackNavigationButton
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.model.main.hometabs.LocalChatStore
import app.octocon.app.ui.model.main.settings.SettingsDebugStressTestsComponent
import app.octocon.app.utils.globalSerializer
import app.octocon.app.utils.DebugImageSourceCache
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlin.time.measureTime

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsDebugStressTestsScreen(component: SettingsDebugStressTestsComponent) {
  val store = component.localChatStore
  val messages by store.messages.collectAsState()
  val chats by store.chats.collectAsState()
  val alters by component.api.alters.collectAsState()
  val scope = rememberCoroutineScope()
  var confirmAction by remember { mutableStateOf<String?>(null) }
  var messageCount by remember { mutableStateOf(100) }
  var alterCount by remember { mutableStateOf(100) }
  var frontDays by remember { mutableStateOf(7) }
  var moodDays by remember { mutableStateOf(7) }
  var chatCount by remember { mutableStateOf(50) }
  var selectedImageUris by remember { mutableStateOf(DebugImageSourceCache.uris) }
  var folderMessage by remember { mutableStateOf(DebugImageSourceCache.message ?: "Папка не выбрана.") }
  var selectedChatId by remember { mutableStateOf("") }
  var mediaTargetChatId by remember { mutableStateOf<String?>(null) }
  var chatMenuExpanded by remember { mutableStateOf(false) }
  var includeGeneralChat by remember { mutableStateOf(false) }
  var mediaCount by remember { mutableStateOf(50) }
  var mediaWithCaption by remember { mutableStateOf(true) }
  var progress by remember { mutableStateOf(0) }
  var total by remember { mutableStateOf(0) }
  var operationJob by remember { mutableStateOf<Job?>(null) }
  var running by remember { mutableStateOf(false) }
  var report by remember { mutableStateOf("Тесты ещё не запускались.") }
  LaunchedEffect(store) { store.load() }
  val senders = alters.ensureData.map { it.id to (it.name ?: "Альтер ${it.id}") }
  val actualSenders = senders.ifEmpty { listOf(0 to "Тест") }
  val selectedMediaChat = chats.firstOrNull { it.id == selectedChatId }
  LaunchedEffect(chats) {
    if (chats.none { it.id == selectedChatId }) {
      selectedChatId = chats.firstOrNull { it.type == app.octocon.app.api.model.ChatType.GENERAL }?.id
        ?: chats.firstOrNull()?.id.orEmpty()
    }
  }

  fun runConfirmed(action: String) {
    confirmAction = null
    if (running) return
    running = true
    operationJob = scope.launch {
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
          "integrity" -> elapsed = measureTime { problems = store.debugIntegrityProblems(alters.ensureData.map { it.id }.toSet()) }
          "delete" -> elapsed = measureTime {
            store.debugDeleteData()
            component.api.debugClearGeneratedData()
          }
          "chatavatars" -> {
            val candidates = store.chats.value.filter { includeGeneralChat || it.type != app.octocon.app.api.model.ChatType.GENERAL }
            check(selectedImageUris.isNotEmpty()) { "Сначала выбери папку с изображениями." }
            check(candidates.isNotEmpty()) { "Нет чатов для назначения аватарок." }
            if (!component.platformUtilities.debugChatAvatarBackupExists()) {
              val urls = candidates.associate { it.id to (it.avatarUri ?: "") }
              check(component.platformUtilities.debugCreateChatAvatarBackup(globalSerializer.encodeToString(urls))) {
                "Не удалось создать резервную копию аватарок чатов."
              }
            }
            progress = 0
            total = candidates.size
            var avatarFailures = 0
            elapsed = measureTime {
              withContext(Dispatchers.IO) {
                candidates.forEachIndexed { index, chat ->
                  try {
                    val bytes = component.platformUtilities.readDebugAvatarImage(selectedImageUris[index % selectedImageUris.size])
                    val uri = component.platformUtilities.storeLocalChatAvatar(chat.id, bytes)
                      ?: error("Не удалось сохранить аватар чата")
                    store.setAvatar(chat.id, uri)
                  } catch (cancel: CancellationException) { throw cancel }
                  catch (error: Throwable) {
                    avatarFailures++
                    component.platformUtilities.writeLocalData(
                      "crash_log.txt",
                      component.platformUtilities.readCrashLog().orEmpty() + "\\n[Тест аватарок чатов] " + chat.id + ": " + (error.message ?: "ошибка")
                    )
                  } finally {
                    withContext(Dispatchers.Main) { progress = index + 1 }
                  }
                }
              }
            }
            problems = listOf("Обновлено чатов: " + (candidates.size - avatarFailures) + "; ошибок: " + avatarFailures)
          }
          "chatmedia" -> {
            check(selectedImageUris.isNotEmpty()) { "Сначала выбери папку с изображениями." }
            val targetChatId = mediaTargetChatId ?: selectedChatId
            check(targetChatId.isNotBlank()) { "Чат для медиа не выбран." }
            store.load()
            val chat = store.chats.value.singleOrNull { it.id == targetChatId }
              ?: error("Чат с ID $targetChatId не найден в chats.json. Обнови список и выбери его снова.")
            val eligible = when (chat.type) {
              app.octocon.app.api.model.ChatType.GENERAL -> senders
              app.octocon.app.api.model.ChatType.GROUP,
              app.octocon.app.api.model.ChatType.DIRECT -> {
                check(chat.participantIds.isNotEmpty()) {
                  if (chat.type == app.octocon.app.api.model.ChatType.GROUP) "В группе нет участников." else "В личном чате нет участников."
                }
                val matching = chat.participantIds.distinct().mapNotNull { id ->
                  senders.firstOrNull { it.first == id }
                }
                check(matching.isNotEmpty()) {
                  "Не найден локальный альтер-отправитель среди участников выбранного чата."
                }
                matching
              }
            }
            check(eligible.isNotEmpty()) {
              if (chat.type == app.octocon.app.api.model.ChatType.GENERAL) "Нет локальных альтеров для отправки."
              else "Не найден локальный альтер-отправитель среди участников выбранного чата."
            }
            val sender = eligible.first()
            val media = mutableListOf<app.octocon.app.utils.LocalChatMedia>()
            var mediaFailures = 0
            progress = 0
            total = mediaCount
            elapsed = measureTime {
              withContext(Dispatchers.IO) {
                repeat(mediaCount) { index ->
                  try {
                    val uri = selectedImageUris[index % selectedImageUris.size]
                    val item = component.platformUtilities.storeDebugChatMedia(uri)
                    if (item != null) media += item else mediaFailures++
                  } catch (cancel: CancellationException) { throw cancel }
                  catch (error: Throwable) {
                    mediaFailures++
                    component.platformUtilities.writeLocalData(
                      "crash_log.txt",
                      component.platformUtilities.readCrashLog().orEmpty() +
                        "\\n[Наполнение чата медиа] ${chat.title}: ${error.message ?: error::class.simpleName}"
                    )
                  }
                  withContext(Dispatchers.Main) { progress = index + 1 }
                }
              }
              check(media.isNotEmpty()) { "Не удалось подготовить ни одного изображения. Проверь файлы и разрешение к папке." }
              val previousCount = store.messages.value.count { it.chatId == chat.id && it.mediaUri != null }
              val insertedCount = store.sendMedia(
                chatId = targetChatId,
                senderId = sender.first,
                senderName = sender.second,
                text = if (mediaWithCaption) "Тестовое вложение из локальной папки" else "",
                media = media
              )
              check(insertedCount == media.size) {
                "Хранилище добавило $insertedCount из ${media.size} вложений в чат ${chat.title}."
              }
              store.load()
              val persistedCount = store.messages.value.count {
                it.chatId == targetChatId && it.mediaUri != null
              } - previousCount
              check(persistedCount == media.size) {
                "Проверка chat_messages.json не прошла: для ${chat.title} записано $persistedCount из ${media.size} вложений."
              }
            }
            problems = listOf(
              "Чат назначения: ${chat.title} ($targetChatId)",
              "Добавлено сообщений с вложениями: ${media.size}",
              "Ошибок чтения файлов: ${mediaFailures}",
              "Отправитель: ${sender.second}"
            )
          }
          "restorechat" -> {
            val json = component.platformUtilities.readLocalData("avatars_backup/chat_avatar_urls.json")
              ?: error("Резервная копия аватарок чатов не найдена.")
            val urls = globalSerializer.decodeFromString<Map<String, String>>(json)
            check(component.platformUtilities.debugRestoreChatAvatarFiles()) { "Не удалось восстановить файлы аватарок чатов." }
            store.restoreChatAvatarUris(urls.mapValues { (_, value) -> value.takeIf { it.isNotBlank() } })
            component.platformUtilities.debugDeleteChatAvatarBackup()
            problems = listOf("Исходные аватарки чатов восстановлены.")
          }
          "alters" -> elapsed = measureTime { component.api.debugGenerateAlters(alterCount) }
          "fronts" -> elapsed = measureTime {
            val generated = component.api.debugGenerateFrontHistory(frontDays)
            problems = listOf("Создано интервалов: " + generated)
          }
          "moods" -> elapsed = measureTime {
            val generated = component.api.debugGenerateMoodHistory(moodDays)
            problems = listOf("Создано записей состояний: " + generated)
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
            val generatedFrontCount = component.api.debugGenerateFrontHistory(7)
            val frontsJson = component.platformUtilities.readLocalData("octocon-local-fronts.json").orEmpty()
            val frontsPass = frontsJson.contains("debug-front-") && generatedFrontCount == 21
            val group = store.chats.value.firstOrNull { it.type == app.octocon.app.api.model.ChatType.GROUP }
            val senderPass = group == null || group.participantIds.all { store.debugCanSelectSender(group.id, it) }
            problems = listOf(
              "Чат: " + if (chatPass) "PASS" else "FAIL",
              "Альтер: " + if (alterPass && created == 100) "PASS" else "FAIL",
              "Фронт: " + if (frontsPass) "PASS" else "FAIL",
              "Ограничение отправителя группы: " + if (senderPass) "PASS" else "FAIL"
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
          "delete" -> "Удалены только тестовые сообщения/чаты, сгенерированные альтеры/фронты/группы и записи debug-mood-. Настоящие записи дневника сохранены."
          "chatavatars", "chatmedia", "restorechat" -> problems.joinToString("\n")
          "alters" -> "Создано тестовых альтеров: " + alterCount + " (цвета и 8 тестовых групп)."
          "fronts" -> problems.joinToString("\n")
          "moods" -> problems.joinToString("\n")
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
        if (action in setOf("alters", "fronts", "moods", "bulk", "single", "chatmedia", "chatavatars")) {
          component.platformUtilities.appendPerfLog(
            "Стресс-тест " + action + ": " + elapsed.inWholeMilliseconds + " мс; " +
              "сообщений=" + countMessages + "; чатов=" + countChats + "\n" + detail
          )
        }
      } catch (cancel: CancellationException) {
        report = "Операция отменена."
        throw cancel
      } catch (error: Throwable) {
        val detail = error.message ?: error::class.simpleName ?: "неизвестная ошибка"
        report = "Ошибка теста: $detail"
        runCatching {
          component.platformUtilities.writeLocalData(
            "crash_log.txt",
            component.platformUtilities.readCrashLog().orEmpty() + "\\n[Стресс-тесты локального чата] " + detail
          )
        }
        runCatching { component.platformUtilities.showAlert("Стресс-тест чата: $detail") }
      } finally {
        mediaTargetChatId = null
        running = false
        operationJob = null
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


            Text("Общий источник изображений")
            Button(
              onClick = {
                component.platformUtilities.selectDebugAvatarFolder { uris, message ->
                  selectedImageUris = uris
                  DebugImageSourceCache.update(uris, message)
                  folderMessage = message ?: "Найдено изображений: " + uris.size
                }
              },
              enabled = !running,
              modifier = Modifier.fillMaxWidth()
            ) { Text(if (selectedImageUris.isEmpty()) "Выбрать папку" else "Выбрать папку заново") }
            Text(folderMessage + " Найдено: " + selectedImageUris.size)
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
              androidx.compose.material3.Checkbox(checked = includeGeneralChat, onCheckedChange = { includeGeneralChat = it })
              Text("Включить общий чат при назначении аватарок")
            }
            Button(onClick = { confirmAction = "chatavatars" }, enabled = !running && selectedImageUris.isNotEmpty() && chats.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Назначить аватарки чатам из папки") }
            Button(onClick = { confirmAction = "restorechat" }, enabled = !running && component.platformUtilities.debugChatAvatarBackupExists(), modifier = Modifier.fillMaxWidth()) { Text("Восстановить прежние аватарки чатов") }
            Text("Чат для медиа")
            Box(modifier = Modifier.fillMaxWidth()) {
              Button(
                onClick = { chatMenuExpanded = true },
                enabled = !running && chats.isNotEmpty(),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                  Text(
                    when (selectedMediaChat?.type) {
                      app.octocon.app.api.model.ChatType.GENERAL -> "🌐"
                      app.octocon.app.api.model.ChatType.DIRECT -> "👤"
                      app.octocon.app.api.model.ChatType.GROUP -> "👥"
                      null -> "💬"
                    }
                  )
                  Spacer(Modifier.height(0.dp).widthIn(min = 8.dp))
                  Text(
                    selectedMediaChat?.title ?: "Выбрать чат",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                }
              }
              DropdownMenu(
                expanded = chatMenuExpanded,
                onDismissRequest = { chatMenuExpanded = false },
                modifier = Modifier.widthIn(min = 120.dp, max = 320.dp)
              ) {
                chats.forEach { chat ->
                  DropdownMenuItem(
                    text = {
                      Text(
                        chat.title.ifBlank { "Без названия" },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(min = 120.dp, max = 280.dp)
                      )
                    },
                    leadingIcon = {
                      Text(
                        when (chat.type) {
                          app.octocon.app.api.model.ChatType.GENERAL -> "🌐"
                          app.octocon.app.api.model.ChatType.DIRECT -> "👤"
                          app.octocon.app.api.model.ChatType.GROUP -> "👥"
                        }
                      )
                    },
                    onClick = {
                      selectedChatId = chat.id
                      chatMenuExpanded = false
                    }
                  )
                }
              }
            }
            Text("Количество сообщений с картинками: $mediaCount")
            RowButtons(first = "10", second = "50", third = "100", selected = mediaCount.toString(), onSelect = { mediaCount = it.toInt() })
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
              androidx.compose.material3.Checkbox(checked = mediaWithCaption, onCheckedChange = { mediaWithCaption = it })
              Text("Добавлять подпись")
            }
            Button(
              onClick = {
                mediaTargetChatId = selectedChatId
                confirmAction = "chatmedia"
              },
              enabled = !running && selectedImageUris.isNotEmpty() && selectedMediaChat != null,
              modifier = Modifier.fillMaxWidth()
            ) { Text("Наполнить чат картинками из папки") }
            if (running && total > 0) {
              Text("Прогресс: $progress / $total", color = MaterialTheme.colorScheme.primary)
              Button(onClick = { operationJob?.cancel() }, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
            }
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
            Text("История состояний: $moodDays дней")
            RowButtons(first = "7", second = "30", third = null, selected = moodDays.toString(), onSelect = { moodDays = it.toInt() })
            Button(onClick = { confirmAction = "moods" }, enabled = !running, modifier = Modifier.fillMaxWidth()) { Text("Сгенерировать историю состояний") }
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
      "moods" -> "Сгенерировать историю состояний?"
      "reload" -> "Перечитать локальные данные?"
      "smoke" -> "Прогнать локальные смоук-тесты?"
      "chatavatars" -> "Назначить тестовые аватарки чатам?"
      "chatmedia" -> "Добавить изображения в чат?"
      "restorechat" -> "Восстановить аватарки чатов?"
      else -> "Удалить тестовые данные?"
    }
    AlertDialog(
      onDismissRequest = { confirmAction = null },
      title = { Text(title) },
      text = { Text(
        when (action) {
          "delete" -> "Будут удалены только тестовые сообщения/чаты и сгенерированные тестовые альтеры, фронты и группы. Реальные записи не удаляются."
          "alters" -> "Будут добавлены $alterCount тестовых альтеров и тестовые группы. Существующие записи не удаляются."
          "chatavatars" -> "Будут заменены только аватарки чатов. Перед первым запуском создаётся отдельная резервная копия."
          "chatmedia" -> "В выбранный чат добавятся $mediaCount локальных сообщений с изображениями."
          "restorechat" -> "Файлы аватарок чатов и URL будут восстановлены из отдельной резервной копии."
          else -> "Операция работает только с локальными данными устройства."
        }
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
