package com.example.emb.export;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;

/**
 * REST API for submitting and polling asynchronous grade Excel and submission PDF+QR ZIP exports.
 */
@RestController
@RequestMapping("/api/v1/exports")
public class ExportController {

    private final AsyncExportService asyncExportService;

    public ExportController(AsyncExportService asyncExportService) {
        this.asyncExportService = asyncExportService;
    }

    @PostMapping("/grades/{classId}")
    public ResponseEntity<ExportJob> submitGradeExcel(@PathVariable int classId, Principal principal) {
        String requestedBy = principal != null ? principal.getName() : "system";
        ExportJob job = asyncExportService.submitGradeExcelExport(classId, requestedBy);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
    }

    @PostMapping("/submissions/{workId}/zip")
    public ResponseEntity<ExportJob> submitSubmissionPdfQrZip(@PathVariable int workId, Principal principal) {
        String requestedBy = principal != null ? principal.getName() : "system";
        ExportJob job = asyncExportService.submitSubmissionPdfQrZipExport(workId, requestedBy);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
    }

    @GetMapping("/{jobId}")
    public ResponseEntity<ExportJob> getJob(@PathVariable String jobId) {
        ExportJob job = asyncExportService.getJob(jobId);
        if (job == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(job);
    }

    @GetMapping
    public ResponseEntity<List<ExportJob>> listJobs() {
        return ResponseEntity.ok(asyncExportService.listJobs());
    }
}
