package io.github.elguardian.mcpsetstatus.status;
import io.github.elguardian.mcpsetstatus.tool.Secrets;
import io.github.elguardian.mcpsetstatus.connectors.ConnectorJson;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Where to look for pending work: {@code ~/.mcp-set-status/status.json} (or {@code $MCPSETSTATUS_CONFIG}),
 * falling back to {@code ~/.mcp-set-tools/status.json} when the legacy file exists.
 * else the environment ({@code JIRA_URL}/{@code JIRA_TOKEN}, {@code GITHUB_TOKEN},
 * {@code GITLAB_URL}/{@code GITLAB_TOKEN}). Tokens are named by environment variable, never stored.
 */
public final class StatusConfig {

    public record Instance(String kind, String name, String url, String tokenEnv, String userEnv, String jql, List<String> ignore) {
        String token() {
            return Secrets.get(tokenEnv);
        }

        String user() {
            return Secrets.get(userEnv);
        }
    }

    public final Path file;
    public final List<Instance> instances = new ArrayList<>();
    public Path todoDir;

    private StatusConfig(Path file) {
        this.file = file;
    }

    public static Path defaultFile() {
        String env = Secrets.get("MCPSETSTATUS_CONFIG");
        return env != null ? Path.of(env)
                : Path.of(System.getProperty("user.home"), ".mcp-set-tools", "status.json");
    }

    /** Default workspace root — config, state files, and all output live here. */
    public static Path defaultTodoDir() {
        return Path.of(System.getProperty("user.home"), ".mcp-set-tools");
    }

    public static StatusConfig load(Path file) throws IOException {
        StatusConfig c = new StatusConfig(file);
        if (Files.isRegularFile(file)) {
            Object root = ConnectorJson.parse(Files.readString(file));
            for (String kind : List.of("jira", "github", "gitlab", "zulip")) {
                for (Object o : ConnectorJson.list(root, kind)) {
                    String url = ConnectorJson.str(o, kind.equals("github") ? "api_url" : "url");
                    if (url == null) {
                        url = kind.equals("github") ? "https://api.github.com" : kind.equals("gitlab") ? "https://gitlab.com" : null;
                    }
                    if (url == null) {
                        throw new IOException(file + ": a " + kind + " entry needs \"url\"");
                    }
                    String token = ConnectorJson.str(o, "token_env");
                    if (token == null) {
                        throw new IOException(file + ": " + kind + " " + url + " needs \"token_env\" (the name of the "
                                + "environment variable holding the token)");
                    }
                    List<String> ignore = new ArrayList<>();
                    ConnectorJson.list(o, "ignore_repos").forEach(x -> ignore.add(x.toString()));
                    c.instances.add(new Instance(kind, ConnectorJson.str(o, "name") != null ? ConnectorJson.str(o, "name")
                            : host(url), url.replaceAll("/+$", ""), token, ConnectorJson.str(o, "user_env"), ConnectorJson.str(o, "jql"),
                            ignore));
                }
            }
            String todoDirStr = ConnectorJson.str(root, "todo_dir");
            c.todoDir = todoDirStr != null
                    ? Path.of(todoDirStr.replace("~", System.getProperty("user.home")))
                    : defaultTodoDir();
            return c;
        }
        c.todoDir = defaultTodoDir();
        String jira = Secrets.get("JIRA_URL");
        if (jira != null && Secrets.get("JIRA_TOKEN") != null) {
            c.instances.add(new Instance("jira", host(jira), jira.replaceAll("/+$", ""), "JIRA_TOKEN", "JIRA_USER", null, List.of()));
        }
        String gh = Secrets.get("GITHUB_TOKEN") != null ? "GITHUB_TOKEN" : Secrets.get("GH_TOKEN") != null ? "GH_TOKEN" : null;
        if (gh != null) {
            c.instances.add(new Instance("github", "github.com", "https://api.github.com", gh, null, null, List.of()));
        }
        if (Secrets.get("GITLAB_TOKEN") != null) {
            String url = Secrets.get("GITLAB_URL") != null ? Secrets.get("GITLAB_URL") : "https://gitlab.com";
            c.instances.add(new Instance("gitlab", host(url), url.replaceAll("/+$", ""), "GITLAB_TOKEN", null, null, List.of()));
        }
        return c;
    }

    static String host(String url) {
        return url.replaceFirst("^https?://", "").replaceFirst("/.*$", "");
    }

    /** A config file example for the "not configured" message. */
    static final String EXAMPLE = """
            {"jira": [{"url": "https://issues.redhat.com", "token_env": "JIRA_TOKEN"}],
             "github": [{"api_url": "https://api.github.com", "token_env": "GITHUB_TOKEN"}],
             "gitlab": [{"url": "https://gitlab.com", "token_env": "GITLAB_TOKEN"},
                        {"url": "https://gitlab.example.com", "token_env": "GITLAB_WORK_TOKEN"}]}""";

    static Map<String, Object> describe(Instance i) {
        return Map.of("kind", i.kind(), "name", i.name(), "url", i.url(), "token_env", i.tokenEnv());
    }
}
