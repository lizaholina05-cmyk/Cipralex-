package app.octocon.app.ui.model.main.hometabs

import app.octocon.app.api.model.ChatEntity
import app.octocon.app.api.model.ChatType
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.utils.PlatformUtilities
import app.octocon.app.utils.LocalChatMedia
import app.octocon.app.utils.generateUUID
import app.octocon.app.utils.globalSerializer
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
  private val mutex = Mutex()
  private val _chats = MutableStateFlow<List<ChatEntity>>(emptyList())
  val chats: StateFlow<List<ChatEntity>> = _chats
  private val _messages = MutableStateFlow<List<MessageEntity>>(emptyList())
  val messages: StateFlow<List<MessageEntity>> = _messages

  suspend fun load() = mutex.withLock {
    withContext(Dispatchers.IO) {
      val chats = platform.readLocalData("chats.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<ChatEntity>>(it) }.getOrNull() }
        .orEmpty()
      val messages = platform.readLocalData("chat_messages.json")
        ?.let { runCatching { globalSerializer.decodeFromString<List<MessageEntity>>(it) }.getOrNull() }
        .orEmpty()
      val now = currentTimeMillis()
      val generalIndex = chats.indexOfFirst { it.type == ChatType.GENERAL }
      val general = chats.getOrNull(generalIndex)
        ?: ChatEntity("general", ChatType.GENERAL, "Общий чат", isPinned = true, createdAt = now)
      val usedIds = mutableSetOf(general.id)
      val otherChats = chats.filterIndexed { index, _ -> index != generalIndex }.map { chat ->
        if (chat.id.isBlank() || chat.id == "0" || chat.id in usedIds) {
          // A duplicated legacy ID may point several chats at the same old avatar file.
          // Keep the chat record, but detach the ambiguous avatar instead of inheriting it.
          var replacementId = generateUUID()
          while (replacementId in usedIds) replacementId = generateUUID()
          chat.copy(id = replacementId, avatarUri = null).also { usedIds.add(it.id) }
        } else {
          usedIds.add(chat.id)
          chat
        }
      }
      // Older builds could serialize one shared avatar path into multiple chat records.
      // Keep the first owner (General is ordered first) and detach all other records.
      val usedAvatarUris = mutableSetOf<String>()
      val isolatedChats = (listOf(general.copy(isPinned = true)) + otherChats).map { chat ->
        val uri = chat.avatarUri
        if (uri != null && !usedAvatarUris.add(uri)) chat.copy(avatarUri = null) else chat
      }
      val normalizedChats = sortChats(isolatedChats)
      _chats.value = normalizedChats
      _messages.value = messages
      if (normalizedChats != chats) persistLocked()
    }
  }

  private fun sortChats(items: List<ChatEntity>): List<ChatEntity> = items.sortedWith(
    compareBy<ChatEntity> { if (it.type == ChatType.GENERAL) 0 else if (it.userPinned) 1 else 2 }
      .thenByDescending { it.lastMessageAt }
  )

  suspend fun setUserPinned(chatId: String, pinned: Boolean) = mutex.withLock {
    val updated = _chats.value.map { chat ->
      if (chat.id == chatId && chat.type != ChatType.GENERAL) chat.copy(userPinned = pinned) else chat
    }
    _chats.value = sortChats(updated)
    persistLocked()
  }

  suspend fun renameChat(chatId: String, title: String) = mutex.withLock {
    val safeTitle = title.trim()
    require(safeTitle.isNotEmpty()) { "Название чата не может быть пустым." }
    _chats.value = _chats.value.map { if (it.id == chatId) it.copy(title = safeTitle) else it }
    persistLocked()
  }

  suspend fun updateGroupParticipants(chatId: String, participantIds: List<Int>) = mutex.withLock {
    val chat = _chats.value.firstOrNull { it.id == chatId } ?: error("Чат не найден.")
    require(chat.type == ChatType.GROUP) { "Участников можно менять только в группе." }
    val unique = participantIds.distinct()
    require(unique.size >= 2) { "В группе должно быть минимум два участника." }
    _chats.value = _chats.value.map { if (it.id == chatId) it.copy(participantIds = unique) else it }
    persistLocked()
  }

  suspend fun deleteChat(chatId: String, clearOnly: Boolean = false) = mutex.withLock {
    val chat = _chats.value.firstOrNull { it.id == chatId } ?: return@withLock
    if (chat.type == ChatType.GENERAL && !clearOnly) error("Общий чат нельзя удалить.")
    val removedMessages = _messages.value.filter { it.chatId == chatId }
    val remainingMessages = _messages.value.filterNot { it.chatId == chatId }
    val mediaUris = removedMessages.mapNotNull { it.mediaUri }.distinct()
      .filterNot { uri -> remainingMessages.any { it.mediaUri == uri } }
    _messages.value = remainingMessages
    if (!clearOnly) _chats.value = _chats.value.filterNot { it.id == chatId }
    else _chats.value = _chats.value.map { if (it.id == chatId) it.copy(lastMessageAt = it.createdAt, lastOpenedAt = 0L, lastMessagePreview = "", lastMessageSenderName = "") else it }
    persistLocked()
    withContext(Dispatchers.IO) {
      mediaUris.forEach { runCatching { platform.deleteLocalChatMedia(it) } }
      if (!clearOnly) runCatching { platform.deleteLocalChatAvatar(chatId) }
    }
  }

  suspend fun createDirect(alterId: Int, title: String, secondAlterId: Int? = null): ChatEntity = mutex.withLock {
    val participantIds = listOfNotNull(alterId, secondAlterId).distinct().sorted()
    require(participantIds.size == 2) { "Для личного чата нужны два разных участника." }
    val existing = _chats.value.firstOrNull {
      it.type == ChatType.DIRECT && it.participantIds.sorted() == participantIds
    }
    if (existing != null) return@withLock existing
    val now = currentTimeMillis()
    val chat = ChatEntity("direct-${participantIds.joinToString("-")}", ChatType.DIRECT, title, participantIds, createdAt = now)
    val updatedChats = _chats.value + chat
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", globalSerializer.encodeToString(updatedChats))
    }
    _chats.value = updatedChats
    chat
  }

  suspend fun createGroup(title: String, participantIds: List<Int>): ChatEntity = mutex.withLock {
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
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", globalSerializer.encodeToString(updatedChats))
    }
    _chats.value = updatedChats
    chat
  }

  suspend fun send(chatId: String, senderId: Int, senderName: String, text: String, replyToId: String? = null, mediaUri: String? = null, mediaType: String? = null) =
    mutex.withLock {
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
    if (_chats.value.none { it.id == "debug-stress" }) {
      val now = currentTimeMillis()
      _chats.value = _chats.value + ChatEntity("debug-stress", ChatType.GROUP, "Тестовый стресс-чат", createdAt = now)
      persistLocked()
    }
  }

  suspend fun debugInsertMessages(count: Int, senders: List<Pair<Int, String>>) = mutex.withLock {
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
    _messages.value = _messages.value.filterNot { it.id.startsWith("debug-") }
    _chats.value = _chats.value.filterNot { it.id.startsWith("debug-") }
    persistLocked()
  }

  fun debugCanSelectSender(chatId: String, alterId: Int): Boolean {
    val chat = _chats.value.firstOrNull { it.id == chatId } ?: return false
    return chat.type == ChatType.GENERAL || alterId in chat.participantIds
  }

  suspend fun restoreChatAvatarUris(urls: Map<String, String?>) = mutex.withLock {
    val updated = _chats.value.map { chat ->
      if (urls.containsKey(chat.id)) chat.copy(avatarUri = urls[chat.id]) else chat
    }
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", globalSerializer.encodeToString(updated))
    }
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
    val target = _messages.value.firstOrNull { it.id == messageId } ?: return@withLock
    val safeText = text.trim()
    require(safeText.isNotEmpty() || target.mediaUri != null) {
      "Текст сообщения не может быть пустым."
    }
    val now = currentTimeMillis()
    _messages.value = _messages.value.map {
      if (it.id == messageId) it.copy(text = safeText, editedAt = now) else it
    }
    updateChatPreviewLocked(target.chatId)
    persistLocked()
  }

  /**
   * Deletes one media item or, when deleteGroup is true, the complete album/message.
   * If the first item of an album is removed individually, its caption and message metadata
   * are moved to the next item so the serialized album remains valid.
   *
   * @return IDs removed from the message list, for clearing UI references.
   */
  suspend fun deleteMessage(messageId: String, deleteGroup: Boolean = false): Set<String> = mutex.withLock {
    val target = _messages.value.firstOrNull { it.id == messageId } ?: return@withLock emptySet()
    val group = target.groupId?.let { groupId ->
      _messages.value.filter { it.groupId == groupId && it.chatId == target.chatId }
    }.orEmpty()
    val deletedIds = if (deleteGroup && target.groupId != null) {
      group.map { it.id }.toSet()
    } else {
      setOf(target.id)
    }

    var remaining = _messages.value.filterNot { it.id in deletedIds }
    val deletingAlbumFirstItem = !deleteGroup &&
      target.groupId != null && group.firstOrNull()?.id == target.id
    if (deletingAlbumFirstItem) {
      val nextItem = group.firstOrNull { it.id !in deletedIds }
      if (nextItem != null) {
        remaining = remaining.map { message ->
          if (message.id == nextItem.id) {
            message.copy(
              text = target.text,
              replyToId = target.replyToId,
              editedAt = target.editedAt
            )
          } else message
        }
      }
    }

    // Do not leave replies pointing at messages that no longer exist.
    remaining = remaining.map { message ->
      if (message.replyToId?.let { it in deletedIds } == true) message.copy(replyToId = null) else message
    }

    val removedUris = _messages.value.filter { it.id in deletedIds }
      .mapNotNull { it.mediaUri }.distinct()
    _messages.value = remaining
    updateChatPreviewLocked(target.chatId)
    persistLocked()

    withContext(Dispatchers.IO) {
      removedUris.filterNot { uri -> remaining.any { it.mediaUri == uri } }
        .forEach { uri -> runCatching { platform.deleteLocalChatMedia(uri) } }
    }
    deletedIds
  }

  private fun updateChatPreviewLocked(chatId: String) {
    val chat = _chats.value.firstOrNull { it.id == chatId } ?: return
    val chatMessages = _messages.value.filter { it.chatId == chatId }
    val latest = chatMessages.withIndex().maxWithOrNull(
      compareBy<IndexedValue<MessageEntity>> { it.value.createdAt }.thenBy { it.index }
    )?.value
    val latestGroup = latest?.groupId?.let { groupId ->
      chatMessages.filter { it.groupId == groupId }
    } ?: listOfNotNull(latest)
    val caption = latestGroup.firstOrNull()?.text.orEmpty()
    val mediaCount = latestGroup.count { it.mediaUri != null }
    val preview = caption.ifBlank {
      when (mediaCount) {
        0 -> ""
        1 -> "📷 Изображение"
        else -> "📷 $mediaCount изображений"
      }
    }
    _chats.value = _chats.value.map {
      if (it.id == chatId) it.copy(
        lastMessageAt = latest?.createdAt ?: chat.createdAt,
        lastMessagePreview = preview,
        lastMessageSenderName = latest?.senderName.orEmpty()
      ) else it
    }
  }

  suspend fun markOpened(chatId: String) = mutex.withLock {
    _chats.value = _chats.value.map {
      if (it.id == chatId) it.copy(lastOpenedAt = currentTimeMillis()) else it
    }
    persistLocked()
  }

  suspend fun setAvatar(chatId: String, uri: String?) = mutex.withLock {
    platform.invalidateLocalChatAvatarCache(chatId)
    val versionedUri = uri?.substringBefore('?')?.plus("?v=" + currentTimeMillis())
    val updatedChats = _chats.value.map { chat -> if (chat.id == chatId) chat.copy(avatarUri = versionedUri) else chat }
    withContext(Dispatchers.IO) {
      platform.writeLocalData("chats.json", globalSerializer.encodeToString(updatedChats))
    }
    _chats.value = updatedChats
  }

  private suspend fun persistLocked() = withContext(Dispatchers.IO) {
    platform.writeLocalData("chats.json", globalSerializer.encodeToString(_chats.value))
    platform.writeLocalData("chat_messages.json", globalSerializer.encodeToString(_messages.value))
  }

  private fun currentTimeMillis(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}
