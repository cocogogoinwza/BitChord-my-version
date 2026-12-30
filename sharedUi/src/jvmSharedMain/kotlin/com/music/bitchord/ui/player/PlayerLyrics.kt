package com.music.bitchord.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy as LayerCompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import org.jetbrains.compose.resources.Font
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.playback.PlaybackPosition
import com.music.bitchord.sharedui.resources.*
import com.music.bitchord.data.LocaleTags
import com.music.bitchord.data.lyrics.CharGrowth
import com.music.bitchord.data.lyrics.isGeniusSectionHeader
import com.music.bitchord.data.lyrics.GrowingWord
import com.music.bitchord.data.lyrics.LyricAlignment
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.data.lyrics.translationLanguageName
import com.music.bitchord.ui.graphics.FADE_CURVE_STOPS
import com.music.bitchord.ui.graphics.smootherStep
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.Haptics
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.rememberIsForeground
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch


/** Returns true if any character in [text] belongs to a BMP RTL script. */
private fun isRtl(text: String): Boolean {
    var rtlCount = 0
    var ltrCount = 0
    for (ch in text) {
        val code = ch.code
        // Hebrew presentation forms
        if (code in 0xFB1D..0xFB4F) return true
        val dir = Character.getDirectionality(ch)
        when (dir) {
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> rtlCount++
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> ltrCount++
        }
    }
    return rtlCount > ltrCount
}

/** Returns the text direction for [text]: LTR by default, RTL when detected. */
private fun textDirectionFor(text: String): androidx.compose.ui.text.style.TextDirection {
    return if (isRtl(text)) androidx.compose.ui.text.style.TextDirection.Rtl
    else androidx.compose.ui.text.style.TextDirection.Ltr
}

/** Whether [text] carries Arabic-script letters (Persian, Arabic, Urdu…). */
private fun usesArabicScript(text: String): Boolean = text.any { ch ->
    val code = ch.code
    code in 0x0600..0x06FF || code in 0x0750..0x077F ||
        code in 0x08A0..0x08FF || code in 0xFB50..0xFDFF ||
        code in 0xFE70..0xFEFF
}

/** Whether this text should align to the right end of its box. */
private fun alignsRight(text: String, alignEnd: Boolean, laneLocked: Boolean): Boolean =
    if (laneLocked) alignEnd else isRtl(text)

/** Compute per-voice text style with absolute physical alignment based on the voice's own text direction. */
private fun voiceStyle(
    base: TextStyle,
    text: String,
    alignEnd: Boolean,
    laneLocked: Boolean,
): TextStyle = base.copy(
    textAlign = if (alignsRight(text, alignEnd, laneLocked)) TextAlign.Right else TextAlign.Left,
    textDirection = if (isRtl(text)) androidx.compose.ui.text.style.TextDirection.Rtl else androidx.compose.ui.text.style.TextDirection.Ltr,
)

/**
 * How far back the part of the playing line that hasn't been sung yet is held.
 *
 * The strip above the scrubber gets less of a gap than the full panel: it is
 * one line of small type with nothing around it to compare against, and taking
 * it as far down as the panel does left the words ahead of the highlight hard
 * to read at a glance.
 */
private const val UNSUNG_ALPHA = 0.45f
private const val UNSUNG_ALPHA_STRIP = 0.55f

/**
 * The bloom behind the line being sung, at its very strongest.
 *
 * Kept well under half strength: the halo is drawn from the same white as the
 * text, so at full alpha it stops reading as light and starts reading as a
 * second, badly printed copy of the words. What is actually drawn is this
 * scaled by each letter's own bloom, so only a properly carried note ever sees
 * the whole of it.
 *
 * The bloom used to be a band of light trailing the sweep's leading edge across
 * every line, which is a lamp being dragged along under the words: a shape that
 * belongs to the highlight rather than to the singing, present on patter and
 * held notes alike. It is now attached to the letters of the held words
 * themselves — see [LyricLine.growingWords][com.music.bitchord.data.lyrics.LyricLine.growingWords]
 * — so a line of quick syllables has no glow at all and a carried note lights
 * up letter by letter, which is where the light was always meant to come from.
 */
private const val GLOW_ALPHA = 0.62f

/**
 * How far the bloom spreads off a letter. Tight, because it is a letter's worth
 * of light now rather than a word's: a wide radius on something this small is
 * a smudge behind the text instead of a glow coming off it.
 */
internal val GLOW_RADIUS = 4.dp

/**
 * Room reserved inside each copy of a line for the halo to spread into.
 *
 * A blur is computed on its layer's own bitmap, so a halo with nowhere to go
 * inside those bounds is a halo with a hard edge — which is what cropped the
 * bloom to the line's box. Every copy carries the same inset so they still lay
 * out identically, and the list gives the width back by taking it off its own
 * padding and row spacing.
 */
private val GLOW_ROOM = 10.dp

/** Applies group alpha while leaving [outset] available for draw overflow. */
private fun Modifier.alphaLayerWithOutset(alpha: () -> Float, outset: Dp): Modifier = drawWithCache {
    val outsetPx = outset.toPx()
    val bounds = Rect(-outsetPx, -outsetPx, size.width + outsetPx, size.height + outsetPx)
    val paint = Paint()
    onDrawWithContent {
        paint.alpha = alpha()
        val canvas = drawContext.canvas
        canvas.saveLayer(bounds, paint)
        try {
            drawContent()
        } finally {
            canvas.restore()
        }
    }
}

/**
 * How the answering vocal is drawn: smaller than the lead and a shade behind
 * it, the way Apple Music hangs a backing line under the one it answers.
 *
 * Small enough to be read as a second voice at a glance and no smaller —
 * these are the words of the song, not a caption.
 */
private val BACKING_FONT_SIZE = 23.sp
private val BACKING_LINE_HEIGHT = 29.sp
private const val BACKING_ALPHA = 0.72f

/**
 * How the answering voice comes and goes; see [revealBacking]. am-lyrics opens
 * its backing line over about 400 ms and folds it away over 450.
 */
private const val BACKING_OPEN_MS = 400

/** Where a lyric line is in its own animation; see [SweptLyricLine]. */
private const val PHASE_BEFORE = 0
private const val PHASE_MOVING = 1
private const val PHASE_AFTER = 2

/** An instrumental break that is playing, so its fill is read off the clock. */
private const val GAP_RUNNING = -1f

/**
 * How far ahead of its first word the answering voice starts to open: far
 * enough that its words have faded in by the time the sweep reaches them.
 */
private const val BACKING_LEAD_MS = 250L
private const val BACKING_CLOSE_MS = 450
private val BACKING_RISE = 6.dp
internal const val BACKING_REST_SCALE = 0.90f

/** The words reach full opacity when the room is this far open (1 / 1.6). */
private const val BACKING_FADE_LEAD = 1.6f

/**
 * The romanization or translation hung under each line — caption-sized, the
 * way Apple Music prints pronunciation under the lyric, and tucked up into the
 * lead's glow inset so the two read as one line rather than two rows.
 */
private val SUB_LYRIC_FONT_SIZE = 20.sp
private val SUB_LYRIC_LINE_HEIGHT = 25.sp
private val SUB_BACKING_FONT_SIZE = 16.sp
private val SUB_BACKING_LINE_HEIGHT = 21.sp
private const val SUB_LYRIC_ALPHA = 0.85f
private val SUB_LYRIC_TUCK = 6.dp
private const val SUB_LYRIC_OPEN_MS = 460
private const val SUB_LYRIC_CLOSE_MS = 260

/**
 * How wide the sweep's soft wavefront spans, scaled to the font size so the
 * transition stays proportional across the main panel (34sp), backing vocals
 * (23sp), and the one-line strip (~34dp on 34sp lead, matching am-lyrics' 30px
 * feather proportion without an overly wide gradient wash).
 */
internal const val WIPE_FEATHER_EM = 1.0f

/** Share of the feather band sitting ahead of and behind the active sweep edge. */
private const val WIPE_FEATHER_LEAD_FRACTION = 0.70f
private const val WIPE_FEATHER_TRAIL_FRACTION = 1f - WIPE_FEATHER_LEAD_FRACTION

/** Ramp distance at row edges so the feather enters and exits smoothly without snapping. */
private const val WIPE_EDGE_RAMP_EM = 0.50f

/**
 * Static cosine-eased alpha stops for the sweep wavefront to eliminate Mach
 * banding across wide gradients without allocating per frame.
 */
private val SWEEP_FEATHER_STOPS: Array<Pair<Float, Color>> = arrayOf(
    0.00f to Color.White,
    0.16f to Color.White.copy(alpha = 0.94f),
    0.34f to Color.White.copy(alpha = 0.76f),
    0.50f to Color.White.copy(alpha = 0.50f),
    0.66f to Color.White.copy(alpha = 0.24f),
    0.84f to Color.White.copy(alpha = 0.06f),
    1.00f to Color.Transparent,
)

/**
 * How far the word being sung lifts off the line.
 *
 * Kept subtle (1.3dp, matching am-lyrics' -1.25px character-rise proportion)
 * so active words feel buoyant without fighting the vertical scroll rhythm,
 * staying well inside [GLOW_ROOM] even with [GROW_HEADROOM] (`3.9dp < 10dp`).
 */
internal val WORD_RISE = 1.3.dp

/**
 * How much further up a row is opened when it holds a word being animated
 * letter by letter, in multiples of [WORD_RISE].
 *
 * A letter that swells has to be given the room above the line it grew out of
 * or the top of it is shaved off by the band it is drawn in. Covers the lift
 * and the swell together, which is why it is well over the one rise an
 * ordinary word needs.
 */
private const val GROW_HEADROOM = 3f

/**
 * The lane kept clear on the far side of a duet line.
 *
 * Only ever applied to a song that actually has two voices laid out. Without
 * it a long right-hand line reaches all the way back across the panel and the
 * split stops reading as a split at all; with it, each voice keeps its own
 * column even when only one of them is singing.
 */
private val DUET_LANE = 44.dp

/**
 * How tall a break stands while it is playing.
 *
 * Nothing when it is not: an interlude that held its row open all through the
 * verse either side of it left a hole in the list, and the panel scrolled past
 * empty space to get to the next thing sung. It opens as the singing stops and
 * closes again as it comes back, so the list only carries a break while there
 * is one.
 */
private val GAP_ROW_HEIGHT = 40.dp
private val GAP_ROW_SPACING = 16.dp

/**
 * How the stack falls away either side of the line being sung.
 *
 * Indexed by distance from it. Far subtler than a linear ramp: the two lines
 * around the playing one stay legible so you can read ahead and behind, and
 * only past that does the panel let go. The last entry stands for everything
 * further out, which is most of the list.
 */
private val LINE_FALLOFF_ALPHA = floatArrayOf(1f, 0.74f, 0.62f, 0.50f, 0.40f)

/**
 * The same falloff for a phone, where the sung line is read from the top and
 * the whole stack lies below it. [LINE_FALLOFF_ALPHA] was set on a centred
 * column with only a few rows either side; down a tall phone column it reads as
 * one flat brightness, so this keeps going for a row longer and steeper. Its
 * last entry is still a floor, not zero — the bottom of the screen stays
 * readable at a glance.
 */
private val LINE_FALLOFF_ALPHA_PHONE = floatArrayOf(1f, 0.72f, 0.62f, 0.54f, 0.47f, 0.42f)

internal fun lyricFalloffAlpha(distance: Int, centerFocus: Boolean): Float {
    val falloff = if (centerFocus) LINE_FALLOFF_ALPHA else LINE_FALLOFF_ALPHA_PHONE
    return falloff[distance.coerceIn(0, falloff.lastIndex)]
}

internal fun lyricRowOffsetFromAnchor(index: Int, scrollLine: Int): Int =
    if (scrollLine < 0) index + 1 else index - scrollLine

internal val PAST_LINE_BLUR = 2.dp
internal const val PAST_LINE_BLUR_STEP_DP = 0.2f
internal val PAST_LINE_BLUR_MAX_STEPS =
    (PAST_LINE_BLUR.value / PAST_LINE_BLUR_STEP_DP).roundToInt()

private val INACTIVE_LINE_BLUR_DP = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
private val PAST_LINE_BLUR_DP = floatArrayOf(0f, 1.0f, 1.0f, 1.7f, 2.4f)

internal val LYRIC_BLUR_MAX_DP = maxOf(
    PAST_LINE_BLUR.value,
    PAST_LINE_BLUR_DP.max(),
    INACTIVE_LINE_BLUR_DP.max(),
).dp
internal val LYRIC_BLUR_MAX_STEPS =
    (LYRIC_BLUR_MAX_DP.value / PAST_LINE_BLUR_STEP_DP).roundToInt()

internal fun lyricPastLineTargetBlurDp(
    isSynced: Boolean,
    isPast: Boolean,
    isActive: Boolean,
    browsing: Boolean,
    blurEnabled: Boolean,
): Float = if (isSynced && isPast && !isActive && !browsing && blurEnabled) {
    PAST_LINE_BLUR.value
} else {
    0f
}

internal fun lyricInactiveLineTargetBlurDp(
    offsetFromAnchor: Int,
    isSynced: Boolean,
    isActive: Boolean,
    browsing: Boolean,
    blurEnabled: Boolean,
): Float {
    if (!isSynced || isActive || browsing || !blurEnabled || offsetFromAnchor == 0) return 0f
    val table = if (offsetFromAnchor < 0) PAST_LINE_BLUR_DP else INACTIVE_LINE_BLUR_DP
    return table[abs(offsetFromAnchor).coerceIn(0, table.lastIndex)]
}

internal fun lyricFocusAnchorLine(
    leadLine: Int,
    scrollLine: Int,
    isPlaying: Boolean,
): Int = if (!isPlaying) {
    scrollLine
} else if (leadLine >= 0) {
    leadLine
} else {
    scrollLine
}

internal fun lyricBlurSuppressed(
    isPlaying: Boolean,
    browsingByDrag: Boolean,
    isScrollInProgress: Boolean,
    picking: Boolean,
): Boolean = picking || if (isPlaying) browsingByDrag else isScrollInProgress

internal fun lyricBlurStep(blurDp: Float): Int {
    if (!blurDp.isFinite() || blurDp <= PAST_LINE_BLUR_STEP_DP * 0.5f) return 0
    return (blurDp / PAST_LINE_BLUR_STEP_DP).roundToInt().coerceIn(0, LYRIC_BLUR_MAX_STEPS)
}

internal fun lyricBlurDpForStep(step: Int): Float =
    step.coerceIn(0, LYRIC_BLUR_MAX_STEPS) * PAST_LINE_BLUR_STEP_DP

/**
 * Panel-wide cache of `0.2.dp`-quantized [BlurEffect] instances so past lines
 * animate blur inside their existing [graphicsLayer] with zero per-frame allocations.
 */
@Stable
internal class LyricBlurCache(
    private val density: Float,
    private val blurSupported: Boolean = renderEffectBlurSupported,
    private val factory: (Float) -> RenderEffect = { radiusPx ->
        BlurEffect(radiusPx, radiusPx, TileMode.Decal)
    },
) {
    private val effects = arrayOfNulls<RenderEffect>(LYRIC_BLUR_MAX_STEPS + 1)

    fun effectFor(blurDp: Float): RenderEffect? {
        if (!blurSupported || density <= 0f) return null
        val step = lyricBlurStep(blurDp)
        if (step == 0) return null
        return effects[step] ?: run {
            val radiusPx = lyricBlurDpForStep(step) * density
            if (radiusPx <= 0f) {
                null
            } else {
                factory(radiusPx).also { effects[step] = it }
            }
        }
    }
}

/**
 * The shape of the page the lyrics are going to fill.
 *
 * One entry per line of the song, and one number per row that line wraps to.
 * That wrapping is the whole point: at this size a line of a song is rarely one
 * row, so the rows that wrap run nearly the full column and only the last one
 * of each is short. A ladder of evenly spaced bars of assorted lengths is what
 * a loading list looks like — text is blocks with ragged bottoms.
 */
private val SKELETON_BLOCKS = listOf(
    floatArrayOf(0.97f, 0.54f),
    floatArrayOf(0.92f, 0.99f, 0.41f),
    floatArrayOf(0.68f),
    floatArrayOf(0.95f, 0.73f),
    floatArrayOf(0.89f, 0.96f, 0.37f),
)

/**
 * Set to the panel's own metrics: a bar stands the cap height of the 34sp the
 * lines are drawn in, rows of one line sit a line-height apart, and lines are a
 * row's own padding further apart again than that.
 */
private val SKELETON_BAR = 26.dp
private val SKELETON_LEADING = 15.dp
private val SKELETON_BLOCK_GAP = 35.dp
private const val SKELETON_PERIOD_MS = 1_400

/** What a line reads at while the list is being scrolled by hand. */
private const val BROWSING_ALPHA = 0.8f

/** Keep inactive rows at a steady scale so hierarchy is carried cleanly by alpha alone. */
internal const val INACTIVE_SCALE = 1.0f

internal fun lyricRowTargetScale(
    isActive: Boolean,
    pressed: Boolean,
): Float = when {
    pressed -> PRESSED_SCALE
    isActive -> 1.0f
    else -> INACTIVE_SCALE
}

internal const val LYRIC_PRESS_SCALE_MS = 120

internal data class LyricRowLook(
    val alpha: Float,
    val scale: Float,
    val blurDp: Float = 0f,
)

@Stable
internal class LyricRowLookState(initial: LyricRowLook) {
    private class Segment(
        val from: LyricRowLook,
        val to: LyricRowLook,
        val alphaMs: Int,
        val scaleMs: Int,
        val blurMs: Int = alphaMs,
        val settled: Boolean,
    )

    private val clock = Animatable(0f)
    private var segment by mutableStateOf(
        Segment(initial, initial, alphaMs = 0, scaleMs = 0, blurMs = 0, settled = true),
    )

    private fun mix(from: Float, to: Float, durationMs: Int, seg: Segment): Float {
        if (seg.settled || from == to || durationMs <= 0) return to
        val t = (clock.value / durationMs).coerceIn(0f, 1f)
        return from + (to - from) * LYRIC_EASING.transform(t)
    }

    val alpha: Float
        get() {
            val seg = segment
            return mix(seg.from.alpha, seg.to.alpha, seg.alphaMs, seg)
        }

    val scale: Float
        get() {
            val seg = segment
            return mix(seg.from.scale, seg.to.scale, seg.scaleMs, seg)
        }

    val blurDp: Float
        get() {
            val seg = segment
            return mix(seg.from.blurDp, seg.to.blurDp, seg.blurMs, seg)
        }

    fun snapTo(target: LyricRowLook) {
        if (segment.settled && segment.to == target) return
        segment = Segment(target, target, 0, 0, 0, settled = true)
    }

    suspend fun animateTo(target: LyricRowLook, alphaMs: Int, scaleMs: Int, blurMs: Int = alphaMs) {
        if (segment.settled && segment.to == target) return
        val current = LyricRowLook(alpha = alpha, scale = scale, blurDp = blurDp)
        val total = maxOf(
            if (current.alpha != target.alpha) alphaMs else 0,
            if (current.scale != target.scale) scaleMs else 0,
            if (current.blurDp != target.blurDp) blurMs else 0,
        )
        if (total <= 0) {
            segment = Segment(target, target, 0, 0, 0, settled = true)
            return
        }
        // Freeze the interpolated look before resetting the shared clock so a
        // concurrent draw or cancellation cannot snap back to the old start.
        segment = Segment(current, current, 0, 0, 0, settled = true)
        clock.snapTo(0f)
        segment = Segment(current, target, alphaMs, scaleMs, blurMs, settled = false)
        clock.animateTo(total.toFloat(), tween(total, easing = LinearEasing))
        // Collapse to settled segment so graphicsLayer stops observing clock.value.
        segment = Segment(target, target, 0, 0, 0, settled = true)
    }
}

internal val LYRIC_LINE_HEIGHT_STYLE = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.Both,
)

internal fun lyricPanelTextStyle(
    base: TextStyle,
    isSynced: Boolean,
    alignEnd: Boolean,
): TextStyle = base.copy(
    fontSize = if (isSynced) 34.sp else 30.sp,
    lineHeight = if (isSynced) 41.sp else 38.sp,
    fontWeight = FontWeight.ExtraBold,
    textAlign = if (alignEnd) TextAlign.End else TextAlign.Start,
    textMotion = TextMotion.Animated,
    lineHeightStyle = LYRIC_LINE_HEIGHT_STYLE,
)

/** A line under a finger dips, the way a button does. */
private const val PRESSED_SCALE = 0.96f

/**
 * The break between verses, counted out rather than marked.
 *
 * Sized off the same 34sp the lines are set in, so a break sits in the list at
 * the weight of the words either side of it. [GAP_DOT_REST] is what an unlit
 * dot still shows: enough to say how many are coming, not enough to be read as
 * already counted.
 */
private const val GAP_DOTS = 3
private val GAP_DOT_SIZE = 13.dp
private val GAP_DOT_GAP = 5.dp
private const val GAP_DOT_REST = 0.25f
private const val GAP_REST_SCALE = 0.76f

/** How long the panel takes to settle on a new line, and how far ahead it starts. */
private const val SCROLL_LEAD_MIN_MS = 350L
private const val SCROLL_LEAD_MAX_MS = 500L

/**
 * The curve every handover runs on: away quickly, in slowly and softly.
 *
 * One curve for the lot — dimming, blurring, scaling and the scroll — so a
 * line handing over reads as a single movement rather than four that happen to
 * start together.
 */
private val LYRIC_EASING = CubicBezierEasing(0.41f, 0f, 0.12f, 0.99f)
private const val LYRIC_SCROLL_STIFFNESS = 130f
private val LYRIC_SCROLL_SPRING = spring<Float>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = LYRIC_SCROLL_STIFFNESS,
)
private const val LYRIC_SCROLL_SETTLE_MS = 700
private val LYRIC_SCROLL_OMEGA_PER_MS = kotlin.math.sqrt(LYRIC_SCROLL_STIFFNESS) / 1000f
private const val LYRIC_SETTLE_MS = 400
internal const val LYRIC_BLUR_SETTLE_MS = LYRIC_SETTLE_MS

/**
 * Exact normalized progress of the critically-damped [LYRIC_SCROLL_SPRING]
 * (`dampingRatio = 1.0`, `stiffness = 130f`): starts at zero velocity and
 * glides smoothly toward 1 with no overshoot. Using the same curve for row
 * stagger keeps trailing lines monotonically rising without an initial jerk.
 */
private fun lyricSpringProgress(elapsedMs: Float): Float {
    if (elapsedMs <= 0f) return 0f
    val wt = elapsedMs * LYRIC_SCROLL_OMEGA_PER_MS
    return 1f - (1f + wt) * kotlin.math.exp(-wt)
}

/**
 * How the rows fan out as the panel moves between lines.
 *
 * They do not travel as a block. Each row after the one being scrolled to sets
 * off slightly later than the row before it, up to a few rows back, so the
 * spacing opens gently as the panel leaves and closes as it arrives.
 */
private const val STAGGER_STEPS = 3
private const val STAGGER_STEP_MS = 24f
private const val STAGGER_STRENGTH = 0.50f
private val MAX_STAGGER_DELTA = 64.dp

/** One handover: how far the panel is going, and how long it takes to settle. */
private class ScrollRun(val id: Int, val delta: Float, val durationMs: Int) {
    /** The last row to arrive does so this long after the panel sets off. */
    val spanMs: Float get() = durationMs + STAGGER_STEP_MS * STAGGER_STEPS
}

internal fun computeRowStaggerY(
    index: Int,
    focusLine: Int,
    runDelta: Float,
    runSpanMs: Float,
    elapsedMs: Float,
    maxStaggerPx: Float,
): Float {
    if (runDelta == 0f || elapsedMs >= runSpanMs || maxStaggerPx <= 0f) return 0f
    val behind = if (runDelta >= 0f) index - focusLine else focusLine - index
    val staggerDelay = behind.coerceIn(0, STAGGER_STEPS) * STAGGER_STEP_MS
    if (staggerDelay <= 0f) return 0f
    val cappedDelta = runDelta.coerceIn(-maxStaggerPx, maxStaggerPx)
    return cappedDelta * STAGGER_STRENGTH * (
        lyricSpringProgress(elapsedMs) -
            lyricSpringProgress(elapsedMs - staggerDelay)
        )
}

/**
 * How long before a line lands the panel starts moving to it — and how long
 * the move then takes, which is the same number.
 *
 * It is the run-up: the silence between the last word of the line being sung
 * and the first of the next. Bounded either side, because that silence is a
 * held breath in one song and half a verse in another, and neither the snap
 * nor the drift is what you want to be reading against.
 */
private fun scrollLead(lines: List<LyricLine>, positionMs: Long): Long {
    val current = lines.indexOfLast { it.timeMs <= positionMs }
    // Before the first line's own timestamp there is no current line to
    // measure a run-up from. [indexOfLast] answers -1 there, and the guard
    // below does not catch it: `current + 1` is 0, which is a perfectly real
    // line, so the elvis never fires and `lines[current]` indexes at -1.
    //
    // Only reachable while the playhead is genuinely before the first lyric —
    // a track paused at 0:00 whose words start a few seconds in, which is
    // every track that opens on an intro.
    if (current < 0) return SCROLL_LEAD_MIN_MS
    val next = lines.getOrNull(current + 1) ?: return SCROLL_LEAD_MIN_MS
    val gap = next.timeMs - lines[current].leadEndMs
    return gap.coerceIn(SCROLL_LEAD_MIN_MS, SCROLL_LEAD_MAX_MS)
}

/**
 * How far a finger has to carry the lyric list before the player below it
 * gets out of the way — or comes back.
 *
 * Roughly a line of body text. Below that a scroll is a nudge to see one more
 * line rather than a decision to go reading, and answering every nudge put the
 * controls in and out on the same gesture.
 */
private val CONTROLS_SCROLL_SLOP = 20.dp

private const val LYRICS_UNAVAILABLE_HOLD_MS = 5_000L
private const val LYRICS_UNAVAILABLE_FADE_MS = 900
internal sealed interface LyricsTranslationUiState {
    data object Idle : LyricsTranslationUiState
    data object Loading : LyricsTranslationUiState
    data class Ready(val lines: List<LyricLine>) : LyricsTranslationUiState
    data object SameLanguage : LyricsTranslationUiState
}

internal enum class LyricsDisplayMode { Original, Romanized, Translated }

private const val TRANSLATION_MOTION_MS = 540
private const val PARTICLES_PER_VOICE = 18

private data class TranslationParticle(
    val anchor: Offset,
    val drift: Offset,
    val radius: Float,
    val delay: Float,
)

/**
 * Source/status caption, with the provider chooser hung off the caption itself.
 *
 * The provider's name is the one line here that names something the reader can
 * act on — it is a choice, not a fact — so it is the line that opens the
 * chooser, underlined the way the other actions are.
 *
 * The link is absent where it has nothing to open: a line that only says the
 * lookup is still running is a fact, and one that says there are no lyrics is a
 * finding rather than a choice.
 */
@Composable
internal fun LyricsStatusWithChange(
    status: String,
    /** Present when [status] names something the reader can switch away from. */
    onStatusClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    Row(
        modifier = modifier.additiveChrome(LocalPlayerChrome.current),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = status,
            style = MaterialTheme.typography.titleMedium,
            color = chromeWhite(0.55f),
            textDecoration = if (onStatusClick != null) TextDecoration.Underline else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f, fill = false)
                .then(
                    if (onStatusClick != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptics.play(Haptic.Select)
                            onStatusClick()
                        }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

internal fun adjustedLyricsPosition(positionMs: Long, offsetMs: Int): Long =
    (positionMs - offsetMs.toLong()).coerceAtLeast(0L)

internal fun adjustedLyricsSeekTarget(lineTimeMs: Long, offsetMs: Int): Long =
    (lineTimeMs + offsetMs.toLong()).coerceAtLeast(0L)

/**
 * The current lyric, one line, directly above the scrubber — or the line
 * saying why there isn't one.
 */
@Composable
internal fun CurrentLyricStrip(
    lines: List<LyricLine>,
    trackKey: String,
    playhead: LyricPlayhead,
    isPlaying: Boolean,
    durationMs: Long,
    lyricsUnavailable: Boolean,
    loadingText: String,
    onClick: () -> Unit,
) {
    // Compute the active lyric text so we can determine RTL direction at the
    // strip level.  This lets us override the parent Column's forced
    // CenterHorizontally alignment and flush RTL lines to the right edge.
    val isSynced = remember(lines) { lines.any { it.timeMs > 0L } }
    var stripRtl by remember { mutableStateOf(false) }
    var activeText by remember { mutableStateOf("") }
    if (isSynced) {
        val hasWordTimings = remember(lines) { hasAnyWordTimings(lines) }
        val deadlineSchedule = remember(lines, hasWordTimings) {
            if (!hasWordTimings) buildLyricDeadlineSchedule(lines) else null
        }
        val clock = rememberLyricClock(trackKey, playhead, isPlaying, deadlineSchedule = deadlineSchedule)
        val index by remember(lines) {
            derivedStateOf { lines.indexOfLast { it.timeMs <= clock.longValue } }
        }
        val current = lines.getOrNull(index)
        val instrumental = current == null || current.isGap
        val firstSung = remember(lines) { lines.indexOfFirst { !it.isGap } }
        val intro = instrumental && firstSung >= 0 && index < firstSung
        val introLines = stringArrayResource(Res.array.lyrics_intro_lines)
        val introLine = remember(trackKey) { introLines.random() }
        activeText = when {
            intro -> introLine
            instrumental -> stringResource(Res.string.instrumental)
            else -> current.text
        }
        stripRtl = isRtl(activeText)
    }

    val align: Alignment = if (stripRtl) Alignment.CenterStart else Alignment.CenterStart

    CompositionLocalProvider(LocalLayoutDirection provides if (stripRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // The slider's touch target reaches ~13dp above the drawn bar, so
                // the strip reads as further off it than it is. Nudged down into
                // that dead space, the same way the timestamps below are pulled
                // back up into it.
                .offset(y = 6.dp),
        ) {
            if (lines.isNotEmpty()) {
                CurrentLyricLine(
                    lines = lines,
                    trackKey = trackKey,
                    playhead = playhead,
                    isPlaying = isPlaying,
                    durationMs = durationMs,
                    onClick = onClick,
                    modifier = Modifier
                        .align(align),
                )
            } else if (lyricsUnavailable) {
                LyricsUnavailableLine(
                    trackKey = trackKey,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(align),
                )
            } else {
                LyricsLoadingLine(
                    text = loadingText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(align),
                )
            }
        }
    }
}

/**
 * What the lyrics read the playhead through: the player's latest reading,
 * shifted by the lyrics offset, together with when it was taken and whether the
 * player has jumped since — see [LyricClock] for why all three are needed.
 *
 * Read only from the frame loop and from effects, never in composition. Read in
 * composition, every reading recomposed the whole lyric panel twice a second;
 * and a value captured there and a stamp read later in the frame could belong
 * to two different readings, which is the very mismatch this exists to stop.
 */
@Stable
internal class LyricPlayhead(
    private val position: PlaybackPosition,
    private val offsetMs: State<Int>,
) {
    val positionMs: Long get() = adjustedLyricsPosition(position.positionMs, offsetMs.value)

    val sampledAtNanos: Long get() = position.sampledAtNanos

    /**
     * Changes whenever the lyrics are meant to jump: the player seeking, or the
     * reader moving the lyrics offset — which shifts every reading at once, and
     * without saying so would look like a reading gone wrong.
     */
    val discontinuity: Long
        get() = (position.sampledSeeks.toLong() shl 32) or (offsetMs.value.toLong() and 0xFFFF_FFFFL)

    fun reading(isPlaying: Boolean): LyricClockReading {
        val sampledAt = sampledAtNanos
        return LyricClockReading(
            positionMs = positionMs,
            sampledAtMs = if (sampledAt > 0L) nanosToMs(sampledAt) else Double.NaN,
            discontinuity = discontinuity,
            isPlaying = (position.isPlaying ?: isPlaying) && position.advancing,
        )
    }
}

@Composable
internal fun rememberLyricPlayhead(position: PlaybackPosition): LyricPlayhead {
    val offset = PlayerSettings.lyricsOffsetMs.collectAsStateWithLifecycle()
    return remember(position, offset) { LyricPlayhead(position, offset) }
}

private fun nanosToMs(nanos: Long): Double = nanos / 1_000_000.0

/**
 * The song position, ticking every frame.
 *
 * The player reports where it is about twice a second, which is fine for a
 * scrubber and far too coarse for a highlight that has to keep up with a
 * singer. This runs a clock on the frames in between and lets the readings
 * steer it — see [LyricClock] for why steering, rather than setting, is the
 * difference between a sweep that glides and one that stutters or stalls.
 *
 * Returned as state rather than a plain value on purpose: read inside a draw
 * lambda, only the draw phase re-runs each frame. Read in composition, the
 * whole line would recompose sixty times a second.
 */
internal const val DEADLINE_FRAME_SYNC_WINDOW_MS = 48L

internal fun hasAnyWordTimings(
    lines: List<LyricLine>,
    subLines: List<LyricLine>? = null,
): Boolean {
    fun List<LyricLine>.anyWordSynced(): Boolean = any { line ->
        line.isWordSynced || line.background?.isWordSynced == true
    }
    return lines.anyWordSynced() || (subLines?.anyWordSynced() == true)
}

internal class LyricDeadlineSchedule(
    val deadlinesMs: LongArray,
    val liveIntervalsStartMs: LongArray,
    val liveIntervalsEndMs: LongArray,
) {
    fun isInLiveInterval(positionMs: Long): Boolean {
        for (i in liveIntervalsStartMs.indices) {
            if (positionMs >= liveIntervalsStartMs[i] && positionMs < liveIntervalsEndMs[i]) {
                return true
            }
        }
        return false
    }

    /** Index of the active deadline bucket (`0..deadlinesMs.size`), changes only when crossing a deadline. */
    fun bucketIndex(positionMs: Long): Int {
        val idx = deadlinesMs.binarySearch(positionMs)
        return if (idx >= 0) idx + 1 else -idx - 1
    }

    /** Smallest deadline strictly greater than [positionMs], or null if past the last deadline. */
    fun nextDeadlineMs(positionMs: Long): Long? {
        val nextIdx = bucketIndex(positionMs)
        return if (nextIdx in deadlinesMs.indices) deadlinesMs[nextIdx] else null
    }
}

internal fun buildLyricDeadlineSchedule(lines: List<LyricLine>): LyricDeadlineSchedule {
    if (lines.isEmpty()) return LyricDeadlineSchedule(LongArray(0), LongArray(0), LongArray(0))
    val deadlines = ArrayList<Long>(lines.size * 2)
    val liveStarts = ArrayList<Long>()
    val liveEnds = ArrayList<Long>()
    for (i in lines.indices) {
        val line = lines[i]
        deadlines.add(line.timeMs)
        if (i == 0) {
            if (line.timeMs > 0L) {
                deadlines.add((line.timeMs - SCROLL_LEAD_MIN_MS).coerceAtLeast(0L))
            }
        } else {
            val gap = line.timeMs - lines[i - 1].leadEndMs
            val lead = gap.coerceIn(SCROLL_LEAD_MIN_MS, SCROLL_LEAD_MAX_MS)
            deadlines.add((line.timeMs - lead).coerceAtLeast(0L))
        }
        line.sungUntilMs?.let { until ->
            deadlines.add(until)
            deadlines.add((until - SCROLL_LEAD_MIN_MS).coerceAtLeast(0L))
        }
        line.background?.let { bg ->
            deadlines.add(bg.timeMs)
            bg.sungUntilMs?.let { deadlines.add(it) }
        }
        if (line.isGap) {
            val until = lines.getOrNull(i + 1)?.timeMs ?: line.endMs
            if (until > line.timeMs) {
                liveStarts.add(line.timeMs)
                liveEnds.add(until)
                deadlines.add(until)
            }
        }
    }
    deadlines.sort()
    val unique = ArrayList<Long>(deadlines.size)
    var prev = Long.MIN_VALUE
    for (t in deadlines) {
        if (t != prev) {
            unique.add(t)
            prev = t
        }
    }
    return LyricDeadlineSchedule(
        deadlinesMs = unique.toLongArray(),
        liveIntervalsStartMs = liveStarts.toLongArray(),
        liveIntervalsEndMs = liveEnds.toLongArray(),
    )
}

/**
 * Returns:
 * - `0L` when the clock should run frame-by-frame (`withFrameNanos`): inside an active
 *   instrumental gap dot animation, during a seek glide, or within [DEADLINE_FRAME_SYNC_WINDOW_MS]
 *   of the next deadline.
 * - `> 0L` (wall-clock ms to `delay(...)`) when safely between line boundaries.
 * - `null` when past the final deadline and no live interval/glide is active.
 */
internal fun computeDeadlineSleepMs(
    positionMs: Long,
    schedule: LyricDeadlineSchedule,
    playbackRate: Double = 1.0,
    isGliding: Boolean = false,
): Long? {
    if (isGliding || schedule.isInLiveInterval(positionMs)) return 0L
    val next = schedule.nextDeadlineMs(positionMs) ?: return null
    val safeRate = if (playbackRate.isFinite() && playbackRate > 0.0) playbackRate.coerceIn(0.25, 4.0) else 1.0
    val remainingWallMs = ((next - positionMs).toDouble() / safeRate).toLong()
    if (remainingWallMs <= DEADLINE_FRAME_SYNC_WINDOW_MS) return 0L
    return (remainingWallMs - DEADLINE_FRAME_SYNC_WINDOW_MS).coerceAtLeast(1L)
}

@Composable
private fun rememberLyricClock(
    trackKey: Any,
    playhead: LyricPlayhead,
    isPlaying: Boolean,
    active: Boolean = true,
    deadlineSchedule: LyricDeadlineSchedule? = null,
    logTag: String = "",
): MutableLongState {
    val clock = remember(trackKey) {
        mutableLongStateOf(Snapshot.withoutReadObservation { playhead.positionMs })
    }
    val engine = remember(trackKey) { LyricClock(clock.longValue) }

    // Observe transport state with the reading, not the lifetime of a paused composition branch.
    // Includes stopped seeks/offset changes even when the reported position itself is unchanged.
    val foreground = rememberIsForeground()
    LaunchedEffect(engine, playhead, isPlaying, active, foreground) {
        snapshotFlow { playhead.reading(isPlaying) }.collect { reading ->
            val out = engine.observe(reading, nanosToMs(System.nanoTime()), active && foreground)
            if (out != null) {
                clock.longValue = out
            }
            if (logTag.isNotEmpty() && LyricSyncLogger.isEnabled() && active && foreground && (!reading.isPlaying || out != null)) {
                LyricSyncLogger.log(
                    "OBS tag=$logTag play=${reading.isPlaying} pos=${reading.positionMs} disc=${reading.discontinuity} out=$out act=$active fg=$foreground"
                )
            }
        }
    }

    // Gated on the app being on screen. The loop asks for a frame, writes a
    // value that invalidates a drawing, and is handed the next frame for it —
    // which is a request to render continuously for as long as it runs. That is
    // the right trade for a lyric being read and the wrong one for a phone in a
    // pocket, and the composition alone cannot tell the two apart.
    //
    // Every start is a fresh run from the latest reading, so neither a pause
    // nor a spell in the background is mistaken for one very long frame.
    //
    // One loop for the whole run, reading the playhead itself. Keyed on the
    // reading instead, every reading restarted it, and each restart spent a
    // frame waiting for its first frame time — a hitch twice a second.
    LaunchedEffect(engine, playhead, isPlaying, active, foreground, deadlineSchedule) {
        if (!isPlaying || !active || !foreground) {
            if (logTag.isNotEmpty() && LyricSyncLogger.isEnabled() && (active || foreground)) {
                LyricSyncLogger.log("LOOP_STOP tag=$logTag play=$isPlaying act=$active fg=$foreground")
                if (!isPlaying || !foreground) LyricSyncLogger.flushNow()
            }
            return@LaunchedEffect
        }
        engine.restart()
        if (deadlineSchedule == null) {
            if (logTag.isNotEmpty() && LyricSyncLogger.isEnabled()) {
                LyricSyncLogger.markSession("CLOCK_START", trackKey.toString(), "tag=$logTag deadline=null")
            }
            var lastClockNanos = Long.MIN_VALUE
            var prevNowMs = Double.NaN
            var prevDisp = Long.MIN_VALUE
            var lastLogNanos = 0L
            while (true) {
                withFrameNanos { frameNanos ->
                    // Readings are stamped on the System.nanoTime clock. The frame
                    // time is that clock too wherever it is a vsync stamp, and is
                    // preferred for being evenly spaced; anywhere it is not, the
                    // two are seconds apart and the real clock is used instead.
                    val sysNanos = System.nanoTime()
                    val now = monotonicFrameClockNanos(frameNanos, sysNanos, lastClockNanos)
                    lastClockNanos = now
                    val nowMs = nanosToMs(now)
                    val reading = playhead.reading(isPlaying)
                    val disp = engine.frame(nowMs, reading)
                    clock.longValue = disp
                    if (logTag.isNotEmpty() && LyricSyncLogger.isEnabled()) {
                        val dtMs = if (prevNowMs.isNaN()) 0.0 else nowMs - prevNowMs
                        val dDisp = if (prevDisp == Long.MIN_VALUE) 0L else disp - prevDisp
                        val anomaly = (prevDisp != Long.MIN_VALUE && (dtMs > 50.0 || dDisp <= 0L || abs(dDisp - dtMs) > 20.0)) ||
                            !reading.isPlaying ||
                            engine.isGliding
                        if (anomaly || (sysNanos - lastLogNanos) >= 150_000_000L) {
                            lastLogNanos = sysNanos
                            val ageMs = if (reading.sampledAtMs.isNaN()) -1L else (nowMs - reading.sampledAtMs).toLong()
                            val rate100 = (engine.currentRate * 100.0).roundToInt()
                            LyricSyncLogger.log(
                                "FRAME dt=${dtMs.roundToInt()} disp=$disp dDisp=$dDisp rep=${reading.positionMs} age=$ageMs play=${reading.isPlaying} rate=${rate100 / 100}.${abs(rate100 % 100).toString().padStart(2, '0')} glide=${engine.isGliding} disc=${reading.discontinuity} act=$active fg=$foreground"
                            )
                        }
                        prevNowMs = nowMs
                        prevDisp = disp
                    }
                }
            }
        } else {
            if (logTag.isNotEmpty() && LyricSyncLogger.isEnabled()) {
                LyricSyncLogger.markSession("CLOCK_START", trackKey.toString(), "tag=$logTag deadline=${deadlineSchedule.deadlinesMs.size}")
            }
            var firstSample = true
            var lastPublishedDiscontinuity = Long.MIN_VALUE
            var lastBucket = Int.MIN_VALUE
            var lastClockNanos = Long.MIN_VALUE
            fun publishIfNeeded(pos: Long, discontinuity: Long, force: Boolean) {
                val bucket = deadlineSchedule.bucketIndex(pos)
                if (force ||
                    deadlineSchedule.isInLiveInterval(pos) ||
                    engine.isGliding ||
                    bucket != lastBucket ||
                    discontinuity != lastPublishedDiscontinuity
                ) {
                    clock.longValue = pos
                    lastBucket = bucket
                    lastPublishedDiscontinuity = discontinuity
                }
            }
            snapshotFlow { playhead.reading(isPlaying) }.collectLatest { reading ->
                val initialSys = System.nanoTime()
                val initialNow = monotonicFrameClockNanos(initialSys, initialSys, lastClockNanos)
                lastClockNanos = initialNow
                val initialPos = engine.frame(nanosToMs(initialNow), reading)
                if (!reading.isPlaying) {
                    clock.longValue = initialPos
                    lastBucket = deadlineSchedule.bucketIndex(initialPos)
                    lastPublishedDiscontinuity = reading.discontinuity
                    firstSample = false
                    return@collectLatest
                }
                publishIfNeeded(initialPos, reading.discontinuity, force = firstSample)
                firstSample = false
                var pos = initialPos
                while (true) {
                    val sleepMs = computeDeadlineSleepMs(
                        positionMs = pos,
                        schedule = deadlineSchedule,
                        playbackRate = engine.currentRate,
                        isGliding = engine.isGliding,
                    ) ?: break
                    if (sleepMs == 0L) {
                        pos = withFrameNanos { frameNanos ->
                            val now = monotonicFrameClockNanos(frameNanos, System.nanoTime(), lastClockNanos)
                            lastClockNanos = now
                            val liveReading = playhead.reading(isPlaying)
                            engine.frame(nanosToMs(now), liveReading).also { p ->
                                publishIfNeeded(p, liveReading.discontinuity, force = false)
                            }
                        }
                    } else {
                        delay(sleepMs)
                        val liveReading = playhead.reading(isPlaying)
                        val wakeSys = System.nanoTime()
                        val wakeNow = monotonicFrameClockNanos(wakeSys, wakeSys, lastClockNanos)
                        lastClockNanos = wakeNow
                        pos = engine.frame(nanosToMs(wakeNow), liveReading)
                        if (!liveReading.isPlaying) {
                            clock.longValue = pos
                            break
                        }
                        publishIfNeeded(pos, liveReading.discontinuity, force = false)
                    }
                }
            }
        }
    }
    return clock
}

/** A frame time this close to [System.nanoTime] is on the same clock. */
private const val SAME_CLOCK_NANOS = 250_000_000L

/** Keeps the frame clock monotonic when falling back to [System.nanoTime] across stalls. */
internal fun monotonicFrameClockNanos(
    frameNanos: Long,
    systemNanos: Long,
    lastNanos: Long,
): Long = if (
    abs(systemNanos - frameNanos) < SAME_CLOCK_NANOS &&
    (lastNanos == Long.MIN_VALUE || frameNanos > lastNanos)
) {
    frameNanos
} else if (lastNanos == Long.MIN_VALUE) {
    systemNanos
} else {
    maxOf(systemNanos, lastNanos)
}

/**
 * A lyric line with the sung part of it lit, the rest dimmed, and the boundary
 * travelling across the words in time with the vocal.
 *
 * Two copies of the same text stacked: a dim one and a bright one clipped to
 * whatever has been sung. Same string, same style, same constraints, so the
 * two lay out identically and the bright copy lands exactly on top of the dim
 * one. The alternative — colouring an AnnotatedString word by word — can only
 * change a whole word at a time, which turns the sweep into a flicker.
 *
 * The clip is recomputed in the draw phase, so a frame costs one clip and one
 * redraw of already-measured text.
 *
 * [glowAlpha] adds Apple's bloom: a third copy, blurred, behind the other two
 * and clipped to the letters of whatever word is being held. Blurring *after*
 * the clip rather than before is what makes the halo bleed out past the letter
 * it belongs to, which is the part that reads as light coming off a carried
 * note rather than a drop shadow sitting under the line.
 */
internal const val GLOW_RASTER_SCALE = 0.5f
internal const val GLOW_SHADOW_RADIUS_MULTIPLIER = 1.5f
internal const val GLOW_MAX_MASK_SIDE = 512
internal const val GLOW_MAX_FULL_SIDE = 2048
private const val GLOW_MAX_STYLE_BUCKETS = 4
private val GLOW_PREWARM_FRAME_BUDGET = 2.milliseconds
private val GLOW_TRANSPARENT_BRUSH = SolidColor(Color.White.copy(alpha = 0f))

internal data class GlowRasterMetrics(
    val padPx: Float,
    val fullWidth: Int,
    val fullHeight: Int,
    val maskWidth: Int,
    val maskHeight: Int,
    val scale: Float,
)

internal fun computeGlowRasterMetrics(
    glyphWidthPx: Float,
    glyphHeightPx: Float,
    shadowBlurPx: Float,
): GlowRasterMetrics {
    val safeBlur = shadowBlurPx.coerceAtLeast(1f)
    val padPx = ceil(safeBlur * 2f).coerceAtLeast(2f)
    val lw = maxOf(1f, glyphWidthPx.coerceAtLeast(0f) + padPx * 2f)
    val lh = maxOf(1f, glyphHeightPx.coerceAtLeast(0f) + padPx * 2f)
    val fullW = ceil(lw).toInt().coerceIn(1, GLOW_MAX_FULL_SIDE)
    val fullH = ceil(lh).toInt().coerceIn(1, GLOW_MAX_FULL_SIDE)
    val scale = minOf(GLOW_RASTER_SCALE, GLOW_MAX_MASK_SIDE.toFloat() / maxOf(lw, lh))
    val maskW = ceil(lw * scale).toInt().coerceIn(1, GLOW_MAX_MASK_SIDE)
    val maskH = ceil(lh * scale).toInt().coerceIn(1, GLOW_MAX_MASK_SIDE)
    return GlowRasterMetrics(padPx, fullW, fullH, maskW, maskH, scale)
}

internal fun collectGrowingGlyphs(line: LyricLine): List<Char> {
    if (line.growingWords.isEmpty() || line.text.isEmpty()) return emptyList()
    val seen = LinkedHashSet<Char>()
    val length = line.text.length
    for (word in line.growingWords) {
        val span = line.wordSpans.getOrNull(word.index) ?: continue
        val last = minOf(span.last, length - 1)
        for (charIndex in span.first..last) {
            val ch = line.text[charIndex]
            if (!ch.isWhitespace()) seen.add(ch)
        }
    }
    return seen.toList()
}

private class BakedGlyphGlow(
    val bitmap: ImageBitmap,
    val padPx: Float,
    val scale: Float,
    val glyphWidthPx: Float,
    val glyphBaselinePx: Float,
)

private class GlowStyleBucket(
    val style: TextStyle,
    val shadowBlurPx: Float,
) {
    private val ascii = arrayOfNulls<BakedGlyphGlow>(128)
    private val extra = HashMap<Char, BakedGlyphGlow>()

    fun peek(ch: Char): BakedGlyphGlow? =
        if (ch.code < ascii.size) ascii[ch.code] else extra[ch]

    fun put(ch: Char, baked: BakedGlyphGlow) {
        if (ch.code < ascii.size) {
            ascii[ch.code] = baked
        } else {
            extra[ch] = baked
        }
    }
}

private class LyricGlowCache {
    private val buckets = ArrayList<GlowStyleBucket>(GLOW_MAX_STYLE_BUCKETS)
    private val rasterScope = CanvasDrawScope()

    fun bucketFor(style: TextStyle, shadowBlurPx: Float): GlowStyleBucket {
        for (i in buckets.indices) {
            val existing = buckets[i]
            if (existing.style == style && abs(existing.shadowBlurPx - shadowBlurPx) < 0.25f) {
                return existing
            }
        }
        val created = GlowStyleBucket(style, shadowBlurPx)
        if (buckets.size >= GLOW_MAX_STYLE_BUCKETS) {
            buckets.removeAt(0)
        }
        buckets.add(created)
        return created
    }

    fun obtain(
        bucket: GlowStyleBucket,
        ch: Char,
        textMeasurer: TextMeasurer,
        density: Density,
    ): BakedGlyphGlow {
        bucket.peek(ch)?.let { return it }
        val charLayout = textMeasurer.measure(text = ch.toString(), style = bucket.style)
        val glyphW = charLayout.size.width.toFloat()
        val glyphH = charLayout.size.height.toFloat()
        val metrics = computeGlowRasterMetrics(glyphW, glyphH, bucket.shadowBlurPx)
        val full = ImageBitmap(metrics.fullWidth, metrics.fullHeight, lyricGlowMaskConfig)
        rasterScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(full),
            size = Size(metrics.fullWidth.toFloat(), metrics.fullHeight.toFloat()),
        ) {
            drawRect(color = Color.Transparent, blendMode = BlendMode.Clear)
            drawText(
                textLayoutResult = charLayout,
                topLeft = Offset(metrics.padPx, metrics.padPx),
                brush = GLOW_TRANSPARENT_BRUSH,
                shadow = Shadow(
                    color = Color.White,
                    offset = Offset.Zero,
                    blurRadius = bucket.shadowBlurPx,
                ),
            )
        }
        val mask = ImageBitmap(metrics.maskWidth, metrics.maskHeight, lyricGlowMaskConfig)
        rasterScope.draw(
            density = density,
            layoutDirection = LayoutDirection.Ltr,
            canvas = Canvas(mask),
            size = Size(metrics.maskWidth.toFloat(), metrics.maskHeight.toFloat()),
        ) {
            drawRect(color = Color.Transparent, blendMode = BlendMode.Clear)
            withTransform({ scale(metrics.scale, metrics.scale, Offset.Zero) }) {
                drawImage(
                    image = full,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(metrics.fullWidth, metrics.fullHeight),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(metrics.fullWidth, metrics.fullHeight),
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
        mask.prepareToDraw()
        val baked = BakedGlyphGlow(
            bitmap = mask,
            padPx = metrics.padPx,
            scale = metrics.scale,
            glyphWidthPx = glyphW,
            glyphBaselinePx = charLayout.getLineBaseline(0),
        )
        bucket.put(ch, baked)
        return baked
    }

    suspend fun prewarmLine(
        bucket: GlowStyleBucket,
        line: LyricLine,
        textMeasurer: TextMeasurer,
        density: Density,
    ): Boolean {
        val glyphs = collectGrowingGlyphs(line)
        if (glyphs.isEmpty()) return false
        var mark = TimeSource.Monotonic.markNow()
        var bakedAny = false
        for (ch in glyphs) {
            if (bucket.peek(ch) != null) continue
            obtain(bucket, ch, textMeasurer, density)
            bakedAny = true
            if (mark.elapsedNow() >= GLOW_PREWARM_FRAME_BUDGET) {
                withFrameNanos { }
                mark = TimeSource.Monotonic.markNow()
            }
        }
        return bakedAny
    }
}

private class DrawLogState {
    var lastNanos: Long = 0L
    var lastPos: Long = Long.MIN_VALUE
    var lastRev: Float = Float.NaN
}

@Composable
private fun SweptLyricLine(
    line: LyricLine,
    clock: MutableLongState,
    style: TextStyle,
    dimAlpha: () -> Float,
    contentAlpha: () -> Float = { 1f },
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    showGlow: Boolean = false,
    glowAlpha: () -> Float = { 0f },
    glowRadius: Dp = GLOW_RADIUS,
    glowRoom: Dp = 0.dp,
    textMeasurer: TextMeasurer,
    glowCache: LyricGlowCache,
    prewarmGlow: Boolean = false,
    feather: Boolean = false,
    rise: Boolean = true,
    alignEnd: Boolean = false,
    laneLocked: Boolean = false,
    translationProgress: State<Float>? = null,
    /** What the words are set in — see [PanelVoice] for which lines differ. */
    color: Color = Color.White,
) {
    var layout by remember(line) { mutableStateOf<TextLayoutResult?>(null) }
    val hasGlowTarget = remember(line) { line.growingWords.isNotEmpty() }

    // Filled in and read back a letter at a time inside the draw lambdas, and
    // shared across passes — they draw sequentially on the same thread, so
    // there is only ever one letter in hand. Held here rather than allocated
    // per frame.
    val growth = remember { CharGrowth() }
    val drawLog = remember(line) { DrawLogState() }

    // Where this line is in its own animation — not started, moving, or done —
    // which changes three times a line rather than sixty times a second. The
    // draw passes below read the clock only while it says moving; on either
    // side they draw a position that looks identical to any other there (see
    // [LyricLine.animatesFromMs]), so a line nobody is singing never redraws.
    val phase = remember(line, clock) {
        derivedStateOf(structuralEqualityPolicy()) {
            val now = clock.longValue
            when {
                now < line.animatesFromMs -> PHASE_BEFORE
                now > line.animatesUntilMs -> PHASE_AFTER
                else -> PHASE_MOVING
            }
        }
    }
    val drawnAt: () -> Long = {
        when (phase.value) {
            PHASE_MOVING -> clock.longValue
            PHASE_BEFORE -> line.animatesFromMs - 1
            else -> line.animatesUntilMs + 1
        }
    }

    val room = if (glowRoom > 0.dp) Modifier.padding(glowRoom) else Modifier

    val riseAgainst: (Modifier) -> Modifier = { inner ->
        if (!rise) {
            inner
        } else {
            Modifier
                .drawWithContent {
                    val measured = layout
                    if (measured == null || line.words.isEmpty()) {
                        drawContent()
                    } else {
                        riseWith(
                            layout = measured,
                            line = line,
                            positionMs = drawnAt(),
                            inset = glowRoom.toPx(),
                            peak = WORD_RISE.toPx(),
                            growth = growth,
                        ) {
                            this@drawWithContent.drawContent()
                        }
                    }
                }
                .then(inner)
        }
    }

    val sweep = Modifier.drawWithContent {
        val position = drawnAt()
        when {
            // Sung and done with: all of it is lit. Checked first so the lines
            // above and below the playing one — which are in this same state
            // for minutes at a time — cost a comparison per frame rather than
            // a walk of their words.
            position >= line.endMs -> drawContent()
            // Not started: nothing lit, the dim copy is the whole of it.
            position <= line.timeMs -> Unit
            else -> layout?.let {
                sweepTo(it, line.revealedChars(position), line.sweepSpans, feather)
            }
        }
    }

    val glowModifier = if (showGlow && hasGlowTarget) {
        val density = LocalDensity.current
        val shadowBlurPx = with(density) { glowRadius.toPx() * GLOW_SHADOW_RADIUS_MULTIPLIER }
        val glyphStyle = remember(style) {
            style.copy(
                color = Color.Unspecified,
                textAlign = TextAlign.Left,
                textDirection = TextDirection.Ltr,
            )
        }
        val bucket = remember(glowCache, glyphStyle, shadowBlurPx) {
            glowCache.bucketFor(glyphStyle, shadowBlurPx)
        }
        val glowTint = remember(color) { ColorFilter.tint(color) }
        var glowReadyVersion by remember(bucket, line) { mutableIntStateOf(0) }
        LaunchedEffect(bucket, line, prewarmGlow) {
            if (prewarmGlow && glowCache.prewarmLine(bucket, line, textMeasurer, density)) {
                glowReadyVersion++
            }
        }
        Modifier.drawBehind {
            val baseAlpha = glowAlpha()
            if (baseAlpha <= 0.005f) return@drawBehind
            val measured = layout ?: return@drawBehind
            val positionMs = drawnAt()
            if (!line.isGrowing(positionMs)) return@drawBehind
            // Observed only when actively glowing so a finished prewarm paints
            // immediately even while playback is paused on a held word.
            @Suppress("UNUSED_EXPRESSION")
            glowReadyVersion
            drawPrebakedGlow(
                layout = measured,
                line = line,
                positionMs = positionMs,
                inset = glowRoom.toPx(),
                peak = WORD_RISE.toPx(),
                rise = rise,
                baseAlpha = (baseAlpha * contentAlpha()).coerceIn(0f, 1f),
                bucket = bucket,
                glowTint = glowTint,
                growth = growth,
            )
        }
    } else {
        Modifier
    }

    val litModifier = Modifier
        .drawWithCache {
            val litLayer = obtainGraphicsLayer()
            onDrawWithContent {
                val position = drawnAt()
                // Not started: nothing lit; avoid recording or drawing an offscreen layer.
                if (position <= line.timeMs) return@onDrawWithContent
                val measured = layout
                val needsFeather = feather && position < line.endMs
                val shouldLift = rise && line.words.isNotEmpty() && line.isLifted(position)
                if (feather && glowRoom > 0.dp && LyricSyncLogger.isEnabled()) {
                    val sysNanos = System.nanoTime()
                    val rev = line.revealedChars(position)
                    val lCount = measured?.lineCount ?: -1
                    val l0EndVis = if (measured != null && lCount > 0) measured.getLineEnd(0, visibleEnd = true) else -1
                    val l0EndAll = if (measured != null && lCount > 0) measured.getLineEnd(0, visibleEnd = false) else -1
                    val l1Start = if (measured != null && lCount > 1) measured.getLineStart(1) else -1
                    val stalled = position < line.endMs &&
                        drawLog.lastPos != Long.MIN_VALUE &&
                        (position - drawLog.lastPos) >= 120L &&
                        !drawLog.lastRev.isNaN() &&
                        abs(rev - drawLog.lastRev) < 0.05f
                    val wrapCross = l0EndAll > 0 &&
                        !drawLog.lastRev.isNaN() &&
                        drawLog.lastRev < l0EndAll &&
                        rev >= l0EndAll
                    if (stalled || wrapCross || (sysNanos - drawLog.lastNanos) >= 150_000_000L) {
                        drawLog.lastNanos = sysNanos
                        drawLog.lastPos = position
                        drawLog.lastRev = rev
                        val rev10 = (rev * 10f).roundToInt()
                        val snippet = line.text.take(22).replace('\n', ' ')
                        LyricSyncLogger.log(
                            "DRAW line=\"$snippet\" pos=$position t0=${line.timeMs} end=${line.endMs} rev=${rev10 / 10}.${abs(rev10 % 10)}/${line.text.length} lines=$lCount l0=$l0EndVis/$l0EndAll l1=$l1Start fth=$needsFeather lift=$shouldLift ph=${phase.value}${if (stalled) " STALLED" else ""}"
                        )
                    }
                }
                if (!needsFeather) {
                    if (shouldLift && measured != null) {
                        riseWith(
                            layout = measured,
                            line = line,
                            positionMs = position,
                            inset = glowRoom.toPx(),
                            peak = WORD_RISE.toPx(),
                            growth = growth,
                        ) {
                            this@onDrawWithContent.drawContent()
                        }
                    } else {
                        drawContent()
                    }
                    return@onDrawWithContent
                }
                litLayer.compositingStrategy = LayerCompositingStrategy.Offscreen
                litLayer.record {
                    this@onDrawWithContent.drawContent()
                }
                if (shouldLift && measured != null) {
                    riseWith(
                        layout = measured,
                        line = line,
                        positionMs = position,
                        inset = glowRoom.toPx(),
                        peak = WORD_RISE.toPx(),
                        growth = growth,
                    ) {
                        drawLayer(litLayer)
                    }
                } else {
                    drawLayer(litLayer)
                }
            }
        }
        .then(room)
        .then(sweep)

    val resolvedStyle = LocalTextStyle.current.merge(style)
    val right = alignsRight(line.text, alignEnd, laneLocked)
    Box(
        modifier.lyricParticles(layout, translationProgress, glowRoom, contentAlpha),
        contentAlignment = if (right) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft,
    ) {
        BasicText(
            text = line.text,
            style = resolvedStyle,
            color = ColorProducer {
                color.copy(alpha = (color.alpha * contentAlpha() * dimAlpha()).coerceIn(0f, 1f))
            },
            maxLines = maxLines,
            overflow = overflow,
            onTextLayout = { layout = it },
            modifier = glowModifier
                .drawWithContent {
                    // Once fully swept, the lit copy above covers every glyph at full alpha.
                    // Skipping the occluded dim pass halves past-line text rasterization and
                    // avoids double-alpha stacking.
                    if (drawnAt() < line.endMs) {
                        drawContent()
                    }
                }
                .then(riseAgainst(room)),
        )
        BasicText(
            text = line.text,
            style = resolvedStyle,
            color = ColorProducer {
                color.copy(alpha = (color.alpha * contentAlpha()).coerceIn(0f, 1f))
            },
            maxLines = maxLines,
            overflow = overflow,
            // Record the feathered sweep once into an offscreen GraphicsLayer so lifted
            // words and per-character grows only replay the finished layer instead of
            // rerunning DstIn multiple times per frame or erasing neighbour overhangs.
            modifier = litModifier,
        )
    }
}

/**
 * Draws pre-baked half-resolution glow masks behind the held words using
 * fixed-function SrcOver tinting, eliminating live per-frame Gaussian blur and
 * offscreen DstIn passes on mobile GPUs.
 */
@Suppress("LongParameterList")
private fun DrawScope.drawPrebakedGlow(
    layout: TextLayoutResult,
    line: LyricLine,
    positionMs: Long,
    inset: Float,
    peak: Float,
    rise: Boolean,
    baseAlpha: Float,
    bucket: GlowStyleBucket,
    glowTint: ColorFilter,
    growth: CharGrowth,
) {
    val em = layout.layoutInput.style.fontSize.toPx()
    val text = layout.layoutInput.text.text
    val length = text.length
    for (word in line.growingWords) {
        if (positionMs < word.startMs || positionMs > word.restsAtMs) continue
        val span = line.wordSpans[word.index]
        val fall = line.wordFall(word.index, positionMs)
        for (char in span.first..minOf(span.last, length - 1)) {
            val ch = text[char]
            if (ch.isWhitespace()) continue
            val baked = bucket.peek(ch) ?: continue
            word.sampleInto(char - span.first, positionMs, growth)
            if (growth.bloom <= 0.01f) continue
            val letterAlpha = (growth.bloom * baseAlpha).coerceIn(0f, 1f)
            if (letterAlpha <= 0.005f) continue
            val visualLine = layout.getLineForOffset(char)
            val from = layout.xOn(char, visualLine, inset)
            val to = layout.xOn(char + 1, visualLine, inset)
            if (to <= from) continue
            val rowTop = layout.getLineTop(visualLine) + inset
            val bottom = layout.getLineBottom(visualLine) + inset
            val centerX = (from + to) / 2f
            val centerY = (rowTop + bottom) / 2f
            val glyphLeftX = centerX - baked.glyphWidthPx / 2f
            val glyphTopY = layout.getLineBaseline(visualLine) + inset - baked.glyphBaselinePx
            val dx = if (rise) growth.shift * em else 0f
            val dy = if (rise) -growth.rise * peak * fall else 0f
            withTransform({
                if (rise) {
                    translate(left = dx, top = dy)
                    scale(growth.scale, growth.scale, Offset(centerX, centerY))
                }
                translate(left = glyphLeftX - baked.padPx, top = glyphTopY - baked.padPx)
                scale(1f / baked.scale, 1f / baked.scale, Offset.Zero)
            }) {
                drawImage(
                    image = baked.bitmap,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(baked.bitmap.width, baked.bitmap.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(baked.bitmap.width, baked.bitmap.height),
                    alpha = letterAlpha,
                    colorFilter = glowTint,
                    filterQuality = FilterQuality.Low,
                )
            }
        }
    }
}

/**
 * Redraws this row with the word being sung lifted off the line, and the ones
 * behind it settling back down.
 *
 * The line is cut at word boundaries and each piece replayed at its own
 * height, which is what CSS gets for free by making every syllable its own
 * box. Cutting between words rather than inside one means no glyph is ever
 * sliced, and the pieces that are on the floor — which is most of them, most
 * of the time — are one replay between them rather than one each.
 *
 * Costs nothing at all until something is off the floor: a line with no lift
 * on it draws exactly once, the same as it did before any of this.
 */
private fun DrawScope.riseWith(
    layout: TextLayoutResult,
    line: LyricLine,
    positionMs: Long,
    inset: Float,
    peak: Float,
    growth: CharGrowth,
    drawSlice: DrawScope.() -> Unit,
) {
    if (!line.isLifted(positionMs)) {
        drawSlice()
        return
    }
    val em = layout.layoutInput.style.fontSize.toPx()
    for (visualLine in 0 until layout.lineCount) {
        val lineStart = layout.getLineStart(visualLine)
        val lineEnd = layout.getLineEnd(visualLine, visibleEnd = true)
        // The row's own box. Anything standing still is clipped to exactly
        // this: a band opened upwards would take in the bottom of the row
        // above and draw it a second time, and two passes of a half-transparent
        // line do not add up to the same line. That doubled sliver along every
        // row is what read as the lines overlapping.
        val top = layout.getLineTop(visualLine) + inset
        val bottom = layout.getLineBottom(visualLine) + inset
        var at = lineStart
        var edge = layout.getLineLeft(visualLine) + inset
        for (index in line.words.indices) {
            val span = line.wordSpans[index]
            val start = maxOf(span.first, lineStart)
            val end = minOf(span.last + 1, lineEnd)
            if (start >= end) continue
            // Only while it is actually moving. Once the last letter has come to
            // rest the word is back to being an ordinary sung word settling
            // down, and the two agree exactly at the handover — a letter rests
            // at precisely the lift [LyricLine.wordLift] would give it — so the
            // cheaper single slice takes over without a step.
            val held = line.growingAt(index)?.takeIf { positionMs in it.startMs..it.restsAtMs }
            val lift = line.wordLift(index, positionMs)
            // A word with nothing happening to it is left to the flat run,
            // which is the whole of the line for all but a syllable of it.
            if (held == null && lift <= 0.01f) continue
            val from = layout.xOn(start, visualLine, inset)
            val to = layout.xOn(end, visualLine, inset)
            // Nothing to cut. Left where it is rather than stepped over, so the
            // flat run still has it and the row keeps its words.
            if (to <= from) continue
            // Everything between the last risen word and this one is flat, and
            // goes down in a single piece however many words that spans.
            if (start > at) sliceRisen(edge, top, from, bottom, 0f, drawSlice)
            if (held != null) {
                growEach(
                    layout, held, line, positionMs, visualLine,
                    start, end, top, bottom, inset, peak, em, growth, drawSlice,
                )
            } else {
                // Only what is off the floor gets room above the row to be off
                // it in; see [top].
                sliceRisen(from, top - peak, to, bottom, -lift * peak, drawSlice)
            }
            at = end
            edge = to
        }
        if (at < lineEnd) {
            sliceRisen(edge, top, layout.getLineRight(visualLine) + inset, bottom, 0f, drawSlice)
        }
    }
}

/**
 * Redraws one held word a letter at a time, each at its own swell and height.
 *
 * The word is cut between characters rather than between words, so a letter can
 * be scaled about its own centre without the ones either side of it coming
 * along. Each piece is clipped to where its letter is *going* rather than where
 * it sits: a glyph grown about its middle reaches past the box it was laid out
 * in, and clipping to that box would shave both sides off it as it swells.
 *
 * The overlap that buys — a letter's clip reaching a pixel or so into its
 * neighbour's — is why this is only ever run on a word that has earned it. Two
 * copies of a glyph edge a pixel apart is nothing on a letter mid-swell and
 * would be an obvious double image across a whole line.
 */
@Suppress("LongParameterList")
private fun DrawScope.growEach(
    layout: TextLayoutResult,
    word: GrowingWord,
    line: LyricLine,
    positionMs: Long,
    visualLine: Int,
    start: Int,
    end: Int,
    top: Float,
    bottom: Float,
    inset: Float,
    peak: Float,
    em: Float,
    growth: CharGrowth,
    drawSlice: DrawScope.() -> Unit,
) {
    // The settle is shared with every other word: a letter comes to rest at the
    // same small lift, and then goes down with the rest of the line.
    val fall = line.wordFall(word.index, positionMs)
    val first = line.wordSpans[word.index].first
    // Room to swell into, above the row rather than inside it. The pivot stays
    // on the row's own middle: scaling about the middle of the *band* would
    // walk every letter downwards as it grew.
    val ceiling = top - peak * GROW_HEADROOM
    val middle = (top + bottom) / 2f
    for (char in start until end) {
        word.sampleInto(char - first, positionMs, growth)
        val from = layout.xOn(char, visualLine, inset)
        val to = layout.xOn(char + 1, visualLine, inset)
        if (to <= from) continue
        val dx = growth.shift * em
        val dy = -growth.rise * peak * fall
        val overhang = (to - from) * (growth.scale - 1f) / 2f
        clipShiftedDown(
            left = from - overhang + dx,
            top = ceiling,
            right = to + overhang + dx,
            bottom = bottom,
            dy = dy,
        ) {
            translate(left = dx) {
                scale(growth.scale, growth.scale, Offset((from + to) / 2f, middle)) {
                    drawSlice()
                }
            }
        }
    }
}

/**
 * Where an offset sits horizontally *on the row it was cut out of*.
 *
 * [TextLayoutResult.getHorizontalPosition] answers for the row the offset
 * itself belongs to — and the offset one past the last character of a wrapped
 * row belongs to the next row, so asking where a word that runs up to a wrap
 * *ends* gives a position at the far left, one row down. A slice cut between
 * there and the word's start is empty, and the walk then treats the row as
 * finished: everything from that word to the end of the row is never drawn.
 *
 * Whole rows disappeared that way, and Japanese lines disappeared most, because
 * Apple's word spans there are whole phrases and reach a wrap on their own where
 * an English word rarely does.
 */
/**
 * Where a character offset sits across a visual line, in pixels.
 *
 * For RTL paragraphs the first character of a visual line is at the right
 * edge and the last is at the left — this function respects that so callers
 * (horizontalAt, sweepTo) get correct clip boundaries regardless of text
 * direction.  Interior offsets delegate to Compose's own cursor-position
 * calculation which already handles direction; only the two boundary cases
 * need special handling because getLineLeft / getLineRight return physical
 * bounding-box edges (always left ≤ right), not paragraph-direction edges.
 */
private fun TextLayoutResult.xOn(offset: Int, visualLine: Int, inset: Float): Float {
    val lineStart = getLineStart(visualLine)
    val lineEndVisible = getLineEnd(visualLine, visibleEnd = true)
    val lineLeft = getLineLeft(visualLine) + inset
    val lineRight = getLineRight(visualLine) + inset

    val rtl = getParagraphDirection(lineStart.coerceIn(0, (layoutInput.text.length - 1).coerceAtLeast(0))) ==
              androidx.compose.ui.text.style.ResolvedTextDirection.Rtl

    return when {
        offset <= lineStart -> if (rtl) lineRight else lineLeft
        offset >= lineEndVisible -> if (rtl) lineLeft else lineRight
        // The inset belongs on every answer, not just the two edges: the rows
        // are drawn [inset] in from the layout's origin, and an interior cut
        // without it lands that far left of the glyph boundary — the lifted
        // and swelling slices then sliced letters in half.
        else -> (getHorizontalPosition(offset, usePrimaryDirection = true) + inset)
            .coerceIn(lineLeft, lineRight)
    }
}

/** One piece of a line, clipped to its own width and drawn at its own height. */
private fun DrawScope.sliceRisen(
    from: Float,
    top: Float,
    to: Float,
    bottom: Float,
    dy: Float,
    drawSlice: DrawScope.() -> Unit,
) {
    if (to <= from) return
    clipShiftedDown(left = from, top = top, right = to, bottom = bottom, dy = dy) {
        drawSlice()
    }
}

/**
 * Where a fractional character index sits across a visual line, in pixels.
 *
 * Inside a timed piece — a syllable, or a word nobody split — that sits whole
 * on this row, the index is read as a share of the piece and laid across its
 * width. Read letter by letter instead, the edge crossed a "w" in the same time
 * as an "i": it sped up and slowed down inside every word, a wobble that a held
 * note made plain. am-lyrics wipes each syllable across its box at a constant
 * rate, and this is the same thing.
 */
private fun horizontalAt(
    layout: TextLayoutResult,
    chars: Float,
    visualLine: Int,
    spans: List<IntRange>,
): Float {
    val lineStart = layout.getLineStart(visualLine)
    val lineEndVisible = layout.getLineEnd(visualLine, visibleEnd = true)
    // Use the *all* end (including trailing whitespace/punctuation) for the
    // boundary check — visibleEnd can exclude chars that sit at the physical
    // edge of an RTL line and would cause xOn to resolve to the next visual
    // line instead of the current one's far edge.
    val lineEndAll = layout.getLineEnd(visualLine, visibleEnd = false)
    val word = spans.firstOrNull { chars >= it.first && chars < it.last + 1 }
    if (word != null && word.first >= lineStart && word.last + 1 <= lineEndVisible) {
        val from = layout.xOn(word.first, visualLine, 0f)
        val to = layout.xOn(word.last + 1, visualLine, 0f)
        return from + (to - from) * (chars - word.first) / (word.last + 1 - word.first)
    }
    // A word broken over a wrap, or the space between two words: letter by
    // letter, which is all a single space or a half-word needs.
    val index = chars.toInt().coerceIn(lineStart, lineEndAll)
    // Row-aware at both ends: on the last character of a wrapped row the next
    // position belongs to the row below, and read straight it puts the edge
    // back at the left margin — the highlight jumped backwards a letter before
    // every wrap.  Guard against that by checking whether index+1 would land
    // on the next visual line; if so, clamp to this line's far edge instead.
    val here = layout.xOn(index, visualLine, 0f)
    val rawNext = index + 1
    val textLen = layout.layoutInput.text.length
    val spills: Boolean = layout.getLineForOffset(rawNext.coerceIn(0, textLen)) != visualLine
    val next: Float = if (spills) {
        // Spilled to the next visual line: use this line's far edge as the
        // interpolation target.  For RTL that is getLineLeft; for LTR it is
        // getLineRight.  The fallback below (xOn with coerceAtMost(lineEnd))
        // would return the wrong side for RTL.
        if (rawNext > lineEndVisible) {
            // At or past the visible end: use the all-end edge.
            val rtl = layout.getParagraphDirection(
                lineStart.coerceIn(0, (textLen - 1).coerceAtLeast(0))
            ) == androidx.compose.ui.text.style.ResolvedTextDirection.Rtl
            val farLeft = layout.getLineLeft(visualLine)
            val farRight = layout.getLineRight(visualLine)
            // For RTL, the "far" edge in character order is getLineLeft;
            // for LTR it is getLineRight.  We detect by comparing the two:
            if (rtl) farLeft else farRight
        } else {
            layout.xOn(rawNext.coerceAtMost(lineEndVisible), visualLine, 0f)
        }
    } else {
        layout.xOn(rawNext, visualLine, 0f)
    }
    return here + (next - here) * (chars - index)
}

/**
 * Draws this text clipped to its first [revealedChars] characters.
 *
 * Wrapped lines are handled a visual line at a time: the ones already passed
 * are drawn whole, the one holding the boundary is cut at it, and the rest are
 * left to the dim copy. Within a word the cut moves across the word's width
 * at a steady rate — see [horizontalAt] — rather than jumping a letter at a
 * time. [spans] are the line's timed pieces, [LyricLine.sweepSpans]; empty, the
 * cut goes letter by letter.
 *
 * The boundary itself is then feathered across a font-proportional wavefront
 * ([WIPE_FEATHER_EM]) with cosine-eased stops ([SWEEP_FEATHER_STOPS]) rather
 * than left as the cut, which needs the caller to give this an offscreen layer
 * to erase into — see [SweptLyricLine]. Only the line actually being sung
 * carries one; everywhere else the boundary is at one end of the text or the
 * other and there is nothing to soften.
 */
private fun ContentDrawScope.sweepTo(
    layout: TextLayoutResult,
    revealedChars: Float,
    spans: List<IntRange>,
    feather: Boolean,
) {
    if (revealedChars <= 0f) return
    val textLen = layout.layoutInput.text.length
    if (revealedChars >= textLen) {
        drawContent()
        return
    }
    // Derive RTL from the layout's own resolved paragraph direction, not from
    // text heuristics.  This keeps geometry in lock-step with how Compose
    // actually laid out the glyphs — critical when a translation line (Hebrew)
    // sits under an English lead and both get different text-analysis results.
    val offset = layout.getLineStart(0).coerceIn(0, (layout.layoutInput.text.length - 1).coerceAtLeast(0))
    val rtl = layout.getParagraphDirection(offset) == androidx.compose.ui.text.style.ResolvedTextDirection.Rtl
    val dir = if (rtl) -1f else 1f
    val em = layout.layoutInput.style.fontSize.toPx()
    val bandW = WIPE_FEATHER_EM * em
    val leadPx = bandW * WIPE_FEATHER_LEAD_FRACTION
    val trailPx = bandW * WIPE_FEATHER_TRAIL_FRACTION
    val edgeRampPx = WIPE_EDGE_RAMP_EM * em

    for (visualLine in 0 until layout.lineCount) {
        val lineStart = layout.getLineStart(visualLine)
        val lineEndAll = layout.getLineEnd(visualLine, visibleEnd = false)

        // Lines whose character-range start is past the sweep boundary have
        // nothing lit; lines after that too.  Use `>` (not `>=`) so a line
        // whose *first* char is exactly at the boundary still gets drawn —
        // it is the boundary line and must show the feather edge.
        if (revealedChars <= lineStart) return

        val cut = revealedChars < lineEndAll
        val charPos = if (cut) {
            horizontalAt(layout, revealedChars, visualLine, spans)
        } else {
            // The sweep has passed this entire visual line.  Its boundary is
            // the *far* edge: right edge for RTL (lineLeft), left edge for LTR.
            if (rtl) layout.getLineLeft(visualLine) else layout.getLineRight(visualLine)
        }

        val lineLeft = layout.getLineLeft(visualLine)
        val lineRight = layout.getLineRight(visualLine)

        // Clamp the sweep boundary so the clip rect is always valid and never
        // inverted near the line ends.  For RTL the revealed prefix [0,k) must
        // occupy [x(k), lineRight], with x(k) clamped inside [lineLeft, lineRight].
        val safeCharPos = charPos.coerceIn(lineLeft, lineRight)

        // Constant-width wavefront spanning [trailPx] behind and [leadPx] ahead
        // of [safeCharPos], smoothly ramped at row edges so the first letter
        // never pops in half-lit and the last letter finishes already solid
        // white with no wrap snap or narrow razor edge on short words.
        val applyFeather = feather && cut && bandW >= 0.5f
        val gradientStartX: Float
        val gradientEndX: Float
        val lead: Float
        if (applyFeather) {
            val lineWidth = (lineRight - lineLeft).coerceAtLeast(0f)
            val rampPx = minOf(edgeRampPx, lineWidth * 0.5f).coerceAtLeast(1f)
            val distFromStart = if (rtl) lineRight - safeCharPos else safeCharPos - lineLeft
            val distToEnd = if (rtl) safeCharPos - lineLeft else lineRight - safeCharPos
            val enter = (distFromStart / rampPx).coerceIn(0f, 1f)
            val exit = (distToEnd / rampPx).coerceIn(0f, 1f)
            gradientStartX = safeCharPos + dir * (-trailPx * exit - leadPx * (1f - enter))
            gradientEndX = gradientStartX + dir * bandW
            lead = gradientEndX.coerceIn(lineLeft, lineRight)
        } else {
            gradientStartX = safeCharPos
            gradientEndX = safeCharPos
            lead = safeCharPos
        }

        // For RTL lines the sweep fills right-to-left: clip from the line's
        // right edge down to the feather's leading edge.  For LTR it fills
        // left-to-right as before.
        val (clipLeft, clipRight) = if (rtl) {
            lead to lineRight
        } else {
            lineLeft to lead
        }

        // Guard: an empty or inverted clip is a no-op; skip it cleanly.
        if (clipLeft >= clipRight) continue

        val top = layout.getLineTop(visualLine)
        val bottom = layout.getLineBottom(visualLine)
        clipRect(
            left = clipLeft,
            top = top,
            right = clipRight,
            bottom = bottom,
        ) {
            this@sweepTo.drawContent()
        }

        // Only the visual line holding the boundary has an edge to soften; a
        // line revealed to its end runs into the wrap, which is not an edge.
        if (!applyFeather) continue

        // Scoped to this line's band so the mask cannot reach the lines above
        // and below it: DstIn erases whatever the source does not cover, and
        // outside the clip there is no source at all, so they are left alone.
        // Within it the brush clamps — opaque up to gradientStartX, softly
        // cosine-eased across bandW, gone past gradientEndX.
        clipRect(top = top, bottom = bottom) {
            drawRect(
                brush = Brush.horizontalGradient(
                    *SWEEP_FEATHER_STOPS,
                    startX = gradientStartX,
                    endX = gradientEndX,
                ),
                blendMode = BlendMode.DstIn,
            )
        }
    }
}

/**
 * The translate control, sized and lit like every other disc in the player —
 * see [CircleGlyph]. Its own composable rather than a [CircleGlyph] call
 * because it has a fourth state the others do not: a request in flight, which
 * takes the icon's place rather than sitting beside it.
 */
@Composable
internal fun TranslationToggleButton(
    state: LyricsTranslationUiState,
    showingTranslation: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val active = showingTranslation || state is LyricsTranslationUiState.Loading
    val chrome = LocalPlayerChrome.current
    val tint = when {
        !enabled || state is LyricsTranslationUiState.SameLanguage -> chromeWhite(0.42f)
        active -> Color.White.copy(alpha = if (chrome) CHROME_FULL_ALPHA else 1f)
        else -> chromeWhite(0.78f)
    }
    val discAlpha by animateFloatAsState(
        targetValue = if (active) 0.34f else 0.18f,
        label = "translateDisc",
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .additiveChrome(chrome)
            .background(Color.White.copy(alpha = discAlpha))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (state is LyricsTranslationUiState.Loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = tint,
                strokeWidth = 1.7.dp,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = stringResource(
                    if (showingTranslation) Res.string.show_original_lyrics
                    else Res.string.translate_lyrics,
                ),
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

/** The left-hand companion to [TranslationToggleButton], producing Latin script. */
@Composable
internal fun RomanizationToggleButton(
    state: LyricsTranslationUiState,
    showingRomanization: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val active = showingRomanization || state is LyricsTranslationUiState.Loading
    val chrome = LocalPlayerChrome.current
    val tint = when {
        !enabled || state is LyricsTranslationUiState.SameLanguage -> chromeWhite(0.42f)
        active -> Color.White.copy(alpha = if (chrome) CHROME_FULL_ALPHA else 1f)
        else -> chromeWhite(0.78f)
    }
    val discAlpha by animateFloatAsState(
        targetValue = if (active) 0.34f else 0.18f,
        label = "romanizeDisc",
    )
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .additiveChrome(chrome)
            .background(Color.White.copy(alpha = discAlpha))
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (state is LyricsTranslationUiState.Loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = tint,
                strokeWidth = 1.7.dp,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Language,
                contentDescription = stringResource(
                    if (showingRomanization) Res.string.show_original_lyrics
                    else Res.string.romanize_lyrics,
                ),
                tint = tint,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

/**
 * A short text-material transition: the list and its playback clock stay in
 * place while a field of tiny glyph-like particles resolves into the new text.
 * Only the dedicated Canvas drawing moves, so changing language never causes a
 * second scroll, a blank frame, or a new lyrics timeline. The app's Reduce
 * animation preference collapses the whole response to an immediate swap.
 */
@Composable
internal fun LyricsTranslationMotion(
    trigger: Int,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (State<Float>?) -> Unit,
) {
    val progress = remember { Animatable(1f) }
    val foreground = rememberIsForeground()
    // Reopening the panel or returning from the background must not replay a
    // previous toggle. A new toggle cancels the previous effect automatically.
    var consumedTrigger by remember { mutableIntStateOf(trigger) }
    LaunchedEffect(trigger, reduceMotion, foreground) {
        val changed = trigger != consumedTrigger
        consumedTrigger = trigger
        if (!changed || trigger <= 0 || reduceMotion || !foreground) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = TRANSLATION_MOTION_MS, easing = LinearEasing),
            )
        }
    }

    Box(modifier = modifier) {
        // Keep the lyrics subtree completely outside the animation clock. In
        // particular, do not read progress in composition or apply a clipping
        // layer here: the panel's active line deliberately scales beyond its
        // measured bounds and its glow uses unbounded blur.
        content(progress.asState().takeIf { !reduceMotion && foreground && trigger > 0 })
    }
}

/** Glyph positions are cached at layout time; the shared clock is draw-only. */
private fun Modifier.lyricParticles(
    layout: TextLayoutResult?,
    progress: State<Float>?,
    room: Dp,
    alphaMultiplier: () -> Float = { 1f },
): Modifier {
    if (layout == null || progress == null) return this
    return drawWithCache {
        val text = layout.layoutInput.text.text
        val candidates = text.indices.filter { text[it].isLetterOrDigit() }
        val random = Random(text.hashCode())
        val inset = room.toPx()
        val particles = candidates.shuffled(random).take(PARTICLES_PER_VOICE).map { index ->
            val glyph = layout.getBoundingBox(index)
            TranslationParticle(
                anchor = glyph.center + Offset(inset, inset),
                drift = Offset((random.nextFloat() - 0.5f) * 12.dp.toPx(),
                    -(5f + random.nextFloat() * 11f).dp.toPx()),
                radius = (0.65f + random.nextFloat() * 0.65f).dp.toPx(),
                delay = 0.16f * index / text.length.coerceAtLeast(1),
            )
        }
        onDrawWithContent {
            drawContent()
            val value = progress.value
            val rowAlpha = alphaMultiplier().coerceIn(0f, 1f)
            if (value > 0f && value < 1f && rowAlpha > 0.001f) {
                particles.forEach { particle ->
                    val t = ((value - particle.delay) / 0.84f).coerceIn(0f, 1f)
                    val envelope = sin(PI * t).toFloat()
                    val ease = 1f - (1f - t) * (1f - t)
                    val center = particle.anchor + Offset(
                        particle.drift.x * ease,
                        particle.drift.y * ease + 3.dp.toPx() * t * t,
                    )
                    // Two inexpensive circles give a soft halo without another
                    // blur layer; opacity rises and falls without a flash.
                    drawCircle(Color.White, particle.radius * 2.7f, center, alpha = envelope * 0.07f * rowAlpha)
                    drawCircle(Color.White, particle.radius, center, alpha = envelope * 0.58f * rowAlpha)
                }
            }
        }
    }
}

/**
 * Stands in for the lyrics while the lookup is still out.
 *
 * Without it the panel had one empty state doing two jobs: a lookup that had
 * come back with nothing and a lookup that had not come back yet both said "No
 * lyrics for this track", so every track was declared to have none for as long
 * as it took to find out that it did.
 */
@Composable
private fun LyricsSkeleton(modifier: Modifier = Modifier) {
    val sweep = rememberInfiniteTransition(label = "lyricsSkeleton").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(SKELETON_PERIOD_MS, easing = LinearEasing),
        ),
        label = "sweep",
    )
    BoxWithConstraints(
        // No gutter of its own: the list this stands in for bleeds out to the
        // panel's full width and puts the gutter back as content padding, so
        // the words land level with the panel's own edge and so does this.
        modifier.padding(top = 40.dp),
    ) {
        // Every bar sweeps against the width of the column rather than its own,
        // so one band crosses the whole page. Measured per bar, a short row
        // lights end to end in the time a long one takes to get halfway, and
        // the block reads as a row of separate things loading separately.
        val column = maxWidth
        Column(verticalArrangement = Arrangement.spacedBy(SKELETON_BLOCK_GAP)) {
            SKELETON_BLOCKS.forEach { rows ->
                Column(verticalArrangement = Arrangement.spacedBy(SKELETON_LEADING)) {
                    rows.forEach { fraction ->
                        Box(
                            Modifier
                                .fillMaxWidth(fraction)
                                .height(SKELETON_BAR)
                                .clip(RoundedCornerShape(4.dp))
                                // Read in the draw block, not the body: a
                                // pageful of these would otherwise recompose on
                                // every frame, and all any of them needs per
                                // frame is a fresh gradient.
                                .drawWithCache {
                                    val full = column.toPx()
                                    val band = full * 0.45f
                                    val startX = -band + sweep.value * (full + band * 2)
                                    val brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = 0.10f),
                                            Color.White.copy(alpha = 0.26f),
                                            Color.White.copy(alpha = 0.10f),
                                        ),
                                        startX = startX,
                                        endX = startX + band,
                                    )
                                    onDrawBehind { drawRect(brush) }
                                },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shared phone-panel gesture: moving forward through content hides the half
 * player, while reversing brings it back. Only direct finger input counts, so
 * the lyrics auto-follow and the queue's current-track jump cannot move chrome.
 */
@Composable
internal fun rememberPlayerControlsOnScroll(
    enabled: Boolean = true,
    onReveal: () -> Unit,
    onHide: () -> Unit,
): NestedScrollConnection {
    val controlsSlopPx = with(LocalDensity.current) { CONTROLS_SCROLL_SLOP.toPx() }
    val revealControls by rememberUpdatedState(onReveal)
    val hideControls by rememberUpdatedState(onHide)
    return remember(enabled, controlsSlopPx) {
        object : NestedScrollConnection {
            private var travel = 0f

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (enabled && source == NestedScrollSource.UserInput && available.y != 0f) {
                    if (travel != 0f && (travel > 0f) != (available.y > 0f)) travel = 0f
                    travel += available.y
                    // Finger travelling up is the list going forward.
                    if (travel <= -controlsSlopPx) {
                        travel = 0f
                        hideControls()
                    } else if (travel >= controlsSlopPx) {
                        travel = 0f
                        revealControls()
                    }
                }
                return Offset.Zero
            }
        }
    }
}

internal val LYRICS_TOP_EDGE_FADE = 72.dp
internal val LYRICS_TOP_EDGE_CLEAR = 24.dp
internal val LYRICS_TOP_MASK_HEIGHT = 28.dp
internal val LYRICS_BOTTOM_CONTROLS_CLEARANCE = 28.dp
internal val LYRICS_BOTTOM_CONTROLS_FADE = 24.dp
private val LYRICS_BOTTOM_EDGE_FADE = 64.dp
internal const val TOP_FADE_MIN_ALPHA = 0.01f

private val LYRICS_TOP_MASK_STOPS: Array<Pair<Float, Color>> = Array(FADE_CURVE_STOPS + 1) { i ->
    val t = i / FADE_CURVE_STOPS.toFloat()
    t to Color.Black.copy(alpha = smootherStep(t))
}

private val LYRICS_BOTTOM_MASK_STOPS: Array<Pair<Float, Color>> = Array(FADE_CURVE_STOPS + 1) { i ->
    val t = i / FADE_CURVE_STOPS.toFloat()
    t to Color.Black.copy(alpha = smootherStep(1f - t))
}

/**
 * Computes a smooth `[0f, 1f]` edge-attenuation factor for a single row from
 * its visual position in the viewport, avoiding full-screen offscreen layers
 * and per-frame `saveLayer` render-pass breaks on tile-based mobile GPUs.
 */
internal fun lyricRowEdgeAlpha(
    itemTopPx: Float,
    itemSizePx: Float,
    viewportHeightPx: Float,
    topFadePx: Float,
    bottomFadePx: Float,
    topClearPx: Float = 0f,
): Float {
    if (viewportHeightPx <= 0f || itemSizePx <= 0f) return 1f
    val itemBottomPx = itemTopPx + itemSizePx
    val safeTopClear = topClearPx.coerceAtLeast(0f)
    val topSpan = minOf(itemSizePx, topFadePx)
    val topAlpha = if (itemTopPx >= safeTopClear || topSpan <= 0f) {
        1f
    } else {
        smootherStep(((itemBottomPx - safeTopClear) / topSpan).coerceIn(0f, 1f))
    }
    val bottomSpan = minOf(itemSizePx, bottomFadePx)
    val bottomAlpha = if (itemBottomPx <= viewportHeightPx || bottomSpan <= 0f) {
        1f
    } else {
        smootherStep(((viewportHeightPx - itemTopPx) / bottomSpan).coerceIn(0f, 1f))
    }
    return topAlpha * bottomAlpha
}

private fun LazyListLayoutInfo.findVisibleItem(index: Int): LazyListItemInfo? {
    val items = visibleItemsInfo
    for (i in items.indices) {
        val item = items[i]
        if (item.index == index) return item
    }
    return null
}

internal fun isRowVisibleInTopFadeMask(
    itemTopPx: Float,
    itemSizePx: Float,
    viewportHeightPx: Float,
    topMaskPx: Float,
    topFadePx: Float,
    bottomFadePx: Float,
    topClearPx: Float,
    glowRoomPx: Float,
): Boolean {
    if (viewportHeightPx <= 0f || topMaskPx <= 0f || itemSizePx <= 0f) return false
    val contentTriggerY = (topMaskPx - glowRoomPx).coerceAtLeast(0f)
    if (itemTopPx >= contentTriggerY) return false
    val itemBottomPx = itemTopPx + itemSizePx
    if (itemBottomPx <= 0f) return false
    return lyricRowEdgeAlpha(
        itemTopPx = itemTopPx,
        itemSizePx = itemSizePx,
        viewportHeightPx = viewportHeightPx,
        topFadePx = topFadePx,
        bottomFadePx = bottomFadePx,
        topClearPx = topClearPx,
    ) > TOP_FADE_MIN_ALPHA
}

private fun Modifier.lyricRowTopFadeMask(
    index: Int,
    listState: LazyListState,
    topMaskEndPx: Float,
    topFadePx: Float,
    bottomFadePx: Float,
    topClearPx: Float,
    staggerYProvider: () -> Float = { 0f },
): Modifier = drawWithCache {
    val widthPx = size.width
    val heightPx = size.height
    val maskEndPx = topMaskEndPx.roundToInt().toFloat().coerceAtLeast(0f)
    val glowRoomPx = GLOW_ROOM.toPx()
    val paint = Paint()

    onDrawWithContent {
        if (maskEndPx <= 0f || widthPx <= 0f || heightPx <= 0f) {
            drawContent()
            return@onDrawWithContent
        }
        val layoutInfo = listState.layoutInfo
        val item = layoutInfo.findVisibleItem(index)
        if (item == null) {
            drawContent()
            return@onDrawWithContent
        }
        val itemTopPx = (item.offset - layoutInfo.viewportStartOffset).toFloat()
        val staggerY = staggerYProvider()
        val visualTopPx = itemTopPx + staggerY
        val localMaskTop = -itemTopPx
        val localMaskBottom = maskEndPx - itemTopPx
        val drawMinY = minOf(0f, staggerY)
        val drawMaxY = maxOf(heightPx, heightPx + staggerY)
        if (!isRowVisibleInTopFadeMask(
                itemTopPx = visualTopPx,
                itemSizePx = item.size.toFloat(),
                viewportHeightPx = layoutInfo.viewportSize.height.toFloat(),
                topMaskPx = maskEndPx,
                topFadePx = topFadePx,
                bottomFadePx = bottomFadePx,
                topClearPx = topClearPx,
                glowRoomPx = glowRoomPx,
            )
        ) {
            drawContent()
            return@onDrawWithContent
        }
        val bandTop = localMaskTop.coerceAtLeast(drawMinY)
        val bandBottom = localMaskBottom.coerceAtMost(drawMaxY)
        if (bandBottom <= bandTop) {
            if (drawMaxY > localMaskBottom) {
                drawContent()
            }
            return@onDrawWithContent
        }
        if (drawMaxY > bandBottom) {
            clipRect(left = 0f, top = bandBottom, right = widthPx, bottom = drawMaxY) {
                this@onDrawWithContent.drawContent()
            }
        }
        val topBrush = Brush.verticalGradient(
            *LYRICS_TOP_MASK_STOPS,
            startY = localMaskTop,
            endY = localMaskBottom,
        )
        clipRect(left = 0f, top = bandTop, right = widthPx, bottom = bandBottom) {
            drawContext.canvas.withSaveLayer(Rect(0f, bandTop, widthPx, bandBottom), paint) {
                this@onDrawWithContent.drawContent()
                drawRect(
                    brush = topBrush,
                    topLeft = Offset(0f, bandTop),
                    size = Size(widthPx, bandBottom - bandTop),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}

private fun Modifier.lyricRowBottomFadeMask(
    index: Int,
    listState: LazyListState,
    bottomClearancePxProvider: () -> Float,
    bottomFadeBandPx: Float,
    staggerYProvider: () -> Float = { 0f },
): Modifier = drawWithCache {
    val widthPx = size.width
    val heightPx = size.height
    val paint = Paint()

    onDrawWithContent {
        val clearancePx = bottomClearancePxProvider()
        if (clearancePx <= 0.5f || bottomFadeBandPx <= 0f || widthPx <= 0f || heightPx <= 0f) {
            drawContent()
            return@onDrawWithContent
        }
        val layoutInfo = listState.layoutInfo
        val item = layoutInfo.findVisibleItem(index)
        if (item == null) {
            drawContent()
            return@onDrawWithContent
        }
        val viewportHeight = layoutInfo.viewportSize.height.toFloat()
        if (viewportHeight <= 0f) {
            drawContent()
            return@onDrawWithContent
        }
        val maskEndPx = (viewportHeight - clearancePx).coerceAtLeast(0f)
        val maskStartPx = (maskEndPx - bottomFadeBandPx).coerceAtLeast(0f)
        val itemTopPx = (item.offset - layoutInfo.viewportStartOffset).toFloat()
        val staggerY = staggerYProvider()
        val localMaskStart = maskStartPx - itemTopPx
        val localMaskEnd = maskEndPx - itemTopPx
        val drawMinY = minOf(0f, staggerY)
        val drawMaxY = maxOf(heightPx, heightPx + staggerY)
        if (drawMaxY <= localMaskStart) {
            drawContent()
            return@onDrawWithContent
        }
        if (drawMinY >= localMaskEnd) {
            return@onDrawWithContent
        }
        val bandTop = localMaskStart.coerceAtLeast(drawMinY)
        val bandBottom = localMaskEnd.coerceAtMost(drawMaxY)
        if (bandBottom <= bandTop) {
            if (drawMinY < localMaskStart) {
                drawContent()
            }
            return@onDrawWithContent
        }
        if (bandTop > drawMinY) {
            clipRect(left = 0f, top = drawMinY, right = widthPx, bottom = bandTop) {
                this@onDrawWithContent.drawContent()
            }
        }
        val bottomBrush = Brush.verticalGradient(
            *LYRICS_BOTTOM_MASK_STOPS,
            startY = localMaskStart,
            endY = localMaskEnd,
        )
        clipRect(left = 0f, top = bandTop, right = widthPx, bottom = bandBottom) {
            drawContext.canvas.withSaveLayer(Rect(0f, bandTop, widthPx, bandBottom), paint) {
                this@onDrawWithContent.drawContent()
                drawRect(
                    brush = bottomBrush,
                    topLeft = Offset(0f, bandTop),
                    size = Size(widthPx, bandBottom - bandTop),
                    blendMode = BlendMode.DstIn,
                )
            }
        }
    }
}

/**
 * Apple Music's lyrics view: big tight type, the playing line crisp and
 * everything else falling out of focus the further it is from it. Blur needs
 * API 31+, so alpha carries the same hierarchy on older devices.
 *
 * Scrolling by hand clears the blur and suspends the auto-follow, so you can
 * read ahead; a couple of seconds after you stop it snaps back to the song.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LyricsPanel(
    lines: List<LyricLine>,
    /**
     * Romanized or translated copies of [lines], index for index, drawn small
     * under each original line. Null shows the originals alone.
     */
    subLines: List<LyricLine>? = null,
    trackKey: String,
    playhead: LyricPlayhead,
    /** Whether a lookup for this track is still in flight. */
    looking: Boolean,
    isPlaying: Boolean,
    /** False while the panel is retained offscreen solely as a warm layout. */
    active: Boolean = true,
    onSeekToLine: (Long) -> Unit,
    controlsOpen: Boolean,
    onRevealControls: () -> Unit,
    onHideControls: () -> Unit,
    translationProgress: State<Float>? = null,
    /** Reports whether the lyric list is mid-scroll, so the player above it
     * can stand down its own swipe gestures for as long as it is. */
    onScrollingChange: (Boolean) -> Unit = {},
    /** Whether this platform can turn picked lines into a card at all. */
    canPick: Boolean = false,
    /** Whether the reader is choosing lines to put on a share card. */
    picking: Boolean = false,
    /** Which lines are chosen, as indices into [lines]. */
    picked: Set<Int> = emptySet(),
    /** Long-press on a line: start picking, or fold that line into the pick. */
    onPickLine: (Int) -> Unit = {},
    /** Tap while picking: add or drop that line. */
    onTogglePick: (Int) -> Unit = {},
    /**
     * Holds the sung line in the middle of the panel rather than at its top.
     * For the wide layouts — TV, landscape, tablet — where a column of lyrics
     * read from its top edge leaves most of the screen below the words.
     */
    centerFocus: Boolean = false,
    /**
     * Where the sung line's top is held, from the panel's top edge, when it is
     * not centred. Null for the player's own spacing. The lock screen sets it
     * to clear the deep fade it lays over the panel's top.
     */
    focusTop: Dp? = null,
    /** 0..1 fraction of [LYRICS_BOTTOM_CONTROLS_CLEARANCE] reserved above bottom floating toggles. */
    bottomClearanceFraction: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val panelPlaying = isPlaying && active
    val isSynced = remember(lines) { lines.any { it.timeMs > 0L } }
    val hasWordTimings = remember(lines, subLines) { hasAnyWordTimings(lines, subLines) }
    val deadlineSchedule = remember(lines, isSynced, hasWordTimings) {
        if (isSynced && !hasWordTimings) buildLyricDeadlineSchedule(lines) else null
    }
    val clock = rememberLyricClock(
        trackKey = trackKey,
        playhead = playhead,
        isPlaying = isPlaying,
        active = active && isSynced,
        deadlineSchedule = deadlineSchedule,
        logTag = "PANEL",
    )
    val subReveal = rememberSubLyricsReveal(subLines, trackKey)

    // Only a song that actually names a second voice is laid out as one. A
    // single-voice song has every line on the left already, so splitting the
    // panel into lanes for it would just be a narrower panel.
    val duet = remember(lines) { lines.any { it.alignment == LyricAlignment.End } }

    val activeRowsState = remember(lines, isSynced, clock) {
        derivedStateOf {
            if (!isSynced) emptyList() else activeLyricRows(lines, clock.longValue)
        }
    }
    // The earliest unfinished *lead* vocal owns the scroll anchor, so a
    // trailing background echo (`x-bg`) keeps its row highlighted via
    // [activeRowsState] without holding the list back once the next lead line begins.
    val scrollLineState = remember(lines, isSynced, clock) {
        derivedStateOf {
            if (!isSynced) -1 else leadScrollAnchorRow(lines, clock.longValue)
        }
    }
    // Where the panel is heading, which is a beat ahead of where the singing
    // is. Movement that starts on the downbeat arrives after it — the line is
    // already being sung by the time it settles, and you read it late. Started
    // during the run-up instead, the words are under your eye when they land.
    //
    // Kept apart from [scrollLineState] on purpose: this leads, and the sweep must
    // not. Everything lit by the clock still goes through the real one.
    val leadLineState = remember(lines, isSynced, clock) {
        derivedStateOf {
            if (!isSynced) {
                -1
            } else {
                val now = clock.longValue
                leadScrollAnchorRow(lines, now + scrollLead(lines, now))
            }
        }
    }
    // What the stack arranges itself around. The outgoing line starts dimming
    // as the panel leaves it rather than when its last word ends, so the dim,
    // the blur and the movement are one gesture.
    val focusLineState = remember(leadLineState, scrollLineState, panelPlaying) {
        derivedStateOf {
            lyricFocusAnchorLine(
                leadLine = leadLineState.value,
                scrollLine = scrollLineState.value,
                isPlaying = panelPlaying,
            )
        }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress }.collect(onScrollingChange)
    }
    // LayoutInfo changes on every scroll frame. Observe only height here so
    // the entire lyrics list is not recomposed for every scrolling pixel.
    val viewportHeight by remember(listState) {
        derivedStateOf { listState.layoutInfo.viewportSize.height }
    }
    val keepScroll = remember(listState) { keepScrollInList(listState) }
    var browsingByDrag by remember { mutableStateOf(false) }
    // While picking lines, the panel must not auto-scroll — the reader needs
    // the list to stay put so they can tap the lines they want.
    val browsing = browsingByDrag || picking
    // When paused, browsingByDrag stays set (no auto-follow snap-back), so
    // suppress blur only during active scrolling or line picking.
    val blurBrowsingState = remember(listState, panelPlaying, browsingByDrag, picking) {
        derivedStateOf {
            lyricBlurSuppressed(
                isPlaying = panelPlaying,
                browsingByDrag = browsingByDrag,
                isScrollInProgress = listState.isScrollInProgress,
                picking = picking,
            )
        }
    }
    val onBottomHalfTap: () -> Unit = {
        // A pick has the whole panel to itself: the controls that a tap down
        // there would pull back in are the player's transport, and it must not
        // surface under somebody who is choosing lines.
        if (!picking && !listState.isScrollInProgress) {
            onRevealControls()
        }
    }

    val reduceDynamicBlur by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val lyricsBlur by PlayerSettings.lyricsBlur.collectAsStateWithLifecycle()
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()

    val glowing = !reduceAnimation && !reduceDynamicBlur && lyricsBlur
    val blurEnabled = renderEffectBlurSupported && !reduceDynamicBlur && lyricsBlur
    val textMeasurer = rememberTextMeasurer()
    val glowCache = remember(trackKey) { LyricGlowCache() }
    val edgeDensity = LocalDensity.current
    val blurCache = remember(edgeDensity.density) { LyricBlurCache(edgeDensity.density) }
    val topEdgeFadePx = with(edgeDensity) { LYRICS_TOP_EDGE_FADE.toPx() }
    val topEdgeClearPx = with(edgeDensity) { LYRICS_TOP_EDGE_CLEAR.toPx() }
    val bottomEdgeFadePx = with(edgeDensity) { LYRICS_BOTTOM_EDGE_FADE.toPx() }
    val bottomControlsClearancePx = with(edgeDensity) { LYRICS_BOTTOM_CONTROLS_CLEARANCE.toPx() }
    val bottomControlsFadePx = with(edgeDensity) { LYRICS_BOTTOM_CONTROLS_FADE.toPx() }
    val bottomClearancePxProvider: () -> Float = {
        bottomClearanceFraction().coerceIn(0f, 1f) * bottomControlsClearancePx
    }
    val bottomEdgeFadePxProvider: () -> Float = {
        bottomEdgeFadePx * (1f - bottomClearanceFraction().coerceIn(0f, 1f))
    }
    val maxStaggerPx = with(edgeDensity) { MAX_STAGGER_DELTA.toPx() }
    val topMaskEndPx = with(edgeDensity) { LYRICS_TOP_MASK_HEIGHT.toPx() }

    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                // Suspends the panel's own following, and nothing more. Which
                // way the drag is going is what decides the controls now — see
                // [controlsOnScroll] — and hiding here as well meant a
                // scroll *up*, the gesture that is supposed to bring them back,
                // put them away first and then returned them.
                browsingByDrag = true
            }
        }
    }

    // Reading on hides the player; coming back up brings it out again.
    //
    // The direction is taken from the drag itself rather than from where the
    // list ends up, so it answers on the gesture rather than after it. Deltas
    // arrive a couple of pixels at a time, so they are accumulated and the
    // total is what crosses [CONTROLS_SCROLL_SLOP] — and the total resets the
    // moment the finger changes its mind, so a scroll that wanders does not
    // bank its way to the wrong answer.
    //
    // [NestedScrollSource.UserInput] is the whole guard against the panel
    // hiding the controls by itself: this list scrolls on its own every time a
    // line lands, and that is not somebody reading on.
    val controlsOnScroll = rememberPlayerControlsOnScroll(
        onReveal = { if (!picking) onRevealControls() },
        onHide = onHideControls,
    )

    val activeOnScreen by remember(listState, focusLineState) {
        derivedStateOf {
            val target = focusLineState.value
            listState.layoutInfo.visibleItemsInfo.any { it.index == target }
        }
    }
    // Paused, there is no song to follow back to, so a hand scroll should sit
    // wherever it was left rather than snapping back on these timers.
    LaunchedEffect(browsingByDrag, activeOnScreen, listState.isScrollInProgress, panelPlaying) {
        if (panelPlaying && browsingByDrag && activeOnScreen && !listState.isScrollInProgress) {
            delay(600)
            browsingByDrag = false
        }
    }

    LaunchedEffect(browsingByDrag, listState.isScrollInProgress, panelPlaying) {
        if (panelPlaying && browsingByDrag && !listState.isScrollInProgress) {
            delay(5_000)
            browsingByDrag = false
        }
    }

    // The panel's own journey, published so each row can work out how far
    // behind it should be running. Held as a plain value plus a frame clock
    // rather than an animation per row: sixty rows each with their own
    // Animatable is sixty animations to start and stop on every handover.
    val runState = remember(lines) { mutableStateOf(ScrollRun(0, 0f, LYRIC_SETTLE_MS)) }
    val since = remember(lines) { mutableFloatStateOf(0f) }
    LaunchedEffect(lines) {
        snapshotFlow { runState.value }.collectLatest { currentRun ->
            if (currentRun.id == 0) return@collectLatest
            animate(
                initialValue = 0f,
                targetValue = currentRun.spanMs,
                animationSpec = tween(currentRun.spanMs.toInt(), easing = LinearEasing),
            ) { value, _ -> since.floatValue = value }
        }
    }
    // Keyed to the track, not to [lines]: toggling the translation replaces
    // every line while the reader's place in the song is unchanged, and a reset
    // here would snap the panel back to the top mid-read.
    var placed by remember(trackKey) { mutableStateOf(false) }
    // Unsynced text has no line to hold anywhere, and centred it would only
    // open with half a screen of nothing above the first verse.
    val centered = centerFocus && isSynced
    // Where a row [size] tall has to sit, in the list's own item offsets, to be
    // the line being read: its top on the top padding, or its middle on the
    // middle of the viewport.
    val focusOffset: (Int) -> Int = { size ->
        if (!centered) {
            0
        } else {
            val info = listState.layoutInfo
            (info.viewportStartOffset + info.viewportEndOffset) / 2 - size / 2
        }
    }
    // Nothing resets [browsing] off [controlsOpen] any more. It used to, so
    // that tapping the controls back resumed following — but the controls now
    // also come back by scrolling up, and clearing the flag there handed the
    // panel straight back to the song mid-gesture, scrolling the reader away
    // from the line they had gone looking for. The two timers below end a
    // browse on their own terms.
    // A newer line replaces an unfinished automatic scroll. Only a user's
    // browsing gesture should suspend following, not our own animation.
    LaunchedEffect(lines, isSynced, browsing, controlsOpen, active, centered) {
        if (!active || !isSynced || browsing) return@LaunchedEffect
        snapshotFlow { focusLineState.value }.collectLatest { focusLine ->
            if (focusLine < 0 || focusLine !in lines.indices) return@collectLatest
            // Centred, the top padding is half the viewport, and it only exists
            // a frame after the viewport does. Placing against the frame before
            // it lands would leave the line that whole padding off centre.
            snapshotFlow { listState.layoutInfo }.first {
                it.viewportSize.height > 0 && (!centered || it.beforeContentPadding > 0)
            }
            // Keep the same anchor whether the playback controls are visible or hidden.
            val visible = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == focusLine }
            when {
                !placed -> {
                    listState.scrollToItem(focusLine, scrollOffset = -focusOffset(0))
                    // The row's height is only known once it is laid out, and
                    // centring needs half of it.
                    if (centered) {
                        listState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.index == focusLine }
                            ?.let { listState.scrollBy((it.offset - focusOffset(it.size)).toFloat()) }
                    }
                    placed = true
                }
                // Already on screen, which is the ordinary case of handing over
                // to the next line: its distance is known, so drive it with a
                // critically-damped spring that launches immediately without
                // ease-in lag and settles smoothly on consecutive handovers.
                visible != null -> {
                    val distance = (visible.offset - focusOffset(visible.size)).toFloat()
                    runState.value = ScrollRun(runState.value.id + 1, distance, LYRIC_SCROLL_SETTLE_MS)
                    listState.animateScrollBy(
                        value = distance,
                        animationSpec = LYRIC_SCROLL_SPRING,
                    )
                }
                // Somewhere off screen — after a seek, or a long instrumental
                // scrolled past. How far is not known without laying the rows
                // out, so this hands back to the list's own staged scroll.
                else -> {
                    listState.animateScrollToItem(focusLine, scrollOffset = -focusOffset(0))
                    // That lands the row's top on the middle; the last half
                    // line is settled once its height is known.
                    if (centered) {
                        listState.layoutInfo.visibleItemsInfo
                            .firstOrNull { it.index == focusLine }
                            ?.let {
                                listState.animateScrollBy(
                                    value = (it.offset - focusOffset(it.size)).toFloat(),
                                    animationSpec = LYRIC_SCROLL_SPRING,
                                )
                            }
                    }
                }
            }
        }
    }

    if (lines.isEmpty()) {
        val empty = modifier.revealLyricsControlsOnTap(!controlsOpen, onBottomHalfTap)
        // "None" is a finding, and it is only worth reporting once the lookup
        // has actually come back with it.
        if (looking) {
            LyricsSkeleton(empty)
        } else {
            Box(empty, contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(Res.string.no_lyrics_for_track),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.6f),
                )
            }
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .bleedHorizontally(PLAYER_GUTTER)
            .nestedScroll(controlsOnScroll)
            .nestedScroll(keepScroll)
            // Browsing leaves taps to each lyric row's seek action throughout
            // the list — and picking leaves them nothing at all: the gesture
            // below takes taps at the initial pass, so while a pick is open it
            // would swallow every choice before the row ever saw it.
            .revealLyricsControlsOnTap(!controlsOpen && !picking, onBottomHalfTap),
        // Each row carries GLOW_ROOM of its own inset for the halo, so the
        // list hands that much back — otherwise the lines would sit a glow's
        // width further apart and further in than they used to.
        // Centred, half the viewport above the first line, so that it too can
        // be brought to the middle.
        contentPadding = PaddingValues(
            top = if (centered) {
                with(LocalDensity.current) { viewportHeight.toDp() } * 0.5f
            } else {
                (focusTop ?: 40.dp) - GLOW_ROOM
            },
            bottom = with(LocalDensity.current) { viewportHeight.toDp() } * 0.8f,
            start = PLAYER_GUTTER - GLOW_ROOM,
            end = PLAYER_GUTTER - GLOW_ROOM,
        ),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        itemsIndexed(lines, key = { index, item -> "$index:${item.timeMs}" }) { index, line ->
            if (!isSynced && isGeniusSectionHeader(line.text)) {
                val sectionTitle = line.text.removePrefix("[").removeSuffix("]").trim()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .lyricRowTopFadeMask(
                            index = index,
                            listState = listState,
                            topMaskEndPx = topMaskEndPx,
                            topFadePx = topEdgeFadePx,
                            bottomFadePx = bottomEdgeFadePx,
                            topClearPx = topEdgeClearPx,
                        )
                        .lyricRowBottomFadeMask(
                            index = index,
                            listState = listState,
                            bottomClearancePxProvider = bottomClearancePxProvider,
                            bottomFadeBandPx = bottomControlsFadePx,
                        )
                        .graphicsLayer {
                            val layoutInfo = listState.layoutInfo
                            val item = layoutInfo.findVisibleItem(index)
                            val edgeAlpha = if (item == null) {
                                1f
                            } else {
                                lyricRowEdgeAlpha(
                                    itemTopPx = (item.offset - layoutInfo.viewportStartOffset).toFloat(),
                                    itemSizePx = item.size.toFloat(),
                                    viewportHeightPx = layoutInfo.viewportSize.height.toFloat(),
                                    topFadePx = topEdgeFadePx,
                                    bottomFadePx = bottomEdgeFadePxProvider(),
                                    topClearPx = topEdgeClearPx,
                                )
                            }
                            alpha = edgeAlpha
                            compositingStrategy = CompositingStrategy.Auto
                        }
                        .padding(top = if (index == 0) 6.dp else 24.dp, bottom = 8.dp)
                        .padding(horizontal = GLOW_ROOM),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 11.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = sectionTitle.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                letterSpacing = 1.3.sp,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                            ),
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                }
                return@itemsIndexed
            }

            if (!isSynced && line.isGap) {
                Spacer(Modifier.height(14.dp))
                return@itemsIndexed
            }

            if (line.isGap) {
                val isActive by remember(index, isSynced, activeRowsState) {
                    derivedStateOf { isSynced && index in activeRowsState.value }
                }
                val targetAlpha by remember(index, isSynced, browsing, centerFocus, activeRowsState, scrollLineState) {
                    derivedStateOf {
                        when {
                            !isSynced -> 0.95f
                            index in activeRowsState.value -> 1f
                            browsing -> BROWSING_ALPHA
                            else -> {
                                val s = scrollLineState.value
                                val distance = abs(lyricRowOffsetFromAnchor(index, s))
                                lyricFalloffAlpha(distance, centerFocus)
                            }
                        }
                    }
                }
                val lineAlphaState = animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(
                        durationMillis = if (reduceAnimation) 0 else LYRIC_SETTLE_MS,
                        easing = LYRIC_EASING,
                    ),
                    label = "lyricAlpha",
                )
                // A break counts itself out rather than being marked: three
                // dots lighting in turn across the interlude, so a long one
                // reads as time running down instead of a symbol parked on
                // screen waiting for the singing to come back.
                val until = lines.getOrNull(index + 1)?.timeMs ?: line.endMs
                // How far through the break the song is, held at 0 before it and
                // 1 after: the dots read the clock only while it is running, so
                // a break that is not playing never redraws — see SweptLyricLine.
                val gapFill = remember(line, until, clock) {
                    derivedStateOf(structuralEqualityPolicy()) {
                        val now = clock.longValue
                        when {
                            now <= line.timeMs -> 0f
                            now >= until -> 1f
                            else -> GAP_RUNNING
                        }
                    }
                }
                // The row itself opens and closes with the break, so the list
                // carries no dead space through the verses either side of it —
                // which is also what stops the panel scrolling past a hole to
                // reach the next line that is actually sung.
                val swell by animateFloatAsState(
                    targetValue = if (isActive) 1f else 0f,
                    animationSpec = tween(
                        durationMillis = if (isActive) 400 else 350,
                        easing = LYRIC_EASING,
                    ),
                    label = "gapSwell",
                )
                val instrumental = stringResource(Res.string.instrumental)
                val gapVisualAlpha: () -> Float = {
                    val layoutInfo = listState.layoutInfo
                    val item = layoutInfo.findVisibleItem(index)
                    val edgeAlpha = if (item == null) {
                        1f
                    } else {
                        lyricRowEdgeAlpha(
                            itemTopPx = (item.offset - layoutInfo.viewportStartOffset).toFloat(),
                            itemSizePx = item.size.toFloat(),
                            viewportHeightPx = layoutInfo.viewportSize.height.toFloat(),
                            topFadePx = topEdgeFadePx,
                            bottomFadePx = bottomEdgeFadePx,
                            topClearPx = topEdgeClearPx,
                        )
                    }
                    (lineAlphaState.value * swell * edgeAlpha).coerceIn(0f, 1f)
                }
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier
                        .height((GAP_ROW_HEIGHT + GAP_ROW_SPACING) * swell)
                        .clipToBounds()
                        .lyricRowTopFadeMask(
                            index = index,
                            listState = listState,
                            topMaskEndPx = topMaskEndPx,
                            topFadePx = topEdgeFadePx,
                            bottomFadePx = bottomEdgeFadePx,
                            topClearPx = topEdgeClearPx,
                        )
                        .lyricRowBottomFadeMask(
                            index = index,
                            listState = listState,
                            bottomClearancePxProvider = bottomClearancePxProvider,
                            bottomFadeBandPx = bottomControlsFadePx,
                        ),
                ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        // A gap is nothing to pick, so it only ever seeks — and
                        // not even that while a pick is open, where a stray tap
                        // in the silence would jump the song.
                        .clickable(enabled = isSynced && !picking) { onSeekToLine(line.timeMs) }
                        // Matches the inset every sung line carries, so the
                        // rhythm of the list doesn't break at a break.
                        .padding(GLOW_ROOM)
                        .size(
                            width = GAP_DOT_SIZE * 3 + GAP_DOT_GAP * 2,
                            height = GAP_DOT_SIZE,
                        )
                        .graphicsLayer {
                            val grow = GAP_REST_SCALE + (1f - GAP_REST_SCALE) * swell
                            scaleX = grow
                            scaleY = grow
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .drawBehind {
                            // Read here rather than in composition: the fill
                            // moves every frame, and this way a break costs a
                            // redraw of three circles, not a recomposition.
                            val dotLayerAlpha = gapVisualAlpha()
                            val span = (until - line.timeMs).coerceAtLeast(1L)
                            val through = gapFill.value.takeUnless { it == GAP_RUNNING }
                                ?: ((clock.longValue - line.timeMs).toFloat() / span).coerceIn(0f, 1f)
                            val radius = GAP_DOT_SIZE.toPx() / 2f
                            val stride = (GAP_DOT_SIZE + GAP_DOT_GAP).toPx()
                            repeat(GAP_DOTS) { dot ->
                                // Each dot owns its share of the break and
                                // fills across it, so they light left to right.
                                val lit = (through * GAP_DOTS - dot).coerceIn(0f, 1f)
                                drawCircle(
                                    color = Color.White.copy(
                                        alpha = (GAP_DOT_REST + (1f - GAP_DOT_REST) * lit) * dotLayerAlpha,
                                    ),
                                    radius = radius,
                                    center = Offset(radius + dot * stride, size.height / 2f),
                                )
                            }
                        }
                        .semantics { contentDescription = instrumental },
                )
                }
            } else {
                LyricRowItem(
                    index = index,
                    line = line,
                    trackKey = trackKey,
                    isSynced = isSynced,
                    duet = duet,
                    browsing = browsing,
                    picking = picking,
                    isPicked = index in picked,
                    canPick = canPick,
                    centerFocus = centerFocus,
                    glowing = glowing,
                    blurEnabled = blurEnabled,
                    reduceAnimation = reduceAnimation,
                    clock = clock,
                    scrollLineState = scrollLineState,
                    activeRowsState = activeRowsState,
                    focusLineState = focusLineState,
                    runState = runState,
                    since = since,
                    listState = listState,
                    subReveal = subReveal,
                    blurCache = blurCache,
                    glowCache = glowCache,
                    textMeasurer = textMeasurer,
                    translationProgress = translationProgress,
                    topEdgeFadePx = topEdgeFadePx,
                    bottomEdgeFadePx = bottomEdgeFadePx,
                    bottomEdgeFadePxProvider = bottomEdgeFadePxProvider,
                    topEdgeClearPx = topEdgeClearPx,
                    topMaskEndPx = topMaskEndPx,
                    bottomClearancePxProvider = bottomClearancePxProvider,
                    bottomControlsFadePx = bottomControlsFadePx,
                    blurBrowsingState = blurBrowsingState,
                    maxStaggerPx = maxStaggerPx,
                    onSeekToLine = onSeekToLine,
                    onPickLine = onPickLine,
                    onTogglePick = onTogglePick,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LyricRowItem(
    index: Int,
    line: LyricLine,
    trackKey: String,
    isSynced: Boolean,
    duet: Boolean,
    browsing: Boolean,
    picking: Boolean,
    isPicked: Boolean,
    canPick: Boolean,
    centerFocus: Boolean,
    glowing: Boolean,
    blurEnabled: Boolean,
    reduceAnimation: Boolean,
    clock: MutableLongState,
    scrollLineState: State<Int>,
    activeRowsState: State<List<Int>>,
    focusLineState: State<Int>,
    runState: State<ScrollRun>,
    since: State<Float>,
    listState: LazyListState,
    subReveal: SubLyricsReveal,
    blurCache: LyricBlurCache,
    glowCache: LyricGlowCache,
    textMeasurer: TextMeasurer,
    translationProgress: State<Float>?,
    topEdgeFadePx: Float,
    bottomEdgeFadePx: Float,
    bottomEdgeFadePxProvider: () -> Float,
    topEdgeClearPx: Float,
    topMaskEndPx: Float,
    bottomClearancePxProvider: () -> Float,
    bottomControlsFadePx: Float,
    blurBrowsingState: State<Boolean>,
    maxStaggerPx: Float,
    onSeekToLine: (Long) -> Unit,
    onPickLine: (Int) -> Unit,
    onTogglePick: (Int) -> Unit,
) {
    val isActive by remember(index, isSynced, activeRowsState) {
        derivedStateOf { isSynced && index in activeRowsState.value }
    }
    // Behind the panel's focus, so the words close up to full brightness as it
    // leaves rather than when the last syllable lands — the dim, the blur and
    // the movement together.
    val sung by remember(index, scrollLineState) {
        derivedStateOf {
            val s = scrollLineState.value
            s >= 0 && index < s
        }
    }
    val alignEnd = duet && line.alignment == LyricAlignment.End
    val style = lyricPanelTextStyle(
        base = if (isSynced) {
            MaterialTheme.typography.headlineLarge
        } else {
            MaterialTheme.typography.headlineMedium
        },
        isSynced = isSynced,
        alignEnd = alignEnd,
    )
    val interaction = remember { MutableInteractionSource() }
    val pressedState = interaction.collectIsPressedAsState()
    val alphaSettleMs = if (reduceAnimation) 0 else LYRIC_SETTLE_MS
    val blurSettleMs = if (reduceAnimation) 0 else LYRIC_BLUR_SETTLE_MS
    val scaleSettleMs = if (reduceAnimation) 0 else LYRIC_PRESS_SCALE_MS
    val lookState = remember(trackKey, index) {
        Snapshot.withoutReadObservation {
            val anchor = focusLineState.value
            val offset = lyricRowOffsetFromAnchor(index, anchor)
            val distance = abs(offset)
            val activeNow = isSynced && index in activeRowsState.value
            val targetAlpha = when {
                !isSynced -> 0.95f
                activeNow -> 1f
                browsing -> BROWSING_ALPHA
                else -> lyricFalloffAlpha(distance, centerFocus)
            }
            LyricRowLookState(
                LyricRowLook(
                    alpha = targetAlpha,
                    scale = lyricRowTargetScale(isActive = activeNow, pressed = pressedState.value),
                    blurDp = lyricInactiveLineTargetBlurDp(
                        offsetFromAnchor = offset,
                        isSynced = isSynced,
                        isActive = activeNow,
                        browsing = blurBrowsingState.value,
                        blurEnabled = blurEnabled,
                    ),
                ),
            )
        }
    }
    LaunchedEffect(
        lookState,
        index,
        isSynced,
        focusLineState,
        activeRowsState,
        browsing,
        blurBrowsingState,
        blurEnabled,
        centerFocus,
        alphaSettleMs,
        blurSettleMs,
        scaleSettleMs,
    ) {
        snapshotFlow {
            val anchor = focusLineState.value
            val offset = lyricRowOffsetFromAnchor(index, anchor)
            val distance = abs(offset)
            val activeNow = isSynced && index in activeRowsState.value
            val targetAlpha = when {
                !isSynced -> 0.95f
                activeNow -> 1f
                // Reading by hand is not following along: the stack flattens
                // to one brightness so no row is being pointed at.
                browsing -> BROWSING_ALPHA
                else -> lyricFalloffAlpha(distance, centerFocus)
            }
            LyricRowLook(
                alpha = targetAlpha,
                scale = lyricRowTargetScale(isActive = activeNow, pressed = pressedState.value),
                blurDp = lyricInactiveLineTargetBlurDp(
                    offsetFromAnchor = offset,
                    isSynced = isSynced,
                    isActive = activeNow,
                    browsing = blurBrowsingState.value,
                    blurEnabled = blurEnabled,
                ),
            )
        }.collectLatest { target ->
            if (alphaSettleMs <= 0 && blurSettleMs <= 0 && scaleSettleMs <= 0) {
                lookState.snapTo(target)
            } else {
                lookState.animateTo(target, alphaSettleMs, scaleSettleMs, blurSettleMs)
            }
        }
    }
    // Apple's bloom on the line being sung. Only animate on lines
    // that actually hold a GrowingWord, and defer alpha reads to draw.
    val hasGrowingWords = remember(line) { line.growingWords.isNotEmpty() }
    val glowState = if (hasGrowingWords && glowing) {
        animateFloatAsState(
            targetValue = if (isActive) GLOW_ALPHA else 0f,
            animationSpec = tween(durationMillis = 420),
            label = "lyricGlow",
        )
    } else {
        null
    }
    val glowPrewarmReady by remember(index, scrollLineState, isActive, glowing) {
        derivedStateOf {
            if (!glowing) false
            else if (isActive) true
            else {
                val s = scrollLineState.value
                abs(lyricRowOffsetFromAnchor(index, s)) <= 2
            }
        }
    }
    val rowStaggerY: () -> Float = {
        val currentRun = runState.value
        computeRowStaggerY(
            index = index,
            focusLine = focusLineState.value,
            runDelta = currentRun.delta,
            runSpanMs = currentRun.spanMs,
            elapsedMs = since.value,
            maxStaggerPx = maxStaggerPx,
        )
    }
    val rowVisualEdgeAlpha: (Float) -> Float = { staggerY ->
        val layoutInfo = listState.layoutInfo
        val item = layoutInfo.findVisibleItem(index)
        if (item == null) {
            1f
        } else {
            lyricRowEdgeAlpha(
                itemTopPx = (item.offset - layoutInfo.viewportStartOffset).toFloat() + staggerY,
                itemSizePx = item.size.toFloat(),
                viewportHeightPx = layoutInfo.viewportSize.height.toFloat(),
                topFadePx = topEdgeFadePx,
                bottomFadePx = bottomEdgeFadePxProvider(),
                topClearPx = topEdgeClearPx,
            )
        }
    }
    val rowBlurEffect: (Float) -> RenderEffect? = { rowAlpha ->
        if (rowAlpha <= TOP_FADE_MIN_ALPHA) {
            null
        } else {
            blurCache.effectFor(lookState.blurDp)
        }
    }
    val rowTextAlpha: () -> Float = {
        val staggerY = rowStaggerY()
        val rowAlpha = (lookState.alpha * rowVisualEdgeAlpha(staggerY)).coerceIn(0f, 1f)
        val effect = rowBlurEffect(rowAlpha)
        if (picking || effect != null) 1f else rowAlpha
    }
    // No width held back for the swell any more: nothing draws past
    // its own bounds now that the playing line tops out at 1, so the
    // text gets the full column and wraps where the panel does.
    val shape = Modifier
        .fillMaxWidth()
        // The lane the other voice sings in, kept clear. Applied
        // before the layers below so the row scales about the edge
        // it is actually written from, and kept outside the row layer
        // so the DstIn fade mask wraps the already-blurred row.
        .padding(
            start = if (duet && alignEnd) DUET_LANE else 0.dp,
            end = if (duet && !alignEnd) DUET_LANE else 0.dp,
        )
        .lyricRowTopFadeMask(
            index = index,
            listState = listState,
            topMaskEndPx = topMaskEndPx,
            topFadePx = topEdgeFadePx,
            bottomFadePx = bottomEdgeFadePx,
            topClearPx = topEdgeClearPx,
            staggerYProvider = rowStaggerY,
        )
        .lyricRowBottomFadeMask(
            index = index,
            listState = listState,
            bottomClearancePxProvider = bottomClearancePxProvider,
            bottomFadeBandPx = bottomControlsFadePx,
            staggerYProvider = rowStaggerY,
        )
        .graphicsLayer {
            val s = lookState.scale
            scaleX = s
            scaleY = s
            transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0.5f)
            // Held back gently against the critically-damped list
            // scroll using the exact same spring progress curve, so
            // trailing lines glide monotonically upward without an
            // initial downward snap or stretched rubber-band feel.
            val staggerY = rowStaggerY()
            translationY = staggerY
            val rowAlpha = (lookState.alpha * rowVisualEdgeAlpha(staggerY)).coerceIn(0f, 1f)
            val effect = rowBlurEffect(rowAlpha)
            val layerOwnsAlpha = picking || effect != null
            alpha = if (layerOwnsAlpha) rowAlpha else 1f
            renderEffect = effect
            compositingStrategy = CompositingStrategy.Auto
        }
        .clip(RoundedCornerShape(10.dp))
        // The chosen lines are marked on the row itself rather
        // than with a mark beside it: a lane down the side would
        // have to be reserved for every line whether or not
        // anybody was picking, and this panel is words from edge
        // to edge. Everything else dims a little instead, so what
        // is picked is read against what isn't.
        .background(
            when {
                isPicked -> Color.White.copy(alpha = 0.16f)
                picking -> Color.White.copy(alpha = 0.05f)
                else -> Color.Transparent
            },
        )
        // A combined click because long-press is the way in: a list
        // of words gives no sign that pressing one does anything
        // beyond seeking, so the gesture has to be discoverable
        // from the header's link as well. Enabled only when there
        // is something to do — seek when the source stamps its
        // lines, choose while picking — so an unsynced row still
        // passes taps through to the panel behind it.
        .then(
            if (canPick) {
                Modifier.combinedClickable(
                    enabled = picking || isSynced,
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                    onLongClick = { onPickLine(index) },
                    onClick = {
                        if (picking) {
                            onTogglePick(index)
                        } else {
                            onSeekToLine(line.timeMs)
                        }
                    },
                )
            } else {
                // Where a card cannot be made there is nothing to
                // pick, and a long press that did nothing would be
                // the only sign of it — so the row keeps the plain
                // tap it has always had.
                Modifier.clickable(
                    enabled = isSynced,
                    interactionSource = interaction,
                    indication = LocalIndication.current,
                ) { onSeekToLine(line.timeMs) }
            },
        )
    // Lead and answering vocal are one row: they are one line of
    // the song, they scale and dim together, and tapping either
    // seeks to the same place.
    val sub = subReveal.lines?.getOrNull(index)
    val subStyle = style.copy(
        fontSize = SUB_LYRIC_FONT_SIZE,
        lineHeight = SUB_LYRIC_LINE_HEIGHT,
        fontWeight = FontWeight.Bold,
    )
    // The answering voice is only on screen while it is being sung,
    // the way Apple Music keeps it: it opens on its own clock, just
    // ahead of its first word, and folds away once its last one is
    // done — not with the lead, which it routinely enters halfway
    // through and outlasts. Left open on every row, a verse of
    // echoes read as two lyrics interleaved.
    //
    // A backing line with text but no timings of its own has no
    // clock to open on, so it borrows the lead's.
    //
    // A row the panel has already left waits for the scroll in
    // flight to land before it closes. Until then it can still be
    // the row the list measures from, and a row shrinking there drags
    // everything below it up with it: the line being scrolled to
    // overshoots by exactly what folded away. Once the move has
    // landed it is above the line the list hangs from, and closing
    // there only draws the rows above together.
    val backingOpen = line.background?.let { backing ->
        val wanted by remember(backing, clock, index, isSynced, picking, isActive, focusLineState) {
            derivedStateOf {
                if (!isSynced || picking) {
                    true
                } else if (backing.isWordSynced) {
                    val now = clock.longValue
                    now >= backing.timeMs - BACKING_LEAD_MS && now < backing.endMs
                } else {
                    isActive || index == focusLineState.value
                }
            }
        }
        animateFloatAsState(
            targetValue = if (wanted) 1f else 0f,
            animationSpec = when {
                reduceAnimation -> tween(0)
                wanted -> tween(BACKING_OPEN_MS, easing = LYRIC_EASING)
                else -> tween(
                    BACKING_CLOSE_MS,
                    delayMillis = Snapshot.withoutReadObservation {
                        if (index < focusLineState.value) runState.value.durationMs else 0
                    },
                    easing = FastOutSlowInEasing,
                )
            },
            label = "backingOpen",
        )
    }
    val particleNearFocus by remember(index, isSynced, focusLineState, translationProgress) {
        derivedStateOf {
            if (translationProgress == null) false
            else if (isSynced) abs(index - focusLineState.value) <= 1
            else index < 4
        }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = shape) {
            PanelVoice(
                line = line,
                clock = clock,
                style = voiceStyle(style, line.text, alignEnd, duet),
                isActive = isActive,
                sung = sung,
                synced = isSynced,
                browsing = browsing,
                picking = picking,
                showGlow = glowState != null,
                glowAlpha = { glowState?.value ?: 0f },
                room = GLOW_ROOM,
                alignEnd = alignEnd,
                laneLocked = duet,
                textMeasurer = textMeasurer,
                glowCache = glowCache,
                prewarmGlow = glowState != null && glowPrewarmReady,
                rowAlpha = rowTextAlpha,
                voiceAlpha = 1f,
                modifier = Modifier.fillMaxWidth(),
            )
            // A line the service handed back unchanged ("falling
            // down" in a Korean song) gets no second copy of itself.
            sub?.takeIf { it.text.differsFrom(line.text) }?.let { subLine ->
                PanelVoice(
                    line = subLine,
                    clock = clock,
                    style = voiceStyle(subStyle, subLine.text, alignEnd, laneLocked = true),
                    isActive = isActive,
                    sung = sung,
                    synced = isSynced,
                    browsing = browsing,
                    showGlow = false,
                    glowAlpha = { 0f },
                    room = 0.dp,
                    alignEnd = alignEnd,
                    laneLocked = true,
                    rise = false,
                    textMeasurer = textMeasurer,
                    glowCache = glowCache,
                    // Only the rows actually in front of the reader get the
                    // particle pass. Sixty rows' worth of glyph boxes is a
                    // layout walk per frame for text nobody is looking at.
                    translationProgress = translationProgress.takeIf { particleNearFocus },
                    rowAlpha = rowTextAlpha,
                    voiceAlpha = SUB_LYRIC_ALPHA,
                    modifier = Modifier
                        .fillMaxWidth()
                        .revealBelow(subReveal.progress)
                        // Tucked up into the lead's glow inset so the
                        // pair reads as one line in two scripts.
                        .padding(start = GLOW_ROOM, end = GLOW_ROOM, bottom = GLOW_ROOM)
                        .offset(y = -SUB_LYRIC_TUCK),
                )
            }
            line.background?.let { backing ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .then(backingOpen?.let { Modifier.revealBacking(it, alignEnd) } ?: Modifier),
                ) {
                    PanelVoice(
                        line = backing.withoutBracketPunctuation(),
                        clock = clock,
                        style = voiceStyle(style.copy(
                            fontSize = BACKING_FONT_SIZE,
                            lineHeight = BACKING_LINE_HEIGHT,
                        ), backing.text, alignEnd, duet),
                        isActive = isActive,
                        sung = sung,
                        synced = isSynced,
                        browsing = browsing,
                        // No bloom on the second voice. The glow marks
                        // what is being sung *at you*; putting it on both
                        // makes the row read as two equal lines, which is
                        // the thing this split exists to stop.
                        showGlow = false,
                        glowAlpha = { 0f },
                        room = 0.dp,
                        alignEnd = alignEnd,
                        laneLocked = duet,
                        rise = false,
                        textMeasurer = textMeasurer,
                        glowCache = glowCache,
                        rowAlpha = rowTextAlpha,
                        voiceAlpha = BACKING_ALPHA,
                        modifier = Modifier
                            .fillMaxWidth()
                            // No top inset: the lead's own bottom room is
                            // the gap, which leaves the two voices closer
                            // to each other than to the rows either side.
                            .padding(start = GLOW_ROOM, end = GLOW_ROOM, bottom = GLOW_ROOM),
                    )
                    sub?.background
                        ?.takeIf { it.text.differsFrom(backing.text) }
                        ?.let { subBacking ->
                            PanelVoice(
                                line = subBacking.withoutBracketPunctuation(),
                                clock = clock,
                                style = voiceStyle(subStyle.copy(
                                    fontSize = SUB_BACKING_FONT_SIZE,
                                    lineHeight = SUB_BACKING_LINE_HEIGHT,
                                ), subBacking.text, alignEnd, duet),
                                isActive = isActive,
                                sung = sung,
                                synced = isSynced,
                                browsing = browsing,
                                showGlow = false,
                                glowAlpha = { 0f },
                                room = 0.dp,
                                alignEnd = alignEnd,
                                laneLocked = duet,
                                rise = false,
                                textMeasurer = textMeasurer,
                                glowCache = glowCache,
                                rowAlpha = rowTextAlpha,
                                voiceAlpha = BACKING_ALPHA * SUB_LYRIC_ALPHA,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .revealBelow(subReveal.progress)
                                    .padding(start = GLOW_ROOM, end = GLOW_ROOM, bottom = GLOW_ROOM)
                                    .offset(y = -SUB_LYRIC_TUCK),
                            )
                        }
                }
            }
        }
    }
}

/**
 * One voice of a row in [LyricsPanel] — the lead, or the answering line drawn
 * under it.
 *
 * Both go through the same sweep. A backing vocal carries its own word
 * timings, so it lights up on its own clock rather than borrowing the lead's:
 * that is the whole point of splitting it out, and it is why the bracket no
 * longer gets cut off when the next line's stamp arrives mid-phrase.
 */
@Composable
private fun PanelVoice(
    line: LyricLine,
    clock: MutableLongState,
    style: TextStyle,
    isActive: Boolean,
    /** Whether the panel has already left this line behind. */
    sung: Boolean,
    /** Whether the source stamps its lines at all. */
    synced: Boolean,
    browsing: Boolean,
    picking: Boolean = false,
    showGlow: Boolean,
    glowAlpha: () -> Float,
    room: Dp,
    /** Whether this line is one of the right-hand voice's; see [LyricAlignment]. */
    alignEnd: Boolean,
    /** When true, alignment is driven by lane (duet) not text direction. */
    laneLocked: Boolean = false,
    translationProgress: State<Float>? = null,
    /**
     * Whether words lift off the line as they are sung. Only the lead does:
     * on the small lines under it — the answering voice, a translation — the
     * movement competes with the line being read and makes the row look busy.
     */
    rise: Boolean = true,
    textMeasurer: TextMeasurer,
    glowCache: LyricGlowCache,
    prewarmGlow: Boolean = false,
    rowAlpha: () -> Float = { 1f },
    voiceAlpha: Float = 1f,
    modifier: Modifier = Modifier,
) {
    // Vazirmatn for Persian/Arabic-script lines; Latin lines keep the player's font.
    val arabicScript = remember(line.text) { usesArabicScript(line.text) }
    val lyricStyle = if (arabicScript) {
        val vazirmatn = Font(Res.font.vazirmatn_regular)
        remember(style, vazirmatn) { style.copy(fontFamily = FontFamily(vazirmatn)) }
    } else style
    val combinedAlpha: () -> Float = { (rowAlpha() * voiceAlpha).coerceIn(0f, 1f) }
    if (line.isWordSynced) {
        // Every word-synced line goes through the sweep, not just the playing
        // one — a line that has already been sung is fully revealed and one
        // still to come is not, which falls out of the same arithmetic.
        //
        // Reading tailState inside SweptLyricLine's draw color keeps the
        // tail close-up out of composition so handovers don't recompose Text.
        val tailState = animateFloatAsState(
            targetValue = if (sung) 1f else UNSUNG_ALPHA,
            label = "lyricTail",
        )
        SweptLyricLine(
            line = line,
            clock = clock,
            style = lyricStyle,
            dimAlpha = { tailState.value },
            contentAlpha = combinedAlpha,
            modifier = modifier,
            showGlow = showGlow,
            glowAlpha = glowAlpha,
            glowRoom = room,
            textMeasurer = textMeasurer,
            glowCache = glowCache,
            prewarmGlow = prewarmGlow,
            feather = isActive,
            rise = rise,
            alignEnd = alignEnd,
            laneLocked = laneLocked,
            translationProgress = translationProgress,
            color = Color.White,
        )
    } else {
        // No word timings, so there is no sweep to light the words as they are
        // sung: the line lights whole, the moment it starts.
        //
        // It still has to hold itself back until then. The parent's falloff
        // alone left a line not yet sung reading brighter here than the same
        // line does on a word-synced source, where the unsung words sit at
        // [UNSUNG_ALPHA] underneath it — the two have to agree about what "not
        // yet" looks like, or changing provider changes the panel rather than
        // the words. Lyrics with no timing at all are all "now", and stay lit.
        val litState = animateFloatAsState(
            targetValue = if (!synced || sung || isActive) 1f else UNSUNG_ALPHA,
            label = "lyricLit",
        )
        var layout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
        val resolvedStyle = LocalTextStyle.current.merge(lyricStyle)
        BasicText(
            text = line.text,
            style = resolvedStyle,
            color = ColorProducer {
                Color.White.copy(alpha = (combinedAlpha() * litState.value).coerceIn(0f, 1f))
            },
            onTextLayout = { layout = it },
            modifier = modifier
                .lyricParticles(layout, translationProgress, room, combinedAlpha)
                .padding(room),
        )
    }
}

/**
 * What [LyricsPanel] draws under each line, and how far it has opened.
 *
 * One clock for the whole panel rather than an animation per row: a long song
 * is a hundred rows, and each would otherwise start, run and stop its own
 * Animatable on every toggle. [progress] is only ever read in layout and draw
 * (see [revealBelow]), so opening it costs a relayout of the rows on screen
 * and not one recomposition.
 */
private class SubLyricsReveal(
    val progress: State<Float>,
    lines: State<List<LyricLine>?>,
) {
    /** Held through the collapse, so the words fold away rather than vanish. */
    val lines: List<LyricLine>? by lines
}

@Composable
private fun rememberSubLyricsReveal(target: List<LyricLine>?, trackKey: String): SubLyricsReveal {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    // Keyed to the track: a new song arrives with nothing under it, and must
    // not fold the last song's translation away over its own opening lines.
    val shown = remember(trackKey) { mutableStateOf(target) }
    val progress = remember(trackKey) { Animatable(if (target != null) 1f else 0f) }
    LaunchedEffect(target, trackKey, reduceAnimation) {
        if (reduceAnimation) {
            shown.value = target
            progress.snapTo(if (target != null) 1f else 0f)
            return@LaunchedEffect
        }
        // Switching straight from romanized to translated closes the one
        // before opening the other, so two scripts never share the gap.
        if (shown.value != null && shown.value !== target && progress.value > 0f) {
            progress.animateTo(0f, tween(SUB_LYRIC_CLOSE_MS, easing = FastOutSlowInEasing))
        }
        if (target != null) {
            shown.value = target
            progress.animateTo(1f, tween(SUB_LYRIC_OPEN_MS, easing = LYRIC_EASING))
        } else {
            shown.value = null
        }
    }
    return remember(trackKey) { SubLyricsReveal(progress.asState(), shown) }
}

/**
 * Opens downward out of the line above: the height grows from nothing while
 * the words slide down from behind the original and fade up. Both read
 * [progress] outside composition, so only layout and draw run per frame.
 */
private fun Modifier.revealBelow(progress: State<Float>): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val open = progress.value
        val height = (placeable.height * open).roundToInt()
        layout(placeable.width, height) {
            placeable.placeWithLayer(0, 0) {
                translationY = -placeable.height * (1f - open) * 0.6f
                alpha = open * open
            }
        }
    }

/**
 * Opens the answering voice under its lead as [progress] runs from 0 to 1.
 *
 * The room it takes opens with it, so the rows below make way rather than
 * jump; the words fade in a little ahead of the room being made, and rise the
 * last few pixels into place from a hair smaller — the same small arrival
 * am-lyrics gives its backing line. Scaled from the edge the line is written
 * from, so a right-hand duet line grows out of its own margin.
 *
 * Nothing is drawn at all once it is closed: the layer is at zero alpha, and
 * the sweep inside it is never asked for a frame.
 */
private fun Modifier.revealBacking(progress: State<Float>, alignEnd: Boolean): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val open = progress.value
        val rise = BACKING_RISE.toPx()
        layout(placeable.width, (placeable.height * open).roundToInt()) {
            placeable.placeWithLayer(0, 0) {
                alpha = (open * BACKING_FADE_LEAD).coerceAtMost(1f)
                translationY = rise * (1f - open)
                val grow = BACKING_REST_SCALE + (1f - BACKING_REST_SCALE) * open
                scaleX = grow
                scaleY = grow
                transformOrigin = TransformOrigin(if (alignEnd) 1f else 0f, 0f)
            }
        }
    }

private fun String.differsFrom(original: String): Boolean =
    trim().lowercase(Locale.ROOT) != original.trim().lowercase(Locale.ROOT)

/**
 * The answering vocal without the parentheses every text-only source wraps it
 * in — see [withBackgroundVocals]. Apple Music draws its own equivalent line
 * bare, and the brackets were only ever there to mark the split before there
 * was a row of its own to draw it on.
 *
 * The LRC writer still gets the line with its brackets: that punctuation is
 * what the provider published, so a downloaded file keeps it. This is a
 * display-only trim, done here rather than in the data layer, and applied to
 * the words too, not just [LyricLine.text] — [SweptLyricLine] measures the
 * words against the text it draws, and a sweep reading "(echoed" against a
 * line reading "echoed" would search for a substring that is no longer there.
 */
private fun LyricLine.withoutBracketPunctuation(): LyricLine = copy(
    text = text.stripParens(),
    words = words.mapNotNull { word -> word.withoutChars { it == '(' || it == ')' } },
)

private fun String.stripParens(): String = replace("(", "").replace(")", "").trim()

/** The strip's fixed line box — about what Latin type at 16sp makes of itself. */
private val STRIP_LINE_HEIGHT = 20.sp

/** How much of a line's own length it spends fading out at the end, clamped to this range. */
private const val LYRIC_FADE_FRACTION = 0.28f
private const val LYRIC_FADE_MIN_MS = 160f
private const val LYRIC_FADE_MAX_MS = 700f

private const val STRIP_SCROLL_START = 0.12f
private const val STRIP_SCROLL_END = 0.82f
private val STRIP_EDGE_FADE = 22.dp

/** Zenith's eased travel, with a hold at each end of the scroll window. */
private fun stripScrollAmount(positionMs: Long, startMs: Long, endMs: Long): Float {
    if (endMs <= startMs) return 0f
    val progress = (positionMs - startMs).toFloat() / (endMs - startMs)
    val t = ((progress - STRIP_SCROLL_START) / (STRIP_SCROLL_END - STRIP_SCROLL_START)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Measures the actual text before clipping it to the row's available width. */
@Composable
private fun Modifier.lyricStripScroll(
    rtl: Boolean,
    rasterizeText: Boolean,
    amount: () -> Float,
): Modifier {
    val overflow = remember { mutableFloatStateOf(0f) }
    return this
        .drawWithCache {
            val outset = GLOW_ROOM.toPx()
            val bounds = Rect(0f, -outset, size.width, size.height + outset)
            val paint = Paint()
            val fadeWidth = minOf(STRIP_EDGE_FADE.toPx(), size.width / 3f)
            onDrawWithContent {
                val range = overflow.floatValue
                if (range <= 0f) {
                    drawContent()
                } else if (fadeWidth > 0f) {
                    val consumed = range * amount()
                    val startFade = (consumed / fadeWidth).coerceIn(0f, 1f)
                    val endFade = ((range - consumed) / fadeWidth).coerceIn(0f, 1f)
                    val leftFade = if (rtl) endFade else startFade
                    val rightFade = if (rtl) startFade else endFade
                    val edge = fadeWidth / size.width
                    // Clip horizontally without trimming the strip's existing vertical glow.
                    clipRect(top = bounds.top, bottom = bounds.bottom) {
                        drawContext.canvas.withSaveLayer(bounds, paint) {
                            this@onDrawWithContent.drawContent()
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    0f to Color.White.copy(alpha = 1f - leftFade),
                                    edge to Color.White,
                                    (1f - edge) to Color.White,
                                    1f to Color.White.copy(alpha = 1f - rightFade),
                                ),
                                topLeft = bounds.topLeft,
                                size = bounds.size,
                                blendMode = BlendMode.DstIn,
                            )
                        }
                    }
                }
            }
        }
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
            val width = constraints.constrainWidth(placeable.width)
            val range = (placeable.width - width).coerceAtLeast(0).toFloat()
            overflow.floatValue = range
            layout(width, placeable.height) {
                if (range <= 0f || width == 0) {
                    placeable.place(0, 0)
                } else {
                    placeable.placeWithLayer(0, 0) {
                        // Move one rasterized plain-text line instead of re-snapping
                        // individual glyphs as its fractional position changes.
                        if (rasterizeText) compositingStrategy = CompositingStrategy.Offscreen
                        val consumed = range * amount()
                        translationX = if (rtl) consumed - range else -consumed
                    }
                }
            }
        }
}

/**
 * The single lyric line above the scrubber.
 *
 * The line fades out as it nears its end, and the next one slides up in its
 * place — [AnimatedContent] carries the slide, respecting
 * [PlayerSettings.reduceAnimation].
 */
@Composable
private fun CurrentLyricLine(
    lines: List<LyricLine>,
    trackKey: Any,
    playhead: LyricPlayhead,
    isPlaying: Boolean,
    durationMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSynced = remember(lines) { lines.any { it.timeMs > 0L } }
    // One line box whatever the script: left to the font, a Devanagari or
    // Gurmukhi line is taller than a Latin one and the credits and artwork
    // above this strip shift up and down as lines change language.
    val stripStyle = MaterialTheme.typography.titleMedium.copy(
        lineHeight = STRIP_LINE_HEIGHT,
        textMotion = TextMotion.Animated,
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None,
        ),
    )
    if (!isSynced) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .padding(vertical = 4.dp),
        ) {
            Icon(
                imageVector = BitChordIcons.Instrumental,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(Res.string.open_lyrics),
                style = stripStyle,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = BitChordIcons.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp),
            )
        }
        return
    }

    val hasWordTimings = remember(lines) { hasAnyWordTimings(lines) }
    val deadlineSchedule = remember(lines, hasWordTimings) {
        if (!hasWordTimings) buildLyricDeadlineSchedule(lines) else null
    }
    val clock = rememberLyricClock(trackKey, playhead, isPlaying, deadlineSchedule = deadlineSchedule)

    val index by remember(lines) {
        derivedStateOf { lines.indexOfLast { it.timeMs <= clock.longValue } }
    }
    val current = lines.getOrNull(index)
    // Before the first line, and through instrumental breaks, show the note.
    val instrumental = current == null || current.isGap
    // Everything ahead of the first sung line is the intro — LRC files open on a
    // bare [00:00.00] gap, so that stretch is gap lines rather than nothing.
    val firstSung = remember(lines) { lines.indexOfFirst { !it.isGap } }
    val intro = instrumental && firstSung >= 0 && index < firstSung
    // The intro gets one of the slang lines; mid-song breaks stay plain.
    val introLines = stringArrayResource(Res.array.lyrics_intro_lines)
    // `stringArrayResource` may return a new array on every recomposition.
    // Keying this selection to that array made the intro copy change whenever
    // the playback clock recomposed the strip. Pick it once for this track.
    val introLine = remember(trackKey) { introLines.random() }
    // The strip is one line and switches the moment the next one is due, so
    // the answering vocal — where there is one — has nowhere to go: showing
    // it would mean either cutting it short when the next line arrives or
    // holding the strip back and leaving a gap before the next line's own
    // words appear. [LyricsPanel] has the room to draw it properly; here it
    // is simply left off, same as before this line had a bracket in it.
    val text = when {
        intro -> introLine
        instrumental -> stringResource(Res.string.instrumental)
        else -> current.text
    }

    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()

    // Content-based RTL: drive the row's layout direction from the active lyric's
    // own text direction so alignment and sweep geometry match what Compose would
    // produce for that paragraph.  LTR rows keep the chevron on the right; RTL
    // rows put it on the left (mirrored) and right-align the text.
    val reduceDynamicBlur by PlayerSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val lyricsBlur by PlayerSettings.lyricsBlur.collectAsStateWithLifecycle()
    val glowing = !reduceAnimation && !reduceDynamicBlur && lyricsBlur
    val textMeasurer = rememberTextMeasurer()
    val glowCache = remember(trackKey) { LyricGlowCache() }
    val glow by animateFloatAsState(
        targetValue = if (glowing) GLOW_ALPHA else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "stripLyricGlow",
    )
    val stripRtl = isRtl(text)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (stripRtl) Arrangement.End else Arrangement.Start,
        modifier = modifier
            .then(if (glow > 0.01f) Modifier else Modifier.clip(RoundedCornerShape(8.dp)))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) {
        if (instrumental) {
            Icon(
                imageVector = BitChordIcons.Instrumental,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        AnimatedContent(
            targetState = Triple(index, current, text),
            transitionSpec = {
                val duration = if (reduceAnimation) 0 else 340
                if (reduceAnimation) {
                    (fadeIn(snap()) togetherWith fadeOut(snap())).using(
                        SizeTransform(clip = false, sizeAnimationSpec = { _, _ -> snap() })
                    )
                } else {
                    // The arriving line is not faded in: each line's own dynamic
                    // fade (see the content below) has already taken the old line
                    // out, so the new one slides straight up at full strength.
                    slideInVertically(animationSpec = tween(duration, easing = FastOutSlowInEasing)) { height -> (height * 0.35f).toInt() }
                        .togetherWith(
                            fadeOut(animationSpec = tween(duration, easing = FastOutSlowInEasing)) +
                                slideOutVertically(animationSpec = tween(duration, easing = FastOutSlowInEasing)) { height -> -(height * 0.35f).toInt() }
                        ).using(
                            SizeTransform(clip = false, sizeAnimationSpec = { _, _ -> tween(duration, easing = FastOutSlowInEasing) })
                        )
                }
            },
            label = "currentLyricTransition",
            modifier = Modifier.weight(1f, fill = false),
        ) { (itemIndex, lineItem, lineText) ->
            val itemInstrumental = lineItem == null || lineItem.isGap
            val swept = lineItem?.takeIf { !itemInstrumental && it.isWordSynced }
            // Each line carries its own fade, read against its own end: the line
            // leaving the strip is already faded out and stays that way while it
            // slides off, and the one arriving is at full strength from its
            // first frame. A single fade on the row would hand the old line the
            // new line's alpha the instant the index changed.
            val lineAlpha: () -> Float = {
                val start = lines.getOrNull(itemIndex)?.timeMs ?: 0L
                val end = lines.getOrNull(itemIndex + 1)?.timeMs
                    ?: durationMs.takeIf { it > start }
                    ?: (start + 4_000L)
                val fade = ((end - start) * LYRIC_FADE_FRACTION)
                    .coerceIn(LYRIC_FADE_MIN_MS, LYRIC_FADE_MAX_MS)
                val remaining = (end - clock.longValue).toFloat()
                0.78f * (remaining / fade).coerceIn(0f, 1f)
            }
            val fading = if (!itemInstrumental && swept != null && itemIndex == index && glow > 0.01f) {
                Modifier.alphaLayerWithOutset(alpha = lineAlpha, outset = GLOW_ROOM)
            } else {
                Modifier.graphicsLayer {
                    if (!itemInstrumental) alpha = lineAlpha()
                }
            }
            val scrolling = if (supportsLyricStripMarquee && lineItem != null && !lineItem.isGap) {
                val start = lineItem.timeMs
                val displayEnd = lines.getOrNull(itemIndex + 1)?.timeMs
                    ?: durationMs.takeIf { it > start }
                    ?: (start + 4_000L)
                // Follow Zenith's display window for line-synced lyrics. For a swept
                // line, keep reaching the end before the timed lead vocal finishes.
                val sungEnd = swept?.words?.last()?.endMs
                val end = if (sungEnd != null && sungEnd > start) minOf(sungEnd, displayEnd) else displayEnd
                val amount = remember(clock, start, end) {
                    derivedStateOf(structuralEqualityPolicy()) {
                        stripScrollAmount(clock.longValue, start, end)
                    }
                }
                fading.lyricStripScroll(rtl = isRtl(lineText), rasterizeText = swept == null) { amount.value }
            } else {
                fading
            }
            if (swept != null) {
                SweptLyricLine(
                    line = swept,
                    clock = clock,
                    style = voiceStyle(
                        stripStyle,
                        if (supportsLyricStripMarquee) lineText else text,
                        alignEnd = false,
                        laneLocked = false,
                    ),
                    dimAlpha = { UNSUNG_ALPHA_STRIP },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    showGlow = itemIndex == index && glow > 0.01f,
                    glowAlpha = { if (itemIndex == index) glow else 0f },
                    textMeasurer = textMeasurer,
                    glowCache = glowCache,
                    prewarmGlow = itemIndex == index && glow > 0.01f,
                    feather = itemIndex == index,
                    rise = false,
                    modifier = scrolling,
                )
            } else {
                Text(
                    modifier = scrolling,
                    text = lineText,
                    style = voiceStyle(
                        stripStyle.copy(
                            color = if (itemInstrumental) Color.White.copy(alpha = 0.5f) else Color.White
                        ),
                        lineText,
                        alignEnd = false,
                        laneLocked = false,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        if (!stripRtl) {
            Spacer(Modifier.width(6.dp))
            // Disclosure hint: this strip opens the full lyrics screen.
            Icon(
                imageVector = BitChordIcons.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(14.dp),
            )
        } else {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = BitChordIcons.ChevronRight,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(14.dp)
                    .graphicsLayer { scaleX = -1f },
            )
        }
    }
}

/**
 * Stands in for [CurrentLyricLine] once a lookup has come back empty — shown
 * for a few seconds so it registers, then left to fade rather than snapping
 * out or lingering for the rest of the track.
 */
@Composable
private fun LyricsUnavailableLine(trackKey: Any, modifier: Modifier = Modifier) {
    var visible by remember(trackKey) { mutableStateOf(true) }
    LaunchedEffect(trackKey) {
        delay(LYRICS_UNAVAILABLE_HOLD_MS)
        visible = false
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 0.55f else 0f,
        animationSpec = tween(durationMillis = LYRICS_UNAVAILABLE_FADE_MS),
        label = "lyricsUnavailableAlpha",
    )
    Text(
        text = stringResource(Res.string.lyrics_not_available),
        style = MaterialTheme.typography.titleMedium,
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
            .padding(vertical = 4.dp)
            .graphicsLayer { this.alpha = alpha },
    )
}

/** Stands in for [CurrentLyricLine] while a lookup is still in flight. */
@Composable
private fun LyricsLoadingLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = Color.White.copy(alpha = 0.55f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(vertical = 4.dp),
    )
}

/**
 * Everything the player shows about a lyric translation or romanization, and
 * the two toggles that ask for one — see [rememberLyricsTranslation].
 */
internal class LyricsTranslationUi(
    /** The lines the one-line strip reads: the originals, or their translation. */
    val displayedLyrics: List<LyricLine>,
    /** Drawn small under each original line in the panel; null for none. */
    val subLines: List<LyricLine>?,
    val translationState: LyricsTranslationUiState,
    val romanizationState: LyricsTranslationUiState,
    val showingTranslation: Boolean,
    val showingRomanization: Boolean,
    /** Bumped on every switch between versions — the particle motion's trigger. */
    val transition: Int,
    val reduceMotion: Boolean,
    /** The line naming the lyrics' source, or what the translation is doing. */
    val status: String,
    val toggleTranslation: () -> Unit,
    val toggleRomanization: () -> Unit,
)

/**
 * The translation and romanization state machine behind the lyric panel:
 * which language, what has been asked for, what came back, and which version
 * is on screen. Reset per track, per target language and per lyric sheet.
 */
@Composable
internal fun rememberLyricsTranslation(
    trackId: String,
    lyrics: List<LyricLine>?,
    lyricsSource: LyricsSource?,
    lyricsUnavailable: Boolean,
    /** What the status line says while the lyrics are still being looked up. */
    loadingText: String,
    haptics: Haptics,
): LyricsTranslationUi {
    val reduceTranslationMotion by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val configuredLocale = appLanguageTag()
    val preferredTranslation by PlayerSettings.translationLanguage.collectAsStateWithLifecycle()
    // Settings wins where it has been set; blank means follow the app. Only the
    // app-language path is reduced to a base language — a code chosen in
    // Settings is already exactly what the endpoint wants and narrowing it
    // would throw away the script half of zh-TW. Chinese is the exception on the
    // app path too: bare "zh" comes back Simplified, so the script maps to zh-TW / zh-CN.
    val translationLanguage = remember(configuredLocale, preferredTranslation) {
        preferredTranslation.ifBlank {
            if (LocaleTags.isChineseTag(configuredLocale)) {
                LocaleTags.translationWireTarget(configuredLocale)
            } else {
                Locale.forLanguageTag(configuredLocale).language.ifBlank { "en" }
            }
        }
    }
    val translationLanguageName = remember(configuredLocale, translationLanguage) {
        translationLanguageName(translationLanguage, Locale.forLanguageTag(configuredLocale))
    }
    // Resolved here, in composition, for the callbacks below to show.
    val alreadyInLanguageMessage = stringResource(Res.string.lyrics_already_in_language, translationLanguageName)
    val translationUnavailableMessage = stringResource(Res.string.lyrics_translation_unavailable)
    val alreadyRomanizedMessage = stringResource(Res.string.lyrics_already_romanized)
    val romanizationUnavailableMessage = stringResource(Res.string.lyrics_romanization_unavailable)
    var translationState by remember(trackId, translationLanguage, lyrics) {
        mutableStateOf<LyricsTranslationUiState>(LyricsTranslationUiState.Idle)
    }
    var romanizationState by remember(trackId, translationLanguage, lyrics) {
        mutableStateOf<LyricsTranslationUiState>(LyricsTranslationUiState.Idle)
    }
    var lyricsDisplayMode by remember(trackId, translationLanguage, lyrics) {
        mutableStateOf(LyricsDisplayMode.Original)
    }
    val showingTranslation = lyricsDisplayMode == LyricsDisplayMode.Translated
    val showingRomanization = lyricsDisplayMode == LyricsDisplayMode.Romanized
    var translationTransition by remember(trackId) { mutableIntStateOf(0) }
    var translationJob by remember(trackId, translationLanguage, lyrics) {
        mutableStateOf<Job?>(null)
    }
    var romanizationJob by remember(trackId, translationLanguage, lyrics) {
        mutableStateOf<Job?>(null)
    }
    DisposableEffect(trackId, translationLanguage, lyrics) {
        onDispose {
            translationJob?.cancel()
            romanizationJob?.cancel()
        }
    }
    val displayedLyrics = when (lyricsDisplayMode) {
        LyricsDisplayMode.Translated ->
            (translationState as? LyricsTranslationUiState.Ready)?.lines ?: lyrics.orEmpty()
        LyricsDisplayMode.Romanized ->
            (romanizationState as? LyricsTranslationUiState.Ready)?.lines ?: lyrics.orEmpty()
        LyricsDisplayMode.Original -> lyrics.orEmpty()
    }
    // What the panel draws in small type under each original line, Apple
    // Music style. The panel itself always keeps the original words; only the
    // one-line strip over the scrubber swaps to [displayedLyrics]. One mode at
    // a time by construction — [lyricsDisplayMode] holds a single value.
    val lyricsSubLines = when (lyricsDisplayMode) {
        LyricsDisplayMode.Translated -> (translationState as? LyricsTranslationUiState.Ready)?.lines
        LyricsDisplayMode.Romanized -> (romanizationState as? LyricsTranslationUiState.Ready)?.lines
        LyricsDisplayMode.Original -> null
    }
    val translationScope = rememberCoroutineScope()
    val toggleTranslation: () -> Unit = toggleTranslation@{
        when (val state = translationState) {
            is LyricsTranslationUiState.Ready -> {
                lyricsDisplayMode = if (showingTranslation) {
                    LyricsDisplayMode.Original
                } else {
                    LyricsDisplayMode.Translated
                }
                translationTransition++
                haptics.play(Haptic.Select)
            }
            LyricsTranslationUiState.Loading -> Unit
            LyricsTranslationUiState.SameLanguage -> {
                haptics.play(Haptic.Tap)
                PlayerPlatform.host.showMessage(alreadyInLanguageMessage)
            }
            LyricsTranslationUiState.Idle -> {
                val source = lyrics.orEmpty()
                if (source.isEmpty()) return@toggleTranslation
                haptics.play(Haptic.Tap)
                translationState = LyricsTranslationUiState.Loading
                romanizationJob?.cancel()
                if (romanizationState is LyricsTranslationUiState.Loading) {
                    romanizationState = LyricsTranslationUiState.Idle
                }
                translationJob?.cancel()
                translationJob = translationScope.launch {
                    when (
                        val result = PlayerPlatform.host.translateLyrics(
                            trackId = trackId,
                            lines = source,
                            targetLanguageTag = translationLanguage,
                        )
                    ) {
                        is LyricsTranslationResult.Translated -> {
                            translationState = LyricsTranslationUiState.Ready(result.lines)
                            lyricsDisplayMode = LyricsDisplayMode.Translated
                            translationTransition++
                            haptics.play(Haptic.ToggleOn)
                        }
                        is LyricsTranslationResult.SameLanguage -> {
                            translationState = LyricsTranslationUiState.SameLanguage
                            PlayerPlatform.host.showMessage(alreadyInLanguageMessage)
                        }
                        LyricsTranslationResult.Unavailable -> {
                            translationState = LyricsTranslationUiState.Idle
                            PlayerPlatform.host.showMessage(translationUnavailableMessage)
                        }
                    }
                }
            }
        }
    }
    val toggleRomanization: () -> Unit = toggleRomanization@{
        when (val state = romanizationState) {
            is LyricsTranslationUiState.Ready -> {
                lyricsDisplayMode = if (showingRomanization) {
                    LyricsDisplayMode.Original
                } else {
                    LyricsDisplayMode.Romanized
                }
                translationTransition++
                haptics.play(Haptic.Select)
            }
            LyricsTranslationUiState.Loading -> Unit
            LyricsTranslationUiState.SameLanguage -> {
                haptics.play(Haptic.Tap)
                PlayerPlatform.host.showMessage(alreadyRomanizedMessage)
            }
            LyricsTranslationUiState.Idle -> {
                val source = lyrics.orEmpty()
                if (source.isEmpty()) return@toggleRomanization
                haptics.play(Haptic.Tap)
                romanizationState = LyricsTranslationUiState.Loading
                translationJob?.cancel()
                if (translationState is LyricsTranslationUiState.Loading) {
                    translationState = LyricsTranslationUiState.Idle
                }
                romanizationJob?.cancel()
                romanizationJob = translationScope.launch {
                    when (
                        val result = PlayerPlatform.host.romanizeLyrics(
                            trackId = trackId,
                            lines = source,
                            targetLanguageTag = translationLanguage,
                        )
                    ) {
                        is LyricsRomanizationResult.Romanized -> {
                            romanizationState = LyricsTranslationUiState.Ready(result.lines)
                            lyricsDisplayMode = LyricsDisplayMode.Romanized
                            translationTransition++
                            haptics.play(Haptic.ToggleOn)
                        }
                        LyricsRomanizationResult.AlreadyRomanized -> {
                            romanizationState = LyricsTranslationUiState.SameLanguage
                            PlayerPlatform.host.showMessage(alreadyRomanizedMessage)
                        }
                        LyricsRomanizationResult.Unavailable -> {
                            romanizationState = LyricsTranslationUiState.Idle
                            PlayerPlatform.host.showMessage(romanizationUnavailableMessage)
                        }
                    }
                }
            }
        }
    }
    // The one line that sits above the scrubber while the lyrics are open: which
    // of the providers the timings came from, or what the translation is doing.
    // Worked out once for both layouts — the portrait player puts it over its
    // half-player, the landscape one under its lyric column — so the two can
    // never disagree about what it says.
    val status = when {
        translationState is LyricsTranslationUiState.Loading ->
            stringResource(Res.string.translating_lyrics_to, translationLanguageName)
        romanizationState is LyricsTranslationUiState.Loading ->
            stringResource(Res.string.romanizing_lyrics)
        showingTranslation ->
            stringResource(Res.string.lyrics_translated_to, translationLanguageName)
        showingRomanization ->
            stringResource(Res.string.lyrics_romanized)
        translationState is LyricsTranslationUiState.SameLanguage ->
            stringResource(Res.string.lyrics_already_in_language, translationLanguageName)
        romanizationState is LyricsTranslationUiState.SameLanguage ->
            stringResource(Res.string.lyrics_already_romanized)
        lyricsSource != null -> stringResource(Res.string.lyrics_by, lyricsSource.label)
        lyricsUnavailable -> stringResource(Res.string.no_lyrics_found)
        lyrics.isNullOrEmpty() -> loadingText
        else -> stringResource(Res.string.lyrics_saved_with_download)
    }

    return LyricsTranslationUi(
        displayedLyrics = displayedLyrics,
        subLines = lyricsSubLines,
        translationState = translationState,
        romanizationState = romanizationState,
        showingTranslation = showingTranslation,
        showingRomanization = showingRomanization,
        transition = translationTransition,
        reduceMotion = reduceTranslationMotion,
        status = status,
        toggleTranslation = toggleTranslation,
        toggleRomanization = toggleRomanization,
    )
}
