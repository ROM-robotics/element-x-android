/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import android.util.Base64
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

internal class GeminiEngine {
    val provider: CloudProvider = CloudProvider.Gemini

    suspend fun transcribe(apiKey: String, audio: ByteArray): String {
        val key = requireKey(apiKey)
        if (audio.isEmpty()) throw BurmeseAsrException.EmptyRecording
        if (audio.size > MAX_AUDIO_BYTES) throw BurmeseAsrException.AudioTooLarge(provider)

        var lastFailure: ProviderRequestFailure? = null
        for (modelId in TRANSCRIPTION_MODELS) {
            val payload = buildJsonObject {
                put("model", modelId)
                putJsonArray("input") {
                    addJsonObject {
                        put("type", "audio")
                        put("data", Base64.encodeToString(audio, Base64.NO_WRAP))
                        put("mime_type", "audio/wav")
                    }
                }
                putJsonObject("generation_config") {
                    putJsonObject("transcription_config") {
                        putJsonArray("language_codes") { add("my-MM") }
                        putJsonObject("mode") { put("type", "verbatim") }
                    }
                }
            }
            try {
                val response = CloudHttp.postJson(ENDPOINT, mapOf("x-goog-api-key" to key), payload)
                val text = extractText(response).trim()
                if (text.isBlank()) throw BurmeseAsrException.NoTranscriptInResponse(provider)
                return text
            } catch (failure: ProviderRequestFailure) {
                if (failure.isModelUnavailable) {
                    lastFailure = failure
                    continue
                }
                throw BurmeseAsrException.RequestFailed(provider, failure.message)
            } catch (invalid: BurmeseAsrException.InvalidResponse) {
                throw invalid
            } catch (_: java.io.IOException) {
                throw BurmeseAsrException.RequestFailed(provider, "network error")
            }
        }
        throw BurmeseAsrException.RequestFailed(provider, lastFailure?.message ?: "invalid response")
    }

    suspend fun translateToEnglish(apiKey: String, text: String): String =
        translate(apiKey, text, TranslationPrompt.TRANSLATE_TO_ENGLISH)

    suspend fun translateToBurmese(apiKey: String, text: String): String =
        translate(apiKey, text, TranslationPrompt.TRANSLATE_TO_BURMESE)

    suspend fun translateAiReply(apiKey: String, text: String): String =
        translate(apiKey, text, TranslationPrompt.TRANSLATE_AI_REPLY)

    private suspend fun translate(apiKey: String, text: String, systemInstruction: String): String {
        val key = requireKey(apiKey)
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw BurmeseAsrException.EmptyTranslation

        var lastFailure: ProviderRequestFailure? = null
        for (modelId in TRANSLATION_MODELS) {
            val payload = buildJsonObject {
                put("model", modelId)
                put("system_instruction", systemInstruction)
                put("input", trimmed)
            }
            try {
                val response = CloudHttp.postJson(ENDPOINT, mapOf("x-goog-api-key" to key), payload)
                val translated = extractText(response).trim()
                if (translated.isEmpty()) throw BurmeseAsrException.EmptyTranslation
                return translated
            } catch (failure: ProviderRequestFailure) {
                if (failure.isModelUnavailable) {
                    lastFailure = failure
                    continue
                }
                throw BurmeseAsrException.TranslationFailed(failure.message)
            } catch (_: java.io.IOException) {
                throw BurmeseAsrException.TranslationFailed("network error")
            }
        }
        throw BurmeseAsrException.TranslationFailed(lastFailure?.message ?: "invalid response")
    }

    private fun requireKey(apiKey: String): String {
        val key = apiKey.trim()
        if (key.isEmpty()) throw BurmeseAsrException.ApiKeyMissing(provider)
        return key
    }

    private fun extractText(json: JsonObject): String {
        val outputText = json["output_text"]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
        if (!outputText.isNullOrEmpty()) return outputText

        val parts = buildList {
            val steps = json["steps"] as? JsonArray
            if (steps != null) {
                for (stepElement in steps) {
                    val content = (stepElement as? JsonObject)?.get("content") as? JsonArray ?: continue
                    for (itemElement in content) {
                        val item = itemElement as? JsonObject ?: continue
                        if (item["type"]?.jsonPrimitive?.contentOrNull == "text") {
                            item["text"]?.jsonPrimitive?.contentOrNull?.let(::add)
                        }
                    }
                }
            }
            if (isEmpty()) {
                val outputs = json["outputs"] as? JsonArray
                if (outputs != null) {
                    for (itemElement in outputs) {
                        val item = itemElement as? JsonObject ?: continue
                        if (item["type"]?.jsonPrimitive?.contentOrNull == "text") {
                            item["text"]?.jsonPrimitive?.contentOrNull?.let(::add)
                        }
                    }
                }
            }
        }
        return parts.joinToString("\n")
    }

    private companion object {
        const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
        val TRANSCRIPTION_MODELS = listOf("gemini-transcribe-1", "gemini-3.5-transcribe")
        val TRANSLATION_MODELS = listOf("gemini-flash-lite-latest", "gemini-3.5-flash-lite", "gemini-3.1-flash-lite")
        const val MAX_AUDIO_BYTES = 50 * 1024 * 1024
    }
}
