package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.octocon.app.api.model.GlobalJournalEntry
import app.octocon.app.api.model.MyAlter
import app.octocon.app.api.model.MyFront
import app.octocon.app.statistics.StatisticsCalculator
import app.octocon.app.statistics.StatisticsPeriod
import app.octocon.app.statistics.StatisticsResult
import app.octocon.app.utils.globalSerializer
import app.octocon.app.utils.loadLocalAvatarImage
import app.octocon.app.utils.compose
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.statistics_title
import octoconapp.shared.generated.resources.statistics_back
import octoconapp.shared.generated.resources.statistics_period_7_days
import octoconapp.shared.generated.resources.statistics_period_30_days
import octoconapp.shared.generated.resources.statistics_period_all_time
import octoconapp.shared.generated.resources.statistics_loading
import octoconapp.shared.generated.resources.statistics_no_data
import octoconapp.shared.generated.resources.statistics_front_time
import octoconapp.shared.generated.resources.statistics_simultaneous_note
import octoconapp.shared.generated.resources.statistics_messages
import octoconapp.shared.generated.resources.statistics_by_alter
import octoconapp.shared.generated.resources.statistics_most_active_chats
import octoconapp.shared.generated.resources.statistics_overall_state
import octoconapp.shared.generated.resources.statistics_most_frequent_state
import octoconapp.shared.generated.resources.statistics_food
import octoconapp.shared.generated.resources.statistics_meal_days
import octoconapp.shared.generated.resources.statistics_top_alters
import octoconapp.shared.generated.resources.statistics_deleted_alter
import octoconapp.shared.generated.resources.statistics_top_front_time
import octoconapp.shared.generated.resources.statistics_top_messages
import octoconapp.shared.generated.resources.statistics_top_journal
import octoconapp.shared.generated.resources.statistics_show_all
import octoconapp.shared.generated.resources.statistics_show_top_five
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import io.kamel.image.KamelImage
import io.kamel.image.asyncPainterResource
import kotlin.math.atan2
import kotlin.math.PI
import kotlin.time.Clock

private enum class TopAlterMetric { FRONT_TIME, MESSAGES, JOURNAL_ENTRIES }

private data class StatisticsSnapshot(
  val result: StatisticsResult,
  val alters: List<MyAlter>,
  val chats: Map<String, String>
)

@Composable
fun StatisticsScreen(
  component: app.octocon.app.ui.model.main.hometabs.FrontHistoryComponent,
  onBack: () -> Unit
) {
  var period by remember { mutableStateOf(StatisticsPeriod.SEVEN_DAYS) }
  var snapshot by remember { mutableStateOf<StatisticsSnapshot?>(null) }
  var loading by remember { mutableStateOf(true) }
  var selectedAlterId by remember { mutableStateOf<Int?>(null) }
  var topMetric by remember { mutableStateOf(TopAlterMetric.FRONT_TIME) }
  var showAllTopAlters by remember { mutableStateOf(false) }

  LaunchedEffect(period) {
    loading = true
    snapshot = withContext(Dispatchers.IO) {
      val fronts = component.platformUtilities.readLocalData("octocon-local-fronts.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<MyFront>>(it) }.getOrNull() }
        .orEmpty()
      val journals = component.platformUtilities.readLocalData("octocon-local-journal.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<GlobalJournalEntry>>(it) }.getOrNull() }
        .orEmpty()
      val alters = component.platformUtilities.readLocalData("octocon-local-alters.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<MyAlter>>(it) }.getOrNull() }
        .orEmpty()
      component.localChatStore.load(reason = "statistics")
      val messages = component.localChatStore.messages.value
      val chats = component.localChatStore.chats.value.associate { it.id to it.title }
      val result = withContext(Dispatchers.Default) {
        StatisticsCalculator.calculate(
          fronts = fronts,
          messages = messages,
          journals = journals,
          period = period,
          now = Clock.System.now(),
          zone = TimeZone.currentSystemDefault()
        )
      }
      StatisticsSnapshot(result, alters, chats)
    }
    selectedAlterId = snapshot?.result?.frontMillisByAlter?.maxByOrNull { it.value }?.key
    loading = false
  }

  val data = snapshot
  val colors = MaterialTheme.colorScheme
  Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = Res.string.statistics_back.compose) }
      Text(Res.string.statistics_title.compose, style = MaterialTheme.typography.headlineSmall)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf(StatisticsPeriod.SEVEN_DAYS, StatisticsPeriod.THIRTY_DAYS, StatisticsPeriod.ALL_TIME).forEach { item ->
        FilterChip(
          selected = period == item,
          onClick = { period = item },
          label = { Text(when (item) {
            StatisticsPeriod.SEVEN_DAYS -> Res.string.statistics_period_7_days.compose
            StatisticsPeriod.THIRTY_DAYS -> Res.string.statistics_period_30_days.compose
            StatisticsPeriod.ALL_TIME -> Res.string.statistics_period_all_time.compose
          }) }
        )
      }
    }
    Spacer(Modifier.height(12.dp))
    if (loading) {
      Text(Res.string.statistics_loading.compose, color = colors.onSurfaceVariant)
    } else if (data == null) {
      Text(Res.string.statistics_no_data.compose)
    } else {
      val result = data.result
      val alterMap = data.alters.associateBy { it.id }
      val periodStartMillis = result.startDate.atStartOfDayIn(TimeZone.currentSystemDefault()).toEpochMilliseconds()
      val elapsedPeriodMillis = (Clock.System.now().toEpochMilliseconds() - periodStartMillis).coerceAtLeast(1L)
      StatisticsCard(Res.string.statistics_front_time.compose) {
        if (result.frontMillisByAlter.isEmpty()) {
          Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
        } else {
          Row(verticalAlignment = Alignment.CenterVertically) {
            FrontDonut(values = result.frontMillisByAlter, onSelected = { selectedAlterId = it }, modifier = Modifier.size(164.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              val selected = selectedAlterId?.let { id -> result.frontMillisByAlter[id]?.let { id to it } }
              if (selected != null) {
                val alter = alterMap[selected.first]
                Text(
                  alter?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose,
                  style = MaterialTheme.typography.titleMedium
                )
                Text(formatDuration(selected.second), style = MaterialTheme.typography.headlineSmall)
                Text(
                  "${(selected.second * 100 / elapsedPeriodMillis).coerceAtMost(Int.MAX_VALUE.toLong())}%",
                  style = MaterialTheme.typography.bodyLarge,
                  color = colors.onSurfaceVariant
                )
              }
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            result.frontMillisByAlter.entries.sortedByDescending { it.value }.forEach { entry ->
              val alter = alterMap[entry.key]
              val name = alter?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose
              FilterChip(
                selected = selectedAlterId == entry.key,
                onClick = { selectedAlterId = entry.key },
                label = {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AlterAvatarBadge(alter = alter, name = name, size = 24.dp)
                    Text(name)
                  }
                }
              )
            }
          }
          Text(Res.string.statistics_simultaneous_note.compose, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
          DailyBars(result.days.map { it.frontMillisByAlter.values.sum().toFloat() }, colors.primary)
        }
      }

      StatisticsCard(Res.string.statistics_messages.compose) {
        if (result.totalMessages == 0) Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
        else {
          Text(result.totalMessages.toString(), style = MaterialTheme.typography.headlineMedium)
          DailyBars(result.days.map { it.messageCount.toFloat() }, colors.secondary)
          Text(Res.string.statistics_by_alter.compose, style = MaterialTheme.typography.titleSmall)
          result.messagesByAlter.entries.sortedByDescending { it.value }.take(5).forEach { (id, count) ->
            Text("${alterMap[id]?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose}: $count")
          }
          Text(Res.string.statistics_most_active_chats.compose, style = MaterialTheme.typography.titleSmall)
          result.messagesByChat.entries.sortedByDescending { it.value }.take(5).forEach { (id, count) ->
            Text("${data.chats[id]?.takeIf { it.isNotBlank() } ?: id}: $count")
          }
        }
      }

      StatisticsCard(Res.string.statistics_overall_state.compose) {
        if (result.moodByDay.isEmpty()) Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
        else {
          DailyBars(result.days.map { (it.moodAverage ?: 0.0).toFloat() }, colors.tertiary)
          Text("${Res.string.statistics_most_frequent_state.compose}: ${result.mostFrequentMood?.let { it + 1 } ?: "—"}")
        }
      }

      StatisticsCard(Res.string.statistics_food.compose) {
        if (result.mealDays.isEmpty()) Text(Res.string.statistics_no_data.compose, color = colors.onSurfaceVariant)
        else Text("${Res.string.statistics_meal_days.compose}: ${result.mealDays.size} / ${result.days.size}")
        if (result.mealDays.isNotEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            result.days.takeLast(30).forEach { day ->
              Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Canvas(Modifier.size(14.dp)) {
                  drawCircle(if (day.mealMarked) colors.primary else colors.surfaceVariant)
                }
                Text(
                  day.date.dayOfMonth.toString(),
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.onSurfaceVariant
                )
              }
            }
          }
        }
      }

      // Low-priority block is deliberately last.
      StatisticsCard(Res.string.statistics_top_alters.compose) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          FilterChip(selected = topMetric == TopAlterMetric.FRONT_TIME, onClick = { topMetric = TopAlterMetric.FRONT_TIME; showAllTopAlters = false }, label = { Text(Res.string.statistics_top_front_time.compose) })
          FilterChip(selected = topMetric == TopAlterMetric.MESSAGES, onClick = { topMetric = TopAlterMetric.MESSAGES; showAllTopAlters = false }, label = { Text(Res.string.statistics_top_messages.compose) })
          FilterChip(selected = topMetric == TopAlterMetric.JOURNAL_ENTRIES, onClick = { topMetric = TopAlterMetric.JOURNAL_ENTRIES; showAllTopAlters = false }, label = { Text(Res.string.statistics_top_journal.compose) })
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
            val alter = alterMap[entry.first]
            val name = alter?.name?.takeIf { it.isNotBlank() } ?: Res.string.statistics_deleted_alter.compose
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              AlterAvatarBadge(alter = alter, name = name, size = 34.dp)
              Column {
                Text("${index + 1}. $name")
                Text(
                  when (topMetric) {
                    TopAlterMetric.FRONT_TIME -> formatDuration(entry.second.toLong())
                    else -> entry.second
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = colors.onSurfaceVariant
                )
              }
            }
          }
          if (ranked.size > 5) {
            TextButton(onClick = { showAllTopAlters = !showAllTopAlters }) {
              Text(if (showAllTopAlters) Res.string.statistics_show_top_five.compose else Res.string.statistics_show_all.compose)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AlterAvatarBadge(alter: MyAlter?, name: String, size: androidx.compose.ui.unit.Dp) {
  val localUrl = alter?.avatarUrl?.takeIf { it.startsWith("file://") }
  val localAvatar by produceState<ImageBitmap?>(initialValue = null, localUrl) {
    value = localUrl?.let { loadLocalAvatarImage(it) }
  }
  val background = alter?.color?.let(::parseAlterColor) ?: MaterialTheme.colorScheme.primaryContainer
  Box(
    Modifier.size(size).clip(CircleShape).background(background),
    contentAlignment = Alignment.Center
  ) {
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
        onLoading = { Text(name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer) },
        onFailure = { Text(name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer) }
      )
      else -> Text(name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
  }
}

@Composable
private fun StatisticsCard(title: String, content: @Composable () -> Unit) {
  Card(
    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
  ) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text(title, style = MaterialTheme.typography.titleMedium)
      content()
    }
  }
}

@Composable
private fun FrontDonut(
  values: Map<Int, Long>,
  onSelected: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  var rotation by remember { mutableStateOf(0f) }
  var previousDragAngle by remember { mutableStateOf<Float?>(null) }
  val orderedEntries = remember(values) { values.entries.sortedByDescending { it.value } }
  val palette = listOf(
    MaterialTheme.colorScheme.primary,
    MaterialTheme.colorScheme.secondary,
    MaterialTheme.colorScheme.tertiary,
    MaterialTheme.colorScheme.error,
    MaterialTheme.colorScheme.primaryContainer
  )
  val holeColor = MaterialTheme.colorScheme.surfaceContainerLow
  Canvas(
    modifier
      .pointerInput(values) {
        detectDragGestures(
          onDragStart = { point ->
            val dx = point.x - size.width / 2f
            val dy = point.y - size.height / 2f
            previousDragAngle = atan2(dy, dx) * 180f / PI.toFloat()
          },
          onDragEnd = { previousDragAngle = null },
          onDragCancel = { previousDragAngle = null }
        ) { change, _ ->
          change.consume()
          val dx = change.position.x - size.width / 2f
          val dy = change.position.y - size.height / 2f
          val currentAngle = atan2(dy, dx) * 180f / PI.toFloat()
          previousDragAngle?.let { previous ->
            var delta = currentAngle - previous
            if (delta > 180f) delta -= 360f
            if (delta < -180f) delta += 360f
            rotation = (rotation + delta) % 360f
          }
          previousDragAngle = currentAngle
        }
      }
      .pointerInput(values) {
        detectTapGestures { point ->
          val dx = point.x - size.width / 2f
          val dy = point.y - size.height / 2f
          val radius = kotlin.math.sqrt(dx * dx + dy * dy)
          val outer = minOf(size.width, size.height) * 0.5f
          val inner = outer - minOf(size.width, size.height) * 0.17f
          if (radius in inner..outer) {
            val pointerAngle = ((atan2(dy, dx) * 180f / PI.toFloat()) + 360f) % 360f
            val relative = (pointerAngle - (-90f + rotation) + 360f) % 360f
            val total = orderedEntries.sumOf { it.value }.toFloat()
            var accumulated = 0f
            orderedEntries.forEach { entry ->
              val sweep = if (total > 0f) entry.value / total * 360f else 0f
              if (relative >= accumulated && relative < accumulated + sweep) {
                onSelected(entry.key)
                return@detectTapGestures
              }
              accumulated += sweep
            }
          }
        }
      }
  ) {
    val total = values.values.sum().toFloat()
    if (total <= 0f) return@Canvas
    val stroke = size.minDimension * 0.17f
    var angle = -90f + rotation
    orderedEntries.forEachIndexed { index, entry ->
      val sweep = entry.value / total * 360f
      drawArc(
        color = palette[index % palette.size],
        startAngle = angle,
        sweepAngle = (sweep - 2f).coerceAtLeast(0.5f),
        useCenter = false,
        style = Stroke(width = stroke, cap = StrokeCap.Butt)
      )
      angle += sweep
    }
    drawCircle(color = holeColor, radius = size.minDimension * 0.31f)
  }
}

@Composable
private fun DailyBars(values: List<Float>, color: Color) {
  Canvas(Modifier.fillMaxWidth().height(100.dp)) {
    if (values.isEmpty()) return@Canvas
    val max = values.maxOrNull()?.coerceAtLeast(1f) ?: 1f
    val slot = size.width / values.size
    values.forEachIndexed { index, value ->
      val barHeight = (value / max) * size.height
      drawRoundRect(
        color = color,
        topLeft = Offset(index * slot + slot * 0.18f, size.height - barHeight),
        size = androidx.compose.ui.geometry.Size(slot * 0.64f, barHeight),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(slot * 0.2f)
      )
    }
  }
}

private fun formatDuration(millis: Long): String {
  val minutes = millis / 60_000
  return "${minutes / 60}h ${minutes % 60}m"
}

private fun parseAlterColor(raw: String): Color {
  val value = raw.removePrefix("#").toLongOrNull(16) ?: return Color.Gray
  return when (raw.removePrefix("#").length) {
    6 -> Color(0xFF000000L or value)
    8 -> Color(value)
    else -> Color.Gray
  }
}
