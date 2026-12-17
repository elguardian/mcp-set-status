package io.github.elguardian.mcpsetstatus.doc;
public record CodeNode(String text) implements InlineNode {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitCode(this); }
}
