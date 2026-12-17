package io.github.elguardian.mcpsetstatus.connectors;

import java.time.Instant;
import java.util.Comparator;
import java.util.Set;

public final class ItemStateResolver {

    private ItemStateResolver() {}

    private static final Set<String> TERMINAL_STATE_NAMES = Set.of(
            "resolved", "closed", "merged", "done", "fixed", "verified",
            "complete", "completed", "won't fix", "wontfix", "duplicate",
            "obsolete", "invalid", "rejected", "cancelled", "canceled");

    public static boolean isTerminalStateName(String name) {
        return name != null && TERMINAL_STATE_NAMES.contains(name.toLowerCase());
    }

    public static boolean closedInWindow(ItemEvents item, Instant from, Instant to) {
        for (Event e : item.events()) {
            if (e.at() == null) continue;
            if (e.at().isBefore(from) || !e.at().isBefore(to)) continue;
            if (e.kind() == EventKind.MERGE || e.kind() == EventKind.CLOSE) return true;
            if (e.kind() == EventKind.STATE_CHANGE && item.state().isDone()) {
                String toState = e.extra() != null ? e.extra().get("to_state") : null;
                if (isTerminalStateName(toState)) return true;
            }
        }
        return false;
    }

    public static ItemState stateAt(ItemEvents item, Instant to) {
        for (Event e : item.events()) {
            if (e.at() == null || !e.at().isBefore(to)) continue;
            if (e.kind() == EventKind.MERGE) return ItemState.merged();
            if (e.kind() == EventKind.CLOSE) return ItemState.closed();
        }
        return item.events().stream()
                .filter(e -> e.kind() == EventKind.STATE_CHANGE && e.at() != null && e.at().isBefore(to))
                .max(Comparator.comparing(Event::at))
                .map(e -> {
                    String toState = e.extra() != null ? e.extra().get("to_state") : null;
                    if (toState != null) {
                        boolean done = isTerminalStateName(toState);
                        return ItemState.of(done ? ItemLifecycle.RESOLVED : ItemLifecycle.OPEN, toState);
                    }
                    String s = e.summary();
                    if (s != null && s.contains(" → ")) {
                        String part = s.substring(s.lastIndexOf(" → ") + 3).strip();
                        boolean done = isTerminalStateName(part);
                        return ItemState.of(done ? ItemLifecycle.RESOLVED : ItemLifecycle.OPEN, part);
                    }
                    return item.state();
                })
                .orElse(item.state().isDone() ? ItemState.open() : item.state());
    }
}
