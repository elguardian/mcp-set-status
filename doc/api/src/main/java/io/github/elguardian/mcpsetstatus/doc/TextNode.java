package io.github.elguardian.mcpsetstatus.doc;
public record TextNode(String text) implements InlineNode {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitText(this); }
}
