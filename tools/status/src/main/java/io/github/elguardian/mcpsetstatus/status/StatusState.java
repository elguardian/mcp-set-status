package io.github.elguardian.mcpsetstatus.status;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import io.github.elguardian.mcpsetstatus.commons.json.Json;
import io.github.elguardian.mcpsetstatus.connectors.ConnectorJson;

/** Stores the mark — the last time the user consumed their status window. */
public final class StatusState {

    final Path file;
    Instant mark;

    private StatusState(Path file) {
        this.file = file;
    }

    /** State file lives in the workspace root, not next to the config file. */
    public static Path defaultFile(Path workspaceDir) {
        return workspaceDir.resolve("status-state.json");
    }

    /** Convenience overload for callers that don't have an explicit workspace dir. */
    public static Path defaultFile(StatusConfig config) {
        return defaultFile(config.file.getParent());
    }

    static StatusState load(Path file) {
        StatusState s = new StatusState(file);
        try {
            if (Files.isRegularFile(file)) {
                Object root = ConnectorJson.parse(Files.readString(file));
                // Try new "mark" key first; fall back to old "last_run" key (migration)
                String markStr = ConnectorJson.str(root, "mark");
                if (markStr == null) {
                    markStr = ConnectorJson.str(root, "last_run");
                }
                s.mark = ConnectorJson.time(markStr);
            }
        } catch (IOException e) {
            // broken state file — mark stays null, treated as first run
        }
        return s;
    }

    void save(Instant newMark) throws IOException {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("mark", newMark.toString());
        Files.createDirectories(file.toAbsolutePath().getParent());
        Path tmp = Files.createTempFile(file.toAbsolutePath().getParent(), ".status", ".tmp");
        Files.writeString(tmp, Json.write(root));
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }
}
