package app.octocon.app.utils

import app.octocon.app.api.model.MyAlter
import app.octocon.app.api.model.SecurityLevel
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.Json

class PluralKitExportTest {
  private fun alter(
    id: Int,
    name: String? = "Test",
    pronouns: String? = null,
    description: String? = null,
    color: String? = null
  ) = MyAlter(
    fields = emptyList(),
    id = id,
    name = name,
    pronouns = pronouns,
    description = description,
    color = color,
    securityLevel = SecurityLevel.PUBLIC
  )

  @Test
  fun emptyFieldsAreExportedAsNullAndNameGetsFallback() {
    val member = Json.parseToJsonElement(buildPluralKitExport(listOf(alter(1, name = "", pronouns = "", description = ""))))
      .jsonObject.getValue("members").jsonArray.single().jsonObject

    assertEquals("Alter ${member.getValue("id").jsonPrimitive.content}", member.getValue("name").jsonPrimitive.content)
    assertNull(member.getValue("pronouns").let { if (it.toString() == "null") null else it.jsonPrimitive.contentOrNull })
    assertEquals("null", member.getValue("description").toString())
    assertEquals("null", member.getValue("display_name").toString())
    assertTrue(member.containsKey("privacy"))
  }

  @Test
  fun cyrillicTextIsPreserved() {
    val member = Json.parseToJsonElement(buildPluralKitExport(listOf(alter(2, name = "гуоу", pronouns = "она/они", description = "описание"))))
      .jsonObject.getValue("members").jsonArray.single().jsonObject

    assertEquals("гуоу", member.getValue("name").jsonPrimitive.content)
    assertEquals("она/они", member.getValue("pronouns").jsonPrimitive.content)
    assertEquals("описание", member.getValue("description").jsonPrimitive.content)
  }

  @Test
  fun colorsAreValidatedAndNormalized() {
    val members = Json.parseToJsonElement(buildPluralKitExport(listOf(
      alter(3, color = "#a1B2c3"),
      alter(4, color = "not-a-color")
    ))).jsonObject.getValue("members").jsonArray

    assertEquals("A1B2C3", members[0].jsonObject.getValue("color").jsonPrimitive.content)
    assertEquals("null", members[1].jsonObject.getValue("color").toString())
  }

  @Test
  fun memberIdsAndUuidsAreUniqueAndStable() {
    val input = listOf(alter(5), alter(6), alter(7))
    val first = Json.parseToJsonElement(buildPluralKitExport(input)).jsonObject.getValue("members").jsonArray
    val second = Json.parseToJsonElement(buildPluralKitExport(input)).jsonObject.getValue("members").jsonArray
    val ids = first.map { it.jsonObject.getValue("id").jsonPrimitive.content }
    val uuids = first.map { it.jsonObject.getValue("uuid").jsonPrimitive.content }

    assertEquals(ids, second.map { it.jsonObject.getValue("id").jsonPrimitive.content })
    assertEquals(uuids, second.map { it.jsonObject.getValue("uuid").jsonPrimitive.content })
    assertEquals(ids.size, ids.toSet().size)
    assertEquals(uuids.size, uuids.toSet().size)
    assertTrue(ids.all { it.matches(Regex("[a-z]{6}")) })
    assertTrue(uuids.all { it.matches(Regex("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-8[0-9a-f]{3}-[0-9a-f]{12}")) })
  }
}
