package io.github.elguardian.mcpsettools.status.tool;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** An item (Jira issue, PR, MR) with all events on it in the fetch window. */
public record ItemEvents(
        String source,
        String instance,
        String id,
        String title,
        String url,
        String state,
        List<Event> events) {

    private static final Set<String> CLOSED_STATES =
            Set.of("merged", "closed", "resolved", "done", "fixed", "won't fix", "duplicate");

    /** True when the item is currently closed/merged (reflects API state at query time). */
    public boolean closed() {
        return state != null && CLOSED_STATES.contains(state.toLowerCase());
    }

    /**
     * True when a close or merge event occurred within [{@code from}, {@code to}).
     * Use this for historical weeks — {@link #closed()} reflects the current API state,
     * which would wrongly mark items as done in weeks before they were actually closed.
     * The timestamp check is required because StatusSources may return all events for a PR
     * that had any activity in the window, including events that happened outside it.
     */
    public boolean closedInWindow(java.time.Instant from, java.time.Instant to) {
        return events.stream().anyMatch(e ->
                (Event.MERGE.equals(e.kind()) || Event.CLOSE.equals(e.kind()))
                && e.at() != null
                && !e.at().isBefore(from)
                && e.at().isBefore(to));
    }

    boolean hasOthersActivity() {
        return events.stream().anyMatch(e -> !e.byMe());
    }

    static final class Builder {
        final String source, instance, id, title, url;
        String state;
        final List<Event> events;

        Builder(String source, String instance, String id,
                String title, String url, String state, List<Event> events) {
            this.source = source;
            this.instance = instance;
            this.id = id;
            this.title = title;
            this.url = url;
            this.state = state;
            this.events = events != null ? events : new ArrayList<>();
        }

        String key() { return source + ":" + instance + ":" + id; }
        String url() { return url; }
        void addEvent(Event e) { if (e != null) events.add(e); }

        void sortEvents() {
            events.sort((a, b) -> {
                if (a.at() == null) return 1;
                if (b.at() == null) return -1;
                return a.at().compareTo(b.at());
            });
        }

        ItemEvents build() {
            return new ItemEvents(source, instance, id, title, url, state, List.copyOf(events));
        }
    }
}
