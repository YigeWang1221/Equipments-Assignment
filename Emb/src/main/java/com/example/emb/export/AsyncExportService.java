package com.example.emb.export;

import com.example.emb.websocket.RealtimeEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Coordinates asynchronous export job lifecycle, in-memory job tracking,
 * and STOMP event notifications.
 */
@Service
public class AsyncExportService {

    private final ConcurrentHashMap<String, ExportJob> jobStore = new ConcurrentHashMap<>();
    private final ExportWorker exportWorker;
    private final RealtimeEventPublisher realtimeEventPublisher;

    public AsyncExportService(ExportWorker exportWorker, RealtimeEventPublisher realtimeEventPublisher) {
        this.exportWorker = exportWorker;
        this.realtimeEventPublisher = realtimeEventPublisher;
    }

    public ExportJob submitGradeExcelExport(int classId, String requestedBy) {
        String jobId = UUID.randomUUID().toString();
        ExportJob job = ExportJob.builder()
                .jobId(jobId)
                .type(ExportJobType.GRADE_EXCEL)
                .status(ExportJobStatus.QUEUED)
                .progress(0)
                .targetId(classId)
                .fileName("class-" + classId + "-grades.xlsx")
                .requestedBy(requestedBy != null ? requestedBy : "system")
                .createdAt(Instant.now())
                .build();

        jobStore.put(jobId, job);
        realtimeEventPublisher.publishExportEvent(
                jobId,
                ExportJobStatus.QUEUED.name(),
                ExportWorker.toEventPayload(job));
        exportWorker.executeGradeExcelExport(job);
        return job;
    }

    public ExportJob submitSubmissionPdfQrZipExport(int workId, String requestedBy) {
        String jobId = UUID.randomUUID().toString();
        ExportJob job = ExportJob.builder()
                .jobId(jobId)
                .type(ExportJobType.SUBMISSION_PDF_QR_ZIP)
                .status(ExportJobStatus.QUEUED)
                .progress(0)
                .targetId(workId)
                .fileName("work-" + workId + "-submissions-qr.zip")
                .requestedBy(requestedBy != null ? requestedBy : "system")
                .createdAt(Instant.now())
                .build();

        jobStore.put(jobId, job);
        realtimeEventPublisher.publishExportEvent(
                jobId,
                ExportJobStatus.QUEUED.name(),
                ExportWorker.toEventPayload(job));
        exportWorker.executeSubmissionPdfQrZipExport(job);
        return job;
    }

    public ExportJob getJob(String jobId) {
        return jobStore.get(jobId);
    }

    public List<ExportJob> listJobs() {
        return jobStore.values().stream()
                .sorted(Comparator.comparing(ExportJob::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    public long countCompletedJobs() {
        return jobStore.values().stream()
                .filter(j -> j.getStatus() == ExportJobStatus.COMPLETED)
                .count();
    }
}
