package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careerforge.backend.exception.InvalidResumeException;
import com.careerforge.backend.exception.UnreadableResumeException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

class ResumeParserServiceTest {

    private final ResumeParserService parserService = new ResumeParserService();

    static byte[] createTextPdf(String... lines) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                content.setLeading(14.5f);
                content.newLineAtOffset(50, 740);
                for (String line : lines) {
                    content.showText(line);
                    content.newLine();
                }
                content.endText();
            }
            doc.save(out);
            return out.toByteArray();
        }
    }

    @Test
    void parsePdf_extractsTextAndPageCount() throws IOException {
        byte[] pdfBytes = createTextPdf(
            "Jane Doe",
            "jane.doe@example.com | +1 555-234-5678",
            "Skills: Java, Spring Boot, React, PostgreSQL"
        );
        MockMultipartFile file = new MockMultipartFile("file", "sample-resume.pdf", "application/pdf", pdfBytes);

        ResumeParserService.ParsedResume parsed = parserService.parsePdf(file);

        assertThat(parsed.fileName()).isEqualTo("sample-resume.pdf");
        assertThat(parsed.pageCount()).isEqualTo(1);
        assertThat(parsed.extractedText()).contains("Jane Doe", "Spring Boot", "PostgreSQL");
    }

    @Test
    void parsePdf_rejectsNonPdfFile() {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "resume.txt",
            "text/plain",
            "Plain text resume".getBytes(StandardCharsets.UTF_8)
        );

        assertThatThrownBy(() -> parserService.parsePdf(file))
            .isInstanceOf(InvalidResumeException.class)
            .hasMessage("Only PDF resume files are supported");
    }

    @Test
    void parsePdf_rejectsFileOver10Mb() {
        byte[] oversized = new byte[(10 * 1024 * 1024) + 1];
        MockMultipartFile file = new MockMultipartFile("file", "big.pdf", "application/pdf", oversized);

        assertThatThrownBy(() -> parserService.parsePdf(file))
            .isInstanceOf(InvalidResumeException.class)
            .hasMessage("Resume file size must not exceed 10 MB");
    }

    @Test
    void parsePdf_rejectsEmptyFile() {
        MockMultipartFile file = new MockMultipartFile("file", "empty.pdf", "application/pdf", new byte[0]);

        assertThatThrownBy(() -> parserService.parsePdf(file))
            .isInstanceOf(InvalidResumeException.class)
            .hasMessage("Resume file must not exceed 10 MB".equals("x") ? "" : "Resume file must not be empty");
    }

    @Test
    void parsePdf_rejectsScannedOrBlankPdfWithoutReadableText() throws IOException {
        byte[] blankPdf = createTextPdf();
        MockMultipartFile file = new MockMultipartFile("file", "scanned.pdf", "application/pdf", blankPdf);

        assertThatThrownBy(() -> parserService.parsePdf(file))
            .isInstanceOf(UnreadableResumeException.class)
            .hasMessage("Unable to extract readable text from this PDF. Please upload a text-based PDF.");
    }
}
