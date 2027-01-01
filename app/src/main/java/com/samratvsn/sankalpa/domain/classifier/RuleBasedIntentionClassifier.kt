package com.samratvsn.sankalpa.domain.classifier

import com.samratvsn.sankalpa.domain.model.IntentionBucket
import javax.inject.Inject

/**
 * Deterministic keyword classifier. No Android imports, no network, no state.
 * Priority: REMEMBER > FOLLOW_UP > EXPLORE > DO (default).
 */
class RuleBasedIntentionClassifier @Inject constructor() : IntentionClassifier {

    override fun classify(text: String): IntentionBucket {
        val words = tokenize(text)
        if (words.isEmpty()) return IntentionBucket.DO
        return when {
            matches(words, REMEMBER_PHRASES) -> IntentionBucket.REMEMBER
            matches(words, FOLLOW_UP_PHRASES) -> IntentionBucket.FOLLOW_UP
            matches(words, EXPLORE_PHRASES) -> IntentionBucket.EXPLORE
            else -> IntentionBucket.DO
        }
    }

    private fun tokenize(text: String): List<String> =
        text.lowercase()
            .split(NON_LETTERS)
            .filter { it.isNotBlank() }

    private fun matches(words: List<String>, phrases: Set<String>): Boolean {
        val single = words.toSet()
        return phrases.any { phrase ->
            if (' ' in phrase) {
                val parts = phrase.split(' ')
                parts.size <= words.size && (0..words.size - parts.size).any { start ->
                    parts.indices.all { offset -> words[start + offset] == parts[offset] }
                }
            } else {
                phrase in single
            }
        }
    }

    private companion object {
        val NON_LETTERS = Regex("[^\\p{L}]+")

        val REMEMBER_PHRASES = setOf(
            "remember", "memory", "memories", "recall", "forget", "note", "journal", "logged",
            "remembered", "remind me about",
        )

        val FOLLOW_UP_PHRASES = setOf(
            "follow up", "followup", "call", "email", "mail", "reply", "respond", "send",
            "ask", "check in", "check on", "message", "text", "ping", "contact", "remind",
            "schedule", "book", "confirm", "reach out", "meet", "meeting",
        )

        val EXPLORE_PHRASES = setOf(
            "explore", "learn", "study", "read", "research", "practice", "try", "wander",
            "idea", "ideas", "curious", "investigate", "discover", "experiment", "understand",
            "question", "ponder", "consider", "review", "reflect", "why", "how",
        )
    }
}
