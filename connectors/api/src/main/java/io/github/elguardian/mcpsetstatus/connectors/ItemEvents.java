package io.github.elguardian.mcpsetstatus.connectors;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * An item (Jira issue, PR, MR) with all events on it in the fetch window.
 *
 * @param done  true when the item is in a terminal state at query time, determined
 *              by {@code statusCategory.key == "done"} for Jira (locale-independent)
 *              and by state == merged/closed for GitHub/GitLab.
 */
public record ItemEvents(
        String source,
        String instance,
        String id,
        String title,
        String url,
        String state,
        boolean done,
        List<Event> events) {

    public boolean closed() { return done; }

    public boolean closedInWindow(Instant from, Instant to) {
        if (events.stream().anyMatch(e ->
                (Event.MERGE.equals(e.kind()) || Event.CLOSE.equals(e.kind()))
                && e.at() != null && !e.at().isBefore(from) && e.at().isBefore(to)))
            return true;
        return done && events.stream().anyMatch(e ->
                Event.STATE_CHANGE.equals(e.kind())
                && e.at() != null && !e.at().isBefore(from) && e.at().isBefore(to)
                && isTerminalStateName(e.extra() != null ? e.extra().get("to_state") : null));
    }

    public String stateAt(Instant to) {
        for (String terminal : new String[]{Event.MERGE, Event.CLOSE}) {
            if (events.stream().anyMatch(e ->
                    terminal.equals(e.kind()) && e.at() != null && e.at().isBefore(to)))
                return Event.MERGE.equals(terminal) ? "merged" : "closed";
        }
        return events.stream()
                .filter(e -> Event.STATE_CHANGE.equals(e.kind()) && e.at() != null && e.at().isBefore(to))
                .max(Comparator.comparing(Event::at))
                .map(e -> {
                    String toState = e.extra() != null ? e.extra().get("to_state") : null;
                    if (toState != null) return toState;
                    String s = e.summary();
                    return (s != null && s.contains(" → "))
                            ? s.substring(s.lastIndexOf(" → ") + 3).strip() : state;
                })
                .orElse(done ? "open" : state);
    }

    private static final Set<String> TERMINAL_STATE_NAMES = Set.of(
            "resolved", "closed", "merged", "done", "fixed", "verified",
            "complete", "completed", "won't fix", "wontfix", "duplicate",
            "obsolete", "invalid", "rejected", "cancelled", "canceled");

    private static boolean isTerminalStateName(String name) {
        return name != null && TERMINAL_STATE_NAMES.contains(name.toLowerCase());
    }

    public boolean hasOthersActivity() { return events.stream().anyMatch(e -> !e.byMe()); }

    public static final class Builder {
        public final String source, instance, id, title, url;
        public String state;
        public boolean done;
        public final List<Event> events;

        public Builder(String source, String instance, String id,
                String title, String url, String state, boolean done, List<Event> events) {
            this.source = source; this.instance = instance; this.id = id;
            this.title = title; this.url = url; this.state = state; this.done = done;
            this.events = events != null ? events : new ArrayList<>();
        }

        public String key() { return source + ":" + instance + ":" + id; }
        public String url() { return url; }
        public void addEvent(Event e) { if (e != null) events.add(e); }

        public void sortEvents() {
            events.sort((a, b) -> {
                if (a.at() == null) return 1;
                if (b.at() == null) return -1;
                return a.at().compareTo(b.at());
            });
        }

        public ItemEvents build() {
            return new ItemEvents(source, instance, id, title, url, state, done, List.copyOf(events));
        }
    }
}
