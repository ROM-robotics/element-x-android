/*
 * Copyright 2026 Open Source Robotics For Myanmar
 *
 * SPDX-License-Identifier: AGPL-3.0-only
 * Please see LICENSE files in the repository root for full details.
 */

package io.element.android.features.burmeseasr.impl

internal data class AiReplyTranslation(
    val translation: String,
    val burmeseSummary: String,
    val englishSummary: String,
)

/**
 * Splits the combined translation/summary response used to read `!ai` replies aloud.
 * If the model ignores the requested tags, the full translation is kept for display and
 * a short extractive summary is used for speech instead.
 */
internal object AiReplyTranslationParser {
    private const val MAX_SUMMARY_CHARS = 320
    private const val MIN_SUMMARY_CHARS = 20

    private val translationRegex = tagRegex("translation")
    private val burmeseSummaryRegex = tagRegex("summary")
    private val englishSummaryRegex = tagRegex("english_summary")
    private val markdownHeadingRegex = Regex("^#{1,6}\\s*")
    private val markdownListRegex = Regex("^[-*+]\\s+")
    private val markdownLinkRegex = Regex("\\[([^\\]]+)]\\([^)]+\\)")
    private val horizontalRuleRegex = Regex("^[-*_]{3,}\\s*$")
    private val whitespaceRegex = Regex("\\s+")
    private val paragraphSplitRegex = Regex("\\n\\s*\\n")

    fun parse(raw: String, sourceText: String): AiReplyTranslation {
        val cleaned = stripOuterCodeFence(raw)
        val translation = extractSection(translationRegex, cleaned)
        val burmeseSummary = extractSection(burmeseSummaryRegex, cleaned)
        val englishSummary = extractSection(englishSummaryRegex, cleaned)
        val hasTags = translation != null || burmeseSummary != null || englishSummary != null
        val stripped = if (hasTags) {
            removeTagSections(cleaned, listOf(translationRegex, burmeseSummaryRegex, englishSummaryRegex))
        } else {
            cleaned
        }
        val finalTranslation = translation?.takeIf { it.isNotBlank() }
            ?: stripped.takeIf { it.isNotBlank() }
            ?: cleaned.trim()
        val finalBurmeseSummary = burmeseSummary?.takeIf { it.isNotBlank() }
            ?: fallbackSpeechSummary(finalTranslation)
        val finalEnglishSummary = englishSummary?.takeIf { it.isNotBlank() }
            ?: fallbackSpeechSummary(sourceText)
        return AiReplyTranslation(
            translation = finalTranslation,
            burmeseSummary = finalBurmeseSummary.ifBlank { finalTranslation },
            englishSummary = finalEnglishSummary,
        )
    }

    fun fallback(translation: String, sourceText: String): AiReplyTranslation {
        val trimmedTranslation = translation.trim()
        val trimmedSource = sourceText.trim()
        return AiReplyTranslation(
            translation = trimmedTranslation,
            burmeseSummary = fallbackSpeechSummary(trimmedTranslation).ifBlank { trimmedTranslation },
            englishSummary = fallbackSpeechSummary(trimmedSource).ifBlank { trimmedSource },
        )
    }

    fun fallbackSpeechSummary(text: String): String {
        val withoutCodeBlocks = stripFencedCodeBlocks(text)
        val paragraph = withoutCodeBlocks
            .split(paragraphSplitRegex)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && it.any(Char::isLetter) }
            ?: return ""
        val cleaned = paragraph.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !horizontalRuleRegex.matches(it) }
            .joinToString(" ") { line ->
                line
                    .replace(markdownLinkRegex, "$1")
                    .replace(markdownHeadingRegex, "")
                    .replace(markdownListRegex, "")
                    .replace("`", "")
            }
            .replace(whitespaceRegex, " ")
            .trim()
        if (cleaned.isEmpty()) return ""
        if (cleaned.length <= MAX_SUMMARY_CHARS) return cleaned

        val prefix = cleaned.take(MAX_SUMMARY_CHARS)
        val lastSentenceEnd = prefix.indexOfLast { it in ".!?။" }
        if (lastSentenceEnd >= MIN_SUMMARY_CHARS) {
            return prefix.take(lastSentenceEnd + 1).trim()
        }
        val lastSpace = prefix.lastIndexOf(' ')
        val cut = if (lastSpace >= MIN_SUMMARY_CHARS) prefix.take(lastSpace) else prefix
        return cut.trimEnd() + "…"
    }

    private fun tagRegex(tag: String) = Regex(
        "<$tag>\\s*(.*?)\\s*</$tag>",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )

    private fun extractSection(regex: Regex, text: String): String? {
        return regex.find(text)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun removeTagSections(text: String, regexes: List<Regex>): String {
        return regexes.fold(text) { current, regex -> regex.replace(current, "") }.trim()
    }

    private fun stripOuterCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```") || !trimmed.endsWith("```")) return trimmed
        val firstNewline = trimmed.indexOf('\n')
        if (firstNewline < 0) return trimmed
        val withoutOpening = trimmed.substring(firstNewline + 1).trimEnd()
        if (!withoutOpening.endsWith("```")) return trimmed
        return withoutOpening.removeSuffix("```").trim()
    }

    private fun stripFencedCodeBlocks(text: String): String {
        val result = StringBuilder()
        var inFence = false
        for (rawLine in text.lineSequence()) {
            val trimmedStart = rawLine.trimStart()
            if (trimmedStart.startsWith("```") || trimmedStart.startsWith("~~~")) {
                inFence = !inFence
                continue
            }
            if (!inFence) {
                result.append(rawLine).append('\n')
            }
        }
        return result.toString()
    }
}
