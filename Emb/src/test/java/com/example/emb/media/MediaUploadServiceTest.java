package com.example.emb.media;

import com.example.emb.entity.Stuworktable;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.websocket.RealtimeEvent;
import com.example.emb.websocket.RealtimeEventPublisher;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.http.Method;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MediaUploadServiceTest {

    private static final long MAX_UPLOAD_BYTES = 335_544_320L; // 320 MiB
    private static final int PRESIGN_EXPIRY_SECONDS = 900;
    private static final Pattern DATE_UUID_KEY_PATTERN =
            Pattern.compile("^\\d{4}/\\d{2}/\\d{2}/[0-9a-f]{32}\\.[a-z0-9]+$");

    private MinioClient minioClient;
    private StuworktableMapper stuworktableMapper;
    private RealtimeEventPublisher realtimeEventPublisher;
    private MediaUploadService mediaUploadService;

    @BeforeEach
    void setUp() {
        minioClient = mock(MinioClient.class);
        stuworktableMapper = mock(StuworktableMapper.class);
        realtimeEventPublisher = mock(RealtimeEventPublisher.class);
        mediaUploadService = new MediaUploadService(
                minioClient,
                stuworktableMapper,
                realtimeEventPublisher,
                null,
                MAX_UPLOAD_BYTES,
                PRESIGN_EXPIRY_SECONDS,
                "/media",
                "embimg",
                "embvideo",
                "embzip"
        );
    }

    @Test
    void requestPresignedUploadGeneratesPutUrlForVideoImageAndArchive() throws Exception {
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://minio:9000/presigned-put-url");

        PresignUploadResponse videoRes = mediaUploadService.requestPresignedUpload(
                PresignUploadRequest.builder()
                        .fileName("demo-lab.mp4")
                        .contentType("video/mp4")
                        .fileSizeBytes(120_000_000L)
                        .category(MediaCategory.VIDEO)
                        .stuWorkId(42)
                        .build(),
                "student-01"
        );
        assertEquals("embvideo", videoRes.getBucket());
        assertTrue(DATE_UUID_KEY_PATTERN.matcher(videoRes.getObjectKey()).matches());
        assertTrue(videoRes.getObjectKey().endsWith(".mp4"));
        assertEquals("/media/embvideo/" + videoRes.getObjectKey(), videoRes.getStreamUrl());
        assertEquals("http://minio:9000/presigned-put-url", videoRes.getPresignedPutUrl());
        assertEquals(PRESIGN_EXPIRY_SECONDS, videoRes.getExpiresInSeconds());
        assertEquals(MAX_UPLOAD_BYTES, videoRes.getMaxUploadBytes());

        PresignUploadResponse imageRes = mediaUploadService.requestPresignedUpload(
                PresignUploadRequest.builder()
                        .fileName("pcb-layout.png")
                        .contentType("image/png")
                        .fileSizeBytes(2_048_000L)
                        .category(MediaCategory.IMAGE)
                        .build(),
                "student-01"
        );
        assertEquals("embimg", imageRes.getBucket());
        assertTrue(imageRes.getObjectKey().endsWith(".png"));
        assertEquals("/media/embimg/" + imageRes.getObjectKey(), imageRes.getStreamUrl());

        PresignUploadResponse archiveRes = mediaUploadService.requestPresignedUpload(
                PresignUploadRequest.builder()
                        .fileName("firmware.zip")
                        .contentType("application/zip")
                        .fileSizeBytes(15_000_000L)
                        .category(MediaCategory.ARCHIVE)
                        .stuWorkId(42)
                        .build(),
                "student-01"
        );
        assertEquals("embzip", archiveRes.getBucket());
        assertTrue(archiveRes.getObjectKey().endsWith(".zip"));
        assertEquals("/media/embzip/" + archiveRes.getObjectKey(), archiveRes.getStreamUrl());

        ArgumentCaptor<GetPresignedObjectUrlArgs> argsCaptor = ArgumentCaptor.forClass(GetPresignedObjectUrlArgs.class);
        verify(minioClient, times(3)).getPresignedObjectUrl(argsCaptor.capture());
        assertTrue(argsCaptor.getAllValues().stream().allMatch(a -> a.method() == Method.PUT));
    }

    @Test
    void requestPresignedUploadRejectsFilesExceeding320MbOrEmpty() throws Exception {
        PresignUploadRequest oversized = PresignUploadRequest.builder()
                .fileName("huge.mp4")
                .contentType("video/mp4")
                .fileSizeBytes(MAX_UPLOAD_BYTES + 1L)
                .category(MediaCategory.VIDEO)
                .build();

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> mediaUploadService.requestPresignedUpload(oversized, "student-01")
        );
        assertTrue(ex.getMessage().contains("exceeds maximum"));

        PresignUploadRequest empty = PresignUploadRequest.builder()
                .fileName("empty.mp4")
                .contentType("video/mp4")
                .fileSizeBytes(0L)
                .category(MediaCategory.VIDEO)
                .build();
        assertThrows(
                IllegalArgumentException.class,
                () -> mediaUploadService.requestPresignedUpload(empty, "student-01")
        );

        verify(minioClient, never()).getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class));
    }

    @Test
    void requestPresignedUploadRejectsInvalidMimeTypesAndExtensions() throws Exception {
        PresignUploadRequest badMime = PresignUploadRequest.builder()
                .fileName("demo.mp4")
                .contentType("application/x-msdownload")
                .fileSizeBytes(1024L)
                .category(MediaCategory.VIDEO)
                .build();
        assertThrows(
                IllegalArgumentException.class,
                () -> mediaUploadService.requestPresignedUpload(badMime, "student-01")
        );

        PresignUploadRequest badExt = PresignUploadRequest.builder()
                .fileName("malware.exe")
                .contentType("video/mp4")
                .fileSizeBytes(1024L)
                .category(MediaCategory.VIDEO)
                .build();
        assertThrows(
                IllegalArgumentException.class,
                () -> mediaUploadService.requestPresignedUpload(badExt, "student-01")
        );

        verify(minioClient, never()).getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void completeUploadVerifiesStatObjectUpdatesStuworktableAndPublishesMediaVerifiedEvent() throws Exception {
        SimpMessagingTemplate messagingTemplate = mock(SimpMessagingTemplate.class);
        ObjectProvider<SimpMessagingTemplate> templateProvider = mock(ObjectProvider.class);
        when(templateProvider.getIfAvailable()).thenReturn(messagingTemplate);
        RealtimeEventPublisher realPublisher = new RealtimeEventPublisher(templateProvider);

        MediaUploadService service = new MediaUploadService(
                minioClient,
                stuworktableMapper,
                realPublisher,
                null,
                MAX_UPLOAD_BYTES,
                PRESIGN_EXPIRY_SECONDS,
                "/media",
                "embimg",
                "embvideo",
                "embzip"
        );

        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://minio:9000/put-url")
                .thenReturn("http://minio:9000/get-url");

        PresignUploadResponse ticket = service.requestPresignedUpload(
                PresignUploadRequest.builder()
                        .fileName("stm32-demo.mp4")
                        .contentType("video/mp4")
                        .fileSizeBytes(50_000_000L)
                        .category(MediaCategory.VIDEO)
                        .stuWorkId(77)
                        .build(),
                "student-77"
        );

        StatObjectResponse statResponse = mock(StatObjectResponse.class);
        when(statResponse.size()).thenReturn(50_123_456L);
        when(statResponse.etag()).thenReturn("etag-abc123");
        when(minioClient.statObject(any(StatObjectArgs.class))).thenReturn(statResponse);

        Stuworktable existingWork = new Stuworktable();
        existingWork.setId(77);
        existingWork.setWorkid(10);
        when(stuworktableMapper.selectById(77)).thenReturn(existingWork);

        MediaAsset verified = service.completeUpload(
                MediaCompleteRequest.builder()
                        .uploadId(ticket.getUploadId())
                        .checksumSha256("deadbeef")
                        .build()
        );

        // Verify MinIO statObject call
        ArgumentCaptor<StatObjectArgs> statCaptor = ArgumentCaptor.forClass(StatObjectArgs.class);
        verify(minioClient).statObject(statCaptor.capture());
        assertEquals("embvideo", statCaptor.getValue().bucket());
        assertEquals(ticket.getObjectKey(), statCaptor.getValue().object());

        // Verify metadata state
        assertEquals(MediaAsset.STATUS_VERIFIED, verified.getStatus());
        assertEquals("etag-abc123", verified.getEtag());
        assertEquals(50_123_456L, verified.getSizeBytes());
        assertEquals("http://minio:9000/get-url", verified.getPresignedGetUrl());
        assertEquals("deadbeef", verified.getChecksumSha256());
        assertNotNull(verified.getVerifiedAt());

        // Verify Stuworktable video link updated while preserving workid
        verify(stuworktableMapper).updateById(existingWork);
        assertEquals(ticket.getStreamUrl(), existingWork.getVideo());
        assertEquals(10, existingWork.getWorkid());

        // Verify STOMP MEDIA_VERIFIED event broadcast
        ArgumentCaptor<RealtimeEvent> eventCaptor = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(messagingTemplate).convertAndSend(eq(RealtimeEventPublisher.TOPIC_MEDIA), eventCaptor.capture());
        RealtimeEvent publishedEvent = eventCaptor.getValue();
        assertEquals("MEDIA_VERIFIED", publishedEvent.getType());
        assertEquals(ticket.getUploadId(), publishedEvent.getEntityId());
        assertEquals("VERIFIED", publishedEvent.getStatus());
        assertEquals(ticket.getStreamUrl(), publishedEvent.getPayload().get("streamUrl"));
    }

    @Test
    void completeUploadUpdatesArchiveZipFieldAndListsOnlyVerifiedAssets() throws Exception {
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://minio:9000/put-1")
                .thenReturn("http://minio:9000/put-2")
                .thenReturn("http://minio:9000/get-1");

        PresignUploadResponse archiveTicket = mediaUploadService.requestPresignedUpload(
                PresignUploadRequest.builder()
                        .fileName("report.zip")
                        .contentType("application/zip")
                        .fileSizeBytes(4_000_000L)
                        .category(MediaCategory.ARCHIVE)
                        .build(),
                "student-02"
        );

        // Leave a second upload pending
        mediaUploadService.requestPresignedUpload(
                PresignUploadRequest.builder()
                        .fileName("pending.png")
                        .contentType("image/png")
                        .fileSizeBytes(512_000L)
                        .category(MediaCategory.IMAGE)
                        .build(),
                "student-02"
        );

        StatObjectResponse stat = mock(StatObjectResponse.class);
        when(stat.size()).thenReturn(4_000_000L);
        when(stat.etag()).thenReturn("etag-zip");
        when(minioClient.statObject(any(StatObjectArgs.class))).thenReturn(stat);

        Stuworktable work = new Stuworktable();
        work.setId(88);
        work.setWorkid(5);
        when(stuworktableMapper.selectById(88)).thenReturn(work);

        mediaUploadService.completeUpload(
                MediaCompleteRequest.builder()
                        .uploadId(archiveTicket.getUploadId())
                        .stuWorkId(88)
                        .build()
        );

        verify(stuworktableMapper).updateById(work);
        assertEquals(archiveTicket.getStreamUrl(), work.getZip());
        verify(realtimeEventPublisher).publishMediaEvent(
                eq(archiveTicket.getUploadId()),
                eq("VERIFIED"),
                any(Map.class)
        );

        List<MediaAsset> verifiedList = mediaUploadService.listVerifiedAssets();
        assertEquals(1, verifiedList.size());
        assertEquals(archiveTicket.getUploadId(), verifiedList.get(0).getUploadId());
    }

    @Test
    void completeUploadRejectsObjectExceeding320MbInStorage() throws Exception {
        when(minioClient.getPresignedObjectUrl(any(GetPresignedObjectUrlArgs.class)))
                .thenReturn("http://minio:9000/put-url");

        PresignUploadResponse ticket = mediaUploadService.requestPresignedUpload(
                PresignUploadRequest.builder()
                        .fileName("spoofed-size.mp4")
                        .contentType("video/mp4")
                        .fileSizeBytes(10_000_000L)
                        .category(MediaCategory.VIDEO)
                        .build(),
                "student-03"
        );

        StatObjectResponse oversizedStat = mock(StatObjectResponse.class);
        when(oversizedStat.size()).thenReturn(MAX_UPLOAD_BYTES + 1024L);
        when(minioClient.statObject(any(StatObjectArgs.class))).thenReturn(oversizedStat);

        assertThrows(
                IllegalArgumentException.class,
                () -> mediaUploadService.completeUpload(
                        MediaCompleteRequest.builder().uploadId(ticket.getUploadId()).build()
                )
        );
        assertEquals(MediaAsset.STATUS_PENDING, mediaUploadService.getAsset(ticket.getUploadId()).getStatus());
        verify(realtimeEventPublisher, never()).publishMediaEvent(any(), any(), any());
    }
}
