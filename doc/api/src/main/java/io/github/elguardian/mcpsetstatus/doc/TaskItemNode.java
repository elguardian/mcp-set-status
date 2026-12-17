package io.github.elguardian.mcpsetstatus.doc;
import java.util.List;
public record TaskItemNode(boolean checked, List<InlineNode> content, List<Node> subBlocks) implements Node {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitItem(this); }
}
