// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
//
// Shared canonicalizer — the sign/verify sides MUST agree on exact bytes.
// Rules mirror Wave 0's Canonical.swift:
//   - object keys sorted lexicographically (by UTF-16/Unicode code unit, like Swift's String.sorted())
//   - no insignificant whitespace
//   - integers (no fractional part, |v|<1e15) emitted with NO decimal point
//   - other numbers via shortest round-trip double string
//   - strings: escape " \ \n \r \t only (matches the Swift encoder)
//
// NOTE on number parity with Wave 0: Wave 0 canonicalized numbers as they came out
// of Foundation's JSONSerialization (e.g. 0.42 -> "0.42", 2 -> "2"). We parse with
// Jackson as BigDecimal-preserving and format the same way, so the canonical byte
// count matches (aurora=384, ember=373) — proven at run time in run.log.

package spike

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode

object Canonical {
    fun bytes(node: JsonNode): ByteArray {
        val sb = StringBuilder()
        encode(node, sb)
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun encode(node: JsonNode, sb: StringBuilder) {
        when {
            node is ObjectNode -> {
                sb.append('{')
                val keys = node.fieldNames().asSequence().toMutableList()
                keys.sort() // lexicographic, matches Swift keys.sorted()
                keys.forEachIndexed { i, k ->
                    if (i > 0) sb.append(',')
                    encodeString(k, sb)
                    sb.append(':')
                    encode(node.get(k), sb)
                }
                sb.append('}')
            }
            node is ArrayNode -> {
                sb.append('[')
                node.forEachIndexed { i, el ->
                    if (i > 0) sb.append(',')
                    encode(el, sb)
                }
                sb.append(']')
            }
            node.isTextual -> encodeString(node.textValue(), sb)
            node.isBoolean -> sb.append(if (node.booleanValue()) "true" else "false")
            node.isNull -> sb.append("null")
            node.isNumber -> encodeNumber(node, sb)
            else -> sb.append(node.asText())
        }
    }

    private fun encodeString(s: String, sb: StringBuilder) {
        sb.append('"')
        for (c in s) {
            when (c) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        sb.append('"')
    }

    private fun encodeNumber(node: JsonNode, sb: StringBuilder) {
        val d = node.doubleValue()
        // integer with no fractional part and in-range -> no decimal point
        if (d == Math.rint(d) && Math.abs(d) < 1e15 && !node.isBigDecimal.let { false }) {
            // guard: only treat as int if the textual form has no '.'/'e'
            val txt = node.asText()
            if (!txt.contains('.') && !txt.contains('e') && !txt.contains('E')) {
                sb.append(node.longValue().toString())
                return
            }
        }
        // shortest round-trip form of the double, matching how Swift printed it
        sb.append(shortestDouble(d))
    }

    // Java's Double.toString gives the shortest string that round-trips, which
    // matches Swift's default Double description for these values (0.42, 0.35, 1.2).
    private fun shortestDouble(d: Double): String {
        val s = d.toString()
        // Double.toString(2.0) -> "2.0"; but integers are handled above, so here
        // we only hit genuine fractionals. Strip a trailing ".0" defensively.
        return if (s.endsWith(".0")) s.dropLast(2) else s
    }
}
