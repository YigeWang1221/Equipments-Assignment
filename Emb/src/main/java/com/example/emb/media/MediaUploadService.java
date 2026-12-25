package com.example.emb.media;

import com.example.emb.entity.Stuworktable;
import com.example.emb.mapper.StuworktableMapper;
import com.example.emb.websocket.RealtimeEventPublisher;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.StatObjectArgs;
import io.minio.StatObjectResponse;
import io.minio.http.Method;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * Direct-to-object media pipeline backed by MinIO presigned URLs (up to 320MB),
 * server-side object verification callbacks, and Nginx HTTP Range streaming URLs.
 */
@Service
public class MediaUploadService {

    private static final Logger log = LoggerFactory.getLogger(MediaUploadService.class);
    private static final DateTimeFormatter DATE_SHARD_FORMATTER = DateTimeFormatter.ofPattern("yyyy/MM/dd");
    private static final String REDIS_KEY_PREFIX = "emb:media:asset:";
    private static final Duration REDIS_ASSET_TTL = Duration.ofHours(24);

    public static final long DEFAULT_MAX_UPLOAD_BYTES = 335_544_320L; // 320 MiB
    public static final int DEFAULT_PRESIGN_EXPIRY_SECONDS = 900;

    private final ObjectProvider<MinioClient> minioClientProvider;
    private final MinioClient directMinioClient;
    private final StuworktableMapper stuworktableMapper;
    private final RealtimeEventPublisher realtimeEventPublisher;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    private final long maxUploadBytes;
    private final int presignExpirySeconds;
    private final String streamBaseUrl;
    private final String bucketImg;
    private final String bucketVideo;
    private final String bucketZip;

    private final ConcurrentHashMap<String, MediaAsset> assetStore = new ConcurrentHashMap<>();

    @Autowired
    public MediaUploadService(
            ObjectProvider<MinioClient> minioClientProvider,
            ObjectProvider<StuworktableMapper> stuworktableMapperProvider,
            ObjectProvider<RealtimeEventPublisher> realtimeEventPublisherProvider,
            ObjectProvider<StringRedisTemplate> redisTemplateProvider,
            ObjectProvider<ObjectMapper> objectMapperProvider,
            @Value("${app.media.max-upload-bytes:335544320}") long maxUploadBytes,
            @Value("${app.media.presign-expiry-seconds:900}") int presignExpirySeconds,
            @Value("${app.media.stream-base-url:/media}") String streamBaseUrl,
            @Value("${minio.bucketImg:embimg}") String bucketImg,
            @Value("${minio.bucketVideo:embvideo}") String bucketVideo,
            @Value("${minio.bucketZip:embzip}") String bucketZip
    ) {
        this.minioClientProvider = minioClientProvider;
        this.directMinioClient = null;
        this.stuworktableMapper = stuworktableMapperProvider != null ? stuworktableMapperProvider.getIfAvailable() : null;
        this.realtimeEventPublisher = realtimeEventPublisherProvider != null ? realtimeEventPublisherProvider.getIfAvailable() : null;
        this.redisTemplate = redisTemplateProvider != null ? redisTemplateProvider.getIfAvailable() : null;
        this.objectMapper = objectMapperProvider != null && objectMapperProvider.getIfAvailable() != null
                ? objectMapperProvider.getIfAvailable()
                : new ObjectMapper().findAndRegisterModules();
        this.maxUploadBytes = maxUploadBytes > 0 ? maxUploadBytes : DEFAULT_MAX_UPLOAD_BYTES;
        this.presignExpirySeconds = presignExpirySeconds > 0 ? presignExpirySeconds : DEFAULT_PRESIGN_EXPIRY_SECONDS;
        this.streamBaseUrl = normalizeStreamBaseUrl(streamBaseUrl);
        this.bucketImg = bucketImg;
        this.bucketVideo = bucketVideo;
        this.bucketZip = bucketZip;
    }

    /**
     * Direct constructor for unit tests without a Spring container or live MinIO server.
     */
    public MediaUploadService(
            MinioClient minioClient,
            StuworktableMapper stuworktableMapper,
            RealtimeEventPublisher realtimeEventPublisher,
            StringRedisTemplate redisTemplate,
            long maxUploadBytes,
            int presignExpirySeconds,
            String streamBaseUrl,
            String bucketImg,
            String bucketVideo,
            String bucketZip
    ) {
        this.minioClientProvider = null;
        this.directMinioClient = minioClient;
        this.stuworktableMapper = stuworktableMapper;
        this.realtimeEventPublisher = realtimeEventPublisher;
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper().findAndRegisterModules();
        this.maxUploadBytes = maxUploadBytes > 0 ? maxUploadBytes : DEFAULT_MAX_UPLOAD_BYTES;
        this.presignExpirySeconds = presignExpirySeconds > 0 ? presignExpirySeconds : DEFAULT_PRESIGN_EXPIRY_SECONDS;
        this.streamBaseUrl = normalizeStreamBaseUrl(streamBaseUrl);
        this.bucketImg = bucketImg;
        this.bucketVideo = bucketVideo;
        this.bucketZip = bucketZip;
    }

    /**
     * Validates the upload request and generates a MinIO presigned PUT URL along with
     * an Nginx HTTP Range streaming URL and a pending MediaAsset ticket.
     */
    public PresignUploadResponse requestPresignedUpload(PresignUploadRequest req, String uploadedBy) {
        if (req == null) {
            throw new IllegalArgumentException("Presign upload request must not be null");
        }
        MediaCategory category = req.getCategory();
        if (category == null) {
            throw new IllegalArgumentException("Media category is required (VIDEO, IMAGE, or ARCHIVE)");
        }
        if (req.getFileSizeBytes() == null || req.getFileSizeBytes() <= 0) {
            throw new IllegalArgumentException("File size must be greater than 0 bytes");
        }
        if (req.getFileSizeBytes() > maxUploadBytes) {
            throw new IllegalArgumentException(
                    String.format("File size %d bytes exceeds maximum allowed upload size of %d bytes",
                            req.getFileSizeBytes(), maxUploadBytes));
        }

        String sanitizedFileName = sanitizeFileName(req.getFileName());
        String extension = extractExtension(sanitizedFileName);
        if (!category.isExtensionAllowed(extension)) {
            throw new IllegalArgumentException(
                    String.format("File extension '%s' is not allowed for category %s (allowed: %s)",
                            extension, category, category.getAllowedExtensions()));
        }
        if (!category.isMimeAllowed(req.getContentType())) {
            throw new IllegalArgumentException(
                    String.format("Content type '%s' is not allowed for category %s (allowed: %s)",
                            req.getContentType(), category, category.getAllowedMimeTypes()));
        }

        String bucket = resolveBucket(category);
        String uploadId = UUID.randomUUID().toString();
        String objectKey = buildObjectKey(extension);
        String streamUrl = buildStreamUrl(bucket, objectKey);

        String presignedPutUrl = generatePresignedUrl(Method.PUT, bucket, objectKey);

        MediaAsset pendingAsset = MediaAsset.builder()
                .uploadId(uploadId)
                .bucket(bucket)
                .objectKey(objectKey)
                .originalFileName(sanitizedFileName)
                .contentType(normalizeMime(req.getContentType()))
                .sizeBytes(req.getFileSizeBytes())
                .streamUrl(streamUrl)
                .category(category)
                .status(MediaAsset.STATUS_PENDING)
                .stuWorkId(req.getStuWorkId())
                .uploadedBy(uploadedBy != null && !uploadedBy.isBlank() ? uploadedBy : "anonymous")
                .createdAt(Instant.now())
                .build();

        assetStore.put(uploadId, pendingAsset);
        mirrorToRedis(pendingAsset);

        return PresignUploadResponse.builder()
                .uploadId(uploadId)
                .bucket(bucket)
                .objectKey(objectKey)
                .presignedPutUrl(presignedPutUrl)
                .streamUrl(streamUrl)
                .expiresInSeconds(presignExpirySeconds)
                .maxUploadBytes(maxUploadBytes)
                .build();
    }

    /**
     * Verifies via MinIO statObject that the uploaded object landed safely, updates
     * Stuworktable when linked to a submission, generates a presigned GET URL, and
     * broadcasts a STOMP MEDIA_VERIFIED event.
     */
    public MediaAsset completeUpload(MediaCompleteRequest req) {
        if (req == null || req.getUploadId() == null || req.getUploadId().isBlank()) {
            throw new IllegalArgumentException("uploadId is required to complete upload");
        }

        MediaAsset asset = assetStore.get(req.getUploadId());
        if (asset == null) {
            throw new IllegalArgumentException("Unknown or expired uploadId: " + req.getUploadId());
        }

        StatObjectResponse stat = statObject(asset.getBucket(), asset.getObjectKey());
        long actualSize = stat.size();
        if (actualSize <= 0) {
            throw new IllegalArgumentException("Uploaded object is empty in object storage");
        }
        if (actualSize > maxUploadBytes) {
            throw new IllegalArgumentException(
                    String.format("Uploaded object size %d bytes exceeds maximum allowed size of %d bytes",
                            actualSize, maxUploadBytes));
        }

        asset.setEtag(stat.etag());
        asset.setSizeBytes(actualSize);
        asset.setStatus(MediaAsset.STATUS_VERIFIED);
        asset.setVerifiedAt(Instant.now());
        if (req.getChecksumSha256() != null && !req.getChecksumSha256().isBlank()) {
            asset.setChecksumSha256(req.getChecksumSha256().trim());
        }

        Integer effectiveStuWorkId = req.getStuWorkId() != null ? req.getStuWorkId() : asset.getStuWorkId();
        if (effectiveStuWorkId != null) {
            asset.setStuWorkId(effectiveStuWorkId);
            updateStudentWorkMediaLink(effectiveStuWorkId, asset);
        }

        String presignedGetUrl = getPresignedDownloadUrl(asset.getBucket(), asset.getObjectKey());
        asset.setPresignedGetUrl(presignedGetUrl);

        assetStore.put(asset.getUploadId(), asset);
        mirrorToRedis(asset);

        publishVerifiedEvent(asset);
        return asset;
    }

    /**
     * Generates a time-limited presigned GET URL for downloading an object from MinIO.
     */
    public String getPresignedDownloadUrl(String bucket, String objectKey) {
        if (bucket == null || bucket.isBlank()) {
            throw new IllegalArgumentException("Bucket is required");
        }
        if (!allowedBuckets().contains(bucket)) {
            throw new IllegalArgumentException("Unsupported media bucket: " + bucket);
        }
        if (objectKey == null || objectKey.isBlank() || objectKey.contains("..")) {
            throw new IllegalArgumentException("Invalid objectKey");
        }
        return generatePresignedUrl(Method.GET, bucket, objectKey);
    }

    /**
     * Returns all verified media assets ordered from most recently verified to oldest.
     */
    public List<MediaAsset> listVerifiedAssets() {
        return assetStore.values().stream()
                .filter(asset -> MediaAsset.STATUS_VERIFIED.equals(asset.getStatus()))
                .sorted(Comparator.comparing(
                        MediaAsset::getVerifiedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());
    }

    public MediaAsset getAsset(String uploadId) {
        return uploadId == null ? null : assetStore.get(uploadId);
    }

    public String buildStreamUrl(String bucket, String objectKey) {
        String cleanKey = objectKey.startsWith("/") ? objectKey.substring(1) : objectKey;
        return streamBaseUrl + "/" + bucket + "/" + cleanKey;
    }

    public int getPresignExpirySeconds() {
        return presignExpirySeconds;
    }

    public long getMaxUploadBytes() {
        return maxUploadBytes;
    }

    private MinioClient requireMinioClient() {
        MinioClient client = directMinioClient != null
                ? directMinioClient
                : (minioClientProvider != null ? minioClientProvider.getIfAvailable() : null);
        if (client == null) {
            throw new IllegalStateException("MinioClient bean is not available");
        }
        return client;
    }

    private String generatePresignedUrl(Method method, String bucket, String objectKey) {
        try {
            return requireMinioClient().getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(method)
                            .bucket(bucket)
                            .object(objectKey)
                            .expiry(presignExpirySeconds, TimeUnit.SECONDS)
                            .build());
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate MinIO presigned " + method + " URL: " + ex.getMessage(), ex);
        }
    }

    private StatObjectResponse statObject(String bucket, String objectKey) {
        try {
            return requireMinioClient().statObject(
                    StatObjectArgs.builder()
                            .bucket(bucket)
                            .object(objectKey)
                            .build());
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException(
                    "Object verification failed in MinIO for " + bucket + "/" + objectKey + ": " + ex.getMessage(), ex);
        }
    }

    private void updateStudentWorkMediaLink(Integer stuWorkId, MediaAsset asset) {
        if (stuworktableMapper == null) {
            log.debug("StuworktableMapper unavailable, skipping work link update for stuWorkId={}", stuWorkId);
            return;
        }
        if (asset.getCategory() != MediaCategory.VIDEO && asset.getCategory() != MediaCategory.ARCHIVE) {
            return;
        }
        Stuworktable existing = stuworktableMapper.selectById(stuWorkId);
        if (existing == null) {
            log.warn("Stuworktable record not found for stuWorkId={}, skipping media link update", stuWorkId);
            return;
        }
        if (asset.getCategory() == MediaCategory.VIDEO) {
            existing.setVideo(asset.getStreamUrl());
        } else {
            existing.setZip(asset.getStreamUrl());
        }
        stuworktableMapper.updateById(existing);
    }

    private void publishVerifiedEvent(MediaAsset asset) {
        if (realtimeEventPublisher == null) {
            return;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("uploadId", asset.getUploadId());
        payload.put("bucket", asset.getBucket());
        payload.put("objectKey", asset.getObjectKey());
        payload.put("originalFileName", asset.getOriginalFileName());
        payload.put("contentType", asset.getContentType());
        payload.put("sizeBytes", asset.getSizeBytes());
        payload.put("etag", asset.getEtag());
        payload.put("streamUrl", asset.getStreamUrl());
        payload.put("presignedGetUrl", asset.getPresignedGetUrl());
        payload.put("category", asset.getCategory().name());
        payload.put("stuWorkId", asset.getStuWorkId());
        payload.put("uploadedBy", asset.getUploadedBy());
        realtimeEventPublisher.publishMediaEvent(asset.getUploadId(), MediaAsset.STATUS_VERIFIED, payload);
    }

    private void mirrorToRedis(MediaAsset asset) {
        if (redisTemplate == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(asset);
            redisTemplate.opsForValue().set(REDIS_KEY_PREFIX + asset.getUploadId(), json, REDIS_ASSET_TTL);
        } catch (Exception ex) {
            log.debug("Skipping Redis mirror for media asset {}: {}", asset.getUploadId(), ex.getMessage());
        }
    }

    private String resolveBucket(MediaCategory category) {
        return switch (category) {
            case VIDEO -> bucketVideo;
            case IMAGE -> bucketImg;
            case ARCHIVE -> bucketZip;
        };
    }

    private Set<String> allowedBuckets() {
        return Set.of(bucketImg, bucketVideo, bucketZip);
    }

    private String buildObjectKey(String extension) {
        String dateShard = DATE_SHARD_FORMATTER.format(LocalDate.now(ZoneOffset.UTC));
        String uuid = UUID.randomUUID().toString().replace("-", "");
        return dateShard + "/" + uuid + extension;
    }

    private static String sanitizeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("fileName is required");
        }
        String trimmed = fileName.trim();
        int lastSlash = Math.max(trimmed.lastIndexOf('/'), trimmed.lastIndexOf('\\'));
        String baseName = lastSlash >= 0 ? trimmed.substring(lastSlash + 1) : trimmed;
        if (baseName.isBlank() || baseName.contains("..")) {
            throw new IllegalArgumentException("Invalid fileName: " + fileName);
        }
        return baseName;
    }

    private static String extractExtension(String fileName) {
        int dotIndex = fileName.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex == fileName.length() - 1) {
            throw new IllegalArgumentException("File must include a valid extension: " + fileName);
        }
        return fileName.substring(dotIndex).toLowerCase(Locale.ROOT);
    }

    private static String normalizeMime(String contentType) {
        return contentType.split(";")[0].trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeStreamBaseUrl(String baseUrl) {
        if (baseUrl == null || baseUrl.isBlank()) {
            return "/media";
        }
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/") && trimmed.length() > 1) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
