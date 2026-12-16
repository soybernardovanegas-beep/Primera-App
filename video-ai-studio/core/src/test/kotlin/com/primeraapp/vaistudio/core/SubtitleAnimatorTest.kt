package com.primeraapp.vaistudio.core

import org.junit.Assert.*
import org.junit.Test

class SubtitleAnimatorTest {
    private val text = "uno dos tres cuatro"
    @Test fun noneIsAlwaysSteadyAndOutsideIsInvisible() {
        assertTrue(SubtitleAnimator.frame(SubtitleAnim.NONE, text, 500, 0, 2000).steady)
        SubtitleAnim.values().forEach { assertEquals(0f, SubtitleAnimator.frame(it, text, 3000, 0, 2000).alpha) }
    }
    @Test fun everyAnimationStartsHiddenOrSmallAndEndsSteadyInTheMiddle() {
        SubtitleAnim.values().filter { it != SubtitleAnim.NONE }.forEach { a ->
            val first = SubtitleAnimator.frame(a, text, 0, 0, 3000)
            assertFalse("$a no debe empezar estable", first.steady)
            val mid = SubtitleAnimator.frame(a, text, 2700, 0, 3000)
            assertEquals("$a a mitad ya está quieto", 1f, mid.alpha); assertEquals(1f, mid.scale); assertEquals(0f, mid.dy)
            assertEquals(Int.MAX_VALUE, mid.visibleWords)
            val last = SubtitleAnimator.frame(a, text, 2990, 0, 3000)
            assertFalse("$a debe salir suavemente", last.steady)
        }
    }
    @Test fun wordsRevealOneByOneInOrder() {
        val counts = (0..2550 step 150).map { SubtitleAnimator.frame(SubtitleAnim.WORDS, text, it.toLong(), 0, 3000).visibleWords }
        assertEquals(1, counts.first()); assertEquals(counts.sorted(), counts); assertTrue(counts.max() >= 3)
    }
    @Test fun popOvershootsAndRiseComesFromBelow() {
        assertTrue((0..280 step 20).any { SubtitleAnimator.frame(SubtitleAnim.POP, text, it.toLong(), 0, 3000).scale > 1.0f })
        assertTrue(SubtitleAnimator.frame(SubtitleAnim.RISE, text, 10, 0, 3000).dy > 0f)
        assertTrue(SubtitleAnimator.frame(SubtitleAnim.BOUNCE, text, 10, 0, 3000).dy < 0f)
        assertTrue(SubtitleAnimator.frame(SubtitleAnim.ZOOM, text, 10, 0, 3000).scale > 1.05f)
    }
    @Test fun shortCuesStillFinishAnimating() {
        val f = SubtitleAnimator.frame(SubtitleAnim.POP, text, 150, 0, 300)
        assertTrue(f.alpha in 0f..1f && f.scale > 0f)
    }
}
