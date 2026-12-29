/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.sqrt

/**
 * Records 16 kHz mono 16-bit PCM WAV audio for cloud transcription.
 */
internal class BurmeseAudioRecorder(
    private val context: Context,
) {
    private var audioRecord: AudioRecord? = null
    private var output: RandomAccessFile? = null
    private var file: File? = null

    @Volatile
    private var stopRequested = false

    @Volatile
    private var capturedBytes = 0L

    @SuppressLint("MissingPermission")
    fun start(): File {
        stopCaptureInternal()
        val recordFile = File(context.cacheDir, "burmese-asr-${UUID.randomUUID()}.wav")
        val minBufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        if (minBufferSize <= 0) {
            throw BurmeseAsrException.Underlying("Audio recording is not supported on this device")
        }
        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufferSize * 4,
            )
        } catch (throwable: Throwable) {
            Timber.e(throwable, "Unable to create AudioRecord")
            throw BurmeseAsrException.Underlying("Recording could not start")
        }
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw BurmeseAsrException.Underlying("Recording could not start")
        }
        val raf = RandomAccessFile(recordFile, "rw")
        try {
            raf.setLength(0)
            raf.write(ByteArray(WAV_HEADER_SIZE))
            record.startRecording()
        } catch (throwable: Throwable) {
            runCatching { record.release() }
            runCatching { raf.close() }
            recordFile.delete()
            Timber.e(throwable, "Unable to start recording")
            throw BurmeseAsrException.Underlying("Recording could not start")
        }
        audioRecord = record
        output = raf
        file = recordFile
        stopRequested = false
        capturedBytes = 0L
        return recordFile
    }

    suspend fun captureLoop(onLevel: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val record = audioRecord ?: return@withContext
        val raf = output ?: return@withContext
        try {
            val buffer = ShortArray(BLOCK_SAMPLES)
            val bytes = ByteArray(BLOCK_SAMPLES * 2)
            while (!stopRequested) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    var sum = 0.0
                    var byteIndex = 0
                    for (index in 0 until read) {
                        val sample = buffer[index]
                        sum += sample.toDouble() * sample.toDouble()
                        val value = sample.toInt()
                        bytes[byteIndex++] = (value and 0xFF).toByte()
                        bytes[byteIndex++] = ((value shr 8) and 0xFF).toByte()
                    }
                    raf.write(bytes, 0, read * 2)
                    capturedBytes += read * 2L
                    val rms = sqrt(sum / read) / 32768.0
                    val level = (rms * 3.0).coerceIn(0.0, 1.0).toFloat()
                    onLevel(level)
                } else if (read < 0) {
                    break
                }
            }
        } catch (throwable: Throwable) {
            Timber.e(throwable, "Error while capturing audio")
        } finally {
            releaseRecord()
            runCatching {
                raf.seek(0)
                raf.write(buildWavHeader(capturedBytes))
            }.onFailure { Timber.e(it, "Unable to finalize WAV header") }
            runCatching { raf.close() }
            if (output === raf) output = null
        }
    }

    fun stopCapture() {
        stopRequested = true
        runCatching { audioRecord?.stop() }
    }

    fun currentFile(): File? = file

    fun deleteFile() {
        releaseRecord()
        val current = file
        file = null
        current?.delete()
    }

    private fun stopCaptureInternal() {
        stopRequested = true
        runCatching { audioRecord?.stop() }
        releaseRecord()
        runCatching { output?.close() }
        output = null
        file?.delete()
        file = null
    }

    private fun releaseRecord() {
        val record = audioRecord
        audioRecord = null
        if (record != null) {
            runCatching { record.stop() }
            runCatching { record.release() }
        }
    }

    private fun buildWavHeader(dataSize: Long): ByteArray {
        val byteRate = SAMPLE_RATE * CHANNELS * BITS_PER_SAMPLE / 8
        val blockAlign = CHANNELS * BITS_PER_SAMPLE / 8
        val buffer = ByteBuffer.allocate(WAV_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray(Charsets.US_ASCII))
        buffer.putInt((36 + dataSize).toInt())
        buffer.put("WAVE".toByteArray(Charsets.US_ASCII))
        buffer.put("fmt ".toByteArray(Charsets.US_ASCII))
        buffer.putInt(16)
        buffer.putShort(1.toShort())
        buffer.putShort(CHANNELS.toShort())
        buffer.putInt(SAMPLE_RATE)
        buffer.putInt(byteRate)
        buffer.putShort(blockAlign.toShort())
        buffer.putShort(BITS_PER_SAMPLE.toShort())
        buffer.put("data".toByteArray(Charsets.US_ASCII))
        buffer.putInt(dataSize.toInt())
        return buffer.array()
    }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val CHANNELS = 1
        const val BITS_PER_SAMPLE = 16
        const val BLOCK_SAMPLES = 1_600 // 100 ms
        const val WAV_HEADER_SIZE = 44
    }
}
