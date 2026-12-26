package com.music.bitchord.ui.player

import com.music.bitchord.data.lyrics.LyricLine

/** Keep every unfinished vocal visible, including overlaps spanning more than two rows. */
internal fun activeLyricRows(lines: List<LyricLine>, positionMs: Long): List<Int> {
    val latest = lines.indexOfLast { it.timeMs <= positionMs }
    if (latest < 0) return emptyList()
    return (0..latest).filter { index ->
        val line = lines[index]
        index == latest || (!line.isGap &&
            (line.hasKnownEnd || line.background?.hasKnownEnd == true) &&
            line.timeMs <= positionMs && positionMs < line.endMs)
    }
}

/**
 * Scroll anchor for [LyricsPanel]: the earliest unfinished *lead* vocal.
 * Unlike [activeLyricRows], a lingering background echo (`x-bg`) keeps its row
 * lit without holding the list back once the next lead line has started.
 */
internal fun leadScrollAnchorRow(lines: List<LyricLine>, positionMs: Long): Int {
    val latest = lines.indexOfLast { it.timeMs <= positionMs }
    if (latest < 0) return -1
    for (index in 0..latest) {
        val line = lines[index]
        if (index == latest || (!line.isGap && line.hasKnownEnd &&
            line.timeMs <= positionMs && positionMs < line.leadEndMs)
        ) {
            return index
        }
    }
    return latest
}
