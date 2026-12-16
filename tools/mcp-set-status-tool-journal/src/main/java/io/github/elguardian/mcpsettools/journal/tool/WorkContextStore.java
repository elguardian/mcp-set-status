package io.github.elguardian.mcpsettools.journal.tool;

import io.github.elguardian.mcpsettools.commons.json.Json;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Persistent store of work contexts: branch-to-Jira-issue linkages. */
final class WorkContextStore {

    private final List<Map<String, Object>> entries;

    private WorkContextStore(List<Map<String, Object>> entries) {
        this.entries = new ArrayList<>(entries);
    }

    static WorkContextStore load(Path file) {
        if (!Files.isRegularFile(file)) return new WorkContextStore(List.of());
        try {
            Object root = Json.parse(Files.readString(file));
            List<?> raw = Json.list(root, "contexts");
            List<Map<String, Object>> list = new ArrayList<>();
            for (Object o : raw) {
                if (o instanceof Map<?, ?> m) {
                    Map<String, Object> entry = new LinkedHashMap<>();
                    m.forEach((k, v) -> entry.put(String.valueOf(k), v));
                    list.add(entry);
                }
            }
            return new WorkContextStore(list);
        } catch (Exception e) {
            return new WorkContextStore(List.of());
        }
    }

    List<Map<String, Object>> list() {
        return List.copyOf(entries);
    }

    void upsert(String jiraKey, String repo, String branch, String notes) {
        entries.removeIf(e -> jiraKey.equals(e.get("key")));
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("key", jiraKey);
        entry.put("repo", repo);
        entry.put("branch", branch != null ? branch : "unknown");
        entry.put("started", Instant.now().toString());
        if (notes != null && !notes.isBlank()) entry.put("notes", notes);
        entries.add(0, entry);
    }

    boolean remove(String jiraKey) {
        return entries.removeIf(e -> jiraKey.equals(e.get("key")));
    }

    void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, Json.write(Map.of("contexts", entries)));
    }
}
