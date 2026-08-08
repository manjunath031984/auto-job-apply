package com.autojobapply.resume.parse;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ResumeSectionDetector {

    private static final List<SectionRule> RULES = List.of(
            new SectionRule("SUMMARY", Pattern.compile("(?im)^(summary|profile|objective)\\s*$")),
            new SectionRule("SKILLS", Pattern.compile("(?im)^(skills|technical skills|core competencies)\\s*$")),
            new SectionRule("EXPERIENCE", Pattern.compile("(?im)^(experience|work experience|professional experience)\\s*$")),
            new SectionRule("EDUCATION", Pattern.compile("(?im)^(education|academic background)\\s*$")),
            new SectionRule("CERTIFICATION", Pattern.compile("(?im)^(certifications?|licenses?)\\s*$")),
            new SectionRule("PROJECT", Pattern.compile("(?im)^(projects?|personal projects)\\s*$"))
    );

    public List<DetectedSection> detect(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        String[] lines = text.replace("\r\n", "\n").split("\n");
        List<Integer> markers = new ArrayList<>();
        List<String> types = new ArrayList<>();
        List<String> titles = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }
            for (SectionRule rule : RULES) {
                Matcher matcher = rule.pattern().matcher(line);
                if (matcher.matches()) {
                    markers.add(i);
                    types.add(rule.type());
                    titles.add(line);
                    break;
                }
            }
        }
        List<DetectedSection> sections = new ArrayList<>();
        if (markers.isEmpty()) {
            sections.add(new DetectedSection("OTHER", "Resume", text.trim(), 0));
            return sections;
        }
        if (markers.getFirst() > 0) {
            String preface = join(lines, 0, markers.getFirst());
            if (!preface.isBlank()) {
                sections.add(new DetectedSection("SUMMARY", "Summary", preface, 0));
            }
        }
        for (int i = 0; i < markers.size(); i++) {
            int start = markers.get(i) + 1;
            int end = i + 1 < markers.size() ? markers.get(i + 1) : lines.length;
            String body = join(lines, start, end);
            if (!body.isBlank()) {
                sections.add(new DetectedSection(types.get(i), titles.get(i), body, sections.size()));
            }
        }
        return sections;
    }

    public Map<String, Object> toParsedJson(List<DetectedSection> sections) {
        Map<String, Object> parsed = new LinkedHashMap<>();
        List<Map<String, Object>> sectionMaps = new ArrayList<>();
        for (DetectedSection section : sections) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("type", section.type());
            item.put("title", section.title());
            item.put("content", section.content());
            sectionMaps.add(item);
        }
        parsed.put("sections", sectionMaps);
        return parsed;
    }

    private String join(String[] lines, int start, int end) {
        StringBuilder builder = new StringBuilder();
        for (int i = start; i < end; i++) {
            builder.append(lines[i]).append('\n');
        }
        return builder.toString().trim();
    }

    public record DetectedSection(String type, String title, String content, int sortOrder) {
        public String normalizedType() {
            return type == null ? "OTHER" : type.toUpperCase(Locale.ROOT);
        }
    }

    private record SectionRule(String type, Pattern pattern) {
    }
}
