package com.example.emb.media;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Callback payload sent by the client after completing a direct PUT upload to MinIO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MediaCompleteRequest {

    private String uploadId;

    private Integer stuWorkId;

    private String checksumSha256;
}
