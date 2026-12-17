package io.github.elguardian.mcpsettools.status.tool;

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

    /** True when the item is currently in a terminal state. */
    public boolean closed() {
        return done;
    }

    /**
     * True when a close/merge event (GitHub) or a state transition TO the item's current
     * done state (Jira) occurred within [{@code from}, {@code to}).
     * The timestamp check prevents events from outside the window counting.
     */
    public boolean closedInWindow(Instant from, Instant to) {
        // GitHub: direct merge or close event within the window
        if (events.stream().anyMatch(e ->
                (Event.MERGE.equals(e.kind()) || Event.CLOSE.equals(e.kind()))
                && e.at() != null && !e.at().isBefore(from) && e.at().isBefore(to)))
            return true;
        // Jira: a state_change event within the window whose to_state is a known terminal
        // state name. Jira changelogs use English state names regardless of UI locale
        // (e.g. "Resolved" in the changelog even when the UI shows "Resuelta"), so we
        // check against English terminal names, not the current localized state string.
        return done && events.stream().anyMatch(e ->
                Event.STATE_CHANGE.equals(e.kind())
                && e.at() != null && !e.at().isBefore(from) && e.at().isBefore(to)
                && isTerminalStateName(e.extra() != null ? e.extra().get("to_state") : null));
    }

    /**
     * Best-effort state at {@code to} from events in the window.
     * Prevents leaking a future state into a historical week.
     */
    public String stateAt(Instant to) {
        for (String terminal : new String[]{Event.MERGE, Event.CLOSE}) {
            if (events.stream().anyMatch(e ->
                    terminal.equals(e.kind()) && e.at() != null && e.at().isBefore(to)))
                return Event.MERGE.equals(terminal) ? "merged" : "closed";
        }
        return events.stream()
                .filter(e -> Event.STATE_CHANGE.equals(e.kind())
                        && e.at() != null && e.at().isBefore(to))
                .max(Comparator.comparing(Event::at))
                .map(e -> {
                    String toState = e.extra() != null ? e.extra().get("to_state") : null;
                    if (toState != null) return toState;
                    String s = e.summary();
                    return (s != null && s.contains(" → "))
                            ? s.substring(s.lastIndexOf(" → ") + 3).strip()
                            : state;
                })
                .orElse(done ? "open" : state);
    }

    // English terminal state names as used in Jira changelogs (locale-independent)
    private static final Set<String> TERMINAL_STATE_NAMES = Set.of(
            "resolved", "closed", "merged", "done", "fixed", "verified",
            "complete", "completed", "won't fix", "wontfix", "duplicate",
            "obsolete", "invalid", "rejected", "cancelled", "canceled");

    private static boolean isTerminalStateName(String name) {
        return name != null && TERMINAL_STATE_NAMES.contains(name.toLowerCase());
    }

    boolean hasOthersActivity() {
        return events.stream().anyMatch(e -> !e.byMe());
    }

    static final class Builder {
        final String source, instance, id, title, url;
        String state;
        boolean done;
        final List<Event> events;

        Builder(String source, String instance, String id,
                String title, String url, String state, boolean done, List<Event> events) {
            this.source = source;
            this.instance = instance;
            this.id = id;
            this.title = title;
            this.url = url;
            this.state = state;
            this.done = done;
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
            return new ItemEvents(source, instance, id, title, url, state, done, List.copyOf(events));
        }
    }
}
