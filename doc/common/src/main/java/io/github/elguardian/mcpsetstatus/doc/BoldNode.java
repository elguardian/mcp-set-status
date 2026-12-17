package io.github.elguardian.mcpsetstatus.doc;
public record BoldNode(String text) implements InlineNode {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitBold(this); }
}
