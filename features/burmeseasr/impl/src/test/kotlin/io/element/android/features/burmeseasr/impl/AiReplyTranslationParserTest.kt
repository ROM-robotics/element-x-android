/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AiReplyTranslationParserTest {
    @Test
    fun `parse extracts tagged translation and speech summaries`() {
        val raw = """
            <translation>
            ဗမာဘာသာပြန်
            </translation>
            <summary>
            ဗမာအကျဉ်းချုပ်
            </summary>
            <english_summary>
            English summary
            </english_summary>
        """.trimIndent()

        val result = AiReplyTranslationParser.parse(raw, "Full English reply")

        assertThat(result).isEqualTo(
            AiReplyTranslation(
                translation = "ဗမာဘာသာပြန်",
                burmeseSummary = "ဗမာအကျဉ်းချုပ်",
                englishSummary = "English summary",
            )
        )
    }

    @Test
    fun `parse accepts code fenced case insensitive tags`() {
        val raw = """
            ```
            <TRANSLATION>
            ဗမာဘာသာပြန်
            </TRANSLATION>
            <Summary>
            ဗမာအကျဉ်းချုပ်
            </Summary>
            <ENGLISH_SUMMARY>
            English summary
            </ENGLISH_SUMMARY>
            ```
        """.trimIndent()

        val result = AiReplyTranslationParser.parse(raw, "Full English reply")

        assertThat(result.translation).isEqualTo("ဗမာဘာသာပြန်")
        assertThat(result.burmeseSummary).isEqualTo("ဗမာအကျဉ်းချုပ်")
        assertThat(result.englishSummary).isEqualTo("English summary")
    }

    @Test
    fun `parse falls back to extractive summaries when tags are missing`() {
        val source = "First paragraph explains the result.\n\nSecond paragraph has details."
        val translation = "ပထမစာပိုဒ်က ရလဒ်ကို ရှင်းပြသည်။\n\nဒုတိယစာပိုဒ်တွင် အသေးစိတ်ရှိသည်။"

        val result = AiReplyTranslationParser.parse(translation, source)

        assertThat(result.translation).isEqualTo(translation)
        assertThat(result.burmeseSummary).isEqualTo("ပထမစာပိုဒ်က ရလဒ်ကို ရှင်းပြသည်။")
        assertThat(result.englishSummary).isEqualTo("First paragraph explains the result.")
    }

    @Test
    fun `fallback speech summary skips code blocks and markdown syntax`() {
        val text = """
            ```kotlin
            val hidden = true
            ```

            # Result
            Done with [the file](https://example.com) and `--flag`.
        """.trimIndent()

        val result = AiReplyTranslationParser.fallbackSpeechSummary(text)

        assertThat(result).isEqualTo("Result Done with the file and --flag.")
    }

    @Test
    fun `fallback speech summary truncates long text at a sentence boundary`() {
        val firstSentence = "This is a short first sentence."
        val filler = " More details follow and keep going for quite a while without stopping"
        val text = firstSentence + filler.repeat(10)

        val result = AiReplyTranslationParser.fallbackSpeechSummary(text)

        assertThat(result).isEqualTo(firstSentence)
    }
}
