package io.github.elguardian.mcpsetstatus.connectors;

/** Commit count for one GitHub repository in a given period. */
public record RepoCommits(String repo, String repoUrl, int count) {}
