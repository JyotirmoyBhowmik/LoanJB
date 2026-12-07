package com.jyotirmoyb.loan.data.remote

import com.jyotirmoyb.loan.data.security.Base64Compat
import java.nio.charset.StandardCharsets
import java.security.KeyPairGenerator
import java.security.Signature
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConfigSignatureVerifierTest {

    @Test
    fun verifiesValidEd25519DetachedSignatureAndRejectsTampering() {
        val keyPair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair()
        val payload = """{"schemaVersion":1,"dataVersion":"2026.12.1"}""".toByteArray(StandardCharsets.UTF_8)

        val signer = Signature.getInstance("Ed25519")
        signer.initSign(keyPair.private)
        signer.update(payload)
        val sigBase64 = Base64Compat.encode(signer.sign())
        val pubKeyBase64 = Base64Compat.encode(keyPair.public.encoded)

        assertTrue(
            RemoteConfigSignatureVerifier.verifyDetachedSignature(
                payload = payload,
                signatureBase64 = sigBase64,
                publicKeyX509Base64 = pubKeyBase64
            )
        )

        val tampered = """{"schemaVersion":1,"dataVersion":"2026.12.9"}""".toByteArray(StandardCharsets.UTF_8)
        assertFalse(
            RemoteConfigSignatureVerifier.verifyDetachedSignature(
                payload = tampered,
                signatureBase64 = sigBase64,
                publicKeyX509Base64 = pubKeyBase64
            )
        )
        assertFalse(
            RemoteConfigSignatureVerifier.verifyDetachedSignature(
                payload = payload,
                signatureBase64 = null,
                publicKeyX509Base64 = pubKeyBase64
            )
        )
    }
}
