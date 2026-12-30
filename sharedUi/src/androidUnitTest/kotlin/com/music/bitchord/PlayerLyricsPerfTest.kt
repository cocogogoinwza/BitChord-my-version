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
import com.music.bitchord.ui.player.INACTIVE_SCALE
import com.music.bitchord.ui.player.LYRICS_TOP_EDGE_CLEAR
import com.music.bitchord.ui.player.LYRICS_TOP_EDGE_FADE
import com.music.bitchord.ui.player.LYRICS_TOP_MASK_HEIGHT
import com.music.bitchord.ui.player.LyricBlurCache
import com.music.bitchord.ui.player.LyricRowLook
import com.music.bitchord.ui.player.LyricRowLookState
import com.music.bitchord.ui.player.PAST_LINE_BLUR
import com.music.bitchord.ui.player.PAST_LINE_BLUR_MAX_STEPS
import com.music.bitchord.ui.player.PAST_LINE_BLUR_STEP_DP
import com.music.bitchord.ui.player.SHIMMER_INITIAL_DELAY_MS
import com.music.bitchord.ui.player.SHIMMER_REST_MS
import com.music.bitchord.ui.player.SHIMMER_SWEEP_MS
import com.music.bitchord.ui.player.TOP_FADE_MIN_ALPHA
import com.music.bitchord.ui.player.WIPE_FEATHER_EM
import com.music.bitchord.ui.player.WORD_RISE
import com.music.bitchord.ui.player.buildLyricDeadlineSchedule
import com.music.bitchord.ui.player.collectGrowingGlyphs
import com.music.bitchord.ui.player.computeDeadlineSleepMs
import com.music.bitchord.ui.player.computeGlowRasterMetrics
import com.music.bitchord.ui.player.computeRowStaggerY
import com.music.bitchord.ui.player.hasAnyWordTimings
import com.music.bitchord.ui.player.isRowVisibleInTopFadeMask
import com.music.bitchord.ui.player.lyricBlurDpForStep
import com.music.bitchord.ui.player.lyricBlurStep
import com.music.bitchord.ui.player.lyricFalloffAlpha
import com.music.bitchord.ui.player.lyricPanelTextStyle
import com.music.bitchord.ui.player.lyricPastLineTargetBlurDp
import com.music.bitchord.ui.player.lyricRowEdgeAlpha
import com.music.bitchord.ui.player.lyricRowTargetScale
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import com.music.bitchord.ui.player.HEADER_OVERLAP_BLUR
import com.music.bitchord.ui.player.LYRICS_HEADER_MASK_SPAN
import com.music.bitchord.ui.player.LYRICS_HEADER_MASK_TOP_INSET
import com.music.bitchord.ui.player.LYRIC_BLUR_MAX_STEPS
import com.music.bitchord.ui.player.lyricHeaderZoneBlurDp
import com.music.bitchord.ui.player.lyricRowOffsetFromAnchor
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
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
        assertEquals(1.0f, INACTIVE_SCALE, 0.0001f)
        assertEquals(0.90f, BACKING_REST_SCALE, 0.0001f)
        assertEquals(1.5.dp, WORD_RISE)
        assertEquals(4.dp, GLOW_RADIUS)
        assertEquals(1.0f, WIPE_FEATHER_EM, 0.0001f)
    }

    @Test
    fun rowScaleStaysUniformAcrossActiveAndInactiveAndDipsOnPress() {
        assertEquals(1.0f, lyricRowTargetScale(isActive = true, pressed = false), 0.0001f)
        assertEquals(INACTIVE_SCALE, lyricRowTargetScale(isActive = false, pressed = false), 0.0001f)
        assertEquals(0.96f, lyricRowTargetScale(isActive = true, pressed = true), 0.0001f)
        assertEquals(0.96f, lyricRowTargetScale(isActive = false, pressed = true), 0.0001f)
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

    @Test
    fun topClearEdgeAlphaFadesPastLinesBeforeMiniHeaderAndKeepsActiveCrisp() {
        assertEquals(72.dp, LYRICS_TOP_EDGE_FADE)
        assertEquals(24.dp, LYRICS_TOP_EDGE_CLEAR)
        assertEquals(36.dp, LYRICS_TOP_MASK_HEIGHT)

        val viewport = 1600f
        val topFade = LYRICS_TOP_EDGE_FADE.value
        val topClear = LYRICS_TOP_EDGE_CLEAR.value
        val bottomFade = 64f

        // Resting active row at 30dp (40dp focusTop - 10dp GLOW_ROOM) stays strictly opaque.
        assertEquals(1f, lyricRowEdgeAlpha(30f, 61f, viewport, topFade, bottomFade, topClear), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(30f, 180f, viewport, topFade, bottomFade, topClear), 0.0001f)
        assertEquals(1f, lyricRowEdgeAlpha(topClear, 100f, viewport, topFade, bottomFade, topClear), 0.0001f)

        // Scrolling upward monotonically reduces alpha and hits 0 at itemBottomPx <= topClear.
        var previous = 1f
        for (step in 0..20) {
            val top = topClear - (100f * (step / 20f))
            val alpha = lyricRowEdgeAlpha(top, 100f, viewport, topFade, bottomFade, topClear)
            assertTrue("Expected non-increasing top alpha at $step: $alpha > $previous", alpha <= previous + 0.0001f)
            previous = alpha
        }
        assertEquals(0f, lyricRowEdgeAlpha(topClear - 61f, 61f, viewport, topFade, bottomFade, topClear), 0.0001f)
        assertEquals(0f, lyricRowEdgeAlpha(-40f, 61f, viewport, topFade, bottomFade, topClear), 0.0001f)

        // A parked past row whose bottom sits just above the resting active line (30dp) dissolves almost completely.
        val parkedShortBottom = lyricRowEdgeAlpha(-31f, 61f, viewport, topFade, bottomFade, topClear)
        assertTrue("Expected parked short past row below TOP_FADE_MIN_ALPHA, got $parkedShortBottom", parkedShortBottom < TOP_FADE_MIN_ALPHA)
        val parkedTallBottom = lyricRowEdgeAlpha(-72f, 102f, viewport, topFade, bottomFade, topClear)
        assertTrue("Expected parked tall past row below TOP_FADE_MIN_ALPHA, got $parkedTallBottom", parkedTallBottom < TOP_FADE_MIN_ALPHA)
    }

    @Test
    fun topFadeMaskOnlyActivatesWhenVisibleRowEntersTopStrip() {
        val viewport = 1600f
        val topMask = LYRICS_TOP_MASK_HEIGHT.value
        val topFade = LYRICS_TOP_EDGE_FADE.value
        val topClear = LYRICS_TOP_EDGE_CLEAR.value
        val bottomFade = 64f
        val glowRoom = 10f

        // Resting active row at 30dp (outside triggerY = 26dp) does not engage saveLayer.
        assertFalse(
            isRowVisibleInTopFadeMask(30f, 61f, viewport, topMask, topFade, bottomFade, topClear, glowRoom),
        )
        // Already-dissolved parked past row does not engage saveLayer.
        assertFalse(
            isRowVisibleInTopFadeMask(-31f, 61f, viewport, topMask, topFade, bottomFade, topClear, glowRoom),
        )
        // Row completely scrolled above viewport does not engage saveLayer.
        assertFalse(
            isRowVisibleInTopFadeMask(-120f, 80f, viewport, topMask, topFade, bottomFade, topClear, glowRoom),
        )
        // Outgoing or dragged row with visible alpha inside the top strip DOES engage the top mask.
        assertTrue(
            isRowVisibleInTopFadeMask(10f, 61f, viewport, topMask, topFade, bottomFade, topClear, glowRoom),
        )
        assertTrue(
            isRowVisibleInTopFadeMask(-10f, 80f, viewport, topMask, topFade, bottomFade, topClear, glowRoom),
        )
    }

    @Test
    fun pastLineBlurTargetsOnlyPastRowsAndCachesQuantizedEffects() {
        assertTrue("PAST_LINE_BLUR should stay in 1.5..2.5dp", PAST_LINE_BLUR.value in 1.5f..2.5f)
        assertEquals(2.0f, PAST_LINE_BLUR.value, 0.0001f)
        assertEquals(10, PAST_LINE_BLUR_MAX_STEPS)
        assertEquals(0.2f, PAST_LINE_BLUR_STEP_DP, 0.0001f)

        // Only synced, past, inactive, non-browsing rows with blur enabled receive blur.
        assertEquals(
            PAST_LINE_BLUR.value,
            lyricPastLineTargetBlurDp(isSynced = true, isPast = true, isActive = false, browsing = false, blurEnabled = true),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricPastLineTargetBlurDp(isSynced = true, isPast = true, isActive = true, browsing = false, blurEnabled = true),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricPastLineTargetBlurDp(isSynced = true, isPast = false, isActive = false, browsing = false, blurEnabled = true),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricPastLineTargetBlurDp(isSynced = true, isPast = true, isActive = false, browsing = true, blurEnabled = true),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricPastLineTargetBlurDp(isSynced = false, isPast = true, isActive = false, browsing = false, blurEnabled = true),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricPastLineTargetBlurDp(isSynced = true, isPast = true, isActive = false, browsing = false, blurEnabled = false),
            0.0001f,
        )

        // Quantization and clamping.
        assertEquals(0, lyricBlurStep(0f))
        assertEquals(0, lyricBlurStep(Float.NaN))
        assertEquals(0, lyricBlurStep(0.05f))
        assertEquals(1, lyricBlurStep(0.2f))
        assertEquals(5, lyricBlurStep(1.0f))
        assertEquals(10, lyricBlurStep(2.0f))
        assertEquals(LYRIC_BLUR_MAX_STEPS, lyricBlurStep(HEADER_OVERLAP_BLUR.value))
        assertEquals(LYRIC_BLUR_MAX_STEPS, lyricBlurStep(10.0f))
        assertEquals(1.0f, lyricBlurDpForStep(5), 0.0001f)

        // Cache reuses identical quantized steps and respects blurSupported=false.
        var allocations = 0
        val cache = LyricBlurCache(density = 2.75f, blurSupported = true) { radiusPx ->
            allocations++
            BlurEffect(radiusPx, radiusPx, TileMode.Decal)
        }
        assertNull(cache.effectFor(0f))
        assertNull(cache.effectFor(0.05f))
        assertEquals(0, allocations)

        val e1 = cache.effectFor(0.96f)
        val e2 = cache.effectFor(1.04f)
        assertTrue(e1 != null && e1 === e2)
        assertEquals(1, allocations)

        val e3 = cache.effectFor(2.0f)
        assertTrue(e3 != null && e3 !== e1)
        assertEquals(2, allocations)

        var unsupportedAllocations = 0
        val unsupported = LyricBlurCache(density = 2.75f, blurSupported = false) { radiusPx ->
            unsupportedAllocations++
            BlurEffect(radiusPx, radiusPx, TileMode.Decal)
        }
        assertNull(unsupported.effectFor(2.0f))
        assertEquals(0, unsupportedAllocations)
    }

    @Test
    fun shimmerGlintUsesRestingCadence() {
        assertEquals(1_600, SHIMMER_SWEEP_MS)
        assertEquals(3_400L, SHIMMER_REST_MS)
        assertEquals(1_200L, SHIMMER_INITIAL_DELAY_MS)
    }

    @Test
    fun rowStaggerIsZeroAtRestAndBoundedDuringScroll() {
        val maxPx = 128f
        val spanMs = 772f
        assertEquals(0f, computeRowStaggerY(5, 5, 100f, spanMs, 100f, maxPx), 0.0001f)
        assertEquals(0f, computeRowStaggerY(4, 5, 100f, spanMs, 100f, maxPx), 0.0001f)
        assertEquals(0f, computeRowStaggerY(7, 5, 100f, spanMs, spanMs, maxPx), 0.0001f)
        assertEquals(0f, computeRowStaggerY(7, 5, 0f, spanMs, 100f, maxPx), 0.0001f)
        assertEquals(0f, computeRowStaggerY(7, 5, 100f, spanMs, 100f, 0f), 0.0001f)

        val midPositive = computeRowStaggerY(7, 5, 500f, spanMs, 100f, maxPx)
        val cappedPositive = computeRowStaggerY(7, 5, maxPx, spanMs, 100f, maxPx)
        assertTrue("Expected positive stagger mid-scroll, got $midPositive", midPositive > 0f && midPositive < maxPx)
        assertEquals(cappedPositive, midPositive, 0.0001f)

        val midNegative = computeRowStaggerY(3, 5, -500f, spanMs, 100f, maxPx)
        assertEquals(-midPositive, midNegative, 0.0001f)
    }

    @Test
    fun lyricRowLookStateSnapsCleanlyAndReusesClock() {
        val initial = LyricRowLook(alpha = 0.30f, scale = 1.0f, blurDp = 0f)
        val state = LyricRowLookState(initial)
        assertEquals(0.30f, state.alpha, 0.0001f)
        assertEquals(1.0f, state.scale, 0.0001f)
        assertEquals(0f, state.blurDp, 0.0001f)

        val target = LyricRowLook(alpha = 1.0f, scale = 0.96f, blurDp = 2.0f)
        state.snapTo(target)
        assertEquals(1.0f, state.alpha, 0.0001f)
        assertEquals(0.96f, state.scale, 0.0001f)
        assertEquals(2.0f, state.blurDp, 0.0001f)
    }

    @Test
    fun headerOverlapMaskFadesAcross78dpAndSkipsRestingActiveRow() {
        assertEquals(18.dp, LYRICS_HEADER_MASK_TOP_INSET)
        assertEquals(78.dp, LYRICS_HEADER_MASK_SPAN)
        assertEquals(46.dp, LYRICS_HEADER_FOCUS_TOP)

        val viewport = 1600f
        val topMaskStart = LYRICS_HEADER_MASK_TOP_INSET.value
        val topMaskEnd = topMaskStart + LYRICS_HEADER_MASK_SPAN.value
        val topFade = LYRICS_TOP_EDGE_FADE.value
        val topClear = topMaskStart
        val bottomFade = 64f
        val glowRoom = 10f

        // Resting active row at 96dp (46dp focusTop + 60dp headerOverlap - 10dp GLOW_ROOM) skips mask.
        assertFalse(
            isRowVisibleInTopFadeMask(96f, 61f, viewport, topMaskEnd, topFade, bottomFade, topClear, glowRoom, topMaskStart),
        )
        // Rows passing behind the mini-header band engage the 78dp DstIn mask.
        assertTrue(
            isRowVisibleInTopFadeMask(35f, 61f, viewport, topMaskEnd, topFade, bottomFade, topClear, glowRoom, topMaskStart),
        )
        assertTrue(
            isRowVisibleInTopFadeMask(20f, 61f, viewport, topMaskEnd, topFade, bottomFade, topClear, glowRoom, topMaskStart),
        )
        // Row completely above the 18dp top inset skips saveLayer.
        assertFalse(
            isRowVisibleInTopFadeMask(-50f, 61f, viewport, topMaskEnd, topFade, bottomFade, topClear, glowRoom, topMaskStart),
        )
    }

    @Test
    fun headerZoneBlurRampsSmoothlyAndRespectsToggleAndPicking() {
        val start = LYRICS_HEADER_MASK_TOP_INSET.value
        val end = start + LYRICS_HEADER_MASK_SPAN.value
        val rowHeight = 61f

        assertEquals(
            0f,
            lyricHeaderZoneBlurDp(100f, rowHeight, end, start, blurEnabled = true, picking = false),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricHeaderZoneBlurDp(20f, rowHeight, end, start, blurEnabled = false, picking = false),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricHeaderZoneBlurDp(20f, rowHeight, end, start, blurEnabled = true, picking = true),
            0.0001f,
        )
        assertEquals(
            0f,
            lyricHeaderZoneBlurDp(20f, rowHeight, start, start, blurEnabled = true, picking = false),
            0.0001f,
        )

        var previous = 0f
        for (y in 96 downTo 18 step 4) {
            val blur = lyricHeaderZoneBlurDp(y.toFloat(), rowHeight, end, start, blurEnabled = true, picking = false)
            assertTrue("Expected non-decreasing header blur at y=$y: $blur < $previous", blur + 0.0001f >= previous)
            previous = blur
        }
        assertEquals(
            HEADER_OVERLAP_BLUR.value,
            lyricHeaderZoneBlurDp(-40f, rowHeight, end, start, blurEnabled = true, picking = false),
            0.0001f,
        )
    }

    @Test
    fun inactiveLineBlurGraduatesWithDistanceAndClearsWhenActiveOrBrowsing() {
        assertEquals(0f, lyricInactiveLineTargetBlurDp(0, isSynced = true, isActive = false, browsing = false, blurEnabled = true), 0.0001f)
        assertEquals(0f, lyricInactiveLineTargetBlurDp(2, isSynced = true, isActive = true, browsing = false, blurEnabled = true), 0.0001f)
        assertEquals(0f, lyricInactiveLineTargetBlurDp(2, isSynced = true, isActive = false, browsing = true, blurEnabled = true), 0.0001f)
        assertEquals(0f, lyricInactiveLineTargetBlurDp(2, isSynced = true, isActive = false, browsing = false, blurEnabled = false), 0.0001f)
        val u1 = lyricInactiveLineTargetBlurDp(1, isSynced = true, isActive = false, browsing = false, blurEnabled = true)
        val u3 = lyricInactiveLineTargetBlurDp(3, isSynced = true, isActive = false, browsing = false, blurEnabled = true)
        val u6 = lyricInactiveLineTargetBlurDp(6, isSynced = true, isActive = false, browsing = false, blurEnabled = true)
        assertTrue("Expected upcoming blur to graduate: $u1 < $u3 < $u6", u1 > 0f && u1 < u3 && u3 < u6)
        val p1 = lyricInactiveLineTargetBlurDp(-1, isSynced = true, isActive = false, browsing = false, blurEnabled = true)
        val p4 = lyricInactiveLineTargetBlurDp(-4, isSynced = true, isActive = false, browsing = false, blurEnabled = true)
        assertTrue("Expected past blur to graduate: $p1 < $p4", p1 > 0f && p1 < p4)
    }

    @Test
    fun introOffsetPreservesDepthFalloffBeforeFirstLine() {
        val introOffsets = (0..4).map { lyricRowOffsetFromAnchor(it, scrollLine = -1) }
        assertEquals(listOf(1, 2, 3, 4, 5), introOffsets)
        assertTrue(introOffsets.all { it >= 0 })

        val introAlphas = introOffsets.map { lyricFalloffAlpha(it, centerFocus = false) }
        for (i in 1 until introAlphas.size) {
            assertTrue("Expected strictly decreasing intro alpha at $i: $introAlphas", introAlphas[i] < introAlphas[i - 1])
        }

        assertEquals(-3, lyricRowOffsetFromAnchor(0, scrollLine = 3))
        assertEquals(0, lyricRowOffsetFromAnchor(3, scrollLine = 3))
        assertEquals(2, lyricRowOffsetFromAnchor(5, scrollLine = 3))
    }

    @Test
    fun lyricRowLookStateInterruptAndRetargetDoesNotFlashBackOrFreeze() = runBlocking {
        val state = LyricRowLookState(LyricRowLook(alpha = 0.30f, scale = 1.0f, blurDp = 0f))
        val targetA = LyricRowLook(alpha = 1.0f, scale = 1.0f, blurDp = 0f)
        val targetB = LyricRowLook(alpha = 0.54f, scale = 1.0f, blurDp = 0f)

        // Start animating 0.30 -> 1.0 over 400ms, cancel after 3 advancing frames (~150ms).
        val firstClock = object : MonotonicFrameClock {
            private var nowNs = 0L
            private var frames = 0
            var job: Job? = null
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                frames++
                nowNs += 50_000_000L
                if (frames == 5) {
                    job?.cancel()
                    throw CancellationException("interrupt")
                }
                return onFrame(nowNs)
            }
        }
        val firstJob = launch(firstClock) {
            state.animateTo(targetA, alphaMs = 400, scaleMs = 120)
        }
        firstClock.job = firstJob
        firstJob.join()
        val midAlpha = state.alpha
        assertTrue(
            "Expected mid-flight alpha strictly between 0.30 and 1.0, got $midAlpha",
            midAlpha > 0.30f && midAlpha < 1.0f,
        )

        // Retarget to a new value: must start from midAlpha, never flashing back to 0.30.
        val samples = mutableListOf<Float>()
        val retargetClock = object : MonotonicFrameClock {
            private var nowNs = 0L
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                nowNs += 50_000_000L
                val res = onFrame(nowNs)
                samples.add(state.alpha)
                return res
            }
        }
        withContext(retargetClock) {
            state.animateTo(targetB, alphaMs = 200, scaleMs = 120)
        }
        assertEquals(targetB.alpha, state.alpha, 0.0001f)
        val low = minOf(midAlpha, targetB.alpha) - 0.001f
        assertTrue(
            "Expected retarget to stay >= $low (no flashback to 0.30), samples=$samples",
            samples.all { it >= low },
        )

        // Cancel mid-flight and re-issue the SAME target: must finish instead of returning early.
        val cancelSameClock = object : MonotonicFrameClock {
            private var nowNs = 0L
            private var frames = 0
            var job: Job? = null
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                frames++
                nowNs += 50_000_000L
                if (frames == 4) {
                    job?.cancel()
                    throw CancellationException("cancel same target")
                }
                return onFrame(nowNs)
            }
        }
        val cancelledSame = launch(cancelSameClock) {
            state.animateTo(targetA, alphaMs = 400, scaleMs = 120)
        }
        cancelSameClock.job = cancelledSame
        cancelledSame.join()
        assertTrue(
            "Expected incomplete alpha after cancellation, got ${state.alpha}",
            state.alpha < targetA.alpha - 0.01f,
        )

        val finishClock = object : MonotonicFrameClock {
            private var nowNs = 0L
            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                nowNs += 50_000_000L
                return onFrame(nowNs)
            }
        }
        withContext(finishClock) {
            state.animateTo(targetA, alphaMs = 200, scaleMs = 120)
        }
        assertEquals(targetA.alpha, state.alpha, 0.0001f)
    }
}

