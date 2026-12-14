/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.repository

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GeminiApiSettingsRepository @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val preferences = context.getSharedPreferences("gemini_ai_dj", Context.MODE_PRIVATE)

    private val _apiKey = MutableStateFlow(loadApiKey())
    val apiKey: StateFlow<String?> = _apiKey.asStateFlow()

    private val _aiDjEnabled = MutableStateFlow(preferences.getBoolean(KEY_AI_DJ_ENABLED, false))
    val aiDjEnabled: StateFlow<Boolean> = _aiDjEnabled.asStateFlow()

    private val _voiceName = MutableStateFlow(
        preferences.getString(KEY_VOICE_NAME, DEFAULT_VOICE) ?: DEFAULT_VOICE
    )
    val voiceName: StateFlow<String> = _voiceName.asStateFlow()

    fun setVoiceName(value: String) {
        if (value.isBlank()) return
        _voiceName.value = value
        preferences.edit().putString(KEY_VOICE_NAME, value).apply()
    }

    fun setApiKey(value: String) {
        val trimmed = value.trim()
        if (trimmed.isBlank()) return
        preferences.edit().putString(KEY_API_KEY, encrypt(trimmed)).apply()
        _apiKey.value = trimmed
    }

    fun clearApiKey() {
        preferences.edit().remove(KEY_API_KEY).apply()
        _apiKey.value = null
        setAiDjEnabled(false)
    }

    fun setAiDjEnabled(value: Boolean) {
        if (value && _apiKey.value.isNullOrBlank()) return
        _aiDjEnabled.value = value
        preferences.edit().putBoolean(KEY_AI_DJ_ENABLED, value).apply()
    }

    private fun loadApiKey(): String? = runCatching {
        val encoded = preferences.getString(KEY_API_KEY, null) ?: return null
        decrypt(encoded).takeIf { it.isNotBlank() }
    }.getOrNull()

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .build()
            )
        }.generateKey()
    }

    private fun encrypt(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, secretKey()) }
        val cipherText = cipher.doFinal(value.toByteArray(StandardCharsets.UTF_8))
        return Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(cipherText, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val pieces = value.split(":", limit = 2)
        require(pieces.size == 2)
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(
                Cipher.DECRYPT_MODE,
                secretKey(),
                GCMParameterSpec(128, Base64.decode(pieces[0], Base64.NO_WRAP))
            )
        }
        return String(cipher.doFinal(Base64.decode(pieces[1], Base64.NO_WRAP)), StandardCharsets.UTF_8)
    }

    private companion object {
        const val KEY_API_KEY = "encrypted_api_key"
        const val KEY_AI_DJ_ENABLED = "ai_dj_enabled"
        const val KEY_VOICE_NAME = "ai_dj_voice_name"
        const val DEFAULT_VOICE = "Puck"
        const val KEY_ALIAS = "frikimusic_gemini_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
