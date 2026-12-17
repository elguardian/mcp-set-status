package io.github.elguardian.mcpsetstatus.connectors;

import java.time.Instant;
import java.util.Map;

public record Event(
        EventKind kind,
        String actor,
        boolean byMe,
        Instant at,
        String summary,
        String url,
        Map<String, String> extra) {

    public Event(EventKind kind, String actor, boolean byMe, Instant at, String summary, String url) {
        this(kind, actor, byMe, at, summary, url, Map.of());
    }

    public static Event of(EventKind kind, String actor, boolean byMe, Instant at, String summary) {
        return new Event(kind, actor, byMe, at, summary, null, Map.of());
    }

    public static Event withUrl(EventKind kind, String actor, boolean byMe, Instant at, String summary, String url) {
        return new Event(kind, actor, byMe, at, summary, url, Map.of());
    }

    public static Event withExtra(EventKind kind, String actor, boolean byMe, Instant at, String summary,
            String url, Map<String, String> extra) {
        return new Event(kind, actor, byMe, at, summary, url, extra != null ? extra : Map.of());
    }
}
