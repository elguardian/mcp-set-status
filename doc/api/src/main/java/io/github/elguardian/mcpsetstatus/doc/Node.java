package io.github.elguardian.mcpsetstatus.doc;

/** Base of the document AST — every element accepts a visitor. */
public interface Node {
    <R> R accept(DocVisitor<R> visitor);
}
