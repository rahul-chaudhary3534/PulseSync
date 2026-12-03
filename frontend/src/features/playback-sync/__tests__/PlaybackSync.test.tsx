import { act, render, renderHook, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MusicPlayer } from '../components/MusicPlayer';
import { useAudioEngine } from '../hooks/useAudioEngine';
import { playbackService } from '../services/playbackService';
import { playbackSocketService } from '../services/playbackSocketService';
import type { PlaybackState } from '../types/playback.types';
import { computeClockOffsetSample, smoothClockSamples } from '../utils/clockUtils';
import { computeExpectedPositionSeconds, evaluateDrift } from '../utils/driftCalculator';

vi.mock('../../../shared/hooks/useAuth', () => ({
  useAuth: () => ({
    session: {
      token: 'test-token',
      userId: 'user-1',
      displayName: 'Alex',
      globalRole: 'USER',
    },
    loading: false,
    wsStatus: 'connected',
    signInAsListener: vi.fn(),
    switchProfile: vi.fn(),
  }),
}));

vi.mock('../../../shared/hooks/useToast', () => ({
  useToast: () => ({
    addToast: vi.fn(),
    dismissToast: vi.fn(),
  }),
}));

class MockAudioElement {
  src = '';
  preload = 'auto';
  volume = 0.8;
  muted = false;
  currentTime = 0;
  duration = 200;
  playbackRate = 1.0;
  error: MediaError | null = null;
  paused = true;
  private listeners = new Map<string, Set<() => void>>();

  addEventListener(event: string, cb: () => void) {
    if (!this.listeners.has(event)) this.listeners.set(event, new Set());
    this.listeners.get(event)?.add(cb);
  }

  removeEventListener(event: string, cb: () => void) {
    this.listeners.get(event)?.delete(cb);
  }

  emit(event: string) {
    this.listeners.get(event)?.forEach((cb) => cb());
  }

  load() {
    this.emit('loadedmetadata');
  }

  removeAttribute() {
    this.src = '';
  }

  play = vi.fn().mockImplementation(async () => {
    this.paused = false;
    this.emit('play');
    this.emit('playing');
  });

  pause = vi.fn().mockImplementation(() => {
    this.paused = true;
    this.emit('pause');
  });
}

const baseState: PlaybackState = {
  roomId: 'room-1',
  trackId: 'track-1',
  trackTitle: 'Horizon Pulse (Demo 1)',
  trackArtist: 'SoundHelix Electronic',
  trackAudioUrl: 'https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3',
  trackArtworkUrl: '',
  trackDurationSeconds: 200,
  trackLicenseInfo: 'Free Demo Audio',
  playbackStatus: 'PAUSED',
  positionSeconds: 45,
  serverTimestamp: Date.now(),
  sequenceNumber: 5,
  playbackRate: 1.0,
  computedCurrentPositionSeconds: 45,
};

describe('Playback Sync Frontend', () => {
  let mockAudio: MockAudioElement;

  beforeEach(() => {
    vi.restoreAllMocks();
    mockAudio = new MockAudioElement();
    vi.stubGlobal('Audio', vi.fn(() => mockAudio));
  });

  it('computes and smooths client-server clock offset using RTT filtering', () => {
    const sampleFast1 = computeClockOffsetSample(1000, 10, 30, 1508, 1512);
    const sampleFast2 = computeClockOffsetSample(1100, 30, 50, 1608, 1612);
    expect(sampleFast1.rttMs).toBe(16);
    expect(sampleFast1.offsetMs).toBe(500);

    const sampleSlow = computeClockOffsetSample(2000, 50, 250, 2900, 2900);
    const smoothed = smoothClockSamples([sampleSlow, sampleFast1, sampleFast2]);
    expect(smoothed.offsetMs).toBe(500);
    expect(smoothed.rttMs).toBe(16);
  });

  it('calculates expected playback position and evaluates drift correction thresholds', () => {
    const serverNow = 10_000;
    const expected = computeExpectedPositionSeconds(
      { ...baseState, playbackStatus: 'PLAYING', positionSeconds: 30, serverTimestamp: 5_000 },
      serverNow
    );
    expect(expected).toBe(35);

    // Below 100ms -> no correction
    expect(evaluateDrift(35.04, 35.0).action).toBe('NONE');
    // Between 100ms and 500ms -> rate adjust
    const slight = evaluateDrift(35.3, 35.0);
    expect(slight.action).toBe('RATE_ADJUST');
    expect(slight.recommendedRate).toBeGreaterThan(1.0);
    // Above 500ms -> hard seek
    expect(evaluateDrift(36.2, 35.0).action).toBe('HARD_SEEK');
  });

  it('initializes audio engine, plays, pauses, seeks, and detects autoplay rejection', async () => {
    const { result } = renderHook(() => useAudioEngine());

    act(() => {
      result.current.loadTrack(baseState.trackAudioUrl);
      result.current.seek(45);
    });
    expect(mockAudio.currentTime).toBe(45);

    await act(async () => {
      const ok = await result.current.play();
      expect(ok).toBe(true);
    });
    expect(result.current.isPlaying).toBe(true);

    act(() => {
      result.current.pause();
    });
    expect(result.current.isPlaying).toBe(false);

    // Autoplay blocked handling
    mockAudio.play.mockRejectedValueOnce(new DOMException('Autoplay blocked', 'NotAllowedError'));
    await act(async () => {
      const ok = await result.current.play();
      expect(ok).toBe(false);
    });
    expect(result.current.autoplayBlocked).toBe(true);
  });

  it('renders MusicPlayer with disabled controls for unauthorized listeners and enables Host/DJ play/seek', async () => {
    const user = userEvent.setup();
    vi.spyOn(playbackService, 'getPlaybackState').mockResolvedValue(baseState);
    vi.spyOn(playbackService, 'listDemoTracks').mockResolvedValue([]);
    vi.spyOn(playbackService, 'syncClock').mockResolvedValue({
      clientSendTimeMs: 1000,
      serverReceiveTimeMs: 1002,
      serverSendTimeMs: 1004,
    });
    const sendCmdSpy = vi.spyOn(playbackService, 'sendCommand').mockResolvedValue({
      ...baseState,
      playbackStatus: 'PLAYING',
      sequenceNumber: 6,
    });
    vi.spyOn(playbackSocketService, 'subscribeToRoomPlayback').mockReturnValue(() => {});

    // Listener cannot control playback
    const { rerender } = render(<MusicPlayer roomId="room-1" canControl={false} />);
    expect(await screen.findByText('Horizon Pulse (Demo 1)')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: /play playback/i })).toBeDisabled();
    expect(screen.getByText(/listener mode/i)).toBeInTheDocument();

    // Host/DJ can play
    rerender(<MusicPlayer roomId="room-1" canControl={true} />);
    const playBtn = screen.getByRole('button', { name: /play playback/i });
    expect(playBtn).toBeEnabled();

    await user.click(playBtn);
    await waitFor(() => {
      expect(sendCmdSpy).toHaveBeenCalledWith(
        'room-1',
        expect.objectContaining({ commandType: 'PLAY' })
      );
    });
  });
});
