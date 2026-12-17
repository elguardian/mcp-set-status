package io.github.elguardian.mcpsetstatus.connectors;

public enum EventKind {
    COMMENT, REVIEW, REVIEW_REQUEST, INLINE_COMMENT, THREAD_RESOLVED,
    CI_UPDATE, PUSH, MERGE, CLOSE, STATE_CHANGE, FIELD_CHANGE, CREATED;

    /** Lowercase display name, e.g. {@code merge}, {@code state_change}. */
    public String displayName() {
        return name().toLowerCase();
    }

    @Override
    public String toString() { return displayName(); }
}
