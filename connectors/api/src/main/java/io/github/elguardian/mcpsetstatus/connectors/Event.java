package io.github.elguardian.mcpsetstatus.connectors;

import java.time.Instant;
import java.util.Map;

/** A single thing that happened on an item within a fetch window. */
public record Event(
        String kind,
        String actor,
        boolean byMe,
        Instant at,
        String summary,
        String url,
        Map<String, String> extra) {

    public static final String COMMENT = "comment";
    public static final String REVIEW = "review";
    public static final String REVIEW_REQUEST = "review_request";
    public static final String INLINE_COMMENT = "inline_comment";
    public static final String THREAD_RESOLVED = "thread_resolved";
    public static final String CI_UPDATE = "ci_update";
    public static final String PUSH = "push";
    public static final String MERGE = "merge";
    public static final String CLOSE = "close";
    public static final String STATE_CHANGE = "state_change";
    public static final String FIELD_CHANGE = "field_change";
    public static final String CREATED = "created";

    public Event(String kind, String actor, boolean byMe, Instant at, String summary, String url) {
        this(kind, actor, byMe, at, summary, url, Map.of());
    }

    public static Event of(String kind, String actor, boolean byMe, Instant at, String summary) {
        return new Event(kind, actor, byMe, at, summary, null, Map.of());
    }

    public static Event withUrl(String kind, String actor, boolean byMe, Instant at, String summary, String url) {
        return new Event(kind, actor, byMe, at, summary, url, Map.of());
    }

    public static Event withExtra(String kind, String actor, boolean byMe, Instant at, String summary,
            String url, Map<String, String> extra) {
        return new Event(kind, actor, byMe, at, summary, url, extra != null ? extra : Map.of());
    }
}
