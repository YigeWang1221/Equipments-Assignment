package com.example.emb.export;

import com.example.emb.entity.Stuworktable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HtmlSanitizerAndPdfServiceTest {

    private HtmlSanitizerAndPdfService service;

    @BeforeEach
    void setUp() {
        service = new HtmlSanitizerAndPdfService();
    }

    @Test
    void sanitizeHtmlStripsScriptsIframesEventHandlersAndJavascriptLinks() {
        String maliciousHtml = "<h1>Lab Report</h1>"
                + "<script>alert(1)</script>"
                + "<iframe src=\"https://evil.example/frame\"></iframe>"
                + "<img src=\"x\" onerror=\"alert('xss')\" />"
                + "<a href=\"javascript:alert(1)\">Malicious Link</a>"
                + "<p class=\"summary\">Safe content</p>";

        String sanitized = service.sanitizeHtml(maliciousHtml);

        assertFalse(sanitized.contains("<script"), "Script tag must be stripped");
        assertFalse(sanitized.contains("alert(1)"), "Script content must be stripped");
        assertFalse(sanitized.contains("<iframe"), "Iframe tag must be stripped");
        assertFalse(sanitized.contains("onerror"), "Inline event handlers must be stripped");
        assertFalse(sanitized.toLowerCase().contains("javascript:"), "javascript: URI must be stripped");
        assertTrue(sanitized.contains("<h1>Lab Report</h1>"), "Safe heading should be preserved");
        assertTrue(sanitized.contains("Safe content"), "Safe paragraph should be preserved");
    }

    @Test
    void renderToPdfProducesValidPdfHeaderBytes() throws Exception {
        String markdown = "# Experiment 1\n\n<script>alert(1)</script>\n\n| Metric | Value |\n| --- | --- |\n| Voltage | 3.3V |";

        byte[] pdfBytes = service.renderToPdf(markdown);

        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 4);
        String header = new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII);
        assertEquals("%PDF", header, "Rendered PDF bytes must start with %PDF");
    }

    @Test
    void generateQrCodePngProducesValidPngMagicBytes() throws Exception {
        byte[] pngBytes = service.generateQrCodePng("https://lab.local/submissions/42?group=7");

        assertNotNull(pngBytes);
        assertTrue(pngBytes.length > 8);
        assertEquals((byte) 0x89, pngBytes[0]);
        assertEquals((byte) 0x50, pngBytes[1]); // P
        assertEquals((byte) 0x4E, pngBytes[2]); // N
        assertEquals((byte) 0x47, pngBytes[3]); // G
        assertEquals((byte) 0x0D, pngBytes[4]);
        assertEquals((byte) 0x0A, pngBytes[5]);
        assertEquals((byte) 0x1A, pngBytes[6]);
        assertEquals((byte) 0x0A, pngBytes[7]);
    }

    @Test
    void packageSubmissionsToZipContainsPdfQrPngAndManifest() throws Exception {
        Stuworktable sub = new Stuworktable();
        sub.setId(101);
        sub.setWorkid(5);
        sub.setGroupId(12);
        sub.setMark(95.5);
        sub.setWorkDoc("## Group 12 Report\n<script>alert('bad')</script>\nCompleted lab.");

        byte[] zipBytes = service.packageSubmissionsToZip(5, List.of(sub));

        assertNotNull(zipBytes);
        assertTrue(zipBytes.length > 0);

        Map<String, byte[]> entries = new HashMap<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                entries.put(entry.getName(), zis.readAllBytes());
                zis.closeEntry();
            }
        }

        assertTrue(entries.containsKey("group_12.pdf"), "ZIP must contain group_12.pdf");
        assertTrue(entries.containsKey("group_12_qr.png"), "ZIP must contain group_12_qr.png");
        assertTrue(entries.containsKey("manifest.txt"), "ZIP must contain manifest.txt");

        byte[] pdfBytes = entries.get("group_12.pdf");
        assertEquals("%PDF", new String(pdfBytes, 0, 4, StandardCharsets.US_ASCII));

        byte[] qrBytes = entries.get("group_12_qr.png");
        assertEquals((byte) 0x89, qrBytes[0]);
        assertEquals((byte) 0x50, qrBytes[1]);
        assertEquals((byte) 0x4E, qrBytes[2]);
        assertEquals((byte) 0x47, qrBytes[3]);

        String manifest = new String(entries.get("manifest.txt"), StandardCharsets.UTF_8);
        assertTrue(manifest.contains("Work ID: 5"));
        assertTrue(manifest.contains("https://lab.local/submissions/101?group=12"));
    }
}
