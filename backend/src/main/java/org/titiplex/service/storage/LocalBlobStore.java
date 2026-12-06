package org.titiplex.service.storage;

import org.springframework.core.io.FileSystemResource;

import java.io.IOException;
import java.nio.file.*;

/** Files on the local disk under {@code app.storage.root} (default {@code ./data/storage}). */
final class LocalBlobStore implements BlobStore {

    private final Path root;

    LocalBlobStore(Path root) throws IOException {
        this.root = root.toAbsolutePath().normalize();
        Files.createDirectories(this.root);
    }

    @Override
    public Path stagingDir() throws IOException {
        // Same directory as the final files, so the move below can be atomic.
        Files.createDirectories(root);
        return root;
    }

    @Override
    public void put(String relativePath, Path file, String contentType) throws IOException {
        Path finalPath = resolve(relativePath);
        Files.createDirectories(finalPath.getParent());

        if (Files.notExists(finalPath)) {
            try {
                Files.move(file, finalPath, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(file, finalPath, StandardCopyOption.REPLACE_EXISTING);
            }
        } else {
            // Content-addressed: same path means same bytes.
            Files.deleteIfExists(file);
        }
    }

    @Override
    public MediaContent load(String relativePath, String contentType, String etag) {
        Path path = resolve(relativePath);
        if (!Files.isRegularFile(path)) {
            throw new IllegalArgumentException("stored file not found");
        }
        try {
            return new MediaContent(new FileSystemResource(path.toFile()), contentType, Files.size(path), etag);
        } catch (IOException e) {
            throw new IllegalStateException("cannot read stored file metadata", e);
        }
    }

    @Override
    public void delete(String relativePath) throws IOException {
        Files.deleteIfExists(resolve(relativePath));
    }

    private Path resolve(String relativePath) {
        Path resolved = root.resolve(BlobStore.checkedPath(relativePath)).normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("invalid storage path");
        }
        return resolved;
    }
}
