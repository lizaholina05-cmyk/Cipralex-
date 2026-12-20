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
import app.octocon.app.utils.DebugImageSourceCache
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
  var selectedImageUris by remember { mutableStateOf(DebugImageSourceCache.uris) }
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
    total = alters.size
    avatarJob = scope.launch {
      var succeeded = 0
      var failed = 0
      var canceled = false
      var elapsed = kotlin.time.Duration.ZERO
      var memoryBefore = ""
      var memoryAfter = ""
      val errorSamples = mutableListOf<String>()
      val startedAt = TimeSource.Monotonic.markNow()
      try {
        withContext(Dispatchers.IO) {
          memoryBefore = component.platformUtilities.debugAvatarMemoryReport()
          if (!component.platformUtilities.debugAvatarBackupExists()) {
            val originalUrls = alters.associate { it.id to (it.avatarUrl ?: "") }
            check(component.platformUtilities.debugCreateAvatarBackup(globalSerializer.encodeToString(originalUrls))) {
              "Не удалось создать резервную копию avatars_backup"
            }
          }
          elapsed = measureTime {
            alters.forEachIndexed { index, alter ->
              currentCoroutineContext().ensureActive()
              try {
                val uri = imageUris[index % imageUris.size]
                val fileName = uri.substringAfterLast('/').substringBefore('?').ifBlank { "изображение #${index + 1}" }
                val squareBytes = component.platformUtilities.prepareDebugAvatarSquareFromUri(uri)
                check(component.api.setLocalAvatarForDebug(alter.id, squareBytes)) {
                  "Не удалось сохранить аватар альтера " + alter.id + " (файл: " + fileName + ")"
                }
                succeeded++
              } catch (cancel: CancellationException) {
                throw cancel
              } catch (error: Throwable) {
                failed++
                val uri = imageUris[index % imageUris.size]
                val fileName = uri.substringAfterLast('/').substringBefore('?').ifBlank { "изображение #${index % imageUris.size + 1}" }
                val reason = when (error) {
                  is OutOfMemoryError -> "OOM: " + fileName + " — " + (error.message ?: "недостаточно памяти")
                  is SecurityException -> "Нет доступа: " + fileName + " — " + (error.message ?: "SecurityException")
                  is java.io.FileNotFoundException -> "Файл не найден: " + fileName + " — " + (error.message ?: "FileNotFoundException")
                  else -> fileName + " — " + (error.message ?: error::class.simpleName ?: "неизвестная ошибка")
                }
                if (errorSamples.size < 8) errorSamples.add(reason)
                runCatching { appendError("Альтер " + alter.id + ", " + reason, error) }
              } finally {
                withContext(Dispatchers.Main) { progress = index + 1 }
              }
            }
          }
          memoryAfter = component.platformUtilities.debugAvatarMemoryReport()
        }
      } catch (cancel: CancellationException) {
        canceled = true
      } catch (error: Throwable) {
        failed++
        runCatching { appendError("Тест прерван: " + (error.message ?: error::class.simpleName)) }
        memoryAfter = component.platformUtilities.debugAvatarMemoryReport()
      } finally {
        withContext(NonCancellable + Dispatchers.Main) {
          if (elapsed == kotlin.time.Duration.ZERO) elapsed = startedAt.elapsedNow()
          if (memoryAfter.isBlank()) memoryAfter = component.platformUtilities.debugAvatarMemoryReport()
          report = buildString {
            appendLine("Тест: назначение изображений из папки")
            appendLine("Альтеров: " + alters.size + "; найдено изображений: " + imageUris.size)
            appendLine("Успешно: " + succeeded + "; с ошибкой: " + failed)
            if (errorSamples.isNotEmpty()) {
              appendLine("Первые ошибки:")
              errorSamples.forEach { appendLine("• " + it) }
            }
            appendLine("Общее время: " + elapsed.inWholeMilliseconds + " мс")
            append("Среднее на аватарку: ")
            if (succeeded + failed > 0) {
              append(elapsed.inWholeNanoseconds / (succeeded + failed).toDouble() / 1_000_000.0)
              appendLine(" мс")
            } else appendLine("—")
            appendLine("Память до: " + memoryBefore)
            appendLine("Память после: " + memoryAfter)
            append(component.platformUtilities.debugAvatarStorageReport())
            if (canceled) appendLine("\nТест отменён пользователем.")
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
          val json = component.platformUtilities.readLocalData("avatars_backup/avatar_urls.json")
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
            Text("Выбери папку с изображениями. Будут просканированы все вложенные папки; поддерживаются JPG, JPEG, PNG и WEBP. Изображения назначаются альтерам по кругу.")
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
            ) { Text("Выбрать папку") }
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
          "Будут заменены аватарки всех " + alters.size + " альтеров. Найдено изображений: " +
            selectedImageUris.size + ". Если картинок меньше, они будут повторяться по кругу. " +
            "Перед первой заменой текущие файлы и URL будут сохранены в avatars_backup. Продолжить?"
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
