package io.github.elguardian.mcpsetstatus.doc;
public record ItalicNode(String text) implements InlineNode {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitItalic(this); }
}
