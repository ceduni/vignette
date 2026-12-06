package org.titiplex.service.storage;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Where {@link FileStorageService} keeps file bytes, addressed by the relative path stored in the
 * database (e.g. {@code thumbnails/scenario-1/ab/cd/<sha256>.png}).
 */
interface BlobStore {

    /** Directory where uploads are written before {@link #put} (same disk as the store, for local). */
    Path stagingDir() throws IOException;

    /** Stores {@code file} under {@code relativePath} and takes ownership of it (moved or deleted). */
    void put(String relativePath, Path file, String contentType) throws IOException;

    /** @throws IllegalArgumentException "stored file not found" when nothing is stored there */
    MediaContent load(String relativePath, String contentType, String etag);

    void delete(String relativePath) throws IOException;

    /** Rejects absolute paths and {@code ..}: the database only ever holds paths built by the service. */
    static String checkedPath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()
                || relativePath.startsWith("/") || relativePath.contains("\\")
                || relativePath.contains("..")) {
            throw new IllegalArgumentException("invalid storage path");
        }
        return relativePath;
    }
}
