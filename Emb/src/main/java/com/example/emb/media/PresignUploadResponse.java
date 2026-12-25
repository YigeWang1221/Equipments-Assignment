package com.example.emb.media;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response returned when a presigned direct-to-object upload ticket is issued.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PresignUploadResponse {

    private String uploadId;

    private String bucket;

    private String objectKey;

    private String presignedPutUrl;

    private String streamUrl;

    private int expiresInSeconds;

    private long maxUploadBytes;
}
