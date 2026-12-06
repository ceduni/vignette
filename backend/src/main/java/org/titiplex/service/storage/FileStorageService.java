package org.titiplex.service.storage;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.titiplex.config.StorageProperties;
import org.titiplex.util.SvgSanitizer;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;

/**
 * Validates and names uploads (content-addressed by SHA-256), then hands the bytes to a
 * {@link BlobStore}: the local disk by default, or Supabase Storage ({@code app.storage.type}).
 */
@Service
public class FileStorageService {

    private static final Logger log = LoggerFactory.getLogger(FileStorageService.class);

    private static final String SVG = "image/svg+xml";
    /** An SVG is parsed in memory to be sanitized, so it gets a tighter limit than other uploads. */
    private static final long SVG_MAX_BYTES = 5L * 1024 * 1024;

    // Raster images and audio. SVG is accepted for thumbnails only, and only after
    // SvgSanitizer removed everything that could run code (generic XML stays refused).
    private static final Map<String, String> EXTENSIONS = Map.ofEntries(
            Map.entry("image/jpeg", ".jpg"),
            Map.entry("image/png", ".png"),
            Map.entry("image/webp", ".webp"),
            Map.entry("image/gif", ".gif"),
            Map.entry("audio/webm", ".webm"),
            Map.entry("audio/ogg", ".ogg"),
            Map.entry("audio/mp4", ".mp4"),
            Map.entry("audio/aac", ".aac"),
            Map.entry("audio/mpeg", ".mp3"),
            Map.entry("audio/mp3", ".mp3"),
            Map.entry("audio/wav", ".wav"),
            Map.entry("audio/x-wav", ".wav"),
            Map.entry("audio/wave", ".wav"),
            Map.entry("audio/flac", ".flac"),
            Map.entry("audio/x-flac", ".flac"),
            Map.entry("audio/x-m4a", ".m4a"),
            Map.entry("audio/opus", ".opus"),
            Map.entry("audio/aiff", ".aiff"),
            Map.entry("audio/x-aiff", ".aiff")
    );

    private final StorageProperties properties;
    private BlobStore blobs;

    public FileStorageService(StorageProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    void init() throws IOException {
        String type = properties.getType() == null ? "local" : properties.getType().trim().toLowerCase(Locale.ROOT);
        switch (type) {
            case "local", "" -> this.blobs = new LocalBlobStore(properties.getRoot());
            case "supabase" -> {
                SupabaseBlobStore supabase = new SupabaseBlobStore(
                        properties.getSupabaseUrl(), properties.getSupabaseKey(), properties.getBucket());
                supabase.ensureBucket();
                this.blobs = supabase;
            }
            default -> throw new IllegalStateException("unknown app.storage.type: " + properties.getType()
                    + " (use local or supabase)");
        }
        log.info("File storage: {}", type.isEmpty() ? "local" : type);
    }

    public StoredFile storeThumbnail(MultipartFile file, long scenarioId) throws Exception {
        return store(file, "thumbnails/scenario-" + scenarioId, true);
    }

    public StoredFile storeAudio(MultipartFile file, long scenarioId, long thumbnailId) throws Exception {
        return store(file, "audios/scenario-" + scenarioId + "/thumbnail-" + thumbnailId, false);
    }

    public StoredFile storeScenarioAudio(MultipartFile file, long scenarioId) throws Exception {
        return store(file, "audios/scenario-" + scenarioId + "/background", false);
    }

    private StoredFile store(MultipartFile file, String logicalDir, boolean allowSvg) throws Exception {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("file is empty");
        }

        String contentType = normalizeContentType(file.getContentType());
        boolean svg = allowSvg && SVG.equals(contentType);
        String extension = svg ? ".svg" : EXTENSIONS.get(contentType);
        if (extension == null) {
            throw new IllegalArgumentException("unsupported content type: " + contentType);
        }

        Path tmp = Files.createTempFile(blobs.stagingDir(), "upload-", ".tmp");

        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        long size;

        try (InputStream in = new DigestInputStream(svg ? sanitizedSvg(file) : file.getInputStream(), digest);
             OutputStream out = Files.newOutputStream(tmp, StandardOpenOption.TRUNCATE_EXISTING)) {
            size = in.transferTo(out);
        } catch (Exception e) {
            Files.deleteIfExists(tmp);
            throw e;
        }

        String sha256 = HexFormat.of().formatHex(digest.digest());
        String relativePath = logicalDir
                + "/" + sha256.substring(0, 2)
                + "/" + sha256.substring(2, 4)
                + "/" + sha256 + extension;

        // The store takes ownership of tmp (moves or deletes it).
        blobs.put(relativePath, tmp, contentType);

        return new StoredFile(
                relativePath.replace('\\', '/'),
                sha256,
                size,
                contentType,
                normalizedOriginalFilename(file.getOriginalFilename())
        );
    }

    /** The SVG with scripts, event handlers and external links removed (see SvgSanitizer). */
    private static InputStream sanitizedSvg(MultipartFile file) throws IOException {
        if (file.getSize() > SVG_MAX_BYTES) {
            throw new IllegalArgumentException("SVG images must be 5 MB or smaller");
        }
        return new ByteArrayInputStream(SvgSanitizer.sanitize(file.getBytes()));
    }

    public MediaContent load(String relativePath, String contentType, String sha256) {
        return blobs.load(relativePath, contentType, "\"" + sha256 + "\"");
    }

    public void deleteQuietly(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) return;
        try {
            blobs.delete(relativePath);
        } catch (Exception e) {
            log.debug("Could not delete stored file {}: {}", relativePath, e.getMessage());
        }
    }

    public void deleteAfterCommit(String relativePath) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteQuietly(relativePath);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(relativePath);
            }
        });
    }

    private String normalizeContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return "application/octet-stream";
        }

        String normalized = contentType.toLowerCase().trim();
        int semicolon = normalized.indexOf(';');
        if (semicolon >= 0) {
            normalized = normalized.substring(0, semicolon).trim();
        }
        return normalized;
    }

    private String normalizedOriginalFilename(String originalFilename) {
        if (originalFilename == null) {
            return null;
        }
        String normalized = originalFilename.trim();
        return normalized.length() <= 255 ? normalized : normalized.substring(0, 255);
    }
}
