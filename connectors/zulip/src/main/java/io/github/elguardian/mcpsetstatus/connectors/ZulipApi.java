package io.github.elguardian.mcpsetstatus.connectors;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** Zulip REST v1: messages, streams and user profile. */
public final class ZulipApi {

    private final String baseUrl;
    private final String authorization;  // Basic auth: email:apiKey
    private final String name;

    public ZulipApi(String baseUrl, String apiKey, String email, String name) {
        this.baseUrl = baseUrl.replaceAll("/+$", "");
        this.authorization = HttpJson.basic(email, apiKey);
        this.name = name != null ? "Zulip " + name : "Zulip";
    }

    /** GET /api/v1/profile — the authenticated user's profile. */
    public Object getProfile() throws IOException, InterruptedException {
        return HttpJson.get(baseUrl + "/api/v1/profile", authorization, name);
    }

    /**
     * GET /api/v1/messages — fetch messages matching a narrow.
     *
     * @param narrowJson  JSON array of narrow operators, e.g. {@code [{"operator":"sender","operand":"me@x.com"}]}
     * @param anchor      "newest" or a message ID
     * @param numBefore   messages before anchor
     * @param numAfter    messages after anchor
     */
    public Object getMessages(String narrowJson, String anchor, int numBefore, int numAfter)
            throws IOException, InterruptedException {
        String url = baseUrl + "/api/v1/messages"
                + "?narrow=" + URLEncoder.encode(narrowJson, StandardCharsets.UTF_8)
                + "&anchor=" + anchor
                + "&num_before=" + numBefore
                + "&num_after=" + numAfter
                + "&apply_markdown=false";
        return HttpJson.get(url, authorization, name);
    }

    public String baseUrl() { return baseUrl; }
}
