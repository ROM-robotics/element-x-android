/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TranscriptPostProcessorTest {
    @Test
    fun `clean trims and collapses whitespace`() {
        assertThat(TranscriptPostProcessor.clean("  hello \n\t world  ")).isEqualTo("hello world")
    }

    @Test
    fun `clean normalizes non-breaking spaces`() {
        assertThat(TranscriptPostProcessor.clean("hello\u00A0world")).isEqualTo("hello world")
    }

    @Test
    fun `clean removes whitespace before Burmese punctuation`() {
        assertThat(TranscriptPostProcessor.clean("မင်္ဂလာပါ ။ နေကောင်းလား ၊")).isEqualTo("မင်္ဂလာပါ။ နေကောင်းလား၊")
    }
}
