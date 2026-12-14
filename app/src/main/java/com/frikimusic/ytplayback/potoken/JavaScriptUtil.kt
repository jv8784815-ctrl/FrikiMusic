/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.ytplayback.potoken

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okio.ByteString.Companion.decodeBase64
import okio.ByteString.Companion.toByteString

fun parseChallengeData(rawChallengeData: String): String {
    val envelope = Json.parseToJsonElement(rawChallengeData).jsonArray
    val challenge = envelope.descrambledPayload() ?: envelope.first().jsonArray
    val messageId = challenge.requiredText(0)
    val interpreterHash = challenge.requiredText(3)
    val script = challenge.requiredText(4)
    val scopeName = challenge.requiredText(5)
    val experimentState = challenge.requiredText(7)
    val safeScript = challenge.optionalWrappedText(1)
    val trustedUrl = challenge.optionalWrappedText(2)

    return buildJsonObject {
        put("messageId", messageId)
        putJsonObject("interpreterJavascript") {
            put("privateDoNotAccessOrElseSafeScriptWrappedValue", safeScript)
            put("privateDoNotAccessOrElseTrustedResourceUrlWrappedValue", trustedUrl)
        }
        put("interpreterHash", interpreterHash)
        put("program", script)
        put("globalName", scopeName)
        put("clientExperimentsStateBlob", experimentState)
    }.toString()
}

fun parseIntegrityTokenData(rawIntegrityTokenData: String): Pair<String, Long> {
    val values = Json.parseToJsonElement(rawIntegrityTokenData).jsonArray
    return base64ToU8(values.requiredText(0)) to values[1].jsonPrimitive.long
}

fun stringToU8(identifier: String): String = newUint8Array(identifier.toByteArray())

fun u8ToBase64(poToken: String): String = poToken
    .split(',')
    .map(String::toUByte)
    .map(UByte::toByte)
    .toByteArray()
    .toByteString()
    .base64()
    .replace('+', '-')
    .replace('/', '_')

private fun JsonArray.descrambledPayload(): JsonArray? {
    val encoded = getOrNull(1)?.let { element ->
        (element as? JsonPrimitive)?.takeIf(JsonPrimitive::isString)?.content
    } ?: return null
    return Json.parseToJsonElement(decodeScrambledText(encoded)).jsonArray
}

private fun JsonArray.requiredText(index: Int): String =
    getOrNull(index)?.jsonPrimitive?.contentOrNull
        ?: throw PoTokenException("Challenge data is incomplete")

private fun JsonArray.optionalWrappedText(index: Int): JsonElement {
    val wrapped = getOrNull(index)?.takeUnless { it is JsonNull }?.jsonArray ?: return JsonNull
    return wrapped.firstOrNull { item -> (item as? JsonPrimitive)?.isString == true } ?: JsonNull
}

private fun decodeScrambledText(value: String): String =
    base64ToBytes(value)
        .map { byte -> (byte + SCRAMBLE_OFFSET).toByte() }
        .toByteArray()
        .decodeToString()

private fun base64ToU8(value: String): String = newUint8Array(base64ToBytes(value))

private fun newUint8Array(values: ByteArray): String =
    "new Uint8Array([${values.joinToString(",") { byte -> byte.toUByte().toString() }}])"

private fun base64ToBytes(value: String): ByteArray {
    val normalized = value.replace('-', '+').replace('_', '/').replace('.', '=')
    return normalized.decodeBase64()?.toByteArray()
        ?: throw PoTokenException("Cannot base64 decode")
}

private const val SCRAMBLE_OFFSET = 97
