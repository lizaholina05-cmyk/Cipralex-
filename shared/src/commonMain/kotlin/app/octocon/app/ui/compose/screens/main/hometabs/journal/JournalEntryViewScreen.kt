@file:JvmName("JournalEntryViewScreenKt")

package app.octocon.app.ui.compose.screens.main.hometabs.journal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DinnerDining
import androidx.compose.material.icons.outlined.DinnerDining
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Slider
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.PopupProperties
import app.octocon.app.api.model.MyAlter
import app.octocon.app.ui.compose.LocalChildPanelsMode
import app.octocon.app.ui.compose.components.DeleteJournalEntryDialog
import app.octocon.app.ui.compose.components.EditJournalTitleDialog
import app.octocon.app.ui.compose.components.GlobalJournalCardAddAlterButton
import app.octocon.app.ui.compose.components.GlobalJournalCardPlaceholderImage
import app.octocon.app.ui.compose.components.UnencryptedWarningDialog
import app.octocon.app.ui.compose.components.shared.AttachAlterDialog
import app.octocon.app.ui.compose.components.shared.BackNavigationButton
import app.octocon.app.ui.compose.components.shared.BottomSheetListItem
import app.octocon.app.ui.compose.components.shared.IndeterminateProgressSpinner
import app.octocon.app.ui.compose.components.shared.OctoBottomSheet
import app.octocon.app.ui.compose.components.shared.OctoLargeTopBar
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.compose.components.shared.UpdateColorDialog
import app.octocon.app.ui.compose.theme.ThemeFromColor
import app.octocon.app.ui.compose.utils.JournalEntryMarkdownTextField
import app.octocon.app.ui.compose.utils.SpotlightTooltip
import app.octocon.app.ui.model.main.SaveState
import app.octocon.app.ui.model.main.hometabs.journal.JournalEntryViewComponent
import app.octocon.app.utils.compose
import app.octocon.app.utils.derive
import app.octocon.app.utils.effectsSpec
import app.octocon.app.utils.localeFormatNumber
import app.octocon.app.utils.loadLocalAvatarImage
import app.octocon.app.utils.savedState
import app.octocon.app.utils.state
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import com.mikepenz.markdown.m3.markdownColor
import io.kamel.core.utils.cacheControl
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.toInstant
import kotlinx.datetime.atStartOfDayIn
import kotlin.math.roundToInt
import kotlin.time.Clock
import kotlin.time.Instant
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.confirm
import octoconapp.shared.generated.resources.cancel
import octoconapp.shared.generated.resources.delete_journal_entry
import octoconapp.shared.generated.resources.name_avatar
import octoconapp.shared.generated.resources.meal_toggle_content_description
import octoconapp.shared.generated.resources.overall_state
import octoconapp.shared.generated.resources.mood_not_set
import octoconapp.shared.generated.resources.mood_very_bad
import octoconapp.shared.generated.resources.mood_bad
import octoconapp.shared.generated.resources.mood_normal
import octoconapp.shared.generated.resources.mood_good
import octoconapp.shared.generated.resources.mood_excellent
import octoconapp.shared.generated.resources.reminder_toggle_content_description
import octoconapp.shared.generated.resources.reminder_notifications_disabled_title
import octoconapp.shared.generated.resources.reminder_notifications_disabled_body
import octoconapp.shared.generated.resources.reminder_notifications_disabled_action
import octoconapp.shared.generated.resources.reminder_date_title
import octoconapp.shared.generated.resources.reminder_time_title
import octoconapp.shared.generated.resources.reminder_past_time
import octoconapp.shared.generated.resources.reminder_set_success
import octoconapp.shared.generated.resources.reminder_set_failure
import octoconapp.shared.generated.resources.reminder_exact_alarm_title
import octoconapp.shared.generated.resources.reminder_exact_alarm_body
import octoconapp.shared.generated.resources.reminder_exact_alarm_settings
import octoconapp.shared.generated.resources.reminder_use_approximate
import octoconapp.shared.generated.resources.reminder_approximate_warning
import octoconapp.shared.generated.resources.revert_changes
import octoconapp.shared.generated.resources.saving
import octoconapp.shared.generated.resources.tooltip_revert_changes_desc
import octoconapp.shared.generated.resources.unnamed_alter
import org.jetbrains.compose.resources.stringResource
import kotlin.jvm.JvmName

@OptIn(ExperimentalDecomposeApi::class)
@Composable
fun JournalEntryViewScreen(
  component: JournalEntryViewComponent
) {
  val api = component.api
  val settings by component.settings.collectAsState()
  val model = component.model

  /*if (!model.isLoaded.value) {
    IndeterminateProgressSpinner()
    return
  }*/

  val allAlters by api.alters.collectAsState()

  val title by model.title.collectAsState()
  val color by model.color.collectAsState()
  val contentState by model.contentState.collectAsState()
  val mealDate by model.mealDate.collectAsState()
  val mood by model.mood.collectAsState()
  val reminderAt by model.reminderAt.collectAsState()
  val notificationsEnabled = component.platformUtilities.areJournalReminderNotificationsEnabled()
  val reminderPastTimeMessage = Res.string.reminder_past_time.compose
  val reminderSetSuccessMessage = Res.string.reminder_set_success.compose
  val reminderSetFailureMessage = Res.string.reminder_set_failure.compose
  val reminderApproximateWarningMessage = Res.string.reminder_approximate_warning.compose
  val entryHasChanged by model.entryHasChanged.collectAsState()
  val showUnencryptedWarning by model.showUnencryptedWarning.collectAsState()

  val alters by model.alters.collectAsState()

  val validAlters by derive {
    alters.mapNotNull { alterId ->
      allAlters.ensureData.find { it.id == alterId }
    }
  }

  // val coroutineScope = rememberCoroutineScope()

  val imageScope = rememberCoroutineScope()
  val placeholderPainter = rememberVectorPainter(Icons.Rounded.Person)
  val addPainter = rememberVectorPainter(Icons.Rounded.Add)

  var deleteEntryDialogOpen by savedState(false)
  var colorDialogOpen by savedState(false)
  var editTitleDialogOpen by savedState(false)
  var attachAlterDialogOpen by savedState(false)
  var alterToEdit by savedState<MyAlter?>(null)

  var reminderDatePickerOpen by savedState(false)
  var reminderTimePickerOpen by savedState(false)
  var notificationPermissionDialogOpen by savedState(false)
  var exactAlarmDialogOpen by savedState(false)
  var selectedReminderDate by state<LocalDate?>(null)
  var pendingReminderAt by state<Long?>(null)

  // val contentTextState = rememberTextFieldState()
  var isEditing by state(false)
  val isLoaded by model.isLoaded.collectAsState()
  val saveState by model.saveState.collectAsState()

  val initialEntry by model.initialEntry.collectAsState()

  val saving = Res.string.saving.compose

  val focusRequester = remember { FocusRequester() }
  val interactionSource = remember { MutableInteractionSource() }

  LaunchedEffect(isLoaded) {
    if(isLoaded) {
      isEditing = contentState.ensureContent.isNullOrBlank()
    }
  }

  /*LaunchedEffect(isLoaded) {
    if (isLoaded) {
      isEditing = contentState.ensureContent.isNullOrBlank()
      contentTextState.edit {
        replace(0, length, contentState.ensureContent.orEmpty())
      }
    }
  }*/

  LaunchedEffect(isEditing) {
    if(isEditing) {
      delay(100)
      focusRequester.requestFocus()
    }
  }

  val titleTextState by derive {
    if(saveState == SaveState.Saving) {
      TitleTextState(title = saving, oneLine = false)
    } else {
      TitleTextState(title = title, onClick = {
        editTitleDialogOpen = true
      }, oneLine = false)
    }
  }

  ThemeFromColor(
    color,
    colorMode = settings.colorMode,
    dynamicColorType = settings.dynamicColorType,
    colorContrastLevel = settings.colorContrastLevel,
    amoledMode = settings.amoledMode,
    reduceMotion = settings.reduceMotion
  ) {
    val markdownColors = markdownColor()

    OctoScaffold(
      hasHoistedBottomBar = true,
      topBar = { topAppBarState, scrollBehavior, _ ->
        OctoLargeTopBar(
          navigation = {
            val childPanelsMode = LocalChildPanelsMode.current

            if(childPanelsMode == ChildPanelsMode.SINGLE) {
              BackNavigationButton { component.navigateBack(trySave = true) }
            }
          },
          actions = {
            TopBarActions(
              ready = isLoaded,
              revertChanges = model::revertChanges,
              launchChangeColor = { colorDialogOpen = true },
              launchDeleteEntry = { deleteEntryDialogOpen = true },
              reminderActive = reminderAt != null && notificationsEnabled,
              toggleReminder = {
                if (!component.platformUtilities.areJournalReminderNotificationsEnabled()) {
                  notificationPermissionDialogOpen = true
                } else if (reminderAt != null) {
                  component.setReminder(null) { }
                } else {
                  reminderDatePickerOpen = true
                }
              },
              mealMarked = mealDate != null,
              toggleMeal = {
                model.updateMealDate(
                  if (mealDate == null) Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
                  else null
                )
              }
            )
          },
          titleTextState = titleTextState,
          topAppBarState = topAppBarState,
          scrollBehavior = scrollBehavior,
          titleFontSizeScale = 0.88f
        )
      },
      floatingActionButton = {
        AnimatedVisibility(
          visible = isEditing || entryHasChanged,
          enter = fadeIn(effectsSpec()),
          exit = fadeOut(effectsSpec())
        ) {
          FloatingActionButton(
            onClick = {
              component.commit()
              isEditing = false
            },
          ) {
            Icon(
              imageVector = Icons.Rounded.Done,
              contentDescription = Res.string.confirm.compose
            )
          }
        }
      }
    ) {  padding, showSnackbar ->
      LaunchedEffect(showSnackbar) {
        component.updateShowSnackbar(showSnackbar)
      }
      Surface(
        modifier = Modifier.fillMaxSize().clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null
        ) {
          try {
            focusRequester.requestFocus()
          } catch (_: Exception) {
          }
        },
      ) {
        if (!isLoaded) {
          IndeterminateProgressSpinner()
          return@Surface
        }

        JournalEntryMarkdownTextField(
          isEditing = isEditing,
          updateIsEditing = { isEditing = it },
          contentState = contentState,
          // contentTextState = contentTextState,
          updateContent = model::updateContent,
          padding = padding,
          focusRequester = focusRequester,
          interactionSource = interactionSource,
          markdownColors = markdownColors
        ) {
          item {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
              ) {
                if (validAlters.isNotEmpty()) {
                  validAlters.forEach { alter ->
                    ThemeFromColor(
                      alter.color,
                      colorMode = settings.colorMode,
                      dynamicColorType = settings.dynamicColorType,
                      colorContrastLevel = settings.colorContrastLevel,
                      amoledMode = settings.amoledMode,
                      reduceMotion = settings.reduceMotion
                    ) {
                      val localAvatar by produceState<ImageBitmap?>(null, alter.avatarUrl) {
                        value = if (alter.avatarUrl?.startsWith("file://") == true) {
                          loadLocalAvatarImage(alter.avatarUrl)
                        } else {
                          null
                        }
                      }
                      val avatarModifier = Modifier.size(32.dp).clip(CircleShape).clickable {
                        alterToEdit = alter
                      }
                      val avatarDescription = stringResource(
                        Res.string.name_avatar,
                        alter.name ?: Res.string.unnamed_alter.compose
                      )
                      when {
                        alter.avatarUrl.isNullOrBlank() -> GlobalJournalCardPlaceholderImage(placeholderPainter, onClick = {
                          alterToEdit = alter
                        })
                        alter.avatarUrl.startsWith("file://") -> {
                          if (localAvatar != null) {
                            Image(
                              bitmap = localAvatar!!,
                              contentDescription = avatarDescription,
                              modifier = avatarModifier
                            )
                          } else {
                            GlobalJournalCardPlaceholderImage(placeholderPainter, onClick = {
                              alterToEdit = alter
                            })
                          }
                        }
                        else -> KamelImage(
                          {
                            asyncPainterResource(alter.avatarUrl) {
                              coroutineContext = imageScope.coroutineContext
                              requestBuilder {
                                cacheControl("max-age=31536000, immutable")
                              }
                            }
                          },
                          onFailure = {
                            GlobalJournalCardPlaceholderImage(placeholderPainter, onClick = {
                              alterToEdit = alter
                            })
                          },
                          contentDescription = avatarDescription,
                          modifier = avatarModifier,
                          animationSpec = effectsSpec()
                        )
                      }
                    }
                  }
                }
                GlobalJournalCardAddAlterButton(addPainter, launchAddAlter = {
                  attachAlterDialogOpen = true
                })
              }
              Spacer(modifier = Modifier.size(8.dp))
              Text(
                text = "${localeFormatNumber(contentState.ensureContent?.length ?: 0)} / ${localeFormatNumber(30_000)}",
                style = MaterialTheme.typography.labelSmall
              )
            }
          }
          item {
            JournalMoodSlider(
              mood = mood,
              updateMood = model::updateMood
            )
          }
        }

        if (notificationPermissionDialogOpen) {
          AlertDialog(
            onDismissRequest = { notificationPermissionDialogOpen = false },
            title = { Text(Res.string.reminder_notifications_disabled_title.compose) },
            text = { Text(Res.string.reminder_notifications_disabled_body.compose) },
            confirmButton = {
              TextButton(onClick = {
                notificationPermissionDialogOpen = false
                component.platformUtilities.openJournalReminderNotificationSettings()
              }) {
                Text(Res.string.reminder_notifications_disabled_action.compose)
              }
            },
            dismissButton = {
              TextButton(onClick = { notificationPermissionDialogOpen = false }) {
                Text(Res.string.cancel.compose)
              }
            }
          )
        }

        if (reminderDatePickerOpen) {
          val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
          val selectableDates = remember(today) {
            object : SelectableDates {
              override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = Instant.fromEpochMilliseconds(utcTimeMillis)
                  .toLocalDateTime(TimeZone.UTC).date
                return date >= today
              }

              override fun isSelectableYear(year: Int): Boolean = year >= today.year
            }
          }
          val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = today.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
            selectableDates = selectableDates
          )
          DatePickerDialog(
            onDismissRequest = { reminderDatePickerOpen = false },
            confirmButton = {
              TextButton(onClick = {
                val selectedMillis = datePickerState.selectedDateMillis
                if (selectedMillis != null) {
                  selectedReminderDate = Instant.fromEpochMilliseconds(selectedMillis)
                    .toLocalDateTime(TimeZone.UTC).date
                  reminderDatePickerOpen = false
                  reminderTimePickerOpen = true
                }
              }) {
                Text(Res.string.confirm.compose)
              }
            },
            dismissButton = {
              TextButton(onClick = { reminderDatePickerOpen = false }) {
                Text(Res.string.cancel.compose)
              }
            }
          ) {
            DatePicker(
              state = datePickerState,
              title = { Text(Res.string.reminder_date_title.compose) }
            )
          }
        }

        if (reminderTimePickerOpen) {
          val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
          val timePickerState = rememberTimePickerState(
            initialHour = now.hour,
            initialMinute = now.minute,
            is24Hour = true
          )
          AlertDialog(
            onDismissRequest = { reminderTimePickerOpen = false },
            title = { Text(Res.string.reminder_time_title.compose) },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
              TextButton(onClick = {
                val date = selectedReminderDate ?: now.date
                val selectedDateTime = LocalDateTime(
                  date,
                  LocalTime(timePickerState.hour, timePickerState.minute)
                )
                val currentDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
                if (selectedDateTime <= currentDateTime) {
                  showSnackbar(reminderPastTimeMessage)
                } else {
                  val triggerAt = selectedDateTime
                    .toInstant(TimeZone.currentSystemDefault())
                    .toEpochMilliseconds()
                  pendingReminderAt = triggerAt
                  reminderTimePickerOpen = false
                  if (component.platformUtilities.canScheduleExactJournalReminders()) {
                    component.setReminder(triggerAt, exact = true) { success ->
                      showSnackbar(
                        if (success) reminderSetSuccessMessage
                        else reminderSetFailureMessage
                      )
                    }
                  } else {
                    exactAlarmDialogOpen = true
                  }
                }
              }) {
                Text(Res.string.confirm.compose)
              }
            },
            dismissButton = {
              TextButton(onClick = { reminderTimePickerOpen = false }) {
                Text(Res.string.cancel.compose)
              }
            }
          )
        }

        if (exactAlarmDialogOpen) {
          AlertDialog(
            onDismissRequest = { exactAlarmDialogOpen = false; pendingReminderAt = null },
            title = { Text(Res.string.reminder_exact_alarm_title.compose) },
            text = { Text(Res.string.reminder_exact_alarm_body.compose) },
            confirmButton = {
              TextButton(onClick = {
                exactAlarmDialogOpen = false
                component.platformUtilities.openExactJournalReminderSettings()
              }) {
                Text(Res.string.reminder_exact_alarm_settings.compose)
              }
            },
            dismissButton = {
              TextButton(onClick = {
                val triggerAt = pendingReminderAt
                exactAlarmDialogOpen = false
                pendingReminderAt = null
                if (triggerAt != null) {
                  component.setReminder(triggerAt, exact = false) { success ->
                    showSnackbar(
                      if (success) reminderApproximateWarningMessage
                      else reminderSetFailureMessage
                    )
                  }
                }
              }) {
                Text(Res.string.reminder_use_approximate.compose)
              }
            }
          )
        }

        if (showUnencryptedWarning) {
          UnencryptedWarningDialog(onDismissRequest = model::dismissUnencryptedWarning)
        }

        if (deleteEntryDialogOpen) {
          initialEntry?.let { entry ->
            DeleteJournalEntryDialog(
              journalEntry = entry,
              onDismissRequest = { deleteEntryDialogOpen = false },
              launchDeleteJournalEntry = {
                api.deleteGlobalJournalEntry(it.id)
                component.navigateBack(false)
              }
            )
          }
        }

        if (editTitleDialogOpen) {
          EditJournalTitleDialog(
            initialTitle = title,
            launchEditJournalTitle = { newTitle ->
              val result = model.updateTitle(newTitle)
              if (result.isSuccess) component.commit()
              result
            },
            onDismissRequest = { editTitleDialogOpen = false }
          )
        }

        if (attachAlterDialogOpen) {
          AttachAlterDialog(
            existingAlters = validAlters.map { it.id },
            alters = allAlters.ensureData,
            onDismissRequest = { attachAlterDialogOpen = false },
            placeholderPainter = placeholderPainter,
            launchAttachAlter = component::attachAlter,
            attachText = "Attach alter",
            noAltersText = "You have no alters that can be attached to this journal entry.",
            settings = settings
          )
        }

        alterToEdit?.let {
          DetachAlterContextSheet(
            onDismissRequest = { alterToEdit = null },
            alter = it,
            launchDetachAlter = component::detachAlter
          )
        }

        if (colorDialogOpen) {
          UpdateColorDialog(
            initialColor = color,
            updateColor = { newColor ->
              model.updateColor(newColor)
              component.commit()
            },
            onDismissRequest = { colorDialogOpen = false },
            settings = settings
          )
        }
      }
    }
  }
}

@Composable
private fun JournalMoodSlider(
  mood: Int?,
  updateMood: (Int?) -> Unit
) {
  val haptics = LocalHapticFeedback.current
  val labels = listOf(
    Res.string.mood_very_bad.compose,
    Res.string.mood_bad.compose,
    Res.string.mood_normal.compose,
    Res.string.mood_good.compose,
    Res.string.mood_excellent.compose
  )

  Column(
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp, start = 8.dp, end = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Text(
      text = Res.string.overall_state.compose,
      style = MaterialTheme.typography.titleSmall,
      textAlign = TextAlign.Center
    )
    Slider(
      value = (mood ?: 2).toFloat(),
      onValueChange = { rawValue ->
        val nextValue = rawValue.roundToInt().coerceIn(0, 4)
        if (nextValue != mood) {
          updateMood(nextValue)
          haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
      },
      steps = 3,
      valueRange = 0f..4f,
      modifier = Modifier.fillMaxWidth()
    )
    Text(
      text = mood?.let { labels[it] } ?: Res.string.mood_not_set.compose,
      style = MaterialTheme.typography.bodySmall,
      textAlign = TextAlign.Center
    )
  }
}

@Composable
private fun DetachAlterContextSheet(
  onDismissRequest: () -> Unit,
  alter: MyAlter,
  launchDetachAlter: (Int) -> Unit
) {
  OctoBottomSheet(
    onDismissRequest = onDismissRequest
  ) {
    BottomSheetListItem(
      icon = rememberVectorPainter(Icons.Rounded.Delete),
      title = "Detach alter"
    ) {
      launchDetachAlter(alter.id)
      onDismissRequest()
    }
  }
}

@Composable
private fun RowScope.TopBarActions(
  ready: Boolean,
  revertChanges: () -> Unit,
  launchChangeColor: () -> Unit,
  launchDeleteEntry: () -> Unit,
  reminderActive: Boolean,
  toggleReminder: () -> Unit,
  mealMarked: Boolean,
  toggleMeal: () -> Unit
) {
  var isExpanded by savedState(false)
  IconButton(onClick = launchChangeColor) {
    Icon(
      imageVector = Icons.Rounded.Brush,
      contentDescription = "Change color"
    )
  }
  IconButton(onClick = toggleReminder) {
    Icon(
      imageVector = if (reminderActive) Icons.Rounded.Notifications else Icons.Rounded.NotificationsNone,
      contentDescription = Res.string.reminder_toggle_content_description.compose,
      tint = if (reminderActive) MaterialTheme.colorScheme.primary
      else MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
  IconButton(onClick = toggleMeal) {
    Icon(
      imageVector = if (mealMarked) Icons.Rounded.DinnerDining else Icons.Outlined.DinnerDining,
      contentDescription = Res.string.meal_toggle_content_description.compose,
      tint = if (mealMarked) MaterialTheme.colorScheme.primary
      else MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
  Box {
    IconButton(onClick = { isExpanded = !isExpanded }) {
      Icon(
        imageVector = Icons.Rounded.MoreVert,
        contentDescription = null
      )
    }
    DropdownMenu(
      expanded = isExpanded,
      onDismissRequest = { isExpanded = false },
      properties = PopupProperties()
    ) {
      SpotlightTooltip(
        title = Res.string.revert_changes.compose,
        description = Res.string.tooltip_revert_changes_desc.compose
      ) {
        DropdownMenuItem(
          text = { Text(Res.string.revert_changes.compose) },
          onClick = {
            revertChanges()
            isExpanded = false
          },
          enabled = ready,
          leadingIcon = {
            Icon(
              Icons.AutoMirrored.Rounded.Undo,
              contentDescription = null
            )
          })
      }
      DropdownMenuItem(
        text = { Text(Res.string.delete_journal_entry.compose) },
        onClick = {
          launchDeleteEntry()
          isExpanded = false
        },
        leadingIcon = {
          Icon(
            Icons.Rounded.Delete,
            tint = MaterialTheme.colorScheme.error,
            contentDescription = null
          )
        }
      )
    }
  }
}
