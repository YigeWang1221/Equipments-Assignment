package com.example.emb.export;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExportJob {
    private String jobId;
    private ExportJobType type;
    private ExportJobStatus status;
    private int progress;
    private Integer targetId;
    private String objectKey;
    private String downloadUrl;
    private String fileName;
    private String errorMessage;
    private String requestedBy;
    private Instant createdAt;
    private Instant completedAt;
}
