package io.github.elguardian.mcpsetstatus.status;

import io.github.elguardian.mcpsetstatus.connectors.Connector;
import io.github.elguardian.mcpsetstatus.connectors.ContributingConnector;
import io.github.elguardian.mcpsetstatus.connectors.Contributions;
import io.github.elguardian.mcpsetstatus.connectors.FetchQuery;
import io.github.elguardian.mcpsetstatus.connectors.GitHubConnector;
import io.github.elguardian.mcpsetstatus.connectors.GitLabConnector;
import io.github.elguardian.mcpsetstatus.connectors.ItemEvents;
import io.github.elguardian.mcpsetstatus.connectors.JiraConnector;
import io.github.elguardian.mcpsetstatus.connectors.ZulipConnector;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

public final class StatusSources {

    private StatusSources() {}

    public static Connector createConnector(StatusConfig.Instance i) throws IOException {
        if (i.token() == null)
            throw new IOException("no token: set " + i.tokenEnv() + " in the MCP server's environment");
        return switch (i.kind()) {
            case "jira"   -> new JiraConnector(i.url(), i.token(), i.user(), i.name(), i.jql(), i.ignore());
            case "github" -> new GitHubConnector(i.url(), i.token(), i.name(), i.ignore());
            case "zulip"  -> new ZulipConnector(i.url(), i.token(), i.user(), i.name(), i.ignore());
            default       -> new GitLabConnector(i.url(), i.token(), i.name(), i.ignore());
        };
    }

    public static List<ItemEvents> fetch(StatusConfig.Instance i, Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        return createConnector(i).fetch(FetchQuery.events(from, to, max));
    }

    public static List<ItemEvents> fetchCurrentState(StatusConfig.Instance i, Instant now, int max)
            throws IOException, InterruptedException {
        return createConnector(i).fetch(FetchQuery.currentState(now, max));
    }

    public static Contributions fetchContributions(StatusConfig.Instance i, Instant from, Instant to)
            throws IOException, InterruptedException {
        Connector c = createConnector(i);
        if (c instanceof ContributingConnector cc) return cc.fetchContributions(from, to);
        return null;
    }
}
