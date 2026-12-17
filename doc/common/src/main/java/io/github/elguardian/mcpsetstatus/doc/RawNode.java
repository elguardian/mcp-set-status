package io.github.elguardian.mcpsetstatus.doc;
public record RawNode(String verbatim) implements Node {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitRaw(this); }
}
