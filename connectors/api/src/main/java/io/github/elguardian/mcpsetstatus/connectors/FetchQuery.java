package io.github.elguardian.mcpsetstatus.connectors;

import java.time.Duration;
import java.time.Instant;

public final class FetchQuery {

    public enum Mode { EVENTS, CURRENT_STATE }

    private final Mode mode;
    private final Instant from;
    private final Instant to;
    private final int max;
    private final String filter;

    private FetchQuery(Mode mode, Instant from, Instant to, int max, String filter) {
        this.mode = mode; this.from = from; this.to = to; this.max = max; this.filter = filter;
    }

    public static FetchQuery events(Instant from, Instant to, int max) {
        return new FetchQuery(Mode.EVENTS, from, to, max, null);
    }

    public static FetchQuery currentState(Instant now, int max) {
        return new FetchQuery(Mode.CURRENT_STATE, now.minus(Duration.ofDays(7)), now, max, null);
    }

    public static FetchQuery withFilter(Instant from, Instant to, int max, String filter) {
        return new FetchQuery(Mode.EVENTS, from, to, max, filter);
    }

    public Mode mode()     { return mode; }
    public Instant from()  { return from; }
    public Instant to()    { return to; }
    public int max()       { return max; }
    public String filter() { return filter; }

    public boolean isCurrentState() { return mode == Mode.CURRENT_STATE; }
}
