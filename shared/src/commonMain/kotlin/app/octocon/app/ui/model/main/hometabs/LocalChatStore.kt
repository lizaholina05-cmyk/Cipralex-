package app.octocon.app.ui.model.main.hometabs

import app.octocon.app.api.model.ChatEntity
import app.octocon.app.api.model.ChatType
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.utils.PlatformUtilities
import app.octocon.app.utils.LocalChatMedia
import app.octocon.app.utils.generateUUID
import app.octocon.app.utils.globalSerializer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString

/**
 * Device-local chat store. It deliberately has no API/client dependency and never performs
 * network operations. Writes are serialized and dispatched to IO.
 */
class LocalChatStore(private val platform: PlatformUtilities) {
  val debugInstanceId: String = generateUUID()

  init { LocalChatDiagnostics.log("LocalChatStore", "CREATED store=$debugInstanceId") }
  private val mutex = Mutex()
  private val _chats = MutableStateFlow<List<ChatEntity>>(emptyList())
  val chats: StateFlow<List<ChatEntity>> = _chats
  private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
  val messages: StateFlow<List<MessageEntity>> = _messages
  private val _isLoaded = MutableStateFlow(false)
  val isLoaded: StateFlow<Boolean> = _isLoaded
  private val _loadError = MutableStateFlow<String?>(null)
  val loadError: StateFlow<String?> = _loadError

  // Exact persisted snapshots detect backup restores and any JSON writes made outside this store.
  private var persistedChatsJson: String? = null
  private var persistedMessagesJson: String? = null
  private var persistedChatsRevision: String? = null
  private var persistedMessagesRevision: String? = null

  suspend fun load(reason: String = "unspecified", force: Boolean = false) {
    val loadId = generateUUID()
    LocalChatDiagnostics.log("LocalChatStore", "LOAD REQUESTED store=$debugInstanceId load=$loadId reason=$reason force=$force")
    mutex.withLock {
      LocalChatDiagnostics.log("LocalChatStore", "LOAD STARTED store=$debugInstanceId load=$loadId chatsBefore=${_chats.value.size} messagesBefore=${_messages.value.size}")
      try {
        if (_isLoaded.value && !force) ensureFreshFromDiskLocked() else refreshFromDiskLocked()
        _loadError.value = null
        _isLoaded.value = true
        LocalChatDiagnostics.log("LocalChatStore", "LOAD COMPLETED store=$debugInstanceId load=$loadId chats=${_chats.value.size} messages=${_messages.value.size}")
      } catch (error: CancellationException) {
        throw error
      } catch (error: Throwable) {
        _loadError.value = error.message ?: "Не удалось прочитать локальные чаты."
        _isLoaded.value = true
        LocalChatDiagnostics.log("LocalChatStore", "LOAD FAILED store=$debugInstanceId load=$loadId error=${_loadError.value}")
      }
    }
  }

  private suspend fun ensureFreshFromDiskLocked() {
    val revisions = withContext(Dispatchers.IO) {
      platform.localDataRevision("chats.json") to platform.localDataRevision("chat_messages.json")
    }
    if (_isLoaded.value && _loadError.value == null &&
      revisions.first != null && revisions.second != null &&
      revisions.first == persistedChatsRevision &&
      revisions.second == persistedMessagesRevision
    ) return

    val (diskChats, diskMessages) = withContext(Dispatchers.IO) {
      platform.readLocalDataStrict("chats.json") to platform.readLocalDataStrict("chat_messages.json")
    }
    if (_isLoaded.value &&
      diskChats == persistedChatsJson &&
      diskMessages == persistedMessagesJson &&
      _loadError.value == null
    ) {
      persistedChatsRevision = revisions.first
      persistedMessagesRevision = revisions.second
      return
    }

    // A changed file revision indicates an external write (for example, a restored backup).
    // Platforms without cheap revision tokens retain the exact-content comparison fallback.
    applyDiskDataLocked(diskChats, diskMessages)
  }

  private suspend fun refreshFromDiskLocked() {
    val (diskChats, diskMessages) = withContext(Dispatchers.IO) {
      platform.readLocalDataStrict("chats.json") to platform.readLocalDataStrict("chat_messages.json")
    }
    applyDiskDataLocked(diskChats, diskMessages)
  }

  private suspend fun applyDiskDataLocked(diskChatsJson: String?, diskMessagesJson: String?) {
    // A missing file is a first-run state; malformed existing JSON is an error and must
    // never be interpreted as an empty list or overwritten.
    val diskChats = diskChatsJson?.let {
      globalSerializer.decodeFromString<List<ChatEntity>>(it)
    } ?: emptyList()
    val diskMessages = diskMessagesJson?.let {
      globalSerializer.decodeFromString<List<MessageEntity>>(it)
    } ?: emptyList()

    val now = currentTimeMillis()
    val generalIndex = diskChats.indexOfFirst { it.type == ChatType.GENERAL }
    val general = diskChats.getOrNull(generalIndex)
      ?: ChatEntity("general", ChatType.GENERAL, "Общий чат", isPinned = true, createdAt = now)
    val usedIds = mutableSetOf(general.id)
    val otherChats = diskChats.filterIndexed { index, _ -> index != generalIndex }.map { chat ->
      if (chat.id.isBlank() || chat.id == "0" || chat.id in usedIds) {
        var replacementId = generateUUID()
        while (replacementId in usedIds) replacementId = generateUUID()
        chat.copy(id = replacementId, avatarUri = null).also { usedIds.add(it.id) }
      } else {
        usedIds.add(chat.id)
        chat
      }
    }
    val usedAvatarUris = mutableSetOf<String>()
    val isolatedChats = (listOf(general.copy(isPinned = true)) + otherChats).map { chat ->
      val uri = chat.avatarUri
      if (uri != null && !usedAvatarUris.add(uri)) chat.copy(avatarUri = null) else chat
    }
    val normalizedChats = sortChats(isolatedChats)

    _chats.value = normalizedChats
    _messages.value = diskMessages
    persistedChatsJson = diskChatsJson
    persistedMessagesJson = diskMessagesJson
    val revisions = withContext(Dispatchers.IO) {
      platform.localDataRevision("chats.json") to platform.localDataRevision("chat_messages.json")
    }
    persistedChatsRevision = revisions.first
    persistedMessagesRevision = revisions.second
    _loadError.value = null
    _isLoaded.value = true

    if (normalizedChats != diskChats) persistLocked()
  }

  private fun sortChats(items: List<ChatEntity>): List<ChatEntity> = items.sortedWith(
    compareBy<ChatEntity> { if (it.type == ChatType.GENERAL) 0 else if (it.userPinned) 1 else 2 }
      .thenByDescending { it.lastMessageAt }
  )

  suspend fun setUserPinned(chatId: String, pinned: Boolean) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val updated = _chats.value.map { chat ->
      if (chat.id == chatId && chat.type != ChatType.GENERAL) chat.copy(userPinned = pinned) else chat
    }
    _chats.value = sortChats(updated)
    persistLocked()
  }

  suspend fun renameChat(chatId: String, title: String) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val safeTitle = title.trim()
    require(safeTitle.isNotEmpty()) { "Название чата не может быть пустым." }
    _chats.value = _chats.value.map { if (it.id == chatId) it.copy(title = safeTitle) else it }
    persistLocked()
  }

  suspend fun updateGroupParticipants(chatId: String, participantIds: List<Int>) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val chat = _chats.value.firstOrNull { it.id == chatId } ?: error("Чат не найден.")
    require(chat.type == ChatType.GROUP) { "Участников можно менять только в группе." }
    val unique = participantIds.distinct()
    require(unique.size >= 2) { "В группе должно быть минимум два участника." }
    _chats.value = _chats.value.map { if (it.id == chatId) it.copy(participantIds = unique) else it }
    persistLocked()
  }

  suspend fun deleteChat(chatId: String, clearOnly: Boolean = false) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val chat = _chats.value.firstOrNull { it.id == chatId } ?: return@withLock
    if (chat.type == ChatType.GENERAL && !clearOnly) error("Общий чат нельзя удалить.")
    val removedMessages = _messages.value.filter { it.chatId == chatId }
    _messages.value = _messages.value.filterNot { it.chatId == chatId }
    val mediaUris = removedMessages.mapNotNull { it.mediaUri }.distinct()
      .filter { uri -> _messages.value.none { it.mediaUri == uri } }
    if (!clearOnly) _chats.value = _chats.value.filterNot { it.id == chatId }
    else _chats.value = _chats.value.map { if (it.id == chatId) it.copy(lastMessageAt = it.createdAt, lastOpenedAt = 0L, lastMessagePreview = "", lastMessageSenderName = "") else it }
    persistLocked()
    withContext(Dispatchers.IO) {
      mediaUris.forEach { runCatching { platform.deleteLocalChatMedia(it) } }
      if (!clearOnly) runCatching { platform.deleteLocalChatAvatar(chatId) }
    }
  }

  suspend fun createDirect(alterId: Int, title: String, secondAlterId: Int? = null): ChatEntity = mutex.withLock {
    ensureFreshFromDiskLocked()
    val participantIds = listOfNotNull(alterId, secondAlterId).distinct().sorted()
    require(participantIds.size == 2) { "Для личного чата нужны два разных участника." }
    val existing = _chats.value.firstOrNull {
      it.type == ChatType.DIRECT && it.participantIds.sorted() == participantIds
    }
    if (existing != null) return@withLock existing
    val now = currentTimeMillis()
    val chat = ChatEntity("direct-${participantIds.joinToString("-")}", ChatType.DIRECT, title, participantIds, createdAt = now)
    val updatedChats = _chats.value + chat
    val chatsJson = globalSerializer.encodeToString(updatedChats)
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", chatsJson)
    }
    persistedChatsJson = chatsJson
    _chats.value = updatedChats
    chat
  }

  suspend fun createGroup(title: String, participantIds: List<Int>): ChatEntity = mutex.withLock {
    ensureFreshFromDiskLocked()
    val uniqueParticipantIds = participantIds.distinct()
    require(uniqueParticipantIds.isNotEmpty()) { "Для создания группы нужен хотя бы один участник." }

    val now = currentTimeMillis()
    var chatId = generateUUID()
    while (_chats.value.any { it.id == chatId }) chatId = generateUUID()

    val chat = ChatEntity(
      id = chatId,
      type = ChatType.GROUP,
      title = title.trim().ifBlank { "Группа" },
      participantIds = uniqueParticipantIds,
      createdAt = now
    )
    val updatedChats = _chats.value + chat

    // Persist first: a failed disk write must not publish a half-created chat.
    val chatsJson = globalSerializer.encodeToString(updatedChats)
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", chatsJson)
    }
    persistedChatsJson = chatsJson
    _chats.value = updatedChats
    chat
  }

  suspend fun send(chatId: String, senderId: Int, senderName: String, text: String, replyToId: String? = null, mediaUri: String? = null, mediaType: String? = null) =
    mutex.withLock {
      ensureFreshFromDiskLocked()
      val now = currentTimeMillis()
      val messageId = if (chatId.startsWith("debug-")) "debug-msg-single-$now-${_messages.value.size}" else "msg-$now-${_messages.value.size}"
      val message = MessageEntity(messageId, chatId, senderId, senderName,
        text.trim(), now, replyToId = replyToId, mediaUri = mediaUri, mediaType = mediaType)
      _messages.value = _messages.value + message
      _chats.value = _chats.value.map { if (it.id == chatId) it.copy(lastMessageAt = now, lastOpenedAt = now, lastMessagePreview = text.trim().ifBlank { if (mediaUri != null) "📷 Изображение" else "" }, lastMessageSenderName = senderName) else it }
      persistLocked()
    }

  suspend fun sendMedia(
    chatId: String,
    senderId: Int,
    senderName: String,
    text: String,
    replyToId: String? = null,
    media: List<LocalChatMedia>
  ): Int = mutex.withLock {
    ensureFreshFromDiskLocked()
    require(media.isNotEmpty()) { "Список медиа пуст." }
    val targetChat = _chats.value.singleOrNull { it.id == chatId }
      ?: error("Чат $chatId отсутствует в локальном chats.json.")
    require(targetChat.type == ChatType.GENERAL || senderId in targetChat.participantIds) {
      "Альтер $senderId не является участником чата «${targetChat.title}»."
    }
    val now = currentTimeMillis()
    val existingMessages = _messages.value
    val groupId = generateUUID()
    val newMessages = media.mapIndexed { index, item ->
      MessageEntity(
        id = "msg-$now-$index-${existingMessages.size}",
        chatId = chatId,
        senderAlterId = senderId,
        senderName = senderName,
        text = if (index == 0) text.trim() else "",
        createdAt = now,
        replyToId = if (index == 0) replyToId else null,
        mediaUri = item.uri,
        mediaType = item.type,
        groupId = groupId
      )
    }
    _messages.value = existingMessages + newMessages
    val preview = text.trim().ifBlank {
      if (media.size == 1) "📷 Изображение" else "📷 ${media.size} изображений"
    }
    _chats.value = _chats.value.map {
      if (it.id == chatId) it.copy(
        lastMessageAt = now,
        // Keep lastOpenedAt unchanged so newly inserted messages remain unread.
        lastMessagePreview = preview,
        lastMessageSenderName = senderName
      ) else it
    }
    persistLocked()
    newMessages.size
  }

  suspend fun debugEnsureStressChat() = mutex.withLock {
    ensureFreshFromDiskLocked()
    if (_chats.value.none { it.id == "debug-stress" }) {
      val now = currentTimeMillis()
      _chats.value = _chats.value + ChatEntity("debug-stress", ChatType.GROUP, "Тестовый стресс-чат", createdAt = now)
      persistLocked()
    }
  }

  suspend fun debugInsertMessages(count: Int, senders: List<Pair<Int, String>>) = mutex.withLock {
    ensureFreshFromDiskLocked()
    require(count > 0)
    val now = currentTimeMillis()
    val chat = _chats.value.firstOrNull { it.id == "debug-stress" }
      ?: ChatEntity("debug-stress", ChatType.GROUP, "Тестовый стресс-чат", createdAt = now)
    if (_chats.value.none { it.id == chat.id }) _chats.value = _chats.value + chat
    val safeSenders = senders.ifEmpty { listOf(0 to "Тест") }
    val baseMessageIndex = _messages.value.size
    val additions = (0 until count).map { index ->
      val sender = safeSenders[index % safeSenders.size]
      val text = when (index % 5) {
        0 -> "Тест"
        1 -> "Сообщение для проверки локального хранилища №$index"
        2 -> "Это более длинный текст сообщения №$index. Он нужен для проверки переноса строк, высоты пузыря и сериализации."
        3 -> "Стресс-тест №$index\nВторая строка\nТретья строка с дополнительным содержимым."
        else -> "Проверка"
      }
      MessageEntity("debug-msg-bulk-$now-${baseMessageIndex + index}", "debug-stress", sender.first, sender.second, text, now + index)
    }
    _messages.value = _messages.value + additions
    _chats.value = _chats.value.map { if (it.id == "debug-stress") it.copy(lastMessageAt = now + count, lastOpenedAt = now + count, lastMessagePreview = additions.last().text, lastMessageSenderName = additions.last().senderName) else it }
    persistLocked()
  }

  suspend fun debugCreateChats(chatCount: Int, senders: List<Pair<Int, String>>) = mutex.withLock {
    ensureFreshFromDiskLocked()
    require(chatCount > 0)
    val now = currentTimeMillis()
    val safeSenders = senders.ifEmpty { listOf(0 to "Тест") }
    val chatOffset = _chats.value.size
    val messageOffset = _messages.value.size
    val newChats = (0 until chatCount).map { index -> ChatEntity("debug-chat-$now-${chatOffset + index}", ChatType.GROUP, "Тестовая группа ${index + 1}", safeSenders.map { it.first }.distinct(), createdAt = now + index) }
    val newMessages = newChats.flatMapIndexed { chatIndex, chat ->
      (0 until 3).map { messageIndex ->
        val sender = safeSenders[(chatIndex + messageIndex) % safeSenders.size]
        MessageEntity("debug-msg-chat-$now-${messageOffset + chatIndex * 3 + messageIndex}", chat.id, sender.first, sender.second, "Тестовое сообщение ${messageIndex + 1} для ${chat.title}", now + chatIndex * 3L + messageIndex)
      }
    }
    _chats.value = _chats.value + newChats
    _messages.value = _messages.value + newMessages
    persistLocked()
  }

  suspend fun debugDeleteData() = mutex.withLock {
    ensureFreshFromDiskLocked()
    _messages.value = _messages.value.filterNot { it.id.startsWith("debug-") }
    _chats.value = _chats.value.filterNot { it.id.startsWith("debug-") }
    persistLocked()
  }

  fun debugCanSelectSender(chatId: String, alterId: Int): Boolean {
    val chat = _chats.value.firstOrNull { it.id == chatId } ?: return false
    return chat.type == ChatType.GENERAL || alterId in chat.participantIds
  }

  suspend fun restoreChatAvatarUris(urls: Map<String, String?>) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val updated = _chats.value.map { chat ->
      if (urls.containsKey(chat.id)) chat.copy(avatarUri = urls[chat.id]) else chat
    }
    val chatsJson = globalSerializer.encodeToString(updated)
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", chatsJson)
    }
    persistedChatsJson = chatsJson
    _chats.value = updated
  }

  fun debugIntegrityProblems(knownAlterIds: Set<Int> = emptySet()): List<String> {
    val chatList = _chats.value
    val messageList = _messages.value
    val problems = mutableListOf<String>()
    val duplicateChats = chatList.groupBy { it.id }.filterValues { it.size > 1 }.keys
    val duplicateMessages = messageList.groupBy { it.id }.filterValues { it.size > 1 }.keys
    if (duplicateChats.isNotEmpty()) problems += "Повторяющиеся id чатов: ${duplicateChats.joinToString()}"
    if (duplicateMessages.isNotEmpty()) problems += "Повторяющиеся id сообщений: ${duplicateMessages.joinToString()}"
    val chatIds = chatList.map { it.id }.toSet()
    messageList.filter { it.chatId !in chatIds }.forEach { problems += "Сообщение ${it.id}: чат ${it.chatId} не существует" }
    if (knownAlterIds.isNotEmpty()) {
      chatList.filter { it.type != ChatType.GENERAL }.forEach { chat ->
        chat.participantIds.filterNot { it in knownAlterIds }.forEach { id ->
          problems += "Чат ${chat.id}: участник ${id} не существует"
        }
      }
      messageList.filter { it.senderAlterId !in knownAlterIds }.forEach { message ->
        problems += "Сообщение ${message.id}: отправитель ${message.senderAlterId} не существует"
      }
    }
    messageList.filter { it.mediaUri != null }.forEach { message ->
      if (platform.debugFileExists(message.mediaUri!!) == false) problems += "Сообщение ${message.id}: медиафайл отсутствует"
    }
    messageList.filter { it.groupId != null }.groupBy { it.groupId }.forEach { (groupId, group) ->
      if (group.map { it.senderAlterId }.distinct().size > 1) problems += "Группа сообщений $groupId содержит разных отправителей"
    }
    val byId = messageList.associateBy { it.id }
    messageList.forEach { start ->
      val visited = mutableSetOf<String>()
      var current: MessageEntity? = start
      while (current?.replyToId != null) {
        if (!visited.add(current.id)) { problems += "Цикл replyToId обнаружен от сообщения ${start.id}"; break }
        current = byId[current.replyToId]
      }
    }
    return problems.distinct()
  }
  suspend fun edit(messageId: String, text: String) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val target = _messages.value.firstOrNull { it.id == messageId } ?: return@withLock
    val safeText = text.trim()
    require(safeText.isNotEmpty() || target.mediaUri != null) {
      "Текстовое сообщение не может быть пустым."
    }
    val now = currentTimeMillis()
    val updatedMessages = _messages.value.map {
      if (it.id == messageId) it.copy(text = safeText, editedAt = now) else it
    }
    _messages.value = updatedMessages

    val latest = updatedMessages.lastOrNull { it.chatId == target.chatId }
    if (latest != null && (
        latest.id == target.id ||
          (target.groupId != null && latest.groupId == target.groupId)
      )
    ) {
      val latestGroup = if (latest.groupId != null) {
        updatedMessages.filter { it.chatId == target.chatId && it.groupId == latest.groupId }
      } else listOf(latest)
      val caption = latestGroup.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
      val preview = caption.ifBlank {
        if (latest.mediaUri != null) {
          if (latestGroup.size > 1) "📷 ${latestGroup.size} изображений" else "📷 Изображение"
        } else ""
      }
      _chats.value = _chats.value.map { chat ->
        if (chat.id == target.chatId) chat.copy(
          lastMessagePreview = preview,
          lastMessageSenderName = latest.senderName,
          lastMessageAt = latest.createdAt
        ) else chat
      }
    }
    persistLocked()
  }

  /**
   * Replaces the caption and complete media set for one message/album in a single
   * mutex-protected mutation. The first message keeps its ID, timestamp, sender and
   * reply target so the conversation order and incoming replies remain stable.
   */
  suspend fun editMediaGroup(messageId: String, text: String, media: List<LocalChatMedia>) = mutex.withLock {
    ensureFreshFromDiskLocked()
    require(media.size <= 10) { "В одном сообщении можно прикрепить не более 10 изображений." }
    require(media.map { it.uri }.distinct().size == media.size) { "Повторяющиеся вложения недопустимы." }

    val current = _messages.value
    val target = current.firstOrNull { it.id == messageId } ?: return@withLock
    val group = target.groupId?.let { groupId ->
      current.filter { it.chatId == target.chatId && it.groupId == groupId }
    } ?: listOf(target)
    val safeText = text.trim()
    require(safeText.isNotEmpty() || media.isNotEmpty()) {
      "Нельзя сохранить сообщение без текста и без вложений."
    }

    val now = currentTimeMillis()
    val oldByUri = group.mapNotNull { message ->
      message.mediaUri?.let { it to message }
    }.toMap()
    val newGroupId = if (media.size > 1) target.groupId ?: generateUUID() else null
    val replacement = if (media.isEmpty()) {
      listOf(
        target.copy(
          text = safeText,
          mediaUri = null,
          mediaType = null,
          groupId = null,
          replyToId = target.replyToId,
          editedAt = now
        )
      )
    } else {
      media.mapIndexed { index, item ->
        val existing = oldByUri[item.uri]
        val base = if (index == 0) target else existing?.takeIf { it.id != target.id } ?: target.copy(
          id = "msg-edit-$now-${generateUUID()}"
        )
        base.copy(
          text = if (index == 0) safeText else "",
          replyToId = if (index == 0) target.replyToId else null,
          mediaUri = item.uri,
          mediaType = item.type,
          groupId = newGroupId,
          editedAt = now
        )
      }
    }

    val groupIds = group.map { it.id }.toSet()
    val replacementIds = replacement.map { it.id }.toSet()
    val removedIds = groupIds - replacementIds
    val firstIndex = current.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
    val withoutGroup = current.filterNot { it.id in groupIds }
      .map { message ->
        if (message.replyToId != null && message.replyToId in removedIds) {
          message.copy(replyToId = target.id)
        } else message
      }
    val insertionIndex = current.take(firstIndex).count { it.id !in groupIds }
    val updatedMessages = withoutGroup.toMutableList().apply {
      addAll(insertionIndex.coerceIn(0, size), replacement)
    }

    val latest = updatedMessages.lastOrNull { it.chatId == target.chatId }
    val latestGroup = if (latest?.groupId != null) {
      updatedMessages.filter { it.chatId == target.chatId && it.groupId == latest.groupId }
    } else latest?.let { listOf(it) }.orEmpty()
    val caption = latestGroup.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
    val preview = caption.ifBlank {
      when {
        latest?.mediaUri == null -> ""
        latestGroup.size > 1 -> "📷 ${latestGroup.size} изображений"
        else -> "📷 Изображение"
      }
    }
    val oldMessages = _messages.value
    val oldChats = _chats.value
    _messages.value = updatedMessages
    _chats.value = _chats.value.map { chat ->
      if (chat.id == target.chatId && latest != null) chat.copy(
        lastMessageAt = latest.createdAt,
        lastMessagePreview = preview,
        lastMessageSenderName = latest.senderName
      ) else chat
    }
    try {
      persistLocked()
    } catch (error: Throwable) {
      _messages.value = oldMessages
      _chats.value = oldChats
      throw error
    }

    val retainedUris = updatedMessages.mapNotNull { it.mediaUri }.toSet()
    val obsoleteUris = group.mapNotNull { it.mediaUri }.distinct().filter { it !in retainedUris }
    withContext(Dispatchers.IO) {
      obsoleteUris.forEach { uri -> runCatching { platform.deleteLocalChatMedia(uri) } }
    }
  }

  suspend fun deleteMessage(messageId: String) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val target = _messages.value.firstOrNull { it.id == messageId } ?: return@withLock
    val idsToDelete = target.groupId?.let { groupId ->
      _messages.value.filter { it.chatId == target.chatId && it.groupId == groupId }.map { it.id }.toSet()
    } ?: setOf(target.id)
    deleteMessagesLocked(target.chatId, idsToDelete)
  }

  suspend fun deletePhoto(messageId: String) = mutex.withLock {
    ensureFreshFromDiskLocked()
    val target = _messages.value.firstOrNull { it.id == messageId } ?: return@withLock
    require(target.mediaUri != null) { "У сообщения нет изображения." }
    // Deleting from the full-screen viewer removes only the currently displayed photo.
    deleteSingleMessageLocked(messageId)
  }

  private suspend fun deleteSingleMessageLocked(messageId: String) {
    val current = _messages.value
    val target = current.firstOrNull { it.id == messageId } ?: return
    val album = target.groupId?.let { groupId ->
      current.filter { it.chatId == target.chatId && it.groupId == groupId }
    }.orEmpty()
    val isAlbumFirst = album.size > 1 && album.firstOrNull()?.id == target.id
    val successor = if (isAlbumFirst) album.getOrNull(1) else null
    val replyReplacement = successor?.id ?: album.firstOrNull { it.id != target.id }?.id ?: target.id

    var remaining = current.filterNot { it.id == target.id }
    if (successor != null) {
      remaining = remaining.map { message ->
        when {
          message.id == successor.id -> message.copy(
            text = target.text,
            replyToId = target.replyToId,
            editedAt = target.editedAt
          )
          message.replyToId == target.id -> message.copy(replyToId = successor.id)
          else -> message
        }
      }
    } else {
      remaining = remaining.map { message ->
        if (message.replyToId == target.id) message.copy(replyToId = replyReplacement) else message
      }
    }

    _messages.value = remaining
    val latest = remaining.lastOrNull { it.chatId == target.chatId }
    val latestGroup = if (latest?.groupId != null) {
      remaining.filter { it.chatId == target.chatId && it.groupId == latest.groupId }
    } else latest?.let { listOf(it) }.orEmpty()
    val caption = latestGroup.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
    val preview = caption.ifBlank {
      if (latest?.mediaUri != null) {
        if (latestGroup.size > 1) "📷 ${latestGroup.size} изображений" else "📷 Изображение"
      } else ""
    }
    _chats.value = _chats.value.map { chat ->
      if (chat.id == target.chatId) chat.copy(
        lastMessageAt = latest?.createdAt ?: chat.createdAt,
        lastMessagePreview = preview,
        lastMessageSenderName = latest?.senderName.orEmpty()
      ) else chat
    }
    persistLocked()

    val mediaUri = target.mediaUri
    if (mediaUri != null && remaining.none { it.mediaUri == mediaUri }) {
      withContext(Dispatchers.IO) {
        runCatching { platform.deleteLocalChatMedia(mediaUri) }
      }
    }
  }

  private suspend fun deleteMessagesLocked(chatId: String, idsToDelete: Set<String>) {
    if (idsToDelete.isEmpty()) return
    val current = _messages.value
    val removed = current.filter { it.id in idsToDelete }
    if (removed.isEmpty()) return
    // Keep replyToId values that point at removed messages. The UI can still show
    // the reply relationship and the "message deleted" placeholder instead of erasing it.
    val remaining = current.filterNot { it.id in idsToDelete }

    _messages.value = remaining
    val latest = remaining.lastOrNull { it.chatId == chatId }
    val latestGroup = if (latest?.groupId != null) {
      remaining.filter { it.chatId == chatId && it.groupId == latest.groupId }
    } else latest?.let { listOf(it) }.orEmpty()
    val caption = latestGroup.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
    val preview = caption.ifBlank {
      if (latest?.mediaUri != null) {
        if (latestGroup.size > 1) "📷 ${latestGroup.size} изображений" else "📷 Изображение"
      } else ""
    }
    _chats.value = _chats.value.map { chat ->
      if (chat.id == chatId) chat.copy(
        lastMessageAt = latest?.createdAt ?: chat.createdAt,
        lastMessagePreview = preview,
        lastMessageSenderName = latest?.senderName.orEmpty()
      ) else chat
    }

    persistLocked()

    val mediaUris = removed.mapNotNull { it.mediaUri }.distinct()
      .filter { uri -> remaining.none { it.mediaUri == uri } }
    if (mediaUris.isNotEmpty()) {
      withContext(Dispatchers.IO) {
        mediaUris.forEach { uri -> runCatching { platform.deleteLocalChatMedia(uri) } }
      }
    }
  }

  suspend fun markOpened(chatId: String) = mutex.withLock {
    ensureFreshFromDiskLocked()
    _chats.value = _chats.value.map {
      if (it.id == chatId) it.copy(lastOpenedAt = currentTimeMillis()) else it
    }
    persistLocked()
  }

  suspend fun setAvatar(chatId: String, uri: String?) = mutex.withLock {
    ensureFreshFromDiskLocked()
    platform.invalidateLocalChatAvatarCache(chatId)
    val versionedUri = uri?.substringBefore('?')?.plus("?v=" + currentTimeMillis())
    val updatedChats = _chats.value.map { chat -> if (chat.id == chatId) chat.copy(avatarUri = versionedUri) else chat }
    val chatsJson = globalSerializer.encodeToString(updatedChats)
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", chatsJson)
    }
    persistedChatsJson = chatsJson
    _chats.value = updatedChats
  }

  private suspend fun persistLocked() = withContext(Dispatchers.IO) {
    val chatsJson = globalSerializer.encodeToString(_chats.value)
    val messagesJson = globalSerializer.encodeToString(_messages.value)

    // Avoid rewriting an unchanged snapshot (for example, pinning a chat only changes chats.json).
    if (chatsJson != persistedChatsJson) {
      platform.writeLocalData("chats.json", chatsJson)
      persistedChatsJson = chatsJson
      persistedChatsRevision = platform.localDataRevision("chats.json")
    }
    if (messagesJson != persistedMessagesJson) {
      platform.writeLocalData("chat_messages.json", messagesJson)
      persistedMessagesJson = messagesJson
      persistedMessagesRevision = platform.localDataRevision("chat_messages.json")
    }
  }

  private fun currentTimeMillis(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}
