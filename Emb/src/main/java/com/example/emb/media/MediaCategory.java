package com.example.emb.media;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Supported media upload categories mapped to their target MinIO buckets,
 * allowed MIME types, and allowed file extensions.
 */
public enum MediaCategory {

    VIDEO(
            Set.of("video/mp4", "video/webm", "video/quicktime"),
            Set.of(".mp4", ".webm", ".mov")
    ),
    IMAGE(
            Set.of("image/png", "image/jpeg", "image/webp", "image/gif"),
            Set.of(".png", ".jpg", ".jpeg", ".webp", ".gif")
    ),
    ARCHIVE(
            Set.of("application/zip", "application/x-zip-compressed", "application/pdf"),
            Set.of(".zip", ".pdf")
    );

    private final Set<String> allowedMimeTypes;
    private final Set<String> allowedExtensions;

    MediaCategory(Set<String> allowedMimeTypes, Set<String> allowedExtensions) {
        this.allowedMimeTypes = Collections.unmodifiableSet(new LinkedHashSet<>(allowedMimeTypes));
        this.allowedExtensions = Collections.unmodifiableSet(new LinkedHashSet<>(allowedExtensions));
    }

    public Set<String> getAllowedMimeTypes() {
        return allowedMimeTypes;
    }

    public Set<String> getAllowedExtensions() {
        return allowedExtensions;
    }

    public boolean isMimeAllowed(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return false;
        }
        String normalized = contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
        return allowedMimeTypes.contains(normalized);
    }

    public boolean isExtensionAllowed(String extension) {
        if (extension == null || extension.isBlank()) {
            return false;
        }
        String normalized = extension.trim().toLowerCase(Locale.ROOT);
        if (!normalized.startsWith(".")) {
            normalized = "." + normalized;
        }
        return allowedExtensions.contains(normalized);
    }
}
