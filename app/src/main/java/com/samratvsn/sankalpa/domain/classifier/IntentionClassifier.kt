package com.samratvsn.sankalpa.domain.classifier

import com.samratvsn.sankalpa.domain.model.IntentionBucket

/** Pure-Kotlin classifier seam. Beta uses rules only; AI/MCP implementations plug in here later. */
interface IntentionClassifier {
    fun classify(text: String): IntentionBucket
}
