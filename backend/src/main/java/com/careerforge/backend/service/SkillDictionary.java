package com.careerforge.backend.service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class SkillDictionary {

    public static final String SOFT_SKILLS_CATEGORY = "Soft Skills";

    public record SkillEntry(String category, String canonicalName, List<String> aliases) {
    }

    private final List<SkillEntry> entries;

    public SkillDictionary() {
        this.entries = loadFromResource();
    }

    public List<SkillEntry> getEntries() {
        return entries;
    }

    private List<SkillEntry> loadFromResource() {
        List<SkillEntry> loaded = new ArrayList<>();
        try (InputStream stream = getClass().getClassLoader().getResourceAsStream("nlp/skills-dictionary.tsv")) {
            if (stream == null) {
                throw new IllegalStateException("Missing classpath resource nlp/skills-dictionary.tsv");
            }
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                        continue;
                    }
                    String[] parts = trimmed.split("\\t", 3);
                    if (parts.length < 3) {
                        continue;
                    }
                    String category = parts[0].trim();
                    String canonicalName = parts[1].trim();
                    List<String> aliases = Arrays.stream(parts[2].split(","))
                        .map(String::trim)
                        .filter(alias -> !alias.isEmpty())
                        .toList();
                    loaded.add(new SkillEntry(category, canonicalName, aliases));
                }
            }
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load skills dictionary", ex);
        }
        return Collections.unmodifiableList(loaded);
    }
}
