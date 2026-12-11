export const LYRICS_SOURCES = [
  { id: 'lrc-red', label: 'lrc.red', detail: 'Apple timings by recording, syllable by syllable', wordSynced: true },
  { id: 'bini', label: 'BiniLyrics', detail: 'The same Apple timings, matched on the recording itself', wordSynced: true },
  { id: 'better-lyrics', label: 'BetterLyrics', detail: 'Apple Music timings, word by word', wordSynced: true },
  { id: 'better-lyrics-portato', label: 'BetterLyrics Portato', detail: 'QQ Music karaoke timings through BetterLyrics', wordSynced: true },
  { id: 'lyrics-plus', label: 'LyricsPlus', detail: 'Syllable by syllable, on community mirrors', wordSynced: true },
  { id: 'unison', label: 'Unison', detail: 'Contributed by listeners, so it has what nobody licensed', wordSynced: true },
  { id: 'youtube-captions', label: 'YouTube captions', detail: 'Timed captions matched to the exact playing video', wordSynced: false },
  { id: 'youtube-music', label: 'YouTube Music', detail: 'Timed lyrics from the playing video’s Lyrics tab', wordSynced: false },
  { id: 'kugou', label: 'KuGou', detail: 'Whole lines, strong outside the English catalogue', wordSynced: false },
  { id: 'lrclib', label: 'LRCLIB', detail: 'Whole lines only, and always up', wordSynced: false },
  { id: 'genius', label: 'Genius', detail: 'Plain text fallback, massive web catalogue', wordSynced: false },
] as const;

export type LyricsSourceId = (typeof LYRICS_SOURCES)[number]['id'];

export const sourceById = (id: string) => LYRICS_SOURCES.find((s) => s.id === id);

export function orderedSources(saved: readonly string[]): LyricsSourceId[] {
  const offered = LYRICS_SOURCES.map((s) => s.id);
  const result = [...new Set(saved)].filter((id): id is LyricsSourceId => (offered as readonly string[]).includes(id));
  offered.forEach((id, index) => {
    if (result.includes(id)) return;
    const before = offered.slice(0, index).reverse().find((b) => result.includes(b));
    result.splice(before ? result.indexOf(before) + 1 : 0, 0, id);
  });
  return result;
}

const ATMOS_TAG = /\b(?:dolby\s*atmos|atmos|spatial\s*audio|360\s*reality\s*audio)\b/i;
const AUDIO_EXT = /\.(?:flac|m4a|mp3|wav|alac|aac|ogg|opus|dsf|dff)$/i;

const NOISE_PATTERNS = [
  /\s*[([]\s*(?:feat|ft|featuring|with|prod\.?|produced by)\b[^)\]]*[)\]]/gi,
  /\s+(?:feat|ft|featuring)\.?\s+.*$/gi,
  /\s*[([]\s*(?:dolby\s*atmos|atmos|spatial\s*audio|360\s*reality\s*audio|hi-?res(?:\s*lossless)?|lossless|master|mqa|dsd\d*|alac|flac|\d{2}-?bit(?:\/\d+(?:\.\d+)?\s*khz)?|\d+(?:\.\d+)?\s*khz)\s*[)\]]/gi,
  /\s*-\s*(?:dolby\s*atmos|spatial\s*audio|hi-?res|lossless|master)\b.*$/gi,
  /\s*[([]\s*(?:official\s*)?(?:music\s*)?(?:video|audio|visuali[sz]er|lyrics?\s*video|lyrics?|m\/?v|hd|hq|4k|8k|full\s*song|explicit|clean)\s*[)\]]/gi,
  /\s*[([]\s*official\s*[)\]]/gi,
];

/** Detects whether the playing track is a Dolby Atmos / Spatial Audio master. */
export function isDolbyAtmosTrack(title: string, album?: string | null): boolean {
  return ATMOS_TAG.test(title) || (!!album && ATMOS_TAG.test(album));
}

/** Cleans album name from Atmos/Hi-Res tags when falling back to standard catalog search. */
export function cleanAlbumForSearch(album: string | null): string | null {
  if (!album) return null;
  const cleaned = album
    .replace(/\s*[([]\s*(?:dolby\s*atmos|atmos|spatial\s*audio|hi-?res(?:\s*lossless)?|lossless|master|deluxe(?:\s*edition)?|\d{2}-?bit.*?)\s*[)\]]/gi, ' ')
    .replace(/\s+/g, ' ')
    .trim();
  return cleaned || null;
}

/** Super-cleans track titles for lyrics lookup while preserving version tags (live, remix, acoustic). */
export function forLyricsSearch(title: string): string {
  let name = title.replace(AUDIO_EXT, '');
  for (const pattern of NOISE_PATTERNS) {
    name = name.replace(pattern, ' ');
  }
  const cleaned = name
    .replace(/\s+/g, ' ')
    .trim()
    .replace(/[,\-–—|]+$/, '')
    .trim();
  return cleaned || title.trim();
}

/** Strips "- Topic", "VEVO", and featured artist tails from artist names. */
export function artistForLyricsSearch(artist: string): string {
  const cleaned = artist
    .replace(/\s*-\s*Topic$/i, '')
    .replace(/VEVO$/i, '')
    .replace(/\s+(?:feat|ft|featuring)\.?\s+.*$/i, '')
    .replace(/\s+/g, ' ')
    .trim();
  return cleaned || artist.trim();
}
