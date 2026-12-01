package com.careerforge.backend.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.careerforge.backend.dto.resume.ResumeAnalysisResponse;
import org.junit.jupiter.api.Test;

class ResumeAnalyzerServiceTest {

    private final SkillDictionary skillDictionary = new SkillDictionary();
    private final ResumeAnalyzerService analyzerService = new ResumeAnalyzerService(skillDictionary);

    @Test
    void analyze_detectsSectionsSkillsAliasesContactAndComputesScore() {
        String text = """
            Alex Mercer
            alex.mercer@example.com | +1 555-321-7890
            https://linkedin.com/in/alexmercer | https://github.com/alexmercer | https://alexmercer.dev

            Summary
            Software engineer focused on backend APIs and scalable web applications.

            Education
            B.Tech in Computer Science, Example Institute of Technology, CGPA 8.7

            Technical Skills
            Languages: Python, JS, TypeScript
            Frontend: React, TailwindCSS
            Backend: Spring Boot, NodeJS, FastAPI
            Database: Postgres, Redis
            Cloud/DevOps: Docker, AWS, GitHub, CI/CD
            AI/ML: Machine Learning, Scikit-learn, XGBoost
            Soft Skills: Communication, Teamwork

            Experience
            Software Engineer Intern
            - Developed REST APIs in Spring Boot serving 5000+ users and reduced latency by 35%.
            - Deployed containerized FastAPI services with Docker on AWS achieving 99.9% uptime.
            - Implemented PostgreSQL indexing that improved query performance by 40%.
            - Designed automated CI/CD pipelines and integrated automated testing.

            Projects
            CareerForge Resume Engine
            - Built an NLP skill extraction pipeline and optimized throughput to 120 ms per request.
            - Created analytics dashboards using React and Tailwind.

            Certifications
            AWS Certified Cloud Practitioner
            """;

        ResumeAnalysisResponse response = analyzerService.analyze(
            new ResumeParserService.ParsedResume("alex-resume.pdf", 1, text)
        );

        assertThat(response.getScoreLabel()).isEqualTo("CareerForge ATS Compatibility Score");
        assertThat(response.getAtsScore()).isBetween(75, 100);

        assertThat(response.getContact().isEmailPresent()).isTrue();
        assertThat(response.getContact().isPhonePresent()).isTrue();
        assertThat(response.getContact().isLinkedinPresent()).isTrue();
        assertThat(response.getContact().isGithubPresent()).isTrue();
        assertThat(response.getContact().isPortfolioPresent()).isTrue();

        assertThat(response.getSections().isSummary()).isTrue();
        assertThat(response.getSections().isEducation()).isTrue();
        assertThat(response.getSections().isSkills()).isTrue();
        assertThat(response.getSections().isExperience()).isTrue();
        assertThat(response.getSections().isProjects()).isTrue();
        assertThat(response.getSections().isCertifications()).isTrue();

        // Alias normalization + false positive checks
        assertThat(response.getSkills()).contains(
            "Python", "JavaScript", "TypeScript", "React", "Tailwind",
            "Spring Boot", "Node.js", "FastAPI", "PostgreSQL", "Redis",
            "Docker", "AWS", "GitHub", "CI/CD", "Machine Learning", "Scikit-learn", "XGBoost"
        );
        assertThat(response.getSkills()).doesNotContain("Java", "C", "Git");

        assertThat(response.getMetrics().getQuantifiedBulletCount()).isGreaterThanOrEqualTo(3);
        assertThat(response.getMetrics().getStrongActionVerbCount()).isGreaterThanOrEqualTo(6);
    }

    @Test
    void analyze_scoresWeakResumeLowerAndProducesSpecificRecommendations() {
        String weakText = """
            Student Name
            Some coursework and general notes about coding.
            Worked on a college mini project.
            """;

        ResumeAnalysisResponse weakResponse = analyzerService.analyze(
            new ResumeParserService.ParsedResume("weak.pdf", 1, weakText)
        );

        assertThat(weakResponse.getAtsScore()).isLessThan(40);
        assertThat(weakResponse.getContact().isEmailPresent()).isFalse();
        assertThat(weakResponse.getSections().isSkills()).isFalse();
        assertThat(weakResponse.getIssues()).isNotEmpty();
        assertThat(weakResponse.getRecommendations()).anyMatch(rec -> rec.contains("measurable"));
    }
}
