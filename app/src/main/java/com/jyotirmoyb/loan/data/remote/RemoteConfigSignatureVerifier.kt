package com.jyotirmoyb.loan.data.remote

import com.jyotirmoyb.loan.data.security.Base64Compat
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Verifies detached Ed25519 signatures over remote-config JSON payloads when a pinned
 * X.509-encoded Ed25519 public key is configured. Acts as an integrity layer on top of
 * [RemoteConfigValidator] schema and numeric bounds checks.
 */
object RemoteConfigSignatureVerifier {

    private const val ALGORITHM = "Ed25519"

    fun verifyDetachedSignature(payload: ByteArray, signatureBase64: String?, publicKeyX509Base64: String): Boolean {
        if (signatureBase64.isNullOrBlank() || publicKeyX509Base64.isBlank()) return false
        return runCatching {
            val keyBytes = Base64Compat.decode(publicKeyX509Base64.trim())
            val sigBytes = Base64Compat.decode(signatureBase64.trim())
            val keyFactory = KeyFactory.getInstance(ALGORITHM)
            val publicKey = keyFactory.generatePublic(X509EncodedKeySpec(keyBytes))
            val verifier = Signature.getInstance(ALGORITHM)
            verifier.initVerify(publicKey)
            verifier.update(payload)
            verifier.verify(sigBytes)
        }.getOrDefault(false)
    }
}
