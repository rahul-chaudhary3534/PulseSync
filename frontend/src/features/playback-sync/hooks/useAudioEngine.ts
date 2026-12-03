import { useCallback, useEffect, useRef, useState } from 'react';
import { clampNumber } from '../utils/playbackHelpers';

export interface AudioEngineHandle {
  loadedUrl: string | null;
  currentTime: number;
  duration: number;
  isPlaying: boolean;
  isBuffering: boolean;
  hasEnded: boolean;
  volume: number;
  muted: boolean;
  audioError: string | null;
  autoplayBlocked: boolean;
  loadTrack: (url: string | null) => void;
  play: () => Promise<boolean>;
  pause: () => void;
  seek: (seconds: number) => void;
  setPlaybackRate: (rate: number) => boolean;
  setVolume: (vol: number) => void;
  toggleMute: () => void;
  getCurrentTime: () => number;
  unlockAutoplay: () => Promise<boolean>;
}

function describeMediaError(error: MediaError | null): string {
  if (!error) return 'Failed to load audio stream.';
  switch (error.code) {
    case MediaError.MEDIA_ERR_ABORTED:
      return 'Audio loading was aborted.';
    case MediaError.MEDIA_ERR_NETWORK:
      return 'A network error interrupted audio playback.';
    case MediaError.MEDIA_ERR_DECODE:
      return 'Audio stream could not be decoded.';
    case MediaError.MEDIA_ERR_SRC_NOT_SUPPORTED:
      return 'Audio format or source URL is unsupported or unavailable.';
    default:
      return 'Unable to play this audio track.';
  }
}

export function useAudioEngine(): AudioEngineHandle {
  const audioRef = useRef<HTMLAudioElement | null>(null);
  const loadedUrlRef = useRef<string | null>(null);

  const [loadedUrl, setLoadedUrl] = useState<string | null>(null);
  const [currentTime, setCurrentTime] = useState<number>(0);
  const [duration, setDuration] = useState<number>(0);
  const [isPlaying, setIsPlaying] = useState<boolean>(false);
  const [isBuffering, setIsBuffering] = useState<boolean>(false);
  const [hasEnded, setHasEnded] = useState<boolean>(false);
  const [volume, setVolumeState] = useState<number>(0.8);
  const [muted, setMuted] = useState<boolean>(false);
  const [audioError, setAudioError] = useState<string | null>(null);
  const [autoplayBlocked, setAutoplayBlocked] = useState<boolean>(false);

  useEffect(() => {
    const audio = new Audio();
    audio.preload = 'auto';
    audio.volume = 0.8;
    audioRef.current = audio;

    const onTimeUpdate = () => setCurrentTime(audio.currentTime || 0);
    const onLoadedMetadata = () => {
      if (Number.isFinite(audio.duration)) {
        setDuration(audio.duration);
      }
      setAudioError(null);
    };
    const onPlay = () => {
      setIsPlaying(true);
      setHasEnded(false);
      setAutoplayBlocked(false);
    };
    const onPause = () => {
      setIsPlaying(false);
    };
    const onWaiting = () => setIsBuffering(true);
    const onPlaying = () => {
      setIsBuffering(false);
      setIsPlaying(true);
      setAudioError(null);
    };
    const onCanPlay = () => setIsBuffering(false);
    const onEnded = () => {
      setIsPlaying(false);
      setIsBuffering(false);
      setHasEnded(true);
    };
    const onError = () => {
      setIsBuffering(false);
      setIsPlaying(false);
      setAudioError(describeMediaError(audio.error));
    };

    audio.addEventListener('timeupdate', onTimeUpdate);
    audio.addEventListener('loadedmetadata', onLoadedMetadata);
    audio.addEventListener('play', onPlay);
    audio.addEventListener('pause', onPause);
    audio.addEventListener('waiting', onWaiting);
    audio.addEventListener('playing', onPlaying);
    audio.addEventListener('canplay', onCanPlay);
    audio.addEventListener('ended', onEnded);
    audio.addEventListener('error', onError);

    return () => {
      audio.pause();
      audio.removeEventListener('timeupdate', onTimeUpdate);
      audio.removeEventListener('loadedmetadata', onLoadedMetadata);
      audio.removeEventListener('play', onPlay);
      audio.removeEventListener('pause', onPause);
      audio.removeEventListener('waiting', onWaiting);
      audio.removeEventListener('playing', onPlaying);
      audio.removeEventListener('canplay', onCanPlay);
      audio.removeEventListener('ended', onEnded);
      audio.removeEventListener('error', onError);
      audio.src = '';
      audioRef.current = null;
    };
  }, []);

  const loadTrack = useCallback((url: string | null) => {
    const audio = audioRef.current;
    if (!audio) return;
    if (!url) {
      loadedUrlRef.current = null;
      setLoadedUrl(null);
      audio.removeAttribute('src');
      audio.load();
      setAudioError('No valid audio URL provided for this track.');
      return;
    }
    if (loadedUrlRef.current === url) return;

    loadedUrlRef.current = url;
    setLoadedUrl(url);
    setAudioError(null);
    setHasEnded(false);
    setCurrentTime(0);
    audio.src = url;
    audio.load();
  }, []);

  const play = useCallback(async (): Promise<boolean> => {
    const audio = audioRef.current;
    if (!audio || !loadedUrlRef.current) return false;
    try {
      await audio.play();
      setAutoplayBlocked(false);
      setAudioError(null);
      return true;
    } catch (err) {
      const name = err instanceof DOMException ? err.name : '';
      if (name === 'NotAllowedError') {
        setAutoplayBlocked(true);
      } else if (name !== 'AbortError') {
        setAudioError(err instanceof Error ? err.message : 'Unable to start audio playback.');
      }
      return false;
    }
  }, []);

  const pause = useCallback(() => {
    const audio = audioRef.current;
    if (!audio) return;
    audio.pause();
  }, []);

  const seek = useCallback((seconds: number) => {
    const audio = audioRef.current;
    if (!audio) return;
    const max = Number.isFinite(audio.duration) && audio.duration > 0 ? audio.duration : seconds;
    const safe = clampNumber(seconds, 0, max);
    try {
      audio.currentTime = safe;
      setCurrentTime(safe);
    } catch {
      // Ignore seek before metadata is ready; sync loop will re-apply once ready
    }
  }, []);

  const setPlaybackRate = useCallback((rate: number): boolean => {
    const audio = audioRef.current;
    if (!audio) return false;
    try {
      audio.playbackRate = clampNumber(rate, 0.5, 2.0);
      return true;
    } catch {
      return false;
    }
  }, []);

  const setVolume = useCallback((vol: number) => {
    const audio = audioRef.current;
    const clamped = clampNumber(vol, 0, 1);
    setVolumeState(clamped);
    if (audio) {
      audio.volume = clamped;
      if (clamped > 0 && audio.muted) {
        audio.muted = false;
        setMuted(false);
      }
    }
  }, []);

  const toggleMute = useCallback(() => {
    const audio = audioRef.current;
    if (!audio) return;
    const next = !audio.muted;
    audio.muted = next;
    setMuted(next);
  }, []);

  const getCurrentTime = useCallback(() => {
    return audioRef.current?.currentTime ?? 0;
  }, []);

  const unlockAutoplay = useCallback(async () => {
    return play();
  }, [play]);

  return {
    loadedUrl,
    currentTime,
    duration,
    isPlaying,
    isBuffering,
    hasEnded,
    volume,
    muted,
    audioError,
    autoplayBlocked,
    loadTrack,
    play,
    pause,
    seek,
    setPlaybackRate,
    setVolume,
    toggleMute,
    getCurrentTime,
    unlockAutoplay,
  };
}
