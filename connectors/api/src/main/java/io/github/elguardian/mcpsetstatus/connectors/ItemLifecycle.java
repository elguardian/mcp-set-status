package io.github.elguardian.mcpsetstatus.connectors;

public enum ItemLifecycle {
    NEW, OPEN, IN_PROGRESS, REVIEW, RESOLVED, VERIFIED, CLOSED, MERGED, DRAFT, UNKNOWN;

    public boolean isDone() {
        return switch (this) {
            case RESOLVED, VERIFIED, CLOSED, MERGED -> true;
            default -> false;
        };
    }

    public boolean isOpen() { return !isDone(); }
}
