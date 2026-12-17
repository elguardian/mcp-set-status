package io.github.elguardian.mcpsetstatus.connectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** GitHub connector: fetches PRs and reviews via GitHub GraphQL. */
public final class GitHubConnector implements ContributingConnector {

    private static final Logger log = LoggerFactory.getLogger(GitHubConnector.class);

    private final String apiUrl;
    private final String token;
    private final String name;
    private final List<String> ignore;

    public GitHubConnector(String apiUrl, String token, String name, List<String> ignore) {
        this.apiUrl  = apiUrl;
        this.token   = token;
        this.name    = name;
        this.ignore  = ignore != null ? ignore : List.of();
    }

    @Override public String kind() { return "github"; }
    @Override public String name() { return name; }

    // ── GraphQL queries ───────────────────────────────────────────────────────

    private static final String GITHUB_QUERY = """
            query($q1: String!, $q2: String!, $q3: String!, $q4: String!, $qMerged: String!) {
              viewer { login }
              authored: search(query: $q1, type: ISSUE, first: 50) { ...prs }
              review:   search(query: $q2, type: ISSUE, first: 50) { ...prs }
              assigned: search(query: $q3, type: ISSUE, first: 50) { ...prs }
              mentioned:search(query: $q4, type: ISSUE, first: 50) { ...prs }
              merged:   search(query: $qMerged, type: ISSUE, first: 50) {
                nodes { ... on PullRequest {
                  number title url mergedAt repository { nameWithOwner }
                  author { login }
                } }
              }
            }
            fragment prs on SearchResultItemConnection {
              nodes { ... on PullRequest {
                number title url isDraft createdAt updatedAt state mergedAt
                repository { nameWithOwner }
                author { login }
                reviewDecision mergeable
                commits(last: 1) { nodes { commit { committedDate url statusCheckRollup { state
                  contexts(last: 20) { nodes {
                    ... on CheckRun { conclusion detailsUrl }
                    ... on StatusContext { state targetUrl }
                  } }
                } } } }
                reviews(last: 50) { nodes { author { login } state submittedAt body url } }
                reviewThreads(last: 50) { nodes { isResolved
                  comments(last: 1) { nodes { author { login } createdAt body url
                    path startLine } } } }
                comments(last: 30) { nodes { author { login } createdAt body url } }
                reviewRequests(first: 20) { nodes { requestedReviewer { ... on User { login } } } }
              } }
            }""";

    private static final String GITHUB_BOOTSTRAP_QUERY = """
            query($q1: String!, $q2: String!, $q3: String!, $q4: String!) {
              viewer { login }
              authored: search(query: $q1, type: ISSUE, first: 50) { ...prs }
              review:   search(query: $q2, type: ISSUE, first: 50) { ...prs }
              assigned: search(query: $q3, type: ISSUE, first: 50) { ...prs }
              mentioned:search(query: $q4, type: ISSUE, first: 50) { ...prs }
            }
            fragment prs on SearchResultItemConnection {
              nodes { ... on PullRequest {
                number title url isDraft createdAt updatedAt state
                repository { nameWithOwner }
                author { login }
                reviewDecision mergeable
                commits(last: 1) { nodes { commit { committedDate url statusCheckRollup { state
                  contexts(last: 20) { nodes {
                    ... on CheckRun { conclusion detailsUrl }
                    ... on StatusContext { state targetUrl }
                  } }
                } } } }
                reviews(last: 50) { nodes { author { login } state submittedAt body url } }
                reviewThreads(last: 50) { nodes { isResolved
                  comments(last: 1) { nodes { author { login } createdAt body url
                    path startLine } } } }
                comments(last: 30) { nodes { author { login } createdAt body url } }
                reviewRequests(first: 20) { nodes { requestedReviewer { ... on User { login } } } }
              } }
            }""";

    private static final String CONTRIBUTIONS_QUERY = """
            query($from: DateTime!, $to: DateTime!) {
              viewer {
                login
                contributionsCollection(from: $from, to: $to) {
                  commitContributionsByRepository(maxRepositories: 100) {
                    repository { nameWithOwner url }
                    contributions(first: 100, orderBy: { direction: DESC, field: OCCURRED_AT }) {
                      totalCount
                      nodes { occurredAt commitCount url }
                    }
                  }
                  pullRequestContributions(first: 100) {
                    nodes { pullRequest {
                      number title url state mergedAt createdAt
                      repository { nameWithOwner }
                    } }
                  }
                  pullRequestReviewContributions(first: 100) {
                    nodes {
                      pullRequest { number title url repository { nameWithOwner } }
                      pullRequestReview { submittedAt body state url }
                    }
                  }
                }
              }
            }""";

    // ── Connector implementation ──────────────────────────────────────────────

    @Override
    public List<ItemEvents> fetch(FetchQuery query) throws IOException, InterruptedException {
        return query.isCurrentState() ? githubCurrentState(query.from(), query.to(), query.max())
                : githubEvents(query.from(), query.to(), query.max());
    }

    private List<ItemEvents> githubEvents(Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        String sinceDate = LocalDate.ofInstant(from, ZoneOffset.UTC).toString();
        String base = "is:open is:pr archived:false ";
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("q1", base + "author:@me updated:>=" + sinceDate);
        vars.put("q2", base + "review-requested:@me updated:>=" + sinceDate);
        vars.put("q3", base + "assignee:@me updated:>=" + sinceDate);
        vars.put("q4", base + "mentions:@me updated:>=" + sinceDate);
        vars.put("qMerged", "is:pr author:@me merged:>=" + sinceDate + " archived:false");
        Object data = new GitHubApi(apiUrl, token, name).query(GITHUB_QUERY, vars);
        writePayload("github-events-" + name, data);
        String me = ConnectorJson.str(data, "viewer", "login");
        Map<String, ItemEvents.Builder> byUrl = new LinkedHashMap<>();
        for (String alias : List.of("authored", "review", "assigned", "mentioned")) {
            for (Object pr : ConnectorJson.list(data, alias, "nodes")) {
                String url = ConnectorJson.str(pr, "url");
                if (url == null || ignored(ConnectorJson.str(pr, "repository", "nameWithOwner"))) continue;
                byUrl.computeIfAbsent(url, u -> buildItem(pr, me, from, to, false));
            }
        }
        for (Object pr : ConnectorJson.list(data, "merged", "nodes")) {
            String url = ConnectorJson.str(pr, "url");
            if (url == null || ignored(ConnectorJson.str(pr, "repository", "nameWithOwner"))) continue;
            if (!byUrl.containsKey(url)) {
                String repo = ConnectorJson.str(pr, "repository", "nameWithOwner");
                String id   = repo + "#" + ConnectorJson.str(pr, "number");
                Instant mergedAt = ConnectorJson.time(ConnectorJson.at(pr, "mergedAt"));
                List<Event> events = new ArrayList<>();
                if (mergedAt != null && inWindow(mergedAt, from, to)) {
                    String mergedBy = ConnectorJson.str(pr, "author", "login");
                    events.add(Event.withExtra(EventKind.MERGE, mergedBy,
                            me != null && me.equals(mergedBy),
                            mergedAt, "merged", url, map2("merged_by", mergedBy)));
                }
                byUrl.put(url, new ItemEvents.Builder("github", name, id,
                        ConnectorJson.str(pr, "title"), url, ItemState.merged(), events));
            }
        }
        List<ItemEvents> result = byUrl.values().stream().map(ItemEvents.Builder::build).toList();
        if (log.isDebugEnabled()) result.forEach(GitHubConnector::logItem);
        return result.size() > max ? result.subList(0, max) : result;
    }

    private List<ItemEvents> githubCurrentState(Instant from, Instant to, int max)
            throws IOException, InterruptedException {
        String base = "is:open is:pr archived:false ";
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("q1", base + "author:@me");
        vars.put("q2", base + "review-requested:@me");
        vars.put("q3", base + "assignee:@me");
        vars.put("q4", base + "mentions:@me");
        Object data = new GitHubApi(apiUrl, token, name).query(GITHUB_BOOTSTRAP_QUERY, vars);
        writePayload("github-bootstrap-" + name, data);
        String me = ConnectorJson.str(data, "viewer", "login");
        Map<String, ItemEvents.Builder> byUrl = new LinkedHashMap<>();
        for (String alias : List.of("authored", "review", "assigned", "mentioned")) {
            for (Object pr : ConnectorJson.list(data, alias, "nodes")) {
                String url = ConnectorJson.str(pr, "url");
                if (url == null || ignored(ConnectorJson.str(pr, "repository", "nameWithOwner"))) continue;
                byUrl.computeIfAbsent(url, u -> buildItem(pr, me, from, to, true));
            }
        }
        List<ItemEvents> result = byUrl.values().stream().map(ItemEvents.Builder::build).toList();
        if (log.isDebugEnabled()) result.forEach(GitHubConnector::logItem);
        return result.size() > max ? result.subList(0, max) : result;
    }

    @Override
    public Contributions fetchContributions(Instant from, Instant to)
            throws IOException, InterruptedException {
        Map<String, Object> vars = new LinkedHashMap<>();
        vars.put("from", from.toString());
        vars.put("to", to.toString());
        Object data = new GitHubApi(apiUrl, token, name).query(CONTRIBUTIONS_QUERY, vars);
        writePayload("github-contributions-" + name, data);
        String login = ConnectorJson.str(data, "viewer", "login");
        Object coll  = ConnectorJson.at(data, "viewer", "contributionsCollection");
        // Fetch individual commits per repo via REST API
        GitHubApi api = new GitHubApi(apiUrl, token, name);
        List<RepoCommits> commits = new ArrayList<>();
        for (Object rc : ConnectorJson.list(coll, "commitContributionsByRepository")) {
            String rname   = ConnectorJson.str(rc, "repository", "nameWithOwner");
            String repoUrl = ConnectorJson.str(rc, "repository", "url");
            if (rname == null) continue;
            // REST: GET /repos/{owner}/{repo}/commits?author={login}&since={from}&until={to}
            String path = "/repos/" + rname + "/commits?author=" + login
                    + "&since=" + from.toString() + "&until=" + to.toString() + "&per_page=100";
            List<RepoCommits.Commit> commitList = new ArrayList<>();
            try {
                for (Object c : ConnectorJson.list(api.get(path))) {
                    String url     = ConnectorJson.str(c, "html_url");
                    String message = ConnectorJson.str(c, "commit", "message");
                    Instant date   = ConnectorJson.time(ConnectorJson.at(c, "commit", "author", "date"));
                    // First line of commit message only
                    if (message != null) {
                        int nl = message.indexOf('\n');
                        if (nl > 0) message = message.substring(0, nl).strip();
                    }
                    commitList.add(new RepoCommits.Commit(url, message, date));
                }
            } catch (IOException e) {
                log.debug("Could not fetch commits for {}: {}", rname, e.getMessage());
            }
            if (!commitList.isEmpty()) commits.add(new RepoCommits(rname, repoUrl, commitList));
        }
        List<Object> prs     = new ArrayList<>(ConnectorJson.list(coll, "pullRequestContributions", "nodes"));
        List<Object> reviews = new ArrayList<>(ConnectorJson.list(coll, "pullRequestReviewContributions", "nodes"));
        return new Contributions(login, commits, prs, reviews, apiUrl);
    }

    // ── item builder ──────────────────────────────────────────────────────────

    private ItemEvents.Builder buildItem(Object pr, String me, Instant from, Instant to, boolean bootstrap) {
        String repo    = ConnectorJson.str(pr, "repository", "nameWithOwner");
        String id      = repo + "#" + ConnectorJson.str(pr, "number");
        boolean draft  = ConnectorJson.bool(pr, "isDraft");
        String prState = "MERGED".equals(ConnectorJson.str(pr, "state")) ? "merged"
                : draft ? "draft" : "open";
        List<Event> events = new ArrayList<>();
        // Reviews
        for (Object rv : ConnectorJson.list(pr, "reviews", "nodes")) {
            Instant at = ConnectorJson.time(ConnectorJson.at(rv, "submittedAt"));
            if (!inWindow(at, from, to)) continue;
            String who = ConnectorJson.str(rv, "author", "login");
            boolean byMe = me != null && me.equals(who);
            String rvState = ConnectorJson.str(rv, "state");
            String reviewState = rvState == null ? "commented" : rvState.toLowerCase();
            events.add(Event.withExtra(EventKind.REVIEW, who, byMe, at, reviewState,
                    ConnectorJson.str(rv, "url"), map2("review_state", reviewState)));
        }
        // PR-level comments
        for (Object c : ConnectorJson.list(pr, "comments", "nodes")) {
            Instant at = ConnectorJson.time(ConnectorJson.at(c, "createdAt"));
            if (!inWindow(at, from, to)) continue;
            String who = ConnectorJson.str(c, "author", "login");
            events.add(Event.withUrl(EventKind.COMMENT, who, me != null && me.equals(who), at,
                    ConnectorJson.excerpt(ConnectorJson.str(c, "body")), ConnectorJson.str(c, "url")));
        }
        // Review thread inline comments
        for (Object t : ConnectorJson.list(pr, "reviewThreads", "nodes")) {
            boolean resolved = ConnectorJson.bool(t, "isResolved");
            for (Object c : ConnectorJson.list(t, "comments", "nodes")) {
                Instant at   = ConnectorJson.time(ConnectorJson.at(c, "createdAt"));
                String who   = ConnectorJson.str(c, "author", "login");
                boolean byMe = me != null && me.equals(who);
                if (bootstrap) {
                    if (resolved || byMe) continue;
                } else {
                    if (!inWindow(at, from, to)) continue;
                }
                String path = ConnectorJson.str(c, "path");
                String line = ConnectorJson.str(c, "startLine");
                Map<String, String> extra = new LinkedHashMap<>();
                if (path != null) extra.put("file", path);
                if (line != null) extra.put("line", line);
                events.add(new Event(EventKind.INLINE_COMMENT, who, byMe,
                        at != null ? at : from,
                        ConnectorJson.excerpt(ConnectorJson.str(c, "body")),
                        ConnectorJson.str(c, "url"), extra));
            }
        }
        // CI rollup and push
        List<?> commits = ConnectorJson.list(pr, "commits", "nodes");
        if (!commits.isEmpty()) {
            Object c = ConnectorJson.at(commits.get(0), "commit");
            Instant pushedAt = ConnectorJson.time(ConnectorJson.at(c, "committedDate"));
            String commitUrl = ConnectorJson.str(c, "url");
            if (pushedAt != null && inWindow(pushedAt, from, to)) {
                events.add(Event.withExtra(EventKind.PUSH, me, true, pushedAt, "pushed commits",
                        commitUrl, map2("branch", "HEAD")));
            }
            String rollup = ConnectorJson.str(c, "statusCheckRollup", "state");
            if (rollup != null) {
                String ciState = switch (rollup) {
                    case "SUCCESS" -> "success";
                    case "FAILURE", "ERROR" -> "failure";
                    default -> "pending";
                };
                Instant ciAt = pushedAt != null ? pushedAt : from;
                String ciUrl = ciContextUrl(ConnectorJson.list(c, "statusCheckRollup", "contexts", "nodes"), ciState);
                events.add(Event.withExtra(EventKind.CI_UPDATE, "CI", false, ciAt, "CI: " + ciState,
                        ciUrl, map2("ci_state", ciState, "ci_url", ciUrl)));
            }
        }
        // Review requests targeting me
        for (Object rr : ConnectorJson.list(pr, "reviewRequests", "nodes")) {
            String requested = ConnectorJson.str(rr, "requestedReviewer", "login");
            if (me != null && me.equals(requested)) {
                events.add(Event.withExtra(EventKind.REVIEW_REQUEST, "requester", false, from,
                        "review requested from you", null, map2("requested_from", me)));
            }
        }
        events.sort((a, b) -> compareInstants(a.at(), b.at()));
        return new ItemEvents.Builder("github", name, id,
                ConnectorJson.str(pr, "title"), ConnectorJson.str(pr, "url"), resolveGitHubState(prState, draft), events);
    }

    private static String ciContextUrl(List<?> contexts, String ciState) {
        String fallback = null;
        for (Object ctx : contexts) {
            String url = ConnectorJson.str(ctx, "detailsUrl");
            if (url == null) url = ConnectorJson.str(ctx, "targetUrl");
            if (url == null) continue;
            if (fallback == null) fallback = url;
            if ("failure".equals(ciState)) {
                String conclusion = ConnectorJson.str(ctx, "conclusion");
                String state      = ConnectorJson.str(ctx, "state");
                if ("FAILURE".equals(conclusion) || "ERROR".equals(conclusion)
                        || "TIMED_OUT".equals(conclusion)
                        || "FAILURE".equals(state) || "ERROR".equals(state)) return url;
            }
        }
        return fallback;
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private boolean ignored(String repo) {
        if (repo == null) return false;
        for (String g : ignore)
            if (repo.matches(g.replace(".", "\\.").replace("*", ".*"))) return true;
        return false;
    }

    private static boolean inWindow(Instant at, Instant from, Instant to) {
        return at != null && !at.isBefore(from) && !at.isAfter(to);
    }

    private static int compareInstants(Instant a, Instant b) {
        if (a == null) return 1;
        if (b == null) return -1;
        return a.compareTo(b);
    }

    private static Map<String, String> map2(String... kv) {
        Map<String, String> m = new LinkedHashMap<>();
        for (int j = 0; j + 1 < kv.length; j += 2)
            if (kv[j + 1] != null) m.put(kv[j], kv[j + 1]);
        return m;
    }

    private static ItemState resolveGitHubState(String prState, boolean isDraft) {
        if (isDraft) return ItemState.of(ItemLifecycle.DRAFT, "draft");
        return switch (prState != null ? prState.toLowerCase() : "") {
            case "merged" -> ItemState.merged();
            case "closed" -> ItemState.closed();
            default       -> ItemState.of(ItemLifecycle.OPEN, "open");
        };
    }

    // ── debug logging ─────────────────────────────────────────────────────────

    private static void logEvent(String itemId, Event e) {
        if (!log.isDebugEnabled()) return;
        log.debug("event  item={} kind={} byMe={} at={} actor={} summary={}",
                itemId, e.kind(), e.byMe(),
                e.at() != null ? e.at().toString().substring(0, 19) : "?",
                e.actor(), e.summary());
    }

    private static void logItem(ItemEvents item) {
        if (!log.isDebugEnabled()) return;
        log.debug("item   id={} state={} lifecycle={} events={}",
                item.id(), item.state().displayName(),
                item.state().lifecycle(), item.events().size());
    }

    // ── raw payload debug ─────────────────────────────────────────────────────

    private static void writePayload(String name, Object data) {
        if (!log.isDebugEnabled()) return;
        try {
            java.nio.file.Path dir = java.nio.file.Path.of("/tmp/mss-payloads");
            java.nio.file.Files.createDirectories(dir);
            String json = io.github.elguardian.mcpsetstatus.commons.json.Json.write(data);
            java.nio.file.Files.writeString(dir.resolve(name + ".json"), json);
            log.debug("payload written to /tmp/mss-payloads/{}.json ({} chars)", name, json.length());
        } catch (Exception e) {
            log.debug("payload write failed for {}: {}", name, e.getMessage());
        }
    }
}
