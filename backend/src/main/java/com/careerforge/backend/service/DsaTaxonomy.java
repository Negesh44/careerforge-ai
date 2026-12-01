package com.careerforge.backend.service;

import com.careerforge.backend.exception.InvalidDsaInputException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class DsaTaxonomy {

    public static final List<String> TOPICS = List.of(
        "Arrays",
        "Strings",
        "Two Pointers",
        "Sliding Window",
        "Hashing",
        "Stack",
        "Queue",
        "Linked List",
        "Binary Search",
        "Recursion",
        "Backtracking",
        "Trees",
        "BST",
        "Heap / Priority Queue",
        "Graphs",
        "Greedy",
        "Dynamic Programming",
        "Bit Manipulation",
        "Sorting"
    );

    public static final List<String> DIFFICULTIES = List.of("EASY", "MEDIUM", "HARD");

    private final Map<String, String> topicLookup;

    public DsaTaxonomy() {
        Map<String, String> lookup = new HashMap<>();
        for (String topic : TOPICS) {
            lookup.put(compactKey(topic), topic);
        }
        lookup.put("array", "Arrays");
        lookup.put("string", "Strings");
        lookup.put("hash", "Hashing");
        lookup.put("hashmap", "Hashing");
        lookup.put("hashtable", "Hashing");
        lookup.put("stacks", "Stack");
        lookup.put("queues", "Queue");
        lookup.put("tree", "Trees");
        lookup.put("binarysearchtree", "BST");
        lookup.put("heap", "Heap / Priority Queue");
        lookup.put("priorityqueue", "Heap / Priority Queue");
        lookup.put("graph", "Graphs");
        lookup.put("dp", "Dynamic Programming");
        lookup.put("bits", "Bit Manipulation");
        lookup.put("sort", "Sorting");
        this.topicLookup = Collections.unmodifiableMap(lookup);
    }

    public String normalizeTopic(String rawTopic) {
        if (rawTopic == null || rawTopic.isBlank()) {
            throw new InvalidDsaInputException("DSA topic is required");
        }
        String canonical = topicLookup.get(compactKey(rawTopic));
        if (canonical == null) {
            throw new InvalidDsaInputException("Unsupported DSA topic: " + rawTopic.trim());
        }
        return canonical;
    }

    public String normalizeDifficulty(String rawDifficulty) {
        if (rawDifficulty == null || rawDifficulty.isBlank()) {
            throw new InvalidDsaInputException("DSA difficulty is required");
        }
        String normalized = rawDifficulty.trim().toUpperCase(Locale.ROOT);
        if ("MED".equals(normalized)) {
            normalized = "MEDIUM";
        }
        if (!DIFFICULTIES.contains(normalized)) {
            throw new InvalidDsaInputException("Difficulty must be EASY, MEDIUM, or HARD");
        }
        return normalized;
    }

    private String compactKey(String input) {
        return input.trim()
            .toLowerCase(Locale.ROOT)
            .replaceAll("[\\s_/-]+", "");
    }
}
