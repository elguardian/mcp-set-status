package io.github.elguardian.mcpsetstatus.connectors;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Jira connector: fetches issues and changelog events via Jira REST v2. */
public final class JiraConnector implements Connector {

    private final String url;
    private final String token;
    private final String user;
    private final String name;
    private final String jql;
    private final List<String> ignore;

    public JiraConnector(String url, String token, String user, String name,
            String jql, List<String> ignore) {
        this.url    = url;
        this.token  = token;
        this.user   = user;
        this.name   = name;
        this.jql    = jql;
        this.ignore = ignore != null ? ignore : List.of();
    }

    @Override public String kind() { return "jira"; }
    @Override public String name() { return name; }

    @Override
    public List<ItemEvents> fetchEvents(Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        JiraApi api = new JiraApi(url, token, user, name);
        Object me = api.myself();
        List<String> myIds = myIds(me);
        String sinceDate = from.toString().substring(0, 10);
        String q = jql != null ? jql
                : "assignee = currentUser() AND updated >= \"" + sinceDate + "\" ORDER BY updated DESC";
        Object body = api.search(q, max,
                "summary,status,priority,issuetype,duedate,updated,created,comment", "changelog");
        List<ItemEvents> items = new ArrayList<>();
        for (Object issue : ConnectorJson.list(body, "issues")) {
            String key = ConnectorJson.str(issue, "key");
            Object f   = ConnectorJson.at(issue, "fields");
            List<Event> events = new ArrayList<>();
            for (Object history : ConnectorJson.list(issue, "changelog", "histories")) {
                Instant at = ConnectorJson.time(ConnectorJson.at(history, "created"));
                if (!inWindow(at, from, to)) continue;
                Object author = ConnectorJson.at(history, "author");
                String actor  = ConnectorJson.str(author, "displayName");
                boolean byMe  = isMe(myIds, author);
                for (Object item : ConnectorJson.list(history, "items")) {
                    String field   = ConnectorJson.str(item, "field");
                    String fromVal = ConnectorJson.str(item, "fromString");
                    String toVal   = ConnectorJson.str(item, "toString");
                    if ("status".equalsIgnoreCase(field)) {
                        events.add(Event.withExtra(Event.STATE_CHANGE, actor, byMe, at,
                                nvl(fromVal) + " → " + nvl(toVal), null,
                                map2("from_state", fromVal, "to_state", toVal)));
                    } else {
                        events.add(Event.withExtra(Event.FIELD_CHANGE, actor, byMe, at,
                                nvl(field) + ": " + nvl(fromVal) + " → " + nvl(toVal), null,
                                map2("field_name", field, "from_value", fromVal, "to_value", toVal)));
                    }
                }
            }
            for (Object c : ConnectorJson.list(f, "comment", "comments")) {
                Instant at = ConnectorJson.time(ConnectorJson.at(c, "created"));
                if (!inWindow(at, from, to)) continue;
                Object author = ConnectorJson.at(c, "author");
                String actor  = ConnectorJson.str(author, "displayName");
                boolean byMe  = isMe(myIds, author);
                String commentId  = ConnectorJson.str(c, "id");
                String commentUrl = commentId != null
                        ? url + "/browse/" + key + "?focusedCommentId=" + commentId : null;
                events.add(Event.withUrl(Event.COMMENT, actor, byMe, at,
                        ConnectorJson.excerpt(ConnectorJson.str(c, "body")), commentUrl));
            }
            if (events.isEmpty()) continue;
            events.sort((a, b) -> compareInstants(a.at(), b.at()));
            String  state = ConnectorJson.str(f, "status", "name");
            boolean done  = "done".equalsIgnoreCase(ConnectorJson.str(f, "status", "statusCategory", "key"));
            items.add(new ItemEvents("jira", name, key,
                    ConnectorJson.str(f, "summary"),
                    url + "/browse/" + key,
                    state != null ? state : "unknown",
                    done, events));
        }
        return items;
    }

    @Override
    public List<ItemEvents> fetchCurrentState(Instant now, int max)
            throws IOException, InterruptedException {
        Instant from = now.minus(Duration.ofDays(7));
        Instant to   = now;
        JiraApi api  = new JiraApi(url, token, user, name);
        Object me    = api.myself();
        List<String> myIds = myIds(me);
        String q = jql != null ? jql
                : "assignee = currentUser() AND resolution = Unresolved ORDER BY priority DESC, updated DESC";
        Object body = api.search(q, max,
                "summary,status,priority,issuetype,duedate,updated,created,comment", "changelog");
        List<ItemEvents> items = new ArrayList<>();
        for (Object issue : ConnectorJson.list(body, "issues")) {
            String key = ConnectorJson.str(issue, "key");
            Object f   = ConnectorJson.at(issue, "fields");
            List<Event> events = new ArrayList<>();
            for (Object history : ConnectorJson.list(issue, "changelog", "histories")) {
                Instant at = ConnectorJson.time(ConnectorJson.at(history, "created"));
                if (!inWindow(at, from, to)) continue;
                Object author = ConnectorJson.at(history, "author");
                String actor  = ConnectorJson.str(author, "displayName");
                boolean byMe  = isMe(myIds, author);
                for (Object item : ConnectorJson.list(history, "items")) {
                    String field   = ConnectorJson.str(item, "field");
                    String fromVal = ConnectorJson.str(item, "fromString");
                    String toVal   = ConnectorJson.str(item, "toString");
                    if ("status".equalsIgnoreCase(field)) {
                        events.add(Event.withExtra(Event.STATE_CHANGE, actor, byMe, at,
                                nvl(fromVal) + " → " + nvl(toVal), null,
                                map2("from_state", fromVal, "to_state", toVal)));
                    } else {
                        events.add(Event.withExtra(Event.FIELD_CHANGE, actor, byMe, at,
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
                String actor  = ConnectorJson.str(author, "displayName");
                boolean byMe  = isMe(myIds, author);
                String commentId  = ConnectorJson.str(c, "id");
                String commentUrl = commentId != null
                        ? url + "/browse/" + key + "?focusedCommentId=" + commentId : null;
                events.add(Event.withUrl(Event.COMMENT, actor, byMe, at,
                        ConnectorJson.excerpt(ConnectorJson.str(c, "body")), commentUrl));
            }
            boolean hasOthersComment = events.stream()
                    .anyMatch(e -> Event.COMMENT.equals(e.kind()) && !e.byMe());
            if (!hasOthersComment) {
                for (int idx = allComments.size() - 1; idx >= 0; idx--) {
                    Object c      = allComments.get(idx);
                    Object author = ConnectorJson.at(c, "author");
                    if (!isMe(myIds, author)) {
                        Instant at        = ConnectorJson.time(ConnectorJson.at(c, "created"));
                        String commentId  = ConnectorJson.str(c, "id");
                        String commentUrl = commentId != null
                                ? url + "/browse/" + key + "?focusedCommentId=" + commentId : null;
                        events.add(Event.withUrl(Event.COMMENT,
                                ConnectorJson.str(author, "displayName"),
                                false, at,
                                ConnectorJson.excerpt(ConnectorJson.str(c, "body")), commentUrl));
                        break;
                    }
                }
            }
            events.sort((a, b) -> compareInstants(a.at(), b.at()));
            String  state = ConnectorJson.str(f, "status", "name");
            boolean done  = "done".equalsIgnoreCase(ConnectorJson.str(f, "status", "statusCategory", "key"));
            items.add(new ItemEvents("jira", name, key,
                    ConnectorJson.str(f, "summary"),
                    url + "/browse/" + key,
                    state != null ? state : "unknown",
                    done, events));
        }
        return items;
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

    private static boolean inWindow(Instant at, Instant from, Instant to) {
        return at != null && !at.isBefore(from) && !at.isAfter(to);
    }

    private static int compareInstants(Instant a, Instant b) {
        if (a == null) return 1;
        if (b == null) return -1;
        return a.compareTo(b);
    }

    private static String nvl(String s) { return s != null ? s : "?"; }

    private static Map<String, String> map2(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int j = 0; j + 1 < kv.length; j += 2)
            if (kv[j + 1] != null) m.put(kv[j], kv[j + 1]);
        return m;
    }
}
