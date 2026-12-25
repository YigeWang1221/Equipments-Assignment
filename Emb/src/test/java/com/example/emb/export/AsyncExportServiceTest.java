package com.example.emb.export;

import com.example.emb.entity.Classdstutable;
import com.example.emb.entity.Stuworktable;
import com.example.emb.entity.Worktable;
import com.example.emb.mapper.ClassdStutableMapper;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.mapper.WorktableMapper;
import com.example.emb.websocket.RealtimeEventPublisher;
import io.minio.BucketExistsArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AsyncExportServiceTest {

    @Mock
    private WorktableMapper worktableMapper;

    @Mock
    private ClassdStutableMapper classdStutableMapper;

    @Mock
    private StuworktableMapper stuworktableMapper;

    @Mock
    private MinioClient minioClient;

    @Mock
    private RealtimeEventPublisher realtimeEventPublisher;

    @Mock
    private ExportWorker mockWorker;

    private HtmlSanitizerAndPdfService htmlSanitizerAndPdfService;
    private ExportWorker realWorker;

    @BeforeEach
    void setUp() {
        htmlSanitizerAndPdfService = new HtmlSanitizerAndPdfService();
        realWorker = new ExportWorker(
                worktableMapper,
                classdStutableMapper,
                stuworktableMapper,
                htmlSanitizerAndPdfService,
                minioClient,
                realtimeEventPublisher,
                "embzip",
                "http://localhost:9000/",
                3600);
    }

    @Test
    void submitGradeExcelExportCreatesQueuedJobAndNotifiesStomp() {
        AsyncExportService service = new AsyncExportService(mockWorker, realtimeEventPublisher);

        ExportJob job = service.submitGradeExcelExport(10, "teacher1");

        assertNotNull(job.getJobId());
        assertEquals(ExportJobType.GRADE_EXCEL, job.getType());
        assertEquals(ExportJobStatus.QUEUED, job.getStatus());
        assertEquals(10, job.getTargetId());
        assertEquals("teacher1", job.getRequestedBy());
        assertEquals(job, service.getJob(job.getJobId()));

        verify(realtimeEventPublisher).publishExportEvent(eq(job.getJobId()), eq("QUEUED"), any(Map.class));
        verify(mockWorker).executeGradeExcelExport(job);
    }

    @Test
    void executeGradeExcelExportUploadsToMinioAndPublishesCompletedEvent() throws Exception {
        Worktable work = new Worktable();
        work.setId(1);
        work.setClassid(10);
        work.setWorkname("Lab 1");

        Classdstutable stu = new Classdstutable();
        stu.setStuId(20260001L);
        stu.setStuName("Alice");
        stu.setGroupId(3);
        stu.setTeachingClassId(10);

        Stuworktable sub = new Stuworktable();
        sub.setId(50);
        sub.setWorkid(1);
        sub.setGroupId(3);
        sub.setMark(92.0);

        when(worktableMapper.selectList(any())).thenReturn(List.of(work));
        when(classdStutableMapper.selectList(any())).thenReturn(List.of(stu));
        when(stuworktableMapper.selectList(any())).thenReturn(List.of(sub));
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://localhost:9000/embzip/presigned-grades.xlsx");

        AsyncExportService service = new AsyncExportService(realWorker, realtimeEventPublisher);
        ExportJob job = service.submitGradeExcelExport(10, "teacher1");

        assertEquals(ExportJobStatus.COMPLETED, job.getStatus());
        assertEquals(100, job.getProgress());
        assertNotNull(job.getObjectKey());
        assertTrue(job.getObjectKey().endsWith(".xlsx"));
        assertEquals("http://localhost:9000/embzip/presigned-grades.xlsx", job.getDownloadUrl());
        assertNotNull(job.getCompletedAt());
        assertEquals(1L, service.countCompletedJobs());

        verify(minioClient).putObject(any(PutObjectArgs.class));
        ArgumentCaptor<Map<String, Object>> payloadCaptor = ArgumentCaptor.forClass(Map.class);
        verify(realtimeEventPublisher, atLeastOnce())
                .publishExportEvent(eq(job.getJobId()), eq("COMPLETED"), payloadCaptor.capture());
        assertEquals("http://localhost:9000/embzip/presigned-grades.xlsx",
                payloadCaptor.getValue().get("downloadUrl"));
    }

    @Test
    void executeSubmissionPdfQrZipExportUploadsZipAndPublishesCompletedEvent() throws Exception {
        Stuworktable sub = new Stuworktable();
        sub.setId(77);
        sub.setWorkid(2);
        sub.setGroupId(8);
        sub.setMark(88.5);
        sub.setWorkDoc("# Final Report\n<script>alert(1)</script>\nAll tests passed.");

        when(stuworktableMapper.selectList(any())).thenReturn(List.of(sub));
        when(minioClient.bucketExists(any(BucketExistsArgs.class))).thenReturn(true);
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://localhost:9000/embzip/presigned-submissions.zip");

        AsyncExportService service = new AsyncExportService(realWorker, realtimeEventPublisher);
        ExportJob job = service.submitSubmissionPdfQrZipExport(2, "teacher2");

        assertEquals(ExportJobStatus.COMPLETED, job.getStatus());
        assertEquals(100, job.getProgress());
        assertTrue(job.getObjectKey().endsWith(".zip"));
        assertEquals("http://localhost:9000/embzip/presigned-submissions.zip", job.getDownloadUrl());

        verify(minioClient).putObject(any(PutObjectArgs.class));
        verify(realtimeEventPublisher).publishExportEvent(eq(job.getJobId()), eq("COMPLETED"), any(Map.class));
    }
}
