package app.octocon.app.ui.compose.screens.main.settings.pages

import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.setValue
import app.octocon.app.api.APIState
import app.octocon.app.ui.model.main.settings.SettingsBackupComponent
import app.octocon.app.utils.PlatformUtilities
import app.octocon.app.utils.buildPluralKitExport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.octocon.app.ui.compose.LocalChildPanelsMode
import app.octocon.app.ui.compose.components.SettingsButtonItem
import app.octocon.app.ui.compose.components.SettingsSection
import app.octocon.app.ui.compose.components.SettingsToggleItem
import app.octocon.app.ui.compose.components.shared.BackNavigationButton
import app.octocon.app.ui.compose.components.shared.CardGroupPosition
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.compose.screens.GLOBAL_PADDING
import app.octocon.app.ui.model.interfaces.ApiInterface
import app.octocon.app.ui.model.interfaces.SettingsInterface
import app.octocon.app.ui.model.main.settings.SettingsSecurityComponent
import app.octocon.app.utils.compose
import app.octocon.app.utils.derive
import app.octocon.app.utils.state
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.cancel
import octoconapp.shared.generated.resources.confirm
import octoconapp.shared.generated.resources.create_pin_body
import octoconapp.shared.generated.resources.create_pin_title
import octoconapp.shared.generated.resources.lock_app_with_pin
import octoconapp.shared.generated.resources.ok
import octoconapp.shared.generated.resources.pin
import octoconapp.shared.generated.resources.quick_exit
import octoconapp.shared.generated.resources.quick_exit_body
import octoconapp.shared.generated.resources.security
import octoconapp.shared.generated.resources.stealth_mode
import octoconapp.shared.generated.resources.stealth_mode_body
import octoconapp.shared.generated.resources.tooltip_lock_app_with_pin_desc
import octoconapp.shared.generated.resources.tooltip_quick_exit_desc
import octoconapp.shared.generated.resources.tooltip_stealth_mode_desc

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsSecurityScreen(
  component: SettingsSecurityComponent
) {
  val settings: SettingsInterface = component.settings
  val api: ApiInterface = component.api

  val settingsData by component.settings.collectAsState()

  OctoScaffold(
    topBar = { topAppBarState, scrollBehavior, _ ->
      OctoTopBar(
        navigation = {
          val childPanelsMode = LocalChildPanelsMode.current

          if(childPanelsMode == ChildPanelsMode.SINGLE) {
            BackNavigationButton(component::navigateBack)
          }
        },
        titleTextState = TitleTextState(Res.string.security.compose),
        topAppBarState = topAppBarState,
        scrollBehavior = scrollBehavior
      )
    },
    content = { _, _ ->
      LazyColumn(
        modifier = Modifier.fillMaxHeight().padding(horizontal = GLOBAL_PADDING)
      ) {
        SettingsSection(
          null,
          settingsData,
          { SettingsPINEnabled(it, settings, api) },
          { SettingsStealthMode(it, settings) },
          { SettingsQuickExit(it, settings) }
        )
        item {
          Spacer(modifier = Modifier.height(GLOBAL_PADDING))
        }
      }
    }
  )
}


@Composable
private fun SettingsPINEnabled(cardGroupPosition: CardGroupPosition, settings: SettingsInterface, api: ApiInterface) {
  val settingsData by settings.collectAsState()
  val pinEnabled by derive { settingsData.tokenIsProtected }

  var createDialogOpen by state(false)

  SettingsToggleItem(
    text = Res.string.lock_app_with_pin.compose,
    value = pinEnabled,
    spotlightDescription = Res.string.tooltip_lock_app_with_pin_desc.compose,
    cardGroupPosition = cardGroupPosition,
    updateValue = {
      if (it) {
        createDialogOpen = true
      } else {
        // Grab the unencrypted token from the API view model to inject it back into the Settings object
        settings.disablePINLock(api.token.value)
      }
    }
  )

  if (createDialogOpen) {
    CreatePINDialog(
      onDismissRequest = { createDialogOpen = false },
      onConfirm = { settings.enablePINLock(it) }
    )
  }
}

@Composable
private fun SettingsStealthMode(cardGroupPosition: CardGroupPosition, settings: SettingsInterface) {
  val settingsData by settings.collectAsState()
  val stealthModeEnabled by derive { settingsData.stealthModeEnabled }

  var notificationOpen by state(false)

  SettingsToggleItem(
    text = Res.string.stealth_mode.compose,
    value = stealthModeEnabled,
    spotlightDescription = Res.string.tooltip_stealth_mode_desc.compose,
    cardGroupPosition = cardGroupPosition,
    updateValue = {
      settings.setStealthModeEnabled(it)
      if (it) {
        notificationOpen = true
      }
    }
  )

  if (notificationOpen) {
    AlertDialog(
      icon = {
        Icon(
          Icons.Rounded.Security,
          contentDescription = null
        )
      },
      title = {
        Text(text = Res.string.stealth_mode.compose)
      },
      text = {
        LazyColumn {
          item {
            Text(Res.string.stealth_mode_body.compose)
          }
        }
      },
      onDismissRequest = { notificationOpen = false },
      confirmButton = {
        TextButton(
          onClick = {
            notificationOpen = false
          }
        ) {
          Text(Res.string.ok.compose)
        }
      }
    )
  }
}

@Composable
private fun SettingsQuickExit(cardGroupPosition: CardGroupPosition, settings: SettingsInterface) {
  val settingsData by settings.collectAsState()
  val quickExitEnabled by derive { settingsData.quickExitEnabled }

  var notificationOpen by state(false)

  SettingsToggleItem(
    text = Res.string.quick_exit.compose,
    value = quickExitEnabled,
    spotlightDescription = Res.string.tooltip_quick_exit_desc.compose,
    cardGroupPosition = cardGroupPosition,
    updateValue = {
      settings.setQuickExitEnabled(it)
      if (it) {
        notificationOpen = true
      }
    }
  )

  if (notificationOpen) {
    AlertDialog(
      icon = {
        Icon(
          Icons.Rounded.Security,
          contentDescription = null
        )
      },
      title = {
        Text(text = Res.string.quick_exit.compose)
      },
      text = {
        LazyColumn {
          item {
            Text(Res.string.quick_exit_body.compose)
          }
        }
      },
      onDismissRequest = { notificationOpen = false },
      confirmButton = {
        TextButton(
          onClick = {
            notificationOpen = false
          }
        ) {
          Text("Ok")
        }
      }
    )
  }
}

@Composable
private fun CreatePINDialog(
  onDismissRequest: () -> Unit,
  onConfirm: (String) -> Unit
) {
  // TODO: Hoist logic to the Decompose component?
  val focusRequester = remember { FocusRequester() }
  var pin by state("")

  val isPinValid = pin.length in 4..8 && pin.toIntOrNull() != null

  AlertDialog(
    icon = {
      Icon(
        Icons.Rounded.Security,
        contentDescription = null
      )
    },
    title = {
      Text(text = Res.string.create_pin_title.compose)
    },
    text = {
      LazyColumn(
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          Text(Res.string.create_pin_body.compose)
        }
        item {
          TextField(
            value = pin,
            onValueChange = {
              pin = when {
                it.isBlank() -> ""
                it.toIntOrNull() == null -> return@TextField
                it.length > 8 -> return@TextField
                else -> it
              }
            },
            label = { Text(Res.string.pin.compose) },
            keyboardActions = KeyboardActions(
              onDone = {
                if (isPinValid) {
                  onConfirm(pin)
                  onDismissRequest()
                }
              }
            ),
            keyboardOptions = KeyboardOptions(
              keyboardType = KeyboardType.NumberPassword,
              imeAction = ImeAction.Done
            ),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester)
          )

          LaunchedEffect(true) {
            focusRequester.requestFocus()
          }
        }
      }
    },
    onDismissRequest = onDismissRequest,
    confirmButton = {
      TextButton(
        onClick = {
          onConfirm(pin)
          onDismissRequest()
        },
        enabled = isPinValid
      ) {
        Text(Res.string.confirm.compose)
      }
    },
    dismissButton = {
      TextButton(
        onClick = {
          onDismissRequest()
        }
      ) {
        Text(Res.string.cancel.compose)
      }
    }
  )
}

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun SettingsBackupScreen(component: SettingsBackupComponent) {
  val platform: PlatformUtilities = component.platformUtilities
  val api: ApiInterface = component.api
  val altersState by api.alters.collectAsState()
  val alters = (altersState as? APIState.Success)?.data.orEmpty()
  var backupInfo by remember { mutableStateOf<String?>(null) }
  var message by remember { mutableStateOf<String?>(null) }
  var confirmRestore by remember { mutableStateOf(false) }
  var confirmReplace by remember { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }
  var confirmExport by remember { mutableStateOf(false) }
  var confirmFileRestore by remember { mutableStateOf(false) }
  var busy by remember { mutableStateOf(true) }
  LaunchedEffect(platform) {
    backupInfo = withContext(Dispatchers.IO) { platform.localBackupInfo() }
    busy = false
  }
  val scope = rememberCoroutineScope()
  var exportJson by remember { mutableStateOf<String?>(null) }
  var exportWarning by remember { mutableStateOf("") }
  var mathAnswer by remember { mutableStateOf("") }
  var mathA by remember { mutableStateOf(17) }
  var mathB by remember { mutableStateOf(26) }
  var mathMultiply by remember { mutableStateOf(false) }
  val prompt = if (mathMultiply) "$mathA × $mathB" else "$mathA + $mathB"
  val expected = if (mathMultiply) mathA * mathB else mathA + mathB

  OctoScaffold(
    topBar = { topAppBarState, scrollBehavior, _ ->
      OctoTopBar(
        navigation = {
          if (LocalChildPanelsMode.current == ChildPanelsMode.SINGLE) BackNavigationButton(component::navigateBack)
        },
        titleTextState = TitleTextState("Резервное копирование"),
        topAppBarState = topAppBarState,
        scrollBehavior = scrollBehavior
      )
    },
    content = { _, _ ->
      LazyColumn(modifier = Modifier.fillMaxHeight().padding(horizontal = GLOBAL_PADDING)) {
        item {
          Spacer(Modifier.height(GLOBAL_PADDING))
          Text(backupInfo ?: "Внутренней копии пока нет", modifier = Modifier.padding(bottom = 8.dp))
          Text(
            "ZIP-файл не зашифрован и содержит личные записи, чаты и вложения. Храни его в безопасном месте. Внутренняя копия находится в данных приложения и пропадает при удалении приложения.",
            modifier = Modifier.padding(bottom = 12.dp)
          )
          if (busy) CircularProgressIndicator()
        }
        SettingsSection(
          null,
          component.settings.data.value,
          {
            SettingsButtonItem(
              text = "Создать резервную копию",
              buttonText = "Создать",
              spotlightDescription = "Сохранить локальные данные, чаты и вложения",
              enabled = !busy,
              cardGroupPosition = it,
              onClick = {
                if (backupInfo != null) confirmReplace = true
                else scope.launch {
                  busy = true
                  val ok = withContext(Dispatchers.IO) { platform.createLocalBackup() }
                  backupInfo = withContext(Dispatchers.IO) { platform.localBackupInfo() }
                  busy = false
                  message = if (ok) "Резервная копия создана." else "Не удалось создать резервную копию."
                }
              }
            )
          },
          {
            SettingsButtonItem(
              text = "Восстановить из копии",
              buttonText = "Восстановить",
              spotlightDescription = "Заменить текущие локальные данные данными из копии",
              enabled = backupInfo != null && !busy,
              cardGroupPosition = it,
              onClick = { confirmRestore = true }
            )
          },
          {
            SettingsButtonItem(
              text = "Сохранить копию в файл",
              buttonText = "Сохранить",
              spotlightDescription = "Создать ZIP-файл резервной копии",
              enabled = !busy,
              cardGroupPosition = it,
              onClick = {
                busy = true
                platform.exportLocalBackupToFile { result ->
                  busy = false
                  if (result != null) message = if (result.isEmpty()) "Копия сохранена в выбранный файл." else result
                }
              }
            )
          },
          {
            SettingsButtonItem(
              text = "Восстановить из файла",
              buttonText = "Выбрать файл",
              spotlightDescription = "Проверить ZIP-архив и восстановить из него данные",
              enabled = !busy,
              cardGroupPosition = it,
              onClick = {
                busy = true
                platform.selectLocalBackupFile { result ->
                  busy = false
                  if (result == null) {
                    // Пользователь отменил выбор файла.
                  } else if (result.isEmpty()) {
                    confirmFileRestore = true
                  } else {
                    message = result
                  }
                }
              }
            )
          },
          {
            SettingsButtonItem(
              text = "Удалить копию",
              buttonText = "Удалить",
              spotlightDescription = "Удалить только сохранённую резервную копию",
              enabled = backupInfo != null && !busy,
              cardGroupPosition = it,
              onClick = {
                mathA = (10..29).random()
                mathB = (10..29).random()
                mathMultiply = kotlin.random.Random.nextBoolean()
                mathAnswer = ""
                confirmDelete = true
              }
            )
          },
          {
            SettingsButtonItem(
              text = "Экспорт для PluralKit",
              buttonText = "Экспорт",
              spotlightDescription = "Создать JSON-файл участников для импорта в PluralKit",
              enabled = !busy,
              cardGroupPosition = it,
              onClick = {
                val longNames = alters.filter {
                  (it.name?.length ?: 0) > 100 ||
                    (it.pronouns?.length ?: 0) > 100 ||
                    (it.description?.length ?: 0) > 1000
                }
                val json = buildPluralKitExport(
                  alters
                )
                exportJson = json
                exportWarning = if (longNames.isEmpty()) "Длины всех полей соответствуют лимитам PluralKit." else
                  "Внимание: некоторые поля будут обрезаны. Альтеры: " +
                    longNames.joinToString { it.name ?: "Альтер #${it.id}" } + "."
                confirmExport = true
              }
            )
          }
        )
        item { Spacer(Modifier.height(GLOBAL_PADDING)) }
      }
    }
  )

  if (confirmReplace) AlertDialog(
    onDismissRequest = { confirmReplace = false },
    title = { Text("Заменить резервную копию?") },
    text = { Text("Существующая копия будет заменена новой только после успешного создания.") },
    confirmButton = { TextButton(onClick = {
      confirmReplace = false
      scope.launch {
        busy = true
        val ok = withContext(Dispatchers.IO) { platform.createLocalBackup() }
        backupInfo = withContext(Dispatchers.IO) { platform.localBackupInfo() }
        busy = false
        message = if (ok) "Резервная копия обновлена." else "Не удалось создать новую копию. Старая копия сохранена."
      }
    }) { Text("Заменить") } },
    dismissButton = { TextButton(onClick = { confirmReplace = false }) { Text("Отмена") } }
  )
  if (confirmRestore) AlertDialog(
    onDismissRequest = { confirmRestore = false },
    title = { Text("Восстановить данные?") },
    text = { Text("Текущие чаты, сообщения, профили альтеров, система, теги и журналы будут заменены данными из резервной копии.") },
    confirmButton = { TextButton(onClick = {
      confirmRestore = false
      scope.launch {
        busy = true
        val ok = withContext(Dispatchers.IO) { platform.restoreLocalBackup() }
        if (ok) {
          api.logOut()
          api.loadClient("", component.settings)
        }
        busy = false
        message = if (ok) "Данные восстановлены." else "Не удалось восстановить копию. Текущие данные сохранены."
      }
    }) { Text("Восстановить") } },
    dismissButton = { TextButton(onClick = { confirmRestore = false }) { Text("Отмена") } }
  )
  if (confirmFileRestore) AlertDialog(
    onDismissRequest = {
      if (!busy) {
        confirmFileRestore = false
        busy = true
        scope.launch {
          withContext(Dispatchers.IO) { platform.discardSelectedLocalBackup() }
          busy = false
        }
      }
    },
    title = { Text("Восстановить из ZIP-файла?") },
    text = { Text("Текущие локальные данные будут заменены содержимым выбранного архива. Продолжить?") },
    confirmButton = {
      TextButton(onClick = {
        confirmFileRestore = false
        busy = true
        platform.restoreSelectedLocalBackup { result ->
          scope.launch {
            withContext(Dispatchers.IO) { platform.discardSelectedLocalBackup() }
            busy = false
            if (result != null && result.isEmpty()) {
              api.logOut()
              api.loadClient("", component.settings)
              message = "Данные восстановлены из файла."
            } else {
              message = result ?: "Не удалось восстановить данные из файла."
            }
          }
        }
      }, enabled = !busy) { Text("Восстановить") }
    },
    dismissButton = {
      TextButton(onClick = {
        confirmFileRestore = false
        busy = true
        scope.launch {
          withContext(Dispatchers.IO) { platform.discardSelectedLocalBackup() }
          busy = false
        }
      }, enabled = !busy) { Text("Отмена") }
    }
  )
  if (confirmExport) AlertDialog(
    onDismissRequest = { confirmExport = false; exportJson = null },
    title = { Text("Экспорт для PluralKit") },
    text = { Text(exportWarning + "\n\nБудут экспортированы только ID, имя, местоимения, описание и цвет. Локальные аватарки не включаются.") },
    confirmButton = { TextButton(onClick = {
      val json = exportJson
      confirmExport = false
      exportJson = null
      val shared = json?.let { platform.shareJsonFile("pluralkit-members.json", it) } == true
      message = if (shared) "JSON сохранён в Загрузки и открыт системный экран «Поделиться»." else "Не удалось экспортировать JSON."
    }) { Text("Продолжить") } },
    dismissButton = { TextButton(onClick = { confirmExport = false; exportJson = null }) { Text("Отмена") } }
  )
  if (confirmDelete) AlertDialog(
    onDismissRequest = { confirmDelete = false },
    title = { Text("Подтверди удаление копии") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Реши пример: $prompt")
        OutlinedTextField(value = mathAnswer, onValueChange = { mathAnswer = it.filter(Char::isDigit).take(4) }, label = { Text("Ответ") })
      }
    },
    confirmButton = { TextButton(onClick = {
      if (mathAnswer.toIntOrNull() == expected) {
        confirmDelete = false
        scope.launch {
          busy = true
          withContext(Dispatchers.IO) { platform.deleteLocalBackup() }
          backupInfo = withContext(Dispatchers.IO) { platform.localBackupInfo() }
          busy = false
          message = "Резервная копия удалена."
        }
      } else {
        mathA = (10..29).random()
        mathB = (10..29).random()
        mathMultiply = kotlin.random.Random.nextBoolean()
        mathAnswer = ""
      }
    }) { Text("Удалить") } },
    dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Отмена") } }
  )
  message?.let { text ->
    AlertDialog(onDismissRequest = { message = null }, title = { Text("Резервное копирование") },
      text = { Text(text) }, confirmButton = { TextButton(onClick = { message = null }) { Text("ОК") } })
  }
}
