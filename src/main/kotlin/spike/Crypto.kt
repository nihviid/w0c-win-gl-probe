// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
//
// Ed25519 sign/verify using ONLY java.security (JDK 15+ built-in — no BouncyCastle).
// Keys are stored as RAW 32-byte base64 (same convention as Wave 0's CryptoKit
// rawRepresentation), so the two spikes speak the same key format on the wire.
//
// The wrinkle vs CryptoKit: java.security's KeyFactory wants X.509 (public) / PKCS#8
// (private) DER, not raw 32-byte keys. We hand-wrap the raw bytes in the fixed DER
// prefixes for Ed25519 — this is the one real piece of friction the JDK adds here.

package spike

import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

object Ed25519 {
    // Fixed DER prefix for an X.509 SubjectPublicKeyInfo wrapping a raw Ed25519 pubkey.
    private val PUB_DER_PREFIX = byteArrayOf(
        0x30, 0x2a, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70, 0x03, 0x21, 0x00
    )
    // Fixed DER prefix for a PKCS#8 wrapping a raw 32-byte Ed25519 seed.
    private val PRIV_DER_PREFIX = byteArrayOf(
        0x30, 0x2e, 0x02, 0x01, 0x00, 0x30, 0x05, 0x06, 0x03, 0x2b, 0x65, 0x70,
        0x04, 0x22, 0x04, 0x20
    )

    fun generateRawKeypair(): Pair<String, String> {
        val kpg = KeyPairGenerator.getInstance("Ed25519")
        val kp = kpg.generateKeyPair()
        // Extract raw 32 bytes from the DER encodings (last 32 bytes in each case).
        val pubDer = kp.public.encoded          // X.509
        val privDer = kp.private.encoded         // PKCS#8
        val rawPub = pubDer.copyOfRange(pubDer.size - 32, pubDer.size)
        val rawPriv = privDer.copyOfRange(privDer.size - 32, privDer.size)
        val b64 = Base64.getEncoder()
        return b64.encodeToString(rawPub) to b64.encodeToString(rawPriv)
    }

    fun publicKeyFromRaw(rawB64: String): PublicKey {
        val raw = Base64.getDecoder().decode(rawB64)
        require(raw.size == 32) { "raw ed25519 pubkey must be 32 bytes, got ${raw.size}" }
        val der = PUB_DER_PREFIX + raw
        return KeyFactory.getInstance("Ed25519").generatePublic(X509EncodedKeySpec(der))
    }

    fun privateKeyFromRaw(rawB64: String): PrivateKey {
        val raw = Base64.getDecoder().decode(rawB64)
        require(raw.size == 32) { "raw ed25519 seed must be 32 bytes, got ${raw.size}" }
        val der = PRIV_DER_PREFIX + raw
        return KeyFactory.getInstance("Ed25519").generatePrivate(PKCS8EncodedKeySpec(der))
    }

    fun sign(priv: PrivateKey, msg: ByteArray): ByteArray {
        val s = Signature.getInstance("Ed25519")
        s.initSign(priv)
        s.update(msg)
        return s.sign()
    }

    fun verify(pub: PublicKey, sig: ByteArray, msg: ByteArray): Boolean {
        return try {
            val s = Signature.getInstance("Ed25519")
            s.initVerify(pub)
            s.update(msg)
            s.verify(sig)
        } catch (e: Exception) { false }
    }
}

fun refuse(msg: String): Nothing {
    System.err.println("REFUSE: $msg")
    kotlin.system.exitProcess(1)
}
