package com.music.bitchord

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricWord
import com.music.bitchord.ui.player.BACKING_REST_SCALE
import com.music.bitchord.ui.player.DEADLINE_FRAME_SYNC_WINDOW_MS
import com.music.bitchord.ui.player.GLOW_MAX_FULL_SIDE
import com.music.bitchord.ui.player.GLOW_MAX_MASK_SIDE
import com.music.bitchord.ui.player.GLOW_RADIUS
import com.music.bitchord.ui.player.GLOW_RASTER_SCALE
import com.music.bitchord.ui.player.LYRIC_SCALE_SETTLE_BASE_MS
import com.music.bitchord.ui.player.LYRIC_SCALE_SETTLE_STAGGER_STEP_MS
import com.music.bitchord.ui.player.LYRIC_SETTLE_STAGGER_MAX_STEPS
import com.music.bitchord.ui.player.WIPE_FEATHER_EM
import com.music.bitchord.ui.player.WORD_RISE
import com.music.bitchord.ui.player.buildLyricDeadlineSchedule
import com.music.bitchord.ui.player.collectGrowingGlyphs
import com.music.bitchord.ui.player.computeDeadlineSleepMs
import com.music.bitchord.ui.player.computeGlowRasterMetrics
import com.music.bitchord.ui.player.hasAnyWordTimings
import com.music.bitchord.ui.player.lyricFalloffAlpha
import com.music.bitchord.ui.player.lyricFalloffScale
import com.music.bitchord.ui.player.lyricPanelTextStyle
import com.music.bitchord.ui.player.lyricRowEdgeAlpha
import com.music.bitchord.ui.player.lyricRowTargetScale
import com.music.bitchord.ui.player.lyricSettleDurationMs
import kotlin.math.ceil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
        assertEquals(1.0f, lyricFalloffScale(0), 0.0001f)
        assertEquals(0.90f, BACKING_REST_SCALE, 0.0001f)
        assertEquals(1.5.dp, WORD_RISE)
        assertEquals(4.dp, GLOW_RADIUS)
        assertEquals(1.0f, WIPE_FEATHER_EM, 0.0001f)
    }

    @Test
    fun falloffScaleAndStaggeredSettleCreateDepthAndSafePressDip() {
        assertEquals(1.0f, lyricFalloffScale(-2), 0.0001f)
        val expected = listOf(1.0f, 0.97f, 0.94f, 0.91f, 0.88f, 0.88f, 0.88f)
        expected.forEachIndexed { distance, scale ->
            assertEquals("Unexpected scale at distance $distance", scale, lyricFalloffScale(distance), 0.0001f)
        }

        assertEquals(1.0f, lyricRowTargetScale(4, isSynced = true, isActive = true, browsing = false, pressed = false), 0.0001f)
        assertEquals(1.0f, lyricRowTargetScale(4, isSynced = true, isActive = false, browsing = true, pressed = false), 0.0001f)
        assertEquals(1.0f, lyricRowTargetScale(4, isSynced = false, isActive = false, browsing = false, pressed = false), 0.0001f)
        assertEquals(0.91f, lyricRowTargetScale(3, isSynced = true, isActive = false, browsing = false, pressed = false), 0.0001f)
        val pressedActive = lyricRowTargetScale(0, isSynced = true, isActive = true, browsing = false, pressed = true)
        assertEquals(0.96f, pressedActive, 0.0001f)
        val pressedFar = lyricRowTargetScale(4, isSynced = true, isActive = false, browsing = false, pressed = true)
        assertEquals(0.88f * 0.96f, pressedFar, 0.0001f)
        assertTrue("Pressed far row must dip below its rest scale", pressedFar < 0.88f)

        var previousDuration = -1
        for (d in 0..LYRIC_SETTLE_STAGGER_MAX_STEPS) {
            val duration = lyricSettleDurationMs(d, LYRIC_SCALE_SETTLE_BASE_MS, LYRIC_SCALE_SETTLE_STAGGER_STEP_MS)
            assertTrue("Expected monotonically increasing duration at $d", duration > previousDuration)
            previousDuration = duration
        }
        assertEquals(
            previousDuration,
            lyricSettleDurationMs(LYRIC_SETTLE_STAGGER_MAX_STEPS + 5, LYRIC_SCALE_SETTLE_BASE_MS, LYRIC_SCALE_SETTLE_STAGGER_STEP_MS),
        )
    }

    @Test
    fun panelTextStyleEnablesAnimatedMotionAndTrimBoth() {
        val synced = lyricPanelTextStyle(TextStyle.Default, isSynced = true, alignEnd = false)
        assertEquals(34.sp, synced.fontSize)
        assertEquals(41.sp, synced.lineHeight)
        assertEquals(FontWeight.ExtraBold, synced.fontWeight)
        assertEquals(TextAlign.Start, synced.textAlign)
        assertEquals(TextMotion.Animated, synced.textMotion)
        assertEquals(
            LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            synced.lineHeightStyle,
        )

        val unsynced = lyricPanelTextStyle(TextStyle.Default, isSynced = false, alignEnd = true)
        assertEquals(30.sp, unsynced.fontSize)
        assertEquals(38.sp, unsynced.lineHeight)
        assertEquals(FontWeight.ExtraBold, unsynced.fontWeight)
        assertEquals(TextAlign.End, unsynced.textAlign)
        assertEquals(TextMotion.Animated, unsynced.textMotion)
        assertEquals(
            LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
            unsynced.lineHeightStyle,
        )
    }

    @Test
    fun prebakedGlowMetricsUseHalfResolutionAndCollectUniqueGrowingGlyphs() {
        assertEquals(0.5f, GLOW_RASTER_SCALE, 0.0001f)

        val metrics = computeGlowRasterMetrics(40f, 96f, 16.5f)
        assertTrue("Expected padPx >= 33f, got ${metrics.padPx}", metrics.padPx >= 33f)
        assertEquals(0.5f, metrics.scale, 0.0001f)
        assertTrue(kotlin.math.abs(metrics.maskWidth - ceil(metrics.fullWidth * 0.5f).toInt()) <= 1)
        assertTrue(kotlin.math.abs(metrics.maskHeight - ceil(metrics.fullHeight * 0.5f).toInt()) <= 1)

        val clamped = computeGlowRasterMetrics(5000f, 5000f, 40f)
        assertEquals(GLOW_MAX_FULL_SIDE, clamped.fullWidth)
        assertEquals(GLOW_MAX_FULL_SIDE, clamped.fullHeight)
        assertTrue(clamped.maskWidth <= GLOW_MAX_MASK_SIDE)
        assertTrue(clamped.maskHeight <= GLOW_MAX_MASK_SIDE)

        val minimal = computeGlowRasterMetrics(0f, -10f, -5f)
        assertTrue(minimal.fullWidth >= 1 && minimal.fullHeight >= 1)
        assertTrue(minimal.maskWidth >= 1 && minimal.maskHeight >= 1)

        val heldLine = LyricLine(
            timeMs = 1_000L,
            text = "stay forever",
            words = listOf(
                LyricWord(startMs = 1_000L, endMs = 1_200L, text = "stay"),
                LyricWord(startMs = 1_200L, endMs = 3_200L, text = "forever"),
            ),
        )
        assertEquals(listOf('f', 'o', 'r', 'e', 'v'), collectGrowingGlyphs(heldLine))

        val quickLine = LyricLine(
            timeMs = 1_000L,
            text = "quick words",
            words = listOf(
                LyricWord(startMs = 1_000L, endMs = 1_150L, text = "quick"),
                LyricWord(startMs = 1_150L, endMs = 1_300L, text = "words"),
            ),
        )
        assertTrue(collectGrowingGlyphs(quickLine).isEmpty())

        val lineSynced = LyricLine(timeMs = 1_000L, text = "forever")
        assertTrue(collectGrowingGlyphs(lineSynced).isEmpty())
    }

    @Test
    fun deadlineClockActivatesOnlyWithoutWordTimingsAndSchedulesLeadAndGaps() {
        val pureLrc = listOf(
            LyricLine(timeMs = 2_000L, text = "First line", sungUntilMs = 4_000L),
            LyricLine(timeMs = 4_000L, text = ""),
            LyricLine(timeMs = 8_000L, text = "Second line", sungUntilMs = 10_000L),
        )
        assertFalse(hasAnyWordTimings(pureLrc))

        val leadWordSynced = listOf(
            LyricLine(
                timeMs = 2_000L,
                text = "Hello",
                words = listOf(LyricWord(startMs = 2_000L, endMs = 2_800L, text = "Hello")),
            ),
        )
        assertTrue(hasAnyWordTimings(leadWordSynced))

        val bgWordSynced = listOf(
            LyricLine(
                timeMs = 2_000L,
                text = "Main",
                background = LyricLine(
                    timeMs = 2_500L,
                    text = "ooh",
                    words = listOf(LyricWord(startMs = 2_500L, endMs = 3_200L, text = "ooh")),
                ),
            ),
        )
        assertTrue(hasAnyWordTimings(bgWordSynced))
        assertTrue(hasAnyWordTimings(pureLrc, subLines = leadWordSynced))

        val schedule = buildLyricDeadlineSchedule(pureLrc)
        for (i in 1 until schedule.deadlinesMs.size) {
            assertTrue("Expected strictly sorted unique deadlines", schedule.deadlinesMs[i] > schedule.deadlinesMs[i - 1])
        }
        val list = schedule.deadlinesMs.toList()
        assertTrue(list.contains(1_650L)) // 2000 - SCROLL_LEAD_MIN_MS (350)
        assertTrue(list.contains(2_000L))
        assertTrue(list.contains(3_650L)) // sungUntilMs 4000 - 350
        assertTrue(list.contains(4_000L))
        assertTrue(list.contains(7_500L)) // 8000 - SCROLL_LEAD_MAX_MS (500)
        assertTrue(list.contains(8_000L))
        assertTrue(list.contains(10_000L))
        assertTrue(schedule.isInLiveInterval(5_000L))
        assertFalse(schedule.isInLiveInterval(2_500L))

        val sleep1x = computeDeadlineSleepMs(positionMs = 0L, schedule = schedule, playbackRate = 1.0)
        val sleep2x = computeDeadlineSleepMs(positionMs = 0L, schedule = schedule, playbackRate = 2.0)
        assertEquals(1_650L - DEADLINE_FRAME_SYNC_WINDOW_MS, sleep1x)
        assertEquals(825L - DEADLINE_FRAME_SYNC_WINDOW_MS, sleep2x)

        assertEquals(0L, computeDeadlineSleepMs(positionMs = 1_620L, schedule = schedule, playbackRate = 1.0))
        assertEquals(0L, computeDeadlineSleepMs(positionMs = 5_000L, schedule = schedule, playbackRate = 1.0))
        assertEquals(0L, computeDeadlineSleepMs(positionMs = 0L, schedule = schedule, playbackRate = 1.0, isGliding = true))
        assertNull(computeDeadlineSleepMs(positionMs = 10_000L, schedule = schedule, playbackRate = 1.0))
        assertNull(computeDeadlineSleepMs(positionMs = 15_000L, schedule = schedule, playbackRate = 1.0))
    }
}

