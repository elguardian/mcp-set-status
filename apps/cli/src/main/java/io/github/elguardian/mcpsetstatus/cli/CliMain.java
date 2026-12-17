package io.github.elguardian.mcpsetstatus.cli;

import io.github.elguardian.mcpsetstatus.tool.Notifier;
import io.github.elguardian.mcpsetstatus.tool.ToolContext;
import io.github.elguardian.mcpsetstatus.tool.ToolRegistry;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Command(
        name = "mcp-set-status",
        mixinStandardHelpOptions = true,
        version = "1.0",
        description = "Daily status and rollout journal — CLI companion to the MCP server.",
        subcommands = {
                CliMain.Rebuild.class,
                CliMain.Daily.class,
                CliMain.Week.class,
                CliMain.Month.class,
                CliMain.Rollout.class,
                CliMain.Events.class,
        })
public final class CliMain {

    public static void main(String[] args) {
        int exit = new CommandLine(new CliMain()).execute(args);
        System.exit(exit);
    }

    // ── shared options mixin ─────────────────────────────────────────────────

    static final class CommonOptions {

        @Option(names = "--dir",
                description = "Workspace base directory (default: ~/.mcp-set-tools). "
                        + "Layout: DIR/todo/YYYY/MM/, DIR/events/YYYY/MM/, DIR/weeks/YYYY/, "
                        + "DIR/months/YYYY/, DIR/ROLLOUT.md, DIR/work-contexts.json. "
                        + "Config is NOT read from here — use --config for that.")
        Path dir;

        @Option(names = "--config",
                description = "Config file (default: ~/.mcp-set-tools/status.json).")
        Path config;

        @Option(names = "--dry-run",
                description = "Preview without writing files or advancing marks.")
        boolean dryRun;

        @Option(names = "--sources", split = ",",
                description = "Restrict to sources: jira, github, gitlab (comma-separated).")
        List<String> sources;

        Map<String, Object> toArgs() {
            Map<String, Object> m = new LinkedHashMap<>();
            if (dir != null) m.put("dir", dir.toAbsolutePath().toString());
            if (config != null) m.put("config", config.toAbsolutePath().toString());
            if (dryRun)   m.put("dry_run", true);
            if (sources != null && !sources.isEmpty()) m.put("sources", sources);
            return m;
        }
    }

    // ── rebuild ──────────────────────────────────────────────────────────────

    @Command(name = "rebuild", mixinStandardHelpOptions = true,
            description = "Bootstrap all files from scratch: TODO, ROLLOUT.md, event log, "
                    + "current week view, and the last N months of month logs.")
    static final class Rebuild implements Runnable {

        @Mixin CommonOptions common;

        @Option(names = "--months", defaultValue = "1",
                description = "Number of past months to generate month logs for (default: 1 = current month only).")
        int months;

        @Option(names = "--since-hours", defaultValue = "4380",
                description = "Event log look-back window in hours (default: 4380 = ~6 months).")
        int sinceHours;

        @Override
        public void run() {
            ToolRegistry reg = registry();
            Notifier notifier = consoleNotifier();

            System.out.println("=== rebuild: bootstrapping TODO ===");
            Map<String, Object> args = common.toArgs();
            args.put("bootstrap", true);
            invoke(reg, "create_todo", args, notifier);

            System.out.println("\n=== rebuild: building ROLLOUT.md ===");
            Map<String, Object> rolloutArgs = common.toArgs();
            rolloutArgs.put("bootstrap", true);
            invoke(reg, "update_rollout", rolloutArgs, notifier);

            System.out.println("\n=== rebuild: saving event log ===");
            Map<String, Object> eventsArgs = common.toArgs();
            eventsArgs.put("since_hours", sinceHours);
            invoke(reg, "save_events", eventsArgs, notifier);

            // week logs: one per ISO week in the lookback period (months * ~4.33 weeks)
            java.time.LocalDate today = java.time.LocalDate.now();
            java.time.LocalDate earliest = today.minusMonths(months);
            java.time.temporal.WeekFields wf = java.time.temporal.WeekFields.ISO;
            java.time.LocalDate cursor = earliest.with(java.time.DayOfWeek.MONDAY);
            while (!cursor.isAfter(today)) {
                int y = cursor.get(wf.weekBasedYear());
                int w = cursor.get(wf.weekOfWeekBasedYear());
                String weekId = String.format("%d-W%02d", y, w);
                System.out.println("\n=== rebuild: week " + weekId + " ===");
                Map<String, Object> weekArgs = common.toArgs();
                weekArgs.put("save", true);
                weekArgs.put("week", weekId);
                invoke(reg, "week_view", weekArgs, notifier);
                cursor = cursor.plusWeeks(1);
            }

            // month logs: current month first, then going back
            java.time.YearMonth ym = java.time.YearMonth.now();
            for (int i = 0; i < months; i++) {
                java.time.YearMonth target = ym.minusMonths(i);
                System.out.println("\n=== rebuild: month log " + target + " ===");
                Map<String, Object> monthArgs = common.toArgs();
                monthArgs.put("save", true);
                monthArgs.put("month", target.toString());
                invoke(reg, "month_log", monthArgs, notifier);
            }
        }
    }

    // ── daily ────────────────────────────────────────────────────────────────

    @Command(name = "daily", mixinStandardHelpOptions = true,
            description = "Generate today's TODO file (create_todo). "
                    + "Fetches events since the last mark and carries forward unchecked items.")
    static final class Daily implements Runnable {

        @Mixin CommonOptions common;

        @Option(names = "--bootstrap",
                description = "Rebuild from full current state, ignoring the mark.")
        boolean bootstrap;

        @Override
        public void run() {
            Map<String, Object> args = common.toArgs();
            if (bootstrap) args.put("bootstrap", true);
            invoke(registry(), "create_todo", args, consoleNotifier());
        }
    }

    // ── week ─────────────────────────────────────────────────────────────────

    @Command(name = "week", mixinStandardHelpOptions = true,
            description = "Weekly retrospective: what is done and what is pending (week_view).")
    static final class Week implements Runnable {

        @Mixin CommonOptions common;

        @Option(names = "--save",
                description = "Write WEEK_YYYY-WNN.md to the output directory.")
        boolean save;

        @Option(names = "--week",
                description = "Specific ISO week (YYYY-WNN, e.g. 2026-W48). Overrides --since-days.")
        String week;

        @Option(names = "--since-days", defaultValue = "7",
                description = "Look-back window in days when no --week is given (default: 7).")
        int sinceDays;

        @Override
        public void run() {
            Map<String, Object> args = common.toArgs();
            if (save) args.put("save", true);
            if (week != null) args.put("week", week);
            else args.put("since_days", sinceDays);
            invoke(registry(), "week_view", args, consoleNotifier());
        }
    }

    // ── month ─────────────────────────────────────────────────────────────────

    @Command(name = "month", mixinStandardHelpOptions = true,
            description = "Monthly evidence log: PRs, commits, Jira issues worked on (month_log).")
    static final class Month implements Runnable {

        @Mixin CommonOptions common;

        @Option(names = "--save",
                description = "Write MONTH_YYYY-MM.md to the output directory.")
        boolean save;

        @Option(names = "--month",
                description = "Month to report in YYYY-MM format (default: current month).")
        String month;

        @Override
        public void run() {
            Map<String, Object> args = common.toArgs();
            if (save)  args.put("save",  true);
            if (month != null) args.put("month", month);
            invoke(registry(), "month_log", args, consoleNotifier());
        }
    }

    // ── rollout ───────────────────────────────────────────────────────────────

    @Command(name = "rollout", mixinStandardHelpOptions = true,
            description = "Update ROLLOUT.md — one section per active work item (update_rollout).")
    static final class Rollout implements Runnable {

        @Mixin CommonOptions common;

        @Option(names = "--bootstrap",
                description = "Rebuild ROLLOUT.md from scratch, discarding existing manual notes.")
        boolean bootstrap;

        @Override
        public void run() {
            Map<String, Object> args = common.toArgs();
            if (bootstrap) args.put("bootstrap", true);
            invoke(registry(), "update_rollout", args, consoleNotifier());
        }
    }

    // ── events ────────────────────────────────────────────────────────────────

    @Command(name = "events", mixinStandardHelpOptions = true,
            description = "Append new Jira/GitHub/GitLab activity to the monthly event log (save_events).")
    static final class Events implements Runnable {

        @Mixin CommonOptions common;

        @Option(names = "--since-hours", defaultValue = "48",
                description = "Fallback window in hours when no mark is saved (default: 48).")
        int sinceHours;

        @Override
        public void run() {
            Map<String, Object> args = common.toArgs();
            args.put("since_hours", sinceHours);
            invoke(registry(), "save_events", args, consoleNotifier());
        }
    }

    // ── shared helpers ────────────────────────────────────────────────────────

    private static ToolRegistry registry() {
        ToolContext context = ToolContext.standard(CliMain.class.getClassLoader());
        ToolRegistry reg = ToolRegistry.load(CliMain.class.getClassLoader(), context, List.of(), List.of());
        reg.warnings().forEach(w -> System.err.println("[warn] " + w));
        return reg;
    }

    private static void invoke(ToolRegistry registry, String tool, Map<String, Object> args, Notifier notifier) {
        ToolRegistry.Result result = registry.call(tool, args, notifier);
        if (result.isError()) {
            System.err.println("[error] " + result.error());
            System.exit(1);
        }
        Object value = result.value();
        if (value instanceof Map<?, ?> m) {
            m.forEach((k, v) -> {
                if ("content".equals(k) || "digest".equals(k) || "preview".equals(k)) {
                    System.out.println("\n--- " + k + " ---");
                    System.out.println(v);
                } else {
                    System.out.println(k + ": " + v);
                }
            });
        } else if (value != null) {
            System.out.println(value);
        }
    }

    private static Notifier consoleNotifier() {
        return new Notifier() {
            @Override
            public void progress(double done, double total, String message) {
                if (message != null && !message.isBlank())
                    System.err.printf("  [%d/%d] %s%n", (int) done, (int) total, message);
            }

            @Override
            public void log(Level level, String message) {
                System.err.println("  [" + level.name().toLowerCase() + "] " + message);
            }
        };
    }
}
