package com.samratvsn.sankalpa.domain.classifier

import com.samratvsn.sankalpa.domain.model.IntentionBucket
import org.junit.Assert.assertEquals
import org.junit.Test

class RuleBasedIntentionClassifierTest {

    private val classifier = RuleBasedIntentionClassifier()

    @Test
    fun `defaults to DO for unknown or empty text`() {
        assertEquals(IntentionBucket.DO, classifier.classify(""))
        assertEquals(IntentionBucket.DO, classifier.classify("   "))
        assertEquals(IntentionBucket.DO, classifier.classify("Finish the quarterly report"))
    }

    @Test
    fun `follow up keywords win over do`() {
        assertEquals(IntentionBucket.FOLLOW_UP, classifier.classify("Call the dentist"))
        assertEquals(IntentionBucket.FOLLOW_UP, classifier.classify("Follow up with Priya"))
        assertEquals(IntentionBucket.FOLLOW_UP, classifier.classify("Reply to the landlord"))
    }

    @Test
    fun `explore keywords classify reflective work`() {
        assertEquals(IntentionBucket.EXPLORE, classifier.classify("Read one chapter on system design"))
        assertEquals(IntentionBucket.EXPLORE, classifier.classify("Practice guitar for ten minutes"))
    }

    @Test
    fun `remember has highest priority`() {
        assertEquals(IntentionBucket.REMEMBER, classifier.classify("Remember to call mom"))
        assertEquals(IntentionBucket.REMEMBER, classifier.classify("Note this idea about reading"))
    }

    @Test
    fun `is deterministic and case insensitive`() {
        val a = classifier.classify("FOLLOW UP with Sam")
        val b = classifier.classify("follow up with Sam")
        assertEquals(a, b)
        assertEquals(IntentionBucket.FOLLOW_UP, a)
    }

    @Test
    fun `does not match keyword as substring of another word`() {
        assertEquals(IntentionBucket.DO, classifier.classify("Recallibration of the scale"))
    }
}
