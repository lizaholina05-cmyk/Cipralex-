package app.octocon.app.ui.model.main.hometabs

import app.octocon.app.api.model.ChatEntity
import app.octocon.app.api.model.ChatType
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.utils.PlatformUtilities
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
      val general = chats.firstOrNull { it.type == ChatType.GENERAL }
        ?: ChatEntity("general", ChatType.GENERAL, "Общий чат", isPinned = true, createdAt = now)
      _chats.value = (listOf(general.copy(isPinned = true)) + chats.filterNot { it.id == general.id })
        .distinctBy { it.id }
      _messages.value = messages
      if (chats.none { it.id == general.id }) persistLocked()
    }
  }

  suspend fun createDirect(alterId: Int, title: String, secondAlterId: Int? = null): ChatEntity = mutex.withLock {
    val participantIds = listOfNotNull(alterId, secondAlterId).distinct().sorted()
    val existing = _chats.value.firstOrNull {
      it.type == ChatType.DIRECT && it.participantIds.sorted() == participantIds
    }
    if (existing != null) return@withLock existing
    val now = currentTimeMillis()
    val chat = ChatEntity("direct-${participantIds.joinToString("-")}", ChatType.DIRECT, title, participantIds, createdAt = now)
    _chats.value = _chats.value + chat
    persistLocked()
    chat
  }

  suspend fun createGroup(title: String, participantIds: List<Int>): ChatEntity = mutex.withLock {
    val uniqueParticipantIds = participantIds.distinct()
    require(uniqueParticipantIds.isNotEmpty()) { "Для создания группы нужен хотя бы один участник." }

    val now = currentTimeMillis()
    var suffix = _chats.value.size
    var chatId = "group-$now-$suffix"
    while (_chats.value.any { it.id == chatId }) {
      suffix += 1
      chatId = "group-$now-$suffix"
    }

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

  suspend fun send(chatId: String, senderId: Int, senderName: String, text: String, replyToId: String? = null) =
    mutex.withLock {
      val now = currentTimeMillis()
      val message = MessageEntity("msg-$now-${_messages.value.size}", chatId, senderId, senderName,
        text.trim(), now, replyToId = replyToId)
      _messages.value = _messages.value + message
      _chats.value = _chats.value.map { if (it.id == chatId) it.copy(lastMessageAt = now, lastOpenedAt = now, lastMessagePreview = text.trim(), lastMessageSenderName = senderName) else it }
      persistLocked()
    }

  suspend fun edit(messageId: String, text: String) = mutex.withLock {
    val now = currentTimeMillis()
    _messages.value = _messages.value.map {
      if (it.id == messageId) it.copy(text = text, editedAt = now) else it
    }
    persistLocked()
  }

  suspend fun markOpened(chatId: String) = mutex.withLock {
    _chats.value = _chats.value.map {
      if (it.id == chatId) it.copy(lastOpenedAt = currentTimeMillis()) else it
    }
    persistLocked()
  }

  suspend fun setAvatar(chatId: String, uri: String?) = mutex.withLock {
    _chats.value = _chats.value.map { if (it.id == chatId) it.copy(avatarUri = uri) else it }
    persistLocked()
  }

  private suspend fun persistLocked() = withContext(Dispatchers.IO) {
    platform.writeLocalData("chats.json", globalSerializer.encodeToString(_chats.value))
    platform.writeLocalData("chat_messages.json", globalSerializer.encodeToString(_messages.value))
  }

  private fun currentTimeMillis(): Long = kotlin.time.Clock.System.now().toEpochMilliseconds()
}
