import { isInstrumentalNotice, withBackgroundVocals, type LyricLine } from './model';
import { lyricsGet } from './http';
import type { Parsed } from './parse';
import * as providers from './providers';
import { enabledSources, useLyricsSettings } from './settings';
import {
  artistForLyricsSearch,
  cleanAlbumForSearch,
  forLyricsSearch,
  isDolbyAtmosTrack,
  sourceById,
  type LyricsSourceId,
} from './sources';
import { writeTtml } from './ttml';

export interface LyricsTrack {
  videoId: string;
  title: string;
  artist: string;
  durationMs: number;
  album: string | null;
}

export interface LyricsResult {
  source: LyricsSourceId;
  label: string;
  lines: LyricLine[];
  ttml: string;
  wordSynced: boolean;
  synced: boolean;
  /** True when matched against the Dolby Atmos recording / exact Atmos timing. */
  atmosMatched?: boolean;
}

export type SourceState = 'pending' | 'found' | 'missing';

const IDENTIFY_TIMEOUT_MS = 3000;
const PROVIDER_TIMEOUT_MS = 10000;
const CACHE_TTL_MS = 12 * 60 * 60_000;

const isrcs = new Map<string, string>();
function remember(videoId: string, isrc: string | null | undefined) {
  if (!isrc || !videoId) return;
  isrcs.delete(videoId);
  isrcs.set(videoId, isrc);
  if (isrcs.size > 100) isrcs.delete(isrcs.keys().next().value!);
}

const cache = new Map<string, { at: number; result: LyricsResult | null; all: LyricsResult[] }>();
const inFlight = new Map<string, Promise<LyricsResult | null>>();

export function forgetLyrics() {
  cache.clear();
  inFlight.clear();
}

function toResult(source: LyricsSourceId, parsed: Parsed, atmosMatched = false): LyricsResult {
  const lines = withBackgroundVocals(parsed.lines);
  return {
    source,
    label: sourceById(source)?.label ?? source,
    lines,
    ttml: parsed.ttml ?? writeTtml(lines),
    wordSynced: lines.some((l) => l.words.length),
    synced: lines.some((l) => l.timeMs > 0 || l.words.length),
    atmosMatched,
  };
}

/**
 * Scores a result so that:
 * 1. Dolby Atmos matched recordings outrank standard stereo versions (prevents timing delay).
 * 2. Word-synced > Line-synced > Plain text.
 * 3. User's configured provider priority breaks ties.
 */
function scoreResult(r: LyricsResult, priorityIndex: number, preferSyllables: boolean): number {
  let score = 0;
  if (r.atmosMatched) score += 10_000;
  if (r.wordSynced) score += preferSyllables ? 5_000 : 3_000;
  else if (r.synced) score += 2_000;
  // Higher priority (smaller index) gets a tie-breaker bonus
  score += Math.max(0, 500 - priorityIndex * 10);
  return score;
}

function withTimeout<T>(promise: Promise<T>, ms: number): Promise<T | null> {
  return Promise.race([promise, new Promise<null>((resolve) => setTimeout(() => resolve(null), ms))]);
}

export interface LookupOptions {
  only?: LyricsSourceId;
  onSource?: (source: LyricsSourceId, state: SourceState) => void;
  /** Fires immediately when the first source is found, and again whenever a better or additional source completes. */
  onProgress?: (bestSoFar: LyricsResult, allFound: LyricsResult[]) => void;
}

const RETRYABLE_SOURCES = new Set<LyricsSourceId>([
  'lrc-red',
  'bini',
  'better-lyrics',
  'better-lyrics-portato',
  'lyrics-plus',
  'unison',
  'kugou',
  'lrclib',
]);

export async function lookupLyrics(track: LyricsTrack, options: LookupOptions = {}): Promise<LyricsResult | null> {
  const { only, onSource, onProgress } = options;
  const sequence = only ? [only] : enabledSources();
  if (!sequence.length) return null;
  const { preferSyllables } = useLyricsSettings.getState();
  const isAtmos = isDolbyAtmosTrack(track.title, track.album);
  const key = `${track.videoId}|${track.durationMs}|${track.title}|${track.artist}|${isAtmos}|${only ?? ''}|${sequence.join(',')}|${preferSyllables}`;

  const cached = cache.get(key);
  if (cached && Date.now() - cached.at < CACHE_TTL_MS) {
    if (cached.result && onProgress) onProgress(cached.result, cached.all);
    return cached.result;
  }

  const existingFlight = inFlight.get(key);
  if (existingFlight) return existingFlight;

  const task = (async (): Promise<LyricsResult | null> => {
    const cleanTitle = forLyricsSearch(track.title);
    const cleanArtist = artistForLyricsSearch(track.artist);
    const cleanAlbum = cleanAlbumForSearch(track.album);

    // For Dolby Atmos tracks, preserve the original Atmos album & exact duration first so Bini/Apple APIs resolve the Atmos ISRC
    const primaryQuery: providers.LyricsQuery = {
      videoId: track.videoId,
      title: cleanTitle,
      artist: cleanArtist,
      durationMs: track.durationMs,
      album: isAtmos ? (track.album ?? cleanAlbum) : cleanAlbum,
      isrc: isrcs.get(track.videoId) ?? null,
      isAtmos,
    };

    // Step 1: Identify exact recording ISRC (separates Dolby Atmos master ISRC from Stereo ISRC)
    let hit: providers.BiniHit | null = null;
    if (!primaryQuery.isrc && sequence.includes('bini')) {
      hit = await withTimeout(providers.biniIdentify(primaryQuery).catch(() => null), IDENTIFY_TIMEOUT_MS);
      // If Atmos album string missed, try cleaned album with exact duration
      if (!hit?.isrc && isAtmos && cleanAlbum && cleanAlbum !== primaryQuery.album) {
        hit = await withTimeout(
          providers.biniIdentify({ ...primaryQuery, album: cleanAlbum }).catch(() => null),
          IDENTIFY_TIMEOUT_MS,
        );
      }
      if (hit?.isrc) {
        remember(track.videoId, hit.isrc);
        primaryQuery.isrc = hit.isrc;
      }
    }

    const documents = new Map<string, Promise<string | null>>();
    const get: providers.SharedGet = (url) => {
      let pending = documents.get(url);
      if (!pending) {
        pending = lyricsGet(url);
        documents.set(url, pending);
      }
      return pending;
    };

    const fetchFrom = (
      source: LyricsSourceId,
      q: providers.LyricsQuery,
      biniHit: providers.BiniHit | null,
    ): Promise<Parsed | null> => {
      switch (source) {
        case 'lrc-red':
          return providers.lrcRed(q, get);
        case 'bini':
          return providers.bini(q, get, biniHit).then((found) => {
            remember(track.videoId, found?.isrc);
            return found;
          });
        case 'better-lyrics':
          return providers.betterLyrics(q);
        case 'better-lyrics-portato':
          return providers.betterLyricsPortato(q);
        case 'lyrics-plus':
          return providers.lyricsPlus(q);
        case 'unison':
          return providers.unison(q);
        case 'youtube-captions':
          return providers.youtubeCaptions(q);
        case 'youtube-music':
          return providers.youtubeMusicLyrics(q);
        case 'kugou':
          return providers.kugou(q);
        case 'lrclib':
          return providers.lrclib(q);
        case 'genius':
          return providers.genius(q);
      }
    };

    // Track all results progressively without stopping early
    const foundBySource = new Map<LyricsSourceId, LyricsResult>();
    let currentBest: LyricsResult | null = null;
    let currentBestScore = -1;

    const recordCandidate = (source: LyricsSourceId, result: LyricsResult) => {
      const priorityIndex = sequence.indexOf(source);
      const candidateScore = scoreResult(result, priorityIndex === -1 ? 99 : priorityIndex, preferSyllables);
      const existing = foundBySource.get(source);

      // Keep the better version for this specific source (e.g., Atmos version over fallback)
      if (!existing || candidateScore > scoreResult(existing, priorityIndex === -1 ? 99 : priorityIndex, preferSyllables)) {
        foundBySource.set(source, result);
      }

      if (!currentBest || candidateScore > currentBestScore) {
        currentBest = result;
        currentBestScore = candidateScore;
      }

      onSource?.(source, 'found');
      if (currentBest) {
        const orderedFound = sequence
          .map((id) => foundBySource.get(id))
          .filter((r): r is LyricsResult => !!r);
        onProgress?.(currentBest, orderedFound);
      }
    };

    // Query each provider: first with exact Atmos/duration lock, and if missed on retryable sources, immediately try relaxed fallback
    const runFullSearchForSource = async (source: LyricsSourceId): Promise<void> => {
      onSource?.(source, 'pending');

      // Pass A: Exact match (Atmos-locked duration <= 3s when isAtmos is true)
      const parsedPrimary = await withTimeout(
        fetchFrom(source, primaryQuery, hit).catch(() => null),
        PROVIDER_TIMEOUT_MS,
      );

      if (parsedPrimary?.lines.some((l) => l.text.trim()) && !isInstrumentalNotice(parsedPrimary.lines)) {
        // Marked as atmosMatched if the track is Atmos and this source matched within strict Atmos constraints
        const matchedAtmos = isAtmos && source !== 'genius' && source !== 'youtube-captions' && source !== 'youtube-music';
        recordCandidate(source, toResult(source, parsedPrimary, matchedAtmos));
        return;
      }

      // Pass B: Relaxed fallback (drop album & duration lock) if Pass A missed, so we still get lyrics if no Atmos-specific version exists
      if (RETRYABLE_SOURCES.has(source) && (primaryQuery.album !== null || primaryQuery.durationMs > 0)) {
        const relaxedQuery: providers.LyricsQuery = {
          ...primaryQuery,
          album: null,
          durationMs: 0,
          isAtmos: false,
        };
        const parsedFallback = await withTimeout(
          fetchFrom(source, relaxedQuery, null).catch(() => null),
          PROVIDER_TIMEOUT_MS,
        );

        if (parsedFallback?.lines.some((l) => l.text.trim()) && !isInstrumentalNotice(parsedFallback.lines)) {
          recordCandidate(source, toResult(source, parsedFallback, false));
          return;
        }
      }

      if (!foundBySource.has(source)) {
        onSource?.(source, 'missing');
      }
    };

    // Fire ALL enabled sources simultaneously and wait until EVERY single source finishes
    await Promise.allSettled(sequence.map((source) => runFullSearchForSource(source)));

    const allFound = sequence
      .map((id) => foundBySource.get(id))
      .filter((r): r is LyricsResult => !!r);

    cache.set(key, { at: Date.now(), result: currentBest, all: allFound });
    return currentBest;
  })();

  inFlight.set(key, task);
  try {
    return await task;
  } finally {
    inFlight.delete(key);
  }
}
