package io.github.elguardian.mcpsetstatus.status;

import io.github.elguardian.mcpsetstatus.connectors.Connector;
import io.github.elguardian.mcpsetstatus.connectors.Contributions;
import io.github.elguardian.mcpsetstatus.connectors.GitHubConnector;
import io.github.elguardian.mcpsetstatus.connectors.GitLabConnector;
import io.github.elguardian.mcpsetstatus.connectors.ItemEvents;
import io.github.elguardian.mcpsetstatus.connectors.JiraConnector;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

/**
 * Factory: creates {@link Connector} instances from {@link StatusConfig.Instance}.
 * The actual fetch logic lives in each connector implementation.
 */
public final class StatusSources {

    private StatusSources() {}

    public static Connector createConnector(StatusConfig.Instance i) throws IOException {
        if (i.token() == null)
            throw new IOException("no token: set " + i.tokenEnv() + " in the MCP server's environment");
        return switch (i.kind()) {
            case "jira"   -> new JiraConnector(i.url(), i.token(), i.user(), i.name(), i.jql(), i.ignore());
            case "github" -> new GitHubConnector(i.url(), i.token(), i.name(), i.ignore());
            default       -> new GitLabConnector(i.url(), i.token(), i.name(), i.ignore());
        };
    }

    // ── delegation stubs for existing callers ─────────────────────────────────

    public static List<ItemEvents> fetch(StatusConfig.Instance i, Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        return createConnector(i).fetchEvents(from, to, max);
    }

    public static List<ItemEvents> fetchCurrentState(StatusConfig.Instance i, Instant now, int max)
            throws IOException, InterruptedException {
        return createConnector(i).fetchCurrentState(now, max);
    }

    public static Contributions fetchContributions(StatusConfig.Instance i, Instant from, Instant to)
            throws IOException, InterruptedException {
        return createConnector(i).fetchContributions(from, to);
    }
}
