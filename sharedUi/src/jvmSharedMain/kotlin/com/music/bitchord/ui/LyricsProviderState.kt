package com.music.bitchord.ui

/** What the current track's provider picker already knows without another request. */
enum class LyricsProviderState {
    NOT_FETCHED,
    FETCHING,
    FOUND,
    NOT_FOUND,
}

data class LyricsProviderPreview(
    val trackHeader: String,
    val durationText: String,
    val syncTypeLabel: String,
    val isWordSynced: Boolean = false,
    val previewLines: List<String> = emptyList(),
)
