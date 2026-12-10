package com.rentease.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class AndroidKeystoreSessionStore(context: Context) : SessionStore {
    private val preferences = context.getSharedPreferences("rentease_secure_session", Context.MODE_PRIVATE)

    override suspend fun read(): SessionTokens? {
        val encoded = preferences.getString(SESSION_KEY, null) ?: return null
        val encrypted = Base64.decode(encoded, Base64.NO_WRAP)
        if (encrypted.size <= IV_LENGTH) throw IllegalStateException("Stored authentication session is malformed")
        val iv = encrypted.copyOfRange(0, IV_LENGTH)
        val ciphertext = encrypted.copyOfRange(IV_LENGTH, encrypted.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_LENGTH_BITS, iv))
        val decoded = String(cipher.doFinal(ciphertext), Charsets.UTF_8).split(DELIMITER, limit = 2)
        if (decoded.size != 2) throw IllegalStateException("Stored authentication session is malformed")
        return SessionTokens(
            accessToken = decoded[0],
            refreshToken = decoded[1],
        )
    }

    override suspend fun save(tokens: SessionTokens) {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val ciphertext = cipher.doFinal("${tokens.accessToken}$DELIMITER${tokens.refreshToken}".toByteArray(Charsets.UTF_8))
        val encrypted = cipher.iv + ciphertext
        val encoded = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        check(preferences.edit().putString(SESSION_KEY, encoded).commit()) {
            "Could not persist authentication session"
        }
    }

    override suspend fun clear() {
        check(preferences.edit().remove(SESSION_KEY).commit()) {
            "Could not clear authentication session"
        }
    }

    private fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val SESSION_KEY = "supabase_session_tokens"
        const val KEY_ALIAS = "rentease_supabase_session"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH = 12
        const val TAG_LENGTH_BITS = 128
        const val DELIMITER = "\u0000"
    }
}
