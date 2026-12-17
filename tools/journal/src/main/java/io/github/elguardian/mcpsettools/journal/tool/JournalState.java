package io.github.elguardian.mcpsettools.journal.tool;

import io.github.elguardian.mcpsettools.commons.json.Json;
import io.github.elguardian.mcpsettools.status.tool.StatusConfig;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Map;

/** Persistent mark tracking the last save_events run. */
final class JournalState {

    Instant eventsMark;
    private final Path file;

    private JournalState(Path file, Instant eventsMark) {
        this.file = file;
        this.eventsMark = eventsMark;
    }

    public static Path defaultFile(Path workspaceDir) {
        return workspaceDir.resolve("journal-state.json");
    }

    public static Path defaultFile(StatusConfig config) {
        return defaultFile(config.file.getParent());
    }

    static JournalState load(Path file) {
        if (!Files.isRegularFile(file)) return new JournalState(file, null);
        try {
            Object root = Json.parse(Files.readString(file));
            String mark = Json.str(root, "events_mark");
            return new JournalState(file, mark != null ? Instant.parse(mark) : null);
        } catch (Exception e) {
            return new JournalState(file, null);
        }
    }

    void saveEventsMark(Instant mark) throws IOException {
        this.eventsMark = mark;
        Files.createDirectories(file.getParent());
        Files.writeString(file, Json.write(Map.of("events_mark", mark.toString())));
    }
}
