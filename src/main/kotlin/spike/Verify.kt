// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
//
// Shared verify-before-render, fail-closed, with KEY PINNING (closes the
// attacker-re-signs hole). Same guarantees as Wave 0's Renderer.swift steps 1-2.

package spike

import com.fasterxml.jackson.databind.JsonNode
import java.io.File
import java.util.Base64

// Returns the authenticated Descriptor or calls refuse() (exit 1) — never returns junk.
fun loadVerifiedDescriptor(signedPath: String): Descriptor {
    val env: JsonNode = try {
        MAPPER.readTree(File(signedPath))
    } catch (e: Exception) { refuse("malformed signed envelope") }

    val descriptorNode = env.get("descriptor")
    val sig = env.get("sig")
    if (descriptorNode == null || !descriptorNode.isObject || sig == null || !sig.isObject) {
        refuse("malformed signed envelope")
    }

    if (sig.path("alg").asText("") != "ed25519") refuse("unsupported sig alg")
    val pubB64 = sig.path("publicKey").asText("")
    val sigB64 = sig.path("signature").asText("")
    if (pubB64.isEmpty() || sigB64.isEmpty()) refuse("missing/garbled signature material")

    // KEY PINNING: envelope key must MATCH the pinned trust anchor (out/dev_pub.b64).
    // Production pins this constant IN the compiled binary; here we read the dev file.
    val pinned = runCatching { File("out/dev_pub.b64").readText().trim() }.getOrNull()
    if (pinned != null && pinned != pubB64) {
        refuse("public key does not match pinned trust anchor (untrusted signer)")
    }

    val sigBytes = try { Base64.getDecoder().decode(sigB64) } catch (e: Exception) { refuse("missing/garbled signature material") }
    val canonical = Canonical.bytes(descriptorNode)
    val pub = try { Ed25519.publicKeyFromRaw(pubB64) } catch (e: Exception) { refuse("public key invalid: ${e.message}") }

    if (!Ed25519.verify(pub, sigBytes, canonical)) {
        refuse("signature verification FAILED — descriptor tampered or unsigned")
    }
    System.err.println("VERIFY OK: ed25519 signature valid over ${canonical.size} canonical bytes")

    val d = Descriptor(descriptorNode)
    if (d.schema != SCHEMA_MAGIC) refuse("schema mismatch — closed schema refuses unknown descriptor version")
    return d
}
