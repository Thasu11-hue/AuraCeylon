package com.auraceylon.auraceylon.controller;

import com.auraceylon.auraceylon.entity.Batch;
import com.auraceylon.auraceylon.service.BatchService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Public QR-code download endpoint.
 *
 * Lives at /qr/** (not /admin or /farmer) so that BOTH admin and farmer
 * dashboards can link to the same download URL. The QR image itself is
 * already public via /uploads/** — this endpoint just wraps it with a
 * proper "Content-Disposition: attachment" header so the browser saves
 * the file with a nice name instead of opening it inline.
 */
@Controller
@RequestMapping("/qr")
public class QrDownloadController {

    @Autowired private BatchService batchService;

    // ── DOWNLOAD BATCH QR BY BATCH ID ──
    @GetMapping("/batch/{id}")
    public ResponseEntity<Resource> downloadBatchQrById(@PathVariable Long id) {
        return batchService.getById(id)
                .map(this::serveQr)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ── DOWNLOAD BATCH QR BY BATCH CODE (e.g. BATCH-2026-003) ──
    // Useful when we only know the human-readable code (e.g. from a URL).
    @GetMapping("/batch/code/{code}")
    public ResponseEntity<Resource> downloadBatchQrByCode(@PathVariable String code) {
        return batchService.getByBatchCode(code)
                .map(this::serveQr)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ── DOWNLOAD QR BY SUBMISSION ID ──
    // Lets the farmer dashboard link directly from a submission row
    // without first looking up the batch.
    @GetMapping("/submission/{submissionId}")
    public ResponseEntity<Resource> downloadBySubmission(@PathVariable Long submissionId) {
        return batchService.getBatchBySubmissionId(submissionId)
                .map(this::serveQr)
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // ── Shared helper: build the attachment response for a given batch ──
    private ResponseEntity<Resource> serveQr(Batch batch) {
        if (batch.getQrCodePath() == null) {
            return ResponseEntity.notFound().build();
        }

        // batch.qrCodePath is web-relative, e.g. "/uploads/qrcodes/BATCH-2026-001.png"
        // Map it back to the filesystem location where BatchService wrote it.
        String relative = batch.getQrCodePath().replaceFirst("^/", "");
        Path file = Paths.get("src/main/resources/static", relative);
        if (!Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }

        String downloadName = batch.getBatchCode() + "-QR.png";
        Resource resource = new FileSystemResource(file);

        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + downloadName + "\"")
                .body(resource);
    }
}
