package io.github.elguardian.mcpsetstatus.connectors;

import java.time.Instant;
import java.util.List;

/** Commits for one GitHub repository in a given period. */
public record RepoCommits(String repo, String repoUrl, List<Commit> commits) {

    public int count() { return commits.size(); }

    /** A single commit in this repository. */
    public record Commit(String url, String message, Instant date) {}
}
