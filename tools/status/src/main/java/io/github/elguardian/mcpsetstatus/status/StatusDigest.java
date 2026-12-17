package io.github.elguardian.mcpsetstatus.status;

import io.github.elguardian.mcpsetstatus.connectors.Event;
import io.github.elguardian.mcpsetstatus.connectors.EventKind;
import io.github.elguardian.mcpsetstatus.connectors.ItemEvents;
import io.github.elguardian.mcpsetstatus.connectors.ItemState;
import io.github.elguardian.mcpsetstatus.connectors.ItemStateResolver;
import io.github.elguardian.mcpsetstatus.connectors.Contributions;
import io.github.elguardian.mcpsetstatus.connectors.RepoCommits;
import io.github.elguardian.mcpsetstatus.connectors.ConnectorJson;

import io.github.elguardian.mcpsetstatus.doc.Block;



import io.github.elguardian.mcpsetstatus.doc.DocBuilder;
import io.github.elguardian.mcpsetstatus.doc.DocFormats;
import io.github.elguardian.mcpsetstatus.doc.Document;
import io.github.elguardian.mcpsetstatus.doc.Item;
import io.github.elguardian.mcpsetstatus.doc.markdown.MdItem;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/** Builds markdown documents from status data using MdDoc. No file I/O, no HTTP calls. */
final class StatusDigest {

    enum Classification { ACTION, FYI }

    private StatusDigest() {}

    // ── classify ─────────────────────────────────────────────────────────────

    static Classification classifyItem(ItemEvents item) {
        for (Event e : item.events()) {
            if (e.kind() == EventKind.REVIEW_REQUEST && !e.byMe()) return Classification.ACTION;
            if ((e.kind() == EventKind.COMMENT || e.kind() == EventKind.INLINE_COMMENT) && !e.byMe()) return Classification.ACTION;
            if (e.kind() == EventKind.CI_UPDATE && "failure".equals(e.extra().get("ci_state"))) return Classification.ACTION;
            if (e.kind() == EventKind.STATE_CHANGE && !e.byMe()) return Classification.ACTION;
            if (e.kind() == EventKind.REVIEW && "changes_requested".equals(e.extra().get("review_state"))) return Classification.ACTION;
        }
        return Classification.FYI;
    }

    // ── daily TODO ───────────────────────────────────────────────────────────

    static String todoMarkdown(List<ItemEvents> newItems, List<String> carryForward,
            List<String> myTasks, Map<String, String> sources, Instant from, Instant to) {
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        DocBuilder doc = DocFormats.markdown().h1("TODO " + today);

        doc.h2("Carry-forward");
        if (carryForward.isEmpty()) {
            doc.para(p -> p.italic("Nothing carried forward."));
        } else {
            doc.taskList(list -> carryForward.forEach(line -> list.unchecked(line)));
        }

        doc.h2("My tasks");
        if (myTasks.isEmpty()) {
            doc.para(p -> p.raw("*No manual tasks. Use `add_task` to add one.*"));
        } else {
            doc.taskList(list -> myTasks.forEach(line -> list.unchecked(line)));
        }

        doc.h2("New · " + formatInstant(from) + " → " + formatInstant(to));
        Map<String, List<ItemEvents>> actionBySource = new LinkedHashMap<>();
        List<ItemEvents> fyi = new ArrayList<>();
        for (ItemEvents item : newItems) {
            if (item.closed()) {
                fyi.add(item);
            } else if (classifyItem(item) == Classification.ACTION) {
                actionBySource.computeIfAbsent(
                        capitalize(item.source()) + " — " + item.instance(),
                        k -> new ArrayList<>()).add(item);
            } else {
                fyi.add(item);
            }
        }
        if (actionBySource.isEmpty()) {
            doc.para(p -> p.italic("No new action items."));
        } else {
            actionBySource.forEach((header, items) -> {
                doc.h3(header);
                doc.taskList(list -> items.forEach(item -> addEventItem(list, item, 5)));
            });
        }

        doc.h2("FYI (no action needed)");
        if (fyi.isEmpty()) {
            doc.para(p -> p.italic("Nothing."));
        } else {
            doc.list(list -> fyi.forEach(item -> addEventItem(list, item, 3)));
        }

        doc.rule();
        doc.para(p -> p.raw("*Window: " + formatInstant(from) + " → " + formatInstant(to) + "*  \n"
                + "*Sources: " + formatSources(sources) + "*"));
        try { return DocFormats.markdownWriter().render(doc.build()); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    // ── bootstrap ────────────────────────────────────────────────────────────

    static String bootstrapMarkdown(List<ItemEvents> items, Map<String, String> sources, Instant now) {
        LocalDate today = LocalDate.now(ZoneId.systemDefault());
        DocBuilder doc = DocFormats.markdown().h1("TODO " + today + " (Bootstrap)");
        doc.quote(q -> q.line(b -> b
                .text("First run — all currently open items. Check off what is done, then run ")
                .code("create_todo").text(" daily.")));

        Map<String, List<ItemEvents>> bySource = new LinkedHashMap<>();
        for (ItemEvents item : items) {
            bySource.computeIfAbsent(capitalize(item.source()) + " — " + item.instance(),
                    k -> new ArrayList<>()).add(item);
        }

        doc.h2("Currently open (" + items.size() + ")");
        if (items.isEmpty()) {
            doc.para(p -> p.italic("Nothing open."));
        } else {
            bySource.forEach((header, sourceItems) -> {
                doc.h3(header);
                doc.taskList(list -> sourceItems.forEach(item -> addEventItem(list, item, 3)));
            });
        }

        doc.rule();
        doc.para(p -> p.raw("*Bootstrap: " + today + "*  \n*Sources: " + formatSources(sources) + "*"));
        try { return DocFormats.markdownWriter().render(doc.build()); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    // ── weekly journal ───────────────────────────────────────────────────────

    static String weekMarkdown(List<ItemEvents> items, Map<String, String> sources,
            Instant from, Instant to) {
        return weekMarkdown(items, sources, from, to, ItemEvents::closed);
    }

    static String weekMarkdown(List<ItemEvents> items, Map<String, String> sources,
            Instant from, Instant to, java.util.function.Predicate<ItemEvents> isDone) {
        LocalDate fromDate = LocalDate.ofInstant(from, ZoneId.systemDefault());
        LocalDate toDate = LocalDate.ofInstant(to, ZoneId.systemDefault());
        DocBuilder doc = DocFormats.asciidoc().h1("Weekly journal — " + fromDate + " to " + toDate);

        // Week = things I did: only items where I had at least one action
        List<ItemEvents> myItems = items.stream()
                .filter(item -> item.events().stream().anyMatch(Event::byMe))
                .toList();
        List<ItemEvents> done = myItems.stream().filter(isDone).toList();
        List<ItemEvents> open = myItems.stream().filter(isDone.negate()).toList();

        doc.h2("Done (" + done.size() + ")");
        if (done.isEmpty()) {
            doc.para(p -> p.italic("Nothing completed this week."));
        } else {
            doc.taskList(list -> done.forEach(item -> {
                String stateLabel = ItemStateResolver.stateAt(item, to).displayName();
                List<Event> mine = item.events().stream().filter(Event::byMe).limit(3).toList();
                list.checked(mi -> {
                    mi.link(item.url(), item.id()).text(" " + safe(item.title()) + " — " + stateLabel);
                    if (!mine.isEmpty()) mi.quote(q -> addEventLines(q, mine));
                });
            }));
        }

        doc.h2("In progress (" + open.size() + ")");
        if (open.isEmpty()) {
            doc.para(p -> p.italic("Nothing in progress this week."));
        } else {
            doc.taskList(list -> open.forEach(item -> {
                String stateLabel = ItemStateResolver.stateAt(item, to).displayName();
                List<Event> mine = item.events().stream().filter(Event::byMe).limit(2).toList();
                list.unchecked(mi -> {
                    mi.link(item.url(), item.id()).text(" " + safe(item.title()) + " — " + stateLabel);
                    if (!mine.isEmpty()) mi.quote(q -> addEventLines(q, mine));
                });
            }));
        }

        doc.h2("My activity by day");
        Map<LocalDate, Long> byDay = new LinkedHashMap<>();
        for (ItemEvents item : myItems) {
            for (Event e : item.events()) {
                if (!e.byMe() || e.at() == null) continue;
                LocalDate d = LocalDate.ofInstant(e.at(), ZoneId.systemDefault());
                byDay.merge(d, 1L, Long::sum);
            }
        }
        if (!byDay.isEmpty()) {
            StringBuilder table = new StringBuilder("|===\n| Day | Actions\n\n");
            byDay.entrySet().stream().sorted(Map.Entry.<LocalDate, Long>comparingByKey().reversed())
                    .forEach(e -> table.append("| ").append(e.getKey())
                            .append(" | ").append(e.getValue()).append("\n"));
            table.append("|===\n");
            doc.raw(table.toString());
        }

        doc.rule();
        doc.para(p -> p.raw("_Window: " + fromDate + " → " + toDate + "_ +\n_Sources: " + formatSources(sources) + "_"));
        try { return DocFormats.asciidocWriter().render(doc.build()); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    // ── monthly log ──────────────────────────────────────────────────────────

    static String monthMarkdown(Contributions githubContribs,
            List<ItemEvents> jiraItems, List<ItemEvents> gitlabItems,
            Map<String, String> sources, YearMonth month) {
        String title = month.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH) + " " + month.getYear();
        DocBuilder doc = DocFormats.asciidoc().h1("Monthly work log — " + title);

        int totalPrs = 0, totalReviews = 0, totalCommits = 0, totalJiraIssues = 0, totalJiraComments = 0;

        if (githubContribs != null) {
            List<?> prs = githubContribs.prs();
            doc.h2("Pull requests I opened (" + prs.size() + ")");
            if (!prs.isEmpty()) {
                doc.list(list -> prs.forEach(pr -> {
                    Object pullRequest = ConnectorJson.at(pr, "pullRequest");
                    String repo = ConnectorJson.str(pullRequest, "repository", "nameWithOwner");
                    String num = ConnectorJson.str(pullRequest, "number");
                    String prTitle = ConnectorJson.str(pullRequest, "title");
                    String url = ConnectorJson.str(pullRequest, "url");
                    String state = ConnectorJson.str(pullRequest, "state");
                    list.item(i -> i.link(url, repo + "#" + num)
                            .text(" " + safe(prTitle) + " — " + (state != null ? state.toLowerCase() : "?")));
                }));
            }
            totalPrs = prs.size();

            List<?> reviews = githubContribs.reviews();
            doc.h2("Code reviews I gave (" + reviews.size() + ")");
            if (!reviews.isEmpty()) {
                doc.list(list -> reviews.forEach(rv -> {
                    Object pullRequest = ConnectorJson.at(rv, "pullRequest");
                    Object review = ConnectorJson.at(rv, "pullRequestReview");
                    String repo = ConnectorJson.str(pullRequest, "repository", "nameWithOwner");
                    String num = ConnectorJson.str(pullRequest, "number");
                    String prTitle = ConnectorJson.str(pullRequest, "title");
                    String url = ConnectorJson.str(pullRequest, "url");
                    String reviewUrl = ConnectorJson.str(review, "url");
                    String state = ConnectorJson.str(review, "state");
                    String body = ConnectorJson.excerpt(ConnectorJson.str(review, "body"));
                    StringBuilder detail = new StringBuilder(state != null ? state.toLowerCase() : "reviewed");
                    if (body != null && !body.isBlank()) detail.append(" — ").append(body);
                    if (reviewUrl != null) detail.append(" → [link](").append(reviewUrl).append(")");
                    String detailStr = detail.toString();
                    list.item(i -> i.link(url, repo + "#" + num).text(" " + safe(prTitle))
                            .quote(q -> q.line(detailStr)));
                }));
            }
            totalReviews = reviews.size();

            List<RepoCommits> commits = githubContribs.commits();
            int total = commits.stream().mapToInt(RepoCommits::count).sum();
            doc.h2("Commits (" + total + " across " + commits.size() + " repositories)");
            if (!commits.isEmpty()) {
                doc.list(list -> commits.forEach(rc -> {
                    // Repository header
                    list.item(i -> i.bold(rc.repo()).text(" — " + rc.count() + " commits"));
                    // Each contribution entry (may group multiple commits per day)
                    rc.commits().forEach(c -> list.item(i -> {
                        String label = c.message() != null ? c.message() : "commits";
                        String dateStr = c.date() != null
                                ? c.date().atZone(java.time.ZoneId.systemDefault())
                                        .toLocalDate().toString() + " — "
                                : "";
                        if (c.url() != null) i.text(dateStr).link(c.url(), label);
                        else i.text(dateStr + label);
                    }));
                }));
            }
            totalCommits = total;
        }

        if (!jiraItems.isEmpty()) {
            doc.h2("Jira issues I worked on (" + jiraItems.size() + ")");
            doc.list(list -> jiraItems.forEach(item -> {
                List<Event> myComments = item.events().stream()
                        .filter(e -> e.byMe() && e.kind() == EventKind.COMMENT).toList();
                List<Event> stateChanges = item.events().stream()
                        .filter(e -> e.kind() == EventKind.STATE_CHANGE).toList();
                List<Event> all = new ArrayList<>(myComments);
                all.addAll(stateChanges);
                final List<Event> allEvents = all;
                list.item(mi -> {
                    mi.link(item.url(), item.id()).text(" " + safe(item.title()) + " — " + safe(item.state().displayName()));
                    if (!allEvents.isEmpty()) mi.quote(q -> addEventLines(q, allEvents));
                });
            }));
            totalJiraIssues = jiraItems.size();
            totalJiraComments += jiraItems.stream()
                    .mapToInt(i -> (int) i.events().stream()
                            .filter(e -> e.byMe() && e.kind() == EventKind.COMMENT).count())
                    .sum();
        }

        if (!gitlabItems.isEmpty()) {
            doc.h2("GitLab merge requests I worked on (" + gitlabItems.size() + ")");
            doc.list(list -> gitlabItems.forEach(item ->
                    list.item(i -> i.link(item.url(), item.id())
                            .text(" " + safe(item.title()) + " — " + safe(item.state().displayName())))));
        }

        final int fPrs = totalPrs, fReviews = totalReviews, fCommits = totalCommits,
                fJiraIssues = totalJiraIssues, fJiraComments = totalJiraComments;
        doc.rule();
        doc.para(p -> p.raw("*Period: " + month.atDay(1) + " → " + month.atEndOfMonth() + "*  \n"
                + "*Total: " + fPrs + " PRs opened · " + fReviews + " reviews given · "
                + fCommits + " commits · " + fJiraIssues + " Jira issues · "
                + fJiraComments + " Jira comments*  \n"
                + "*Sources: " + formatSources(sources) + "*"));
        try { return DocFormats.asciidocWriter().render(doc.build()); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    // ── add_task helpers ──────────────────────────────────────────────────────

    static String minimalTodoFile(LocalDate today, String task) throws java.io.IOException {
        try { return DocFormats.markdownWriter().render(
                DocFormats.markdown().h1("TODO " + today).h2("My tasks")
                        .taskList(list -> list.unchecked(task)).build()); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    static String insertTask(String content, String task) throws java.io.IOException {
        io.github.elguardian.mcpsetstatus.doc.markdown.MarkdownDocument mdDoc =
                (io.github.elguardian.mcpsetstatus.doc.markdown.MarkdownDocument) DocFormats.markdownParser().parse(content);
        mdDoc.mdDoc.section("My tasks")
                .orElseGet(() -> mdDoc.mdDoc.insertSectionBefore(2, "My tasks", "New", "FYI"))
                .append(MdItem.unchecked(task));
        try { return DocFormats.markdownWriter().render(mdDoc); } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    // ── item helpers ──────────────────────────────────────────────────────────

    private static void addEventItem(io.github.elguardian.mcpsetstatus.doc.List list,
            ItemEvents item, int maxEvents) {
        List<Event> mine = item.events().stream().filter(Event::byMe).limit(maxEvents).toList();
        list.item(mi -> {
            mi.link(item.url(), item.id()).text(" " + safe(item.title()) + " — " + safe(item.state().displayName()));
            if (!mine.isEmpty()) mi.quote(q -> addEventLines(q, mine));
        });
    }

    private static void addEventLines(Block q, List<Event> events) {
        for (Event e : events) {
            StringBuilder sb = new StringBuilder();
            if (e.byMe()) sb.append("*(me)* ");
            sb.append(e.kind()).append(" by ").append(e.actor() != null ? e.actor() : "?");
            if (e.at() != null) sb.append(" · ").append(age(e.at())).append(" ago");
            if (e.summary() != null && !e.summary().isBlank()) sb.append(" — ").append(e.summary());
            final String suffix = e.url() != null ? " → link:" + e.url() + "[link]" : "";
            final String line = sb.toString();
            q.line(b -> b.raw(line + suffix));
        }
    }

    // ── utilities ─────────────────────────────────────────────────────────────

    static String age(Instant t) {
        if (t == null) return "?";
        long minutes = Math.max(0, ChronoUnit.MINUTES.between(t, Instant.now()));
        if (minutes < 60) return minutes + "m";
        if (minutes < 48 * 60) return minutes / 60 + "h";
        return minutes / (24 * 60) + "d";
    }

    static String capitalize(String s) {
        if (s == null || s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }

    private static String safe(String s) {
        return s != null ? s.replace("\n", " ") : "";
    }

    private static String formatInstant(Instant t) {
        return t.toString().replace("T", " ").substring(0, 16) + "Z";
    }

    private static String formatSources(Map<String, String> sources) {
        return sources.entrySet().stream()
                .map(e -> e.getKey() + " (" + e.getValue() + ")")
                .collect(Collectors.joining(" · "));
    }
}
