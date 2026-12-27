package com.music.bitchord

import androidx.compose.ui.unit.dp
import com.music.bitchord.ui.player.BACKING_REST_SCALE
import com.music.bitchord.ui.player.GLOW_RADIUS
import com.music.bitchord.ui.player.INACTIVE_SCALE
import com.music.bitchord.ui.player.WIPE_FEATHER_EM
import com.music.bitchord.ui.player.WORD_RISE
import com.music.bitchord.ui.player.lyricFalloffAlpha
import com.music.bitchord.ui.player.lyricRowEdgeAlpha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLyricsPerfTest {
    @Test
    fun edgeAlphaIsFullInsideViewportAndForInvalidBounds() {
        val viewport = 1600f
        val topFade = 154f
        val bottomFade = 176f

        assertEquals(1f, lyricRowEdgeAlpha(82.5f, 120f, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(500f, 140f, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(0f, 120f, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(1480f, 120f, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(-50f, 120f, 0f, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(-50f, 120f, -100f, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(-50f, 0f, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(-50f, -20f, viewport, topFade, bottomFade), 0.0001f)
    }

    @Test
    fun edgeAlphaFadesContinuouslyAtTopEdgeForShortAndTallRows() {
        val viewport = 1600f
        val topFade = 154f
        val bottomFade = 176f

        val shortSize = 100f
        assertEquals(1f, lyricRowEdgeAlpha(0f, shortSize, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(0f, lyricRowEdgeAlpha(-shortSize, shortSize, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(0f, lyricRowEdgeAlpha(-200f, shortSize, viewport, topFade, bottomFade), 0.0001f)

        var previous = 1f
        for (step in 0..20) {
            val top = -shortSize * (step / 20f)
            val alpha = lyricRowEdgeAlpha(top, shortSize, viewport, topFade, bottomFade)
            assertTrue("Expected non-increasing top alpha at $step: $alpha > $previous", alpha <= previous + 0.0001f)
            previous = alpha
        }

        val tallSize = 260f
        assertEquals(1f, lyricRowEdgeAlpha(-40f, tallSize, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(topFade - tallSize, tallSize, viewport, topFade, bottomFade), 0.0001f)
        val halfway = lyricRowEdgeAlpha(topFade * 0.5f - tallSize, tallSize, viewport, topFade, bottomFade)
        assertEquals(0.5f, halfway, 0.0001f)
        assertEquals(0f, lyricRowEdgeAlpha(-tallSize, tallSize, viewport, topFade, bottomFade), 0.0001f)
    }

    @Test
    fun edgeAlphaFadesContinuouslyAtBottomEdgeForShortAndTallRows() {
        val viewport = 1600f
        val topFade = 154f
        val bottomFade = 176f

        val shortSize = 100f
        assertEquals(1f, lyricRowEdgeAlpha(viewport - shortSize, shortSize, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(0f, lyricRowEdgeAlpha(viewport, shortSize, viewport, topFade, bottomFade), 0.0001f)
        assertEquals(0f, lyricRowEdgeAlpha(viewport + 80f, shortSize, viewport, topFade, bottomFade), 0.0001f)

        var previous = 1f
        for (step in 0..20) {
            val top = (viewport - shortSize) + shortSize * (step / 20f)
            val alpha = lyricRowEdgeAlpha(top, shortSize, viewport, topFade, bottomFade)
            assertTrue("Expected non-increasing bottom alpha at $step: $alpha > $previous", alpha <= previous + 0.0001f)
            previous = alpha
        }

        val tallSize = 300f
        assertEquals(1f, lyricRowEdgeAlpha(viewport - bottomFade, tallSize, viewport, topFade, bottomFade), 0.0001f)
        val halfway = lyricRowEdgeAlpha(viewport - bottomFade * 0.5f, tallSize, viewport, topFade, bottomFade)
        assertEquals(0.5f, halfway, 0.0001f)
        assertEquals(0f, lyricRowEdgeAlpha(viewport, tallSize, viewport, topFade, bottomFade), 0.0001f)
    }

    @Test
    fun edgeAlphaCombinesBothEdgesAndStaysClamped() {
        val alpha = lyricRowEdgeAlpha(
            itemTopPx = -40f,
            itemSizePx = 140f,
            viewportHeightPx = 60f,
            topFadePx = 140f,
            bottomFadePx = 140f,
        )
        assertTrue("Expected combined alpha in (0, 1), got $alpha", alpha in 0f..1f && alpha > 0f && alpha < 1f)
        val topOnly = lyricRowEdgeAlpha(-40f, 140f, 500f, 140f, 140f)
        val bottomOnly = lyricRowEdgeAlpha(20f, 140f, 120f, 140f, 140f)
        assertEquals(topOnly * bottomOnly, alpha, 0.0001f)

        val extremeTop = lyricRowEdgeAlpha(-5000f, 100f, 1600f, 154f, 176f)
        val extremeBottom = lyricRowEdgeAlpha(5000f, 100f, 1600f, 154f, 176f)
        assertEquals(0f, extremeTop, 0.0001f)
        assertEquals(0f, extremeBottom, 0.0001f)
    }

    @Test
    fun falloffAlphaSeparatesDepthCleanlyWithoutBlur() {
        assertEquals(1f, lyricFalloffAlpha(0, centerFocus = false), 0.0001f)
        assertEquals(1f, lyricFalloffAlpha(0, centerFocus = true), 0.0001f)
        assertEquals(1f, lyricFalloffAlpha(-3, centerFocus = false), 0.0001f)
        assertEquals(1f, lyricFalloffAlpha(-3, centerFocus = true), 0.0001f)

        val phoneCurve = (0..5).map { lyricFalloffAlpha(it, centerFocus = false) }
        for (i in 1 until phoneCurve.size) {
            assertTrue("Expected phone falloff strictly decreasing at $i: $phoneCurve", phoneCurve[i] < phoneCurve[i - 1])
        }
        assertTrue("Expected phone floor readable", phoneCurve.last() >= 0.25f)
        assertEquals(phoneCurve.last(), lyricFalloffAlpha(99, centerFocus = false), 0.0001f)

        val centeredCurve = (0..4).map { lyricFalloffAlpha(it, centerFocus = true) }
        for (i in 1 until centeredCurve.size) {
            assertTrue("Expected centered falloff strictly decreasing at $i: $centeredCurve", centeredCurve[i] < centeredCurve[i - 1])
        }
        assertTrue("Expected centered floor readable", centeredCurve.last() >= 0.25f)
        assertEquals(centeredCurve.last(), lyricFalloffAlpha(99, centerFocus = true), 0.0001f)
    }

    @Test
    fun lyricsMotionConstantsMatchAmLyricsProportions() {
        assertEquals(0.98f, INACTIVE_SCALE, 0.0001f)
        assertEquals(0.90f, BACKING_REST_SCALE, 0.0001f)
        assertEquals(1.5.dp, WORD_RISE)
        assertEquals(4.dp, GLOW_RADIUS)
        assertEquals(1.0f, WIPE_FEATHER_EM, 0.0001f)
    }
}
