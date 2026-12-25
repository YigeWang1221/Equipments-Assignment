package com.example.emb.media;

import com.example.emb.until.JsonResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * REST endpoints for the direct-to-object MinIO media pipeline.
 */
@RestController
@RequestMapping("/api/v1/media")
public class MediaController {

    private final MediaUploadService mediaUploadService;

    public MediaController(MediaUploadService mediaUploadService) {
        this.mediaUploadService = mediaUploadService;
    }

    @PostMapping("/presign-upload")
    public ResponseEntity<JsonResult<PresignUploadResponse>> presignUpload(
            @RequestBody PresignUploadRequest request,
            Principal principal
    ) {
        String uploadedBy = principal != null ? principal.getName() : "anonymous";
        PresignUploadResponse response = mediaUploadService.requestPresignedUpload(request, uploadedBy);
        return ResponseEntity.ok(new JsonResult<>(200, response));
    }

    @PostMapping("/complete")
    public ResponseEntity<JsonResult<MediaAsset>> completeUpload(@RequestBody MediaCompleteRequest request) {
        MediaAsset asset = mediaUploadService.completeUpload(request);
        return ResponseEntity.ok(new JsonResult<>(200, asset));
    }

    @GetMapping("/presign-download")
    public ResponseEntity<JsonResult<Map<String, Object>>> presignDownload(
            @RequestParam("bucket") String bucket,
            @RequestParam("objectKey") String objectKey
    ) {
        String presignedGetUrl = mediaUploadService.getPresignedDownloadUrl(bucket, objectKey);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("bucket", bucket);
        payload.put("objectKey", objectKey);
        payload.put("presignedGetUrl", presignedGetUrl);
        payload.put("streamUrl", mediaUploadService.buildStreamUrl(bucket, objectKey));
        payload.put("expiresInSeconds", mediaUploadService.getPresignExpirySeconds());
        return ResponseEntity.ok(new JsonResult<>(200, payload));
    }

    @GetMapping("/assets")
    public ResponseEntity<JsonResult<List<MediaAsset>>> listVerifiedAssets() {
        List<MediaAsset> assets = mediaUploadService.listVerifiedAssets();
        return ResponseEntity.ok(new JsonResult<>(200, assets));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<JsonResult<Void>> handleBadRequest(IllegalArgumentException ex) {
        JsonResult<Void> error = new JsonResult<>(400);
        error.setMessage(ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(error);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<JsonResult<Void>> handleStorageError(IllegalStateException ex) {
        JsonResult<Void> error = new JsonResult<>(502);
        error.setMessage(ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(error);
    }
}
