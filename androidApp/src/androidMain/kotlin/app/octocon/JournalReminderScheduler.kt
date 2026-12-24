package app.octocon

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver as AndroidBroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.octocon.app.api.model.GlobalJournalEntry
import app.octocon.app.utils.globalSerializer
import app.octocon.util.createSharedPreferences
import app.octocon.util.getSavedSettings
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import java.io.File

internal object JournalReminderScheduler {
  const val ACTION_OPEN_JOURNAL_ENTRY = "app.octocon.action.OPEN_JOURNAL_ENTRY"
  const val ACTION_REMINDER_CLEARED = "app.octocon.action.JOURNAL_REMINDER_CLEARED"
  const val EXTRA_ENTRY_ID = "journal_entry_id"
  const val EXTRA_TRIGGER_AT = "journal_reminder_trigger_at"

  private const val ACTION_ALARM = "app.octocon.action.JOURNAL_REMINDER_ALARM"
  private const val CHANNEL_ID = "local_journal_reminders"
  private const val JOURNAL_FILE = "octocon-local-journal.json"
  private const val MAX_NOTIFICATION_TEXT = 3500

  fun areNotificationsEnabled(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return false
    if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel = context.getSystemService(NotificationManager::class.java)
        .getNotificationChannel(CHANNEL_ID)
      if (channel?.importance == NotificationManager.IMPORTANCE_NONE) return false
    }
    return true
  }

  fun canScheduleExactAlarms(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
      context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

  fun schedule(context: Context, entryID: String, triggerAtMillis: Long, exact: Boolean): Boolean {
    if (!areNotificationsEnabled(context)) return false
    val alarmManager = context.getSystemService(AlarmManager::class.java)
    if (exact && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
      return false
    }
    return runCatching {
      val pendingIntent = alarmPendingIntent(context, entryID, triggerAtMillis)
      val trigger = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L)
      if (exact) {
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
      } else {
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pendingIntent)
      }
      true
    }.onFailure { Log.e("CipraconReminder", "Unable to schedule journal reminder", it) }
      .getOrDefault(false)
  }

  fun cancel(context: Context, entryID: String) {
    runCatching {
      val alarmManager = context.getSystemService(AlarmManager::class.java)
      val pendingIntent = alarmPendingIntent(context, entryID, 0L)
      alarmManager.cancel(pendingIntent)
      pendingIntent.cancel()
      NotificationManagerCompat.from(context).cancel(entryID, 0)
    }.onFailure { Log.e("CipraconReminder", "Unable to cancel journal reminder", it) }
  }

  fun rescheduleAll(context: Context) {
    if (!areNotificationsEnabled(context)) return
    val entries = readEntries(context) ?: return
    val exact = canScheduleExactAlarms(context)
    entries.forEach { entry ->
      val triggerAt = entry.reminderAt ?: return@forEach
      schedule(context, entry.id, triggerAt, exact)
    }
  }

  fun deliver(context: Context, entryID: String, expectedTriggerAt: Long) {
    val entries = readEntries(context) ?: return
    val entry = entries.firstOrNull { it.id == entryID } ?: return
    if (entry.reminderAt == null || entry.reminderAt != expectedTriggerAt) return

    // Clear the one-shot reminder before notifying, so it cannot fire twice.
    val updated = entries.map { if (it.id == entryID) it.copy(reminderAt = null) else it }
    writeEntries(context, updated)

    if (areNotificationsEnabled(context)) {
      createChannel(context)
      val stealthMode = runCatching {
        getSavedSettings(createSharedPreferences(context)).stealthModeEnabled
      }.getOrDefault(true)

      val fullText = if (stealthMode) {
        context.getString(R.string.journal_reminder_private)
      } else {
        plainText(entry.content.orEmpty()).ifBlank {
          context.getString(R.string.journal_reminder_empty_body)
        }
      }
      val title = if (stealthMode) {
        context.getString(R.string.app_name)
      } else {
        entry.title.ifBlank { context.getString(R.string.journal_reminder_title) }
      }
      val preview = if (stealthMode) {
        context.getString(R.string.journal_reminder_private)
      } else {
        fullText.take(160).let { if (fullText.length > 160) "$it…" else it }
      }

      val openIntent = Intent(context, MainActivity::class.java).apply {
        action = ACTION_OPEN_JOURNAL_ENTRY
        data = Uri.parse("cipracon://open-journal/${Uri.encode(entryID)}")
        putExtra(EXTRA_ENTRY_ID, entryID)
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
      }
      val contentIntent = PendingIntent.getActivity(
        context,
        0,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val publicNotification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_name)
        .setContentTitle(context.getString(R.string.app_name))
        .setContentText(context.getString(R.string.journal_reminder_private))
        .setAutoCancel(true)
        .build()

      val notification = NotificationCompat.Builder(context, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_name)
        .setContentTitle(title)
        .setContentText(preview)
        .setStyle(NotificationCompat.BigTextStyle().bigText(fullText.take(MAX_NOTIFICATION_TEXT)))
        .setContentIntent(contentIntent)
        .setAutoCancel(true)
        .setOnlyAlertOnce(true)
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(publicNotification)
        .build()

      try {
        NotificationManagerCompat.from(context).notify(entryID, 0, notification)
      } catch (error: SecurityException) {
        Log.w("CipraconReminder", "Notification permission is not available", error)
      }
    }

    context.sendBroadcast(
      Intent(ACTION_REMINDER_CLEARED)
        .setPackage(context.packageName)
        .putExtra(EXTRA_ENTRY_ID, entryID)
    )
  }

  private fun alarmPendingIntent(context: Context, entryID: String, triggerAtMillis: Long): PendingIntent {
    val intent = Intent(context, JournalReminderReceiver::class.java).apply {
      action = ACTION_ALARM
      data = Uri.parse("cipracon://journal-reminder/${Uri.encode(entryID)}")
      putExtra(EXTRA_ENTRY_ID, entryID)
      putExtra(EXTRA_TRIGGER_AT, triggerAtMillis)
    }
    return PendingIntent.getBroadcast(
      context,
      0,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
  }

  private fun createChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val channel = NotificationChannel(
      CHANNEL_ID,
      context.getString(R.string.journal_reminders_channel),
      NotificationManager.IMPORTANCE_DEFAULT
    ).apply {
      description = context.getString(R.string.journal_reminders_channel_description)
      lockscreenVisibility = Notification.VISIBILITY_PRIVATE
      setShowBadge(false)
    }
    context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
  }

  private fun plainText(markdown: String): String {
    return markdown
      .replace(Regex("!\\[([^]]*)\\]\\([^)]*\\)"), "$1")
      .replace(Regex("\\[([^]]+)\\]\\([^)]*\\)"), "$1")
      .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
      .replace(Regex("(?m)^\\s*>\\s?"), "")
      .replace(Regex("(?m)^\\s*[-*+]\\s+"), "")
      .replace(Regex("[*_~\u0060]+"), "")
      .replace(Regex("\\s+"), " ")
      .trim()
      .take(MAX_NOTIFICATION_TEXT)
  }

  private fun readEntries(context: Context): List<GlobalJournalEntry>? {
    val file = File(context.filesDir, JOURNAL_FILE)
    if (!file.isFile) return null
    return runCatching {
      globalSerializer.decodeFromString<List<GlobalJournalEntry>>(file.readText())
    }.onFailure {
      Log.e("CipraconReminder", "Unable to read local journal file", it)
    }.getOrNull()
  }

  private fun writeEntries(context: Context, entries: List<GlobalJournalEntry>) {
    val file = File(context.filesDir, JOURNAL_FILE)
    val temporary = File(context.filesDir, "$JOURNAL_FILE.reminder-tmp")
    runCatching {
      temporary.writeText(globalSerializer.encodeToString(entries))
      if (!temporary.renameTo(file)) {
        temporary.copyTo(file, overwrite = true)
        temporary.delete()
      }
    }.onFailure {
      temporary.delete()
      Log.e("CipraconReminder", "Unable to update local journal reminders", it)
    }
  }
}

class JournalReminderReceiver : AndroidBroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val entryID = intent.getStringExtra(JournalReminderScheduler.EXTRA_ENTRY_ID) ?: return
    val triggerAt = intent.getLongExtra(JournalReminderScheduler.EXTRA_TRIGGER_AT, -1L)
    if (triggerAt < 0L) return
    val pendingResult = goAsync()
    Thread {
      try {
        JournalReminderScheduler.deliver(context.applicationContext, entryID, triggerAt)
      } catch (error: Throwable) {
        Log.e("CipraconReminder", "Journal reminder delivery failed", error)
      } finally {
        pendingResult.finish()
      }
    }.start()
  }
}

class JournalReminderRescheduleReceiver : AndroidBroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val pendingResult = goAsync()
    Thread {
      try {
        JournalReminderScheduler.rescheduleAll(context.applicationContext)
      } catch (error: Throwable) {
        Log.e("CipraconReminder", "Unable to restore journal reminders", error)
      } finally {
        pendingResult.finish()
      }
    }.start()
  }
}
