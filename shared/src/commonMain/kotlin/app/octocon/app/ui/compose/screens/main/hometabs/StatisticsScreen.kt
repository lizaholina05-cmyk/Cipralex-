package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.datetime.TimeZone
import kotlin.time.Clock

private data class StatisticsSnapshot(
  val result: StatisticsResult,
  val alters: List<MyAlter>,
  val chats: Map<String, String>
)

@Composable
fun StatisticsScreen(
  component: app.octocon.app.ui.model.main.hometabs.JournalComponent,
  onBack: () -> Unit
) {
  var period by remember { mutableStateOf(StatisticsPeriod.SEVEN_DAYS) }
  var snapshot by remember { mutableStateOf<StatisticsSnapshot?>(null) }
  var loading by remember { mutableStateOf(true) }
  var selectedAlterId by remember { mutableStateOf<Int?>(null) }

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
      IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, contentDescription = "Back") }
      Text("Statistics", style = MaterialTheme.typography.headlineSmall)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      listOf(StatisticsPeriod.SEVEN_DAYS, StatisticsPeriod.THIRTY_DAYS, StatisticsPeriod.ALL_TIME).forEach { item ->
        FilterChip(
          selected = period == item,
          onClick = { period = item },
          label = { Text(when (item) {
            StatisticsPeriod.SEVEN_DAYS -> "7 days"
            StatisticsPeriod.THIRTY_DAYS -> "30 days"
            StatisticsPeriod.ALL_TIME -> "All time"
          }) }
        )
      }
    }
    Spacer(Modifier.height(12.dp))
    if (loading) {
      Text("Loading…", color = colors.onSurfaceVariant)
    } else if (data == null) {
      Text("No data yet")
    } else {
      val result = data.result
      val alterMap = data.alters.associateBy { it.id }
      val frontTotal = result.frontMillisByAlter.values.sum()
      StatisticsCard("Front time") {
        if (result.frontMillisByAlter.isEmpty()) {
          Text("No data yet", color = colors.onSurfaceVariant)
        } else {
          Row(verticalAlignment = Alignment.CenterVertically) {
            FrontDonut(values = result.frontMillisByAlter, modifier = Modifier.size(164.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              val selected = selectedAlterId?.let { id -> result.frontMillisByAlter[id]?.let { id to it } }
              if (selected != null) {
                val alter = alterMap[selected.first]
                Text(alter?.name?.takeIf { it.isNotBlank() } ?: "Deleted alter")
                Text(formatDuration(selected.second), style = MaterialTheme.typography.titleLarge)
                Text("${if (frontTotal == 0L) 0 else (selected.second * 100 / frontTotal)}%")
              }
              result.frontMillisByAlter.entries.sortedByDescending { it.value }.forEach { entry ->
                val alter = alterMap[entry.key]
                FilterChip(
                  selected = selectedAlterId == entry.key,
                  onClick = { selectedAlterId = entry.key },
                  label = { Text(alter?.name?.takeIf { it.isNotBlank() } ?: "Deleted alter") }
                )
              }
            }
          }
          Text("The total may exceed 100% when alters front simultaneously.", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
          DailyBars(result.days.map { it.frontMillisByAlter.values.sum().toFloat() }, colors.primary)
        }
      }

      StatisticsCard("Messages") {
        if (result.totalMessages == 0) Text("No data yet", color = colors.onSurfaceVariant)
        else {
          Text(result.totalMessages.toString(), style = MaterialTheme.typography.headlineMedium)
          DailyBars(result.days.map { it.messageCount.toFloat() }, colors.secondary)
          Text("By alter", style = MaterialTheme.typography.titleSmall)
          result.messagesByAlter.entries.sortedByDescending { it.value }.forEach { (id, count) ->
            Text("${alterMap[id]?.name?.takeIf { it.isNotBlank() } ?: "Deleted alter"}: $count")
          }
          Text("Most active chats", style = MaterialTheme.typography.titleSmall)
          result.messagesByChat.entries.sortedByDescending { it.value }.take(5).forEach { (id, count) ->
            Text("${data.chats[id]?.takeIf { it.isNotBlank() } ?: id}: $count")
          }
        }
      }

      StatisticsCard("Overall state") {
        if (result.moodByDay.isEmpty()) Text("No data yet", color = colors.onSurfaceVariant)
        else {
          DailyBars(result.days.map { (it.moodAverage ?: 0.0).toFloat() }, colors.tertiary)
          Text("Most frequent state: ${result.mostFrequentMood?.let { it + 1 } ?: "—"}")
        }
      }

      StatisticsCard("Food") {
        if (result.mealDays.isEmpty()) Text("No data yet", color = colors.onSurfaceVariant)
        else Text("Marked ${result.mealDays.size} days out of ${result.days.size}")
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          result.days.takeLast(14).forEach { day ->
            Canvas(Modifier.size(14.dp)) {
              drawCircle(if (day.mealMarked) colors.primary else colors.surfaceVariant)
            }
          }
        }
      }

      // Low-priority block is deliberately last.
      StatisticsCard("Top alters") {
        if (result.frontMillisByAlter.isEmpty() && result.messagesByAlter.isEmpty()) {
          Text("No data yet", color = colors.onSurfaceVariant)
        } else {
          result.frontMillisByAlter.entries.sortedByDescending { it.value }.take(5).forEachIndexed { index, entry ->
            Text("${index + 1}. ${alterMap[entry.key]?.name?.takeIf { it.isNotBlank() } ?: "Deleted alter"} — ${formatDuration(entry.value)}")
          }
        }
      }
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
private fun FrontDonut(values: Map<Int, Long>, modifier: Modifier = Modifier) {
  val palette = listOf(
    MaterialTheme.colorScheme.primary,
    MaterialTheme.colorScheme.secondary,
    MaterialTheme.colorScheme.tertiary,
    MaterialTheme.colorScheme.error,
    MaterialTheme.colorScheme.primaryContainer
  )
  val holeColor = MaterialTheme.colorScheme.surfaceContainerLow
  Canvas(modifier) {
    val total = values.values.sum().toFloat()
    if (total <= 0f) return@Canvas
    val stroke = size.minDimension * 0.17f
    var angle = -90f
    values.entries.sortedByDescending { it.value }.forEachIndexed { index, entry ->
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
