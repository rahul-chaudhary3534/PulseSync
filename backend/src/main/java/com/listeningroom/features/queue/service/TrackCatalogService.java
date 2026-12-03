package com.listeningroom.features.queue.service;

import com.listeningroom.features.queue.dto.TrackResponse;
import com.listeningroom.features.queue.entity.Track;
import com.listeningroom.features.queue.mapper.QueueMapper;
import com.listeningroom.features.queue.repository.TrackRepository;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import com.listeningroom.shared.security.AuthenticatedUser;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@Service
public class TrackCatalogService {

    private final TrackRepository trackRepository;
    private final QueueMapper queueMapper;

    public TrackCatalogService(TrackRepository trackRepository, QueueMapper queueMapper) {
        this.trackRepository = trackRepository;
        this.queueMapper = queueMapper;
    }

    @PostConstruct
    @Transactional
    public void seedDemoTracks() {
        List<Track> seeds = List.of(
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-1".getBytes(StandardCharsets.UTF_8)),
                        "Horizon Pulse (Demo 1)",
                        "SoundHelix Electronic",
                        "Algorithmic Sessions Vol. 1",
                        372.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                ),
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-2".getBytes(StandardCharsets.UTF_8)),
                        "Neon Drift (Demo 2)",
                        "SoundHelix Synth",
                        "Algorithmic Sessions Vol. 1",
                        425.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                ),
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-3".getBytes(StandardCharsets.UTF_8)),
                        "Midnight Orbit (Demo 3)",
                        "SoundHelix Ambient",
                        "Algorithmic Sessions Vol. 1",
                        344.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                ),
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-4".getBytes(StandardCharsets.UTF_8)),
                        "Solar Echoes (Demo 4)",
                        "SoundHelix Chill",
                        "Algorithmic Sessions Vol. 1",
                        302.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-4.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                ),
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-5".getBytes(StandardCharsets.UTF_8)),
                        "Velvet Horizon (Demo 5)",
                        "SoundHelix Downtempo",
                        "Algorithmic Sessions Vol. 2",
                        353.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-5.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                ),
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-6".getBytes(StandardCharsets.UTF_8)),
                        "Glass Skyline (Demo 6)",
                        "SoundHelix Minimal",
                        "Algorithmic Sessions Vol. 2",
                        280.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-6.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                ),
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-7".getBytes(StandardCharsets.UTF_8)),
                        "Aurora Sequence (Demo 7)",
                        "SoundHelix Trance",
                        "Algorithmic Sessions Vol. 2",
                        418.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-7.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                ),
                buildSeed(
                        UUID.nameUUIDFromBytes("demo-track-8".getBytes(StandardCharsets.UTF_8)),
                        "Starlight Drive (Demo 8)",
                        "SoundHelix Synthwave",
                        "Algorithmic Sessions Vol. 2",
                        325.0,
                        "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-8.mp3",
                        "SoundHelix",
                        "Free Demo Audio · SoundHelix"
                )
        );

        for (Track track : seeds) {
            if (!trackRepository.existsById(track.getId())) {
                trackRepository.save(track);
            }
        }
    }

    @Transactional(readOnly = true)
    public List<TrackResponse> searchTracks(String query) {
        List<Track> tracks = (query == null || query.isBlank())
                ? trackRepository.findByAvailableTrueOrderByTitleAsc()
                : trackRepository.searchAvailable(query.trim());
        return tracks.stream().map(queueMapper::toTrackResponse).toList();
    }

    @Transactional(readOnly = true)
    public Track requireAvailableTrack(UUID trackId) {
        Track track = trackRepository.findById(trackId)
                .orElseThrow(() -> new ResourceNotFoundException("TRACK_NOT_FOUND", "Track not found in catalog"));
        if (!track.isAvailable()) {
            throw new BadRequestException("TRACK_UNAVAILABLE", "This track is currently unavailable");
        }
        String url = track.getAudioUrl();
        boolean validUrl = url != null && (url.startsWith("http") || url.startsWith("/api/media/"));
        if (!validUrl) {
            throw new BadRequestException("INVALID_AUDIO_SOURCE", "Track has an invalid audio source URL");
        }
        return track;
    }

    @Transactional
    public TrackResponse registerUploadedTrack(
            String title,
            String artist,
            double durationSeconds,
            String storedFilename,
            AuthenticatedUser uploader
    ) {
        String cleanTitle = (title == null || title.isBlank()) ? "Uploaded Track" : title.trim();
        if (cleanTitle.length() > 160) {
            cleanTitle = cleanTitle.substring(0, 160);
        }
        String cleanArtist = (artist == null || artist.isBlank()) ? uploader.displayName() : artist.trim();
        if (cleanArtist.length() > 120) {
            cleanArtist = cleanArtist.substring(0, 120);
        }
        double safeDuration = (Double.isFinite(durationSeconds) && durationSeconds > 0) ? durationSeconds : 180.0;

        Track track = new Track();
        track.setTitle(cleanTitle);
        track.setArtist(cleanArtist);
        track.setAlbum("Uploaded Audio");
        track.setDurationSeconds(safeDuration);
        track.setAudioUrl("/api/media/" + storedFilename);
        track.setArtworkUrl("");
        track.setSource("User Upload");
        track.setLicenseInfo("Uploaded by " + uploader.displayName());
        track.setAvailable(true);
        return queueMapper.toTrackResponse(trackRepository.save(track));
    }

    private Track buildSeed(
            UUID id,
            String title,
            String artist,
            String album,
            double durationSeconds,
            String audioUrl,
            String source,
            String licenseInfo
    ) {
        Track t = new Track();
        t.setId(id);
        t.setTitle(title);
        t.setArtist(artist);
        t.setAlbum(album);
        t.setDurationSeconds(durationSeconds);
        t.setAudioUrl(audioUrl);
        t.setArtworkUrl("");
        t.setSource(source);
        t.setLicenseInfo(licenseInfo);
        t.setAvailable(true);
        return t;
    }
}
