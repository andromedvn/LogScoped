package andromedvn.logscope.ai

import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object AesGcmCredentialCipher {
    data class Envelope(val iv: ByteArray, val ciphertext: ByteArray)

    fun encrypt(value: String, key: SecretKey): Envelope {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return Envelope(cipher.iv, cipher.doFinal(value.toByteArray(Charsets.UTF_8)))
    }

    fun decrypt(envelope: Envelope, key: SecretKey): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, envelope.iv))
        return String(cipher.doFinal(envelope.ciphertext), Charsets.UTF_8)
    }
}
