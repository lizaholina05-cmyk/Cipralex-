package app.octocon.app.utils

import app.octocon.app.api.model.ChatEntity
import app.octocon.app.api.model.ChatType
import app.octocon.app.api.model.MessageEntity
import app.octocon.app.api.model.MyAlter
import app.octocon.app.api.model.SecurityLevel
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LocalDebugPersistenceTest {
  @Test
  fun chatAndMessageJsonRoundTripKeepsMediaFields() {
    val chat = ChatEntity(
      id = "debug-chat-1",
      type = ChatType.GROUP,
      title = "Тестовая группа",
      participantIds = listOf(1, 2, 3)
    )
    val message = MessageEntity(
      id = "debug-message-1",
      chatId = chat.id,
      senderAlterId = 2,
      senderName = "Тестовый альтер",
      text = "Локальное вложение",
      createdAt = 1234L,
      mediaUri = "file:///data/user/0/app/files/chat_media/msg_test.jpg",
      mediaType = "IMAGE",
      groupId = "debug-group-1"
    )
    assertEquals(chat, globalSerializer.decodeFromString<ChatEntity>(globalSerializer.encodeToString(chat)))
    assertEquals(message, globalSerializer.decodeFromString<MessageEntity>(globalSerializer.encodeToString(message)))
  }

  @Test
  fun generatedFrontHistoryHasVisibleDeterministicIntervalsAndThreePerDay() {
    val start = 1_700_000_000_000L
    val first = DebugTestDataFactory.frontIntervals(listOf(1, 2, 3), 7, start)
    val second = DebugTestDataFactory.frontIntervals(listOf(1, 2, 3), 7, start)
    assertEquals(21, first.size)
    assertEquals(first, second)
    assertEquals(21, first.map { it.id }.distinct().size)
    first.forEach { front ->
      val duration = front.timeEnd!!.toEpochMilliseconds() - front.timeStart.toEpochMilliseconds()
      assertTrue(duration >= 30L * 60L * 1000L)
      assertTrue(duration <= 4L * 60L * 60L * 1000L)
    }
  }

  @Test
  fun generatedAlterJsonRoundTripAndFrontIdsAreUnique() {
    val alter = MyAlter(
      fields = emptyList(),
      id = 42,
      name = "Тестовый альтер",
      alias = "debug-generated",
      color = DebugTestDataFactory.colors.first(),
      securityLevel = SecurityLevel.PRIVATE,
      userID = "local-guest"
    )
    assertEquals(alter, globalSerializer.decodeFromString<MyAlter>(globalSerializer.encodeToString(alter)))
    val fronts = DebugTestDataFactory.frontIntervals(listOf(1, 2, 3), 30, 1_700_000_000_000L)
    assertEquals(90, fronts.size)
    assertEquals(90, fronts.map { it.id }.distinct().size)
    assertNotNull(fronts.last().timeEnd)
    assertNotEquals(fronts[0].id, fronts[1].id)
  }
}
