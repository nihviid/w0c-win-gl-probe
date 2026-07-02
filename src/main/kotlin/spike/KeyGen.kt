// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
// Writes out/dev_priv.b64 + out/dev_pub.b64 (raw 32-byte Ed25519, base64).

package spike

import java.io.File

fun main() {
    val (pub, priv) = Ed25519.generateRawKeypair()
    File("out").mkdirs()
    File("out/dev_priv.b64").writeText(priv)
    File("out/dev_pub.b64").writeText(pub)
    println("keygen: wrote out/dev_priv.b64 and out/dev_pub.b64 (Ed25519, java.security)")
    println("pub: $pub")
}
