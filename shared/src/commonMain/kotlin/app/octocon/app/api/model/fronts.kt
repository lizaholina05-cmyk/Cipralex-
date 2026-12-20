package app.octocon.app.api.model

import androidx.compose.runtime.Immutable

import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class MyFrontItem(
  val alter: BareAlter,
  val front: MyFront,
  val primary: Boolean
)

@Immutable
@Serializable
data class MyFront(
  val id: String,
  @SerialName("alter_id")
  val alterID: Int,
  val comment: String? = null,
  @SerialName("time_start")
  val timeStart: Instant,
  @SerialName("time_end")
  val timeEnd: Instant? = null,
  @SerialName("user_id")
  val userID: String,
)

@Immutable
@Serializable
data class BareFront(
  @SerialName("alter_id")
  val alterID: Int,
  val comment: String? = null,
)