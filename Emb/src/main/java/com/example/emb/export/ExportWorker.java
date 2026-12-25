package com.example.emb.export;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.example.emb.entity.Classdstutable;
import com.example.emb.entity.Stuworktable;
import com.example.emb.entity.Worktable;
import com.example.emb.mapper.ClassdStutableMapper;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.mapper.WorktableMapper;
import com.example.emb.websocket.RealtimeEventPublisher;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.http.Method;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Dedicated Spring bean executing @Async export jobs on exportTaskExecutor
 * so Spring AOP properly proxies async invocation.
 */
@Component
public class ExportWorker {

    private static final Logger log = LoggerFactory.getLogger(ExportWorker.class);

    private static final String XLSX_CONTENT_TYPE =
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final String ZIP_CONTENT_TYPE = "application/zip";

    private final WorktableMapper worktableMapper;
    private final ClassdStutableMapper classdStutableMapper;
    private final StuworktableMapper stuworktableMapper;
    private final HtmlSanitizerAndPdfService htmlSanitizerAndPdfService;
    private final MinioClient minioClient;
    private final RealtimeEventPublisher realtimeEventPublisher;

    private final String bucketZip;
    private final String minioBaseUrl;
    private final int presignExpirySeconds;

    @Autowired
    public ExportWorker(
            WorktableMapper worktableMapper,
            ClassdStutableMapper classdStutableMapper,
            StuworktableMapper stuworktableMapper,
            HtmlSanitizerAndPdfService htmlSanitizerAndPdfService,
            @Autowired(required = false) MinioClient minioClient,
            RealtimeEventPublisher realtimeEventPublisher,
            @Value("${minio.bucketZip:embzip}") String bucketZip,
            @Value("${minio.base-url:http://localhost:9000/}") String minioBaseUrl,
            @Value("${app.export.presign-expiry-seconds:3600}") int presignExpirySeconds) {
        this.worktableMapper = worktableMapper;
        this.classdStutableMapper = classdStutableMapper;
        this.stuworktableMapper = stuworktableMapper;
        this.htmlSanitizerAndPdfService = htmlSanitizerAndPdfService;
        this.minioClient = minioClient;
        this.realtimeEventPublisher = realtimeEventPublisher;
        this.bucketZip = bucketZip;
        this.minioBaseUrl = minioBaseUrl;
        this.presignExpirySeconds = presignExpirySeconds;
    }

    @Async("exportTaskExecutor")
    public void executeGradeExcelExport(ExportJob job) {
        int classId = job.getTargetId();
        try {
            updateProgress(job, ExportJobStatus.PROCESSING, 10);

            QueryWrapper<Worktable> workQuery = new QueryWrapper<>();
            workQuery.eq("classid", classId);
            List<Worktable> works = safeList(worktableMapper.selectList(workQuery));

            QueryWrapper<Classdstutable> stuQuery = new QueryWrapper<>();
            stuQuery.eq("TeachingClassId", classId).or().eq("classId", classId);
            List<Classdstutable> students = safeList(classdStutableMapper.selectList(stuQuery));

            List<Stuworktable> submissions = Collections.emptyList();
            if (!works.isEmpty()) {
                List<Integer> workIds = works.stream()
                        .map(Worktable::getId)
                        .collect(Collectors.toList());
                QueryWrapper<Stuworktable> subQuery = new QueryWrapper<>();
                subQuery.in("workid", workIds);
                submissions = safeList(stuworktableMapper.selectList(subQuery));
            }

            updateProgress(job, ExportJobStatus.PROCESSING, 45);
            byte[] xlsxBytes = buildGradeWorkbookBytes(classId, works, students, submissions);

            updateProgress(job, ExportJobStatus.PROCESSING, 75);
            String objectKey = "exports/grades/class-" + classId + "-" + job.getJobId() + ".xlsx";
            String downloadUrl = uploadAndPresign(objectKey, xlsxBytes, XLSX_CONTENT_TYPE);

            job.setObjectKey(objectKey);
            job.setDownloadUrl(downloadUrl);
            job.setProgress(100);
            job.setStatus(ExportJobStatus.COMPLETED);
            job.setCompletedAt(Instant.now());

            realtimeEventPublisher.publishExportEvent(
                    job.getJobId(),
                    ExportJobStatus.COMPLETED.name(),
                    toEventPayload(job));
        } catch (Exception ex) {
            log.error("Grade Excel export job {} failed: {}", job.getJobId(), ex.getMessage(), ex);
            markFailed(job, ex);
        }
    }

    @Async("exportTaskExecutor")
    public void executeSubmissionPdfQrZipExport(ExportJob job) {
        int workId = job.getTargetId();
        try {
            updateProgress(job, ExportJobStatus.PROCESSING, 10);

            QueryWrapper<Stuworktable> subQuery = new QueryWrapper<>();
            subQuery.eq("workid", workId);
            List<Stuworktable> submissions = safeList(stuworktableMapper.selectList(subQuery));

            updateProgress(job, ExportJobStatus.PROCESSING, 40);
            byte[] zipBytes = htmlSanitizerAndPdfService.packageSubmissionsToZip(workId, submissions);

            updateProgress(job, ExportJobStatus.PROCESSING, 75);
            String objectKey = "exports/submissions/work-" + workId + "-" + job.getJobId() + ".zip";
            String downloadUrl = uploadAndPresign(objectKey, zipBytes, ZIP_CONTENT_TYPE);

            job.setObjectKey(objectKey);
            job.setDownloadUrl(downloadUrl);
            job.setProgress(100);
            job.setStatus(ExportJobStatus.COMPLETED);
            job.setCompletedAt(Instant.now());

            realtimeEventPublisher.publishExportEvent(
                    job.getJobId(),
                    ExportJobStatus.COMPLETED.name(),
                    toEventPayload(job));
        } catch (Exception ex) {
            log.error("Submission PDF+QR ZIP export job {} failed: {}", job.getJobId(), ex.getMessage(), ex);
            markFailed(job, ex);
        }
    }

    byte[] buildGradeWorkbookBytes(
            int classId,
            List<Worktable> works,
            List<Classdstutable> students,
            List<Stuworktable> submissions) throws IOException {
        Map<String, Double> markByWorkAndGroup = new HashMap<>();
        for (Stuworktable sub : submissions) {
            if (sub.getGroupId() != null && sub.getMark() != null) {
                markByWorkAndGroup.put(sub.getWorkid() + ":" + sub.getGroupId(), sub.getMark());
            }
        }

        try (Workbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("Class_" + classId + "_Grades");

            CellStyle headerStyle = workbook.createCellStyle();
            Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerStyle.setFont(headerFont);

            Row headerRow = sheet.createRow(0);
            createStyledCell(headerRow, 0, "Student ID", headerStyle);
            createStyledCell(headerRow, 1, "Student Name", headerStyle);
            createStyledCell(headerRow, 2, "Group ID", headerStyle);

            for (int i = 0; i < works.size(); i++) {
                Worktable w = works.get(i);
                String title = (w.getWorkname() != null && !w.getWorkname().isBlank())
                        ? w.getWorkname()
                        : ("Work #" + w.getId());
                createStyledCell(headerRow, 3 + i, title, headerStyle);
            }
            int avgColIdx = 3 + works.size();
            createStyledCell(headerRow, avgColIdx, "Average Score", headerStyle);

            for (int rowIdx = 0; rowIdx < students.size(); rowIdx++) {
                Classdstutable student = students.get(rowIdx);
                Row row = sheet.createRow(rowIdx + 1);
                row.createCell(0).setCellValue(student.getStuId() != null ? String.valueOf(student.getStuId()) : "");
                row.createCell(1).setCellValue(student.getStuName() != null ? student.getStuName() : "");
                row.createCell(2).setCellValue(student.getGroupId() != null ? String.valueOf(student.getGroupId()) : "");

                double totalMark = 0.0;
                int gradedCount = 0;
                for (int wIdx = 0; wIdx < works.size(); wIdx++) {
                    Worktable w = works.get(wIdx);
                    Double mark = (student.getGroupId() != null && w.getId() != null)
                            ? markByWorkAndGroup.get(w.getId() + ":" + student.getGroupId())
                            : null;
                    if (mark != null) {
                        row.createCell(3 + wIdx).setCellValue(mark);
                        totalMark += mark;
                        gradedCount++;
                    } else {
                        row.createCell(3 + wIdx).setCellValue("");
                    }
                }
                if (gradedCount > 0) {
                    double avg = Math.round((totalMark / gradedCount) * 100.0) / 100.0;
                    row.createCell(avgColIdx).setCellValue(avg);
                } else {
                    row.createCell(avgColIdx).setCellValue("");
                }
            }

            workbook.write(out);
            return out.toByteArray();
        }
    }

    private String uploadAndPresign(String objectKey, byte[] bytes, String contentType) {
        String fallbackUrl = buildFallbackUrl(objectKey);
        if (minioClient == null) {
            log.warn("MinioClient bean unavailable; returning fallback URL {}", fallbackUrl);
            return fallbackUrl;
        }
        try {
            boolean exists = minioClient.bucketExists(BucketExistsArgs.builder().bucket(bucketZip).build());
            if (!exists) {
                minioClient.makeBucket(MakeBucketArgs.builder().bucket(bucketZip).build());
            }
            try (ByteArrayInputStream bais = new ByteArrayInputStream(bytes)) {
                minioClient.putObject(PutObjectArgs.builder()
                        .bucket(bucketZip)
                        .object(objectKey)
                        .stream(bais, bytes.length, -1)
                        .contentType(contentType)
                        .build());
            }
            String presigned = minioClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                    .method(Method.GET)
                    .bucket(bucketZip)
                    .object(objectKey)
                    .expiry(presignExpirySeconds, TimeUnit.SECONDS)
                    .build());
            return (presigned != null && !presigned.isBlank()) ? presigned : fallbackUrl;
        } catch (Exception ex) {
            log.warn("MinIO upload/presign failed for {}, falling back to direct URL: {}",
                    objectKey, ex.getMessage());
            return fallbackUrl;
        }
    }

    private String buildFallbackUrl(String objectKey) {
        String base = (minioBaseUrl == null || minioBaseUrl.isBlank()) ? "http://localhost:9000/" : minioBaseUrl;
        if (!base.endsWith("/")) {
            base = base + "/";
        }
        return base + bucketZip + "/" + objectKey;
    }

    private void updateProgress(ExportJob job, ExportJobStatus status, int progress) {
        job.setStatus(status);
        job.setProgress(progress);
        realtimeEventPublisher.publishExportEvent(job.getJobId(), status.name(), toEventPayload(job));
    }

    private void markFailed(ExportJob job, Exception ex) {
        job.setStatus(ExportJobStatus.FAILED);
        job.setErrorMessage(ex.getMessage());
        job.setCompletedAt(Instant.now());
        realtimeEventPublisher.publishExportEvent(
                job.getJobId(),
                ExportJobStatus.FAILED.name(),
                toEventPayload(job));
    }

    private void createStyledCell(Row row, int colIdx, String value, CellStyle style) {
        Cell cell = row.createCell(colIdx);
        cell.setCellValue(value);
        cell.setCellStyle(style);
    }

    private <T> List<T> safeList(List<T> list) {
        return list != null ? list : Collections.emptyList();
    }

    public static Map<String, Object> toEventPayload(ExportJob job) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("jobId", job.getJobId());
        payload.put("type", job.getType() != null ? job.getType().name() : null);
        payload.put("status", job.getStatus() != null ? job.getStatus().name() : null);
        payload.put("progress", job.getProgress());
        payload.put("targetId", job.getTargetId());
        payload.put("fileName", job.getFileName());
        payload.put("objectKey", job.getObjectKey());
        payload.put("downloadUrl", job.getDownloadUrl());
        payload.put("errorMessage", job.getErrorMessage());
        payload.put("requestedBy", job.getRequestedBy());
        return payload;
    }
}
