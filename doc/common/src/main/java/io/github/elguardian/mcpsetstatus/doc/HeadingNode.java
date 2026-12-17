package io.github.elguardian.mcpsetstatus.doc;
public record HeadingNode(int level, String text) implements Node {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitHeading(this); }
}
