import { useQuery } from '@tanstack/react-query';
import { create } from 'zustand';
import { usePlayer } from '@/state/player';
import { queryClient } from '@/lib/queryClient';
import { onGranted } from './http';
import { forgetLyrics, lookupLyrics, type LyricsResult, type SourceState } from './repository';
import { useLyricsSettings } from './settings';
import type { LyricsSourceId } from './sources';

/** Per track: the provider the user picked in the panel, how each provider's search went, and all found results. */
interface LyricsUi {
  picked: Record<string, LyricsSourceId>;
  states: Record<string, Partial<Record<LyricsSourceId, SourceState>>>;
  resultsBySource: Record<string, Partial<Record<LyricsSourceId, LyricsResult>>>;
  pick: (videoId: string, source: LyricsSourceId | null) => void;
}

export const useLyricsUi = create<LyricsUi>()((set) => ({
  picked: {},
  states: {},
  resultsBySource: {},
  pick: (videoId, source) =>
    set((s) => {
      const picked = { ...s.picked };
      if (source) picked[videoId] = source;
      else delete picked[videoId];
      return { picked };
    }),
}));

// A host the extension was refused for has been allowed: ask again.
onGranted(() => {
  forgetLyrics();
  void queryClient.invalidateQueries({ queryKey: ['lyrics'] });
});

function reportState(videoId: string, source: LyricsSourceId, state: SourceState) {
  useLyricsUi.setState((s) => ({
    states: { ...s.states, [videoId]: { ...s.states[videoId], [source]: state } },
  }));
}

function reportProgress(videoId: string, allFound: LyricsResult[]) {
  const mapped: Partial<Record<LyricsSourceId, LyricsResult>> = {};
  for (const item of allFound) {
    mapped[item.source] = item;
  }
  useLyricsUi.setState((s) => ({
    resultsBySource: { ...s.resultsBySource, [videoId]: mapped },
  }));
}

/** The playing track's lyrics, streaming the first hit immediately while remaining providers finish searching. */
export function useLyrics() {
  const videoId = usePlayer((s) => s.nowPlaying?.videoId ?? null);
  const title = usePlayer((s) => s.nowPlaying?.title ?? '');
  const artist = usePlayer((s) => s.nowPlaying?.artist ?? '');
  const only = useLyricsUi((s) => (videoId ? s.picked[videoId] : undefined));
  const order = useLyricsSettings((s) => s.order.filter((id) => !s.disabled.includes(id)).join(','));
  const preferSyllables = useLyricsSettings((s) => s.preferSyllables);

  const queryKey = ['lyrics', videoId, title, artist, only ?? null, order, preferSyllables] as const;

  return useQuery<LyricsResult | null>({
    queryKey,
    enabled: !!videoId && !!title,
    staleTime: Infinity,
    gcTime: 30 * 60_000,
    retry: false,
    queryFn: () => {
      const player = usePlayer.getState();
      const entry = player.queue[player.index];
      const durationSec = entry?.track.durationSec || player.nowPlaying?.durationSec || 0;
      const currentVideoId = videoId!;

      return lookupLyrics(
        {
          videoId: currentVideoId,
          title,
          artist,
          durationMs: Math.round(durationSec * 1000),
          album: entry?.track.album?.name ?? null,
        },
        {
          ...(only && { only }),
          onSource: (source, state) => reportState(currentVideoId, source, state),
          onProgress: (bestSoFar, allFound) => {
            reportProgress(currentVideoId, allFound);
            // Push the first found result to the UI immediately, and auto-upgrade if a better/Atmos match arrives later
            queryClient.setQueryData<LyricsResult | null>(queryKey, bestSoFar);
          },
        },
      );
    },
  });
}
