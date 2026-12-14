/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.data.remote

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class YouTubeSessionStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val preferences = context.getSharedPreferences("innertube_session", Context.MODE_PRIVATE)

    fun load(): YouTubeSession? = runCatching {
        val encoded = preferences.getString(PAYLOAD_KEY, null) ?: return null
        val payload = decrypt(encoded)
        val json = JSONObject(payload)
        YouTubeSession(
            cookie = json.getString("cookie"),
            visitorData = json.optString("visitorData").takeIf { it.isNotBlank() },
            dataSyncId = json.optString("dataSyncId").takeIf { it.isNotBlank() },
            poToken = json.optString("poToken").takeIf { it.isNotBlank() }
        ).normalized().takeIf { it.isAuthenticated }
    }.getOrNull()

    fun save(session: YouTubeSession) {
        val normalized = session.normalized()
        require(normalized.isAuthenticated) { "La sesión de YouTube no contiene SAPISID." }
        val json = JSONObject().apply {
            put("cookie", normalized.cookie)
            put("visitorData", normalized.visitorData.orEmpty())
            put("dataSyncId", normalized.dataSyncId.orEmpty())
            put("poToken", normalized.poToken.orEmpty())
        }
        preferences.edit().putString(PAYLOAD_KEY, encrypt(json.toString())).apply()
    }

    fun clear() = preferences.edit().remove(PAYLOAD_KEY).apply()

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
        const val PAYLOAD_KEY = "encrypted_payload"
        const val KEY_ALIAS = "frikimusic_innertube_session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
