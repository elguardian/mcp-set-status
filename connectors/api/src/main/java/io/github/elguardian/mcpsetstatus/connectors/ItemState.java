package io.github.elguardian.mcpsetstatus.connectors;

public record ItemState(ItemLifecycle lifecycle, String displayName) {

    public boolean isDone() { return lifecycle.isDone(); }
    public boolean isOpen() { return lifecycle.isOpen(); }

    public static ItemState of(ItemLifecycle lifecycle, String displayName) {
        return new ItemState(lifecycle, displayName != null ? displayName : lifecycle.name().toLowerCase());
    }

    public static ItemState open()   { return of(ItemLifecycle.OPEN,   "open"); }
    public static ItemState merged() { return of(ItemLifecycle.MERGED, "merged"); }
    public static ItemState closed() { return of(ItemLifecycle.CLOSED, "closed"); }
    public static ItemState unknown(String displayName) { return of(ItemLifecycle.UNKNOWN, displayName); }
}
