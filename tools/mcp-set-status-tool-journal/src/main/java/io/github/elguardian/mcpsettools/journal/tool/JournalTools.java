package io.github.elguardian.mcpsettools.journal.tool;

import io.github.elguardian.mcpsettools.commons.json.Json;
import io.github.elguardian.mcpsettools.status.tool.StatusConfig;
import io.github.elguardian.mcpsettools.status.tool.StatusSources;
import io.github.elguardian.mcpsettools.status.tool.ItemEvents;
import io.github.elguardian.mcpsettools.status.tool.Event;
import io.github.elguardian.mcpsettools.tool.Schema;
import io.github.elguardian.mcpsettools.tool.Tool;
import io.github.elguardian.mcpsettools.tool.ToolArgs;
import io.github.elguardian.mcpsettools.tool.ToolException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

final class JournalTools {

    List<Tool> tools() {
        return List.of(saveEvents(), updateRollout(), workContext());
    }

    // ── save_events ──────────────────────────────────────────────────────────

    private Tool saveEvents() {
        return new Tool("save_events",
                "Append new activity events to the monthly event log",
                """
                Fetches events that occurred since the last save_events run from all configured \
                sources (Jira, GitHub, GitLab), and appends them as dated entries to \
                EVENTS_YYYY-MM.md under {journal_dir}/{year}/{month}/. \
                Advances the save mark independently of create_todo's mark. \
                Use dry_run=true to preview without writing.""", false,
                Schema.object()
                        .strings("sources", "Restrict to: jira, github, gitlab", false)
                        .string("config", "Config file (default ~/.mcp-set-tools/status.json)", false)
                        .string("journal_dir", "Override base directory for event log files", false)
                        .bool("dry_run", "Preview without writing or advancing mark", false)
                        .integer("since_hours", "Fallback window when no mark is saved", 48)
                        .build(),
                args -> {
                    StatusConfig config = loadConfig(args);
                    Path base = journalBase(args, config);
                    JournalState state = JournalState.load(JournalState.defaultFile(config));
                    Instant now = Instant.now();
                    Instant from = state.eventsMark != null ? state.eventsMark
                            : now.minusSeconds(args.integer("since_hours", 48) * 3600L);

                    Set<String> kinds = filterKinds(args);
                    List<StatusConfig.Instance> instances = config.instances.stream()
                            .filter(i -> kinds.contains(i.kind())).toList();
                    if (instances.isEmpty()) throw noInstances(config);

                    Map<String, String> sources = new LinkedHashMap<>();
                    args.progress(0, 2, "fetching events since " + age(from));
                    List<ItemEvents> items = fetchAll(instances, from, now, 200, sources, args);
                    args.progress(1, 2, "building event log entries");

                    List<String> lines = buildEventLines(items, now);

                    if (!args.bool("dry_run", false) && !lines.isEmpty()) {
                        YearMonth ym = YearMonth.now(ZoneId.systemDefault());
                        Path file = base.resolve(String.valueOf(ym.getYear()))
                                .resolve(String.format("%02d", ym.getMonthValue()))
                                .resolve("EVENTS_" + ym + ".md");
                        Files.createDirectories(file.getParent());
                        boolean exists = Files.isRegularFile(file);
                        Files.writeString(file, (exists ? "\n" : "# Event Log — " + ym + "\n\n")
                                + String.join("\n", lines) + "\n",
                                exists ? StandardOpenOption.APPEND : StandardOpenOption.CREATE);
                        state.saveEventsMark(now);
                    }

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("since", from.toString());
                    m.put("until", now.toString());
                    m.put("events_saved", lines.size());
                    m.put("sources", sources);
                    if (args.bool("dry_run", false)) m.put("preview", String.join("\n", lines));
                    return m;
                });
    }

    // ── update_rollout ───────────────────────────────────────────────────────

    private Tool updateRollout() {
        return new Tool("update_rollout",
                "Maintain ROLLOUT.md — one section per active work item",
                """
                Fetches currently open Jira issues and GitHub pull requests, then updates \
                ROLLOUT.md in {journal_dir} with one section per item. \
                New items are added, closed items marked done, existing items' \
                status lines refreshed. Manual notes written under each item are preserved. \
                Use bootstrap=true to rebuild from scratch.""", false,
                Schema.object()
                        .strings("sources", "Restrict to: jira, github, gitlab", false)
                        .string("config", "Config file", false)
                        .string("journal_dir", "Override base directory", false)
                        .bool("bootstrap", "Rebuild ROLLOUT.md from scratch (discards manual notes)", false)
                        .bool("dry_run", "Preview without writing", false)
                        .build(),
                args -> {
                    StatusConfig config = loadConfig(args);
                    Path base = journalBase(args, config);
                    Path rolloutFile = base.resolve("ROLLOUT.md");

                    Set<String> kinds = filterKinds(args);
                    List<StatusConfig.Instance> instances = config.instances.stream()
                            .filter(i -> kinds.contains(i.kind())).toList();
                    if (instances.isEmpty()) throw noInstances(config);

                    Map<String, String> sources = new LinkedHashMap<>();
                    Instant now = Instant.now();
                    args.progress(0, 2, "fetching current open items");
                    List<ItemEvents> items = fetchCurrentState(instances, now, 100, sources, args);
                    args.progress(1, 2, "building ROLLOUT.md");

                    // load existing sections to preserve manual notes
                    Map<String, String> existingNotes = new LinkedHashMap<>();
                    if (!args.bool("bootstrap", false) && Files.isRegularFile(rolloutFile)) {
                        existingNotes = RolloutParser.parseNotes(Files.readString(rolloutFile));
                    }

                    String content = buildRollout(items, existingNotes, sources, now);

                    if (!args.bool("dry_run", false)) {
                        Files.createDirectories(base);
                        Files.writeString(rolloutFile, content);
                    }

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("file", args.bool("dry_run", false) ? "(dry run)" : rolloutFile.toString());
                    m.put("active_items", items.stream().filter(i -> !i.closed()).count());
                    m.put("closed_items", items.stream().filter(ItemEvents::closed).count());
                    m.put("sources", sources);
                    if (args.bool("dry_run", false)) m.put("content", content);
                    return m;
                });
    }

    // ── work_context ─────────────────────────────────────────────────────────

    private Tool workContext() {
        return new Tool("work_context",
                "Link a git branch to a Jira issue and record active work",
                """
                Records or queries your active work context: which Jira issue a git branch \
                belongs to, when you started, and optional notes. \
                Stored in {journal_dir}/work-contexts.json. \
                Call without jira_key to list current contexts. \
                Pass jira_key (and optionally repo and branch) to register or update one. \
                Pass clear=true with a jira_key to remove an entry.""", false,
                Schema.object()
                        .string("jira_key", "Jira issue key (e.g. JBEAP-30388) — omit to list all", false)
                        .string("repo", "Path to the git repository (default: current working directory)", false)
                        .string("branch", "Branch name (default: auto-detected from repo)", false)
                        .string("notes", "Free-text notes for this work context", false)
                        .bool("clear", "Remove the entry for jira_key", false)
                        .string("journal_dir", "Override base directory", false)
                        .string("config", "Config file", false)
                        .build(),
                args -> {
                    StatusConfig config = loadConfig(args);
                    Path base = journalBase(args, config);
                    Path ctxFile = base.resolve("work-contexts.json");
                    WorkContextStore store = WorkContextStore.load(ctxFile);

                    if (!args.has("jira_key")) {
                        // list mode
                        List<Map<String, Object>> all = store.list();
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("contexts", all);
                        m.put("count", all.size());
                        return m;
                    }

                    String key = args.require("jira_key").toUpperCase().strip();

                    if (args.bool("clear", false)) {
                        boolean removed = store.remove(key);
                        store.save(ctxFile);
                        return Map.of("key", key, "action", removed ? "removed" : "not found");
                    }

                    // detect branch from repo if not supplied
                    String branch = args.has("branch") ? args.require("branch")
                            : detectBranch(args.has("repo") ? ToolArgs.path(args.require("repo"))
                                    : Path.of(System.getProperty("user.dir")));

                    String repo = args.has("repo") ? args.require("repo")
                            : System.getProperty("user.dir");
                    String notes = args.has("notes") ? args.require("notes") : null;

                    store.upsert(key, repo, branch, notes);
                    Files.createDirectories(base);
                    store.save(ctxFile);

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("key", key);
                    m.put("repo", repo);
                    m.put("branch", branch);
                    m.put("action", "saved");
                    return m;
                });
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static StatusConfig loadConfig(ToolArgs args) throws IOException {
        Path configFile = args.has("config") ? ToolArgs.path(args.require("config"))
                : StatusConfig.defaultFile();
        try {
            return StatusConfig.load(configFile);
        } catch (IOException e) {
            throw new ToolException("Cannot read " + configFile + ": " + e.getMessage());
        }
    }

    private static Path journalBase(ToolArgs args, StatusConfig config) {
        if (args.has("journal_dir")) return ToolArgs.path(args.require("journal_dir"));
        // default: same dir as todo files
        return config.todoDir != null ? config.todoDir : StatusConfig.defaultTodoDir();
    }

    private static Set<String> filterKinds(ToolArgs args) {
        return args.has("sources") ? Set.copyOf(args.strings("sources"))
                : Set.of("jira", "github", "gitlab");
    }

    private static ToolException noInstances(StatusConfig config) {
        return new ToolException("Nothing configured: write " + config.file);
    }

    private static List<ItemEvents> fetchAll(List<StatusConfig.Instance> instances,
            Instant from, Instant to, int max, Map<String, String> sources, ToolArgs args) {
        Map<String, CompletableFuture<List<ItemEvents>>> futures = new LinkedHashMap<>();
        for (StatusConfig.Instance i : instances) {
            futures.put(i.kind() + " " + i.name(), CompletableFuture.supplyAsync(() -> {
                try {
                    return StatusSources.fetch(i, from, to, max);
                } catch (Exception e) {
                    throw new java.util.concurrent.CompletionException(e);
                }
            }));
        }
        return collectFutures(futures, sources, args);
    }

    private static List<ItemEvents> fetchCurrentState(List<StatusConfig.Instance> instances,
            Instant now, int max, Map<String, String> sources, ToolArgs args) {
        Map<String, CompletableFuture<List<ItemEvents>>> futures = new LinkedHashMap<>();
        for (StatusConfig.Instance i : instances) {
            futures.put(i.kind() + " " + i.name(), CompletableFuture.supplyAsync(() -> {
                try {
                    return StatusSources.fetchCurrentState(i, now, max);
                } catch (Exception e) {
                    throw new java.util.concurrent.CompletionException(e);
                }
            }));
        }
        return collectFutures(futures, sources, args);
    }

    private static List<ItemEvents> collectFutures(Map<String, CompletableFuture<List<ItemEvents>>> futures,
            Map<String, String> sources, ToolArgs args) {
        List<ItemEvents> items = new ArrayList<>();
        int answered = 0;
        for (Map.Entry<String, CompletableFuture<List<ItemEvents>>> e : futures.entrySet()) {
            args.progress(answered++, futures.size(), "reading " + e.getKey());
            try {
                List<ItemEvents> got = e.getValue().get(90, TimeUnit.SECONDS);
                sources.put(e.getKey(), "ok, " + got.size() + " item(s)");
                items.addAll(got);
            } catch (java.util.concurrent.ExecutionException ex) {
                Throwable c = ex.getCause() instanceof java.util.concurrent.CompletionException ce
                        && ce.getCause() != null ? ce.getCause() : ex.getCause();
                sources.put(e.getKey(), "error: " + (c != null ? c.getMessage() : ex.getMessage()));
            } catch (java.util.concurrent.TimeoutException ex) {
                sources.put(e.getKey(), "error: no answer within 90s");
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                sources.put(e.getKey(), "error: interrupted");
            }
        }
        return items;
    }

    private static List<String> buildEventLines(List<ItemEvents> items, Instant now) {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
                .withZone(ZoneId.systemDefault());
        List<String> lines = new ArrayList<>();
        for (ItemEvents item : items) {
            for (Event event : item.events()) {
                String ts = event.at() != null ? fmt.format(event.at()) : fmt.format(now);
                lines.add(String.format("- %s | %s | **%s** %s — %s%s",
                        ts,
                        item.source() + " " + item.instance(),
                        event.kind(),
                        event.byMe() ? "(me)" : "by " + nvl(event.actor()),
                        "[" + item.id() + "](" + item.url() + ") " + item.title(),
                        event.summary() != null ? " — " + event.summary() : ""));
            }
        }
        return lines;
    }

    private static String buildRollout(List<ItemEvents> items, Map<String, String> existingNotes,
            Map<String, String> sources, Instant now) {
        DateTimeFormatter dateFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd")
                .withZone(ZoneId.systemDefault());
        StringBuilder sb = new StringBuilder();
        sb.append("# Rollout Journal\n\n");
        sb.append("*Last updated: ").append(dateFmt.format(now)).append("*\n\n");
        sb.append("Sources: ").append(sources.keySet().stream()
                .reduce((a, b) -> a + ", " + b).orElse("none")).append("\n\n");

        List<ItemEvents> open = items.stream().filter(i -> !i.closed()).toList();
        List<ItemEvents> closed = items.stream().filter(ItemEvents::closed).toList();

        if (!open.isEmpty()) {
            sb.append("## Active (").append(open.size()).append(")\n\n");
            for (ItemEvents item : open) {
                appendSection(sb, item, existingNotes.get(item.id()), dateFmt);
            }
        }

        if (!closed.isEmpty()) {
            sb.append("## Done (").append(closed.size()).append(")\n\n");
            for (ItemEvents item : closed) {
                sb.append("- ~~[").append(item.id()).append("](").append(item.url()).append(") ")
                  .append(item.title()).append("~~ — ").append(item.state()).append("\n");
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    private static void appendSection(StringBuilder sb, ItemEvents item, String existingNote,
            DateTimeFormatter dateFmt) {
        sb.append("### [").append(item.id()).append("](").append(item.url()).append(") ")
          .append(item.title()).append("\n\n");
        sb.append("**State**: ").append(item.state());
        if (!item.events().isEmpty()) {
            Event last = item.events().get(item.events().size() - 1);
            if (last.at() != null) sb.append(" · **Last activity**: ").append(dateFmt.format(last.at()));
        }
        sb.append("\n\n");
        if (existingNote != null && !existingNote.isBlank()) {
            sb.append(existingNote.strip()).append("\n\n");
        } else {
            sb.append("*Status*: \n\n*Next*: \n\n*Blockers*: none\n\n");
        }
        sb.append("---\n\n");
    }

    private static String detectBranch(Path repo) {
        try {
            Path head = repo.resolve(".git/HEAD");
            if (!Files.isRegularFile(head)) return "unknown";
            String headContent = Files.readString(head).strip();
            if (headContent.startsWith("ref: refs/heads/")) {
                return headContent.substring("ref: refs/heads/".length());
            }
            return headContent.length() > 7 ? headContent.substring(0, 7) : headContent;
        } catch (IOException e) {
            return "unknown";
        }
    }

    private static String nvl(String s) {
        return s != null ? s : "?";
    }

    private static String age(Instant from) {
        long secs = Instant.now().getEpochSecond() - from.getEpochSecond();
        if (secs < 3600) return (secs / 60) + "m";
        if (secs < 86400) return (secs / 3600) + "h";
        return (secs / 86400) + "d";
    }
}
