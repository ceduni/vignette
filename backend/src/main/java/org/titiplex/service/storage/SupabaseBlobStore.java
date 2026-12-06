package org.titiplex.service.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.OptionalLong;

/**
 * Files in a private Supabase Storage bucket, through its HTTP API (no SDK: keeps the
 * container small enough for a 512 MB instance). Paths are the same as on disk, so a local
 * {@code data/storage} folder can be uploaded as-is.
 *
 * <p>The key must be the project's secret / {@code service_role} key: it bypasses Storage RLS,
 * and must never reach the browser (files are streamed through the API, which checks access).
 */
final class SupabaseBlobStore implements BlobStore {

    private static final Logger log = LoggerFactory.getLogger(SupabaseBlobStore.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(60);

    private final HttpClient http;
    private final String storageApi;
    private final String bucket;
    private final String key;

    SupabaseBlobStore(String projectUrl, String key, String bucket) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(), projectUrl, key, bucket);
    }

    SupabaseBlobStore(HttpClient http, String projectUrl, String key, String bucket) {
        if (projectUrl == null || projectUrl.isBlank() || key == null || key.isBlank()) {
            throw new IllegalStateException(
                    "app.storage.type=supabase needs SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY");
        }
        if (bucket == null || !bucket.matches("[a-z0-9][a-z0-9._-]{1,62}")) {
            throw new IllegalStateException("invalid storage bucket name: " + bucket);
        }
        String base = projectUrl.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        this.http = http;
        this.storageApi = base + "/storage/v1";
        this.bucket = bucket;
        this.key = key.trim();
    }

    /** Creates the (private) bucket if it does not exist yet; fails fast on a wrong key or URL. */
    void ensureBucket() {
        String body = "{\"id\":\"" + bucket + "\",\"name\":\"" + bucket + "\",\"public\":false}";
        HttpResponse<String> res = send(request("/bucket")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build(), HttpResponse.BodyHandlers.ofString());

        if (ok(res.statusCode())) {
            log.info("Supabase Storage: created private bucket '{}'", bucket);
        } else if (res.body() != null && (res.body().contains("Duplicate") || res.body().contains("already exists"))) {
            log.info("Supabase Storage: using bucket '{}'", bucket);
        } else {
            throw new IllegalStateException("Supabase Storage refused bucket '" + bucket + "' (HTTP "
                    + res.statusCode() + "): " + res.body()
                    + " — check SUPABASE_URL and that SUPABASE_SERVICE_ROLE_KEY is the secret/service_role key");
        }
    }

    @Override
    public Path stagingDir() throws IOException {
        Path dir = Path.of(System.getProperty("java.io.tmpdir"), "vignette-uploads");
        Files.createDirectories(dir);
        return dir;
    }

    @Override
    public void put(String relativePath, Path file, String contentType) throws IOException {
        try {
            HttpResponse<String> res = send(request("/object/" + bucket + "/" + BlobStore.checkedPath(relativePath))
                    .header("Content-Type", contentType)
                    // Content-addressed paths: overwriting means writing the same bytes again.
                    .header("x-upsert", "true")
                    .POST(HttpRequest.BodyPublishers.ofFile(file))
                    .build(), HttpResponse.BodyHandlers.ofString());
            if (!ok(res.statusCode())) {
                throw new IOException("Supabase Storage upload failed (HTTP " + res.statusCode() + "): " + res.body());
            }
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Override
    public MediaContent load(String relativePath, String contentType, String etag) {
        HttpResponse<InputStream> res = send(request("/object/authenticated/" + bucket + "/" + BlobStore.checkedPath(relativePath))
                .GET()
                .build(), HttpResponse.BodyHandlers.ofInputStream());

        if (!ok(res.statusCode())) {
            closeQuietly(res.body());
            if (res.statusCode() >= 500) {
                log.warn("Supabase Storage download of {} failed with HTTP {}", relativePath, res.statusCode());
            }
            throw new IllegalArgumentException("stored file not found");
        }

        OptionalLong length = res.headers().firstValueAsLong("Content-Length");
        if (length.isPresent()) {
            return new MediaContent(new InputStreamResource(res.body()), contentType, length.getAsLong(), etag);
        }
        // No length announced (chunked): buffer it, the controllers send Content-Length.
        try (InputStream in = res.body()) {
            byte[] bytes = in.readAllBytes();
            return new MediaContent(new ByteArrayResource(bytes), contentType, bytes.length, etag);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot read stored file", e);
        }
    }

    @Override
    public void delete(String relativePath) throws IOException {
        HttpResponse<String> res = send(request("/object/" + bucket + "/" + BlobStore.checkedPath(relativePath))
                .DELETE()
                .build(), HttpResponse.BodyHandlers.ofString());
        if (!ok(res.statusCode())) {
            throw new IOException("Supabase Storage delete failed (HTTP " + res.statusCode() + "): " + res.body());
        }
    }

    private HttpRequest.Builder request(String path) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(storageApi + path))
                .timeout(TIMEOUT)
                .header("apikey", key);
        // Legacy service_role keys are JWTs and go in Authorization too; the newer
        // "sb_secret_..." keys are only accepted in the apikey header.
        if (key.startsWith("eyJ")) {
            builder.header("Authorization", "Bearer " + key);
        }
        return builder;
    }

    private <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        try {
            return http.send(request, handler);
        } catch (IOException e) {
            throw new UncheckedIOException("Supabase Storage unreachable: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while calling Supabase Storage", e);
        }
    }

    private static boolean ok(int status) {
        return status >= 200 && status < 300;
    }

    private static void closeQuietly(InputStream in) {
        try {
            if (in != null) in.close();
        } catch (IOException ignored) {
        }
    }

    @Override
    public String toString() {
        return "SupabaseBlobStore[" + storageApi + ", bucket=" + bucket + "]";
    }
}
