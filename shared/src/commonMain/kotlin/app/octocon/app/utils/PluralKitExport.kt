package app.octocon.app.utils

import app.octocon.app.api.model.MyAlter
import kotlin.time.Clock
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

private const val ID_SPACE = 26 * 26 * 26 * 26 * 26 * 26

private fun stableMemberId(alterId: Int, used: MutableSet<String>): String {
  var value = (alterId.toLong() * 2_654_435_761L).mod(ID_SPACE.toLong()).toInt()
  repeat(ID_SPACE) {
    var n = value
    val chars = CharArray(6)
    for (i in 5 downTo 0) {
      chars[i] = ('a'.code + n % 26).toChar()
      n /= 26
    }
    val candidate = chars.concatToString()
    if (used.add(candidate)) return candidate
    value = (value + 1) % ID_SPACE
  }
  error("PluralKit member ID space exhausted")
}

private fun stableUuid(alterId: Int): String {
  val prefix = (alterId.toLong() * 2_654_435_761L).toString(16).padStart(16, '0').takeLast(16)
  val tail = prefix.substring(4, 8) + alterId.toUInt().toString(16).padStart(8, '0')
  return "${prefix.take(8)}-${prefix.substring(8, 12)}-4${prefix.substring(13, 16)}-8${prefix.substring(1, 4)}-$tail"
}

private fun nullableString(value: String?): JsonElement =
  value?.takeIf { it.isNotEmpty() }?.let(::JsonPrimitive) ?: JsonNull

private fun privacyObject() = buildJsonObject {
  put("visibility", "public")
  put("name_privacy", "public")
  put("description_privacy", "public")
  put("banner_privacy", "public")
  put("birthday_privacy", "public")
  put("pronoun_privacy", "public")
  put("avatar_privacy", "public")
  put("metadata_privacy", "public")
  put("proxy_privacy", "public")
  put("alias_privacy", "public")
}

private fun systemPrivacyObject() = buildJsonObject {
  listOf(
    "name_privacy", "avatar_privacy", "description_privacy", "banner_privacy",
    "pronoun_privacy", "member_list_privacy", "group_list_privacy",
    "front_privacy", "front_history_privacy"
  ).forEach { put(it, "public") }
}

/** Builds a PluralKit v2 data file. IDs are deterministic for each local alter ID. */
fun buildPluralKitExport(alters: List<MyAlter>): String {
  val usedIds = mutableSetOf<String>()
  val now = Clock.System.now().toString()
  val members = buildJsonArray {
    alters.forEach { alter ->
      val memberId = stableMemberId(alter.id, usedIds)
      val name = alter.name?.takeIf { it.isNotBlank() }?.take(100) ?: "Alter $memberId"
      val color = alter.color?.trim()?.removePrefix("#")?.takeIf { it.matches(Regex("[0-9a-fA-F]{6}")) }?.uppercase()
      add(buildJsonObject {
        put("id", memberId)
        put("uuid", stableUuid(alter.id))
        put("name", name)
        put("display_name", JsonNull)
        put("color", nullableString(color))
        put("birthday", JsonNull)
        put("pronouns", nullableString(alter.pronouns?.take(100)))
        put("avatar_url", JsonNull)
        put("webhook_avatar_url", JsonNull)
        put("banner", JsonNull)
        put("description", nullableString(alter.description?.take(1000)))
        put("created", now)
        put("keep_proxy", false)
        put("tts", false)
        put("autoproxy_enabled", true)
        put("message_count", 0)
        put("last_message_timestamp", JsonNull)
        put("proxy_tags", JsonArray(emptyList()))
        put("aliases", JsonArray(emptyList()))
        put("privacy", privacyObject())
      })
    }
  }

  return buildJsonObject {
    put("version", 2)
    put("privacy", systemPrivacyObject())
    put("config", buildJsonObject {
      put("timezone", "UTC")
      put("pings_enabled", true)
      put("latch_timeout", JsonNull)
      put("member_default_private", false)
      put("group_default_private", false)
      put("show_private_info", true)
      put("case_sensitive_proxy_tags", true)
      put("proxy_error_message_enabled", true)
      put("hid_display_split", false)
      put("hid_display_caps", false)
      put("hid_list_padding", "off")
      put("card_show_color_hex", false)
      put("proxy_switch", "off")
      put("name_format", JsonNull)
      put("description_templates", JsonArray(emptyList()))
    })
    put("accounts", JsonArray(emptyList()))
    put("members", members)
    put("groups", JsonArray(emptyList()))
    put("switches", JsonArray(emptyList()))
  }.toString()
}
