package com.omnilauncher.app.core.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MathEvaluatorTest {

    @Test
    fun evaluatesBasicArithmeticAndPrecedence() {
        assertEquals("14", MathEvaluator.evaluate("2 + 3 * 4"))
        assertEquals("20", MathEvaluator.evaluate("(2 + 3) * 4"))
        assertEquals("2.5", MathEvaluator.evaluate("10 / 4"))
    }

    @Test
    fun handlesDivisionByZeroSafely() {
        assertNull(MathEvaluator.evaluate("10 / 0"))
    }

    @Test
    fun handlesInvalidExpressionsSafely() {
        assertNull(MathEvaluator.evaluate(""))
        assertNull(MathEvaluator.evaluate("hello world"))
        assertNull(MathEvaluator.evaluate("2 + * 3"))
    }

    @Test
    fun evaluatesPercentageExpressions() {
        assertEquals("25", MathEvaluator.evaluate("10% of 250"))
    }
}
