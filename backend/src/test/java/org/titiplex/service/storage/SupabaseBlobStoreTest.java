package org.titiplex.service.storage;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.titiplex.config.StorageProperties;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.junit.jupiter.api.Assertions.*;

/** Runs FileStorageService in supabase mode against a minimal fake of the Storage HTTP API. */
class SupabaseBlobStoreTest {

    private static final String KEY = "eyJfake.service.role";

    private HttpServer server;
    private final Map<String, byte[]> objects = new ConcurrentHashMap<>();
    private final List<String> calls = new CopyOnWriteArrayList<>();
    private volatile boolean bucketExists;
    private FileStorageService storage;

    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/storage/v1/", exchange -> {
            String method = exchange.getRequestMethod();
            String path = exchange.getRequestURI().getPath().substring("/storage/v1".length());
            calls.add(method + " " + path + " apikey=" + exchange.getRequestHeaders().getFirst("apikey")
                    + " auth=" + exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] body;
            int status;
            if (path.equals("/bucket") && method.equals("POST")) {
                status = bucketExists ? 400 : 200;
                body = (bucketExists ? "{\"statusCode\":\"409\",\"error\":\"Duplicate\"}" : "{\"name\":\"b\"}")
                        .getBytes(StandardCharsets.UTF_8);
                bucketExists = true;
            } else if (path.startsWith("/object/authenticated/media/") && method.equals("GET")) {
                byte[] stored = objects.get(path.substring("/object/authenticated/media/".length()));
                status = stored == null ? 400 : 200;
                body = stored == null ? "{\"statusCode\":\"404\",\"error\":\"not_found\"}".getBytes(StandardCharsets.UTF_8) : stored;
            } else if (path.startsWith("/object/media/") && method.equals("POST")) {
                try (InputStream in = exchange.getRequestBody()) {
                    objects.put(path.substring("/object/media/".length()), in.readAllBytes());
                }
                status = 200;
                body = "{\"Key\":\"x\"}".getBytes(StandardCharsets.UTF_8);
            } else if (path.startsWith("/object/media/") && method.equals("DELETE")) {
                objects.remove(path.substring("/object/media/".length()));
                status = 200;
                body = "{}".getBytes(StandardCharsets.UTF_8);
            } else {
                status = 404;
                body = new byte[0];
            }
            exchange.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
            if (body.length > 0) exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();

        StorageProperties properties = new StorageProperties();
        properties.setType("supabase");
        properties.setSupabaseUrl("http://127.0.0.1:" + server.getAddress().getPort() + "/");
        properties.setSupabaseKey(KEY);
        properties.setBucket("media");
        storage = new FileStorageService(properties);
        storage.init();
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void init_createsBucket_andSendsServiceKey() {
        assertTrue(bucketExists);
        assertTrue(calls.get(0).startsWith("POST /bucket apikey=" + KEY + " auth=Bearer " + KEY), calls.get(0));
    }

    @Test
    void init_acceptsExistingBucket() throws Exception {
        StorageProperties properties = new StorageProperties();
        properties.setType("supabase");
        properties.setSupabaseUrl("http://127.0.0.1:" + server.getAddress().getPort());
        properties.setSupabaseKey(KEY);
        properties.setBucket("media");
        assertDoesNotThrow(() -> new FileStorageService(properties).init());
    }

    @Test
    void storeThenLoad_roundTripsThroughTheBucket() throws Exception {
        byte[] png = {1, 2, 3, 4};
        StoredFile stored = storage.storeThumbnail(new MockMultipartFile("image", "s.png", "image/png", png), 7L);

        assertTrue(stored.relativePath().startsWith("thumbnails/scenario-7/"));
        assertArrayEquals(png, objects.get(stored.relativePath()));

        MediaContent media = storage.load(stored.relativePath(), "image/png", stored.sha256());
        assertEquals(4, media.sizeBytes());
        try (InputStream in = media.resource().getInputStream()) {
            assertArrayEquals(png, in.readAllBytes());
        }
        // The staging copy is removed once uploaded.
        try (var staged = Files.list(java.nio.file.Path.of(System.getProperty("java.io.tmpdir"), "vignette-uploads"))) {
            assertTrue(staged.noneMatch(p -> p.getFileName().toString().startsWith("upload-")));
        }
    }

    @Test
    void load_missingFile_isNotFound() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> storage.load("thumbnails/scenario-1/aa/bb/missing.png", "image/png", "x"));
        assertEquals("stored file not found", e.getMessage());
    }

    @Test
    void load_refusesPathTraversal() {
        assertThrows(IllegalArgumentException.class,
                () -> storage.load("../secrets.txt", "text/plain", "x"));
    }

    @Test
    void deleteQuietly_removesTheObject() throws Exception {
        StoredFile stored = storage.storeAudio(new MockMultipartFile("a", "a.webm", "audio/webm", new byte[]{9}), 1L, 2L);
        storage.deleteQuietly(stored.relativePath());
        assertFalse(objects.containsKey(stored.relativePath()));
    }

    @Test
    void init_withoutKey_failsFast() {
        StorageProperties properties = new StorageProperties();
        properties.setType("supabase");
        properties.setSupabaseUrl("http://127.0.0.1:1");
        assertThrows(IllegalStateException.class, () -> new FileStorageService(properties).init());
    }
}
