// Copyright (C) 2026 RideMyByte
// SPDX-License-Identifier: AGPL-3.0-or-later

package de.ridemybyte.augenauf.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import de.ridemybyte.augenauf.core.AppState
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Geheimnisspeicher für HA Long-Lived Access Token.
 * AES-256-GCM, Schlüssel im AndroidKeyStore (Android-Keystore, keine Klartexte).
 */
class CryptoStore(private val context: Context) {

    private val keystore = KeyStore.getInstance("AndroidKeyStore").also { it.load(null) }

    companion object {
        private const val KEY_ALIAS = "augenauf_ha_token_v1"
        private const val PREF = "augenauf_secrets.preferences_pb"
        private const val KEY = "ha_access_token_cipher_text"
    }

    private fun ensureKey(): SecretKey {
        val existing = keystore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(false)
                .build()
        )
        return gen.generateKey()
    }

    private fun prefs() = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun encryptToken(plaintext: String): Boolean {
        return try {
            val key = ensureKey()
            val iv = ByteArray(12)
            SecureRandom().nextBytes(iv)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
            val cipherText = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val packed = iv + cipherText
            prefs().edit().putString(KEY, Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
            true
        } catch (e: Exception) { false }
    }

    fun decryptToken(): String? {
        return try {
            val encoded = prefs().getString(KEY, null) ?: return null
            val packed = Base64.decode(encoded, Base64.NO_WRAP)
            val iv = packed.copyOfRange(0, 12)
            val cipherText = packed.copyOfRange(12, packed.size)
            val key = ensureKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, javax.crypto.spec.GCMParameterSpec(128, iv))
            val plain = cipher.doFinal(cipherText).toString(Charsets.UTF_8)
            plain.ifBlank { null }
        } catch (e: Exception) { null }
    }

    fun hasToken(): Boolean = prefs().contains(KEY)

    fun removeToken() {
        prefs().edit().remove(KEY).apply()
    }

}
