package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import app.octocon.app.ui.compose.LocalNavigationType
import app.octocon.app.ui.compose.LocalUpdateLazyListState
import app.octocon.app.ui.compose.NavigationType
import app.octocon.app.ui.compose.components.FrontHistoryItemCard
import app.octocon.app.ui.compose.components.shared.BottomSheetListItem
import app.octocon.app.ui.compose.components.shared.IndeterminateProgressSpinner
import app.octocon.app.ui.compose.components.shared.OctoBottomSheet
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.OpenDrawerNavigationButton
import app.octocon.app.ui.compose.components.shared.PermanentTipsNote
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.compose.screens.GLOBAL_PADDING
import app.octocon.app.ui.compose.theme.squareifyShape
import app.octocon.app.ui.compose.utils.SpotlightTooltip
import app.octocon.app.ui.model.main.hometabs.FrontHistoryComponent
import app.octocon.app.utils.compose
import app.octocon.app.utils.currentMonthYearPair
import app.octocon.app.utils.dateFormat
import app.octocon.app.utils.derive
import app.octocon.app.utils.description
import app.octocon.app.utils.ioDispatcher
import app.octocon.app.utils.nextMonth
import app.octocon.app.utils.platformLog
import app.octocon.app.utils.previousMonth
import app.octocon.app.utils.state
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.Month
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.collapse
import octoconapp.shared.generated.resources.front_comment
import octoconapp.shared.generated.resources.edit_front_comment
import octoconapp.shared.generated.resources.delete_front
import octoconapp.shared.generated.resources.expand
import octoconapp.shared.generated.resources.history
import octoconapp.shared.generated.resources.next_month
import octoconapp.shared.generated.resources.permanent_tip_front_history
import octoconapp.shared.generated.resources.previous_month
import octoconapp.shared.generated.resources.tooltip_delete_front_desc
import octoconapp.shared.generated.resources.tooltip_history_desc
import org.jetbrains.compose.resources.stringResource

enum class FrontHistoryTimeType {
  PARTIAL,
  ALL_DAY,
  INFINITIVE_START,
  INFINITIVE_END,
}

data class FrontHistoryItem(
  val frontID: String,
  val alterID: Int,
  val comment: String?,
  val timeStarted: LocalDateTime,
  val timeEnded: LocalDateTime,
  val type: FrontHistoryTimeType,
  val isActive: Boolean = false
)

@Composable
fun FrontHistoryScreen(
  component: FrontHistoryComponent,
  onStatisticsOpenChanged: (Boolean) -> Unit = {}
) {
  val settings by component.settings.collectAsState()
  var showStatistics by state(false)

  DisposableEffect(Unit) {
    onDispose { onStatisticsOpenChanged(false) }
  }
  LaunchedEffect(showStatistics) { onStatisticsOpenChanged(showStatistics) }

  if (showStatistics) {
    StatisticsScreen(component = component, onBack = { showStatistics = false })
    return
  }
  val alters by component.alters.collectAsState()

  val showPermanentTips by derive {
    settings.showPermanentTips
  }

  val currentMonth = state(currentMonthYearPair())

  val frontHistoryMap by component.frontHistory.collectAsState()
  val clusteredFrontHistory: List<Pair<Triple<Int, Month, Int>, List<FrontHistoryItem>>> by derive {
    frontHistoryMap[currentMonth.value]
      ?.takeIf { it.isSuccess }
      ?.ensureData
      .orEmpty()
  }

  val ready by derive {
    alters.isSuccess && (frontHistoryMap[currentMonth.value]?.isSuccess == true)
  }

  val collapsedStates = remember {
    mutableStateMapOf<Triple<Int, Month, Int>, Boolean>()
  }

  LaunchedEffect(clusteredFrontHistory) {
    val currentKeys = clusteredFrontHistory.map { it.first }.toSet()
    collapsedStates.keys.toList().filterNot { it in currentKeys }.forEach { collapsedStates.remove(it) }
    currentKeys.forEach { key ->
      if (key !in collapsedStates) collapsedStates[key] = false
    }
  }

  // val updateTopBarActions = LocalUpdateTopBarActionsComposable.current

  /*LaunchedEffect(collapsedStates) {
    updateTopBarActions {
      if (!alters.isSuccess) return@updateTopBarActions
      var expanded by state(false)
      TopBarActions(
        toggleExpanded = { expanded = it },
        isExpanded = expanded,
        expandAll = {
          if (!frontHistoryMap.contains(currentMonth.value) || frontHistoryMap[currentMonth.value]?.isSuccess != true)
            return@TopBarActions
          collapsedStates.keys.forEach { collapsedStates[it] = false }
        },
        collapseAll = {
          if (!frontHistoryMap.contains(currentMonth.value) || frontHistoryMap[currentMonth.value]?.isSuccess != true)
            return@TopBarActions
          collapsedStates.keys.forEach { collapsedStates[it] = true }
        }
      )
    }

    if (frontHistoryMap.contains(currentMonth.value)) return@LaunchedEffect

    apiViewModel.loadFrontHistory(currentMonth.value)
  }*/

  LaunchedEffect(currentMonth.value, frontHistoryMap.containsKey(currentMonth.value)) {
    if (frontHistoryMap.contains(currentMonth.value)) return@LaunchedEffect

    component.loadFrontHistory(currentMonth.value)
  }

  var firstItemNotVisible by state(false)
  var statisticsFabVisible by state(true)

  val imageScope = rememberCoroutineScope()
  val placeholderPainter = rememberVectorPainter(Icons.Rounded.Person)

  val lazyListState = rememberLazyListState()

  var selectedFrontItem by state<FrontHistoryItem?>()
  var commentTarget by state<FrontHistoryItem?>()
  var commentDraft by state("")
  var showCommentDialog by state(false)

  LaunchedEffect(lazyListState) {
    var previousPosition = 0
    snapshotFlow {
      lazyListState.firstVisibleItemIndex * 100000 + lazyListState.firstVisibleItemScrollOffset
    }.distinctUntilChanged().collect { position ->
      firstItemNotVisible = lazyListState.firstVisibleItemIndex > 0
      if (position != previousPosition) {
        statisticsFabVisible = position < previousPosition
        previousPosition = position
      }
    }
  }

  val updateLazyListState = LocalUpdateLazyListState.current

  LaunchedEffect(true) {
    updateLazyListState(lazyListState)
  }

  OctoScaffold(
    hasHoistedBottomBar = true,
    floatingActionButton = {
      if (statisticsFabVisible) {
        FloatingActionButton(
          onClick = { showStatistics = true },
          shape = RoundedCornerShape(18.dp),
          containerColor = MaterialTheme.colorScheme.primaryContainer,
          contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ) {
          Icon(Icons.Rounded.BarChart, contentDescription = "Статистика")
        }
      }
    },
    topBar = { topAppBarState, scrollBehavior, _ ->
      OctoTopBar(
        titleTextState = TitleTextState(
          title = Res.string.history.compose,
          spotlightText = Res.string.history.compose to Res.string.tooltip_history_desc.compose
        ),
        navigation = {
          val navigationType = LocalNavigationType.current

          if(navigationType == NavigationType.BOTTOM_BAR) {
            OpenDrawerNavigationButton()
          }
        },
        actions = {
          if (alters.isSuccess) {
            var expanded by state(false)
            TopBarActions(
              toggleExpanded = { expanded = it },
              isExpanded = expanded,
              expandAll = {
                if (!frontHistoryMap.contains(currentMonth.value) || frontHistoryMap[currentMonth.value]?.isSuccess != true)
                  return@TopBarActions
                collapsedStates.keys.forEach { collapsedStates[it] = false }
              },
              collapseAll = {
                if (!frontHistoryMap.contains(currentMonth.value) || frontHistoryMap[currentMonth.value]?.isSuccess != true)
                  return@TopBarActions
                collapsedStates.keys.forEach { collapsedStates[it] = true }
              }
            )
          }
        },
        topAppBarState = topAppBarState,
        scrollBehavior = scrollBehavior
      )
    },
    content = { _, _ ->
      LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxSize()
      ) {
        item {
          Column(
            modifier = Modifier.padding(horizontal = GLOBAL_PADDING),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = GLOBAL_PADDING),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              FilledIconButton(onClick = {
                currentMonth.value = currentMonth.value.previousMonth()
              }) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = Res.string.previous_month.compose
                )
              }
              Text(
                currentMonth.value.description,
                style = MaterialTheme.typography.titleMedium
              )
              FilledIconButton(onClick = {
                currentMonth.value = currentMonth.value.nextMonth()
              }) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  contentDescription = Res.string.next_month.compose
                )
              }
            }
          }
        }

        if (showPermanentTips) {
          item {
            PermanentTipsNote(
              text = Res.string.permanent_tip_front_history.compose,
              modifier = Modifier.padding(horizontal = GLOBAL_PADDING, vertical = 8.dp)
            )
          }
        }

        if (!ready) {
          item {
            IndeterminateProgressSpinner()
          }
        } else {
          if (clusteredFrontHistory.isEmpty()) {
            item {
              Row(
                modifier = Modifier.padding(GLOBAL_PADDING).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
              ) {
                Text(
                  "История фронта за этот месяц отсутствует.",
                  style = MaterialTheme.typography.bodyMedium
                )
              }
            }
          } else {
            clusteredFrontHistory.forEach {
              val triple = it.first
              val frontItems = it.second

              stickyHeader(key = triple) {
                val collapsed = collapsedStates[triple] == true

                val stuck by derive {
                  lazyListState.layoutInfo.visibleItemsInfo.firstOrNull()?.key == triple
                }

                val cornerRadius by animateDpAsState(
                  if (stuck) 24.dp else 0.dp
                )

                val surfaceElevation by animateDpAsState(
                  if (stuck) 3.dp else 0.dp
                )

                val containerColor by animateColorAsState(
                  if (stuck) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surface
                )

                Surface(
                  modifier = Modifier.fillMaxWidth(),
                  color = containerColor,
                  shape = squareifyShape(settings.cornerStyle) {
                    RoundedCornerShape(
                      bottomStart = cornerRadius,
                      bottomEnd = cornerRadius,
                    )
                  },
                  shadowElevation = surfaceElevation
                ) {
                  Column(
                    modifier = Modifier.padding(vertical = 8.dp).clickable {
                      collapsedStates[triple] = !collapsed
                    },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth()
                        .padding(vertical = 6.dp, horizontal = GLOBAL_PADDING),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(
                        LocalDateTime(triple.third, triple.second, triple.first, 0, 0)
                          .dateFormat(),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                      )
                      Icon(
                        imageVector = if (collapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                        contentDescription = stringResource(
                          if (collapsed) Res.string.expand
                          else Res.string.collapse
                        )
                      )
                    }
                  }
                }
              }

              if (collapsedStates[triple] == false) {
                items(
                  frontItems,
                  key = { frontItem -> triple.toString() + frontItem.frontID }
                ) { frontItem ->
                  val alter = remember(frontItem) { alters.ensureData.find { alter -> alter.id == frontItem.alterID } }
                  if(alter != null) {
                    FrontHistoryItemCard(
                      frontHistoryItem = frontItem,
                      alter = alter,
                      onClick = {
                        selectedFrontItem = frontItem
                      },
                      imageContext = imageScope.coroutineContext + ioDispatcher,
                      placeholderPainter = placeholderPainter,
                      settings = settings
                    )
                  } else {
                    platformLog(frontItem.toString())
                  }
                }
              }
            }

          }
        }

        item {
          Spacer(modifier = Modifier.size(16.dp))
        }
      }

      if (selectedFrontItem != null) {
        FrontHistoryItemContextSheet(
          onDismissRequest = { selectedFrontItem = null },
          launchDeleteFront = {
            selectedFrontItem?.let { component.deleteFront(it.frontID) }
          },
          launchEditComment = {
            commentTarget = selectedFrontItem
            commentDraft = selectedFrontItem?.comment.orEmpty().take(20)
            showCommentDialog = true
            selectedFrontItem = null
          }
        )
      }

      if (showCommentDialog && commentTarget != null) {
        AlertDialog(
          onDismissRequest = { showCommentDialog = false; commentTarget = null },
          title = { Text(if (commentTarget?.comment.isNullOrBlank()) "Добавить комментарий" else Res.string.edit_front_comment.compose) },
          text = {
            TextField(
              value = commentDraft,
              onValueChange = { commentDraft = it.take(20) },
              label = { Text(Res.string.front_comment.compose) },
              supportingText = { Text("${commentDraft.length}/20") },
              singleLine = true
            )
          },
          confirmButton = {
            TextButton(onClick = {
              commentTarget?.let { component.editFrontComment(it.frontID, commentDraft.take(20)) }
              showCommentDialog = false
              commentTarget = null
            }) { Text("Сохранить") }
          },
          dismissButton = {
            Row {
              if (!commentTarget?.comment.isNullOrBlank()) {
                TextButton(onClick = {
                  commentTarget?.let { component.editFrontComment(it.frontID, "") }
                  showCommentDialog = false
                  commentTarget = null
                }) { Text("Очистить") }
              }
              TextButton(onClick = { showCommentDialog = false; commentTarget = null }) {
                Text("Отмена")
              }
            }
          }
        )
      }
    },
  )
}


@Composable
private fun FrontHistoryItemContextSheet(
  onDismissRequest: () -> Unit,
  launchDeleteFront: () -> Unit,
  launchEditComment: () -> Unit,
) {
  OctoBottomSheet(
    onDismissRequest = onDismissRequest
  ) {
    BottomSheetListItem(
      imageVector = Icons.Rounded.Edit,
      title = "Комментарий"
    ) {
      launchEditComment()
      onDismissRequest()
    }
    SpotlightTooltip(
      title = Res.string.delete_front.compose,
      description = Res.string.tooltip_delete_front_desc.compose
    ) {
      BottomSheetListItem(
        imageVector = Icons.Rounded.Delete,
        iconTint = MaterialTheme.colorScheme.error,
        title = Res.string.delete_front.compose
      ) {
        launchDeleteFront()
        onDismissRequest()
      }
    }
  }
}

@Composable
private fun RowScope.TopBarActions(
  toggleExpanded: (Boolean) -> Unit,
  isExpanded: Boolean,
  expandAll: () -> Unit,
  collapseAll: () -> Unit
) {
  IconButton(onClick = {
    toggleExpanded(!isExpanded)
  }) {
    Icon(
      imageVector = Icons.Rounded.MoreVert,
      contentDescription = null
    )
  }
  DropdownMenu(
    expanded = isExpanded,
    onDismissRequest = { toggleExpanded(false) },
    properties = PopupProperties()
  ) {
    DropdownMenuItem(
      text = { Text("Свернуть всё") },
      onClick = {
        collapseAll()
        toggleExpanded(false)
      },
      leadingIcon = {
        Icon(
          Icons.Rounded.ExpandLess,
          contentDescription = null
        )
      }
    )
    DropdownMenuItem(
      text = { Text("Развернуть всё") },
      onClick = {
        expandAll()
        toggleExpanded(false)
      },
      leadingIcon = {
        Icon(
          Icons.Rounded.ExpandMore,
          contentDescription = null
        )
      })
  }
}