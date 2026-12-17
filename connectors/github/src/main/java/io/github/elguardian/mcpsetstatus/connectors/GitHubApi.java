package io.github.elguardian.mcpsetstatus.connectors;

import java.io.IOException;
import java.util.List;
import java.util.Map;

import io.github.elguardian.mcpsetstatus.connectors.HttpJson;
import io.github.elguardian.mcpsetstatus.commons.json.Json;

/** GitHub GraphQL: {@code api.github.com/graphql}, or {@code https://host/api/graphql} for Enterprise ({@code /api/v3}). */
public final class GitHubApi {

    private final String graphql;
    private final String authorization;
    private final String name;

    private final String rest;

    public GitHubApi(String apiUrl, String token, String name) {
        String api = apiUrl.replaceAll("/+$", "");
        this.graphql = api.endsWith("/api/v3") ? api.replaceFirst("/api/v3$", "/api/graphql") : api + "/graphql";
        // REST base: strip /graphql suffix or use the api/v3 root directly
        this.rest = api.endsWith("/api/v3") ? api : api.replace("/graphql", "");
        this.authorization = HttpJson.bearer(token);
        this.name = name == null ? "GitHub" : "GitHub " + name;
    }

    /** REST GET — {@code path} is relative to the API root, e.g. {@code /repos/owner/repo/commits?...}. */
    public Object get(String path) throws IOException, InterruptedException {
        return HttpJson.get(rest + path, authorization, name);
    }

    /** The {@code data} of a query; GraphQL errors become IOExceptions. */
    public Object query(String query, Map<String, Object> variables) throws IOException, InterruptedException {
        Object r = HttpJson.post(graphql, authorization, Map.of("query", query, "variables", variables), name);
        List<?> errors = Json.list(r, "errors");
        if (!errors.isEmpty()) {
            throw new IOException(name + ": " + Json.str(errors.get(0), "message"));
        }
        return Json.at(r, "data");
    }
}
