package app.octocon.app.ui.compose.screens.main.settings.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import app.octocon.app.ui.model.main.settings.SettingsDebugAvatarTestComponent
import app.octocon.app.utils.globalSerializer
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.PrintWriter
import java.io.StringWriter
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.time.TimeSource
import kotlin.time.measureTime

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsDebugAvatarTestScreen(component: SettingsDebugAvatarTestComponent) {
  val alters = component.api.alters.collectAsState().value.ensureData
  val scope = rememberCoroutineScope()
  var selectedImageUris by remember { mutableStateOf<List<String>>(emptyList()) }
  var folderMessage by remember { mutableStateOf("Папка не выбрана.") }
  var confirmStart by remember { mutableStateOf(false) }
  var confirmRestore by remember { mutableStateOf(false) }
  var progress by remember { mutableIntStateOf(0) }
  var total by remember { mutableIntStateOf(0) }
  var running by remember { mutableStateOf(false) }
  var report by remember { mutableStateOf("Тест ещё не запускался.") }
  var avatarJob by remember { mutableStateOf<Job?>(null) }
  val hasBackup = component.platformUtilities.debugAvatarBackupExists()

  fun appendError(message: String, error: Throwable? = null) {
    val stack = error?.let {
      val writer = StringWriter()
      it.printStackTrace(PrintWriter(writer))
      writer.toString()
    }.orEmpty()
    val old = component.platformUtilities.readCrashLog().orEmpty()
    component.platformUtilities.writeLocalData(
      "crash_log.txt",
      (old + "\n[Тест аватарок] " + message + if (stack.isNotBlank()) "\n" + stack else "").takeLast(50 * 1024)
    )
  }

  fun startTest(imageUris: List<String>) {
    if (running || imageUris.isEmpty() || alters.isEmpty()) return
    confirmStart = false
    running = true
    progress = 0
    total = imageUris.size + alters.size
    avatarJob = scope.launch {
      var readSucceeded = 0
      var readFailed = 0
      var alterUpdated = 0
      var saveFailed = 0
      var canceled = false
      var fatalError: String? = null
      var elapsed = kotlin.time.Duration.ZERO
      var memoryBefore = ""
      var memoryAfter = ""
      val errorSamples = mutableListOf<String>()
      val processed = mutableListOf<Pair<String, ByteArray>>()
      val startedAt = TimeSource.Monotonic.markNow()

      fun recordError(stage: String, fileName: String, uri: String, error: Throwable) {
        val writer = StringWriter()
        error.printStackTrace(PrintWriter(writer))
        val detail = "$stage; файл: $fileName; URI: $uri; класс: ${error::class.qualifiedName}; message: ${error.message}\n" +
          writer.toString().takeLast(5000)
        if (errorSamples.size < 12) errorSamples.add(detail)
        runCatching { appendError(detail, error) }
      }

      try {
        withContext(Dispatchers.IO) {
          memoryBefore = component.platformUtilities.debugAvatarMemoryReport()
          if (!component.platformUtilities.debugAvatarBackupExists()) {
            val originalUrls = alters.associate { it.id to (it.avatarUrl ?: "") }
            check(component.platformUtilities.debugCreateAvatarBackup(globalSerializer.encodeToString(originalUrls))) {
              "Не удалось создать резервную копию avatars_backup/alters"
            }
          }

          elapsed = measureTime {
            // Этап 1: читаем и декодируем каждый файл независимо. Ошибка файла не прерывает список.
            imageUris.forEachIndexed { index, imageUri ->
              currentCoroutineContext().ensureActive()
              val fileName = imageUri.substringAfterLast('/').substringBefore('?')
                .ifBlank { "изображение №${index + 1}" }
              try {
                val bytes = component.platformUtilities.prepareDebugAvatarSquareFromUri(imageUri)
                processed.add(fileName to bytes)
                readSucceeded++
              } catch (cancel: CancellationException) {
                throw cancel
              } catch (error: Throwable) {
                readFailed++
                recordError("Ошибка чтения изображения", fileName, imageUri, error)
              } finally {
                withContext(Dispatchers.Main) { progress = index + 1 }
              }
            }

            // Не начинаем менять аватары, если ни одно изображение не удалось прочитать.
            check(processed.isNotEmpty()) {
              "Не удалось прочитать ни одного изображения; назначение аватаров отменено."
            }

            // Этап 2: назначаем обработанные изображения всем альтерам по кругу.
            alters.forEachIndexed { index, alter ->
              currentCoroutineContext().ensureActive()
              val (fileName, bytes) = processed[index % processed.size]
              try {
                check(component.api.setLocalAvatarForDebug(alter.id, bytes)) {
                  "Не удалось сохранить аватар альтера ${alter.id} (изображение $fileName)"
                }
                alterUpdated++
              } catch (cancel: CancellationException) {
                throw cancel
              } catch (error: Throwable) {
                saveFailed++
                recordError("Ошибка сохранения аватара альтера ${alter.id}", fileName, "alter:${alter.id}", error)
              } finally {
                withContext(Dispatchers.Main) { progress = imageUris.size + index + 1 }
              }
            }
          }
          memoryAfter = component.platformUtilities.debugAvatarMemoryReport()
        }
      } catch (cancel: CancellationException) {
        canceled = true
      } catch (error: Throwable) {
        fatalError = "ТЕСТ ПРЕРВАН: ${error::class.qualifiedName}: ${error.message}"
        runCatching { appendError(fatalError!!, error) }
        memoryAfter = runCatching { component.platformUtilities.debugAvatarMemoryReport() }.getOrDefault("Недоступно")
      } finally {
        withContext(NonCancellable + Dispatchers.Main) {
          if (elapsed == kotlin.time.Duration.ZERO) elapsed = startedAt.elapsedNow()
          if (memoryAfter.isBlank()) memoryAfter = component.platformUtilities.debugAvatarMemoryReport()
          report = buildString {
            appendLine("Тест: назначение изображений из выбранной папки (OpenDocumentTree / DocumentFile)")
            appendLine("Изображений: ${imageUris.size}; прочитано: $readSucceeded; ошибок чтения: $readFailed")
            appendLine("Альтеров: ${alters.size}; обновлено: $alterUpdated; ошибок сохранения: $saveFailed")
            if (fatalError != null) appendLine(fatalError)
            if (canceled) appendLine("Тест отменён пользователем.")
            if (errorSamples.isNotEmpty()) {
              appendLine("Первые ошибки:")
              errorSamples.forEach { appendLine("• " + it) }
            }
            appendLine("Общее время: " + elapsed.inWholeMilliseconds + " мс")
            appendLine("Память до: " + memoryBefore)
            appendLine("Память после: " + memoryAfter)
            append(component.platformUtilities.debugAvatarStorageReport())
          }
          running = false
          avatarJob = null
        }
      }
    }
  }

  fun restoreBackup() {
    confirmRestore = false
    if (running) return
    running = true
    scope.launch {
      try {
        withContext(Dispatchers.IO) {
          val json = component.platformUtilities.readLocalData("avatars_backup/alters/avatar_urls.json")
            ?: error("Резервная копия не найдена")
          val urls = globalSerializer.decodeFromString<Map<Int, String>>(json)
          check(component.platformUtilities.debugRestoreAvatarFiles()) { "Не удалось восстановить файлы аватарок" }
          component.api.restoreLocalAvatarUrls(urls.mapValues { (_, value) -> value.takeIf { it.isNotBlank() } })
          component.platformUtilities.debugDeleteAvatarBackup()
        }
        report = "Прежние аватарки восстановлены. Резервная копия удалена."
      } catch (error: Throwable) {
        report = "Ошибка восстановления: " + (error.message ?: error::class.simpleName)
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
        titleTextState = TitleTextState("Тест аватарок"),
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
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Выбери папку целиком. Все вложенные каталоги будут просканированы рекурсивно; поддерживаются JPG, JPEG, PNG и WEBP.")
            Button(
              onClick = {
                component.platformUtilities.selectDebugAvatarFolder { uris, message ->
                  selectedImageUris = uris
                  folderMessage = message ?: "Найдено изображений: " + uris.size
                  if (uris.isNotEmpty()) confirmStart = true
                }
              },
              enabled = !running,
              modifier = Modifier.fillMaxWidth()
            ) { Text("Выбрать папку с изображениями") }
            Text(folderMessage, style = MaterialTheme.typography.bodySmall)
            if (selectedImageUris.isNotEmpty()) Text("Найдено картинок: " + selectedImageUris.size)
            Button(
              onClick = { confirmStart = true },
              enabled = !running && selectedImageUris.isNotEmpty() && alters.isNotEmpty(),
              modifier = Modifier.fillMaxWidth()
            ) { Text("Назначить изображения всем альтерам") }
            if (running) {
              Text("Обработка: " + progress + " / " + total, color = MaterialTheme.colorScheme.primary)
              Button(onClick = { avatarJob?.cancel() }, modifier = Modifier.fillMaxWidth()) { Text("Отмена") }
            }
            Button(
              onClick = { confirmRestore = true },
              enabled = !running && hasBackup,
              modifier = Modifier.fillMaxWidth()
            ) { Text("Восстановить прежние аватарки") }
            Text("Отчёт", style = MaterialTheme.typography.titleMedium)
            Text(report, style = MaterialTheme.typography.bodySmall)
          }
        }
      }
    }
  )

  if (confirmStart) {
    AlertDialog(
      onDismissRequest = { confirmStart = false },
      title = { Text("Заменить аватарки?") },
      text = {
        Text(
          "Будет выполнена отдельная попытка для каждого из " + selectedImageUris.size + " файлов. Файлы назначаются альтерам по порядку (по кругу). Перед первой заменой текущие файлы и URL будут сохранены в avatars_backup. Продолжить?"
        )
      },
      confirmButton = { TextButton(onClick = { startTest(selectedImageUris) }) { Text("Заменить") } },
      dismissButton = { TextButton(onClick = { confirmStart = false }) { Text("Отмена") } }
    )
  }

  if (confirmRestore) {
    AlertDialog(
      onDismissRequest = { confirmRestore = false },
      title = { Text("Восстановить прежние аватарки?") },
      text = { Text("Тестовые аватарки будут заменены исходными файлами и URL из резервной копии. Резервная копия после восстановления будет удалена.") },
      confirmButton = { TextButton(onClick = ::restoreBackup) { Text("Восстановить") } },
      dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Отмена") } }
    )
  }
}
