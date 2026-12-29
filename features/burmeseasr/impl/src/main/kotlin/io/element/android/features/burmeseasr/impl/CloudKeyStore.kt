/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.element.android.features.burmeseasr.api.BurmeseAsrModel
import io.element.android.libraries.di.annotations.ApplicationContext
import timber.log.Timber
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores per-provider cloud API keys encrypted with an Android Keystore AES/GCM key.
 * The selected ASR model preference is stored unencrypted in the same preferences file.
 */
@SingleIn(AppScope::class)
@Inject
class CloudKeyStore(
    @ApplicationContext private val context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun selectedModel(): BurmeseAsrModel {
        return BurmeseAsrModel.fromStorageKey(prefs.getString(KEY_SELECTED_MODEL, null))
    }

    fun saveSelectedModel(model: BurmeseAsrModel) {
        prefs.edit().putString(KEY_SELECTED_MODEL, model.storageKey).apply()
    }

    fun configuredModels(): Set<BurmeseAsrModel> {
        return BurmeseAsrModel.entries
            .filter { it.isCloud && load(it).isNotEmpty() }
            .toSet()
    }

    fun load(model: BurmeseAsrModel): String {
        if (!model.isCloud) return ""
        val stored = prefs.getString(preferenceKey(model), null) ?: return ""
        if (stored.isEmpty()) return ""
        return try {
            decrypt(stored)
        } catch (throwable: Throwable) {
            Timber.w(throwable, "Unable to decrypt API key for ${model.storageKey}")
            ""
        }
    }

    fun save(model: BurmeseAsrModel, value: String): Boolean {
        if (!model.isCloud) return false
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val encrypted = encrypt(trimmed)
            prefs.edit().putString(preferenceKey(model), encrypted).apply()
            true
        } catch (throwable: Throwable) {
            Timber.e(throwable, "Unable to save API key for ${model.storageKey}")
            false
        }
    }

    fun delete(model: BurmeseAsrModel) {
        if (!model.isCloud) return
        prefs.edit().remove(preferenceKey(model)).apply()
    }

    private fun preferenceKey(model: BurmeseAsrModel) = "api_key_${model.storageKey}"

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = iv + ciphertext
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decrypt(stored: String): String {
        val combined = Base64.decode(stored, Base64.NO_WRAP)
        if (combined.size <= IV_LENGTH_BYTES) return ""
        val iv = combined.copyOfRange(0, IV_LENGTH_BYTES)
        val ciphertext = combined.copyOfRange(IV_LENGTH_BYTES, combined.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val PREFS_NAME = "burmese_asr"
        const val KEY_SELECTED_MODEL = "selected_model"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "burmese_asr_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_LENGTH_BYTES = 12
        const val GCM_TAG_BITS = 128
    }
}
