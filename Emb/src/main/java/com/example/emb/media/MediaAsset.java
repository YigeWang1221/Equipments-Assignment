package com.example.emb.media;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Metadata record tracking a direct-to-object media asset from PENDING to VERIFIED.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MediaAsset {

    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_VERIFIED = "VERIFIED";

    private String uploadId;

    private String bucket;

    private String objectKey;

    private String originalFileName;

    private String contentType;

    private long sizeBytes;

    private String etag;

    private String streamUrl;

    private String presignedGetUrl;

    private MediaCategory category;

    private String status;

    private Integer stuWorkId;

    private String uploadedBy;

    private String checksumSha256;

    private Instant createdAt;

    private Instant verifiedAt;
}
