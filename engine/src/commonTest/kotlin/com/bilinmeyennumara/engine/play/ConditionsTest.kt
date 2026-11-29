package com.bilinmeyennumara.engine.play

import com.bilinmeyennumara.engine.model.Condition
import com.bilinmeyennumara.engine.model.Effect
import com.bilinmeyennumara.engine.model.Operator
import com.bilinmeyennumara.engine.model.Subject
import com.bilinmeyennumara.engine.save.EndingRecord
import com.bilinmeyennumara.engine.save.StoryProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ConditionsTest {
    private val progress = StoryProgress(flags = setOf("inandi"), trust = 6, battery = 12)

    private fun compare(subject: Subject, op: Operator, value: Int) = Condition.Compare(subject, op, value)

    @Test
    fun flags() {
        assertTrue(Condition.Flag("inandi").isTrue(progress, 1))
        assertFalse(Condition.Flag("inandi", negated = true).isTrue(progress, 1))
        assertFalse(Condition.Flag("polis").isTrue(progress, 1))
        assertTrue(Condition.Flag("polis", negated = true).isTrue(progress, 1))
    }

    @Test
    fun everyOperatorOnTrustAndBattery() {
        val trust =
            mapOf(Operator.LT to 7, Operator.LE to 6, Operator.GT to 5, Operator.GE to 6, Operator.EQ to 6, Operator.NE to 5)
        trust.forEach { (op, value) -> assertTrue(compare(Subject.TRUST, op, value).isTrue(progress, 1), "guven $op $value") }
        assertFalse(compare(Subject.TRUST, Operator.LT, 6).isTrue(progress, 1))
        assertFalse(compare(Subject.TRUST, Operator.GT, 6).isTrue(progress, 1))
        assertFalse(compare(Subject.TRUST, Operator.NE, 6).isTrue(progress, 1))
        assertTrue(compare(Subject.BATTERY, Operator.LT, 20).isTrue(progress, 1))
        assertFalse(compare(Subject.BATTERY, Operator.EQ, 13).isTrue(progress, 1))
    }

    @Test
    fun batteryWithoutTheFeatureCountsAsZero() {
        assertTrue(compare(Subject.BATTERY, Operator.EQ, 0).isTrue(StoryProgress(), 1))
    }

    @Test
    fun previousEndingLooksAtTheLastSeason() {
        val withEnding = StoryProgress(endings = listOf(EndingRecord(1, "c", 0), EndingRecord(2, "a", 0)))
        assertTrue(Condition.PreviousEnding("c").isTrue(withEnding, season = 2))
        assertFalse(Condition.PreviousEnding("a").isTrue(withEnding, season = 2))
        assertTrue(Condition.PreviousEnding("a").isTrue(withEnding, season = 3))
        assertFalse(Condition.PreviousEnding("c").isTrue(StoryProgress(), season = 2))
    }

    @Test
    fun andOr() {
        val yes = Condition.Flag("inandi")
        val no = Condition.Flag("polis")
        assertTrue(Condition.And(listOf(yes, yes)).isTrue(progress, 1))
        assertFalse(Condition.And(listOf(yes, no)).isTrue(progress, 1))
        assertTrue(Condition.Or(listOf(no, yes)).isTrue(progress, 1))
        assertFalse(Condition.Or(listOf(no, no)).isTrue(progress, 1))
    }

    @Test
    fun effectsApplyInOrderAndTrustStaysInRange() {
        val after =
            StoryProgress(trust = 9).applying(
                listOf(Effect.TrustDelta(5), Effect.SetFlag("a", true), Effect.SetFlag("b", true), Effect.SetFlag("a", false)),
            )
        assertEquals(10, after.trust)
        assertEquals(setOf("b"), after.flags)
        assertEquals(0, StoryProgress(trust = 1).withTrustDelta(-4).trust)
    }
}
