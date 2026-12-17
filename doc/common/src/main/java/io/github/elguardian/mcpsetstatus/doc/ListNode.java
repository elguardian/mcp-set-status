package io.github.elguardian.mcpsetstatus.doc;
import java.util.List;
public record ListNode(List<TaskItemNode> items) implements Node {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitList(this); }
}
