package io.github.elguardian.mcpsetstatus.connectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/** GitLab connector: fetches merge requests via GitLab REST v4. */
public final class GitLabConnector implements Connector {

    private static final Logger log = LoggerFactory.getLogger(GitLabConnector.class);

    private final String url;
    private final String token;
    private final String name;
    private final List<String> ignore;

    public GitLabConnector(String url, String token, String name, List<String> ignore) {
        this.url    = url;
        this.token  = token;
        this.name   = name;
        this.ignore = ignore != null ? ignore : List.of();
    }

    @Override public String kind() { return "gitlab"; }
    @Override public String name() { return name; }

    @Override
    public List<ItemEvents> fetch(FetchQuery query) throws IOException, InterruptedException {
        return query.isCurrentState() ? gitlabCurrentState(query.from(), query.to(), query.max())
                : gitlabEvents(query.from(), query.to(), query.max());
    }

    private List<ItemEvents> gitlabEvents(Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        GitLabApi api    = new GitLabApi(url, token, name);
        Object me        = api.get("/user");
        String myName    = ConnectorJson.str(me, "username");
        String myId      = ConnectorJson.str(me, "id");
        String sinceIso  = from.toString();
        Map<String, ItemEvents.Builder> byKey = new LinkedHashMap<>();
        Map<String, Object> raw = new LinkedHashMap<>();
        String[][] lists = {
            { "scope=created_by_me&updated_after=" + sinceIso },
            { "scope=assigned_to_me&updated_after=" + sinceIso },
            { "scope=all&reviewer_id=" + myId + "&updated_after=" + sinceIso }
        };
        for (String[] l : lists) {
            Object mrs = api.get("/merge_requests?state=opened&per_page=" + max + "&" + l[0]);
            for (Object mr : ConnectorJson.list(mrs)) addGitlab(mr, byKey, raw, "open");
        }
        Object merged = api.get("/merge_requests?state=merged&scope=created_by_me&per_page=" + max
                + "&updated_after=" + sinceIso);
        for (Object mr : ConnectorJson.list(merged)) {
            Instant mergedAt = ConnectorJson.time(ConnectorJson.at(mr, "merged_at"));
            if (mergedAt != null && inWindow(mergedAt, from, to)) addGitlab(mr, byKey, raw, "merged");
        }
        return fetchDetails(api, byKey, raw, myName, from, to, max);
    }

    private List<ItemEvents> gitlabCurrentState(Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        GitLabApi api = new GitLabApi(url, token, name);
        Object me     = api.get("/user");
        String myName = ConnectorJson.str(me, "username");
        String myId   = ConnectorJson.str(me, "id");
        Map<String, ItemEvents.Builder> byKey = new LinkedHashMap<>();
        Map<String, Object> raw = new LinkedHashMap<>();
        String[][] lists = {
            { "scope=created_by_me", "open" },
            { "scope=assigned_to_me", "open" },
            { "scope=all&reviewer_id=" + myId, "open" }
        };
        for (String[] l : lists) {
            Object mrs = api.get("/merge_requests?state=opened&per_page=" + max + "&" + l[0]);
            for (Object mr : ConnectorJson.list(mrs)) addGitlab(mr, byKey, raw, "open");
        }
        return fetchDetails(api, byKey, raw, myName, from, to, max);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private List<ItemEvents> fetchDetails(GitLabApi api,
            Map<String, ItemEvents.Builder> byKey, Map<String, Object> raw,
            String myName, Instant from, Instant to, int max)
            throws InterruptedException {
        List<ItemEvents.Builder> builders = new ArrayList<>(byKey.values());
        if (builders.size() > max) builders = builders.subList(0, max);
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (ItemEvents.Builder b : builders) {
            Object mr = raw.get(b.key());
            futures.add(CompletableFuture.runAsync(() -> {
                try { gitlabDetails(api, mr, b, myName, from, to); }
                catch (IOException | InterruptedException e) { /* details unavailable */ }
            }));
        }
        CompletableFuture.allOf(futures.toArray(new CompletableFuture<?>[0])).join();
        List<ItemEvents> res = builders.stream().map(ItemEvents.Builder::build).toList();
        if (log.isDebugEnabled()) res.forEach(GitLabConnector::logItem);
        return res;
    }

    private void addGitlab(Object mr, Map<String, ItemEvents.Builder> byKey,
            Map<String, Object> raw, String state) {
        String ref = ConnectorJson.str(mr, "references", "full");
        if (ref == null) ref = ConnectorJson.str(mr, "project_id") + "!" + ConnectorJson.str(mr, "iid");
        if (ignored(ref.replaceFirst("!.*$", ""))) return;
        final String id = ref;
        byKey.computeIfAbsent("gitlab:" + name + ":" + id, k -> {
            
            ItemEvents.Builder b = new ItemEvents.Builder("gitlab", name, id,
                    ConnectorJson.str(mr, "title"), ConnectorJson.str(mr, "web_url"), resolveGitLabState(state),
                    new ArrayList<>());
            raw.put(b.key(), mr);
            return b;
        });
    }

    private static void gitlabDetails(GitLabApi api, Object mr, ItemEvents.Builder b,
            String me, Instant from, Instant to) throws IOException, InterruptedException {
        String base = "/projects/" + ConnectorJson.str(mr, "project_id")
                + "/merge_requests/" + ConnectorJson.str(mr, "iid");
        Object full = api.get(base);
        String pipeline = ConnectorJson.str(full, "head_pipeline", "status");
        if (pipeline != null) {
            String ciState = switch (pipeline) {
                case "success" -> "success";
                case "failed", "canceled" -> "failure";
                default -> "pending";
            };
            String pipelineUrl = ConnectorJson.str(full, "head_pipeline", "web_url");
            b.addEvent(Event.withExtra(EventKind.CI_UPDATE, "CI", false, from, "CI: " + ciState,
                    pipelineUrl, map2("ci_state", ciState, "ci_url", pipelineUrl)));
        }
        Object approvals = api.get(base + "/approvals");
        for (Object a : ConnectorJson.list(approvals, "approved_by")) {
            String who  = ConnectorJson.str(a, "user", "username");
            boolean byMe = me != null && me.equals(who);
            b.addEvent(Event.withExtra(EventKind.REVIEW, who, byMe, from, "approved",
                    null, map2("review_state", "approved")));
        }
        Instant mergedAt = ConnectorJson.time(ConnectorJson.at(full, "merged_at"));
        if (mergedAt != null && inWindow(mergedAt, from, to)) {
            String mergedBy = ConnectorJson.str(full, "merge_user", "username");
            b.addEvent(Event.withExtra(EventKind.MERGE, mergedBy,
                    me != null && me.equals(mergedBy), mergedAt, "merged", b.url(),
                    map2("merged_by", mergedBy)));
        }
        Object discussions = api.get(base + "/discussions?per_page=100");
        for (Object d : ConnectorJson.list(discussions)) {
            for (Object n : ConnectorJson.list(d, "notes")) {
                if (ConnectorJson.bool(n, "system")) continue;
                Instant at   = ConnectorJson.time(ConnectorJson.at(n, "created_at"));
                if (!inWindow(at, from, to)) continue;
                String who   = ConnectorJson.str(n, "author", "username");
                boolean byMe = me != null && me.equals(who);
                boolean resolvable = ConnectorJson.bool(n, "resolvable");
                EventKind kind = resolvable ? EventKind.INLINE_COMMENT : EventKind.COMMENT;
                Map<String, String> extra = new LinkedHashMap<>();
                String path = ConnectorJson.str(n, "position", "new_path");
                String line = ConnectorJson.str(n, "position", "new_line");
                if (path != null) extra.put("file", path);
                if (line != null) extra.put("line", line);
                b.addEvent(new Event(kind, who, byMe, at,
                        ConnectorJson.excerpt(ConnectorJson.str(n, "body")),
                        ConnectorJson.str(n, "noteable_url"), extra));
            }
        }
        b.sortEvents();
    }

    private boolean ignored(String repo) {
        if (repo == null) return false;
        for (String g : ignore)
            if (repo.matches(g.replace(".", "\\.").replace("*", ".*"))) return true;
        return false;
    }

    private static boolean inWindow(Instant at, Instant from, Instant to) {
        return at != null && !at.isBefore(from) && !at.isAfter(to);
    }

    private static Map<String, String> map2(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int j = 0; j + 1 < kv.length; j += 2)
            if (kv[j + 1] != null) m.put(kv[j], kv[j + 1]);
        return m;
    }

    private static ItemState resolveGitLabState(String state) {
        return switch (state != null ? state : "") {
            case "merged" -> ItemState.merged();
            case "closed" -> ItemState.closed();
            default       -> ItemState.of(ItemLifecycle.OPEN, "open");
        };
    }

    // ── debug logging ─────────────────────────────────────────────────────────

    private static void logEvent(String itemId, Event e) {
        if (!log.isDebugEnabled()) return;
        log.debug("event  item={} kind={} byMe={} at={} actor={} summary={}",
                itemId, e.kind(), e.byMe(),
                e.at() != null ? e.at().toString().substring(0, 19) : "?",
                e.actor(), e.summary());
    }

    private static void logItem(ItemEvents item) {
        if (!log.isDebugEnabled()) return;
        log.debug("item   id={} state={} lifecycle={} events={}",
                item.id(), item.state().displayName(),
                item.state().lifecycle(), item.events().size());
    }

    // ── raw payload debug ─────────────────────────────────────────────────────

    private static void writePayload(String name, Object data) {
        if (!log.isDebugEnabled()) return;
        try {
            java.nio.file.Path dir = java.nio.file.Path.of("/tmp/mss-payloads");
            java.nio.file.Files.createDirectories(dir);
            String json = io.github.elguardian.mcpsetstatus.commons.json.Json.write(data);
            java.nio.file.Files.writeString(dir.resolve(name + ".json"), json);
            log.debug("payload written to /tmp/mss-payloads/{}.json ({} chars)", name, json.length());
        } catch (Exception e) {
            log.debug("payload write failed for {}: {}", name, e.getMessage());
        }
    }
}
