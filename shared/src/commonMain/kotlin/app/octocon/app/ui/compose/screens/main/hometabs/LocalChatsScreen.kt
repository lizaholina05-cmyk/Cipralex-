package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image as ImageAttachment
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.octocon.app.api.model.Alter
import app.octocon.app.api.model.ChatEntity
import app.octocon.app.api.model.ChatType
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.ui.compose.LocalNavigationType
import app.octocon.app.ui.compose.NavigationType
import app.octocon.app.ui.compose.components.AlterCardPlaceholderImage
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import app.octocon.app.ui.compose.components.shared.OctoTopBar
import app.octocon.app.ui.compose.components.shared.OpenDrawerNavigationButton
import app.octocon.app.ui.compose.components.shared.TitleTextState
import app.octocon.app.ui.compose.screens.GLOBAL_PADDING
import app.octocon.app.ui.model.interfaces.ApiInterface
import app.octocon.app.ui.model.main.hometabs.LocalChatStore
import app.octocon.app.utils.PlatformUtilities
import app.octocon.app.utils.compose
import app.octocon.app.utils.directlyCompressImage
import app.octocon.app.utils.loadLocalAvatarImage
import app.octocon.app.utils.loadLocalChatMediaImage
import app.octocon.app.utils.LocalChatAnimatedMedia
import app.octocon.app.utils.saveLocalChatMedia
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.chats

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LocalChatsScreen(
  api: ApiInterface,
  platform: PlatformUtilities,
  onChatOpenChanged: (Boolean) -> Unit = {}
) {
  val store = remember { LocalChatStore(platform) }
  val chats by store.chats.collectAsState()
  val messages by store.messages.collectAsState()
  val alters = api.alters.collectAsState().value.ensureData
  val scope = rememberCoroutineScope()
  var active by remember { mutableStateOf<ChatEntity?>(null) }
  var query by remember { mutableStateOf("") }
  var debouncedQuery by remember { mutableStateOf("") }
  var createDialog by remember { mutableStateOf(false) }
  var directDialog by remember { mutableStateOf(false) }
  var groupDialog by remember { mutableStateOf(false) }
  var senderSheet by remember { mutableStateOf(false) }
  var groupName by rememberSaveable { mutableStateOf("") }
  var groupSearch by remember { mutableStateOf("") }
  var directSearch by remember { mutableStateOf("") }
  var senderSearch by remember { mutableStateOf("") }
  var directFirst by remember { mutableIntStateOf(-1) }
  var directSecond by remember { mutableIntStateOf(-1) }
  var groupMembers by remember { mutableStateOf(setOf<Int>()) }
  var groupError by remember { mutableStateOf<String?>(null) }
  var groupCreating by remember { mutableStateOf(false) }
  var senderId by remember { mutableIntStateOf(0) }
  var draft by remember { mutableStateOf("") }
  var pendingMedia by remember { mutableStateOf<List<app.octocon.app.utils.LocalChatMedia>>(emptyList()) }
  var viewingMedia by remember { mutableStateOf<String?>(null) }
  var reply by remember { mutableStateOf<String?>(null) }
  var editing by remember { mutableStateOf<MessageEntity?>(null) }
  var messageAction by remember { mutableStateOf<MessageEntity?>(null) }
  var editDraft by remember { mutableStateOf("") }
  var messageSearchVisible by remember { mutableStateOf(false) }
  var messageSearch by remember { mutableStateOf("") }
  var debouncedSenderSearch by remember { mutableStateOf("") }
  var debouncedDirectSearch by remember { mutableStateOf("") }
  var debouncedGroupSearch by remember { mutableStateOf("") }
  var chatMenuExpanded by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<ChatEntity?>(null) }
  var renameDraft by remember { mutableStateOf("") }
  var deleteTarget by remember { mutableStateOf<ChatEntity?>(null) }
  var actionChat by remember { mutableStateOf<ChatEntity?>(null) }
  var participantsTarget by remember { mutableStateOf<ChatEntity?>(null) }
  var editParticipantIds by remember { mutableStateOf(setOf<Int>()) }
  var participantSearch by remember { mutableStateOf("") }
  var debouncedParticipantSearch by remember { mutableStateOf("") }
  var participantError by remember { mutableStateOf<String?>(null) }

  val chatAvatarPicker = rememberFilePickerLauncher(
    type = FileKitType.Image,
    mode = FileKitMode.Single,
    onResult = { file ->
      val selectedChat = active
      if (file != null && selectedChat != null) {
        scope.launch {
          val bytes = directlyCompressImage(file, platform)
          if (bytes != null) {
            val newUri = platform.storeLocalChatAvatar(selectedChat.id, bytes)
            if (newUri != null) {
              val oldUri = selectedChat.avatarUri
              store.setAvatar(selectedChat.id, newUri)
              if (oldUri != null && oldUri != newUri &&
                oldUri.endsWith("/avatars/chat_${selectedChat.id}.webp")) {
                platform.deleteLocalAvatar(oldUri)
              }
            }
          }
        }
      }
    }
  )

  val chatMediaPicker = rememberFilePickerLauncher(
    type = FileKitType.Image,
    mode = FileKitMode.Multiple(maxItems = 10),
    onResult = { files ->
      if (!files.isNullOrEmpty()) scope.launch {
        val availableSlots = (10 - pendingMedia.size).coerceAtLeast(0)
        var failedCount = 0
        val saved = files.take(availableSlots).mapNotNull { file ->
          saveLocalChatMedia(file, platform).also { if (it == null) failedCount++ }
        }
        pendingMedia = (pendingMedia + saved).take(10)
        if (failedCount > 0) {
          platform.showAlert("Не удалось сохранить файлов: $failedCount. Остальные вложения сохранены.")
        }
      }
    }
  )

  LaunchedEffect(active?.id) {
    // Refresh local JSON when entering a chat or returning to the chat list.
    store.load()
    onChatOpenChanged(active != null)
  }
  DisposableEffect(Unit) {
    onDispose { onChatOpenChanged(false) }
  }
  BackHandler(enabled = active != null) {
    active = null
    onChatOpenChanged(false)
    messageSearch = ""
    messageSearchVisible = false
  }
  LaunchedEffect(Unit) { store.load() }
  LaunchedEffect(query) { delay(180); debouncedQuery = query }
  LaunchedEffect(senderSearch) { delay(180); debouncedSenderSearch = senderSearch }
  LaunchedEffect(directSearch) { delay(180); debouncedDirectSearch = directSearch }
  LaunchedEffect(groupSearch) { delay(180); debouncedGroupSearch = groupSearch }
  LaunchedEffect(participantSearch) { delay(180); debouncedParticipantSearch = participantSearch }
  LaunchedEffect(alters) {
    if (senderId == 0) senderId = alters.firstOrNull()?.id ?: 0
  }

  fun alterName(id: Int): String = alters.firstOrNull { it.id == id }?.name ?: "Альтер #$id"
  fun chatTitle(chat: ChatEntity): String = when (chat.type) {
    ChatType.GENERAL -> chat.title.ifBlank { "Общий чат" }
    ChatType.DIRECT -> chat.title.ifBlank { chat.participantIds.joinToString(" · ") { alterName(it) } }
    ChatType.GROUP -> chat.title
  }

  if (active == null) {
    OctoScaffold(
      hasHoistedBottomBar = true,
      topBar = { topAppBarState, scrollBehavior, _ ->
        OctoTopBar(
          titleTextState = TitleTextState(Res.string.chats.compose),
          navigation = {
            val navigationType = LocalNavigationType.current
            if (navigationType == NavigationType.BOTTOM_BAR) {
              OpenDrawerNavigationButton()
            }
          },
          actions = {
            IconButton(onClick = { createDialog = true }) { Icon(Icons.Rounded.Add, "Создать чат") }
          },
          topAppBarState = topAppBarState,
          scrollBehavior = scrollBehavior
        )
      },
      floatingActionButton = {
        FloatingActionButton(onClick = { createDialog = true }) {
          Icon(Icons.Rounded.Add, contentDescription = "Создать чат")
        }
      }
    ) { _, _ ->
      Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
          value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
          placeholder = { Text("Поиск чатов") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true,
          shape = RoundedCornerShape(24.dp)
        )
        val visibleChats = chats.filter { chat ->
          chatTitle(chat).contains(debouncedQuery, true) ||
            messages.lastOrNull { it.chatId == chat.id }?.text?.contains(debouncedQuery, true) == true
        }.sortedWith(compareBy<ChatEntity> { if (it.type == ChatType.GENERAL) 0 else if (it.userPinned) 1 else 2 }
          .thenByDescending { it.lastMessageAt })
        if (visibleChats.isEmpty()) {
          Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.Center) {
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
              elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
              Column(Modifier.padding(GLOBAL_PADDING).fillMaxWidth()) {
                Text("Нет чатов", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Text(
                  "Создайте личный чат или группу. Все сообщения хранятся локально на устройстве.",
                  style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(12.dp))
                Button(onClick = { createDialog = true }) { Text("Создать чат") }
              }
            }
          }
        } else LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
          items(visibleChats, key = { it.id }) { chat ->
            val last = messages.lastOrNull { it.chatId == chat.id }
            val unread = messages.count { it.chatId == chat.id && it.createdAt > chat.lastOpenedAt }
            // Recreate the swipe state whenever the pinned flag flips: a settled
            // SwipeToDismissBoxState never resets on its own when confirmValueChange
            // returns false, which made repeat swipes (and re-pinning after a button
            // unpin) dead.
            key(chat.id, chat.userPinned) {
              val dismissState = rememberSwipeToDismissBoxState(
                confirmValueChange = { target ->
                  if (target == SwipeToDismissBoxValue.EndToStart && chat.type != ChatType.GENERAL) {
                    scope.launch { store.setUserPinned(chat.id, !chat.userPinned) }
                  }
                  false
                }
              )
              SwipeToDismissBox(
                state = dismissState,
                enableDismissFromStartToEnd = false,
                enableDismissFromEndToStart = chat.type != ChatType.GENERAL,
                backgroundContent = {
                  Row(
                    Modifier.fillMaxSize()
                      .background(if (chat.userPinned) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer)
                      .padding(horizontal = 22.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(if (chat.userPinned) "Открепить" else "Закрепить", color = MaterialTheme.colorScheme.onPrimaryContainer)
                  }
                },
                content = {
                  Surface(
                    modifier = Modifier.fillMaxWidth().combinedClickable(
                      onClick = {
                        active = chat
                        onChatOpenChanged(true)
                        senderId = chat.participantIds.firstOrNull() ?: alters.firstOrNull()?.id ?: 0
                        scope.launch { store.markOpened(chat.id) }
                      },
                      onLongClick = { actionChat = chat }
                    ),
                    color = MaterialTheme.colorScheme.surface
                  ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                      ChatAvatar(chat, chatTitle(chat), alters, chat.participantIds.lastOrNull(), Modifier.size(54.dp))
                      Spacer(Modifier.width(12.dp))
                      Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                          Text(chatTitle(chat), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                          if (chat.type == ChatType.GENERAL || chat.isPinned || chat.userPinned) {
                            Spacer(Modifier.width(5.dp))
                            Icon(Icons.Rounded.PushPin, "Закреплён", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                          }
                          if (chat.userPinned) {
                            Spacer(Modifier.width(4.dp))
                            Text("Закреплён", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                          }
                        }
                        Text(last?.let { "${it.senderName}: ${it.text.ifBlank { if (it.mediaUri != null) "📷 Изображение" else "" }}" } ?: if (chat.type == ChatType.GENERAL) "Закреплённый общий чат" else "Нет сообщений",
                          maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant,
                          style = MaterialTheme.typography.bodyMedium)
                      }
                      Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (last != null) Text(clock(last.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (unread > 0) Badge { Text(unread.toString()) }
                      }
                    }
                  }
                }
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
          }
        }
      }
    }
  } else {
    val chat = chats.firstOrNull { it.id == active!!.id } ?: active!!
    val allowedSenderIds = when (chat.type) {
      ChatType.GENERAL -> alters.map { it.id }
      ChatType.GROUP, ChatType.DIRECT -> chat.participantIds.distinct()
    }
    val validSenderId = senderId.takeIf { it in allowedSenderIds } ?: allowedSenderIds.firstOrNull() ?: 0
    if (senderId != validSenderId) senderId = validSenderId
    val sender = alters.firstOrNull { it.id == validSenderId }
    val visibleMessages = messages.filter { it.chatId == chat.id &&
      (messageSearch.isBlank() || it.text.contains(messageSearch, true)) }
    val visibleMessageGroups = remember(visibleMessages) { groupLocalChatMessages(visibleMessages) }
    OctoScaffold(
      topBar = { topAppBarState, scrollBehavior, _ ->
        OctoTopBar(
          titleTextState = TitleTextState(chatTitle(chat)),
          titleContent = { Row(verticalAlignment = Alignment.CenterVertically) {
            ChatAvatar(chat, chatTitle(chat), alters, chat.participantIds.firstOrNull { it != senderId }, Modifier.size(38.dp))
            Spacer(Modifier.width(10.dp))
            Column {
              Text(chatTitle(chat), maxLines = 1, overflow = TextOverflow.Ellipsis)
              Text(when (chat.type) {
                ChatType.GENERAL -> "Общий чат · локально"
                ChatType.DIRECT -> "Личный чат"
                ChatType.GROUP -> "${chat.participantIds.size} участников"
              }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
          } },
          navigation = { IconButton(onClick = { active = null; onChatOpenChanged(false); messageSearch = ""; messageSearchVisible = false }) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад")
          } },
          actions = {
            IconButton(onClick = { messageSearchVisible = !messageSearchVisible; messageSearch = "" }) {
              Icon(Icons.Rounded.Search, "Поиск сообщений")
            }
            Box {
                IconButton(onClick = { chatMenuExpanded = true }) { Icon(Icons.Rounded.MoreVert, "Меню чата") }
                DropdownMenu(expanded = chatMenuExpanded, onDismissRequest = { chatMenuExpanded = false }) {
                  DropdownMenuItem(
                    text = { Text("Изменить аватар") },
                    onClick = { chatMenuExpanded = false; chatAvatarPicker.launch() }
                  )
                  DropdownMenuItem(text = { Text("Переименовать") }, onClick = {
                    chatMenuExpanded = false; renameTarget = chat; renameDraft = chat.title
                  })
                  if (chat.type == ChatType.GROUP) {
                    DropdownMenuItem(text = { Text("Участники группы") }, onClick = {
                      chatMenuExpanded = false
                      participantsTarget = chat
                      editParticipantIds = chat.participantIds.toSet()
                      participantSearch = ""
                      participantError = null
                    })
                  }
                  if (chat.type != ChatType.GENERAL) {
                    DropdownMenuItem(text = { Text(if (chat.userPinned) "Открепить" else "Закрепить") }, onClick = {
                      chatMenuExpanded = false
                      scope.launch { store.setUserPinned(chat.id, !chat.userPinned) }
                    })
                  }
                  DropdownMenuItem(text = { Text(if (chat.type == ChatType.GENERAL) "Очистить историю" else "Удалить чат") },
                    leadingIcon = { Icon(Icons.Rounded.Delete, null) }, onClick = {
                      chatMenuExpanded = false; deleteTarget = chat
                    })
                  if (chat.avatarUri != null) {
                    DropdownMenuItem(
                      text = { Text("Удалить аватар") },
                      leadingIcon = { Icon(Icons.Rounded.Delete, null) },
                      onClick = {
                        chatMenuExpanded = false
                        scope.launch {
                          store.setAvatar(chat.id, null)
                          platform.deleteLocalChatAvatar(chat.id)
                        }
                      }
                    )
                  }
                }
              }
          },
          topAppBarState = topAppBarState,
          scrollBehavior = scrollBehavior
        )
      },
      bottomBar = {
        Surface(tonalElevation = 2.dp, color = MaterialTheme.colorScheme.surface) {
          Column(Modifier.fillMaxWidth().imePadding().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (pendingMedia.isNotEmpty()) {
              LazyRow(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                items(pendingMedia, key = { it.uri }) { media ->
                  Box(modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp))) {
                    ChatMediaPreview(
                      media.uri,
                      Modifier.fillMaxSize(),
                      160,
                      ContentScale.Crop,
                      fixedBounds = true
                    )
                    Surface(
                      modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(23.dp)
                        .clip(CircleShape).clickable { pendingMedia = pendingMedia.filterNot { it.uri == media.uri } },
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.scrim.copy(alpha = .78f),
                      border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.surface)
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, "Убрать вложение", tint = androidx.compose.ui.graphics.Color.White,
                          modifier = Modifier.size(15.dp))
                      }
                    }
                  }
                }
              }
            }
            if (reply != null) {
              val replied = messages.firstOrNull { it.id == reply }
              Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Ответ: ${replied?.senderName ?: "сообщение"}", modifier = Modifier.weight(1f),
                  color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                TextButton(onClick = { reply = null }) { Text("Отмена") }
              }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Box(
                modifier = Modifier.size(40.dp),
                contentAlignment = Alignment.Center
              ) {
                Surface(
                  modifier = Modifier.size(32.dp).clip(RoundedCornerShape(17.dp)).clickable { senderSheet = true },
                  color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                  AlterChatAvatar(sender, Modifier.fillMaxSize())
                }
              }
              Spacer(Modifier.width(4.dp))
              IconButton(onClick = { chatMediaPicker.launch() }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.ImageAttachment, "Прикрепить изображение")
              }
              Spacer(Modifier.width(2.dp))
              OutlinedTextField(
                value = draft, onValueChange = { draft = it },
                modifier = Modifier.weight(1f).heightIn(min = 40.dp),
                placeholder = { Text("Сообщение") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4
              )
              Spacer(Modifier.width(6.dp))
              FilledIconButton(
                onClick = {
                  val current = sender
                  if ((draft.isNotBlank() || pendingMedia.isNotEmpty()) && current != null) scope.launch {
                    if (current.id in allowedSenderIds) {
                      if (pendingMedia.isNotEmpty()) {
                        store.sendMedia(chat.id, current.id, current.name ?: "Альтер", draft, reply, pendingMedia)
                      } else {
                        store.send(chat.id, current.id, current.name ?: "Альтер", draft, reply)
                      }
                    } else {
                      senderId = allowedSenderIds.firstOrNull() ?: 0
                      senderSheet = true
                    }
                    draft = ""; reply = null; pendingMedia = emptyList()
                  } else if (current == null) senderSheet = true
                },
                enabled = (draft.isNotBlank() || pendingMedia.isNotEmpty()) && sender != null,
                modifier = Modifier.size(40.dp)
              ) { Icon(Icons.AutoMirrored.Rounded.Send, "Отправить") }
            }
          }
        }
      },
      content = { padding, _ ->
        Column(Modifier.fillMaxSize().padding(padding)) {
        if (messageSearchVisible) OutlinedTextField(messageSearch, { messageSearch = it },
          Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), placeholder = { Text("Поиск сообщений") }, singleLine = true)
        if (visibleMessages.isEmpty()) {
          Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("Пока нет сообщений. Напишите первым.", color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        } else LazyColumn(
          modifier = Modifier.weight(1f).fillMaxWidth(),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
          items(visibleMessageGroups, key = { it.messages.first().id }) { group ->
            val message = group.messages.first()
            val mediaMessages = group.messages.filter { it.mediaUri != null }
            val hasMedia = mediaMessages.isNotEmpty()
            val bubbleWidth: Modifier = if (hasMedia) Modifier.fillMaxWidth() else Modifier
            val own = message.senderAlterId == validSenderId
            val bubbleShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp,
              bottomStart = if (own) 18.dp else 5.dp, bottomEnd = if (own) 5.dp else 18.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
              verticalAlignment = Alignment.Bottom) {
              AlterChatAvatar(
                alters.firstOrNull { it.id == message.senderAlterId },
                Modifier.requiredSize(32.dp).aspectRatio(1f).clip(MaterialTheme.shapes.medium)
              )
              Column(
                Modifier.widthIn(max = 380.dp)
                  .then(if (hasMedia) Modifier.fillMaxWidth(.88f) else Modifier)
                  .padding(horizontal = 5.dp)
                  .combinedClickable(
                    onClick = { reply = message.id },
                    onLongClick = { messageAction = message }
                  )
              ) {
                Text(message.senderName, style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                Surface(
                  modifier = bubbleWidth.border(.7.dp, MaterialTheme.colorScheme.outlineVariant, bubbleShape),
                  shape = bubbleShape,
                  color = if (own) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                  Column(bubbleWidth) {
                    message.replyToId?.let { id ->
                      val parent = messages.firstOrNull { it.id == id }
                      Text("↳ ${parent?.senderName ?: "Ответ"}: ${parent?.text.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp))
                    }
                    if (mediaMessages.size == 1) {
                      val media = mediaMessages.first()
                      ChatMediaPreview(
                        media.mediaUri!!,
                        Modifier.fillMaxWidth().heightIn(max = 460.dp).clip(RoundedCornerShape(16.dp))
                          .clickable { viewingMedia = media.mediaUri },
                        1280
                      )
                    } else if (mediaMessages.size > 1) {
                      Column(Modifier.fillMaxWidth().padding(3.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        mediaMessages.chunked(2).forEach { pair ->
                          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            pair.forEach { media ->
                              Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
                                .clickable { viewingMedia = media.mediaUri }) {
                                ChatMediaPreview(media.mediaUri!!, Modifier.fillMaxSize(), 640, ContentScale.Crop)
                              }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                          }
                        }
                      }
                    }
                    val lastMessage = group.messages.last()
                    val timeString = clock(lastMessage.createdAt) +
                      (if (lastMessage.editedAt != null) " · изменено" else "")
                    if (hasMedia) {
                      val lastCaption = mediaMessages.lastOrNull { it.text.isNotBlank() }
                      mediaMessages.forEach { media ->
                        if (media.text.isNotBlank()) {
                          if (media.id == lastCaption?.id) {
                            TextWithTime(media.text, timeString,
                              Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                          } else {
                            Text(media.text, style = MaterialTheme.typography.bodyLarge,
                              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                          }
                        }
                      }
                      if (lastCaption == null) {
                        Text(timeString, style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.align(Alignment.End).padding(horizontal = 10.dp, vertical = 3.dp))
                      }
                    } else if (message.text.isNotBlank()) {
                      TextWithTime(message.text, timeString,
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                    } else {
                      Text(timeString, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.End).padding(horizontal = 10.dp, vertical = 3.dp))
                    }
                  }
                }
              }
            }
          }
        }
      }
      }
    )
    if (senderSheet) {
      ModalBottomSheet(onDismissRequest = { senderSheet = false }) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(max = 620.dp)) {
          Text("Кто пишет?", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(bottom = 10.dp))
          OutlinedTextField(senderSearch, { senderSearch = it }, Modifier.fillMaxWidth(),
            placeholder = { Text("Поиск по имени и местоимениям") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true)
          LazyColumn(Modifier.weight(1f, fill = false).padding(top = 8.dp)) {
            items(alters.filter { it.id in allowedSenderIds && ((it.name ?: "").contains(debouncedSenderSearch, true) ||
              (it.pronouns ?: "").contains(debouncedSenderSearch, true)) }, key = { it.id }) { alter ->
              ListItem(
                headlineContent = { Text(alter.name ?: "Без имени") },
                supportingContent = { Text(alter.pronouns.orEmpty()) },
                leadingContent = { AlterChatAvatar(alter, Modifier.size(42.dp)) },
                modifier = Modifier.fillMaxWidth().clickable { senderId = alter.id; senderSheet = false; senderSearch = "" }
              )
            }
          }
          Spacer(Modifier.height(20.dp))
        }
      }
    }
  }

  viewingMedia?.let { uri ->
    androidx.compose.ui.window.Dialog(onDismissRequest = { viewingMedia = null }, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
      Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black).clickable { viewingMedia = null }, contentAlignment = Alignment.Center) {
        ChatMediaPreview(uri, Modifier.fillMaxWidth().fillMaxHeight(.92f).padding(12.dp), 2048, ContentScale.Fit)
        IconButton(onClick = { viewingMedia = null }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
          Icon(Icons.Rounded.Close, "Закрыть", tint = androidx.compose.ui.graphics.Color.White)
        }
      }
    }
  }

  if (createDialog) AlertDialog(
    onDismissRequest = { createDialog = false },
    title = { Text("Создать чат") },
    text = { Column {
      TextButton(onClick = { createDialog = false; directDialog = true; directFirst = -1; directSecond = -1; directSearch = "" }) { Text("Личный чат · два участника") }
      TextButton(onClick = { createDialog = false; groupDialog = true; groupSearch = ""; groupError = null }) { Text("Новая группа") }
    } },
    confirmButton = { TextButton(onClick = { createDialog = false }) { Text("Закрыть") } }
  )

  if (directDialog) {
    val filtered = alters.filter { (it.name ?: "").contains(debouncedDirectSearch, true) ||
      (it.pronouns ?: "").contains(debouncedDirectSearch, true) }
    AlertDialog(
      onDismissRequest = { directDialog = false },
      title = { Text(if (directFirst < 0) "Выберите участника A" else "Выберите участника B") },
      text = { Column(Modifier.heightIn(max = 520.dp)) {
        Text("Участник A: ${if (directFirst < 0) "не выбран" else alterName(directFirst)}")
        Text("Участник B: ${if (directSecond < 0) "не выбран" else alterName(directSecond)}")
        OutlinedTextField(directSearch, { directSearch = it }, Modifier.fillMaxWidth(),
          placeholder = { Text("Поиск по имени и местоимениям") }, singleLine = true)
        LazyColumn(Modifier.weight(1f, fill = false)) {
          items(filtered, key = { it.id }) { alter ->
            val alreadyChosen = alter.id == directFirst || alter.id == directSecond
            ListItem(
              headlineContent = { Text(alter.name ?: "Без имени") },
              supportingContent = { Text(alter.pronouns.orEmpty()) },
              leadingContent = { AlterChatAvatar(alter, Modifier.size(38.dp)) },
              trailingContent = { if (alreadyChosen) Text("✓", color = MaterialTheme.colorScheme.primary) },
              modifier = Modifier.fillMaxWidth().clickable {
                if (directFirst < 0) directFirst = alter.id
                else if (alter.id != directFirst) directSecond = alter.id
              }
            )
          }
        }
      } },
      confirmButton = {
        TextButton(enabled = directFirst >= 0 && directSecond >= 0, onClick = {
          scope.launch {
            val chat = store.createDirect(directFirst, alterName(directFirst), directSecond)
            active = chat
            onChatOpenChanged(true)
            senderId = directFirst
            store.markOpened(chat.id)
          }
          directDialog = false
        }) { Text("Создать / открыть") }
      },
      dismissButton = { TextButton(onClick = {
        if (directFirst >= 0 && directSecond < 0) directFirst = -1 else directDialog = false
      }) { Text(if (directFirst >= 0 && directSecond < 0) "Назад" else "Отмена") } }
    )
  }

  if (groupDialog) {
    val filtered = alters.filter { (it.name ?: "").contains(debouncedGroupSearch, true) ||
      (it.pronouns ?: "").contains(debouncedGroupSearch, true) }
    AlertDialog(
      onDismissRequest = { groupDialog = false },
      title = { Text("Новая группа") },
      text = { Column(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
        OutlinedTextField(value = groupName, onValueChange = { groupName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Название группы") }, singleLine = true, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Done))
        OutlinedTextField(groupSearch, { groupSearch = it }, Modifier.fillMaxWidth(),
          placeholder = { Text("Поиск участников") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true)
        Text("Выбрано: ${groupMembers.size}", style = MaterialTheme.typography.labelMedium)
        groupError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        LazyColumn(Modifier.weight(1f, fill = false).heightIn(max = 210.dp)) {
          items(filtered, key = { it.id }) { alter ->
            ListItem(
              headlineContent = { Text(alter.name ?: "Без имени") },
              supportingContent = { Text(alter.pronouns.orEmpty()) },
              leadingContent = { AlterChatAvatar(alter, Modifier.size(38.dp)) },
              trailingContent = { Checkbox(alter.id in groupMembers, { checked ->
                groupMembers = if (checked) groupMembers + alter.id else groupMembers - alter.id
              }) }
            )
          }
        }
      } },
      confirmButton = { TextButton(enabled = groupMembers.isNotEmpty() && !groupCreating, onClick = {
        val availableParticipantIds = alters.asSequence().map { it.id }.toSet()
        val participantIds = groupMembers.filter { it in availableParticipantIds }.distinct()
        if (participantIds.isEmpty()) {
          groupError = "Выберите хотя бы одного доступного участника."
        } else {
          groupCreating = true
          groupError = null
          scope.launch {
            val result = runCatching { store.createGroup(groupName, participantIds) }
            result.onSuccess { chat ->
              // createGroup publishes to StateFlow only after chats.json is saved.
              active = chats.firstOrNull { it.id == chat.id } ?: chat
              onChatOpenChanged(true)
              senderId = participantIds.first()
              runCatching { store.markOpened(chat.id) }
              groupDialog = false
              groupName = ""
              groupMembers = emptySet()
              groupSearch = ""
            }.onFailure { error ->
              groupError = error.message?.takeIf { it.isNotBlank() }
                ?: "Не удалось сохранить группу. Попробуйте ещё раз."
            }
            groupCreating = false
          }
        }
      }) { Text(if (groupCreating) "Создание…" else "Создать") } },
      dismissButton = { TextButton(onClick = { groupDialog = false }) { Text("Отмена") } }
    )
  }

  renameTarget?.let { target ->
    AlertDialog(
      onDismissRequest = { renameTarget = null },
      title = { Text("Переименовать чат") },
      text = { OutlinedTextField(renameDraft, { renameDraft = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Название") }) },
      confirmButton = { TextButton(enabled = renameDraft.isNotBlank(), onClick = {
        scope.launch { runCatching { store.renameChat(target.id, renameDraft) }.onFailure { platform.showAlert(it.message ?: "Не удалось переименовать чат") } }
        renameTarget = null
      }) { Text("Сохранить") } },
      dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Отмена") } }
    )
  }

  deleteTarget?.let { target ->
    val clearOnly = target.type == ChatType.GENERAL
    AlertDialog(
      onDismissRequest = { deleteTarget = null },
      title = { Text(if (clearOnly) "Очистить историю?" else "Удалить чат?") },
      text = { Text(if (clearOnly) "Все сообщения и вложения общего чата будут удалены. Сам чат и его аватар останутся." else "Чат, сообщения, аватар и локальные вложения будут удалены без возможности восстановления.") },
      confirmButton = { TextButton(onClick = {
        scope.launch {
          runCatching { store.deleteChat(target.id, clearOnly) }
            .onFailure { platform.showAlert(it.message ?: "Не удалось удалить чат") }
          if (!clearOnly && active?.id == target.id) { active = null; onChatOpenChanged(false) }
        }
        deleteTarget = null
      }) { Text(if (clearOnly) "Очистить" else "Удалить", color = MaterialTheme.colorScheme.error) } },
      dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Отмена") } }
    )
  }

  actionChat?.let { target ->
    AlertDialog(
      onDismissRequest = { actionChat = null },
      title = { Text(chatTitle(target)) },
      text = { Column {
        TextButton(onClick = { actionChat = null; renameTarget = target; renameDraft = target.title }) { Text("Переименовать") }
        if (target.type != ChatType.GENERAL) TextButton(onClick = {
          actionChat = null; scope.launch { store.setUserPinned(target.id, !target.userPinned) }
        }) { Text(if (target.userPinned) "Открепить" else "Закрепить") }
        TextButton(onClick = { actionChat = null; deleteTarget = target }) {
          Text(if (target.type == ChatType.GENERAL) "Очистить историю" else "Удалить чат", color = MaterialTheme.colorScheme.error)
        }
      } },
      confirmButton = { TextButton(onClick = { actionChat = null }) { Text("Закрыть") } }
    )
  }

  participantsTarget?.let { target ->
    val filtered = alters.filter { (it.name ?: "").contains(debouncedParticipantSearch, true) ||
      (it.pronouns ?: "").contains(debouncedParticipantSearch, true) }
    ModalBottomSheet(onDismissRequest = { participantsTarget = null }) {
      Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Text("Участники группы", style = MaterialTheme.typography.titleLarge)
        Text("Выбрано: ${editParticipantIds.size} · минимум 2", style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(participantSearch, { participantSearch = it }, Modifier.fillMaxWidth(),
          placeholder = { Text("Поиск по 3200+ альтерам") }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, singleLine = true)
        participantError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
          items(filtered, key = { it.id }) { alter ->
            ListItem(
              headlineContent = { Text(alter.name ?: "Без имени") },
              supportingContent = { Text(alter.pronouns.orEmpty()) },
              leadingContent = { AlterChatAvatar(alter, Modifier.size(38.dp)) },
              trailingContent = { Checkbox(alter.id in editParticipantIds, { checked ->
                editParticipantIds = if (checked) editParticipantIds + alter.id else editParticipantIds - alter.id
                participantError = null
              }) }
            )
          }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = { participantsTarget = null }) { Text("Отмена") }
          Button(enabled = editParticipantIds.size >= 2, onClick = {
            val validIds = alters.map { it.id }.toSet()
            val ids = editParticipantIds.filter { it in validIds }.distinct()
            if (ids.size < 2) participantError = "В группе должно остаться минимум два доступных участника."
            else scope.launch {
              runCatching { store.updateGroupParticipants(target.id, ids) }
                .onSuccess { if (senderId !in ids) senderId = ids.first(); participantsTarget = null }
                .onFailure { participantError = it.message ?: "Не удалось сохранить участников." }
            }
          }) { Text("Сохранить") }
        }
      }
    }
  }

  messageAction?.let { message ->
    AlertDialog(
      onDismissRequest = { messageAction = null },
      title = { Text("Сообщение") },
      text = { Column {
        TextButton(onClick = { reply = message.id; messageAction = null }) { Text("Ответить") }
        if (message.senderAlterId == senderId) {
          TextButton(onClick = { editing = message; editDraft = message.text; messageAction = null }) { Text("Изменить") }
        }
      } },
      confirmButton = { TextButton(onClick = { messageAction = null }) { Text("Закрыть") } }
    )
  }

  editing?.let { message ->
    AlertDialog(
      onDismissRequest = { editing = null },
      title = { Text("Изменить сообщение") },
      text = { OutlinedTextField(editDraft, { editDraft = it }, modifier = Modifier.fillMaxWidth()) },
      confirmButton = { TextButton(enabled = editDraft.isNotBlank(), onClick = {
        scope.launch { store.edit(message.id, editDraft) }
        editing = null
      }) { Text("Сохранить") } },
      dismissButton = { TextButton(onClick = { editing = null }) { Text("Отмена") } }
    )
  }
}

@Composable
private fun ChatAvatar(
  chat: ChatEntity,
  title: String,
  alters: List<Alter>,
  fallbackAlterId: Int?,
  modifier: Modifier = Modifier
) {
  if (chat.type == ChatType.DIRECT && chat.avatarUri == null) {
    AlterChatAvatar(alters.firstOrNull { it.id == fallbackAlterId }, modifier)
    return
  }
  val avatarUri = chat.avatarUri
  val bitmap by produceState<ImageBitmap?>(initialValue = null, chat.id, avatarUri) {
    value = avatarUri?.takeIf { it.startsWith("file://") }?.let { loadLocalAvatarImage(it) }
  }
  Surface(modifier.clip(RoundedCornerShape(17.dp)), color = MaterialTheme.colorScheme.secondaryContainer) {
    Box(contentAlignment = Alignment.Center) {
      if (bitmap != null) {
        Image(bitmap = bitmap!!, contentDescription = "$title avatar", contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize())
      } else {
        Text(title.firstOrNull()?.uppercase() ?: "Ч", style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSecondaryContainer)
      }
    }
  }
}

@Composable
private fun AlterChatAvatar(alter: Alter?, modifier: Modifier = Modifier) {
  if (alter == null) {
    Surface(modifier.clip(RoundedCornerShape(17.dp)), color = MaterialTheme.colorScheme.secondaryContainer) {
      Box(contentAlignment = Alignment.Center) {
        Text("?", style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSecondaryContainer)
      }
    }
    return
  }

  val localAvatarUrl = alter.avatarUrl?.takeIf { it.startsWith("file://") }
  val bitmap by produceState<ImageBitmap?>(initialValue = null, alter.id, localAvatarUrl) {
    value = localAvatarUrl?.let { loadLocalAvatarImage(it) }
  }

  Box(modifier.clip(MaterialTheme.shapes.medium)) {
    if (bitmap != null) {
      Image(
        bitmap = bitmap!!,
        contentDescription = "${alter.name ?: "Альтер"} avatar",
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      AlterCardPlaceholderImage(alter, Modifier.fillMaxSize())
    }
  }
}

private fun clock(ms: Long): String {
  val minute = (ms / 60000L) % 1440L
  return "${(minute / 60).toString().padStart(2, '0')}:${(minute % 60).toString().padStart(2, '0')}"
}


@Composable
private fun TextWithTime(text: String, time: String, modifier: Modifier = Modifier) {
  Box(modifier) {
    Text(
      buildAnnotatedString {
        append(text)
        withStyle(SpanStyle(color = Color.Transparent)) { append("  $time") }
      },
      style = MaterialTheme.typography.bodyLarge
    )
    Text(
      time,
      modifier = Modifier.align(Alignment.BottomEnd),
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant
    )
  }
}

private data class LocalChatMessageGroup(val messages: List<MessageEntity>)

private fun groupLocalChatMessages(messages: List<MessageEntity>): List<LocalChatMessageGroup> {
  val groups = mutableListOf<LocalChatMessageGroup>()
  var index = 0
  while (index < messages.size) {
    val first = messages[index]
    val groupId = first.groupId
    val grouped = mutableListOf(first)
    var next = index + 1
    if (groupId != null) {
      while (next < messages.size && messages[next].groupId == groupId) {
        grouped += messages[next]
        next++
      }
    }
    index = next
    groups += LocalChatMessageGroup(grouped)
  }
  return groups
}

@Composable
private fun ChatMediaPreview(
  uri: String,
  modifier: Modifier = Modifier,
  maxSide: Int = 480,
  contentScale: ContentScale = ContentScale.Fit,
  fixedBounds: Boolean = false
) {
  val animated = uri.endsWith(".gif", true) || uri.endsWith(".webp", true)
  if (animated) {
    LocalChatAnimatedMedia(uri, modifier, contentScale)
  } else {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri, maxSide) {
      value = loadLocalChatMediaImage(uri, maxSide)
    }
    if (bitmap != null) {
      val ratio = bitmap!!.width.toFloat() / bitmap!!.height.toFloat()
      Image(bitmap!!, contentDescription = "Изображение в сообщении",
        modifier = if (fixedBounds) modifier else modifier.aspectRatio(ratio.coerceIn(.35f, 3f)).heightIn(max = 460.dp),
        contentScale = contentScale)
    } else {
      Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        Text("Изображение недоступно", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}
