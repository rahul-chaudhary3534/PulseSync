package com.listeningroom.features.playback.service;

import com.listeningroom.features.playback.dto.ClockSyncResponse;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
public class ClockSyncService {

    public ClockSyncResponse synchronize(long clientSendTimeMs) {
        long serverReceiveTimeMs = Instant.now().toEpochMilli();
        long serverSendTimeMs = Instant.now().toEpochMilli();
        return new ClockSyncResponse(clientSendTimeMs, serverReceiveTimeMs, serverSendTimeMs);
    }
}
