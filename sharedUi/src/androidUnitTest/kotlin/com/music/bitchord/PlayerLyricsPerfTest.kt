package com.music.bitchord

import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import com.music.bitchord.ui.player.LYRIC_BLUR_MAX_STEPS
import com.music.bitchord.ui.player.LyricBlurCache
import com.music.bitchord.ui.player.LyricsEdgeFadeBands
import com.music.bitchord.ui.player.computeLyricsEdgeFadeBands
import com.music.bitchord.ui.player.lyricBlurDpForStep
import com.music.bitchord.ui.player.lyricBlurStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerLyricsPerfTest {
    @Test
    fun edgeFadeBandsSkipOffscreenStripsWhenEmptyOrInsideMiddle() {
        assertEquals(
            LyricsEdgeFadeBands(top = false, bottom = false),
            computeLyricsEdgeFadeBands(
                firstItemTopPx = null,
                lastItemBottomPx = null,
                topFadePx = 84f,
                bottomFadeTopPx = 1916f,
                marginPx = 60f,
            ),
        )
        assertEquals(
            LyricsEdgeFadeBands(top = false, bottom = false),
            computeLyricsEdgeFadeBands(
                firstItemTopPx = 200f,
                lastItemBottomPx = 1600f,
                topFadePx = 84f,
                bottomFadeTopPx = 1916f,
                marginPx = 60f,
            ),
        )
    }

    @Test
    fun edgeFadeBandsActivateOnlyIntersectingEdgesWithMargin() {
        val topFadePx = 84f
        val bottomFadeTopPx = 1916f
        val marginPx = 60f

        assertEquals(
            LyricsEdgeFadeBands(top = true, bottom = false),
            computeLyricsEdgeFadeBands(143.9f, 1856f, topFadePx, bottomFadeTopPx, marginPx),
        )
        assertEquals(
            LyricsEdgeFadeBands(top = false, bottom = false),
            computeLyricsEdgeFadeBands(144f, 1856f, topFadePx, bottomFadeTopPx, marginPx),
        )
        assertEquals(
            LyricsEdgeFadeBands(top = false, bottom = true),
            computeLyricsEdgeFadeBands(144f, 1856.1f, topFadePx, bottomFadeTopPx, marginPx),
        )
        assertEquals(
            LyricsEdgeFadeBands(top = true, bottom = true),
            computeLyricsEdgeFadeBands(10f, 1990f, topFadePx, bottomFadeTopPx, marginPx),
        )
    }

    @Test
    fun blurQuantizationHandlesEdgeValuesAndFalloffSteps() {
        assertEquals(24, LYRIC_BLUR_MAX_STEPS)
        assertEquals(0, lyricBlurStep(0f))
        assertEquals(0, lyricBlurStep(0.05f))
        assertEquals(0, lyricBlurStep(-1.5f))
        assertEquals(0, lyricBlurStep(Float.NaN))
        assertEquals(0, lyricBlurStep(Float.POSITIVE_INFINITY))
        assertEquals(0f, lyricBlurDpForStep(0), 0.0001f)

        assertEquals(10, lyricBlurStep(1.0f))
        assertEquals(17, lyricBlurStep(1.7f))
        assertEquals(24, lyricBlurStep(2.4f))
        assertEquals(1.0f, lyricBlurDpForStep(10), 0.0001f)
        assertEquals(1.7f, lyricBlurDpForStep(17), 0.0001f)
        assertEquals(2.4f, lyricBlurDpForStep(24), 0.0001f)

        assertEquals(LYRIC_BLUR_MAX_STEPS, lyricBlurStep(5.0f))
        assertEquals(2.4f, lyricBlurDpForStep(99), 0.0001f)
    }

    @Test
    fun blurQuantizationProgressesSmoothlyAcrossZeroToOneDp() {
        val steps = (1..10).map { lyricBlurStep(it * 0.1f) }
        assertEquals((1..10).toList(), steps)

        var previous = -1
        for (i in 0..240) {
            val step = lyricBlurStep(i * 0.01f)
            assertTrue("Expected monotonic step at $i: $step < $previous", step >= previous)
            previous = step
        }
    }

    @Test
    fun blurCacheSkipsUnsupportedOrZeroAndReusesBucketedEffects() {
        var calls = 0
        val createdRadii = mutableListOf<Float>()
        val density = 2.75f
        val factory: (Float) -> RenderEffect = { radiusPx ->
            calls++
            createdRadii += radiusPx
            BlurEffect(radiusPx, radiusPx, TileMode.Decal)
        }

        val disabled = LyricBlurCache(density = density, blurSupported = false, factory = factory)
        assertNull(disabled.effectFor(1.7f))

        val zeroDensity = LyricBlurCache(density = 0f, blurSupported = true, factory = factory)
        assertNull(zeroDensity.effectFor(1.7f))

        val cache = LyricBlurCache(density = density, blurSupported = true, factory = factory)
        assertNull(cache.effectFor(0f))
        assertNull(cache.effectFor(0.05f))
        assertEquals(0, calls)

        val first = cache.effectFor(0.96f)
        val second = cache.effectFor(1.04f)
        assertSame(first, second)
        assertEquals(1, calls)
        assertEquals(1.0f * density, createdRadii.single(), 0.0001f)
    }

    @Test
    fun blurCacheCapsAllocationsAcrossDenseSweep() {
        var calls = 0
        val createdRadii = mutableListOf<Float>()
        val density = 3.0f
        val cache = LyricBlurCache(
            density = density,
            blurSupported = true,
            factory = { radiusPx ->
                calls++
                createdRadii += radiusPx
                BlurEffect(radiusPx, radiusPx, TileMode.Decal)
            },
        )

        for (i in 0..999) {
            cache.effectFor(i * 0.003f)
        }

        assertEquals(LYRIC_BLUR_MAX_STEPS, calls)
        val expectedRadii = (1..LYRIC_BLUR_MAX_STEPS).map { it * 0.1f * density }
        assertEquals(expectedRadii.size, createdRadii.size)
        expectedRadii.zip(createdRadii).forEach { (expected, actual) ->
            assertEquals(expected, actual, 0.0001f)
        }
    }
}
