package com.listeningroom.features.playback.service;

import com.listeningroom.features.playback.dto.DemoTrackDto;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class DemoTrackCatalog {

    private final List<DemoTrackDto> tracks = List.of(
            new DemoTrackDto(
                    UUID.nameUUIDFromBytes("demo-track-1".getBytes(StandardCharsets.UTF_8)),
                    "Horizon Pulse (Demo 1)",
                    "SoundHelix Electronic",
                    372.0,
                    "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                    "",
                    "Free Demo Audio · SoundHelix"
            ),
            new DemoTrackDto(
                    UUID.nameUUIDFromBytes("demo-track-2".getBytes(StandardCharsets.UTF_8)),
                    "Neon Drift (Demo 2)",
                    "SoundHelix Synth",
                    425.0,
                    "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                    "",
                    "Free Demo Audio · SoundHelix"
            ),
            new DemoTrackDto(
                    UUID.nameUUIDFromBytes("demo-track-3".getBytes(StandardCharsets.UTF_8)),
                    "Midnight Orbit (Demo 3)",
                    "SoundHelix Ambient",
                    344.0,
                    "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                    "",
                    "Free Demo Audio · SoundHelix"
            ),
            new DemoTrackDto(
                    UUID.nameUUIDFromBytes("demo-track-4".getBytes(StandardCharsets.UTF_8)),
                    "Solar Echoes (Demo 4)",
                    "SoundHelix Chill",
                    302.0,
                    "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                    "",
                    "Free Demo Audio · SoundHelix"
            )
    );

    public List<DemoTrackDto> listTracks() {
        return tracks;
    }

    public DemoTrackDto defaultTrack() {
        return tracks.getFirst();
    }

    public Optional<DemoTrackDto> findById(UUID trackId) {
        if (trackId == null) {
            return Optional.empty();
        }
        return tracks.stream().filter(t -> t.id().equals(trackId)).findFirst();
    }
}
