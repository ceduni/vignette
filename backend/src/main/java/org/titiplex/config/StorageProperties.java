package org.titiplex.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * {@code app.storage.*}: where uploaded files (scene images, audio) are kept.
 * <ul>
 *   <li>{@code type=local} (default): on disk under {@code root}. Fine on a dev machine, but lost
 *       on hosts whose disk is wiped on restart (Render free tier).</li>
 *   <li>{@code type=supabase}: in a private Supabase Storage bucket, reached with the project's
 *       secret (service_role) key. The bucket is created at startup if missing.</li>
 * </ul>
 */
@Component
@ConfigurationProperties(prefix = "app.storage")
public class StorageProperties {

    private String type = "local";
    private Path root = Path.of("./data/storage");
    private String supabaseUrl = "";
    private String supabaseKey = "";
    private String bucket = "vignette-media";

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public Path getRoot() {
        return root;
    }

    public void setRoot(Path root) {
        this.root = root;
    }

    public String getSupabaseUrl() {
        return supabaseUrl;
    }

    public void setSupabaseUrl(String supabaseUrl) {
        this.supabaseUrl = supabaseUrl;
    }

    public String getSupabaseKey() {
        return supabaseKey;
    }

    public void setSupabaseKey(String supabaseKey) {
        this.supabaseKey = supabaseKey;
    }

    public String getBucket() {
        return bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }
}
