package io.github.elguardian.mcpsetstatus.doc;
public record RuleNode() implements Node {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitRule(this); }
}
