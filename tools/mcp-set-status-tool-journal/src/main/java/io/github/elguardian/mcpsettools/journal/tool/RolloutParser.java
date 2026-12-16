package io.github.elguardian.mcpsettools.journal.tool;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extracts per-item manual notes from an existing ROLLOUT.md so they survive regeneration. */
final class RolloutParser {

    private static final Pattern SECTION_HEADER = Pattern.compile(
            "^###\\s+\\[([A-Z]+-\\d+)\\]\\(.*?\\).*$", Pattern.MULTILINE);

    /**
     * Returns a map from item ID (e.g. "JBEAP-30388") to the manual note block preserved from
     * the previous ROLLOUT.md. Auto-generated template lines are stripped; only user edits survive.
     */
    static Map<String, String> parseNotes(String content) {
        Map<String, String> notes = new LinkedHashMap<>();
        List<String> ids = new ArrayList<>();
        List<Integer> bodyStarts = new ArrayList<>();
        List<Integer> headerStarts = new ArrayList<>();

        Matcher m = SECTION_HEADER.matcher(content);
        while (m.find()) {
            ids.add(m.group(1));
            bodyStarts.add(m.end() + 1);
            headerStarts.add(m.start());
        }

        for (int i = 0; i < ids.size(); i++) {
            int bodyStart = bodyStarts.get(i);
            int bodyEnd = i + 1 < headerStarts.size() ? headerStarts.get(i + 1) : content.length();
            if (bodyStart >= content.length()) continue;
            String body = content.substring(Math.min(bodyStart, content.length()), bodyEnd);
            String note = extractUserContent(body);
            if (!note.isBlank()) {
                notes.put(ids.get(i), note);
            }
        }
        return notes;
    }

    private static String extractUserContent(String body) {
        String[] lines = body.split("\n", -1);
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.strip();
            if (t.startsWith("**State**:") || t.equals("---") || t.isBlank()
                    || t.equals("*Status*:") || t.equals("*Next*:")
                    || t.equals("*Blockers*: none")) {
                continue;
            }
            sb.append(line).append("\n");
        }
        return sb.toString().strip();
    }
}
