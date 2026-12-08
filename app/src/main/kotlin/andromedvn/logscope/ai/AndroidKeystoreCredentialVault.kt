package andromedvn.logscope.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class AndroidKeystoreCredentialVault(context: Context) {
    private val preferences = context.getSharedPreferences("ai_credentials", Context.MODE_PRIVATE)

    fun hasCredential(): Boolean = preferences.contains("ciphertext") && preferences.contains("iv")

    fun saveCredential(credential: String) {
        require(credential.isNotBlank()) { "Credential cannot be blank" }
        val envelope = AesGcmCredentialCipher.encrypt(credential, key())
        val saved = preferences.edit()
            .putString("ciphertext", Base64.encodeToString(envelope.ciphertext, Base64.NO_WRAP))
            .putString("iv", Base64.encodeToString(envelope.iv, Base64.NO_WRAP))
            .commit()
        check(saved) { "Credential could not be saved" }
    }

    fun loadCredential(): String? {
        val ciphertext = preferences.getString("ciphertext", null) ?: return null
        val iv = preferences.getString("iv", null) ?: return null
        val envelope = AesGcmCredentialCipher.Envelope(
            Base64.decode(iv, Base64.NO_WRAP),
            Base64.decode(ciphertext, Base64.NO_WRAP),
        )
        return AesGcmCredentialCipher.decrypt(envelope, key())
    }

    fun clear() {
        preferences.edit(commit = true) { remove("ciphertext").remove("iv") }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val ALIAS = "andromedvn.logscope.ai.credential.v1"
    }
}
