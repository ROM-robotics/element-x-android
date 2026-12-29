/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import timber.log.Timber

/**
 * Uses Android's built-in speech recognizer with an English locale and offline preference.
 * On API 33+ the on-device recognizer is used when the device reports one available.
 */
internal class AndroidSpeechEngine(
    private val context: Context,
) {
    private var recognizer: SpeechRecognizer? = null
    private var active = false

    fun start(
        localeTag: String,
        onPartial: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onResult: (String) -> Unit,
        onError: (Int) -> Unit,
    ): Boolean {
        release()
        if (!isRecognitionAvailable()) return false

        val created = createRecognizer() ?: return false
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) {
                // Typical RMS dB range is roughly -2..10; normalize to 0..1 for the waveform.
                val level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                onLevel(level)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!text.isNullOrBlank()) onPartial(text)
            }

            override fun onResults(results: Bundle?) {
                active = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                onResult(text)
            }

            override fun onError(error: Int) {
                active = false
                onError(error)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }
        recognizer = created
        created.setRecognitionListener(listener)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        }
        return try {
            created.startListening(intent)
            active = true
            true
        } catch (throwable: Throwable) {
            Timber.e(throwable, "Unable to start speech recognition")
            release()
            false
        }
    }

    fun stopListening() {
        if (!active) return
        runCatching { recognizer?.stopListening() }
    }

    fun release() {
        active = false
        val current = recognizer
        recognizer = null
        if (current != null) {
            runCatching { current.cancel() }
            runCatching { current.destroy() }
        }
    }

    private fun isRecognitionAvailable(): Boolean {
        if (SpeechRecognizer.isRecognitionAvailable(context)) return true
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    }

    private fun createRecognizer(): SpeechRecognizer? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        ) {
            try {
                return SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } catch (throwable: Throwable) {
                Timber.w(throwable, "On-device speech recognizer unavailable, using default recognizer")
            }
        }
        return try {
            SpeechRecognizer.createSpeechRecognizer(context)
        } catch (throwable: Throwable) {
            Timber.e(throwable, "Unable to create speech recognizer")
            null
        }
    }
}
