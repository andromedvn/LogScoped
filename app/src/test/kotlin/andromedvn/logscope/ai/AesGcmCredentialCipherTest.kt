package andromedvn.logscope.ai

import javax.crypto.KeyGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith

class AesGcmCredentialCipherTest {
    @Test
    fun `round trips UTF8 credentials without storing plaintext in ciphertext`() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val envelope = AesGcmCredentialCipher.encrypt("fake-credential-😀", key)
        assertFalse(envelope.ciphertext.toString(Charsets.UTF_8).contains("fake-credential"))
        assertEquals("fake-credential-😀", AesGcmCredentialCipher.decrypt(envelope, key))
    }

    @Test
    fun `rejects a different key`() {
        val generator = KeyGenerator.getInstance("AES").apply { init(256) }
        val envelope = AesGcmCredentialCipher.encrypt("secret", generator.generateKey())
        assertFailsWith<Exception> { AesGcmCredentialCipher.decrypt(envelope, generator.generateKey()) }
    }
}
