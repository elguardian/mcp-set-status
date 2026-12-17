package io.github.elguardian.mcpsettools.status.tool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.WeekFields;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Path helpers for the workspace layout.
 *
 * <pre>
 * &lt;base&gt;/
 *   todo/YYYY/MM/TODO_YYYY-MM-DD.md
 *   events/YYYY/MM/EVENTS_YYYY-MM-DD.md
 *   weeks/YYYY/WEEK_YYYY-WNN.md
 *   months/YYYY/MONTH_YYYY-MM.md
 *   ROLLOUT.md
 *   work-contexts.json
 * </pre>
 */
public final class TodoFiles {

    private TodoFiles() {}

    // ── todo ─────────────────────────────────────────────────────────────────

    public static Path todoFile(Path base, LocalDate date) {
        return base.resolve("todo")
                   .resolve(String.valueOf(date.getYear()))
                   .resolve(String.format("%02d", date.getMonthValue()))
                   .resolve("TODO_" + date + ".md");
    }

    /**
     * Most recent TODO_*.md strictly before today, scanning today's month dir first
     * then the previous month's dir to handle month-boundary carry-forward.
     */
    public static Optional<Path> previousTodo(Path base, LocalDate today) throws IOException {
        Path todoRoot = base.resolve("todo");
        Optional<Path> found = latestTodoBefore(
                todoRoot.resolve(String.valueOf(today.getYear()))
                        .resolve(String.format("%02d", today.getMonthValue())),
                today);
        if (found.isPresent()) return found;
        YearMonth prev = YearMonth.from(today).minusMonths(1);
        return latestTodoBefore(
                todoRoot.resolve(String.valueOf(prev.getYear()))
                        .resolve(String.format("%02d", prev.getMonthValue())),
                today);
    }

    // ── events ────────────────────────────────────────────────────────────────

    public static Path eventsFile(Path base, LocalDate date) {
        return base.resolve("events")
                   .resolve(String.valueOf(date.getYear()))
                   .resolve(String.format("%02d", date.getMonthValue()))
                   .resolve("EVENTS_" + date + ".adoc");
    }

    // ── weeks ─────────────────────────────────────────────────────────────────

    public static Path weekFile(Path base, LocalDate date) {
        int week = date.get(WeekFields.ISO.weekOfWeekBasedYear());
        int year = date.get(WeekFields.ISO.weekBasedYear());
        return base.resolve("weeks")
                   .resolve(String.valueOf(year))
                   .resolve("WEEK_" + year + "-W" + String.format("%02d", week) + ".adoc");
    }

    // ── months ────────────────────────────────────────────────────────────────

    public static Path monthFile(Path base, YearMonth month) {
        return base.resolve("months")
                   .resolve(String.valueOf(month.getYear()))
                   .resolve("MONTH_" + month + ".adoc");
    }

    // ── journal ───────────────────────────────────────────────────────────────

    public static Path rolloutFile(Path base) {
        return base.resolve("ROLLOUT.adoc");
    }

    public static Path workContextsFile(Path base) {
        return base.resolve("work-contexts.json");
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static Optional<Path> latestTodoBefore(Path dir, LocalDate today) throws IOException {
        if (!Files.isDirectory(dir)) return Optional.empty();
        try (var stream = Files.list(dir)) {
            List<Path> candidates = stream
                    .filter(p -> p.getFileName().toString().matches("TODO_\\d{4}-\\d{2}-\\d{2}\\.md"))
                    .filter(p -> {
                        try {
                            LocalDate d = LocalDate.parse(
                                    p.getFileName().toString().replace("TODO_", "").replace(".md", ""));
                            return d.isBefore(today);
                        } catch (Exception e) {
                            return false;
                        }
                    })
                    .sorted(Comparator.comparing(Path::getFileName).reversed())
                    .toList();
            return candidates.isEmpty() ? Optional.empty() : Optional.of(candidates.get(0));
        }
    }
}
