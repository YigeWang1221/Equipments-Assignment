package com.example.emb.export;

import com.example.emb.entity.Stuworktable;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.itextpdf.html2pdf.HtmlConverter;
import org.commonmark.Extension;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.jsoup.Jsoup;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Converts Markdown/HTML lab submissions to sanitized HTML, renders PDFs via iText,
 * generates ZXing verification QR codes, and packages them into ZIP archives.
 */
@Service
public class HtmlSanitizerAndPdfService {

    private static final int DEFAULT_QR_SIZE = 256;

    private final Parser markdownParser;
    private final HtmlRenderer htmlRenderer;
    private final Safelist htmlSafelist;

    public HtmlSanitizerAndPdfService() {
        List<Extension> extensions = Collections.singletonList(TablesExtension.create());
        this.markdownParser = Parser.builder().extensions(extensions).build();
        this.htmlRenderer = HtmlRenderer.builder().extensions(extensions).build();
        this.htmlSafelist = Safelist.relaxed().addAttributes(":all", "style", "class");
    }

    /**
     * Converts Markdown text to HTML using CommonMark (with GFM tables support).
     */
    public String markdownToHtml(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        Node document = markdownParser.parse(markdown);
        return htmlRenderer.render(document);
    }

    /**
     * Sanitizes HTML with Jsoup to strip script, iframe, inline event handlers, and javascript: URIs.
     */
    public String sanitizeHtml(String rawHtml) {
        if (rawHtml == null) {
            return "";
        }
        return Jsoup.clean(rawHtml, htmlSafelist);
    }

    /**
     * Converts Markdown or HTML input to sanitized HTML and renders it to PDF bytes.
     */
    public byte[] renderToPdf(String rawContent) throws IOException {
        String html = (rawContent == null || rawContent.isBlank())
                ? "<p>No submission document content.</p>"
                : markdownToHtml(rawContent);
        String sanitized = sanitizeHtml(html);
        String wrappedHtml = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"/>"
                + "<style>body{font-family:sans-serif;font-size:12px;line-height:1.5;color:#111827;}"
                + "table{border-collapse:collapse;width:100%;}th,td{border:1px solid #d1d5db;padding:6px;}"
                + "pre,code{background:#f3f4f6;padding:2px 4px;}</style></head><body>"
                + sanitized
                + "</body></html>";

        try (ByteArrayOutputStream pdfOut = new ByteArrayOutputStream()) {
            HtmlConverter.convertToPdf(wrappedHtml, pdfOut);
            return pdfOut.toByteArray();
        }
    }

    /**
     * Generates a PNG QR code for the given payload string.
     */
    public byte[] generateQrCodePng(String content) throws IOException {
        return generateQrCodePng(content, DEFAULT_QR_SIZE, DEFAULT_QR_SIZE);
    }

    public byte[] generateQrCodePng(String content, int width, int height) throws IOException {
        String payload = (content == null || content.isBlank()) ? "https://lab.local/submissions/0" : content;
        QRCodeWriter writer = new QRCodeWriter();
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, StandardCharsets.UTF_8.name());
        hints.put(EncodeHintType.MARGIN, 1);
        try {
            BitMatrix matrix = writer.encode(payload, BarcodeFormat.QR_CODE, width, height, hints);
            try (ByteArrayOutputStream pngOut = new ByteArrayOutputStream()) {
                MatrixToImageWriter.writeToStream(matrix, "PNG", pngOut);
                return pngOut.toByteArray();
            }
        } catch (WriterException e) {
            throw new IOException("Failed to generate QR code PNG", e);
        }
    }

    public String buildVerificationUrl(Integer stuWorkId, Integer groupId) {
        int safeWorkId = stuWorkId != null ? stuWorkId : 0;
        int safeGroupId = groupId != null ? groupId : 0;
        return "https://lab.local/submissions/" + safeWorkId + "?group=" + safeGroupId;
    }

    /**
     * Packages all student group submissions for a work assignment into a ZIP containing
     * sanitized PDFs, verification QR PNGs, and a manifest.txt.
     */
    public byte[] packageSubmissionsToZip(int workId, List<Stuworktable> submissions) throws IOException {
        List<Stuworktable> safeList = submissions != null ? submissions : Collections.emptyList();
        StringBuilder manifest = new StringBuilder();
        manifest.append("Work ID: ").append(workId).append('\n');
        manifest.append("Generated At: ").append(Instant.now()).append('\n');
        manifest.append("Total Submissions: ").append(safeList.size()).append("\n\n");

        Set<String> usedBaseNames = new HashSet<>();

        try (ByteArrayOutputStream zipBaos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(zipBaos, StandardCharsets.UTF_8)) {

            for (int i = 0; i < safeList.size(); i++) {
                Stuworktable sub = safeList.get(i);
                String groupPart = sub.getGroupId() != null
                        ? String.valueOf(sub.getGroupId())
                        : (sub.getId() != null ? String.valueOf(sub.getId()) : String.valueOf(i + 1));

                String baseName = "group_" + groupPart;
                if (!usedBaseNames.add(baseName)) {
                    String suffix = sub.getId() != null ? String.valueOf(sub.getId()) : String.valueOf(i + 1);
                    baseName = baseName + "_" + suffix;
                    usedBaseNames.add(baseName);
                }

                String pdfEntryName = baseName + ".pdf";
                String qrEntryName = baseName + "_qr.png";
                String verificationUrl = buildVerificationUrl(sub.getId(), sub.getGroupId());

                byte[] pdfBytes = renderToPdf(sub.getWorkDoc());
                writeZipEntry(zos, pdfEntryName, pdfBytes);

                byte[] qrBytes = generateQrCodePng(verificationUrl);
                writeZipEntry(zos, qrEntryName, qrBytes);

                manifest.append("- ")
                        .append(pdfEntryName)
                        .append(" | ")
                        .append(qrEntryName)
                        .append(" | stuWorkId=").append(sub.getId())
                        .append(" | groupId=").append(sub.getGroupId())
                        .append(" | mark=").append(sub.getMark() != null ? sub.getMark() : "N/A")
                        .append(" | verify=").append(verificationUrl)
                        .append('\n');
            }

            writeZipEntry(zos, "manifest.txt", manifest.toString().getBytes(StandardCharsets.UTF_8));
            zos.finish();
            return zipBaos.toByteArray();
        }
    }

    private void writeZipEntry(ZipOutputStream zos, String name, byte[] data) throws IOException {
        ZipEntry entry = new ZipEntry(name);
        zos.putNextEntry(entry);
        zos.write(data);
        zos.closeEntry();
    }
}
