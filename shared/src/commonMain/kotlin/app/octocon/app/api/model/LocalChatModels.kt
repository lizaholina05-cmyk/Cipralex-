package app.octocon.app.api.model

import kotlinx.serialization.Serializable

@Serializable
enum class ChatType { GENERAL, DIRECT, GROUP }

@Serializable
data class ChatEntity(
  val id: String,
  val type: ChatType = ChatType.GENERAL,
  val title: String = "",
  val participantIds: List<Int> = emptyList(),
  val isPinned: Boolean = false,
  val avatarUri: String? = null,
  val createdAt: Long = 0L,
  val lastMessageAt: Long = createdAt,
  val lastOpenedAt: Long = 0L,
  val lastMessagePreview: String = "",
  val lastMessageSenderName: String = "",
  val userPinned: Boolean = false
)

@Serializable
data class MessageEntity(
  val id: String,
  val chatId: String,
  val senderAlterId: Int,
  val senderName: String,
  val text: String,
  val createdAt: Long,
  val editedAt: Long? = null,
  val replyToId: String? = null,
  val mediaUri: String? = null,
  val mediaType: String? = null,
  val groupId: String? = null
)
