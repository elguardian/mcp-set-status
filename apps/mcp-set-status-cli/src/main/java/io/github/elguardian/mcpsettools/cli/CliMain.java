package io.github.elguardian.mcpsettools.cli;

import io.github.elguardian.mcpsettools.tool.Notifier;
import io.github.elguardian.mcpsettools.tool.ToolArgs;
import io.github.elguardian.mcpsettools.tool.ToolContext;
import io.github.elguardian.mcpsettools.tool.ToolRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CLI entry point.
 *
 * <pre>
 *   mcp-set-status rebuild  [--dir DIR] [--dry-run] [--sources jira,github]
 *   mcp-set-status daily    [--dir DIR] [--dry-run] [--sources ...]
 *   mcp-set-status week     [--dir DIR] [--save]    [--sources ...]
 *   mcp-set-status month    [--dir DIR] [--save]    [--month YYYY-MM]
 *   mcp-set-status rollout  [--dir DIR] [--dry-run] [--bootstrap]
 *   mcp-set-status events   [--dir DIR] [--dry-run]
 * </pre>
 *
 * When {@code --dir} is given it is used as both the config directory
 * ({@code DIR/status.json}) and the output directory ({@code DIR/todos/}).
 * Default: {@code ~/.mcp-set-tools}.
 */
public final class CliMain {

    public static void main(String[] args) {
        if (args.length == 0 || "--help".equals(args[0]) || "-h".equals(args[0])) {
            printHelp();
            return;
        }

        String command = args[0];
        Map<String, Object> toolArgs = parseFlags(args, 1);

        ToolContext context = ToolContext.standard(CliMain.class.getClassLoader());
        ToolRegistry registry = ToolRegistry.load(CliMain.class.getClassLoader(), context, List.of(), List.of());
        registry.warnings().forEach(w -> System.err.println("[warn] " + w));

        Notifier notifier = new ConsoleNotifier();

        switch (command) {
            case "rebuild" -> rebuild(registry, toolArgs, notifier);
            case "daily"   -> run(registry, "create_todo",    toolArgs, notifier);
            case "week"    -> run(registry, "week_view",      toolArgs, notifier);
            case "month"   -> run(registry, "month_log",      toolArgs, notifier);
            case "rollout" -> run(registry, "update_rollout", toolArgs, notifier);
            case "events"  -> run(registry, "save_events",    toolArgs, notifier);
            default -> {
                System.err.println("Unknown command: " + command);
                printHelp();
                System.exit(1);
            }
        }
    }

    /**
     * rebuild = bootstrap create_todo + update_rollout + save_events in sequence.
     * --dir applies to all three. --dry-run previews without writing.
     */
    private static void rebuild(ToolRegistry registry, Map<String, Object> base, Notifier notifier) {
        System.out.println("=== rebuild: bootstrapping TODO ===");
        Map<String, Object> todoArgs = new LinkedHashMap<>(base);
        todoArgs.put("bootstrap", true);
        run(registry, "create_todo", todoArgs, notifier);

        System.out.println("\n=== rebuild: building ROLLOUT.md ===");
        Map<String, Object> rolloutArgs = new LinkedHashMap<>(base);
        rolloutArgs.put("bootstrap", true);
        run(registry, "update_rollout", rolloutArgs, notifier);

        System.out.println("\n=== rebuild: saving event log ===");
        run(registry, "save_events", new LinkedHashMap<>(base), notifier);
    }

    private static void run(ToolRegistry registry, String tool, Map<String, Object> args, Notifier notifier) {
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

    /**
     * Parse flags from args starting at {@code from}.
     * --dir DIR           → adds config=DIR/status.json and todo_dir=DIR/todos and journal_dir=DIR/todos
     * --dry-run           → dry_run=true
     * --save              → save=true
     * --bootstrap         → bootstrap=true
     * --sources a,b       → sources=[a,b]
     * --month YYYY-MM     → month=YYYY-MM
     * --since-days N      → since_days=N
     */
    private static Map<String, Object> parseFlags(String[] args, int from) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = from; i < args.length; i++) {
            switch (args[i]) {
                case "--dir" -> {
                    String dir = args[++i].replace("~", System.getProperty("user.home"));
                    m.put("config",      dir + "/status.json");
                    m.put("todo_dir",    dir + "/todos");
                    m.put("journal_dir", dir + "/todos");
                }
                case "--dry-run"   -> m.put("dry_run",    true);
                case "--save"      -> m.put("save",        true);
                case "--bootstrap" -> m.put("bootstrap",   true);
                case "--sources"   -> m.put("sources",     List.of(args[++i].split(",")));
                case "--month"     -> m.put("month",       args[++i]);
                case "--since-days"-> m.put("since_days",  Integer.parseInt(args[++i]));
                default -> System.err.println("[warn] unknown flag: " + args[i]);
            }
        }
        return m;
    }

    private static void printHelp() {
        System.out.println("""
                mcp-set-status <command> [options]

                Commands:
                  rebuild   Bootstrap TODO + ROLLOUT.md + event log from scratch
                  daily     Generate today's TODO file (create_todo)
                  week      Weekly retrospective (week_view)
                  month     Monthly evidence log (month_log)
                  rollout   Update ROLLOUT.md (update_rollout)
                  events    Append event log (save_events)

                Options:
                  --dir DIR        Base directory for config and output files
                                   (default: ~/.mcp-set-tools)
                                   Config read from DIR/status.json
                                   Files written to  DIR/todos/
                  --dry-run        Preview without writing or advancing marks
                  --save           Write output file (week, month)
                  --bootstrap      Rebuild from full current state
                  --sources a,b    Restrict to: jira, github, gitlab
                  --month YYYY-MM  Month for month command
                  --since-days N   Look-back window for week command
                """);
    }

    /** Prints progress and log messages to stderr so stdout stays clean for piping. */
    static final class ConsoleNotifier implements Notifier {

        @Override
        public void progress(double done, double total, String message) {
            if (message != null && !message.isBlank()) {
                System.err.printf("  [%d/%d] %s%n", (int) done, (int) total, message);
            }
        }

        @Override
        public void log(Level level, String message) {
            System.err.println("  [" + level.name().toLowerCase() + "] " + message);
        }
    }
}
