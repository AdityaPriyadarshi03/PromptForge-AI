package com.promptforge.rag;

import com.promptforge.exception.ApiException;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;

/** Extracts plain text from uploaded documents. Treats input as untrusted. */
@Component
public class DocumentTextExtractor {

    private static final int MAX_EXTRACTED_CHARS = 2_000_000;

    public String extract(String filename, String contentType, InputStream input) {
        String lower = filename == null ? "" : filename.toLowerCase();
        boolean isPdf = "application/pdf".equalsIgnoreCase(contentType) || lower.endsWith(".pdf");
        boolean isText = contentType != null && (contentType.startsWith("text/")
                || contentType.equals("application/json")) || lower.endsWith(".txt") || lower.endsWith(".md");

        try {
            if (isPdf) {
                return extractPdf(input);
            } else if (isText) {
                return readLimited(input);
            }
            throw ApiException.badRequest("Unsupported file type. Upload PDF or TXT files only.");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("Failed to extract text: " + e.getMessage());
        }
    }

    private String extractPdf(InputStream input) throws IOException {
        try (PDDocument doc = Loader.loadPDF(input.readAllBytes())) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setSortByPosition(true);
            String text = stripper.getText(doc);
            if (text == null || text.isBlank()) {
                throw ApiException.badRequest("PDF contains no extractable text (scanned PDFs are not supported)");
            }
            return truncate(text);
        }
    }

    private String readLimited(InputStream input) throws IOException {
        byte[] bytes = input.readAllBytes();
        String text = new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
        return truncate(text);
    }

    private String truncate(String text) {
        if (text.length() > MAX_EXTRACTED_CHARS) {
            return text.substring(0, MAX_EXTRACTED_CHARS);
        }
        return text;
    }
}
