package com.listeningroom.features.queue.controller;

import com.listeningroom.features.queue.service.AudioStorageService;
import org.springframework.core.io.support.ResourceRegion;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/media")
public class MediaStreamController {

    private static final long CHUNK_SIZE_BYTES = 1024L * 1024L;

    private final AudioStorageService audioStorageService;

    public MediaStreamController(AudioStorageService audioStorageService) {
        this.audioStorageService = audioStorageService;
    }

    @GetMapping("/{filename}")
    public ResponseEntity<ResourceRegion> streamAudio(
            @PathVariable String filename,
            @RequestHeader HttpHeaders headers
    ) {
        AudioStorageService.StoredAudioResource stored = audioStorageService.loadAudioFile(filename);
        long contentLength = stored.contentLength();
        List<HttpRange> ranges = headers.getRange();

        ResourceRegion region;
        HttpStatus status;
        if (ranges.isEmpty()) {
            region = new ResourceRegion(stored.resource(), 0, contentLength);
            status = HttpStatus.OK;
        } else {
            HttpRange range = ranges.getFirst();
            long start = range.getRangeStart(contentLength);
            long end = range.getRangeEnd(contentLength);
            long rangeLength = Math.min(CHUNK_SIZE_BYTES, end - start + 1);
            region = new ResourceRegion(stored.resource(), start, rangeLength);
            status = HttpStatus.PARTIAL_CONTENT;
        }

        return ResponseEntity.status(status)
                .contentType(stored.mediaType())
                .header(HttpHeaders.ACCEPT_RANGES, "bytes")
                .cacheControl(CacheControl.maxAge(1, TimeUnit.DAYS).cachePublic())
                .body(region);
    }
}
