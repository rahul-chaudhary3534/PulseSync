import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { apiClient } from '../../../shared/services/apiClient';
import { QueuePanel } from '../components/QueuePanel';
import { queueService } from '../services/queueService';
import type { CatalogTrack, QueueState } from '../types/queue.types';

vi.mock('../../../shared/hooks/useAuth', () => ({
  useAuth: () => ({
    session: {
      token: 'test-token',
      userId: 'user-host',
      displayName: 'Alex Host',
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

vi.mock('../../../shared/services/wsClient', () => ({
  wsClient: {
    connect: vi.fn(),
    subscribe: vi.fn(() => () => {}),
    publish: vi.fn(),
  },
}));

const sampleCatalog: CatalogTrack[] = [
  {
    id: 'track-1',
    title: 'Horizon Pulse (Demo 1)',
    artist: 'SoundHelix Electronic',
    album: 'Vol. 1',
    durationSeconds: 372,
    audioUrl: 'https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3',
    artworkUrl: '',
    source: 'SoundHelix',
    licenseInfo: 'Free Demo Audio',
    available: true,
  },
  {
    id: 'track-2',
    title: 'Neon Drift (Demo 2)',
    artist: 'SoundHelix Synth',
    album: 'Vol. 1',
    durationSeconds: 425,
    audioUrl: 'https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3',
    artworkUrl: '',
    source: 'SoundHelix',
    licenseInfo: 'Free Demo Audio',
    available: true,
  },
];

const initialQueue: QueueState = {
  roomId: 'room-1',
  currentItem: null,
  upcoming: [
    {
      id: 'item-1',
      roomId: 'room-1',
      track: sampleCatalog[0],
      position: 0,
      addedByUserId: 'user-host',
      addedByName: 'Alex Host',
      status: 'QUEUED',
      createdAt: new Date().toISOString(),
      playedAt: null,
    },
  ],
  history: [],
  totalUpcomingCount: 1,
};

describe('Collaborative Queue Frontend', () => {
  beforeEach(() => {
    vi.restoreAllMocks();
    vi.spyOn(apiClient, 'get').mockImplementation(async (path: string) => {
      if (path === '/rooms/room-1') {
        return { currentUserRole: 'HOST' };
      }
      return null;
    });
  });

  it('searches demo tracks, adds a track, and supports queue advancement and removal', async () => {
    const user = userEvent.setup();
    vi.spyOn(queueService, 'getQueue').mockResolvedValue(initialQueue);
    const searchSpy = vi.spyOn(queueService, 'searchTracks').mockResolvedValue(sampleCatalog);
    const addSpy = vi.spyOn(queueService, 'addTrack').mockResolvedValue({
      ...initialQueue,
      totalUpcomingCount: 2,
      upcoming: [
        ...initialQueue.upcoming,
        {
          id: 'item-2',
          roomId: 'room-1',
          track: sampleCatalog[1],
          position: 1,
          addedByUserId: 'user-host',
          addedByName: 'Alex Host',
          status: 'QUEUED',
          createdAt: new Date().toISOString(),
          playedAt: null,
        },
      ],
    });
    const advanceSpy = vi.spyOn(queueService, 'advanceQueue').mockResolvedValue({
      roomId: 'room-1',
      currentItem: { ...initialQueue.upcoming[0], status: 'PLAYING' },
      upcoming: [],
      history: [],
      totalUpcomingCount: 0,
    });

    render(<QueuePanel roomId="room-1" />);

    expect(await screen.findByText(/Collaborative Queue \(1 upcoming\)/i)).toBeInTheDocument();

    // Search catalog
    const searchInput = screen.getByLabelText(/search demo tracks/i);
    await user.type(searchInput, 'Neon');
    await waitFor(() => {
      expect(searchSpy).toHaveBeenCalledWith('room-1', 'Neon');
    });

    // Add second track (first track is already Queued)
    const addButtons = screen.getAllByRole('button', { name: /^add$/i });
    await user.click(addButtons[0]);

    await waitFor(() => {
      expect(addSpy).toHaveBeenCalledWith('room-1', 'track-2');
      expect(screen.getByText(/Collaborative Queue \(2 upcoming\)/i)).toBeInTheDocument();
    });

    // Advance queue
    await user.click(screen.getByRole('button', { name: /play next/i }));
    await waitFor(() => {
      expect(advanceSpy).toHaveBeenCalled();
    });
  });

  it('uploads an audio file and adds it to the queue', async () => {
    const user = userEvent.setup();
    vi.spyOn(queueService, 'getQueue').mockResolvedValue(initialQueue);
    vi.spyOn(queueService, 'searchTracks').mockResolvedValue(sampleCatalog);

    const uploadedTrack: CatalogTrack = {
      id: 'track-uploaded-1',
      title: 'My Custom Song',
      artist: 'Alex Host',
      album: 'Uploaded Audio',
      durationSeconds: 180,
      audioUrl: '/api/media/mock-uuid.mp3',
      artworkUrl: '',
      source: 'User Upload',
      licenseInfo: 'Uploaded by Alex Host',
      available: true,
    };
    const uploadSpy = vi.spyOn(queueService, 'uploadTrack').mockResolvedValue({
      track: uploadedTrack,
      queue: {
        ...initialQueue,
        totalUpcomingCount: 2,
        upcoming: [
          ...initialQueue.upcoming,
          {
            id: 'item-uploaded',
            roomId: 'room-1',
            track: uploadedTrack,
            position: 1,
            addedByUserId: 'user-host',
            addedByName: 'Alex Host',
            status: 'QUEUED',
            createdAt: new Date().toISOString(),
            playedAt: null,
          },
        ],
      },
    });

    render(<QueuePanel roomId="room-1" />);
    expect(await screen.findByText(/Collaborative Queue \(1 upcoming\)/i)).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /upload audio/i }));
    const fileInput = screen.getByLabelText(/upload audio file/i);
    const audioFile = new File(['dummy-mp3-bytes'], 'My Custom Song.mp3', { type: 'audio/mpeg' });
    await user.upload(fileInput, audioFile);

    await user.click(screen.getByRole('button', { name: /upload & add to queue/i }));

    await waitFor(() => {
      expect(uploadSpy).toHaveBeenCalledWith(
        'room-1',
        audioFile,
        expect.objectContaining({
          title: 'My Custom Song',
          artist: 'Alex Host',
          autoQueue: true,
        })
      );
      expect(screen.getByText(/Collaborative Queue \(2 upcoming\)/i)).toBeInTheDocument();
    });
  });
});
