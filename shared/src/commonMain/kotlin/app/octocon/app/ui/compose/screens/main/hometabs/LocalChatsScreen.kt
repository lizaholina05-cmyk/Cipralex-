/* ============================================================================================
 *  FILE: LocalChatsScreen.kt
 *  ПУТЬ: app/src/commonMain/kotlin/app/octocon/app/ui/compose/screens/main/hometabs/LocalChatsScreen.kt
 *  ЗАМЕНИТЬ ФАЙЛ ЦЕЛИКОМ.
 *
 *  LocalChatModels.kt (ChatEntity / MessageEntity / ChatType) и LocalChatStore.kt — БЕЗ ИЗМЕНЕНИЙ.
 *  LocalChatUi.kt — заменить новой версией (дизайн-система). ChatsScreen.kt не трогать.
 *
 *  ГДЕ МЕНЯТЬ ВЁРСТКУ:
 *   • цвета/размеры/шрифты/анимации → LocalChatUi.kt (LocalChatColors, LocalChatDimens, LocalChatType)
 *   • строка списка чатов           → секция «СПИСОК ЧАТОВ» → items(visibleChats) { chat -> ... }
 *   • пузырь сообщения              → секция «ЛЕНТА СООБЩЕНИЙ» → items(section.rows) { row -> ... }
 *   • нижняя панель ввода           → секция «НИЖНЯЯ ПАНель» → bottomBar = { ... }
 *   • листы и диалоги               → секция «ОВЕРЛЕИ»
 *  ЛОГИКА (store.*, валидация, права отправителя, debounce, BackHandler) сохранена 1:1.
 * ============================================================================================ */
package app.octocon.app.ui.compose.screens.main.hometabs

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image as ImageAttachment
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.octocon.app.api.model.Alter
import app.octocon.app.api.model.ChatEntity
import app.octocon.app.api.model.ChatType
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.ui.compose.LocalNavigationType
import app.octocon.app.ui.compose.NavigationType
import app.octocon.app.ui.compose.components.shared.OctoScaffold
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import app.octocon.app.ui.compose.components.shared.OpenDrawerNavigationButton
import app.octocon.app.ui.compose.screens.GLOBAL_PADDING
import app.octocon.app.ui.model.interfaces.ApiInterface
import app.octocon.app.ui.model.main.hometabs.LocalChatStore
import app.octocon.app.ui.model.main.hometabs.LocalChatDiagnostics
import app.octocon.app.ui.model.interfaces.ImageCropper as LocalChatImageCropper
import app.octocon.app.utils.generateUUID
import app.octocon.app.utils.PlatformUtilities
import app.octocon.app.utils.compose
import app.octocon.app.utils.DevicePlatform
import app.octocon.app.utils.cropImageNatively
import app.octocon.app.utils.platformFileToImageSrc
import app.octocon.app.utils.loadLocalAvatarImage
import app.octocon.app.utils.loadLocalChatMediaImage
import app.octocon.app.utils.LocalChatAnimatedMedia
import app.octocon.app.utils.saveLocalChatMedia
import io.github.vinceglb.filekit.dialogs.FileKitMode
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.LocalDate
import octoconapp.shared.generated.resources.Res
import octoconapp.shared.generated.resources.chats
import com.mr0xf00.easycrop.core.crop.AspectRatio
import com.mr0xf00.easycrop.core.crop.RectCropShape
import com.mr0xf00.easycrop.core.crop.cropperStyle
import com.mr0xf00.easycrop.core.crop.cropState
import com.mr0xf00.easycrop.ui.BareControls
import com.mr0xf00.easycrop.ui.ImageCropperDialog

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LocalChatsScreen(
    api: ApiInterface,
    platform: PlatformUtilities,
    store: LocalChatStore,
    reduceMotion: Boolean = false,
    onChatOpenChanged: (Boolean) -> Unit = {}
) {
    /* ── ДАННЫЕ И СОСТОЯНИЕ (логика исходная) ─────────────────────────────────────────────── */
    val screenInstanceId = remember { generateUUID() }
    val chats by store.chats.collectAsState()
    val messages by store.messages.collectAsState()
    val isLoaded by store.isLoaded.collectAsState()
    val loadError by store.loadError.collectAsState()
    LaunchedEffect(screenInstanceId) {
        LocalChatDiagnostics.log("LocalChatsScreen", "CREATED screen=$screenInstanceId sharedStore=${store.debugInstanceId}")
    }
    val alters = api.alters.collectAsState().value.ensureData
    val scope = rememberCoroutineScope()
    val chatUi = rememberLocalChatColors()
    val clipboard = LocalClipboardManager.current
    val avatarCropper = remember(scope) { LocalChatImageCropper(coroutineScope = scope) }
    val avatarCropState = avatarCropper.imageCropper.cropState

    var active by remember { mutableStateOf<ChatEntity?>(null) }
    var query by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var createDialog by remember { mutableStateOf(false) }
    var createMode by rememberSaveable { mutableIntStateOf(0) } // 0 = личный, 1 = группа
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
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var reply by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<MessageEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var editMedia by remember { mutableStateOf<List<app.octocon.app.utils.LocalChatMedia>>(emptyList()) }
    var editAddedMediaUris by remember { mutableStateOf<Set<String>>(emptySet()) }
    var draftBeforeEdit by remember { mutableStateOf("") }
    var pendingMediaBeforeEdit by remember { mutableStateOf<List<app.octocon.app.utils.LocalChatMedia>>(emptyList()) }
    var messageAction by remember { mutableStateOf<MessageEntity?>(null) }
    var selectedMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var messageDeleteTarget by remember { mutableStateOf<MessageEntity?>(null) }
    var messageSearchVisible by remember { mutableStateOf(false) }
    var messageSearch by remember { mutableStateOf("") }
    var debouncedSenderSearch by remember { mutableStateOf("") }
    var debouncedDirectSearch by remember { mutableStateOf("") }
    var debouncedGroupSearch by remember { mutableStateOf("") }
    var chatMenuExpanded by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ChatEntity?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ChatEntity?>(null) }
    var clearHistoryTarget by remember { mutableStateOf<ChatEntity?>(null) }
    var actionChat by remember { mutableStateOf<ChatEntity?>(null) }
    var participantsTarget by remember { mutableStateOf<ChatEntity?>(null) }
    var editParticipantIds by remember { mutableStateOf(setOf<Int>()) }
    var participantSearch by remember { mutableStateOf("") }
    var debouncedParticipantSearch by remember { mutableStateOf("") }
    var participantError by remember { mutableStateOf<String?>(null) }
    // новое в UI: подсветка ответа, подсказка про отправителя, первая непрочитанная строка
    var highlighted by remember { mutableStateOf<String?>(null) }
    var coachSeen by remember { mutableStateOf(true) }
    var coachPreferenceLoaded by remember { mutableStateOf(false) }
    var firstUnreadId by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val feedStates = remember { mutableMapOf<String, LazyListState>() }

    suspend fun persistChatAvatar(selectedChat: ChatEntity, bytes: ByteArray) {
        val newUri = platform.storeLocalChatAvatar(selectedChat.id, bytes)
        if (newUri != null) {
            val oldUri = selectedChat.avatarUri
            store.setAvatar(selectedChat.id, newUri)
            // The canonical file is overwritten in place. setAvatar invalidates the decoded
            // cache and adds a version query so both the list and the open header refresh.
            if (oldUri != null && oldUri != newUri &&
                oldUri.substringBefore('?').endsWith("/avatars/chat_${selectedChat.id}.webp") &&
                newUri.substringBefore('?') != oldUri.substringBefore('?')
            ) {
                platform.deleteLocalAvatar(oldUri)
            }
        }
    }

    val chatAvatarPicker = rememberFilePickerLauncher(
        type = FileKitType.Image,
        mode = FileKitMode.Single,
        onResult = { file ->
            val selectedChat = active
            if (file != null && selectedChat != null) {
                if (DevicePlatform.usesNativeImageCropper) {
                    cropImageNatively(
                        file = file,
                        platformUtilities = platform,
                        onCompressionStart = {},
                        onImageReady = { bytes -> scope.launch { persistChatAvatar(selectedChat, bytes) } },
                        onCanceled = {},
                        coroutineScope = scope
                    )
                } else {
                    scope.launch {
                        runCatching {
                            val imageSrc = platformFileToImageSrc(file, platform)
                                ?: error("Не удалось открыть выбранное изображение.")
                            avatarCropper.cropAndCompress(imageSrc).second
                        }.onSuccess { bytes ->
                            persistChatAvatar(selectedChat, bytes)
                        }.onFailure { error ->
                            if (error.message?.contains("cancel", ignoreCase = true) != true) {
                                platform.showAlert(error.message ?: "Не удалось обрезать аватар.")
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
                val isEditingMessage = editing != null
                val currentAttachments = if (isEditingMessage) editMedia else pendingMedia
                val availableSlots = (10 - currentAttachments.size).coerceAtLeast(0)
                var failedCount = 0
                val saved = files.take(availableSlots).mapNotNull { file ->
                    saveLocalChatMedia(file, platform).also { if (it == null) failedCount++ }
                }
                if (isEditingMessage) {
                    editMedia = (editMedia + saved).take(10)
                    editAddedMediaUris = editAddedMediaUris + saved.map { it.uri }
                } else {
                    pendingMedia = (pendingMedia + saved).take(10)
                }
                if (failedCount > 0) {
                    platform.showAlert("Не удалось сохранить файлов: $failedCount. Остальные вложения сохранены.")
                }
            }
        }
    )

    LaunchedEffect(active?.id) {
        LocalChatDiagnostics.log("LocalChatsScreen", "ACTIVE CHAT CHANGED screen=$screenInstanceId active=${active?.id}")
        onChatOpenChanged(active != null)
    }
    DisposableEffect(screenInstanceId) {
        LocalChatDiagnostics.log("LocalChatsScreen", "ENTER screen=$screenInstanceId store=${store.debugInstanceId}")
        onDispose {
            LocalChatDiagnostics.log("LocalChatsScreen", "DISPOSE screen=$screenInstanceId store=${store.debugInstanceId}")
            onChatOpenChanged(false)
        }
    }
    LaunchedEffect(store) {
        LocalChatDiagnostics.log("LocalChatsScreen", "INITIAL LOAD REQUESTED screen=$screenInstanceId store=${store.debugInstanceId}")
        store.load("initial-screen-load")
    }
    LaunchedEffect(query) { delay(LocalChatMotion.debounceMs); debouncedQuery = query }
    LaunchedEffect(senderSearch) { delay(LocalChatMotion.debounceMs); debouncedSenderSearch = senderSearch }
    LaunchedEffect(directSearch) { delay(LocalChatMotion.debounceMs); debouncedDirectSearch = directSearch }
    LaunchedEffect(groupSearch) { delay(LocalChatMotion.debounceMs); debouncedGroupSearch = groupSearch }
    LaunchedEffect(participantSearch) { delay(LocalChatMotion.debounceMs); debouncedParticipantSearch = participantSearch }
    LaunchedEffect(alters) { if (senderId == 0) senderId = alters.firstOrNull()?.id ?: 0 }
    LaunchedEffect(highlighted) {
        if (highlighted != null) { delay(LocalChatMotion.flashMs); highlighted = null }
    }
    LaunchedEffect(platform) {
        coachSeen = runCatching {
            platform.readLocalDataStrict("local_chat_coach_seen.txt") == "true"
        }.getOrDefault(false)
        coachPreferenceLoaded = true
    }
    fun markCoachSeen() {
        coachSeen = true
        scope.launch {
            runCatching {
                platform.writeLocalData("local_chat_coach_seen.txt", "true")
            }
        }
    }
    LaunchedEffect(active?.id, coachPreferenceLoaded, coachSeen) {
        if (coachPreferenceLoaded && active != null && !coachSeen) {
            delay(LocalChatMotion.coachMs)
            markCoachSeen()
        }
    }

    fun alterName(id: Int): String = alters.firstOrNull { it.id == id }?.name ?: "Альтер #$id"
    fun chatTitle(chat: ChatEntity): String = when (chat.type) {
        ChatType.GENERAL -> chat.title.ifBlank { "Общий чат" }
        ChatType.DIRECT -> chat.title.ifBlank { chat.participantIds.joinToString(" · ") { alterName(it) } }
        ChatType.GROUP -> chat.title.ifBlank { "Группа" }
    }
    fun chatStatus(chat: ChatEntity): String = when (chat.type) {
        ChatType.GENERAL -> "Общий чат · локально"
        ChatType.DIRECT -> "Личный чат · локально"
        ChatType.GROUP -> "${chat.participantIds.size} участников · локально"
    }
    fun previewText(message: MessageEntity?): String {
        if (message == null) return ""
        if (message.text.isNotBlank()) return message.text
        return if (message.mediaUri != null) "📷 Изображение" else ""
    }

    fun cancelMessageEdit() {
        val wasEditing = editing != null
        val filesToDelete = editAddedMediaUris.toList()
        if (filesToDelete.isNotEmpty()) scope.launch {
            filesToDelete.forEach { uri ->
                if (store.messages.value.none { it.mediaUri == uri }) {
                    runCatching { platform.deleteLocalChatMedia(uri) }
                }
            }
        }
        if (wasEditing) {
            draft = draftBeforeEdit
            pendingMedia = pendingMediaBeforeEdit
        }
        editing = null
        editDraft = ""
        editMedia = emptyList()
        editAddedMediaUris = emptySet()
    }

    fun beginCaptionEdit(message: MessageEntity) {
        val group = message.groupId?.let { groupId ->
            messages.filter { it.chatId == message.chatId && it.groupId == groupId }
        } ?: listOf(message)
        val target = group.firstOrNull() ?: message
        draftBeforeEdit = draft
        pendingMediaBeforeEdit = pendingMedia
        editing = target
        editDraft = target.text
        editMedia = group.mapNotNull { item ->
            item.mediaUri?.let { uri -> app.octocon.app.utils.LocalChatMedia(uri, item.mediaType ?: "IMAGE") }
        }
        editAddedMediaUris = emptySet()
        reply = null
        messageAction = null
    }

    fun clearDeletedUiReferences(messageId: String, mediaUri: String? = null) {
        if (reply == messageId) reply = null
        if (editing?.id == messageId) cancelMessageEdit()
        if (messageAction?.id == messageId) messageAction = null
        if (viewingMedia != null && viewingMedia == mediaUri) viewingMedia = null
    }


    fun closeChat() {
        active = null
        onChatOpenChanged(false)
        messageSearch = ""
        messageSearchVisible = false
        reply = null
        selectedMessageIds = emptySet()
        cancelMessageEdit()
    }

    BackHandler(enabled = active != null) {
        closeChat()
    }
    /* ══════════════════════════════════════════════════════════════════════════════════════
     * СПИСОК ЧАТОВ
     * ══════════════════════════════════════════════════════════════════════════════════════ */
    AnimatedContent(
        targetState = active,
        contentKey = { it?.id },
        transitionSpec = {
            if (reduceMotion) {
                (fadeIn(animationSpec = tween(120))) togetherWith
                    fadeOut(animationSpec = tween(120))
            } else if (targetState == null) {
                (slideInHorizontally(
                    animationSpec = tween(250, easing = FastOutSlowInEasing),
                    initialOffsetX = { -it / 4 }
                ) togetherWith slideOutHorizontally(
                    animationSpec = tween(250, easing = FastOutSlowInEasing),
                    targetOffsetX = { it }
                )).apply { targetContentZIndex = -1f }
            } else {
                (slideInHorizontally(
                    animationSpec = tween(250, easing = FastOutSlowInEasing),
                    initialOffsetX = { it }
                ) togetherWith slideOutHorizontally(
                    animationSpec = tween(250, easing = FastOutSlowInEasing),
                    targetOffsetX = { -it / 4 }
                )).apply { targetContentZIndex = 1f }
            }
        },
        modifier = Modifier.fillMaxSize().background(chatUi.background),
        label = "local-chat-navigation"
    ) { displayedChat ->
    if (displayedChat == null) {
        OctoScaffold(
            hasHoistedBottomBar = true,
            topBar = { topAppBarState, scrollBehavior, _ ->
                SideEffect { topAppBarState.heightOffsetLimit = 0f }
                TopAppBar(
                    title = {
                        Column {
                            Text(Res.string.chats.compose, style = LocalChatType.titleMedium, color = chatUi.primaryText)
                            Text(
                                "${alters.size} альтеров · на устройстве",
                                style = LocalChatType.labelSmall,
                                color = chatUi.secondaryText
                            )
                        }
                    },
                    navigationIcon = {
                        val navigationType = LocalNavigationType.current
                        if (navigationType == NavigationType.BOTTOM_BAR) OpenDrawerNavigationButton()
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = chatUi.panel)
                )
            },
            floatingActionButton = {
                FloatingActionButton(onClick = { createDialog = true }) {
                    Icon(Icons.Rounded.Add, "Создать чат", Modifier.size(26.dp), chatUi.onAccent)
                }
            }
        ) { _, _ ->
            Column(Modifier.fillMaxSize().background(chatUi.background)) {

                // — поиск
                LocalChatTextInput(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "Поиск чатов",
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                    colors = chatUi,
                    trailing = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Close, "Очистить", Modifier.size(16.dp), chatUi.secondaryText)
                            }
                        }
                    }
                )

                val latestMessageByChat = remember(messages) {
                    messages.groupBy { it.chatId }.mapValues { (_, chatMessages) -> chatMessages.lastOrNull() }
                }
                val visibleChats = remember(chats, latestMessageByChat, debouncedQuery) {
                    chats.filter { chat ->
                        chatTitle(chat).contains(debouncedQuery, true) ||
                            latestMessageByChat[chat.id]?.text?.contains(debouncedQuery, true) == true
                    }.sortedWith(
                        compareBy<ChatEntity> { if (it.type == ChatType.GENERAL) 0 else if (it.userPinned) 1 else 2 }
                            .thenByDescending { it.lastMessageAt }
                    )
                }

                if (!isLoaded || loadError != null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (loadError == null) {
                                CircularProgressIndicator()
                                Text("Загрузка чатов…", style = LocalChatType.bodyMedium, color = chatUi.secondaryText)
                            } else {
                                Text("Не удалось загрузить локальные чаты", style = LocalChatType.titleMedium, color = chatUi.primaryText)
                                Text(loadError ?: "Неизвестная ошибка", style = LocalChatType.bodySmall, color = chatUi.secondaryText)
                                Button(onClick = { scope.launch { store.load("manual-retry", force = true) } }) {
                                    Text("Повторить")
                                }
                            }
                        }
                    }
                } else if (visibleChats.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LocalChatEmptyState(
                            title = if (chats.isEmpty()) "Нет чатов" else "Ничего не найдено",
                            text = if (chats.isEmpty())
                                "Создайте личный чат или группу. Все сообщения хранятся локально на устройстве."
                            else "Попробуйте другой запрос или создайте новый чат.",
                            colors = chatUi,
                            icon = { Icon(Icons.Rounded.Group, null, Modifier.size(40.dp), chatUi.accent) },
                            action = {
                                Button(onClick = { createDialog = true }) {
                                    Text("Создать чат", style = LocalChatType.bodyMedium, color = chatUi.onAccent, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        )
                    }
                } else LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = LocalChatDimens.listBottomPadding)
                ) {
                    items(visibleChats, key = { it.id }) { chat ->
                        val last = messages.lastOrNull { it.chatId == chat.id }
                        val unread = messages.count { it.chatId == chat.id && it.createdAt > chat.lastOpenedAt }
                        val pinned = chat.type == ChatType.GENERAL || chat.isPinned || chat.userPinned

                        LocalChatSwipeRow(
                                enabled = chat.type != ChatType.GENERAL,
                                pinned = chat.userPinned,
                                colors = chatUi,
                                modifier = Modifier,
                                onSwipe = {
                                    scope.launch { store.setUserPinned(chat.id, !chat.userPinned) }
                                }
                            ) {
                                    Column(Modifier.background(chatUi.background)) {
                                        Row(
                                            Modifier.fillMaxWidth().combinedClickable(
                                                onClick = {
                                                    val opened = chat
                                                    firstUnreadId = messages.firstOrNull {
                                                        it.chatId == opened.id && it.createdAt > opened.lastOpenedAt
                                                    }?.id
                                                    active = opened
                                                    onChatOpenChanged(true)
                                                    senderId = opened.participantIds.firstOrNull() ?: alters.firstOrNull()?.id ?: 0
                                                    reply = null
                                                    editing = null
                                                    scope.launch { store.markOpened(opened.id) }
                                                },
                                                onLongClick = { actionChat = chat }
                                            ).padding(
                                                horizontal = LocalChatDimens.listRowHPadding,
                                                vertical = LocalChatDimens.listRowVPadding
                                            ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ChatAvatar(chat, chatTitle(chat), alters, chat.participantIds.lastOrNull { it != senderId } ?: chat.participantIds.lastOrNull(), Modifier.size(LocalChatDimens.listAvatar))
                                            Spacer(Modifier.width(LocalChatDimens.listAvatarGap))
                                            Column(Modifier.weight(1f)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    if (chat.type == ChatType.GROUP) {
                                                        Icon(Icons.Rounded.Group, null, Modifier.size(13.dp), chatUi.secondaryText)
                                                        Spacer(Modifier.width(5.dp))
                                                    }
                                                    Text(
                                                        chatTitle(chat),
                                                        style = LocalChatType.rowTitle,
                                                        color = chatUi.primaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (pinned) {
                                                        Spacer(Modifier.width(5.dp))
                                                        Icon(Icons.Rounded.PushPin, "Закреплён", Modifier.size(13.dp), chatUi.accent)
                                                    }
                                                }
                                                Spacer(Modifier.height(3.dp))
                                                val preview = buildAnnotatedString {
                                                    if (last != null) {
                                                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = chatUi.primaryText.copy(alpha = .78f))) {
                                                            append(if (last.senderAlterId == senderId) "Вы" else last.senderName)
                                                            append(": ")
                                                        }
                                                        append(previewText(last).ifBlank { " " })
                                                    } else {
                                                        append(if (chat.type == ChatType.GENERAL) "Закреплённый общий чат" else "Нет сообщений")
                                                    }
                                                }
                                                Text(
                                                    preview,
                                                    style = LocalChatType.bodyMedium,
                                                    color = chatUi.secondaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Column(
                                                horizontalAlignment = Alignment.End,
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Text(
                                                    if (last != null) listClock(last.createdAt) else listClock(chat.createdAt),
                                                    style = LocalChatType.labelSmall,
                                                    color = chatUi.secondaryText
                                                )
                                                if (unread > 0) {
                                                    Badge {
                                                        Text(
                                                            if (unread > 99) "99+" else unread.toString(),
                                                            style = LocalChatType.labelSmall,
                                                            color = chatUi.onAccent,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                } else if (chat.userPinned) {
                                                    Icon(Icons.Rounded.PushPin, null, Modifier.size(14.dp), chatUi.secondaryText.copy(alpha = .7f))
                                                }
                                            }
                                        }
                                        Box(
                                            Modifier.fillMaxWidth().padding(start = LocalChatDimens.listDividerInset)
                                                .height(1.dp).background(chatUi.divider)
                                        )
                                    }
                                }
                        }
                    }
                }
            }
    } else {
        /* ══════════════════════════════════════════════════════════════════════════════════
         * ЧАТ
         * ══════════════════════════════════════════════════════════════════════════════════ */
        val chat = chats.firstOrNull { it.id == displayedChat.id } ?: displayedChat
        val allowedSenderIds = when (chat.type) {
            ChatType.GENERAL -> alters.map { it.id }
            ChatType.GROUP, ChatType.DIRECT -> chat.participantIds.distinct()
        }
        val validSenderId = senderId.takeIf { it in allowedSenderIds } ?: allowedSenderIds.firstOrNull() ?: 0
        if (senderId != validSenderId) senderId = validSenderId
        val sender = alters.firstOrNull { it.id == validSenderId }

        val visibleMessages = remember(messages, chat.id, messageSearch) {
            messages
                .asSequence()
                .filter { it.chatId == chat.id && (messageSearch.isBlank() || it.text.contains(messageSearch, true)) }
                .sortedBy { it.createdAt }
                .toList()
        }
        val visibleMessageGroups = remember(visibleMessages) { groupLocalChatMessages(visibleMessages) }
        val sections = remember(visibleMessageGroups, firstUnreadId, messageSearch) {
            buildLocalChatSections(visibleMessageGroups, if (messageSearch.isBlank()) firstUnreadId else null)
        }
        val flatCount = 1 + sections.sumOf { 1 + it.rows.size }

        val feedState = feedStates.getOrPut(chat.id) {
            LazyListState(
                firstVisibleItemIndex = (flatCount - 1).coerceAtLeast(0),
                firstVisibleItemScrollOffset = 100_000
            )
        }
        val latestMessageCreatedAt = visibleMessages.lastOrNull()?.createdAt ?: Long.MIN_VALUE
        var previousLastMessageCreatedAt by remember(chat.id) {
            mutableLongStateOf(Long.MIN_VALUE)
        }
        SideEffect {
            if (latestMessageCreatedAt > previousLastMessageCreatedAt && flatCount > 1) {
                feedState.requestScrollToItem(flatCount - 1, 100_000)
            }
            previousLastMessageCreatedAt = latestMessageCreatedAt
        }

        fun Modifier.chatBackSwipe(): Modifier = pointerInput(chat.id) {
            var horizontalDistance = 0f
            var startedAtEdge = false
            detectHorizontalDragGestures(
                onDragStart = { start ->
                    startedAtEdge = start.x <= 24.dp.toPx()
                    horizontalDistance = 0f
                },
                onHorizontalDrag = { change, dragAmount ->
                    if (startedAtEdge) {
                        horizontalDistance += dragAmount
                        if (horizontalDistance > 8.dp.toPx()) change.consume()
                    }
                },
                onDragEnd = {
                    if (startedAtEdge && horizontalDistance >= 64.dp.toPx()) closeChat()
                    horizontalDistance = 0f
                    startedAtEdge = false
                },
                onDragCancel = {
                    horizontalDistance = 0f
                    startedAtEdge = false
                }
            )
        }

        fun indexOfMessage(id: String): Int {
            var index = 1
            sections.forEach { section ->
                index += 1
                section.rows.forEach { row ->
                    if (row.group?.messages?.first()?.id == id) return index
                    index += 1
                }
            }
            return -1
        }

        val editTarget = editing
        val composerValue = if (editTarget != null) editDraft else draft
        val composerMedia = if (editTarget != null) editMedia else pendingMedia
        val replyMessage = reply?.let { id -> messages.firstOrNull { it.id == id } }
        val canSend = if (editTarget != null) {
            editDraft.isNotBlank() || editMedia.isNotEmpty()
        } else (draft.isNotBlank() || pendingMedia.isNotEmpty()) && sender != null

        OctoScaffold(
            topBar = { topAppBarState, scrollBehavior, _ ->
                SideEffect { topAppBarState.heightOffsetLimit = 0f }
                TopAppBar(
                    title = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatAvatar(
                                chat, chatTitle(chat), alters,
                                chat.participantIds.firstOrNull { it != validSenderId },
                                Modifier.size(LocalChatDimens.topBarAvatar).clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { chatAvatarPicker.launch() }
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    chatTitle(chat),
                                    style = LocalChatType.titleMedium,
                                    color = chatUi.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Lock, null, Modifier.size(11.dp), chatUi.secondaryText)
                                    Spacer(Modifier.width(4.dp))
                                    Text(chatStatus(chat), style = LocalChatType.labelSmall, color = chatUi.secondaryText)
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { closeChat() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Назад", Modifier.size(22.dp), chatUi.primaryText)
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            messageSearchVisible = !messageSearchVisible
                            messageSearch = ""
                        }) { Icon(Icons.Rounded.Search, "Поиск сообщений", Modifier.size(21.dp), chatUi.secondaryText) }
                        Box {
                            IconButton(onClick = { chatMenuExpanded = true }) {
                                Icon(Icons.Rounded.MoreVert, "Меню чата", Modifier.size(21.dp), chatUi.secondaryText)
                            }
                            DropdownMenu(expanded = chatMenuExpanded, onDismissRequest = { chatMenuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text("Изменить аватар", style = LocalChatType.bodyMedium, color = chatUi.primaryText) },
                                    leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null, Modifier.size(19.dp), chatUi.secondaryText) },
                                    onClick = { chatMenuExpanded = false; chatAvatarPicker.launch() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Переименовать", style = LocalChatType.bodyMedium, color = chatUi.primaryText) },
                                    leadingIcon = { Icon(Icons.Rounded.Edit, null, Modifier.size(19.dp), chatUi.secondaryText) },
                                    onClick = { chatMenuExpanded = false; renameTarget = chat; renameDraft = chat.title }
                                )
                                if (chat.type == ChatType.GROUP) {
                                    DropdownMenuItem(
                                        text = { Text("Участники группы", style = LocalChatType.bodyMedium, color = chatUi.primaryText) },
                                        leadingIcon = { Icon(Icons.Rounded.Group, null, Modifier.size(19.dp), chatUi.secondaryText) },
                                        onClick = {
                                            chatMenuExpanded = false
                                            participantsTarget = chat
                                            editParticipantIds = chat.participantIds.toSet()
                                            participantSearch = ""
                                            participantError = null
                                        }
                                    )
                                }
                                if (chat.type != ChatType.GENERAL) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(if (chat.userPinned) "Открепить" else "Закрепить", style = LocalChatType.bodyMedium, color = chatUi.primaryText)
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.PushPin, null, Modifier.size(19.dp), chatUi.secondaryText) },
                                        onClick = {
                                            chatMenuExpanded = false
                                            scope.launch { store.setUserPinned(chat.id, !chat.userPinned) }
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Очистить историю", style = LocalChatType.bodyMedium, color = chatUi.danger) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null, Modifier.size(19.dp), chatUi.danger) },
                                    onClick = { chatMenuExpanded = false; clearHistoryTarget = chat }
                                )
                                if (chat.type != ChatType.GENERAL) {
                                    DropdownMenuItem(
                                        text = { Text("Удалить чат", style = LocalChatType.bodyMedium, color = chatUi.danger) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null, Modifier.size(19.dp), chatUi.danger) },
                                        onClick = { chatMenuExpanded = false; deleteTarget = chat }
                                    )
                                }
                                if (chat.avatarUri != null) {
                                    DropdownMenuItem(
                                        text = { Text("Удалить аватар", style = LocalChatType.bodyMedium, color = chatUi.danger) },
                                        leadingIcon = { Icon(Icons.Rounded.Delete, null, Modifier.size(19.dp), chatUi.danger) },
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
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = chatUi.panel)
                )
            },

            /* ── НИЖНЯЯ ПАНЕЛЬ ВВОДА ─────────────────────────────────────────────────────── */
            bottomBar = {
                LocalChatPanel(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding(),
                    color = chatUi.panel,
                    shape = RoundedCornerShape(topStart = LocalChatDimens.composerCorner, topEnd = LocalChatDimens.composerCorner),
                    elevation = 8.dp
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(
                            horizontal = LocalChatDimens.composerHPadding,
                            vertical = LocalChatDimens.composerVPadding
                        )
                    ) {
                        // вложения
                        if (composerMedia.isNotEmpty()) {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(composerMedia, key = { it.uri }) { media ->
                                    Box(Modifier.size(LocalChatDimens.thumbSize).clip(RoundedCornerShape(13.dp))) {
                                        ChatMediaPreview(media.uri, Modifier.fillMaxSize(), 160, ContentScale.Crop, fixedBounds = true)
                                        Box(
                                            modifier = Modifier.align(Alignment.TopEnd).padding(3.dp).size(20.dp)
                                                .clip(CircleShape).background(Color.Black.copy(alpha = .72f))
                                                .clickable {
                                                    if (editTarget != null) editMedia = editMedia.filterNot { it.uri == media.uri }
                                                    else pendingMedia = pendingMedia.filterNot { it.uri == media.uri }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Close, "Убрать вложение", Modifier.size(12.dp), Color.White)
                                        }
                                    }
                                }
                            }
                        }
                        // контекст: ответ или редактирование
                        if (editTarget != null || replyMessage != null) {
                            LocalChatContextBar(
                                title = if (editTarget != null) "Редактирование" else "Ответ · ${replyMessage?.senderName ?: "сообщение"}",
                                snippet = if (editTarget != null) editTarget.text.ifBlank { "📷 Изображение" }
                                else previewText(replyMessage).ifBlank { "📷 Изображение" },
                                colors = chatUi,
                                onCancel = {
                                    if (editTarget != null) cancelMessageEdit() else reply = null
                                },
                                modifier = Modifier.padding(bottom = 8.dp),
                                leading = {
                                    Icon(
                                        if (editTarget != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                                        null, Modifier.size(19.dp), chatUi.accent
                                    )
                                }
                            )
                        }
                        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth()) {
                            // кто пишет
                            Box(
                                Modifier.size(42.dp).clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { senderSheet = true; coachSeen = true },
                                contentAlignment = Alignment.Center
                            ) {
                                AlterChatAvatar(sender, Modifier.size(LocalChatDimens.composerAvatar))
                                Box(
                                    Modifier.align(Alignment.BottomEnd).size(16.dp).clip(CircleShape)
                                        .border(2.dp, chatUi.panel, CircleShape).background(chatUi.accent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Edit, "Кто пишет", Modifier.size(8.dp), chatUi.onAccent)
                                }
                            }
                            IconButton(
                                onClick = { chatMediaPicker.launch() },
                                modifier = Modifier.size(LocalChatDimens.composerAttach)
                            ) { Icon(Icons.Rounded.ImageAttachment, "Прикрепить изображение", Modifier.size(23.dp), chatUi.secondaryText) }
                            Spacer(Modifier.width(2.dp))
                            LocalChatTextInput(
                                value = composerValue,
                                onValueChange = { if (editTarget != null) editDraft = it else draft = it },
                                placeholder = "Сообщение",
                                modifier = Modifier.weight(1f).heightIn(min = 42.dp),
                                colors = chatUi,
                                singleLine = false,
                                maxLines = LocalChatDimens.inputMaxLines
                            )
                            Spacer(Modifier.width(6.dp))
                            LocalChatSendButton(
                                enabled = canSend,
                                colors = chatUi,
                                onClick = {
                                    val current = sender
                                    val target = editing
                                    if (target != null) {
                                        val textToSave = editDraft
                                        val mediaToSave = editMedia
                                        val addedUris = editAddedMediaUris
                                        if (textToSave.isNotBlank() || mediaToSave.isNotEmpty()) {
                                            scope.launch {
                                                runCatching { store.editMediaGroup(target.id, textToSave, mediaToSave) }
                                                    .onSuccess {
                                                        val retainedUris = mediaToSave.map { it.uri }.toSet()
                                                        addedUris.filterNot { it in retainedUris }.forEach { uri ->
                                                            if (store.messages.value.none { it.mediaUri == uri }) {
                                                                runCatching { platform.deleteLocalChatMedia(uri) }
                                                            }
                                                        }
                                                        editing = null
                                                        editDraft = ""
                                                        editMedia = emptyList()
                                                        editAddedMediaUris = emptySet()
                                                    }
                                                    .onFailure { platform.showAlert(it.message ?: "Не удалось изменить сообщение.") }
                                            }
                                        }
                                    } else if ((draft.isNotBlank() || pendingMedia.isNotEmpty()) && current != null) {
                                        val textToSend = draft
                                        val replyToSend = reply
                                        val mediaToSend = pendingMedia
                                        val chatIdToSend = chat.id
                                        val allowedSenders = allowedSenderIds
                                        scope.launch {
                                            if (current.id in allowedSenders) {
                                                if (mediaToSend.isNotEmpty()) {
                                                    store.sendMedia(chatIdToSend, current.id, current.name ?: "Альтер", textToSend, replyToSend, mediaToSend)
                                                } else {
                                                    store.send(chatIdToSend, current.id, current.name ?: "Альтер", textToSend, replyToSend)
                                                }
                                            } else {
                                                senderId = allowedSenders.firstOrNull() ?: 0
                                                senderSheet = true
                                            }
                                        }
                                        draft = ""
                                        reply = null
                                        pendingMedia = emptyList()
                                    } else if (current == null) senderSheet = true
                                }
                            ) {
                                Icon(
                                    if (editTarget != null) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                                    "Отправить", Modifier.size(21.dp),
                                    if (canSend) chatUi.onAccent else chatUi.secondaryText
                                )
                            }
                        }
                    }
                }
            },

            /* ── ЛЕНТА СООБЩЕНИЙ ─────────────────────────────────────────────────────────── */
            content = { padding, _ ->
                Box(Modifier.fillMaxSize().background(chatUi.background)) {
                    LocalChatWallpaper(chatUi, Modifier.matchParentSize())
                    Column(Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = messageSearchVisible,
                            enter = fadeIn(tween(LocalChatMotion.fast)) + expandVertically(tween(LocalChatMotion.normal)),
                            exit = fadeOut(tween(LocalChatMotion.fast)) + shrinkVertically(tween(LocalChatMotion.normal))
                        ) {
                            LocalChatTextInput(
                                value = messageSearch,
                                onValueChange = { messageSearch = it },
                                placeholder = "Поиск сообщений",
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                                colors = chatUi,
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (messageSearch.isNotBlank()) {
                                            Text("${visibleMessages.size}", style = LocalChatType.labelMedium, color = chatUi.accent)
                                        }
                                        IconButton(
                                            onClick = { messageSearchVisible = false; messageSearch = "" },
                                            modifier = Modifier.size(30.dp)
                                        ) { Icon(Icons.Rounded.Close, "Закрыть поиск", Modifier.size(16.dp), chatUi.secondaryText) }
                                    }
                                }
                            )
                        }

                        if (visibleMessages.isEmpty()) {
                            Box(Modifier.weight(1f).fillMaxWidth().chatBackSwipe(), contentAlignment = Alignment.Center) {
                                LocalChatEmptyState(
                                    title = if (messageSearch.isBlank()) "Пока нет сообщений" else "Ничего не найдено",
                                    text = if (messageSearch.isBlank()) "Напишите первым — это ваше общее пространство."
                                    else "По запросу «$messageSearch» сообщений нет.",
                                    colors = chatUi,
                                    icon = { Icon(Icons.Rounded.Group, null, Modifier.size(42.dp), chatUi.accent) },
                                    action = {
                                        Row(
                                            Modifier.clip(CircleShape).background(chatUi.chip).padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(Icons.Rounded.Lock, null, Modifier.size(13.dp), chatUi.secondaryText)
                                            Text("хранится только на устройстве", style = LocalChatType.labelSmall, color = chatUi.secondaryText)
                                        }
                                    }
                                )
                            }
                        } else Box(Modifier.weight(1f).fillMaxWidth().chatBackSwipe()) {
                            LazyColumn(
                                state = feedState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                            ) {
                                item(key = "service") {
                                    LocalChatServiceChip(
                                        "Сообщения хранятся только на этом устройстве",
                                        chatUi,
                                        leading = { Icon(Icons.Rounded.Lock, null, Modifier.size(12.dp), chatUi.secondaryText) }
                                    )
                                }
                                sections.forEach { section ->
                                    stickyHeader(key = section.key) { LocalChatDateDivider(section.label, chatUi) }
                                    items(section.rows, key = { it.key }) { row ->
                                        if (row.unread) {
                                            LocalChatUnreadDivider(chatUi)
                                        } else {
                                            val group = row.group ?: return@items
                                            val message = group.messages.first()
                                            val own = message.senderAlterId == validSenderId
                                            val mediaMessages = group.messages.filter { it.mediaUri != null }
                                            val hasMedia = mediaMessages.isNotEmpty()
                                            val lastMessage = group.messages.last()
                                            val edited = group.messages.any { it.editedAt != null }
                                            val time = clock(lastMessage.createdAt)
                                            val caption = message.text
                                            val senderAlter = alters.firstOrNull { it.id == message.senderAlterId }
                                            val showAvatarColumn = true
                                            val bubbleModifier = Modifier.widthIn(max = LocalChatDimens.bubbleMaxWidth)
                                            var mediaWidthPx by remember(message.id) { mutableIntStateOf(0) }
                                            val density = LocalDensity.current
                                            val messageSelected = message.id in selectedMessageIds
                                            val selectionTranslation by animateFloatAsState(
                                                targetValue = if (messageSelected) with(density) { 22.dp.toPx() } else 0f,
                                                animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                                                label = "message-selection-offset"
                                            )

                                            Row(
                                                Modifier.fillMaxWidth().padding(
                                                    top = if (row.firstInRun) LocalChatDimens.bubbleRunGap else LocalChatDimens.bubbleGroupGap
                                                ),
                                                horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
                                                verticalAlignment = Alignment.Bottom
                                            ) {
                                                if (showAvatarColumn && !own) {
                                                    Box(Modifier.width(LocalChatDimens.messageAvatar), contentAlignment = Alignment.BottomCenter) {
                                                        if (row.lastInRun) AlterChatAvatar(senderAlter, Modifier.size(LocalChatDimens.messageAvatar))
                                                    }
                                                    Spacer(Modifier.width(LocalChatDimens.messageAvatarGap))
                                                }
                                                Column(
                                                    modifier = bubbleModifier,
                                                    horizontalAlignment = if (own) Alignment.End else Alignment.Start
                                                ) {
                                                    if (row.firstInRun) {
                                                        Text(
                                                            message.senderName,
                                                            style = LocalChatType.senderName,
                                                            color = localChatAlterColor(chatUi, message.senderAlterId),
                                                            modifier = Modifier.widthIn(max = LocalChatDimens.bubbleMaxWidth)
                                                                .padding(bottom = 3.dp)
                                                        )
                                                    }
                                                    Box(
                                                        Modifier.widthIn(max = LocalChatDimens.bubbleMaxWidth)
                                                            .graphicsLayer { translationX = selectionTranslation }
                                                            .pointerInput(message.id, density) {
                                                                var dragDistance = 0f
                                                                detectHorizontalDragGestures(
                                                                    onHorizontalDrag = { change, dragAmount ->
                                                                        dragDistance += dragAmount
                                                                        if (dragDistance > with(density) { 48.dp.toPx() }) {
                                                                            selectedMessageIds = selectedMessageIds + message.id
                                                                            change.consume()
                                                                        } else if (dragDistance < 0f) {
                                                                            change.consume()
                                                                        }
                                                                    },
                                                                    onDragEnd = { dragDistance = 0f },
                                                                    onDragCancel = { dragDistance = 0f }
                                                                )
                                                            }
                                                            .combinedClickable(
                                                                onClick = {
                                                                    if (selectedMessageIds.isNotEmpty()) {
                                                                        selectedMessageIds = if (messageSelected) selectedMessageIds - message.id else selectedMessageIds + message.id
                                                                    } else {
                                                                        reply = message.id
                                                                        editing = null
                                                                    }
                                                                },
                                                                onLongClick = { messageAction = message }
                                                            )
                                                    ) {
                                                        LocalChatBubble(
                                                            outgoing = own,
                                                            colors = chatUi,
                                                            modifier = Modifier.widthIn(max = LocalChatDimens.bubbleMaxWidth),
                                                            grouped = group.messages.size > 1,
                                                            firstInGroup = row.firstInRun,
                                                            lastInGroup = row.lastInRun,
                                                            hasMedia = hasMedia,
                                                            highlighted = highlighted == message.id || messageSelected
                                                        ) {
                                                            Column(
                                                                Modifier.widthIn(max = LocalChatDimens.bubbleMaxWidth)
                                                                    .then(if (!hasMedia) Modifier.width(IntrinsicSize.Max) else Modifier)
                                                            ) {
                                                                message.replyToId?.let { id ->
                                                                    val parent = messages.firstOrNull { it.id == id }
                                                                    LocalChatReplyQuote(
                                                                        name = parent?.senderName ?: "Ответ",
                                                                        text = previewText(parent).ifBlank { "сообщение удалено" },
                                                                        colors = chatUi,
                                                                        outgoing = own,
                                                                        modifier = Modifier.padding(
                                                                            start = if (hasMedia) 5.dp else 0.dp,
                                                                            end = if (hasMedia) 5.dp else 0.dp,
                                                                            top = 2.dp, bottom = 5.dp
                                                                        ).widthIn(max = 240.dp),
                                                                        onClick = {
                                                                            val index = indexOfMessage(id)
                                                                            if (index >= 0) {
                                                                                highlighted = id
                                                                                scope.launch { feedState.animateScrollToItem(index) }
                                                                            }
                                                                        }
                                                                    )
                                                                }

                                                                if (mediaMessages.size == 1) {
                                                                    val media = mediaMessages.first()
                                                                    Box {
                                                                        ChatMediaPreview(
                                                                            media.mediaUri!!,
                                                                            Modifier.widthIn(min = 120.dp, max = LocalChatDimens.bubbleMaxWidth)
                                                                                .heightIn(max = LocalChatDimens.mediaMaxHeight)
                                                                                .onSizeChanged { mediaWidthPx = it.width }
                                                                                .clip(RoundedCornerShape(LocalChatDimens.mediaCorner))
                                                                                .combinedClickable(
                                                                                                         onClick = {
                                                                                                             focusManager.clearFocus()
                                                                                                             keyboardController?.hide()
                                                                                                             viewingMedia = media.mediaUri
                                                                                                         },
                                                                                                         onLongClick = { messageAction = message }
                                                                                                     ),
                                                                            1280,
                                                                            ContentScale.Crop,
                                                                            fixedBounds = false,
                                                                            showTime = caption.isBlank(),
                                                                            time = time,
                                                                            edited = edited,
                                                                            own = own
                                                                        )
                                                                    }
                                                                } else if (mediaMessages.size > 1) {
                                                                    Box(Modifier.onSizeChanged { mediaWidthPx = it.width }) {
                                                                        Column(
                                                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(LocalChatDimens.mediaCorner)),
                                                                            verticalArrangement = Arrangement.spacedBy(LocalChatDimens.mediaGap)
                                                                        ) {
                                                                            mediaMessages.chunked(2).forEach { pair ->
                                                                                if (pair.size == 2) {
                                                                                    Row(horizontalArrangement = Arrangement.spacedBy(LocalChatDimens.mediaGap)) {
                                                                                        pair.forEach { media ->
                                                                                            Box(
                                                                                                Modifier.weight(1f).aspectRatio(1f)
                                                                                                    .clip(RoundedCornerShape(4.dp))
                                                                                                    .combinedClickable(
                                                                                                         onClick = {
                                                                                                             focusManager.clearFocus()
                                                                                                             keyboardController?.hide()
                                                                                                             viewingMedia = media.mediaUri
                                                                                                         },
                                                                                                         onLongClick = { messageAction = message }
                                                                                                     )
                                                                                            ) {
                                                                                                ChatMediaPreview(media.mediaUri!!, Modifier.fillMaxSize(), 640, ContentScale.Crop, fixedBounds = true)
                                                                                            }
                                                                                        }
                                                                                    }
                                                                                } else {
                                                                                    val media = pair.first()
                                                                                    Box(
                                                                                        Modifier.fillMaxWidth().aspectRatio(2f)
                                                                                            .clip(RoundedCornerShape(4.dp))
                                                                                            .combinedClickable(
                                                                                                         onClick = {
                                                                                                             focusManager.clearFocus()
                                                                                                             keyboardController?.hide()
                                                                                                             viewingMedia = media.mediaUri
                                                                                                         },
                                                                                                         onLongClick = { messageAction = message }
                                                                                                     )
                                                                                    ) {
                                                                                        ChatMediaPreview(media.mediaUri!!, Modifier.fillMaxSize(), 900, ContentScale.Crop, fixedBounds = true)
                                                                                    }
                                                                                }
                                                                            }
                                                                        }
                                                                        if (caption.isBlank()) {
                                                                            MediaTimeChip(time, edited, own, chatUi, Modifier.align(Alignment.BottomEnd).padding(6.dp))
                                                                        }
                                                                    }
                                                                }

                                                                if (caption.isNotBlank()) {
                                                                    TextWithTime(
                                                                        text = caption,
                                                                        time = time,
                                                                        own = own,
                                                                        edited = edited,
                                                                        alignCaptionStart = own && (hasMedia || message.replyToId != null),
                                                                        modifier = (if (hasMedia && mediaWidthPx > 0) {
                                                                            Modifier.width(with(density) { mediaWidthPx.toDp() })
                                                                        } else Modifier).padding(
                                                                            start = if (hasMedia) 8.dp else 0.dp,
                                                                            end = if (hasMedia) 8.dp else 0.dp,
                                                                            top = if (hasMedia) 6.dp else 1.dp,
                                                                            bottom = 1.dp
                                                                        )
                                                                    )
                                                                } else if (!hasMedia) {
                                                                    TextWithTime("", time, own, edited)
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                if (showAvatarColumn && own) {
                                                    Spacer(Modifier.width(LocalChatDimens.messageAvatarGap))
                                                    Box(Modifier.width(LocalChatDimens.messageAvatar), contentAlignment = Alignment.BottomCenter) {
                                                        if (row.lastInRun) AlterChatAvatar(senderAlter, Modifier.size(LocalChatDimens.messageAvatar))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            LocalChatScrollDownButton(
                                visible = feedState.canScrollForward,
                                onClick = { scope.launch { feedState.animateScrollToItem(flatCount - 1, 100_000) } },
                                colors = chatUi,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                            ) {
                                Icon(Icons.Rounded.KeyboardArrowDown, "Вниз", Modifier.size(22.dp), chatUi.secondaryText)
                            }

                            if (coachPreferenceLoaded && !coachSeen) {
                                LocalChatCoach(
                                    "Это ты сейчас пишешь ✍️ Нажми на аватар, чтобы сменить альтера",
                                    chatUi,
                                    onDismiss = { markCoachSeen() },
                                    modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        )

        /* ══════════════════════════════════════════════════════════════════════════════════
         * ОВЕРЛЕИ
         * ══════════════════════════════════════════════════════════════════════════════════ */

        // — кто пишет
        if (senderSheet) {
            ModalBottomSheet(onDismissRequest = { senderSheet = false; senderSearch = "" }) {
                LocalChatSheetHeader("Кто пишет?", "смена отправителя", chatUi, trailing = {
                    IconButton(onClick = { senderSheet = false; senderSearch = "" }) {
                        Icon(Icons.Rounded.Close, "Закрыть", Modifier.size(19.dp), chatUi.secondaryText)
                    }
                })
                LocalChatTextInput(senderSearch, { senderSearch = it }, "Поиск по имени и местоимениям", Modifier.fillMaxWidth(), chatUi)
                val senders = alters.filter {
                    it.id in allowedSenderIds &&
                        ((it.name ?: "").contains(debouncedSenderSearch, true) ||
                            (it.pronouns ?: "").contains(debouncedSenderSearch, true))
                }
                if (senders.isEmpty()) {
                    Text("Никого не нашли", style = LocalChatType.bodyMedium, color = chatUi.secondaryText)
                } else LazyColumn(Modifier.weight(1f).fillMaxWidth().heightIn(max = 420.dp)) {
                    items(senders, key = { it.id }) { alter ->
                        ListItem(
                            headlineContent = { Text(alter.name ?: "Без имени", style = LocalChatType.bodyLarge, color = chatUi.primaryText, fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text(alter.pronouns.orEmpty(), style = LocalChatType.bodySmall, color = chatUi.secondaryText) },
                            leadingContent = { AlterChatAvatar(alter, Modifier.size(LocalChatDimens.rowAvatar)) },
                            trailingContent = {
                                if (alter.id == validSenderId) Icon(Icons.Rounded.Check, "Выбран", Modifier.size(20.dp), chatUi.accent)
                            },
                            modifier = Modifier.fillMaxWidth().clickable {
                                senderId = alter.id
                                senderSheet = false
                                senderSearch = ""
                                coachSeen = true
                            }
                        )
                    }
                }
            }
        }

        // — просмотр фото (с листанием всех изображений открытого чата)
        viewingMedia?.let { startUri ->
            val album = remember(messages, active?.id) {
                messages
                    .filter { it.chatId == active?.id && it.mediaUri != null }
                    .sortedBy { it.createdAt }
            }
            val initialPage = album.indexOfFirst { it.mediaUri == startUri }.coerceAtLeast(0)
            val pagerState = rememberPagerState(
                initialPage = initialPage
            ) { album.size }
            val current = album.getOrNull(pagerState.currentPage)
            val author = current?.senderAlterId?.let { id -> alters.firstOrNull { it.id == id } }
            val zoomScale = remember { mutableFloatStateOf(1f) }
            val zoomOffsetX = remember { mutableFloatStateOf(0f) }
            val zoomOffsetY = remember { mutableFloatStateOf(0f) }
            var zoomAnimationJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
            LaunchedEffect(pagerState.currentPage) {
                zoomAnimationJob?.cancel()
                zoomScale.floatValue = 1f
                zoomOffsetX.floatValue = 0f
                zoomOffsetY.floatValue = 0f
            }
            val offsetY = remember { mutableFloatStateOf(0f) }
            val density = LocalDensity.current
            val scope = rememberCoroutineScope()
            val closeDistancePx = with(density) { 120.dp.toPx() }
            val flingVelocityPx = with(density) { 1000.dp.toPx() }
            var returnAnimationJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
            val dragState = rememberDraggableState { delta ->
                returnAnimationJob?.cancel()
                returnAnimationJob = null
                offsetY.floatValue += delta
            }

            Dialog(
                onDismissRequest = { viewingMedia = null },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                BoxWithConstraints(
                    Modifier.fillMaxSize()
                        .draggable(
                            enabled = !pagerState.isScrollInProgress && zoomScale.floatValue <= 1.001f,
                            orientation = Orientation.Vertical,
                            state = dragState,
                            onDragStopped = { velocity ->
                                val offset = offsetY.floatValue
                                val shouldClose = kotlin.math.abs(offset) > closeDistancePx ||
                                    (kotlin.math.abs(velocity) > flingVelocityPx && offset * velocity > 0f)
                                if (shouldClose) {
                                    viewingMedia = null
                                } else {
                                    returnAnimationJob = scope.launch {
                                        animate(
                                            initialValue = offsetY.floatValue,
                                            targetValue = 0f,
                                            animationSpec = tween(220)
                                        ) { value, _ -> offsetY.floatValue = value }
                                    }
                                }
                            }
                        )
                ) {
                    Box(
                        Modifier.fillMaxSize().background(
                            Color.Black.copy(alpha = 1f - (kotlin.math.abs(offsetY.floatValue) / with(density) { maxHeight.toPx() }).coerceIn(0f, 1f))
                        )
                    )

                    HorizontalPager(
                        state = pagerState,
                        key = { page -> album[page].id },
                        beyondViewportPageCount = 1,
                        userScrollEnabled = offsetY.floatValue == 0f && zoomScale.floatValue <= 1.001f,
                        modifier = Modifier.fillMaxSize().graphicsLayer {
                            translationY = offsetY.floatValue
                        }
                    ) { page ->
                        val message = album[page]
                        Box(
                            Modifier.fillMaxSize()
                                .clipToBounds()
                                .pointerInput(page) {
                                    awaitEachGesture {
                                        var previousCentroid: Offset? = null
                                        var previousDistance = 0f
                                        do {
                                            val event = awaitPointerEvent()
                                            val pressed = event.changes.filter { it.pressed }
                                            if (pressed.size >= 2) {
                                                val centroid = Offset(
                                                    pressed.map { it.position.x }.average().toFloat(),
                                                    pressed.map { it.position.y }.average().toFloat()
                                                )
                                                val distance = pressed.map { (it.position - centroid).getDistance() }
                                                    .average().toFloat()
                                                val previous = previousCentroid
                                                if (previous != null && previousDistance > 0f) {
                                                    zoomAnimationJob?.cancel()
                                                    zoomAnimationJob = null
                                                    val ratio = distance / previousDistance
                                                    val nextScale = (zoomScale.floatValue * ratio).coerceIn(1f, 5f)
                                                    val center = Offset(size.width / 2f, size.height / 2f)
                                                    val previousLocal = previous - center
                                                    val currentLocal = centroid - center
                                                    if (nextScale <= 1.001f) {
                                                        zoomScale.floatValue = 1f
                                                        zoomOffsetX.floatValue = 0f
                                                        zoomOffsetY.floatValue = 0f
                                                    } else {
                                                        zoomScale.floatValue = nextScale
                                                        zoomOffsetX.floatValue = (currentLocal.x - (previousLocal.x - zoomOffsetX.floatValue) * ratio)
                                                            .coerceIn(-size.width * (nextScale - 1f) / 2f, size.width * (nextScale - 1f) / 2f)
                                                        zoomOffsetY.floatValue = (currentLocal.y - (previousLocal.y - zoomOffsetY.floatValue) * ratio)
                                                            .coerceIn(-size.height * (nextScale - 1f) / 2f, size.height * (nextScale - 1f) / 2f)
                                                    }
                                                }
                                                previousCentroid = centroid
                                                previousDistance = distance
                                                event.changes.forEach { if (it.pressed) it.consume() }
                                            } else if (pressed.size == 1 && zoomScale.floatValue > 1.001f) {
                                                zoomAnimationJob?.cancel()
                                                zoomAnimationJob = null
                                                val change = pressed.first()
                                                val delta = change.position - change.previousPosition
                                                zoomOffsetX.floatValue = (zoomOffsetX.floatValue + delta.x)
                                                    .coerceIn(-size.width * (zoomScale.floatValue - 1f) / 2f, size.width * (zoomScale.floatValue - 1f) / 2f)
                                                zoomOffsetY.floatValue = (zoomOffsetY.floatValue + delta.y)
                                                    .coerceIn(-size.height * (zoomScale.floatValue - 1f) / 2f, size.height * (zoomScale.floatValue - 1f) / 2f)
                                                change.consume()
                                                previousCentroid = null
                                                previousDistance = 0f
                                            } else {
                                                previousCentroid = null
                                                previousDistance = 0f
                                            }
                                        } while (event.changes.any { it.pressed })
                                    }
                                }
                                .pointerInput(page) {
                                    detectTapGestures(
                                        onDoubleTap = { tap ->
                                            zoomAnimationJob?.cancel()
                                            val targetScale = if (zoomScale.floatValue > 1.001f) 1f else 2.5f
                                            val center = Offset(size.width / 2f, size.height / 2f)
                                            val localTap = tap - center
                                            val targetX = if (targetScale == 1f) 0f else localTap.x * (1f - targetScale)
                                            val targetY = if (targetScale == 1f) 0f else localTap.y * (1f - targetScale)
                                            val boundedX = targetX.coerceIn(-size.width * (targetScale - 1f) / 2f, size.width * (targetScale - 1f) / 2f)
                                            val boundedY = targetY.coerceIn(-size.height * (targetScale - 1f) / 2f, size.height * (targetScale - 1f) / 2f)
                                            zoomAnimationJob = scope.launch {
                                                launch {
                                                    animate(zoomScale.floatValue, targetScale, animationSpec = tween(220)) { value, _ ->
                                                        zoomScale.floatValue = value
                                                    }
                                                }
                                                launch {
                                                    animate(zoomOffsetX.floatValue, boundedX, animationSpec = tween(220)) { value, _ ->
                                                        zoomOffsetX.floatValue = value
                                                    }
                                                }
                                                launch {
                                                    animate(zoomOffsetY.floatValue, boundedY, animationSpec = tween(220)) { value, _ ->
                                                        zoomOffsetY.floatValue = value
                                                    }
                                                }
                                            }
                                        }
                                    )
                                }
                                .graphicsLayer {
                                    val isCurrentPage = page == pagerState.currentPage
                                    scaleX = if (isCurrentPage) zoomScale.floatValue else 1f
                                    scaleY = if (isCurrentPage) zoomScale.floatValue else 1f
                                    translationX = if (isCurrentPage) zoomOffsetX.floatValue else 0f
                                    translationY = if (isCurrentPage) zoomOffsetY.floatValue else 0f
                                }
                        ) {
                            ChatMediaPreview(
                                message.mediaUri.orEmpty(),
                                Modifier.fillMaxSize().padding(12.dp),
                                2048,
                                ContentScale.Fit,
                                fixedBounds = true
                            )
                        }
                    }

                    Column(
                        Modifier.align(Alignment.TopStart)
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(12.dp)
                            .graphicsLayer { alpha = 1f - (kotlin.math.abs(offsetY.floatValue) / with(density) { maxHeight.toPx() }).coerceIn(0f, 1f) }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AlterChatAvatar(author, Modifier.size(38.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(current?.senderName ?: "Изображение", style = LocalChatType.bodyLarge, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (current != null) "${dayLabel(current.createdAt / 86_400_000L)} · ${clock(current.createdAt)}" else "",
                                    style = LocalChatType.labelSmall, color = Color.White.copy(alpha = .7f)
                                )
                            }
                            IconButton(onClick = { viewingMedia = null }) {
                                Icon(Icons.Rounded.Close, "Закрыть", Modifier.size(22.dp), Color.White)
                            }
                        }
                    }

                    if (current != null) {
                        LocalChatMediaActions(
                            modifier = Modifier.align(Alignment.TopEnd)
                                .statusBarsPadding().padding(top = 62.dp, end = 12.dp),
                            onEdit = {
                                beginCaptionEdit(current)
                                viewingMedia = null
                            },
                            onDelete = {
                                val deleting = current
                                val currentIndex = pagerState.currentPage
                                scope.launch {
                                    val nextIndex = when {
                                        album.size <= 1 -> -1
                                        currentIndex < album.lastIndex -> currentIndex + 1
                                        else -> currentIndex - 1
                                    }
                                    val next = album.getOrNull(nextIndex)
                                    runCatching {
                                        if (nextIndex >= 0) pagerState.scrollToPage(nextIndex)
                                        store.deletePhoto(deleting.id)
                                    }.onSuccess {
                                        if (reply == deleting.id) reply = null
                                        if (editing?.id == deleting.id) {
                                            editing = null
                                            editDraft = ""
                                        }
                                        if (messageAction?.id == deleting.id) messageAction = null
                                        viewingMedia = next?.mediaUri
                                    }.onFailure {
                                        platform.showAlert(it.message ?: "Не удалось удалить изображение.")
                                    }
                                }
                            }
                        )
                    }

                    if (album.size > 1) {
                        Text(
                            "${pagerState.currentPage + 1} / ${album.size}",
                            style = LocalChatType.labelMedium,
                            color = Color.White.copy(alpha = .8f),
                            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 62.dp)
                                .clip(CircleShape).background(Color.Black.copy(alpha = .45f)).padding(horizontal = 10.dp, vertical = 4.dp)
                                .graphicsLayer { alpha = 1f - (kotlin.math.abs(offsetY.floatValue) / with(density) { maxHeight.toPx() }).coerceIn(0f, 1f) }
                        )
                    }

                    if (current != null && current.text.isNotBlank()) {
                        Text(
                            current.text,
                            style = LocalChatType.bodyMedium,
                            color = Color.White.copy(alpha = .9f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(20.dp)
                                .graphicsLayer { alpha = 1f - (kotlin.math.abs(offsetY.floatValue) / with(density) { maxHeight.toPx() }).coerceIn(0f, 1f) }
                        )
                    }
                }
            }
        }

        // — участники группы
        participantsTarget?.let { target ->
            val filtered = alters.filter {
                (it.name ?: "").contains(debouncedParticipantSearch, true) ||
                    (it.pronouns ?: "").contains(debouncedParticipantSearch, true)
            }
            ModalBottomSheet(onDismissRequest = { participantsTarget = null }) {
                LocalChatSheetHeader("Участники группы", "Выбрано: ${editParticipantIds.size} · минимум 2", chatUi, trailing = {
                    IconButton(onClick = { participantsTarget = null }) {
                        Icon(Icons.Rounded.Close, "Закрыть", Modifier.size(19.dp), chatUi.secondaryText)
                    }
                })
                LocalChatTextInput(participantSearch, { participantSearch = it }, "Поиск", Modifier.fillMaxWidth(), chatUi)
                participantError?.let { Text(it, style = LocalChatType.bodySmall, color = chatUi.danger) }
                LazyColumn(Modifier.weight(1f).fillMaxWidth().heightIn(max = 420.dp)) {
                    items(filtered, key = { it.id }) { alter ->
                        ListItem(
                            headlineContent = { Text(alter.name ?: "Без имени", style = LocalChatType.bodyLarge, color = chatUi.primaryText, fontWeight = FontWeight.SemiBold) },
                            supportingContent = { Text(alter.pronouns.orEmpty(), style = LocalChatType.bodySmall, color = chatUi.secondaryText) },
                            leadingContent = { AlterChatAvatar(alter, Modifier.size(38.dp)) },
                            trailingContent = {
                                Checkbox(alter.id in editParticipantIds, { checked ->
                                    editParticipantIds = if (checked) editParticipantIds + alter.id else editParticipantIds - alter.id
                                    participantError = null
                                })
                            },
                            modifier = Modifier.fillMaxWidth().clickable {
                                editParticipantIds = if (alter.id in editParticipantIds) editParticipantIds - alter.id else editParticipantIds + alter.id
                                participantError = null
                            }
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { participantsTarget = null }) {
                        Text("Отмена", style = LocalChatType.bodyMedium, color = chatUi.secondaryText)
                    }
                    Button(enabled = editParticipantIds.size >= 2, onClick = {
                        val validIds = alters.map { it.id }.toSet()
                        val ids = editParticipantIds.filter { it in validIds }.distinct()
                        if (ids.size < 2) {
                            participantError = "В группе должно остаться минимум два доступных участника."
                        } else scope.launch {
                            runCatching { store.updateGroupParticipants(target.id, ids) }
                                .onSuccess {
                                    if (senderId !in ids) senderId = ids.first()
                                    participantsTarget = null
                                }
                                .onFailure { participantError = it.message ?: "Не удалось сохранить участников." }
                        }
                    }) {
                        Text("Сохранить", style = LocalChatType.bodyMedium, color = chatUi.onAccent, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // — действия по сообщению
        messageAction?.let { message ->
            ModalBottomSheet(onDismissRequest = { messageAction = null }) {
                LocalChatSheetHeader("Сообщение", "${message.senderName} · ${clock(message.createdAt)}", chatUi)
                LocalChatAction("Ответить", {
                    reply = message.id
                    editing = null
                    messageAction = null
                }, colors = chatUi, modifier = Modifier.fillMaxWidth(),
                    leading = { Icon(Icons.AutoMirrored.Rounded.Reply, null, Modifier.size(20.dp), chatUi.secondaryText) })
                if (message.senderAlterId == validSenderId) {
                    LocalChatAction("Изменить", {
                        beginCaptionEdit(message)
                    }, colors = chatUi, modifier = Modifier.fillMaxWidth(),
                        leading = { Icon(Icons.Rounded.Edit, null, Modifier.size(20.dp), chatUi.secondaryText) })
                }
                LocalChatAction("Копировать текст", {
                    clipboard.setText(AnnotatedString(message.text))
                    messageAction = null
                }, colors = chatUi, modifier = Modifier.fillMaxWidth(),
                    leading = { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(20.dp), chatUi.secondaryText) })
                LocalChatAction("Удалить", {
                    messageDeleteTarget = message
                    messageAction = null
                }, colors = chatUi, modifier = Modifier.fillMaxWidth(),
                    leading = { Icon(Icons.Rounded.Delete, null, Modifier.size(20.dp), chatUi.danger) })
            }
        }
    }

    messageDeleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { messageDeleteTarget = null },
            title = { Text("Удалить сообщение?", style = LocalChatType.titleLarge, color = chatUi.primaryText) },
            text = { Text("Сообщение будет удалено из локального чата.", style = LocalChatType.bodyMedium, color = chatUi.secondaryText) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { store.deleteMessage(target.id) }
                            .onSuccess { clearDeletedUiReferences(target.id, target.mediaUri) }
                            .onFailure { platform.showAlert(it.message ?: "Не удалось удалить сообщение.") }
                    }
                    messageDeleteTarget = null
                }) {
                    Text("Удалить", style = LocalChatType.bodyMedium, color = chatUi.danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { messageDeleteTarget = null }) {
                    Text("Отмена", style = LocalChatType.bodyMedium, color = chatUi.secondaryText)
                }
            }
        )
    }

    // — новый чат: сегменты «Личный / Группа»
    if (createDialog) {
        val isDirect = createMode == 0
        val searchValue = if (isDirect) directSearch else groupSearch
        val filtered = alters.filter {
            (it.name ?: "").contains(if (isDirect) debouncedDirectSearch else debouncedGroupSearch, true) ||
                (it.pronouns ?: "").contains(if (isDirect) debouncedDirectSearch else debouncedGroupSearch, true)
        }
        val ready = if (isDirect) directFirst >= 0 && directSecond >= 0 else groupMembers.isNotEmpty() && !groupCreating
        ModalBottomSheet(onDismissRequest = { createDialog = false }) {
            LocalChatSheetHeader("Новый чат", if (isDirect) "два участника" else "группа", chatUi, trailing = {
                IconButton(onClick = { createDialog = false }) {
                    Icon(Icons.Rounded.Close, "Закрыть", Modifier.size(19.dp), chatUi.secondaryText)
                }
            })
            LocalChatSegmented(
                options = listOf("Личный", "Группа"),
                selected = createMode,
                onSelect = { createMode = it; groupError = null },
                colors = chatUi
            )
            if (!isDirect) {
                LocalChatTextInput(
                    groupName, { groupName = it }, "Название группы", Modifier.fillMaxWidth(), chatUi,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
                )
            }
            LocalChatTextInput(
                searchValue,
                { if (isDirect) directSearch = it else groupSearch = it },
                "Поиск по имени и местоимениям",
                Modifier.fillMaxWidth(), chatUi
            )
            Text(
                if (isDirect) "Выбрано ${listOf(directFirst, directSecond).count { it >= 0 }} из 2"
                else "Выбрано участников: ${groupMembers.size}",
                style = LocalChatType.labelMedium,
                color = chatUi.secondaryText
            )
            groupError?.let { Text(it, style = LocalChatType.bodySmall, color = chatUi.danger) }
            LazyColumn(Modifier.weight(1f).fillMaxWidth().heightIn(max = 340.dp)) {
                items(filtered, key = { it.id }) { alter ->
                    val chosen = if (isDirect) alter.id == directFirst || alter.id == directSecond else alter.id in groupMembers
                    ListItem(
                        headlineContent = { Text(alter.name ?: "Без имени", style = LocalChatType.bodyLarge, color = chatUi.primaryText, fontWeight = FontWeight.SemiBold) },
                        supportingContent = { Text(alter.pronouns.orEmpty(), style = LocalChatType.bodySmall, color = chatUi.secondaryText) },
                        leadingContent = { AlterChatAvatar(alter, Modifier.size(38.dp)) },
                        trailingContent = {
                            if (isDirect) {
                                Box(
                                    Modifier.size(22.dp).clip(CircleShape)
                                        .background(if (chosen) chatUi.accent else Color.Transparent)
                                        .border(2.dp, if (chosen) chatUi.accent else chatUi.secondaryText, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (chosen) Icon(Icons.Rounded.Check, null, Modifier.size(13.dp), chatUi.onAccent)
                                }
                            } else {
                                Checkbox(chosen, { checked ->
                                    groupMembers = if (checked) groupMembers + alter.id else groupMembers - alter.id
                                    groupError = null
                                })
                            }
                        },
                        modifier = Modifier.fillMaxWidth().clickable {
                            if (isDirect) {
                                when {
                                    alter.id == directFirst -> { directFirst = directSecond; directSecond = -1 }
                                    alter.id == directSecond -> directSecond = -1
                                    directFirst < 0 -> directFirst = alter.id
                                    directSecond < 0 -> directSecond = alter.id
                                    else -> directSecond = alter.id
                                }
                            } else {
                                groupMembers = if (alter.id in groupMembers) groupMembers - alter.id else groupMembers + alter.id
                                groupError = null
                            }
                        }
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { createDialog = false }) {
                    Text("Отмена", style = LocalChatType.bodyMedium, color = chatUi.accent)
                }
                Button(
                    enabled = ready,
                    onClick = {
                    if (isDirect) {
                        val firstIdToCreate = directFirst
                        val secondIdToCreate = directSecond
                        val directTitleToCreate = alterName(firstIdToCreate)
                        groupCreating = true
                        groupError = null
                        scope.launch {
                            runCatching {
                                val created = store.createDirect(firstIdToCreate, directTitleToCreate, secondIdToCreate)
                                runCatching { store.markOpened(created.id) }
                                created
                            }.onSuccess { created ->
                                active = created
                                onChatOpenChanged(true)
                                senderId = firstIdToCreate
                                createDialog = false
                                directFirst = -1
                                directSecond = -1
                                directSearch = ""
                            }.onFailure { error ->
                                groupError = error.message?.takeIf { it.isNotBlank() }
                                    ?: "Не удалось создать личный чат. Проверьте выбранных участников и попробуйте ещё раз."
                            }
                            groupCreating = false
                        }
                    } else {
                        val available = alters.asSequence().map { it.id }.toSet()
                        val participantIds = groupMembers.filter { it in available }.distinct()
                        val groupTitleToCreate = groupName
                        if (participantIds.isEmpty()) {
                            groupError = "Выберите хотя бы одного доступного участника."
                        } else {
                            groupCreating = true
                            groupError = null
                            scope.launch {
                                runCatching { store.createGroup(groupTitleToCreate, participantIds) }
                                    .onSuccess { created ->
                                        active = chats.firstOrNull { it.id == created.id } ?: created
                                        onChatOpenChanged(true)
                                        senderId = participantIds.first()
                                        runCatching { store.markOpened(created.id) }
                                        createDialog = false
                                        groupName = ""
                                        groupMembers = emptySet()
                                        groupSearch = ""
                                    }
                                    .onFailure { error ->
                                        groupError = error.message?.takeIf { it.isNotBlank() }
                                            ?: "Не удалось сохранить группу. Попробуйте ещё раз."
                                    }
                                groupCreating = false
                            }
                        }
                    }
                }) {
                    Text(
                        when {
                            groupCreating && !isDirect -> "Создание…"
                            isDirect -> "Создать / открыть"
                            else -> "Создать группу"
                        },
                        style = LocalChatType.bodyMedium,
                        color = if (ready) chatUi.onAccent else chatUi.primaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
    }

    // — переименовать
    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Переименовать чат", style = LocalChatType.titleLarge, color = chatUi.primaryText) },
            text = {
                LocalChatTextInput(renameDraft, { renameDraft = it }, "Название", Modifier.fillMaxWidth(), chatUi)
            },
            confirmButton = {
                TextButton(enabled = renameDraft.isNotBlank(), onClick = {
                    val titleToSave = renameDraft
                    scope.launch {
                        runCatching { store.renameChat(target.id, titleToSave) }
                            .onFailure { platform.showAlert(it.message ?: "Не удалось переименовать чат") }
                    }
                    renameTarget = null
                }) { Text("Сохранить", style = LocalChatType.bodyMedium, color = chatUi.accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text("Отмена", style = LocalChatType.bodyMedium, color = chatUi.secondaryText)
                }
            }
        )
    }

    // — очистить историю (чат и его настройки остаются)
    clearHistoryTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { clearHistoryTarget = null },
            title = { Text("Очистить историю?", style = LocalChatType.titleLarge, color = chatUi.primaryText) },
            text = {
                Text(
                    "Все сообщения и вложения чата «${chatTitle(target)}» будут удалены. Сам чат, участники и аватар останутся.",
                    style = LocalChatType.bodyMedium,
                    color = chatUi.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { store.deleteChat(target.id, clearOnly = true) }
                            .onSuccess {
                                if (active?.id == target.id) {
                                    reply = null
                                    cancelMessageEdit()
                                    messageSearch = ""
                                    messageSearchVisible = false
                                    viewingMedia = null
                                    highlighted = null
                                }
                            }
                            .onFailure { platform.showAlert(it.message ?: "Не удалось очистить историю чата.") }
                    }
                    clearHistoryTarget = null
                }) {
                    Text("Очистить", style = LocalChatType.bodyMedium, color = chatUi.danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { clearHistoryTarget = null }) {
                    Text("Отмена", style = LocalChatType.bodyMedium, color = chatUi.secondaryText)
                }
            }
        )
    }

    // — удалить чат (отдельно от очистки истории)
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Удалить чат?", style = LocalChatType.titleLarge, color = chatUi.primaryText) },
            text = {
                Text(
                    "«${chatTitle(target)}», сообщения, аватар и локальные вложения будут удалены без возможности восстановления.",
                    style = LocalChatType.bodyMedium,
                    color = chatUi.secondaryText
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { store.deleteChat(target.id, clearOnly = false) }
                            .onSuccess {
                                if (active?.id == target.id) {
                                    active = null
                                    onChatOpenChanged(false)
                                    reply = null
                                    cancelMessageEdit()
                                    messageSearch = ""
                                    messageSearchVisible = false
                                    viewingMedia = null
                                }
                            }
                            .onFailure { platform.showAlert(it.message ?: "Не удалось удалить чат.") }
                    }
                    deleteTarget = null
                }) {
                    Text("Удалить", style = LocalChatType.bodyMedium, color = chatUi.danger, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Отмена", style = LocalChatType.bodyMedium, color = chatUi.secondaryText)
                }
            }
        )
    }

    // — действия по чату (долгий тап в списке и в чате)
    actionChat?.let { target ->
        val unread = messages.count { it.chatId == target.id && it.createdAt > target.lastOpenedAt }
        ModalBottomSheet(onDismissRequest = { actionChat = null }) {
            LocalChatSheetHeader(chatTitle(target), chatStatus(target), chatUi)
            LocalChatAction("Переименовать", { actionChat = null; renameTarget = target; renameDraft = target.title },
                colors = chatUi, modifier = Modifier.fillMaxWidth(),
                leading = { Icon(Icons.Rounded.Edit, null, Modifier.size(20.dp), chatUi.secondaryText) })
            if (unread > 0) {
                LocalChatAction("Отметить прочитанным", {
                    actionChat = null
                    scope.launch { store.markOpened(target.id) }
                }, colors = chatUi, modifier = Modifier.fillMaxWidth(),
                    leading = { Icon(Icons.Rounded.DoneAll, null, Modifier.size(20.dp), chatUi.secondaryText) })
            }
            if (target.type != ChatType.GENERAL) {
                LocalChatAction(if (target.userPinned) "Открепить" else "Закрепить", {
                    actionChat = null
                    scope.launch { store.setUserPinned(target.id, !target.userPinned) }
                }, colors = chatUi, modifier = Modifier.fillMaxWidth(),
                    leading = { Icon(Icons.Rounded.PushPin, null, Modifier.size(20.dp), chatUi.secondaryText) })
            }
            LocalChatAction(
                "Очистить историю",
                { actionChat = null; clearHistoryTarget = target },
                colors = chatUi, modifier = Modifier.fillMaxWidth(),
                leading = { Icon(Icons.Rounded.Delete, null, Modifier.size(20.dp), chatUi.danger) }
            )
            if (target.type != ChatType.GENERAL) {
                LocalChatAction(
                    "Удалить чат",
                    { actionChat = null; deleteTarget = target },
                    colors = chatUi, modifier = Modifier.fillMaxWidth(),
                    leading = { Icon(Icons.Rounded.Delete, null, Modifier.size(20.dp), chatUi.danger) }
                )
            }
        }
    }

    if (avatarCropState != null) {
        ImageCropperDialog(
            state = avatarCropState,
            style = cropperStyle(
                shapes = listOf(RectCropShape),
                aspects = listOf(AspectRatio(1, 1))
            ),
            cropControls = { BareControls(it) }
        )
    }


}

/* ============================================================================================
 * АВАТАРЫ
 * ============================================================================================ */
@Composable
internal fun ChatAvatar(
    chat: ChatEntity,
    title: String,
    alters: List<Alter>,
    fallbackAlterId: Int?,
    modifier: Modifier = Modifier
) {
    val chatUi = rememberLocalChatColors()
    if (chat.type == ChatType.DIRECT && chat.avatarUri == null) {
        AlterChatAvatar(alters.firstOrNull { it.id == fallbackAlterId }, modifier)
        return
    }
    val avatarUri = chat.avatarUri
    val bitmap by produceState<ImageBitmap?>(initialValue = null, chat.id, avatarUri) {
        value = avatarUri?.takeIf { it.startsWith("file://") }?.let { loadLocalAvatarImage(it) }
    }
    val loaded = bitmap
    if (loaded != null) {
        Box(modifier.clip(CircleShape)) {
            Image(bitmap = loaded, contentDescription = "$title avatar", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    } else if (chat.type == ChatType.GENERAL) {
        Box(
            modifier.clip(CircleShape).background(Brush.linearGradient(listOf(chatUi.accent, chatUi.accentDeep))),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.Group, null, Modifier.size(24.dp), chatUi.onAccent) }
    } else {
        LocalChatGradientAvatar(chat.id.hashCode(), title, modifier)
    }
}

private val localChatAvatarBitmapCache = mutableMapOf<String, ImageBitmap>()

@Composable
private fun AlterChatAvatar(alter: Alter?, modifier: Modifier = Modifier) {
    val chatUi = rememberLocalChatColors()
    if (alter == null) {
        Box(modifier.clip(CircleShape).background(chatUi.elevated), contentAlignment = Alignment.Center) {
            Text("?", style = LocalChatType.titleMedium, color = chatUi.secondaryText)
        }
        return
    }
    val localAvatarUrl = alter.avatarUrl?.takeIf { it.startsWith("file://") }
    val bitmap by produceState<ImageBitmap?>(initialValue = localAvatarUrl?.let { localChatAvatarBitmapCache[it] }, alter.id, localAvatarUrl) {
        value = localAvatarUrl?.let { uri ->
            localChatAvatarBitmapCache[uri] ?: loadLocalAvatarImage(uri)?.also { loaded ->
                localChatAvatarBitmapCache[uri] = loaded
            }
        }
    }
    val loaded = bitmap
    if (loaded != null) {
        Box(modifier.clip(CircleShape)) {
            Image(
                bitmap = loaded,
                contentDescription = "${alter.name ?: "Альтер"} avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        LocalChatGradientAvatar(alter.id, alter.name ?: "?", modifier, textStyle = LocalChatType.bodyLarge)
    }
}

/* ============================================================================================
 * ВРЕМЯ. Все отображаемые часы и календарные дни вычисляются в системной временной зоне.
 * ============================================================================================ */
private fun localDateTime(ms: Long) =
    Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault())

private fun localDay(ms: Long): Long =
    localDateTime(ms).date.toEpochDays().toLong()

private fun clock(ms: Long): String {
    val time = localDateTime(ms).time
    return "${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
}

private val monthGenitive = listOf(
    "января", "февраля", "марта", "апреля", "мая", "июня",
    "июля", "августа", "сентября", "октября", "ноября", "декабря"
)
private val monthShort = listOf("янв", "фев", "мар", "апр", "мая", "июн", "июл", "авг", "сен", "окт", "ноя", "дек")

/** Гражданская дата из номера дня от эпохи (алгоритм civil_from_days, без зависимостей). */
private fun civilFromDays(days: Long): Triple<Int, Int, Int> {
    val z = days + 719468
    val era = (if (z >= 0) z else z - 146096) / 146097
    val doe = z - era * 146097
    val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
    val y = yoe + era * 400
    val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
    val mp = (5 * doy + 2) / 153
    val d = doy - (153 * mp + 2) / 5 + 1
    val m = if (mp < 10) mp + 3 else mp - 9
    return Triple((if (m <= 2) y + 1 else y).toInt(), m.toInt(), d.toInt())
}

private fun dayLabel(day: Long): String {
    val date = LocalDate.fromEpochDays(day.toInt())
    val today = Instant.fromEpochMilliseconds(kotlin.time.Clock.System.now().toEpochMilliseconds()).toLocalDateTime(TimeZone.currentSystemDefault()).date
    return when (today.toEpochDays() - date.toEpochDays()) {
        0L -> "Сегодня"
        1L -> "Вчера"
        else -> {
            val (y, m, d) = Triple(date.year, date.monthNumber, date.dayOfMonth)
            "$d ${monthGenitive[(m - 1).coerceIn(0, 11)]}" + if (y != today.year) " $y" else ""
        }
    }
}

private fun listClock(ms: Long): String {
    val date = localDateTime(ms).date
    val today = Instant.fromEpochMilliseconds(kotlin.time.Clock.System.now().toEpochMilliseconds()).toLocalDateTime(TimeZone.currentSystemDefault()).date
    return when (today.toEpochDays() - date.toEpochDays()) {
        0L -> clock(ms)
        1L -> "Вчера"
        else -> {
            val (y, m, d) = Triple(date.year, date.monthNumber, date.dayOfMonth)
            if (y == today.year) "$d ${monthShort[(m - 1).coerceIn(0, 11)]}"
            else "${d.toString().padStart(2, '0')}.${m.toString().padStart(2, '0')}.${(y % 100).toString().padStart(2, '0')}"
        }
    }
}

/* ============================================================================================
 * ТЕКСТ + ВРЕМЯ ВНУТРИ ПУЗЫРЯ (время и галочки встроены в поток текста и не налезают на него)
 * ============================================================================================ */
@Composable
private fun TextWithTime(
    text: String,
    time: String,
    own: Boolean = false,
    edited: Boolean = false,
    alignCaptionStart: Boolean = false,
    modifier: Modifier = Modifier
) {
    val chatUi = rememberLocalChatColors()
    val label = if (edited) "изменено · $time" else time
    val metaColor = if (own) chatUi.outgoingText else chatUi.secondaryText
    val density = LocalDensity.current
    val gapPx = with(density) { 6.dp.roundToPx() }
    val fitPaddingPx = with(density) { 2.dp.roundToPx() }
    val lineOverlapPx = with(density) { 0.dp.roundToPx() }

    val measurePolicy = remember(text, gapPx, fitPaddingPx, lineOverlapPx) {
        object : MeasurePolicy {
            override fun MeasureScope.measure(
                measurables: List<Measurable>,
                constraints: Constraints
            ): MeasureResult {
                val loose = constraints.copy(minWidth = 0, minHeight = 0)
                if (text.isBlank()) {
                    val meta = measurables.single().measure(loose)
                    val width = meta.width.coerceIn(constraints.minWidth, constraints.maxWidth)
                    val height = meta.height.coerceIn(constraints.minHeight, constraints.maxHeight)
                    return layout(width, height) {
                        meta.place(width - meta.width, 0)
                    }
                }

                val body = measurables[0].measure(loose)
                val meta = measurables[1].measure(loose)
                // Avoid a second-frame height change after asynchronous text layout.
                val fitsOnLastLine = body.width + gapPx + meta.width <= constraints.maxWidth
                val contentWidth = if (fitsOnLastLine) {
                    maxOf(body.width, body.width + gapPx + meta.width)
                } else {
                    maxOf(body.width, meta.width)
                }
                val contentHeight = if (fitsOnLastLine) {
                    maxOf(body.height, meta.height) + fitPaddingPx
                } else {
                    body.height + meta.height - lineOverlapPx
                }
                val width = contentWidth.coerceIn(constraints.minWidth, constraints.maxWidth)
                val height = maxOf(contentHeight, body.height, meta.height).coerceIn(constraints.minHeight, constraints.maxHeight)

                return layout(width, height) {
                    body.place(0, 0)
                    meta.place(width - meta.width, height - meta.height)
                }
            }

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int
            ): Int {
                if (text.isBlank()) return measurables.single().maxIntrinsicWidth(height)
                return measurables[0].maxIntrinsicWidth(height) +
                    gapPx + measurables[1].maxIntrinsicWidth(height)
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int
            ): Int {
                if (text.isBlank()) return measurables.single().minIntrinsicWidth(height)
                return maxOf(
                    measurables[0].minIntrinsicWidth(height),
                    measurables[1].minIntrinsicWidth(height)
                )
            }
        }
    }

    Layout(
        content = {
            if (text.isNotBlank()) {
                BasicText(
                    text = text,
                    style = LocalChatType.bubble.copy(color = if (own) chatUi.outgoingText else chatUi.primaryText, textAlign = TextAlign.Start)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(label, style = LocalChatType.meta, color = metaColor, maxLines = 1)
                if (own) Icon(Icons.Rounded.DoneAll, null, Modifier.size(14.dp), metaColor)
            }
        },
        modifier = modifier.fillMaxWidth().widthIn(max = LocalChatDimens.bubbleMaxWidth),
        measurePolicy = measurePolicy
    )
}

@Composable
private fun MediaTimeChip(
    time: String,
    edited: Boolean,
    own: Boolean,
    chatUi: LocalChatColors,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.clip(CircleShape).background(Color.Black.copy(alpha = .45f)).padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(if (edited) "изм. · $time" else time, style = LocalChatType.meta, color = Color.White)
        if (own) Icon(Icons.Rounded.DoneAll, null, Modifier.size(13.dp), Color(0xFF9BE29B))
    }
}

@Composable
private fun LocalChatMediaActions(
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = .62f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onEdit),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Edit, "Изменить подпись", Modifier.size(17.dp), Color.White)
        }
        Box(
            Modifier.size(32.dp).clip(CircleShape).clickable(onClick = onDelete),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Delete, "Удалить фото", Modifier.size(17.dp), Color.White)
        }
    }
}

/* ============================================================================================
 * ГРУППИРОВКА: альбомы (groupId) + дни + «серии» одного отправителя + метка непрочитанных
 * ============================================================================================ */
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

private data class LocalChatRenderRow(
    val key: String,
    val group: LocalChatMessageGroup? = null,
    val unread: Boolean = false,
    val firstInRun: Boolean = true,
    val lastInRun: Boolean = true
)

private data class LocalChatDaySection(
    val key: String,
    val label: String,
    val rows: List<LocalChatRenderRow>
)

private fun buildLocalChatSections(
    groups: List<LocalChatMessageGroup>,
    firstUnreadId: String?
): List<LocalChatDaySection> {
    if (groups.isEmpty()) return emptyList()
    val flags = groups.mapIndexed { i, g ->
        val prev = groups.getOrNull(i - 1)
        val next = groups.getOrNull(i + 1)
        val start = g.messages.first()
        val end = g.messages.last()
        val samePrev = prev != null &&
            prev.messages.first().senderAlterId == start.senderAlterId &&
            start.createdAt - prev.messages.last().createdAt < 300_000L &&
            localDay(prev.messages.last().createdAt) == localDay(start.createdAt)
        val sameNext = next != null &&
            next.messages.first().senderAlterId == start.senderAlterId &&
            next.messages.first().createdAt - end.createdAt < 300_000L &&
            localDay(next.messages.first().createdAt) == localDay(end.createdAt)
        !samePrev to !sameNext
    }.toMutableList()

    val unreadIndex = if (firstUnreadId == null) -1
    else groups.indexOfFirst { g -> g.messages.any { it.id == firstUnreadId } }
    if (unreadIndex >= 0) {
        flags[unreadIndex] = true to flags[unreadIndex].second
        if (unreadIndex > 0) flags[unreadIndex - 1] = flags[unreadIndex - 1].first to true
    }

    val byDay = LinkedHashMap<Long, MutableList<LocalChatRenderRow>>()
    groups.forEachIndexed { i, g ->
        val day = localDay(g.messages.last().createdAt)
        val bucket = byDay.getOrPut(day) { mutableListOf() }
        if (i == unreadIndex) bucket += LocalChatRenderRow(key = "unread-$firstUnreadId", unread = true)
        bucket += LocalChatRenderRow(
            key = g.messages.first().id,
            group = g,
            firstInRun = flags[i].first,
            lastInRun = flags[i].second
        )
    }
    return byDay.map { (day, rows) -> LocalChatDaySection("day-$day", dayLabel(day), rows) }
}

/* ============================================================================================
 * ПРЕВЬЮ МЕДИА (сигнатура сохранена)
 * ============================================================================================ */
private val localChatMediaAspectRatioCache = mutableMapOf<String, Float>()

@Composable
private fun ChatMediaPreview(
    uri: String,
    modifier: Modifier = Modifier,
    maxSide: Int = 480,
    contentScale: ContentScale = ContentScale.Fit,
    fixedBounds: Boolean = false,
    showTime: Boolean = false,
    time: String = "",
    edited: Boolean = false,
    own: Boolean = false
) {
    val chatUi = rememberLocalChatColors()
    val animated = uri.endsWith(".gif", true) || uri.endsWith(".webp", true)
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri, maxSide) {
        value = loadLocalChatMediaImage(uri, maxSide)
    }
    val ratio = bitmap?.let {
        (it.width.toFloat() / it.height.toFloat()).coerceIn(.35f, 3f).also { measured ->
            localChatMediaAspectRatioCache[uri] = measured
        }
    } ?: localChatMediaAspectRatioCache[uri] ?: 1f
    Box(
        modifier = if (fixedBounds) modifier else modifier.aspectRatio(ratio).heightIn(max = LocalChatDimens.mediaMaxHeight),
        contentAlignment = Alignment.Center
    ) {
        if (animated) {
            LocalChatAnimatedMedia(uri, Modifier.fillMaxSize(), contentScale)
        } else {
            val loaded = bitmap
            if (loaded != null) {
                Image(
                    loaded,
                    contentDescription = "Изображение в сообщении",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = contentScale
                )
            } else {
                Box(Modifier.fillMaxSize().background(chatUi.elevated), contentAlignment = Alignment.Center) {
                    Text("Загрузка изображения…", style = LocalChatType.labelSmall, color = chatUi.secondaryText)
                }
            }
        }
        if (showTime) {
            MediaTimeChip(time, edited, own, chatUi, Modifier.align(Alignment.BottomEnd).padding(6.dp))
        }
    }
}