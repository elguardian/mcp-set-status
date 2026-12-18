package io.github.elguardian.mcpsetstatus.connectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Zulip connector — fetches stream messages sent by me and messages mentioning me.
 * Each stream+topic becomes an {@link ItemEvents} item; each message is an {@link Event}.
 *
 * <p>Config in {@code status.json}:
 * <pre>
 * "zulip": [{"url": "https://wildfly.zulipchat.com",
 *            "token_env": "ZULIP_API_TOKEN",
 *            "user_env": "ZULIP_EMAIL"}]
 * </pre>
 */
public final class ZulipConnector implements Connector {

    private static final Logger log = LoggerFactory.getLogger(ZulipConnector.class);

    private final String url;
    private final String token;
    private final String email;
    private final String name;
    private final List<String> ignore;

    public ZulipConnector(String url, String token, String email, String name, List<String> ignore) {
        this.url    = url;
        this.token  = token;
        this.email  = email;
        this.name   = name;
        this.ignore = ignore != null ? ignore : List.of();
    }

    @Override public String kind() { return "zulip"; }
    @Override public String name() { return name; }

    @Override
    public List<ItemEvents> fetch(FetchQuery query) throws IOException, InterruptedException {
        ZulipApi api = new ZulipApi(url, token, email, name);

        Object profile  = api.getProfile();
        String myEmail  = ConnectorJson.str(profile, "email");
        String myName   = ConnectorJson.str(profile, "full_name");
        int    myId     = ConnectorJson.integer(ConnectorJson.at(profile, "user_id"), -1);

        Instant from = query.from();
        Instant to   = query.to();

        Map<String, ItemEvents.Builder> byTopic = new LinkedHashMap<>();

        // 1 — messages sent by me
        String senderNarrow = "[{\"operator\":\"sender\",\"operand\":\""
                + (myEmail != null ? myEmail : email) + "\"}]";
        addMessages(api, senderNarrow, from, to, myId, myName, byTopic, true);

        // 2 — messages mentioning me (only if not current-state bootstrap to avoid overlap)
        if (!query.isCurrentState()) {
            String mentionNarrow = "[{\"operator\":\"mentioned\",\"operand\":true}]";
            addMessages(api, mentionNarrow, from, to, myId, myName, byTopic, false);
        }

        List<ItemEvents> result = byTopic.values().stream().map(ItemEvents.Builder::build).toList();
        if (log.isDebugEnabled()) result.forEach(ZulipConnector::logItem);
        return result;
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private void addMessages(ZulipApi api, String narrow,
            Instant from, Instant to,
            long myId, String myName,
            Map<String, ItemEvents.Builder> byTopic,
            boolean sentByMe) throws IOException, InterruptedException {
        Object response = api.getMessages(narrow, "newest", 500, 0);
        for (Object msg : ConnectorJson.list(response, "messages")) {
            if (!"stream".equals(ConnectorJson.str(msg, "type"))) continue;

            long ts = ConnectorJson.integer(ConnectorJson.at(msg, "timestamp"), 0);
            Instant at = Instant.ofEpochSecond(ts);
            if (at.isBefore(from) || at.isAfter(to)) continue;

            String stream  = ConnectorJson.str(msg, "display_recipient");
            String topic   = ConnectorJson.str(msg, "subject");
            if (stream == null || topic == null) continue;
            if (isIgnored(stream)) continue;

            long senderId    = ConnectorJson.integer(ConnectorJson.at(msg, "sender_id"), -1);
            String sender    = ConnectorJson.str(msg, "sender_full_name");
            boolean byMe     = senderId == myId;
            String content   = ConnectorJson.str(msg, "content");
            String excerpt   = excerpt(content);
            int    msgId     = ConnectorJson.integer(ConnectorJson.at(msg, "id"), 0);
            String msgUrl    = api.baseUrl() + "/#narrow/stream/"
                    + ConnectorJson.str(msg, "stream_id")
                    + "/topic/" + urlEncodeZulip(topic)
                    + "/near/" + msgId;

            String key = "zulip:" + name + ":" + stream + "#" + topic;
            ItemEvents.Builder b = byTopic.computeIfAbsent(key, k -> {
                String topicUrl = api.baseUrl() + "/#narrow/stream/"
                        + ConnectorJson.str(msg, "stream_id")
                        + "/topic/" + urlEncodeZulip(topic);
                return new ItemEvents.Builder("zulip", name,
                        stream + "#" + topic,
                        stream + ": " + topic,
                        topicUrl,
                        ItemState.of(ItemLifecycle.OPEN, "open"),
                        new ArrayList<>());
            });
            b.addEvent(Event.withUrl(EventKind.COMMENT, sender, byMe, at, excerpt, msgUrl));
        }
    }

    private boolean isIgnored(String stream) {
        return ignore.stream().anyMatch(p ->
                stream.matches(p.replace(".", "\\.").replace("*", ".*")));
    }

    private static String excerpt(String text) {
        if (text == null) return null;
        // Strip Markdown links and trim
        String plain = text.replaceAll("\\[([^]]+)]\\([^)]+\\)", "$1")
                           .replaceAll("[*_`]", "")
                           .replaceAll("\\s+", " ").strip();
        return plain.length() > 120 ? plain.substring(0, 119) + "…" : plain;
    }

    private static String urlEncodeZulip(String topic) {
        // Zulip uses dot-encoding for topic names in URLs
        return topic.replace(" ", ".");
    }

    // ── debug logging ─────────────────────────────────────────────────────────

    private static void logItem(ItemEvents item) {
        if (!log.isDebugEnabled()) return;
        log.debug("item   source={}/{} id={} state={} events={}",
                item.source(), item.instance(), item.id(),
                item.state().displayName(), item.events().size());
    }
}
