package com.listeningroom.features.queue.service;

import com.listeningroom.shared.config.AppProperties;
import com.listeningroom.shared.exception.BadRequestException;
import com.listeningroom.shared.exception.ResourceNotFoundException;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class AudioStorageService {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "mp3", "wav", "ogg", "m4a", "aac", "webm", "flac"
    );

    private static final Map<String, MediaType> EXTENSION_MEDIA_TYPES = Map.of(
            "mp3", MediaType.parseMediaType("audio/mpeg"),
            "wav", MediaType.parseMediaType("audio/wav"),
            "ogg", MediaType.parseMediaType("audio/ogg"),
            "m4a", MediaType.parseMediaType("audio/mp4"),
            "aac", MediaType.parseMediaType("audio/aac"),
            "webm", MediaType.parseMediaType("audio/webm"),
            "flac", MediaType.parseMediaType("audio/flac")
    );

    private static final Pattern SAFE_STORED_FILENAME =
            Pattern.compile("^[a-fA-F0-9-]{36}\\.(mp3|wav|ogg|m4a|aac|webm|flac)$");

    private final Path uploadRoot;

    public AudioStorageService(AppProperties appProperties) {
        this.uploadRoot = Paths.get(appProperties.getStorage().getUploadDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.uploadRoot);
        } catch (IOException ex) {
            throw new IllegalStateException("Could not initialize audio upload directory", ex);
        }
    }

    public String storeAudioFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("EMPTY_AUDIO_FILE", "Please select an audio file to upload");
        }

        String originalName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
        String extension = extractExtension(originalName);
        if (!ALLOWED_EXTENSIONS.contains(extension)) {
            throw new BadRequestException(
                    "UNSUPPORTED_AUDIO_FORMAT",
                    "Supported audio formats: MP3, WAV, OGG, M4A, AAC, WEBM, FLAC"
            );
        }

        String contentType = file.getContentType();
        if (contentType != null && !contentType.isBlank()) {
            String lower = contentType.toLowerCase(Locale.ROOT);
            boolean allowedMime = lower.startsWith("audio/")
                    || lower.equals("application/octet-stream")
                    || lower.equals("video/webm")
                    || lower.equals("application/ogg");
            if (!allowedMime) {
                throw new BadRequestException("INVALID_MIME_TYPE", "Uploaded file is not a valid audio format");
            }
        }

        String storedFilename = UUID.randomUUID() + "." + extension;
        Path target = uploadRoot.resolve(storedFilename).normalize();
        if (!target.startsWith(uploadRoot)) {
            throw new BadRequestException("INVALID_FILE_PATH", "Invalid target file path");
        }

        try (InputStream in = file.getInputStream()) {
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to store uploaded audio file", ex);
        }
        return storedFilename;
    }

    public StoredAudioResource loadAudioFile(String filename) {
        if (filename == null || !SAFE_STORED_FILENAME.matcher(filename).matches()) {
            throw new ResourceNotFoundException("MEDIA_NOT_FOUND", "Audio file not found");
        }
        Path filePath = uploadRoot.resolve(filename).normalize();
        if (!filePath.startsWith(uploadRoot) || !Files.exists(filePath)) {
            throw new ResourceNotFoundException("MEDIA_NOT_FOUND", "Audio file not found");
        }
        try {
            Resource resource = new UrlResource(filePath.toUri());
            String ext = extractExtension(filename);
            MediaType mediaType = EXTENSION_MEDIA_TYPES.getOrDefault(ext, MediaType.APPLICATION_OCTET_STREAM);
            return new StoredAudioResource(resource, mediaType, Files.size(filePath));
        } catch (MalformedURLException ex) {
            throw new ResourceNotFoundException("MEDIA_NOT_FOUND", "Audio file not found");
        } catch (IOException ex) {
            throw new IllegalStateException("Unable to read stored audio file", ex);
        }
    }

    private String extractExtension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).trim().toLowerCase(Locale.ROOT);
    }

    public record StoredAudioResource(Resource resource, MediaType mediaType, long contentLength) {
    }
}
