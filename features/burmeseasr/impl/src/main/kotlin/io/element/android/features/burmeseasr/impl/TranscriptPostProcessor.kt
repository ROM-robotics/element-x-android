/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

object TranscriptPostProcessor {
    private val whitespaceRegex = Regex("\\s+")
    private val spaceBeforeBurmesePunctuationRegex = Regex("\\s+([။၊])")

    fun clean(text: String): String {
        return text
            .replace('\u00A0', ' ')
            .trim()
            .replace(whitespaceRegex, " ")
            .replace(spaceBeforeBurmesePunctuationRegex, "$1")
            .trim()
    }
}
