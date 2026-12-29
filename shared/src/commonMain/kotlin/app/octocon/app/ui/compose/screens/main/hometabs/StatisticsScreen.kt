package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import app.octocon.app.utils.BackHandler
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.octocon.app.api.model.GlobalJournalEntry
import app.octocon.app.api.model.MyAlter
import app.octocon.app.api.model.MyFront
import app.octocon.app.api.model.ChatEntity
import app.octocon.app.statistics.StatisticsCalculator
import app.octocon.app.statistics.StatisticsPeriod
import app.octocon.app.statistics.StatisticsResult
import app.octocon.app.utils.globalSerializer
import app.octocon.app.utils.loadLocalAvatarImage
import app.octocon.app.utils.compose
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.plus
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.decodeFromString
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.statistics_back
import octoconapp.shared.generated.resources.cancel
import octoconapp.shared.generated.resources.statistics_reset
import octoconapp.shared.generated.resources.statistics_reset_title
import octoconapp.shared.generated.resources.statistics_reset_message
import octoconapp.shared.generated.resources.statistics_reset_confirm
import octoconapp.shared.generated.resources.statistics_front_by_days
import octoconapp.shared.generated.resources.statistics_messages_by_days
import octoconapp.shared.generated.resources.statistics_mood_entries_count
import octoconapp.shared.generated.resources.statistics_scale_max
import octoconapp.shared.generated.resources.statistics_month_jan
import octoconapp.shared.generated.resources.statistics_month_feb
import octoconapp.shared.generated.resources.statistics_month_mar
import octoconapp.shared.generated.resources.statistics_month_apr
import octoconapp.shared.generated.resources.statistics_month_may
import octoconapp.shared.generated.resources.statistics_month_jun
import octoconapp.shared.generated.resources.statistics_month_jul
import octoconapp.shared.generated.resources.statistics_month_aug
import octoconapp.shared.generated.resources.statistics_month_sep
import octoconapp.shared.generated.resources.statistics_month_oct
import octoconapp.shared.generated.resources.statistics_month_nov
import octoconapp.shared.generated.resources.statistics_month_dec
import octoconapp.shared.generated.resources.statistics_data_since
import octoconapp.shared.generated.resources.statistics_messages_suffix
import octoconapp.shared.generated.resources.statistics_by_alter
import octoconapp.shared.generated.resources.statistics_deleted_alter
import octoconapp.shared.generated.resources.statistics_front_time
import octoconapp.shared.generated.resources.statistics_percent_of_total
import octoconapp.shared.generated.resources.statistics_total_messages_label
import octoconapp.shared.generated.resources.statistics_mood_most_frequent
import octoconapp.shared.generated.resources.statistics_meals_marked
import octoconapp.shared.generated.resources.statistics_weekday_mon
import octoconapp.shared.generated.resources.statistics_weekday_tue
import octoconapp.shared.generated.resources.statistics_weekday_wed
import octoconapp.shared.generated.resources.statistics_weekday_thu
import octoconapp.shared.generated.resources.statistics_weekday_fri
import octoconapp.shared.generated.resources.statistics_weekday_sat
import octoconapp.shared.generated.resources.statistics_weekday_sun
import octoconapp.shared.generated.resources.statistics_hours_short
import octoconapp.shared.generated.resources.statistics_minutes_short
import octoconapp.shared.generated.resources.statistics_food
import octoconapp.shared.generated.resources.statistics_meal_days
import octoconapp.shared.generated.resources.statistics_messages
import octoconapp.shared.generated.resources.statistics_most_active_chats
import octoconapp.shared.generated.resources.statistics_no_data
import octoconapp.shared.generated.resources.statistics_overall_state
import octoconapp.shared.generated.resources.statistics_period_7_days
import octoconapp.shared.generated.resources.statistics_period_30_days
import octoconapp.shared.generated.resources.statistics_period_all_time
import octoconapp.shared.generated.resources.statistics_show_all
import octoconapp.shared.generated.resources.statistics_show_top_five
import octoconapp.shared.generated.resources.statistics_simultaneous_note
import octoconapp.shared.generated.resources.statistics_title
import octoconapp.shared.generated.resources.statistics_top_alters
import octoconapp.shared.generated.resources.statistics_top_front_time
import octoconapp.shared.generated.resources.statistics_top_journal
import octoconapp.shared.generated.resources.statistics_top_messages
import octoconapp.shared.generated.resources.mood_very_bad
import octoconapp.shared.generated.resources.mood_bad
import octoconapp.shared.generated.resources.mood_normal
import octoconapp.shared.generated.resources.mood_good
import octoconapp.shared.generated.resources.mood_excellent
import kotlin.math.atan2
import kotlin.math.PI
import kotlin.math.sqrt
import kotlin.time.Clock
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource

private enum class TopAlterMetric { FRONT_TIME, MESSAGES, JOURNAL_ENTRIES }

private data class StatisticsSnapshot(
    val result: StatisticsResult,
    val alters: List<MyAlter>,
    val chats: Map<String, ChatEntity>,
    val period: StatisticsPeriod
)

@Composable
fun StatisticsScreen(
    component: app.octocon.app.ui.model.main.hometabs.FrontHistoryComponent,
    onBack: () -> Unit
) {
    var period by remember { mutableStateOf(StatisticsPeriod.SEVEN_DAYS) }
    var snapshot by remember { mutableStateOf<StatisticsSnapshot?>(null) }
    var selectedAlterId by remember { mutableStateOf<Int?>(null) }
    var topMetric by remember { mutableStateOf(TopAlterMetric.FRONT_TIME) }
    var showAllTopAlters by remember { mutableStateOf(false) }
    var showAllFrontLegend by remember { mutableStateOf(false) }
    var showAllMessageAlters by remember { mutableStateOf(false) }
    var resetAtMillis by remember { mutableStateOf(component.platformUtilities.readLocalData("octocon-local-stats-reset.json")?.toLongOrNull()) }
    var showResetDialog by remember { mutableStateOf(false) }
    BackHandler(enabled = true) {
        if (showResetDialog) showResetDialog = false else onBack()
    }
    var refreshRevision by remember { mutableIntStateOf(0) }
    val localAvatarCache = remember { mutableStateMapOf<String, ImageBitmap>() }
    var swipeRootOrigin by remember { mutableStateOf(Offset.Zero) }
    val swipeBlockedBounds = remember { mutableStateMapOf<String, androidx.compose.ui.geometry.Rect>() }

    val frontHistoryRevision by component.frontHistory.collectAsState()
    val currentFrontsRevision by component.currentFronts.collectAsState()
    val journalRevision by component.globalJournals.collectAsState()
    val alterRevision by component.alters.collectAsState()
    val messageRevision by component.localChatStore.messages.collectAsState()
    val localChatStoreLoaded by component.localChatStore.isLoaded.collectAsState()

    LaunchedEffect(refreshRevision) {
        component.localChatStore.load(reason = "statistics")
    }

    LaunchedEffect(period, resetAtMillis, refreshRevision, frontHistoryRevision, currentFrontsRevision, journalRevision, alterRevision, messageRevision, localChatStoreLoaded) {
        if (!localChatStoreLoaded) {
            snapshot = null
            return@LaunchedEffect
        }
        val currentAlters = (alterRevision as? app.octocon.app.api.APIState.Success)?.data
        if (currentAlters == null) {
            // Loading/error is not evidence that every alter was deleted.
            snapshot = null
            return@LaunchedEffect
        }
        val validAlterIds = currentAlters.mapTo(mutableSetOf()) { it.id }
        val loaded = withContext(Dispatchers.IO) {
            val fronts = component.platformUtilities.readLocalData("octocon-local-fronts.json")
                ?.let { runCatching { globalSerializer.decodeFromString<List<MyFront>>(it) }.getOrNull() }
                .orEmpty()
            val journals = component.platformUtilities.readLocalData("octocon-local-journal.json")
                ?.let { runCatching { globalSerializer.decodeFromString<List<GlobalJournalEntry>>(it) }.getOrNull() }
                .orEmpty()

            val messages = component.localChatStore.messages.value
            val chats = component.localChatStore.chats.value.associateBy { it.id }

            val result = withContext(Dispatchers.Default) {
                StatisticsCalculator.calculate(
                    fronts = fronts,
                    messages = messages,
                    journals = journals,
                    period = period,
                    now = Clock.System.now(),
                    zone = TimeZone.currentSystemDefault(),
                    resetAt = resetAtMillis?.let { kotlin.time.Instant.fromEpochMilliseconds(it) },
                    existingAlterIds = validAlterIds
                )
            }
            StatisticsSnapshot(result, currentAlters, chats, period)
        }
        snapshot = loaded
        val availableAlterIds = snapshot?.result?.frontMillisByAlter?.keys.orEmpty()
        if (selectedAlterId == null || selectedAlterId !in availableAlterIds) {
            selectedAlterId = snapshot?.result?.frontMillisByAlter?.maxByOrNull { it.value }?.key
        }
    }

    val data = snapshot
    val colors = MaterialTheme.colorScheme

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(Res.string.statistics_title.compose, style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = Res.string.statistics_back.compose)
                    }
                },
                actions = {
                    IconButton(onClick = { refreshRevision++ }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Обновить статистику")
                    }
                    IconButton(onClick = { showResetDialog = true }) {
                        Icon(Icons.Rounded.Delete, contentDescription = Res.string.statistics_reset.compose)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface)
            )
        },
        containerColor = colors.surface
    ) { paddingValues ->
        if (showResetDialog) {
            AlertDialog(
                onDismissRequest = { showResetDialog = false },
                title = { Text(Res.string.statistics_reset_title.compose) },
                text = { Text(Res.string.statistics_reset_message.compose) },
                confirmButton = {
                    TextButton(onClick = {
                        val reset = Clock.System.now().toEpochMilliseconds()
                        component.platformUtilities.writeLocalData("octocon-local-stats-reset.json", reset.toString())
                        snapshot = null
                        selectedAlterId = null
                        resetAtMillis = reset
                        refreshRevision++
                        showResetDialog = false
                    }) { Text(Res.string.statistics_reset_confirm.compose) }
                },
                dismissButton = {
                    TextButton(onClick = { showResetDialog = false }) { Text(Res.string.cancel.compose) }
                }
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .onGloballyPositioned { swipeRootOrigin = it.positionInRoot() }
                .pointerInput(showResetDialog, swipeBlockedBounds.toMap(), swipeRootOrigin) {
                    var totalDrag = 0f
                    var blockedAtStart = false
                    detectHorizontalDragGestures(
                        onDragStart = { start ->
                            val rootStart = start + swipeRootOrigin
                            blockedAtStart = swipeBlockedBounds.values.any { it.contains(rootStart) }
                        },
                        onHorizontalDrag = { _, amount -> totalDrag += amount },
                        onDragEnd = {
                            if (!showResetDialog && !blockedAtStart && totalDrag >= 64.dp.toPx()) onBack()
                            totalDrag = 0f
                            blockedAtStart = false
                        },
                        onDragCancel = { totalDrag = 0f; blockedAtStart = false }
                    )
                }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                    .clip(RoundedCornerShape(14.dp)).background(colors.surfaceContainerHigh).padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    StatisticsPeriod.SEVEN_DAYS to Res.string.statistics_period_7_days.compose,
                    StatisticsPeriod.THIRTY_DAYS to Res.string.statistics_period_30_days.compose,
                    StatisticsPeriod.ALL_TIME to Res.string.statistics_period_all_time.compose
                ).forEach { (item, label) ->
                    val selected = period == item
                    Surface(
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).clip(RoundedCornerShape(10.dp))
                            .clickable {
                                period = item
                                showAllTopAlters = false
                                showAllFrontLegend = false
                                showAllMessageAlters = false
                            },
                        color = if (selected) colors.secondaryContainer else colors.surfaceContainerHigh,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            if (data == null) {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LaunchedEffect(data.alters) {
                    data.alters.mapNotNull { it.avatarUrl?.takeIf { url -> url.startsWith("file://") } }
                        .distinct().filterNot { it in localAvatarCache }
                        .forEach { url -> loadLocalAvatarImage(url)?.let { localAvatarCache[url] = it } }
                }
                val result = data.result
                val displayedPeriod = data.period
                val alterMap = data.alters.associateBy { it.id }
                val frontTotal = result.sharedFrontMillisByAlter.values.sum()
                val frontPercentages = StatisticsCalculator.roundedSharePercentages(result.sharedFrontMillisByAlter)

                // --- 1. Время фронта ---
                StatisticsCard(Res.string.statistics_front_time.compose) {
                    if (displayedPeriod == StatisticsPeriod.ALL_TIME) {
                        Text(Res.string.statistics_data_since.compose.replace("%1\$s", formatFullDate(result.startDate)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    if (result.sharedFrontMillisByAlter.isEmpty()) {
                        Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
                    } else {
                        val fallbackPalette = listOf(
                            colors.primary,
                            colors.secondary,
                            colors.tertiary,
                            colors.error,
                            colors.primaryContainer,
                            colors.secondaryContainer,
                            colors.tertiaryContainer
                        )
                        val usedColors = mutableSetOf<Long>()
                        val slices = result.sharedFrontMillisByAlter.entries
                            .sortedByDescending { it.value }
                            .mapIndexed { index, entry ->
                                val alter = alterMap[entry.key]
                                val configured = alter?.color?.takeIf { it.isNotBlank() }?.let(::parseAlterColor)
                                val configuredKey = configured?.value?.toLong()
                                val color = if (configured != null && configured != Color.Gray && usedColors.add(configuredKey!!)) {
                                    configured
                                } else {
                                    val fallback = fallbackPalette.firstOrNull { usedColors.add(it.value.toLong()) }
                                        ?: fallbackPalette[index % fallbackPalette.size]
                                    fallback
                                }
                                DonutSlice(
                                    alterId = entry.key,
                                    value = entry.value,
                                    color = color,
                                    name = alter?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose
                                )
                            }

                        Text(Res.string.statistics_simultaneous_note.compose, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            FrontDonut(
                                slices = slices,
                                selectedId = selectedAlterId,
                                onSelected = { selectedAlterId = it },
                                modifier = Modifier.size(160.dp).onGloballyPositioned { swipeBlockedBounds["front-donut"] = it.boundsInRoot() }
                            )
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                slices.take(if (showAllFrontLegend) slices.size else 5).forEach { slice ->
                                    val isSelected = selectedAlterId == slice.alterId
                                    val alter = alterMap[slice.alterId]
                                    val pct = frontPercentages[slice.alterId] ?: 0
                                    val pctLabel = if (slice.value > 0L && slice.value * 100L < frontTotal) "<1%" else "$pct%"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isSelected) colors.surfaceContainer else Color.Transparent)
                                            .clickable { selectedAlterId = slice.alterId }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AlterAvatarBadge(alter = alter, name = slice.name, size = if (isSelected) 40.dp else 32.dp, avatarCache = localAvatarCache)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(slice.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(pctLabel, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                        }
                                    }
                                }
                                if (slices.size > 5) {
                                    TextButton(
                                        onClick = { showAllFrontLegend = !showAllFrontLegend },
                                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                                    ) {
                                        Text(
                                            if (showAllFrontLegend) Res.string.statistics_show_top_five.compose
                                            else "${Res.string.statistics_show_all.compose} (${slices.size})"
                                        )
                                    }
                                }
                            }
                        }

                        val selected = selectedAlterId?.let { id -> result.frontMillisByAlter[id]?.let { id to it } }
                        if (selected != null) {
                            val alter = alterMap[selected.first]
                            val selectedShare = result.sharedFrontMillisByAlter[selected.first] ?: 0L
                            val pct = frontPercentages[selected.first] ?: 0
                            val pctLabel = if (selectedShare > 0L && selectedShare * 100L < frontTotal) "<1%" else "$pct%"
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                                color = colors.surfaceContainer,
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    AlterAvatarBadge(alter = alter, name = alter?.name ?: "", size = 48.dp, avatarCache = localAvatarCache)
                                    Column {
                                        Text(alter?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose, style = MaterialTheme.typography.titleMedium)
                                        Text(formatDuration(selected.second), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                        Text("$pctLabel ${Res.string.statistics_percent_of_total.compose}", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }

                        val selectedSlice = slices.firstOrNull { it.alterId == selectedAlterId }
                        val selectedAlterName = selectedSlice?.name ?: Res.string.statistics_deleted_alter.compose
                        Text(
                            Res.string.statistics_front_by_days.compose.replace("%1\$s", selectedAlterName),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                        DailyBars(
                            values = result.days.map { (selectedAlterId?.let { id -> it.frontMillisByAlter[id] } ?: 0L).toFloat() },
                            color = selectedSlice?.color ?: colors.primary,
                            labels = result.days.map { formatShortDate(it.date) },
                            allTime = displayedPeriod == StatisticsPeriod.ALL_TIME,
                            modifier = Modifier.onGloballyPositioned { swipeBlockedBounds["front-daily-bars"] = it.boundsInRoot() },
                            durationValues = true,
                            groupKeys = result.days.map { it.date.toString() }
                        )
                    }
                }

                // --- 2. Сообщения ---
                StatisticsCard(Res.string.statistics_messages.compose) {
                    if (displayedPeriod == StatisticsPeriod.ALL_TIME) {
                        Text(Res.string.statistics_data_since.compose.replace("%1\$s", formatFullDate(result.startDate)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    if (result.totalMessages == 0) {
                        Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
                    } else {
                        Text(result.totalMessages.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(Res.string.statistics_total_messages_label.compose, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                        Text(Res.string.statistics_messages_by_days.compose, style = MaterialTheme.typography.titleSmall)
                        DailyBars(result.days.map { it.messageCount.toFloat() }, colors.secondary, result.days.map { formatShortDate(it.date) }, displayedPeriod == StatisticsPeriod.ALL_TIME, groupKeys = result.days.map { it.date.toString() }, modifier = Modifier.onGloballyPositioned { swipeBlockedBounds["messages-daily-bars"] = it.boundsInRoot() })
                        Text(Res.string.statistics_by_alter.compose, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                        val messageAlters = result.messagesByAlter.entries.sortedByDescending { it.value }
                        messageAlters.take(if (showAllMessageAlters) messageAlters.size else 5).forEach { (id, count) ->
                            val alter = alterMap[id]
                            val name = alter?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                                AlterAvatarBadge(alter = alter, name = name, size = 32.dp, avatarCache = localAvatarCache)
                                Text(name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(count.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                            }
                        }
                        if (messageAlters.size > 5) {
                            TextButton(
                                onClick = { showAllMessageAlters = !showAllMessageAlters },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) {
                                Text(
                                    if (showAllMessageAlters) Res.string.statistics_show_top_five.compose
                                    else "${Res.string.statistics_show_all.compose} (${messageAlters.size})"
                                )
                            }
                        }
                        Text(Res.string.statistics_most_active_chats.compose, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                        result.messagesByChat.entries.sortedByDescending { it.value }.take(5).forEach { (id, count) ->
                            val chat = data.chats[id]
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 4.dp)) {
                                if (chat != null) {
                                    ChatAvatar(chat, chat.title, data.alters, chat.participantIds.lastOrNull(), Modifier.size(36.dp))
                                } else {
                                    Box(Modifier.size(36.dp).clip(CircleShape).background(colors.secondaryContainer), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.ChatBubble, null, tint = colors.onSecondaryContainer)
                                    }
                                }
                                Text(chat?.title?.takeIf { it.isNotBlank() } ?: id, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(count.toString(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }

                // --- 3. Общее состояние ---
                StatisticsCard(Res.string.statistics_overall_state.compose) {
                    if (displayedPeriod == StatisticsPeriod.ALL_TIME) {
                        Text(Res.string.statistics_data_since.compose.replace("%1\$s", formatFullDate(result.startDate)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    val monthlyMoodMode = displayedPeriod == StatisticsPeriod.ALL_TIME && result.days.size > 31
                    val monthKeys = result.days.map { "${it.date.year}-${it.date.monthNumber.toString().padStart(2, '0')}" }.distinct()
                    val moodValues: List<Float?> = if (monthlyMoodMode) {
                        monthKeys.map { result.moodByMonth[it]?.toFloat() }
                    } else result.days.map { it.moodValue?.toFloat() }
                    if (moodValues.all { it == null }) {
                        Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
                    } else {
                        val moodNames = listOf(Res.string.mood_very_bad.compose, Res.string.mood_bad.compose, Res.string.mood_normal.compose, Res.string.mood_good.compose, Res.string.mood_excellent.compose)
                        val chartLabels = if (monthlyMoodMode) monthKeys.map { key ->
                            val month = key.substringAfter('-').toIntOrNull() ?: 1
                            monthName(month) + " " + key.substringBefore('-')
                        } else result.days.map { formatShortDate(it.date) }
                        MoodLineChart(
                            values = moodValues,
                            dateLabels = chartLabels,
                            moodLabels = moodNames,
                            color = colors.tertiary,
                            modifier = Modifier.onGloballyPositioned { swipeBlockedBounds["mood-chart"] = it.boundsInRoot() }
                        )
                        Text(Res.string.statistics_mood_entries_count.compose + ": " + result.moodEntryCount, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        if (result.mostFrequentMood != null) {
                            Surface(
                                modifier = Modifier.padding(top = 12.dp),
                                color = colors.tertiaryContainer,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(
                                    Res.string.statistics_mood_most_frequent.compose + " " + (moodNames.getOrNull(result.mostFrequentMood) ?: ""),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    color = colors.onTertiaryContainer,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                // --- 4. Еда ---
                StatisticsCard(Res.string.statistics_food.compose) {
                    if (displayedPeriod == StatisticsPeriod.ALL_TIME) {
                        Text(Res.string.statistics_data_since.compose.replace("%1\$s", formatFullDate(result.startDate)), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text(
                        "${Res.string.statistics_meals_marked.compose} ${result.mealDays.size} / ${result.days.size}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )
                    FoodCalendar(
                        days = result.days,
                        colors = colors,
                        allTime = displayedPeriod == StatisticsPeriod.ALL_TIME,
                        resetDate = resetAtMillis?.let { kotlin.time.Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.currentSystemDefault()).date }
                    )
                }

                // --- 5. Топ альтеров ---
                StatisticsCard(Res.string.statistics_top_alters.compose) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 12.dp).onGloballyPositioned { swipeBlockedBounds["top-alter-tabs"] = it.boundsInRoot() }) {
                        FilterChip(
                            selected = topMetric == TopAlterMetric.FRONT_TIME,
                            onClick = { topMetric = TopAlterMetric.FRONT_TIME; showAllTopAlters = false },
                            label = { Text(Res.string.statistics_top_front_time.compose, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = topMetric == TopAlterMetric.MESSAGES,
                            onClick = { topMetric = TopAlterMetric.MESSAGES; showAllTopAlters = false },
                            label = { Text(Res.string.statistics_top_messages.compose, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) }
                        )
                        FilterChip(
                            selected = topMetric == TopAlterMetric.JOURNAL_ENTRIES,
                            onClick = { topMetric = TopAlterMetric.JOURNAL_ENTRIES; showAllTopAlters = false },
                            label = { Text(Res.string.statistics_top_journal.compose, style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false) }
                        )
                    }
                    val ranked = when (topMetric) {
                        TopAlterMetric.FRONT_TIME -> result.frontMillisByAlter.entries.sortedByDescending { it.value }.map { it.key to it.value.toString() }
                        TopAlterMetric.MESSAGES -> result.messagesByAlter.entries.sortedByDescending { it.value }.map { it.key to it.value.toString() }
                        TopAlterMetric.JOURNAL_ENTRIES -> result.journalEntriesByAlter.entries.sortedByDescending { it.value }.map { it.key to it.value.toString() }
                    }
                    if (ranked.isEmpty()) {
                        Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
                    } else {
                        ranked.take(if (showAllTopAlters) ranked.size else 5).forEachIndexed { index, entry ->
                            key(entry.first) {
                            val alter = alterMap[entry.first]
                            val name = alter?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(vertical = 6.dp)
                            ) {
                                Text("${index + 1}.", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = colors.onSurfaceVariant, modifier = Modifier.width(24.dp))
                                AlterAvatarBadge(alter = alter, name = name, size = 36.dp, avatarCache = localAvatarCache)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        when (topMetric) {
                                            TopAlterMetric.FRONT_TIME -> formatDuration(entry.second.toLongOrNull() ?: 0L)
                                            else -> entry.second
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                            }
                            }
                        }
                        if (ranked.size > 5) {
                            TextButton(
                                onClick = { showAllTopAlters = !showAllTopAlters },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                            ) {
                                Text(if (showAllTopAlters) Res.string.statistics_show_top_five.compose else "${Res.string.statistics_show_all.compose} (${ranked.size})")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// --- Вспомогательные модели и компоненты ---
private data class DonutSlice(val alterId: Int, val value: Long, val color: Color, val name: String)

@Composable
private fun FrontDonut(
    slices: List<DonutSlice>,
    selectedId: Int?,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val total = slices.sumOf { it.value }.toFloat()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val stroke = with(density) { 26.dp.toPx() }
    val rotation = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var previousSlices by remember { mutableStateOf<List<DonutSlice>?>(null) }

    fun normalizedAngle(value: Float): Float = ((value % 360f) + 360f) % 360f
    fun shortestAngle(value: Float): Float = ((value + 540f) % 360f) - 180f
    fun angleAt(point: Offset, width: Float, height: Float): Float =
        normalizedAngle(atan2(point.y - height / 2f, point.x - width / 2f) * 180f / PI.toFloat())

    fun sliceAt(angle: Float, currentRotation: Float = rotation.value): Int? {
        if (total <= 0f) return null
        val relative = normalizedAngle(angle - (-90f + currentRotation))
        var accumulated = 0f
        slices.forEach { slice ->
            val sweep = slice.value / total * 360f
            if (relative >= accumulated && relative < accumulated + sweep) return slice.alterId
            accumulated += sweep
        }
        return slices.lastOrNull()?.alterId
    }

    fun rotationFor(id: Int): Float? {
        if (total <= 0f) return null
        var accumulated = 0f
        slices.forEach { slice ->
            val sweep = slice.value / total * 360f
            if (slice.alterId == id) {
                val centerAngle = -90f + accumulated + sweep / 2f
                return 90f - centerAngle
            }
            accumulated += sweep
        }
        return null
    }

    LaunchedEffect(slices, selectedId) {
        if (isDragging) return@LaunchedEffect
        val target = selectedId?.let(::rotationFor) ?: return@LaunchedEffect
        val destination = rotation.value + shortestAngle(target - rotation.value)
        if (previousSlices != slices) {
            rotation.snapTo(destination)
            previousSlices = slices
        } else {
            rotation.animateTo(destination, animationSpec = tween(260))
        }
    }

    Canvas(
        modifier
            .pointerInput(slices) {
                detectTapGestures { point ->
                    val dx = point.x - size.width / 2f
                    val dy = point.y - size.height / 2f
                    val radius = sqrt(dx * dx + dy * dy)
                    val outer = minOf(size.width, size.height) * 0.5f
                    val inner = outer - stroke
                    if (radius in inner..outer) {
                        sliceAt(angleAt(point, size.width.toFloat(), size.height.toFloat()))?.let(onSelected)
                    }
                }
            }
            .pointerInput(slices) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dx = down.position.x - size.width / 2f
                    val dy = down.position.y - size.height / 2f
                    val radius = sqrt(dx * dx + dy * dy)
                    val outer = minOf(size.width, size.height) * 0.5f
                    val inner = outer - stroke
                    if (radius in inner..outer && total > 0f) {
                        val dragStart = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                            change.consume()
                        }
                        if (dragStart != null) {
                            isDragging = true
                            scope.launch { rotation.stop() }
                            var previousAngle = angleAt(dragStart.position, size.width.toFloat(), size.height.toFloat())
                            drag(dragStart.id) { change ->
                                val currentAngle = angleAt(change.position, size.width.toFloat(), size.height.toFloat())
                                val delta = shortestAngle(currentAngle - previousAngle)
                                previousAngle = currentAngle
                                val nextRotation = rotation.value + delta
                                scope.launch { rotation.snapTo(nextRotation) }
                                val selected = sliceAt(90f, nextRotation)
                                if (selected != null && selected != selectedId) onSelected(selected)
                                change.consume()
                            }
                            isDragging = false
                        }
                    }
                }
            }
    ) {
        if (total <= 0f) {
            drawCircle(color = colors.surfaceContainerHigh, radius = size.minDimension * 0.35f)
            return@Canvas
        }
        var currentAngle = -90f + rotation.value
        val isSingle = slices.size == 1
        slices.forEach { slice ->
            val sweep = (slice.value / total) * 360f
            val gap = if (isSingle) 0f else 2.5f
            val actualSweep = (sweep - gap).coerceAtLeast(0.5f)
            val isActive = selectedId == slice.alterId
            val drawColor = if (isActive) slice.color else slice.color.copy(alpha = 0.25f)
            drawArc(
                color = drawColor,
                startAngle = currentAngle + gap / 2f,
                sweepAngle = actualSweep,
                useCenter = false,
                topLeft = Offset(stroke / 2f, stroke / 2f),
                size = Size(size.width - stroke, size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
            currentAngle += sweep
        }
        drawCircle(color = colors.surfaceContainerLow, radius = size.minDimension * 0.35f)
        // Fixed selection marker at six o'clock.
        drawCircle(
            color = colors.onSurface.copy(alpha = 0.4f),
            radius = 3.5.dp.toPx(),
            center = Offset(size.width / 2f, size.height / 2f + size.minDimension / 2f - stroke / 2f)
        )
        drawCircle(
            color = colors.surface.copy(alpha = 0.7f),
            radius = 1.5.dp.toPx(),
            center = Offset(size.width / 2f, size.height / 2f + size.minDimension / 2f - stroke / 2f)
        )
    }
}

@Composable
private fun ChartBubble(
    text: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(width = 120.dp, height = 28.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(
                text,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DailyBars(
    values: List<Float>,
    color: Color,
    labels: List<String>,
    allTime: Boolean,
    durationValues: Boolean = false,
    groupKeys: List<String> = labels,
    modifier: Modifier = Modifier
) {
    val monthNames = listOf(monthName(1), monthName(2), monthName(3), monthName(4), monthName(5), monthName(6), monthName(7), monthName(8), monthName(9), monthName(10), monthName(11), monthName(12))
    val grouped = remember(values, labels, allTime, groupKeys, monthNames) {
        if (!allTime || values.size <= 31) {
            values.indices.map { values[it] to labels.getOrElse(it) { "" } }
        } else {
            values.indices.groupBy { groupKeys.getOrElse(it) { "" }.take(7) }.values.map { group ->
                group.sumOf { values[it].toDouble() }.toFloat() to formatMonthKey(groupKeys[group.first()].take(7), monthNames)
            }
        }
    }
    var selected by remember(grouped) { mutableStateOf<Int?>(null) }
    val scroll = rememberScrollState(initial = Int.MAX_VALUE)
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val slotWidth = if (values.size == 7) maxWidth / 7 else 52.dp
        val chartWidth = if (values.size == 7) maxWidth else maxOf(maxWidth, slotWidth * grouped.size)
        val maxValue = grouped.maxOfOrNull { it.first }?.coerceAtLeast(1f) ?: 1f
        val chartHeight = 132.dp
        val baseline = chartHeight - 8.dp
        val maxBarHeight = baseline - 36.dp
        LaunchedEffect(grouped, chartWidth) {
            withFrameNanos { }
            scroll.scrollTo(scroll.maxValue)
        }
        Column(Modifier.fillMaxWidth()) {
            Text(
                Res.string.statistics_scale_max.compose.replace("%1\$s", if (durationValues) formatDuration(maxValue.toLong()) else maxValue.toInt().toString()),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Column(Modifier.horizontalScroll(scroll).width(chartWidth)) {
                Box(Modifier.fillMaxWidth().height(chartHeight)) {
                    Canvas(Modifier.fillMaxSize().pointerInput(grouped, chartWidth) {
                        detectTapGestures { point ->
                            if (grouped.isNotEmpty()) {
                                val index = (point.x / (size.width / grouped.size)).toInt().coerceIn(grouped.indices)
                                selected = if (selected == index) null else index
                            } else {
                                selected = null
                            }
                        }
                    }) {
                        if (grouped.isEmpty()) return@Canvas
                        val max = grouped.maxOf { it.first }.coerceAtLeast(1f)
                        val baselinePx = baseline.toPx()
                        val maxBarHeightPx = maxBarHeight.toPx()
                        val slot = size.width / grouped.size
                        val barWidth = (slot * 0.62f).coerceAtLeast(2.dp.toPx())
                        drawLine(color.copy(alpha = 0.5f), Offset(0f, baselinePx), Offset(size.width, baselinePx), 1.dp.toPx())
                        grouped.forEachIndexed { index, item ->
                            val barHeight = (item.first / max) * maxBarHeightPx
                            val x = index * slot + (slot - barWidth) / 2f
                            drawRoundRect(
                                color = if (selected == index) color else color.copy(alpha = 0.8f),
                                topLeft = Offset(x, baselinePx - barHeight),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                            )
                        }
                    }
                    selected?.let { index ->
                        val slot = chartWidth / grouped.size.coerceAtLeast(1)
                        val value = grouped[index].first
                        val barHeight = ((value / maxValue) * maxBarHeight.value).dp
                        val x = (slot * index + slot / 2 - 60.dp).coerceIn(0.dp, chartWidth - 120.dp)
                        val y = baseline - barHeight - 32.dp
                        val valueText = if (durationValues) formatDuration(value.toLong()) else value.toInt().toString()
                        ChartBubble(valueText, Modifier.offset(x = x, y = y))
                    }
                }
                val labelWidth = chartWidth / grouped.size.coerceAtLeast(1)
                Row(Modifier.fillMaxWidth()) {
                    grouped.forEach { item ->
                        Box(Modifier.width(labelWidth), contentAlignment = Alignment.Center) {
                            Text(item.second, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

private fun formatMonthKey(key: String, monthNames: List<String>): String {
    val month = key.substringAfter('-', "").toIntOrNull() ?: return key
    val year = key.substringBefore('-')
    return (monthNames.getOrNull(month - 1) ?: key) + " " + year
}

@Composable
private fun MoodLineChart(
    values: List<Float?>,
    dateLabels: List<String>,
    moodLabels: List<String>,
    color: Color,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val scroll = rememberScrollState(initial = Int.MAX_VALUE)
    var selectedPoint by remember(values, dateLabels) { mutableStateOf<Int?>(null) }
    val chartHeight = 188.dp
    val plotTop = 40.dp
    val plotBottomInset = 13.dp
    val pointRadius = 5.dp
    val bubbleGap = 4.dp
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val slotWidth = 52.dp
        val chartWidth = maxOf(maxWidth, slotWidth * values.size)
        val plotBottom = chartHeight - plotBottomInset
        val plotHeight = plotBottom - plotTop
        LaunchedEffect(values, chartWidth) {
            withFrameNanos { }
            scroll.scrollTo(scroll.maxValue)
        }
        Column(Modifier.horizontalScroll(scroll).width(chartWidth)) {
            Box(Modifier.fillMaxWidth().height(chartHeight)) {
                Canvas(Modifier.fillMaxSize().pointerInput(values) {
                    detectTapGestures { point ->
                        if (values.isNotEmpty()) {
                            val step = size.width / values.size
                            val index = (point.x / step).toInt().coerceIn(values.indices)
                            selectedPoint = if (selectedPoint == index && values.getOrNull(index) != null) null
                                else if (values.getOrNull(index) != null) index else null
                        } else {
                            selectedPoint = null
                        }
                    }
                }) {
                    if (values.isEmpty()) return@Canvas
                    val radiusPx = pointRadius.toPx()
                    val stepX = size.width / values.size
                    val left = stepX / 2f
                    val right = size.width - stepX / 2f
                    val topPx = plotTop.toPx()
                    val bottomPx = plotBottom.toPx()
                    val plotHeightPx = bottomPx - topPx
                    for (level in 0..4) {
                        val y = bottomPx - level / 4f * plotHeightPx
                        drawLine(scheme.outlineVariant, Offset(left, y), Offset(right, y), 1.dp.toPx())
                    }
                    val points = values.mapIndexedNotNull { index, value ->
                        value?.let { index to Offset(left + index * stepX, bottomPx - it.coerceIn(0f, 4f) / 4f * plotHeightPx) }
                    }
                    points.zipWithNext().forEach { (previous, next) ->
                        drawLine(
                            color = color,
                            start = previous.second,
                            end = next.second,
                            strokeWidth = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            pathEffect = if (next.first - previous.first > 1) PathEffect.dashPathEffect(floatArrayOf(7.dp.toPx(), 5.dp.toPx())) else null
                        )
                    }
                    points.forEach { (_, point) ->
                        drawCircle(color, radiusPx, point)
                        drawCircle(scheme.surface, 2.dp.toPx(), point)
                    }
                }
                selectedPoint?.let { index ->
                    val value = values.getOrNull(index)
                    if (value != null) {
                        val slot = chartWidth / values.size.coerceAtLeast(1)
                        val x = (slot * index + slot / 2 - 60.dp).coerceIn(0.dp, chartWidth - 120.dp)
                        val pointY = plotBottom - ((value.coerceIn(0f, 4f) / 4f) * plotHeight.value).dp
                        val y = pointY - pointRadius - bubbleGap - 28.dp
                        ChartBubble(
                            moodLabels[value.toInt().coerceIn(0, 4)],
                            Modifier.offset(x = x, y = y)
                        )
                    }
                }
            }
            val labelWidth = chartWidth / values.size.coerceAtLeast(1)
            Row(Modifier.fillMaxWidth()) {
                dateLabels.forEach { label ->
                    Box(Modifier.width(labelWidth), contentAlignment = Alignment.Center) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun FoodCalendar(
    days: List<app.octocon.app.statistics.StatisticsDay>,
    colors: ColorScheme,
    allTime: Boolean = false,
    resetDate: LocalDate? = null
) {
    val today = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
    val firstDate = days.firstOrNull()?.date ?: today
    val lastDate = days.lastOrNull()?.date ?: today
    var displayedMonth by remember(days) {
        mutableStateOf(LocalDate(lastDate.year, lastDate.monthNumber, 1))
    }
    val marked = days.filter { it.mealMarked }.map { it.date }.toSet()
    val weekdayNames = listOf(
        Res.string.statistics_weekday_mon.compose, Res.string.statistics_weekday_tue.compose,
        Res.string.statistics_weekday_wed.compose, Res.string.statistics_weekday_thu.compose,
        Res.string.statistics_weekday_fri.compose, Res.string.statistics_weekday_sat.compose,
        Res.string.statistics_weekday_sun.compose
    )

    if (!allTime && days.size <= 7) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            days.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(weekdayNames[day.date.dayOfWeek.ordinal], style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    FoodDayCell(day.date, day.date in marked, day.date == today, true, colors)
                }
            }
        }
        return
    }

    val visibleDates = if (allTime) {
        val monthEnd = displayedMonth.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1))
        buildList {
            val gridStart = displayedMonth.minus(DatePeriod(days = displayedMonth.dayOfWeek.ordinal))
        val gridEnd = monthEnd.plus(DatePeriod(days = 6 - monthEnd.dayOfWeek.ordinal))
        var date = gridStart
            while (date <= gridEnd) {
                add(date)
                date = date.plus(DatePeriod(days = 1))
            }
        }
    } else {
        val gridStart = firstDate.minus(DatePeriod(days = firstDate.dayOfWeek.ordinal))
        val gridEnd = lastDate.plus(DatePeriod(days = 6 - lastDate.dayOfWeek.ordinal))
        buildList {
            var date = gridStart
            while (date <= gridEnd) {
                add(date)
                date = date.plus(DatePeriod(days = 1))
            }
        }
    }

    if (allTime) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(
                onClick = { displayedMonth = displayedMonth.minus(DatePeriod(months = 1)) },
                enabled = displayedMonth > LocalDate(firstDate.year, firstDate.monthNumber, 1)
            ) { Text("‹") }
            Text(monthName(displayedMonth.monthNumber) + " " + displayedMonth.year, style = MaterialTheme.typography.titleSmall)
            TextButton(
                onClick = { displayedMonth = displayedMonth.plus(DatePeriod(months = 1)) },
                enabled = displayedMonth.year < today.year || displayedMonth.monthNumber < today.monthNumber
            ) { Text("›") }
        }
    } else {
        val monthTitle = monthName(firstDate.monthNumber) +
            if (firstDate.monthNumber != lastDate.monthNumber || firstDate.year != lastDate.year)
                " – " + monthName(lastDate.monthNumber) else ""
        Text(monthTitle, style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
    }

    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.padding(bottom = 8.dp)) {
        weekdayNames.forEach {
            Text(it, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
    visibleDates.chunked(7).forEach { week ->
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
            week.forEach { date ->
                val withinPeriod = date >= firstDate && date <= lastDate && (resetDate == null || date >= resetDate)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    FoodDayCell(date, date in marked, date == today, withinPeriod, colors)
                }
            }
            repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun FoodDayCell(
    date: LocalDate,
    marked: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    colors: ColorScheme
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(CircleShape)
            .background(if (marked && enabled) colors.primary else colors.surfaceContainerHigh)
            .then(if (isToday) Modifier.border(2.dp, colors.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            date.dayOfMonth.toString(),
            style = MaterialTheme.typography.labelMedium,
            color = when {
                !enabled -> colors.onSurface.copy(alpha = 0.3f)
                marked -> colors.onPrimary
                else -> colors.onSurfaceVariant
            },
            fontWeight = if (marked && enabled) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun monthName(month: Int): String = when (month) {
    1 -> Res.string.statistics_month_jan.compose
    2 -> Res.string.statistics_month_feb.compose
    3 -> Res.string.statistics_month_mar.compose
    4 -> Res.string.statistics_month_apr.compose
    5 -> Res.string.statistics_month_may.compose
    6 -> Res.string.statistics_month_jun.compose
    7 -> Res.string.statistics_month_jul.compose
    8 -> Res.string.statistics_month_aug.compose
    9 -> Res.string.statistics_month_sep.compose
    10 -> Res.string.statistics_month_oct.compose
    11 -> Res.string.statistics_month_nov.compose
    else -> Res.string.statistics_month_dec.compose
}

@Composable
private fun StatisticsCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun AlterAvatarBadge(alter: MyAlter?, name: String, size: androidx.compose.ui.unit.Dp, avatarCache: Map<String, ImageBitmap>) {
    val localUrl = alter?.avatarUrl?.takeIf { it.startsWith("file://") }
    val localAvatar = localUrl?.let { avatarCache[it] }
    val background = alter?.color?.let(::parseAlterColor) ?: MaterialTheme.colorScheme.primaryContainer
    Box(Modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        when {
            localAvatar != null -> Image(
                bitmap = localAvatar!!,
                contentDescription = name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            !alter?.avatarUrl.isNullOrBlank() && alter?.avatarUrl?.startsWith("http") == true -> KamelImage(
                { asyncPainterResource(alter.avatarUrl!!) },
                contentDescription = name,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                onLoading = { Text(name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold) },
                onFailure = { Text(name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold) }
            )
            else -> Text(name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.4f).sp)
        }
    }
}

@Composable
private fun formatDuration(millis: Long): String {
    val minutes = millis / 60_000
    return "${minutes / 60}${Res.string.statistics_hours_short.compose} ${minutes % 60}${Res.string.statistics_minutes_short.compose}"
}

@Composable
private fun formatShortDate(date: kotlinx.datetime.LocalDate): String =
    date.dayOfMonth.toString() + " " + monthName(date.monthNumber)

@Composable
private fun formatFullDate(date: LocalDate): String =
    date.dayOfMonth.toString() + " " + monthName(date.monthNumber) + " " + date.year

private fun parseAlterColor(raw: String): Color {
    val value = raw.removePrefix("#").toLongOrNull(16) ?: return Color.Gray
    return when (raw.removePrefix("#").length) {
        6 -> Color(0xFF000000L or value)
        8 -> Color(value)
        else -> Color.Gray
    }
}
