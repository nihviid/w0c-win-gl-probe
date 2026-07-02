// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
// Usage: sign <descriptor.json> <out.signed.json>
// Produces { descriptor, sig{alg,publicKey,signature} }; signature covers the
// CANONICAL bytes of the descriptor (byte-rules identical to Wave 0).

package spike

import com.fasterxml.jackson.databind.node.ObjectNode
import java.io.File
import java.util.Base64

fun main(args: Array<String>) {
    if (args.size != 2) { System.err.println("usage: sign <descriptor.json> <out.signed.json>"); kotlin.system.exitProcess(2) }
    val inPath = args[0]; val outPath = args[1]

    val privB64 = File("out/dev_priv.b64").readText().trim()
    val pubB64 = File("out/dev_pub.b64").readText().trim()
    val priv = Ed25519.privateKeyFromRaw(privB64)

    val descriptor = MAPPER.readTree(File(inPath))
    val canonical = Canonical.bytes(descriptor)
    val signature = Ed25519.sign(priv, canonical)
    val sigB64 = Base64.getEncoder().encodeToString(signature)

    val env: ObjectNode = MAPPER.createObjectNode()
    env.set<ObjectNode>("descriptor", descriptor)
    val sig = MAPPER.createObjectNode()
    sig.put("alg", "ed25519")
    sig.put("publicKey", pubB64)
    sig.put("signature", sigB64)
    env.set<ObjectNode>("sig", sig)

    MAPPER.writerWithDefaultPrettyPrinter().writeValue(File(outPath), env)
    println("sign: $inPath -> $outPath  (${canonical.size} canonical bytes, ed25519)")
}
