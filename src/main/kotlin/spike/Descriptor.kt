// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
//
// Descriptor model + envelope. Data only — the CLOSED schema is interpreted by
// compiled Kotlin (this is categorically NOT SDUI: no layout/behavior crosses the wire).

package spike

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper

val MAPPER = ObjectMapper()

const val SCHEMA_MAGIC = "bragi.canvas/v0-spike"

class Descriptor(val node: JsonNode) {
    val schema: String get() = node.path("schema").asText("")
    val appId: String get() = node.path("appId").asText("unknown")

    fun theme(k: String, dflt: String) = node.path("theme").path(k).asText(dflt)
    fun geom(k: String, dflt: Double) = node.path("geometry").path(k).let { if (it.isNumber) it.doubleValue() else dflt }
    fun geomKind() = node.path("geometry").path("kind").asText("torus")
    fun anim(k: String, dflt: Double) = node.path("animation").path(k).let { if (it.isNumber) it.doubleValue() else dflt }
    fun animKind() = node.path("animation").path("kind").asText("spin")
    fun textVal() = node.path("text").path("value").asText("")
    fun textSize() = node.path("text").path("sizePt").let { if (it.isNumber) it.doubleValue() else 42.0 }
    fun renderInt(k: String, dflt: Int) = node.path("render").path(k).let { if (it.isNumber) it.intValue() else dflt }
    fun renderDbl(k: String, dflt: Double) = node.path("render").path(k).let { if (it.isNumber) it.doubleValue() else dflt }
}

// #RRGGBB -> normalized rgb floats (sRGB). magenta on parse failure (matches Wave 0).
fun hexColor(hex: String): Triple<Float, Float, Float> {
    var s = hex
    if (s.startsWith("#")) s = s.substring(1)
    if (s.length != 6) return Triple(1f, 0f, 1f)
    return try {
        val v = s.toLong(16).toInt()
        Triple(((v shr 16) and 0xFF) / 255f, ((v shr 8) and 0xFF) / 255f, (v and 0xFF) / 255f)
    } catch (e: Exception) { Triple(1f, 0f, 1f) }
}
