package com.careerforge.backend.service;

import com.careerforge.backend.exception.InvalidResumeException;
import com.careerforge.backend.exception.UnreadableResumeException;
import com.careerforge.backend.utils.ResumeTextUtils;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ResumeParserService {

    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024L * 1024L;
    private static final String PDF_CONTENT_TYPE = "application/pdf";
    private static final String PDF_MAGIC_HEADER = "%PDF-";
    private static final int MIN_READABLE_ALNUM_CHARS = 20;

    private static final Logger log = LoggerFactory.getLogger(ResumeParserService.class);

    public record ParsedResume(String fileName, int pageCount, String extractedText) {
    }

    public ParsedResume parsePdf(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidResumeException("Resume file must not be empty");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new InvalidResumeException("Resume file size must not exceed 10 MB");
        }

        String sanitizedFileName = sanitizeFileName(file.getOriginalFilename());
        String contentType = file.getContentType();
        boolean hasPdfExtension = sanitizedFileName.toLowerCase(Locale.ROOT).endsWith(".pdf");
        boolean hasPdfMime = contentType == null || PDF_CONTENT_TYPE.equalsIgnoreCase(contentType);

        if (!hasPdfExtension || !hasPdfMime) {
            throw new InvalidResumeException("Only PDF resume files are supported");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new InvalidResumeException("Unable to read uploaded resume file");
        }

        if (!hasPdfMagicBytes(bytes)) {
            throw new InvalidResumeException("Only PDF resume files are supported");
        }

        try (PDDocument document = Loader.loadPDF(bytes)) {
            int pageCount = document.getNumberOfPages();
            PDFTextStripper stripper = new PDFTextStripper();
            String rawText = stripper.getText(document);
            String normalizedText = ResumeTextUtils.normalizeText(rawText);

            if (countAlphanumericChars(normalizedText) < MIN_READABLE_ALNUM_CHARS) {
                throw new UnreadableResumeException(
                    "Unable to extract readable text from this PDF. Please upload a text-based PDF."
                );
            }

            log.info("Extracted text from PDF resume (pages={})", pageCount);
            return new ParsedResume(sanitizedFileName, pageCount, normalizedText);
        } catch (UnreadableResumeException ex) {
            throw ex;
        } catch (IOException ex) {
            log.warn("Failed to parse uploaded PDF document ({})", ex.getClass().getSimpleName());
            throw new InvalidResumeException("Only valid PDF resume files are supported");
        }
    }

    private boolean hasPdfMagicBytes(byte[] bytes) {
        if (bytes == null || bytes.length < PDF_MAGIC_HEADER.length()) {
            return false;
        }
        String header = new String(bytes, 0, PDF_MAGIC_HEADER.length(), StandardCharsets.US_ASCII);
        return PDF_MAGIC_HEADER.equals(header);
    }

    private int countAlphanumericChars(String text) {
        int count = 0;
        for (int i = 0; i < text.length(); i++) {
            if (Character.isLetterOrDigit(text.charAt(i))) {
                count++;
            }
        }
        return count;
    }

    private String sanitizeFileName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "resume.pdf";
        }
        String baseName = originalName.replace("\\", "/");
        int lastSlash = baseName.lastIndexOf('/');
        if (lastSlash >= 0) {
            baseName = baseName.substring(lastSlash + 1);
        }
        baseName = baseName.replaceAll("[^A-Za-z0-9._-]", "_");
        return baseName.isBlank() ? "resume.pdf" : baseName;
    }
}
