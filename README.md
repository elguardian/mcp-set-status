# mcp-set-status

An MCP server for developer productivity: daily status tracking, rollout journal, and event log across Jira, GitHub, and GitLab.

## Tools

### Status tools

| Tool | When to use |
|---|---|
| `daily_status` | Fetch events since the last mark — Jira issues, GitHub PRs, GitLab MRs with new activity. Read-only; does not advance the mark. |
| `create_todo` | Generate today's `TODO_YYYY-MM-DD.md`: new events + carry-forward unchecked items from yesterday. Advances the mark. First run bootstraps from all currently open items. |
| `add_task` | Append a manual task to today's TODO file. Unchecked tasks carry forward automatically to the next day. |
| `week_view` | Show what happened and what is pending in the last N days. Use `save=true` to write `WEEK_YYYY-WNN.md`. |
| `month_log` | Full evidence log for the current (or any past) month: PRs opened, reviews given, commits, Jira issues worked on. Use `save=true` to write `MONTH_YYYY-MM.md`. |
| `gather_issue` | Pull all data for a Jira issue (description, comments, links, changelog) into a `SESSION.md` file ready for AI analysis. |
| `set_secret` | Override a token at runtime without restarting the server. |

### Journal tools

| Tool | When to use |
|---|---|
| `save_events` | Append new Jira/GitHub/GitLab activity to the monthly rolling event log (`EVENTS_YYYY-MM.md`). Has its own mark, independent of `create_todo`. |
| `update_rollout` | Maintain `ROLLOUT.md` — one section per active work item with state, last activity, and manual notes. Preserves hand-written notes across regenerations. |
| `work_context` | Link a git branch to a Jira issue. Auto-detects the branch from `.git/HEAD`. Query without `jira_key` to list all active contexts. |

## Suggested daily workflow

```
Morning
  1. create_todo          → today's TODO with carry-forward + new events
  2. update_rollout       → refresh ROLLOUT.md for a full active-work picture
  3. save_events          → persist the event log for the record

During the day
  4. add_task             → capture anything new
  5. work_context         → register branch when starting work on an issue
  6. gather_issue         → pull full context before diving into a ticket

Weekly / monthly
  7. week_view  --save    → archive the week
  8. month_log  --save    → evidence log for performance review
```

## Output files

All files land under `~/.mcp-set-status/todos/` by default (override with `todo_dir` / `journal_dir` in any tool call, or in the config).

```
~/.mcp-set-status/todos/
  ROLLOUT.md                    ← active work, one section per item
  work-contexts.json            ← branch → Jira key linkages
  2026/
    12/
      TODO_2026-12-16.md        ← daily TODO
      WEEK_2026-W51.md          ← weekly retrospective
      MONTH_2026-12.md          ← monthly evidence log
      EVENTS_2026-12.md         ← rolling event log
```

## Configuration

Create `~/.mcp-set-status/status.json`:

```json
{
  "jira": [
    {
      "url": "https://issues.redhat.com",
      "token_env": "JIRA_API_TOKEN",
      "user_env": "JIRA_EMAIL"
    }
  ],
  "github": [
    {
      "api_url": "https://api.github.com",
      "token_env": "GITHUB_TOKEN"
    }
  ],
  "gitlab": [
    {
      "url": "https://gitlab.example.com",
      "token_env": "GITLAB_TOKEN"
    }
  ],
  "todo_dir": "~/.mcp-set-tools/todos"
}
```

Set the named environment variables (or put `KEY=VALUE` lines in `~/.mcp-set-tools/secrets.env`).

The `jql` field on a Jira instance overrides the default query (assigned-to-me open issues). The `ignore_repos` list on a GitHub instance skips repositories by name.

## Build

Requires Java 17+ and Maven 3.9+.

```bash
mvn package -DskipTests
```

The fat JAR is at `apps/mcp-set-status-mcp/target/mcp-set-status-mcp.jar`.

## Wire as an MCP server

Add to your MCP client config (e.g. `~/.claude/mcp_servers.json` for Claude Code):

```json
{
  "mcp-set-status": {
    "type": "stdio",
    "command": "java",
    "args": [
      "-jar",
      "/path/to/mcp-set-status-mcp.jar"
    ],
    "env": {
      "JIRA_API_TOKEN": "...",
      "JIRA_EMAIL": "...",
      "GITHUB_TOKEN": "..."
    }
  }
}
```

Tokens can also live in `~/.mcp-set-tools/secrets.env` as `KEY=VALUE` lines; the server reads that file on startup.

## State files

| File | Purpose |
|---|---|
| `~/.mcp-set-status/status.json` | Config (Jira / GitHub / GitLab instances) |
| `~/.mcp-set-status/status-state.json` | Mark for `daily_status` / `create_todo` |
| `~/.mcp-set-status/journal-state.json` | Mark for `save_events` |
| `~/.mcp-set-status/todos/work-contexts.json` | Active work contexts |

The server falls back to `~/.mcp-set-tools/status.json` if it exists, so existing installs keep working without migration. Set `MCPSETSTATUS_CONFIG` to point at a custom config path.

Delete a state file to force a full re-bootstrap on the next run.

## Notes for AI agents

- Run `daily_status` before `create_todo` when you need to inspect events first without committing the mark.
- `update_rollout` with `dry_run=true` previews the new `ROLLOUT.md` without writing it — useful to show the user before committing.
- `work_context` without `jira_key` answers "what am I currently working on?" — check it before diving into an issue.
- `gather_issue` writes a `SESSION.md` file; read that file into context before analysing the issue rather than querying Jira field by field.
- Marks are independent: `save_events` and `create_todo` can be called in any order without one stealing the other's events.
