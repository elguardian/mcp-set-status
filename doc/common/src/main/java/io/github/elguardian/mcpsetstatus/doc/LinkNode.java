package io.github.elguardian.mcpsetstatus.doc;
public record LinkNode(String url, String label) implements InlineNode {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitLink(this); }
}
