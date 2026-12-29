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
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Reads Burmese text aloud with Gemini's free-tier text-to-speech model.
 * Uses the same Google AI Studio API key stored for Gemini transcription.
 */
internal class GeminiTextToSpeechEngine {
    suspend fun synthesizeBurmese(text: String, apiKey: String): ByteArray {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) throw BurmeseAsrException.EmptyTranslation
        val key = apiKey.trim()
        if (key.isEmpty()) throw BurmeseAsrException.ApiKeyMissing(CloudProvider.Gemini)

        var lastFailure: ProviderRequestFailure? = null
        for (modelId in MODELS) {
            val payload = buildJsonObject {
                put("model", modelId)
                put("input", buildJsonArray {
                    addJsonObject {
                        put("type", "user_input")
                        put("content", buildJsonArray {
                            addJsonObject {
                                put("type", "text")
                                put("text", trimmed)
                            }
                        })
                    }
                })
                put("response_format", buildJsonObject { put("type", "audio") })
                put("generation_config", buildJsonObject {
                    put("speech_config", buildJsonArray {
                        addJsonObject { put("voice", VOICE) }
                    })
                })
            }
            try {
                val response = CloudHttp.postJson(ENDPOINT, mapOf("x-goog-api-key" to key), payload)
                return extractAudioData(response)
                    ?: throw ProviderRequestFailure(0, "Invalid response from server")
            } catch (failure: ProviderRequestFailure) {
                if (failure.isModelUnavailable) {
                    lastFailure = failure
                    continue
                }
                throw BurmeseAsrException.RequestFailed(CloudProvider.Gemini, failure.message)
            } catch (_: java.io.IOException) {
                throw BurmeseAsrException.RequestFailed(CloudProvider.Gemini, "network error")
            }
        }
        throw BurmeseAsrException.RequestFailed(CloudProvider.Gemini, lastFailure?.message ?: "invalid response")
    }

    private fun extractAudioData(json: JsonObject): ByteArray? {
        val outputAudio = (json["output_audio"] as? JsonObject)?.get("data")
            ?.jsonPrimitive?.contentOrNull
        decodeWav(outputAudio)?.let { return it }

        val steps = json["steps"] as? JsonArray
        if (steps != null) {
            val modelSteps = steps.filter { step ->
                ((step as? JsonObject)?.get("type")?.jsonPrimitive?.contentOrNull == "model_output")
            }
            lastAudioData(modelSteps)?.let { return it }
            lastAudioData(steps)?.let { return it }
        }
        val outputs = json["outputs"] as? JsonArray
        if (outputs != null) {
            lastAudioData(outputs)?.let { return it }
        }
        return null
    }

    private fun lastAudioData(containers: List<Any?>): ByteArray? {
        var lastAudio: ByteArray? = null
        for (container in containers) {
            val content = (container as? JsonObject)?.get("content") as? JsonArray ?: continue
            for (itemElement in content) {
                val item = itemElement as? JsonObject ?: continue
                if (item["type"]?.jsonPrimitive?.contentOrNull != "audio") continue
                val data = item["data"]?.jsonPrimitive?.contentOrNull
                decodeWav(data)?.let { lastAudio = it }
            }
        }
        return lastAudio
    }

    private fun decodeWav(base64: String?): ByteArray? {
        if (base64.isNullOrBlank()) return null
        val bytes = try {
            Base64.decode(base64, Base64.DEFAULT)
        } catch (_: Throwable) {
            return null
        }
        if (bytes.size <= WAV_HEADER_SIZE) return null
        if (bytes[0] != 'R'.code.toByte() || bytes[1] != 'I'.code.toByte() ||
            bytes[2] != 'F'.code.toByte() || bytes[3] != 'F'.code.toByte()
        ) {
            return null
        }
        return bytes
    }

    private companion object {
        const val ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/interactions"
        const val VOICE = "Kore"
        const val WAV_HEADER_SIZE = 44
        val MODELS = listOf("gemini-3.8-flash-tts")
    }
}
