package io.github.elguardian.mcpsettools.journal.tool;

import java.util.List;

import io.github.elguardian.mcpsettools.tool.Tool;
import io.github.elguardian.mcpsettools.tool.ToolContext;
import io.github.elguardian.mcpsettools.tool.ToolProvider;

/** The tools of mcp-set-status-tool-journal. */
public final class JournalToolProvider implements ToolProvider {

    @Override
    public String id() {
        return "journal";
    }

    @Override
    public List<Tool> tools(ToolContext context) {
        return new JournalTools().tools();
    }

    @Override
    public String instructions() {
        return """
                Rollout journal: save_events appends a dated event log of all Jira/GitHub/GitLab \
                activity to a monthly file; update_rollout maintains ROLLOUT.md with one section \
                per active work item and its current status; work_context links a git branch to a \
                Jira issue and records what you are actively working on.""";
    }
}
