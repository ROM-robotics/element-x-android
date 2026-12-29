/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal object CloudHttp {
    val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    val audioWavMediaType = "audio/wav".toMediaType()

    private val json = Json { ignoreUnknownKeys = true }

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    suspend fun Call.await(): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    continuation.resume(response)
                } else {
                    response.close()
                }
            }
        })
    }

    suspend fun postJson(
        url: String,
        headers: Map<String, String>,
        payload: JsonElement,
    ): JsonObject {
        val requestBody = payload.toString().toRequestBody(jsonMediaType)
        val builder = Request.Builder().url(url).post(requestBody)
        headers.forEach { (name, value) -> builder.header(name, value) }
        return executeJson(builder.build())
    }

    suspend fun executeJson(request: Request): JsonObject {
        val response = try {
            client.newCall(request).await()
        } catch (io: IOException) {
            throw io
        }
        response.use { result ->
            val bodyText = result.body?.string().orEmpty()
            val parsed = parseObjectOrNull(bodyText)
            if (!result.isSuccessful) {
                val message = parsed?.let(::errorMessage) ?: "HTTP ${result.code}"
                throw ProviderRequestFailure(result.code, message)
            }
            return parsed ?: throw ProviderRequestFailure(result.code, "Invalid response from server")
        }
    }

    fun parseObject(bodyText: String): JsonObject? = parseObjectOrNull(bodyText)

    private fun parseObjectOrNull(bodyText: String): JsonObject? {
        if (bodyText.isBlank()) return null
        return try {
            json.parseToJsonElement(bodyText).jsonObject
        } catch (_: Throwable) {
            null
        }
    }

    fun errorMessage(json: JsonObject): String? {
        val error = json["error"] as? JsonObject
        val errorMessage = error?.get("message")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
        if (!errorMessage.isNullOrBlank()) return errorMessage
        return json["message"]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
    }

    fun multipartPart(value: String): RequestBody = value.toRequestBody(null)
}
