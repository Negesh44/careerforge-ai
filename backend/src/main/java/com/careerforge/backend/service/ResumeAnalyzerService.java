package com.careerforge.backend.service;

import com.careerforge.backend.dto.resume.ResumeAnalysisResponse;
import com.careerforge.backend.dto.resume.ResumeContactAnalysis;
import com.careerforge.backend.dto.resume.ResumeMetrics;
import com.careerforge.backend.dto.resume.ResumeScoreBreakdown;
import com.careerforge.backend.dto.resume.ResumeSectionAnalysis;
import com.careerforge.backend.dto.resume.ResumeSkillAnalysis;
import com.careerforge.backend.utils.ResumeTextUtils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class ResumeAnalyzerService {

    public static final String SCORE_LABEL = "CareerForge ATS Compatibility Score";

    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PHONE_PATTERN =
        Pattern.compile("(?<!\\d)(?:\\+?\\d{1,3}[\\s.-]?)?(?:\\(?\\d{3,5}\\)?[\\s.-]?)\\d{3,5}[\\s.-]?\\d{4}(?!\\d)");
    private static final Pattern LINKEDIN_PATTERN =
        Pattern.compile("(?i)(https?://)?(www\\.)?linkedin\\.com/(in|pub|profile)/[A-Za-z0-9_.-]+");
    private static final Pattern GITHUB_PATTERN =
        Pattern.compile("(?i)(https?://)?(www\\.)?github\\.com/[A-Za-z0-9_.-]+");
    private static final Pattern URL_PATTERN =
        Pattern.compile("(?i)\\b(https?://[A-Za-z0-9.-]+\\.[A-Za-z]{2,}[^\\s]*|www\\.[A-Za-z0-9.-]+\\.[A-Za-z]{2,}[^\\s]*)");
    private static final Pattern EDUCATION_SIGNAL_PATTERN =
        Pattern.compile("(?i)\\b(b\\.tech|b\\.e|bachelor|master|m\\.tech|b\\.sc|m\\.sc|cgpa|gpa|university|college|institute)\\b");

    private static final Pattern SUMMARY_HEADING = headingPattern("summary|objective|profile|professional summary|career objective|about me");
    private static final Pattern EDUCATION_HEADING = headingPattern("education|academic background|academics|qualifications");
    private static final Pattern SKILLS_HEADING = headingPattern("skills|technical skills|core competencies|tech stack|technologies");
    private static final Pattern EXPERIENCE_HEADING = headingPattern("experience|work experience|professional experience|employment|career history");
    private static final Pattern INTERNSHIP_HEADING = headingPattern("internship|internships|industrial training");
    private static final Pattern PROJECTS_HEADING = headingPattern("projects|academic projects|personal projects|key projects");
    private static final Pattern CERTIFICATIONS_HEADING = headingPattern("certifications|certificates|licenses & certifications|courses");
    private static final Pattern ACHIEVEMENTS_HEADING = headingPattern("achievements|honors|awards|accomplishments");
    private static final Pattern LANGUAGES_HEADING = headingPattern("languages|spoken languages");
    private static final Pattern LINKS_HEADING = headingPattern("links|profiles|social links|online profiles");
    private static final Pattern CONTACT_HEADING = headingPattern("contact|contact information|personal details");

    private final SkillDictionary skillDictionary;

    public ResumeAnalyzerService(SkillDictionary skillDictionary) {
        this.skillDictionary = skillDictionary;
    }

    public ResumeAnalysisResponse analyze(ResumeParserService.ParsedResume parsedResume) {
        String text = parsedResume.extractedText();
        List<String> lines = ResumeTextUtils.extractLines(text);
        List<String> tokens = ResumeTextUtils.tokenizeWords(text);
        int wordCount = tokens.size();

        ResumeContactAnalysis contact = detectContact(text);
        ResumeSectionAnalysis sections = detectSections(lines, contact);
        ResumeSkillAnalysis skillAnalysis = analyzeSkills(text, tokens, wordCount);
        int strongActionVerbCount = ResumeTextUtils.countStrongActionVerbs(text);
        int quantifiedBulletCount = ResumeTextUtils.countQuantifiedLines(lines);
        boolean suspiciousFormatting = ResumeTextUtils.hasSuspiciousFormatting(text);

        ResumeMetrics metrics = ResumeMetrics.builder()
            .wordCount(wordCount)
            .technicalSkillCount(skillAnalysis.getTechnicalSkillCount())
            .softSkillCount(skillAnalysis.getSoftSkillCount())
            .quantifiedBulletCount(quantifiedBulletCount)
            .strongActionVerbCount(strongActionVerbCount)
            .keywordDensity(skillAnalysis.getKeywordDensity())
            .build();

        ResumeScoreBreakdown breakdown = computeScoreBreakdown(
            text,
            parsedResume.pageCount(),
            contact,
            sections,
            skillAnalysis,
            metrics,
            suspiciousFormatting
        );

        int atsScore = Math.min(
            100,
            Math.max(
                0,
                breakdown.getContactAndHeader()
                    + breakdown.getStructureAndSections()
                    + breakdown.getSkillsRelevance()
                    + breakdown.getExperienceAndProjects()
                    + breakdown.getEducation()
                    + breakdown.getKeywords()
                    + breakdown.getFormattingAndReadability()
                    + breakdown.getLinksCompleteness()
            )
        );

        List<String> issues = new ArrayList<>();
        List<String> recommendations = new ArrayList<>();
        collectIssuesAndRecommendations(
            contact,
            sections,
            skillAnalysis,
            metrics,
            parsedResume.pageCount(),
            suspiciousFormatting,
            issues,
            recommendations
        );

        return ResumeAnalysisResponse.builder()
            .fileName(parsedResume.fileName())
            .pageCount(parsedResume.pageCount())
            .atsScore(atsScore)
            .scoreLabel(SCORE_LABEL)
            .sections(sections)
            .contact(contact)
            .skills(skillAnalysis.getSkills())
            .skillAnalysis(skillAnalysis)
            .scoreBreakdown(breakdown)
            .metrics(metrics)
            .issues(issues)
            .recommendations(recommendations)
            .build();
    }

    private ResumeContactAnalysis detectContact(String text) {
        boolean emailPresent = EMAIL_PATTERN.matcher(text).find();
        boolean phonePresent = PHONE_PATTERN.matcher(text).find();
        boolean linkedinPresent = LINKEDIN_PATTERN.matcher(text).find();
        boolean githubPresent = GITHUB_PATTERN.matcher(text).find();
        boolean portfolioPresent = detectPortfolioUrl(text);

        return ResumeContactAnalysis.builder()
            .emailPresent(emailPresent)
            .phonePresent(phonePresent)
            .linkedinPresent(linkedinPresent)
            .githubPresent(githubPresent)
            .portfolioPresent(portfolioPresent)
            .build();
    }

    private boolean detectPortfolioUrl(String text) {
        Matcher matcher = URL_PATTERN.matcher(text);
        while (matcher.find()) {
            String url = matcher.group().toLowerCase(Locale.ROOT);
            if (!url.contains("linkedin.com")
                && !url.contains("github.com")
                && !url.contains("gmail.com")
                && !url.contains("yahoo.com")
                && !url.contains("outlook.com")) {
                return true;
            }
        }
        return false;
    }

    private ResumeSectionAnalysis detectSections(List<String> lines, ResumeContactAnalysis contact) {
        boolean contactHeading = false;
        boolean summary = false;
        boolean education = false;
        boolean skills = false;
        boolean experience = false;
        boolean internship = false;
        boolean projects = false;
        boolean certifications = false;
        boolean achievements = false;
        boolean languages = false;
        boolean links = false;

        for (String line : lines) {
            if (line.length() > 55) {
                continue;
            }
            if (CONTACT_HEADING.matcher(line).matches()) contactHeading = true;
            if (SUMMARY_HEADING.matcher(line).matches()) summary = true;
            if (EDUCATION_HEADING.matcher(line).matches()) education = true;
            if (SKILLS_HEADING.matcher(line).matches()) skills = true;
            if (EXPERIENCE_HEADING.matcher(line).matches()) experience = true;
            if (INTERNSHIP_HEADING.matcher(line).matches()) internship = true;
            if (PROJECTS_HEADING.matcher(line).matches()) projects = true;
            if (CERTIFICATIONS_HEADING.matcher(line).matches()) certifications = true;
            if (ACHIEVEMENTS_HEADING.matcher(line).matches()) achievements = true;
            if (LANGUAGES_HEADING.matcher(line).matches()) languages = true;
            if (LINKS_HEADING.matcher(line).matches()) links = true;
        }

        boolean contactSectionPresent = contactHeading || contact.isEmailPresent() || contact.isPhonePresent();
        boolean linksPresent = links || contact.isLinkedinPresent() || contact.isGithubPresent() || contact.isPortfolioPresent();

        return ResumeSectionAnalysis.builder()
            .contact(contactSectionPresent)
            .summary(summary)
            .education(education)
            .skills(skills)
            .experience(experience)
            .internship(internship)
            .projects(projects)
            .certifications(certifications)
            .achievements(achievements)
            .languages(languages)
            .links(linksPresent)
            .build();
    }

    private ResumeSkillAnalysis analyzeSkills(String text, List<String> tokens, int wordCount) {
        Set<String> technicalSkills = new LinkedHashSet<>();
        Set<String> softSkills = new LinkedHashSet<>();
        Map<String, List<String>> skillsByCategory = new LinkedHashMap<>();
        int totalSkillMentions = 0;

        for (SkillDictionary.SkillEntry entry : skillDictionary.getEntries()) {
            int aliasHits = 0;
            for (String alias : entry.aliases()) {
                aliasHits += ResumeTextUtils.countTermOccurrences(text, alias);
            }
            if (aliasHits > 0) {
                totalSkillMentions += aliasHits;
                if (SkillDictionary.SOFT_SKILLS_CATEGORY.equals(entry.category())) {
                    softSkills.add(entry.canonicalName());
                } else {
                    technicalSkills.add(entry.canonicalName());
                    skillsByCategory
                        .computeIfAbsent(entry.category(), ignored -> new ArrayList<>())
                        .add(entry.canonicalName());
                }
            }
        }

        double keywordDensity = wordCount == 0
            ? 0.0
            : Math.round(((double) totalSkillMentions / wordCount) * 10000.0) / 100.0;

        List<String> repeatedKeywords = ResumeTextUtils.findRepeatedKeywords(tokens, 8);
        boolean excessiveRepetition = !repeatedKeywords.isEmpty();

        return ResumeSkillAnalysis.builder()
            .skills(new ArrayList<>(technicalSkills))
            .skillsByCategory(skillsByCategory)
            .softSkills(new ArrayList<>(softSkills))
            .technicalSkillCount(technicalSkills.size())
            .softSkillCount(softSkills.size())
            .keywordDensity(keywordDensity)
            .repeatedKeywords(repeatedKeywords)
            .excessiveRepetition(excessiveRepetition)
            .build();
    }

    private ResumeScoreBreakdown computeScoreBreakdown(
        String text,
        int pageCount,
        ResumeContactAnalysis contact,
        ResumeSectionAnalysis sections,
        ResumeSkillAnalysis skillAnalysis,
        ResumeMetrics metrics,
        boolean suspiciousFormatting
    ) {
        int contactAndHeader = (contact.isEmailPresent() ? 4 : 0)
            + (contact.isPhonePresent() ? 4 : 0)
            + ((sections.isSummary() || sections.isContact()) ? 2 : 0);

        int structureAndSections = (sections.isEducation() ? 4 : 0)
            + (sections.isSkills() ? 4 : 0)
            + ((sections.isExperience() || sections.isInternship()) ? 4 : 0)
            + (sections.isProjects() ? 4 : 0)
            + (sections.isSummary() ? 2 : 0)
            + ((sections.isCertifications() || sections.isAchievements()) ? 2 : 0);

        int techCount = skillAnalysis.getTechnicalSkillCount();
        int categoryBreadth = skillAnalysis.getSkillsByCategory().size();
        int skillsRelevance = Math.min(14, techCount * 2) + Math.min(6, categoryBreadth);

        int expProjectsBase = ((sections.isExperience() || sections.isInternship()) ? 3 : 0)
            + (sections.isProjects() ? 2 : 0);
        int verbPoints = metrics.getStrongActionVerbCount() >= 8 ? 5
            : metrics.getStrongActionVerbCount() >= 4 ? 3
            : metrics.getStrongActionVerbCount() >= 1 ? 1 : 0;
        int quantPoints = metrics.getQuantifiedBulletCount() >= 5 ? 5
            : metrics.getQuantifiedBulletCount() >= 2 ? 3
            : metrics.getQuantifiedBulletCount() >= 1 ? 1 : 0;
        int experienceAndProjects = Math.min(15, expProjectsBase + verbPoints + quantPoints);

        int education = (sections.isEducation() ? 6 : 0)
            + (EDUCATION_SIGNAL_PATTERN.matcher(text).find() ? 4 : 0);

        double density = skillAnalysis.getKeywordDensity();
        int keywordPts = (density >= 1.5 && density <= 12.0) ? 8 : (density > 0.5 ? 5 : 2);
        if (skillAnalysis.getSoftSkillCount() > 0) {
            keywordPts += 2;
        }
        if (skillAnalysis.isExcessiveRepetition()) {
            keywordPts = Math.max(0, keywordPts - 3);
        }
        int keywords = Math.min(10, keywordPts);

        int words = metrics.getWordCount();
        int lengthPts = (words >= 250 && words <= 950) ? 5 : ((words >= 150 && words <= 1200) ? 3 : 1);
        int pagePts = pageCount <= 2 ? 3 : 1;
        int cleanPts = suspiciousFormatting ? 0 : 2;
        int formattingAndReadability = Math.min(10, lengthPts + pagePts + cleanPts);

        int linksCompleteness = (contact.isLinkedinPresent() ? 2 : 0)
            + (contact.isGithubPresent() ? 2 : 0)
            + (contact.isPortfolioPresent() ? 1 : 0);

        return ResumeScoreBreakdown.builder()
            .scoreLabel(SCORE_LABEL)
            .contactAndHeader(contactAndHeader)
            .structureAndSections(structureAndSections)
            .skillsRelevance(skillsRelevance)
            .experienceAndProjects(experienceAndProjects)
            .education(education)
            .keywords(keywords)
            .formattingAndReadability(formattingAndReadability)
            .linksCompleteness(linksCompleteness)
            .build();
    }

    private void collectIssuesAndRecommendations(
        ResumeContactAnalysis contact,
        ResumeSectionAnalysis sections,
        ResumeSkillAnalysis skillAnalysis,
        ResumeMetrics metrics,
        int pageCount,
        boolean suspiciousFormatting,
        List<String> issues,
        List<String> recommendations
    ) {
        if (!contact.isEmailPresent()) {
            issues.add("Email address is missing");
            recommendations.add("Add a professional email address in the top contact header.");
        }
        if (!contact.isPhonePresent()) {
            issues.add("Phone number is missing");
            recommendations.add("Include an active contact phone number in the header.");
        }
        if (!contact.isLinkedinPresent()) {
            issues.add("LinkedIn profile link is missing");
            recommendations.add("Add your LinkedIn profile URL to strengthen recruiter verification.");
        }
        if (!contact.isGithubPresent()) {
            issues.add("GitHub profile link is missing");
            recommendations.add("Include a link to your GitHub profile showcasing your repositories.");
        }
        if (!contact.isPortfolioPresent()) {
            issues.add("Portfolio link is missing");
            recommendations.add("Add a portfolio or live project website link if available.");
        }
        if (!sections.isSummary()) {
            issues.add("Summary or Objective section was not detected");
            recommendations.add("Add a concise 2-3 line summary highlighting your target role and core strengths.");
        }
        if (!sections.isEducation()) {
            issues.add("Education section was not detected");
            recommendations.add("Include a dedicated Education section with degree, institution, and graduation year.");
        }
        if (!sections.isSkills()) {
            issues.add("Skills section was not detected");
            recommendations.add("Add a structured Technical Skills section grouped by languages, frameworks, and tools.");
        }
        if (!sections.isProjects()) {
            issues.add("Projects section was not detected");
            recommendations.add("Add 2-3 technical projects describing your architecture, stack, and outcomes.");
        }
        if (!sections.isExperience() && !sections.isInternship()) {
            issues.add("Experience or Internship section was not detected");
            recommendations.add("Highlight internships, freelance work, or open-source engineering experience.");
        }
        if (metrics.getWordCount() < 200) {
            issues.add("Resume appears very short (" + metrics.getWordCount() + " words)");
            recommendations.add("Expand project and experience descriptions with technical context and impact.");
        } else if (metrics.getWordCount() > 1100 || pageCount > 2) {
            issues.add("Resume may be overly long (" + metrics.getWordCount() + " words across " + pageCount + " pages)");
            recommendations.add("Condense older or redundant bullets to keep your resume focused within 1-2 pages.");
        }
        if (metrics.getStrongActionVerbCount() < 4) {
            issues.add("Limited use of strong action verbs");
            recommendations.add("Start bullet points with strong engineering verbs such as developed, designed, optimized, or deployed.");
        }
        if (metrics.getQuantifiedBulletCount() < 2) {
            issues.add("Insufficient measurable achievements");
            recommendations.add("Add measurable outcomes to project descriptions, such as latency reduced, accuracy achieved, users supported, or processing time improved.");
        }
        if (skillAnalysis.getTechnicalSkillCount() < 4) {
            issues.add("Low count of recognized technical skills (" + skillAnalysis.getTechnicalSkillCount() + ")");
            recommendations.add("Explicitly list the programming languages, frameworks, databases, and cloud tools you used.");
        }
        if (skillAnalysis.isExcessiveRepetition()) {
            issues.add("Repeated words detected excessively: " + String.join(", ", skillAnalysis.getRepeatedKeywords()));
            recommendations.add("Vary your phrasing and avoid repeating the same keywords excessively.");
        }
        if (suspiciousFormatting) {
            issues.add("Unusual formatting characters or encoding artifacts detected");
            recommendations.add("Export your resume as a clean, standard text-based PDF without custom icon glyphs or decorative symbols.");
        }
    }

    private static Pattern headingPattern(String alternatives) {
        return Pattern.compile("(?i)^(?:[\\W_\\d.]*\\s*)?(?:" + alternatives + ")(?:\\s*[:\\-|]*)$");
    }
}
