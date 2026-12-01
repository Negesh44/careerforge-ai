package com.careerforge.backend.utils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ResumeTextUtils {

    private static final Pattern WHITESPACE_HORIZONTAL = Pattern.compile("[ \\t\\x0B\\f]+");
    private static final Pattern MULTIPLE_NEWLINES = Pattern.compile("\\n{3,}");
    private static final Pattern WORD_TOKEN_PATTERN = Pattern.compile("[a-zA-Z0-9][a-zA-Z0-9+#._-]*");
    private static final Pattern DIGIT_PATTERN = Pattern.compile(".*\\d.*");
    private static final Pattern QUANT_UNIT_PATTERN = Pattern.compile(
        "(?i)(\\d+(\\.\\d+)?\\s*(%|percent|ms|sec|seconds|minutes|hrs|hours|x|k|m|\\+)|"
            + "\\b(users|records|requests|clients|accuracy|latency|throughput|performance|reduced|increased|improved|saved)\\b)"
    );

    private static final Set<String> STOPWORDS = Set.of(
        "the", "and", "for", "with", "that", "this", "from", "into", "using", "used", "have",
        "has", "was", "were", "are", "our", "your", "their", "about", "over", "under", "through",
        "between", "within", "across", "during", "while", "where", "which", "who", "will", "can"
    );

    public static final List<String> STRONG_ACTION_VERBS = List.of(
        "developed", "implemented", "designed", "optimized", "deployed", "automated",
        "engineered", "analyzed", "integrated", "built", "trained", "improved", "created",
        "architected", "delivered", "reduced", "increased", "led", "refactored"
    );

    private ResumeTextUtils() {
    }

    public static String normalizeText(String rawText) {
        if (rawText == null) {
            return "";
        }
        String unifiedNewlines = rawText.replace("\r\n", "\n").replace('\r', '\n');
        String collapsedSpaces = WHITESPACE_HORIZONTAL.matcher(unifiedNewlines).replaceAll(" ");
        return MULTIPLE_NEWLINES.matcher(collapsedSpaces).replaceAll("\n\n").trim();
    }

    public static List<String> extractLines(String normalizedText) {
        if (normalizedText == null || normalizedText.isBlank()) {
            return List.of();
        }
        String[] rawLines = normalizedText.split("\\n");
        List<String> lines = new ArrayList<>(rawLines.length);
        for (String line : rawLines) {
            String trimmed = line.trim();
            if (!trimmed.isEmpty()) {
                lines.add(trimmed);
            }
        }
        return lines;
    }

    public static List<String> tokenizeWords(String text) {
        List<String> tokens = new ArrayList<>();
        Matcher matcher = WORD_TOKEN_PATTERN.matcher(text.toLowerCase(Locale.ROOT));
        while (matcher.find()) {
            tokens.add(matcher.group());
        }
        return tokens;
    }

    public static int countTermOccurrences(String text, String term) {
        if (text == null || text.isBlank() || term == null || term.isBlank()) {
            return 0;
        }
        Pattern pattern = buildSkillPattern(term);
        Matcher matcher = pattern.matcher(text);
        int count = 0;
        while (matcher.find()) {
            count++;
        }
        return count;
    }

    private static Pattern buildSkillPattern(String term) {
        String trimmed = term.trim();
        String quoted = Pattern.quote(trimmed);
        String lower = trimmed.toLowerCase(Locale.ROOT);

        if ("java".equals(lower)) {
            return Pattern.compile("(?i)(?<![A-Za-z0-9_])java(?!script)(?![A-Za-z0-9_])");
        }
        if ("git".equals(lower)) {
            return Pattern.compile("(?i)(?<![A-Za-z0-9_])git(?!hub)(?![A-Za-z0-9_])");
        }
        if ("c".equals(lower)) {
            return Pattern.compile("(?<![A-Za-z0-9_+#])C(?![+#A-Za-z0-9_/.-])");
        }
        if ("c++".equals(lower)) {
            return Pattern.compile("(?i)(?<![A-Za-z0-9_])c\\+\\+(?![A-Za-z0-9_])");
        }
        return Pattern.compile("(?i)(?<![A-Za-z0-9_])" + quoted + "(?![A-Za-z0-9_])");
    }

    public static int countStrongActionVerbs(String text) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        int total = 0;
        for (String verb : STRONG_ACTION_VERBS) {
            total += countTermOccurrences(text, verb);
        }
        return total;
    }

    public static int countQuantifiedLines(List<String> lines) {
        int count = 0;
        for (String line : lines) {
            if (DIGIT_PATTERN.matcher(line).matches() && QUANT_UNIT_PATTERN.matcher(line).find()) {
                count++;
            }
        }
        return count;
    }

    public static List<String> findRepeatedKeywords(List<String> tokens, int threshold) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String token : tokens) {
            if (token.length() < 3 || STOPWORDS.contains(token) || token.chars().allMatch(Character::isDigit)) {
                continue;
            }
            counts.merge(token, 1, Integer::sum);
        }
        List<String> repeated = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            if (entry.getValue() >= threshold) {
                repeated.add(entry.getKey());
            }
        }
        return repeated;
    }

    public static boolean hasSuspiciousFormatting(String text) {
        if (text == null) {
            return false;
        }
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (ch == '\uFFFD') {
                return true;
            }
            if (Character.isISOControl(ch) && ch != '\n' && ch != '\r' && ch != '\t') {
                return true;
            }
        }
        return specialCharacterRatio(text) > 0.25;
    }

    public static double specialCharacterRatio(String text) {
        if (text == null || text.isEmpty()) {
            return 0.0;
        }
        int nonWhitespace = 0;
        int special = 0;
        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (Character.isWhitespace(ch)) {
                continue;
            }
            nonWhitespace++;
            if (!Character.isLetterOrDigit(ch) && ch != '.' && ch != ',' && ch != '-' && ch != ':' && ch != '/' && ch != '(' && ch != ')') {
                special++;
            }
        }
        return nonWhitespace == 0 ? 0.0 : (double) special / nonWhitespace;
    }
}
