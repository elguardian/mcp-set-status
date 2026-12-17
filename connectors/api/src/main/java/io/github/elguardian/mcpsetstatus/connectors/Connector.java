package io.github.elguardian.mcpsetstatus.connectors;

import java.io.IOException;
import java.time.Instant;
import java.util.List;

/** Common interface implemented by all source connectors (Jira, GitHub, GitLab). */
public interface Connector {

    /** e.g. "jira", "github", "gitlab". */
    String kind();

    /** Display name for messages and log output. */
    String name();

    /**
     * Fetch items that had activity in the window [from, to).
     * Returns items that the authenticated user is involved with.
     */
    List<ItemEvents> fetchEvents(Instant from, Instant to, int max)
            throws IOException, InterruptedException;

    /**
     * Fetch all currently open items assigned to / authored by the authenticated user.
     * No date filter on the query; recent events (last 7 days) are attached as context.
     */
    List<ItemEvents> fetchCurrentState(Instant now, int max)
            throws IOException, InterruptedException;

    /**
     * Fetch monthly contribution stats (commits, PRs, reviews).
     * Default returns null; only {@code GitHubConnector} overrides this.
     */
    default Contributions fetchContributions(Instant from, Instant to)
            throws IOException, InterruptedException {
        return null;
    }
}
