package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.octocon.app.api.model.ChatEntity
import app.octocon.app.api.model.ChatType
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.ui.model.interfaces.ApiInterface
import app.octocon.app.ui.model.main.hometabs.LocalChatStore
import app.octocon.app.utils.PlatformUtilities
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LocalChatsScreen(api: ApiInterface, platform: PlatformUtilities) {
  val store = remember { LocalChatStore(platform) }
  val chats by store.chats.collectAsState()
  val messages by store.messages.collectAsState()
  val alters = api.alters.collectAsState().value.ensureData
  val scope = rememberCoroutineScope()
  var active by remember { mutableStateOf<ChatEntity?>(null) }
  var query by remember { mutableStateOf("") }
  var debouncedQuery by remember { mutableStateOf("") }
  var createMenu by remember { mutableStateOf(false) }
  var picker by remember { mutableStateOf(false) }
  var groupDialog by remember { mutableStateOf(false) }
  var groupName by remember { mutableStateOf("") }
  var groupQuery by remember { mutableStateOf("") }
  var members by remember { mutableStateOf(setOf<Int>()) }
  var sender by remember { mutableIntStateOf(0) }
  var senderDialog by remember { mutableStateOf(false) }
  var draft by remember { mutableStateOf("") }
  var reply by remember { mutableStateOf<String?>(null) }
  var editing by remember { mutableStateOf<MessageEntity?>(null) }
  var editDraft by remember { mutableStateOf("") }
  var messageQuery by remember { mutableStateOf("") }
  var showMessageSearch by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) { store.load() }
  LaunchedEffect(query) { delay(180); debouncedQuery = query }
  LaunchedEffect(alters) { if (sender == 0) sender = alters.firstOrNull()?.id ?: 0 }

  if (active == null) {
    Scaffold(topBar = { TopAppBar(title = { Text("Чаты") }, actions = {
      TextButton(onClick = { createMenu = true }) { Text("＋") }
    }) }) { pad ->
      Column(Modifier.fillMaxSize().padding(pad)) {
        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(12.dp),
          placeholder = { Text("Поиск чатов") }, singleLine = true)
        val rows = chats.filter { it.title.contains(debouncedQuery, true) ||
          messages.lastOrNull { m -> m.chatId == it.id }?.text?.contains(query, true) == true
        }.sortedWith(compareByDescending<ChatEntity> { it.type == ChatType.GENERAL || it.isPinned }
          .thenByDescending { it.lastMessageAt })
        if (rows.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("Чатов пока нет", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn {
          items(rows, key = { it.id }) { chat ->
            val last = messages.lastOrNull { it.chatId == chat.id }
            val unread = messages.count { it.chatId == chat.id && it.createdAt > chat.lastOpenedAt }
            Row(Modifier.fillMaxWidth().clickable {
              active = chat
              scope.launch { store.markOpened(chat.id) }
            }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
              Avatar(chat.title, Modifier.size(52.dp)); Spacer(Modifier.width(12.dp))
              Column(Modifier.weight(1f)) {
                Text(chat.title, fontWeight = FontWeight.SemiBold)
                Text(last?.let { "${it.senderName}: ${it.text}" } ?: "Нет сообщений",
                  maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Column(horizontalAlignment = Alignment.End) {
                Text(last?.let { clock(it.createdAt) }.orEmpty(), style = MaterialTheme.typography.labelSmall)
                if (unread > 0) Badge { Text(unread.toString()) }
              }
            }
          }
        }
      }
    }
  } else {
    val chat = active!!
    val rows = messages.filter { it.chatId == chat.id &&
      (messageQuery.isBlank() || it.text.contains(messageQuery, true)) }
    Scaffold(
      topBar = { TopAppBar(
        title = { Row(verticalAlignment = Alignment.CenterVertically) {
          Avatar(chat.title, Modifier.size(36.dp)); Spacer(Modifier.width(8.dp)); Text(chat.title)
        } },
        navigationIcon = { TextButton(onClick = { active = null; messageQuery = "" }) { Text("‹") } },
        actions = { TextButton(onClick = { showMessageSearch = !showMessageSearch; messageQuery = "" }) { Text("⌕") } }
      ) },
      bottomBar = {
        Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(8.dp)) {
          if (reply != null) TextButton(onClick = { reply = null }) { Text("Ответ выбран · отменить") }
          Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { senderDialog = true }) {
              Text(alters.firstOrNull { it.id == sender }?.name ?: "Отправитель")
            }
            OutlinedTextField(draft, { draft = it }, Modifier.weight(1f), placeholder = { Text("Сообщение") })
            TextButton(onClick = {
              val a = alters.firstOrNull { it.id == sender }
              if (draft.isNotBlank() && a != null) scope.launch {
                store.send(chat.id, a.id, a.name ?: "Альтер", draft, reply)
                draft = ""; reply = null
              } else senderDialog = true
            }) { Text("➤") }
          }
        }
      }
    ) { pad ->
      Column(Modifier.fillMaxSize().padding(pad)) {
        if (showMessageSearch) OutlinedTextField(messageQuery, { messageQuery = it },
          Modifier.fillMaxWidth().padding(8.dp), placeholder = { Text("Поиск сообщений") })
        if (rows.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Text("Пока нет сообщений. Начните разговор.")
        } else LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)) {
          items(rows, key = { it.id }) { m ->
            Column(Modifier.fillMaxWidth().combinedClickable(
              onClick = { reply = m.id },
              onLongClick = { if (m.senderAlterId == sender) { editing = m; editDraft = m.text } else reply = m.id }
            ), horizontalAlignment = if (m.senderAlterId == sender) Alignment.End else Alignment.Start) {
              Text(m.senderName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
              Surface(shape = RoundedCornerShape(16.dp),
                color = if (m.senderAlterId == sender) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(Modifier.widthIn(max = 300.dp).padding(12.dp)) {
                  if (m.replyToId != null) Text("↳ Ответ", style = MaterialTheme.typography.labelSmall)
                  Text(m.text)
                  Text(clock(m.createdAt) + if (m.editedAt != null) " · изменено" else "",
                    style = MaterialTheme.typography.labelSmall, modifier = Modifier.align(Alignment.End))
                }
              }
            }
          }
        }
      }
    }
  }

  if (createMenu) AlertDialog(onDismissRequest = { createMenu = false },
    title = { Text("Создать чат") },
    text = { Column {
      TextButton(onClick = { createMenu = false; picker = true }) { Text("Новый личный чат") }
      TextButton(onClick = { createMenu = false; groupDialog = true }) { Text("Новая группа") }
    } }, confirmButton = { TextButton(onClick = { createMenu = false }) { Text("Закрыть") } })

  if (picker) {
    var search by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { picker = false }, title = { Text("Выберите альтера") },
      text = { Column(Modifier.heightIn(max = 460.dp)) {
        OutlinedTextField(search, { search = it }, Modifier.fillMaxWidth(), placeholder = { Text("Поиск") })
        LazyColumn { items(alters.filter { (it.name ?: "").contains(search, true) ||
          (it.pronouns ?: "").contains(search, true) }, key = { it.id }) { a ->
          TextButton(onClick = { scope.launch { active = store.createDirect(a.id, a.name ?: "Альтер", sender.takeIf { it != a.id } ?: alters.firstOrNull { it.id != a.id }?.id); store.markOpened(active!!.id) }; picker = false }) {
            Text("${a.name ?: "Без имени"} · ${a.pronouns ?: ""}")
          }
        } }
      } }, confirmButton = { TextButton(onClick = { picker = false }) { Text("Отмена") } })
  }

  if (groupDialog) AlertDialog(onDismissRequest = { groupDialog = false },
    title = { Text("Новая группа") },
    text = { Column(Modifier.heightIn(max = 480.dp)) {
      OutlinedTextField(groupName, { groupName = it }, Modifier.fillMaxWidth(), label = { Text("Название") })
      OutlinedTextField(groupQuery, { groupQuery = it }, Modifier.fillMaxWidth(), label = { Text("Поиск альтеров") })
      LazyColumn { items(alters.filter { (it.name ?: "").contains(groupQuery, true) }, key = { it.id }) { a ->
        Row(verticalAlignment = Alignment.CenterVertically) {
          Checkbox(a.id in members, { members = if (it) members + a.id else members - a.id })
          Text(a.name ?: "Без имени")
        }
      } }
    } }, confirmButton = { TextButton(onClick = {
      scope.launch { store.createGroup(groupName, members.toList()) }
      groupDialog = false; groupName = ""; members = emptySet()
    }) { Text("Создать") } }, dismissButton = { TextButton(onClick = { groupDialog = false }) { Text("Отмена") } })

  if (senderDialog) AlertDialog(onDismissRequest = { senderDialog = false },
    title = { Text("Кто отправляет?") },
    text = { LazyColumn(Modifier.heightIn(max = 460.dp)) {
      items(alters, key = { it.id }) { a ->
        TextButton(onClick = { sender = a.id; senderDialog = false }) {
          Text("${a.name ?: "Без имени"} · ${a.pronouns ?: ""}")
        }
      }
    } }, confirmButton = { TextButton(onClick = { senderDialog = false }) { Text("Закрыть") } })

  editing?.let { m -> AlertDialog(onDismissRequest = { editing = null }, title = { Text("Изменить сообщение") },
    text = { OutlinedTextField(editDraft, { editDraft = it }) },
    confirmButton = { TextButton(onClick = { scope.launch { store.edit(m.id, editDraft) }; editing = null }) { Text("Сохранить") } },
    dismissButton = { TextButton(onClick = { editing = null }) { Text("Отмена") } }) }
}

@Composable
private fun Avatar(title: String, modifier: Modifier = Modifier) {
  Surface(modifier, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
    Box(contentAlignment = Alignment.Center) { Text(title.firstOrNull()?.uppercase() ?: "Ч") }
  }
}

private fun clock(ms: Long): String {
  val minute = (ms / 60000L) % 1440L
  return "${(minute / 60).toString().padStart(2, '0')}:${(minute % 60).toString().padStart(2, '0')}"
}
