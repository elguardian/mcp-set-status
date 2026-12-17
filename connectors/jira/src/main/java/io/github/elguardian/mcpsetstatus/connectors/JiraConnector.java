package io.github.elguardian.mcpsetstatus.connectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JiraConnector implements Connector {

    private static final Logger log = LoggerFactory.getLogger(JiraConnector.class);

    private final String url;
    private final String token;
    private final String user;
    private final String name;
    private final String jql;
    private final List<String> ignore;

    public JiraConnector(String url, String token, String user, String name,
            String jql, List<String> ignore) {
        this.url = url; this.token = token; this.user = user; this.name = name;
        this.jql = jql; this.ignore = ignore != null ? ignore : List.of();
    }

    @Override public String kind() { return "jira"; }
    @Override public String name() { return name; }

    @Override
    public List<ItemEvents> fetch(FetchQuery query) throws IOException, InterruptedException {
        return query.isCurrentState()
                ? jiraCurrentState(query.from(), query.to(), query.max())
                : jiraEvents(query.from(), query.to(), query.max(),
                        query.filter() != null ? query.filter() : null);
    }

    private List<ItemEvents> jiraEvents(Instant from, Instant to, int max, String filterOverride)
            throws IOException, InterruptedException {
        JiraApi api = new JiraApi(url, token, user, name);
        Object me = api.myself();
        List<String> myIds = myIds(me);
        String sinceDate = from.toString().substring(0, 10);
        String q = filterOverride != null ? filterOverride
                : jql != null ? jql
                : "assignee = currentUser() AND updated >= \"" + sinceDate + "\" ORDER BY updated DESC";
        Object body = api.search(q, max,
                "summary,status,priority,issuetype,duedate,updated,created,comment", "changelog");
        writePayload("jira-events-" + name, body);
        List<ItemEvents> items = new ArrayList<>();
        for (Object issue : ConnectorJson.list(body, "issues")) {
            String key = ConnectorJson.str(issue, "key");
            Object f = ConnectorJson.at(issue, "fields");
            List<Event> events = new ArrayList<>();
            for (Object history : ConnectorJson.list(issue, "changelog", "histories")) {
                Instant at = ConnectorJson.time(ConnectorJson.at(history, "created"));
                if (!inWindow(at, from, to)) continue;
                Object author = ConnectorJson.at(history, "author");
                String actor = ConnectorJson.str(author, "displayName");
                boolean byMe = isMe(myIds, author);
                for (Object item : ConnectorJson.list(history, "items")) {
                    String field = ConnectorJson.str(item, "field");
                    String fromVal = ConnectorJson.str(item, "fromString");
                    String toVal = ConnectorJson.str(item, "toString");
                    if ("status".equalsIgnoreCase(field)) {
                        events.add(Event.withExtra(EventKind.STATE_CHANGE, actor, byMe, at,
                                nvl(fromVal) + " → " + nvl(toVal), null,
                                map2("from_state", fromVal, "to_state", toVal)));
                    } else {
                        events.add(Event.withExtra(EventKind.FIELD_CHANGE, actor, byMe, at,
                                nvl(field) + ": " + nvl(fromVal) + " → " + nvl(toVal), null,
                                map2("field_name", field, "from_value", fromVal, "to_value", toVal)));
                    }
                }
            }
            for (Object c : ConnectorJson.list(f, "comment", "comments")) {
                Instant at = ConnectorJson.time(ConnectorJson.at(c, "created"));
                if (!inWindow(at, from, to)) continue;
                Object author = ConnectorJson.at(c, "author");
                String actor = ConnectorJson.str(author, "displayName");
                boolean byMe = isMe(myIds, author);
                String commentId = ConnectorJson.str(c, "id");
                String commentUrl = commentId != null
                        ? url + "/browse/" + key + "?focusedCommentId=" + commentId : null;
                events.add(Event.withUrl(EventKind.COMMENT, actor, byMe, at,
                        ConnectorJson.excerpt(ConnectorJson.str(c, "body")), commentUrl));
            }
            if (events.isEmpty()) continue;
            events.sort((a, b) -> compareInstants(a.at(), b.at()));
            ItemState state = resolveJiraState(
                    ConnectorJson.str(f, "status", "name"),
                    ConnectorJson.str(f, "status", "statusCategory", "key"));
            items.add(new ItemEvents("jira", name, key,
                    ConnectorJson.str(f, "summary"),
                    url + "/browse/" + key, state, events));
            logItem(items.get(items.size() - 1));
        }
        return items;
    }

    private List<ItemEvents> jiraCurrentState(Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        JiraApi api = new JiraApi(url, token, user, name);
        Object me = api.myself();
        List<String> myIds = myIds(me);
        String q = jql != null ? jql
                : "assignee = currentUser() AND resolution = Unresolved ORDER BY priority DESC, updated DESC";
        Object body = api.search(q, max,
                "summary,status,priority,issuetype,duedate,updated,created,comment", "changelog");
        List<ItemEvents> items = new ArrayList<>();
        for (Object issue : ConnectorJson.list(body, "issues")) {
            String key = ConnectorJson.str(issue, "key");
            Object f = ConnectorJson.at(issue, "fields");
            List<Event> events = new ArrayList<>();
            for (Object history : ConnectorJson.list(issue, "changelog", "histories")) {
                Instant at = ConnectorJson.time(ConnectorJson.at(history, "created"));
                if (!inWindow(at, from, to)) continue;
                Object author = ConnectorJson.at(history, "author");
                String actor = ConnectorJson.str(author, "displayName");
                boolean byMe = isMe(myIds, author);
                for (Object item : ConnectorJson.list(history, "items")) {
                    String field = ConnectorJson.str(item, "field");
                    String fromVal = ConnectorJson.str(item, "fromString");
                    String toVal = ConnectorJson.str(item, "toString");
                    if ("status".equalsIgnoreCase(field)) {
                        events.add(Event.withExtra(EventKind.STATE_CHANGE, actor, byMe, at,
                                nvl(fromVal) + " → " + nvl(toVal), null,
                                map2("from_state", fromVal, "to_state", toVal)));
                    } else {
                        events.add(Event.withExtra(EventKind.FIELD_CHANGE, actor, byMe, at,
                                nvl(field) + ": " + nvl(fromVal) + " → " + nvl(toVal), null,
                                map2("field_name", field, "from_value", fromVal, "to_value", toVal)));
                    }
                }
            }
            @SuppressWarnings("unchecked")
            List<Object> allComments = (List<Object>) ConnectorJson.list(f, "comment", "comments");
            for (Object c : allComments) {
                Instant at = ConnectorJson.time(ConnectorJson.at(c, "created"));
                if (!inWindow(at, from, to)) continue;
                Object author = ConnectorJson.at(c, "author");
                String actor = ConnectorJson.str(author, "displayName");
                boolean byMe = isMe(myIds, author);
                String commentId = ConnectorJson.str(c, "id");
                String commentUrl = commentId != null
                        ? url + "/browse/" + key + "?focusedCommentId=" + commentId : null;
                events.add(Event.withUrl(EventKind.COMMENT, actor, byMe, at,
                        ConnectorJson.excerpt(ConnectorJson.str(c, "body")), commentUrl));
            }
            boolean hasOthersComment = events.stream()
                    .anyMatch(e -> e.kind() == EventKind.COMMENT && !e.byMe());
            if (!hasOthersComment) {
                for (int idx = allComments.size() - 1; idx >= 0; idx--) {
                    Object c = allComments.get(idx);
                    Object author = ConnectorJson.at(c, "author");
                    if (!isMe(myIds, author)) {
                        Instant at = ConnectorJson.time(ConnectorJson.at(c, "created"));
                        String commentId = ConnectorJson.str(c, "id");
                        String commentUrl = commentId != null
                                ? url + "/browse/" + key + "?focusedCommentId=" + commentId : null;
                        events.add(Event.withUrl(EventKind.COMMENT,
                                ConnectorJson.str(author, "displayName"),
                                false, at,
                                ConnectorJson.excerpt(ConnectorJson.str(c, "body")), commentUrl));
                        break;
                    }
                }
            }
            events.sort((a, b) -> compareInstants(a.at(), b.at()));
            ItemState state = resolveJiraState(
                    ConnectorJson.str(f, "status", "name"),
                    ConnectorJson.str(f, "status", "statusCategory", "key"));
            items.add(new ItemEvents("jira", name, key,
                    ConnectorJson.str(f, "summary"),
                    url + "/browse/" + key, state, events));
            logItem(items.get(items.size() - 1));
        }
        return items;
    }

    // ── state resolution ──────────────────────────────────────────────────────

    static ItemState resolveJiraState(String statusName, String categoryKey) {
        if ("done".equalsIgnoreCase(categoryKey)) {
            if (statusName == null) return ItemState.of(ItemLifecycle.CLOSED, "closed");
            String lower = statusName.toLowerCase();
            if (lower.contains("verif")) return ItemState.of(ItemLifecycle.VERIFIED, statusName);
            if (lower.contains("resolv") || lower.contains("resuelt"))
                return ItemState.of(ItemLifecycle.RESOLVED, statusName);
            return ItemState.of(ItemLifecycle.CLOSED, statusName);
        }
        if (statusName == null) return ItemState.open();
        String lower = statusName.toLowerCase();
        if (lower.contains("new") || lower.contains("nuevo")) return ItemState.of(ItemLifecycle.NEW, statusName);
        if (lower.contains("pull request") || lower.contains("review"))
            return ItemState.of(ItemLifecycle.REVIEW, statusName);
        if (lower.contains("progress") || lower.contains("qa") || lower.contains("ready"))
            return ItemState.of(ItemLifecycle.IN_PROGRESS, statusName);
        if (lower.contains("open") || lower.contains("abierta")) return ItemState.of(ItemLifecycle.OPEN, statusName);
        return ItemState.of(ItemLifecycle.OPEN, statusName);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static List<String> myIds(Object me) {
        List<String> ids = new ArrayList<>();
        for (String k : List.of("name", "key", "accountId", "emailAddress")) {
            String v = ConnectorJson.str(me, k);
            if (v != null) ids.add(v);
        }
        return ids;
    }

    private static boolean isMe(List<String> myIds, Object author) {
        if (author == null) return false;
        return myIds.stream().anyMatch(id ->
                id.equals(ConnectorJson.str(author, "name")) ||
                id.equals(ConnectorJson.str(author, "key")) ||
                id.equals(ConnectorJson.str(author, "accountId")));
    }

    static boolean inWindow(Instant at, Instant from, Instant to) {
        return at != null && !at.isBefore(from) && !at.isAfter(to);
    }

    static int compareInstants(Instant a, Instant b) {
        if (a == null) return 1;
        if (b == null) return -1;
        return a.compareTo(b);
    }

    private static String nvl(String s) { return s != null ? s : "?"; }

    static Map<String, String> map2(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int j = 0; j + 1 < kv.length; j += 2)
            if (kv[j + 1] != null) m.put(kv[j], kv[j + 1]);
        return m;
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
