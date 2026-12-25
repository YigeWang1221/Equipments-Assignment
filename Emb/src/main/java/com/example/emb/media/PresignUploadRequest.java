package com.example.emb.media;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request payload to obtain a MinIO presigned PUT URL for direct client upload.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PresignUploadRequest {

    private String fileName;

    private String contentType;

    private Long fileSizeBytes;

    private MediaCategory category;

    private Integer stuWorkId;
}
