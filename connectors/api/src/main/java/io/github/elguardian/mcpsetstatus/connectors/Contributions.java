package io.github.elguardian.mcpsetstatus.connectors;

import java.util.List;

/** Monthly GitHub contribution stats: commits per repo, PRs opened, reviews given. */
public record Contributions(
        String login,
        List<RepoCommits> commits,
        List<Object> prs,
        List<Object> reviews,
        String githubUrl) {}
