import { useCallback, useEffect, useRef, useState } from 'react';
import { useAuth } from '../../../shared/hooks/useAuth';
import { useToast } from '../../../shared/hooks/useToast';
import { ApiClientError } from '../../../shared/services/apiClient';
import { wsClient } from '../../../shared/services/wsClient';
import type { WebSocketEvent } from '../../../shared/types/common.types';
import { votingService } from '../services/votingService';
import type { VotingEventPayload, VotingStatusData } from '../types/voting.types';

export function useSkipVoting(roomId: string | undefined) {
  const { session, wsStatus } = useAuth();
  const { addToast } = useToast();

  const [statusData, setStatusData] = useState<VotingStatusData | null>(null);
  const [loading, setLoading] = useState<boolean>(true);
  const [submitting, setSubmitting] = useState<boolean>(false);
  const [error, setError] = useState<string | null>(null);
  const [bannerMessage, setBannerMessage] = useState<{
    kind: 'success' | 'error' | 'info';
    text: string;
  } | null>(null);

  const userId = session?.userId;
  const token = session?.token;
  const lastSeqRef = useRef<number>(0);
  const prevWsStatusRef = useRef(wsStatus);

  const fetchStatus = useCallback(async () => {
    if (!roomId || !userId || !token) return;
    setLoading(true);
    setError(null);
    try {
      const res = await votingService.getStatus(roomId);
      setStatusData(res);
    } catch (err) {
      setError(err instanceof ApiClientError ? err.message : 'Unable to load skip voting status.');
    } finally {
      setLoading(false);
    }
  }, [roomId, userId, token]);

  useEffect(() => {
    void fetchStatus();
  }, [fetchStatus]);

  // Subscribe to real-time vote events AND track/playback transitions
  useEffect(() => {
    if (!roomId || !token) return;
    wsClient.connect(token);

    const seenEvents = new Set<string>();
    const unsubVotes = wsClient.subscribe<VotingEventPayload>(
      `/topic/rooms/${roomId}/votes`,
      (event: WebSocketEvent<VotingEventPayload>) => {
        if (!event?.eventId || seenEvents.has(event.eventId)) return;
        seenEvents.add(event.eventId);
        if (seenEvents.size > 150) {
          const oldest = seenEvents.values().next().value;
          if (oldest) seenEvents.delete(oldest);
        }

        if (event.sequenceNumber < lastSeqRef.current) return;
        lastSeqRef.current = event.sequenceNumber;

        const progress = event.payload?.progress;
        if (event.eventType === 'VOTING_ROUND_RESET') {
          setBannerMessage({
            kind: 'info',
            text: 'Track changed — voting round reset for the new track.',
          });
          void fetchStatus();
          return;
        }

        if (event.eventType === 'SKIP_THRESHOLD_REACHED') {
          setBannerMessage({
            kind: 'success',
            text: 'Skip vote passed! Advancing to the next track.',
          });
          addToast('Skip vote passed — advancing track', { variant: 'success' });
          window.setTimeout(() => {
            void fetchStatus();
          }, 400);
        }

        if (event.eventType === 'SKIP_EXECUTION_FAILED') {
          const reason = event.payload?.reason || 'No upcoming track available to skip to.';
          setBannerMessage({ kind: 'error', text: reason });
          addToast(reason, { variant: 'error' });
        }

        if (progress) {
          const currentUserVoted = Boolean(
            userId && progress.voters.some((v) => v.userId === userId)
          );
          setStatusData((prev) => ({
            roomId,
            trackPlaying: prev?.trackPlaying ?? true,
            currentTrackId: progress.trackId,
            currentTrackTitle: progress.trackTitle,
            round: {
              ...progress,
              hasCurrentUserVoted: currentUserVoted,
              userEligible: progress.userEligible || currentUserVoted || (prev?.round?.userEligible ?? false),
            },
          }));
        }
      }
    );

    const unsubPlayback = wsClient.subscribe<Record<string, unknown>>(
      `/topic/rooms/${roomId}/playback`,
      (event) => {
        if (
          event.eventType === 'TRACK_CHANGED' ||
          event.eventType === 'PLAY' ||
          event.eventType === 'PAUSE' ||
          event.eventType === 'PLAYBACK_STATE_UPDATED'
        ) {
          void fetchStatus();
        }
      }
    );

    const unsubMembers = wsClient.subscribe<Record<string, unknown>>(
      `/topic/rooms/${roomId}/members`,
      () => {
        void fetchStatus();
      }
    );

    return () => {
      unsubVotes();
      unsubPlayback();
      unsubMembers();
    };
  }, [roomId, token, userId, fetchStatus, addToast]);

  // Restore latest voting state after WebSocket reconnect
  useEffect(() => {
    const prev = prevWsStatusRef.current;
    prevWsStatusRef.current = wsStatus;
    if (wsStatus === 'connected' && (prev === 'reconnecting' || prev === 'connecting')) {
      void fetchStatus();
    }
  }, [wsStatus, fetchStatus]);

  const castVote = useCallback(async () => {
    if (!roomId || !statusData?.trackPlaying) return;
    setSubmitting(true);
    setError(null);
    setBannerMessage(null);
    try {
      const progress = await votingService.castSkipVote(roomId, {
        trackId: statusData.currentTrackId,
        roundId: statusData.round?.roundId ?? null,
      });
      setStatusData((prev) =>
        prev
          ? {
              ...prev,
              round: progress,
            }
          : prev
      );
      if (progress.status === 'FAILED') {
        setBannerMessage({
          kind: 'error',
          text: progress.failureReason || 'Unable to skip track.',
        });
      } else if (progress.status === 'SKIPPED' || progress.status === 'THRESHOLD_REACHED') {
        setBannerMessage({
          kind: 'success',
          text: 'Skip vote passed! Advancing to the next track.',
        });
      } else {
        addToast('Your skip vote was recorded', { variant: 'success' });
      }
    } catch (err) {
      const msg = err instanceof ApiClientError ? err.message : 'Unable to cast skip vote.';
      setError(msg);
      addToast(msg, { variant: 'error' });
      void fetchStatus();
    } finally {
      setSubmitting(false);
    }
  }, [roomId, statusData, addToast, fetchStatus]);

  return {
    statusData,
    loading,
    submitting,
    error,
    bannerMessage,
    castVote,
    refreshStatus: fetchStatus,
  };
}
