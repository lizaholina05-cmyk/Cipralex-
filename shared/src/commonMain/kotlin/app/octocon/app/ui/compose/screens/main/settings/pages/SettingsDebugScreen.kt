package app.octocon.app.ui.compose.screens.main.settings.pages

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.octocon.app.ui.compose.LocalChildPanelsMode
import app.octocon.app.ui.compose.components.SettingsNavigationItem
import app.octocon.app.ui.compose.components.SettingsSection
import app.octocon.app.ui.compose.components.shared.BackNavigationButton
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.model.main.settings.SettingsDebugComponent
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsDebugScreen(component: SettingsDebugComponent) {
  val settingsData by component.settings.collectAsState()
  val clipboard = LocalClipboardManager.current
  var crashLogOpen by androidx.compose.runtime.remember { mutableStateOf(false) }
  var crashLog by androidx.compose.runtime.remember { mutableStateOf("") }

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
      LazyColumn(modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp)) {
        SettingsSection(
          null,
          settingsData,
          {
            SettingsNavigationItem(
              cardGroupPosition = it,
              text = "Лог ошибок",
              spotlightDescription = "Просмотр и очистка локального журнала ошибок",
              onClick = {
                val raw = component.platformUtilities.readCrashLog().orEmpty()
                crashLog = if (raw.isBlank()) "Ошибок нет" else raw.takeLast(50 * 1024)
                crashLogOpen = true
              }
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

  if (crashLogOpen) {
    AlertDialog(
      onDismissRequest = { crashLogOpen = false },
      title = { Text("Лог ошибок") },
      text = {
        SelectionContainer {
          LazyColumn(Modifier.padding(8.dp)) {
            item { Text(crashLog) }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { clipboard.setText(AnnotatedString(crashLog)) }) { Text("Скопировать") }
      },
      dismissButton = {
        androidx.compose.foundation.layout.Row {
          TextButton(onClick = {
            component.platformUtilities.clearCrashLog()
            crashLog = "Ошибок нет"
          }) { Text("Очистить лог") }
          TextButton(onClick = { crashLogOpen = false }) { Text("Закрыть") }
        }
      }
    )
  }
}
