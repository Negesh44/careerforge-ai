package com.careerforge.backend.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.careerforge.backend.entity.Resume;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.GlobalExceptionHandler;
import com.careerforge.backend.repository.ResumeRepository;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtAuthenticationFilter;
import com.careerforge.backend.security.JwtService;
import com.careerforge.backend.security.SecurityConfig;
import com.careerforge.backend.service.ResumeAnalyzerService;
import com.careerforge.backend.service.ResumeParserService;
import com.careerforge.backend.service.ResumeService;
import com.careerforge.backend.service.SkillDictionary;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ResumeController.class)
@Import({
    SecurityConfig.class,
    JwtService.class,
    JwtAuthenticationFilter.class,
    GlobalExceptionHandler.class,
    ResumeService.class,
    ResumeParserService.class,
    ResumeAnalyzerService.class,
    SkillDictionary.class,
})
@TestPropertySource(properties = {
    "jwt.secret=test-jwt-secret-key-with-at-least-thirty-two-bytes",
    "jwt.expiration=86400000"
})
class ResumeControllerWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private ResumeRepository resumeRepository;

    @MockitoBean
    private UserRepository userRepository;

    private User createMockUser(UUID id, String email) {
        User user = User.builder()
            .id(id)
            .name("Test Student")
            .email(email)
            .passwordHash("hashed")
            .build();
        when(userRepository.findById(id)).thenReturn(Optional.of(user));
        return user;
    }

    private byte[] buildSampleResumePdf(String... lines) throws IOException {
        try (PDDocument doc = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream content = new PDPageContentStream(doc, page)) {
                content.beginText();
                content.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 11);
                content.setLeading(14.0f);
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
    void uploadResume_withoutJwt_returns401() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "file", "resume.pdf", "application/pdf", buildSampleResumePdf("Sample Resume Text")
        );

        mockMvc.perform(multipart("/api/resumes/upload").file(file))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Unauthorized"));

        verify(resumeRepository, never()).save(any());
    }

    @Test
    void uploadResume_validPdf_analyzesPersistsAndHidesRawText() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = createMockUser(userId, "student@example.com");
        String token = jwtService.generateToken(user);

        UUID savedId = UUID.randomUUID();
        when(resumeRepository.save(any(Resume.class))).thenAnswer(invocation -> {
            Resume r = invocation.getArgument(0);
            r.setId(savedId);
            r.setCreatedAt(OffsetDateTime.now());
            return r;
        });

        byte[] pdfBytes = buildSampleResumePdf(
            "Test Student",
            "student@example.com | +1 555-010-2030",
            "https://linkedin.com/in/teststudent | https://github.com/teststudent",
            "Summary",
            "Backend engineer building scalable APIs.",
            "Education",
            "B.Tech Computer Science CGPA 8.5",
            "Skills",
            "Java, Spring Boot, React, PostgreSQL, Docker",
            "Projects",
            "Developed microservices that reduced latency by 30% for 2000+ users."
        );
        MockMultipartFile file = new MockMultipartFile("file", "student-resume.pdf", "application/pdf", pdfBytes);

        mockMvc.perform(multipart("/api/resumes/upload")
                .file(file)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.resumeId").value(savedId.toString()))
            .andExpect(jsonPath("$.fileName").value("student-resume.pdf"))
            .andExpect(jsonPath("$.pageCount").value(1))
            .andExpect(jsonPath("$.scoreLabel").value("CareerForge ATS Compatibility Score"))
            .andExpect(jsonPath("$.sections.education").value(true))
            .andExpect(jsonPath("$.sections.skills").value(true))
            .andExpect(jsonPath("$.contact.emailPresent").value(true))
            .andExpect(jsonPath("$.skills").isArray())
            .andExpect(jsonPath("$.extractedText").doesNotExist());
    }

    @Test
    void uploadResume_nonPdf_returns400() throws Exception {
        User user = createMockUser(UUID.randomUUID(), "student@example.com");
        String token = jwtService.generateToken(user);

        MockMultipartFile file = new MockMultipartFile(
            "file", "resume.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            "not a pdf".getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/resumes/upload")
                .file(file)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Only PDF resume files are supported"));
    }

    @Test
    void uploadResume_blankPdf_returns400() throws Exception {
        User user = createMockUser(UUID.randomUUID(), "student@example.com");
        String token = jwtService.generateToken(user);

        MockMultipartFile file = new MockMultipartFile(
            "file", "scanned.pdf", "application/pdf", buildSampleResumePdf()
        );

        mockMvc.perform(multipart("/api/resumes/upload")
                .file(file)
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(
                "Unable to extract readable text from this PDF. Please upload a text-based PDF."
            ));
    }

    @Test
    void listResumes_returnsMultipleResumesForAuthenticatedUser() throws Exception {
        UUID userId = UUID.randomUUID();
        User user = createMockUser(userId, "student@example.com");
        String token = jwtService.generateToken(user);

        Resume r1 = Resume.builder().id(UUID.randomUUID()).user(user).fileName("resume-v2.pdf")
            .resumeScore(BigDecimal.valueOf(88)).createdAt(OffsetDateTime.now()).build();
        Resume r2 = Resume.builder().id(UUID.randomUUID()).user(user).fileName("resume-v1.pdf")
            .resumeScore(BigDecimal.valueOf(74)).createdAt(OffsetDateTime.now().minusDays(1)).build();
        when(resumeRepository.findByUserIdOrderByCreatedAtDesc(userId)).thenReturn(List.of(r1, r2));

        mockMvc.perform(get("/api/resumes")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].fileName").value("resume-v2.pdf"))
            .andExpect(jsonPath("$[1].fileName").value("resume-v1.pdf"));
    }

    @Test
    void getAndDeleteResume_enforcesOwnershipAndReturns404ForOtherUsers() throws Exception {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        User owner = createMockUser(ownerId, "owner@example.com");
        User otherUser = createMockUser(otherUserId, "other@example.com");

        UUID resumeId = UUID.randomUUID();
        Resume resume = Resume.builder().id(resumeId).user(owner).fileName("owner.pdf")
            .resumeScore(BigDecimal.valueOf(80)).build();

        when(resumeRepository.findByIdAndUserId(resumeId, ownerId)).thenReturn(Optional.of(resume));
        when(resumeRepository.findByIdAndUserId(resumeId, otherUserId)).thenReturn(Optional.empty());

        // Owner can retrieve
        mockMvc.perform(get("/api/resumes/" + resumeId)
                .header("Authorization", "Bearer " + jwtService.generateToken(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.fileName").value("owner.pdf"));

        // Another user receives 404 on GET and DELETE
        mockMvc.perform(get("/api/resumes/" + resumeId)
                .header("Authorization", "Bearer " + jwtService.generateToken(otherUser)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Resume not found"));

        mockMvc.perform(delete("/api/resumes/" + resumeId)
                .header("Authorization", "Bearer " + jwtService.generateToken(otherUser)))
            .andExpect(status().isNotFound());
        verify(resumeRepository, never()).delete(any());

        // Owner can delete
        mockMvc.perform(delete("/api/resumes/" + resumeId)
                .header("Authorization", "Bearer " + jwtService.generateToken(owner)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.message").value("Resume deleted successfully"));
        verify(resumeRepository).delete(resume);
    }
}
