package io.github.elguardian.mcpsetstatus.doc;
import java.util.List;
public record BlockQuoteNode(List<InlineNode> content) implements Node {
    @Override public <R> R accept(DocVisitor<R> v) { return v.visitBlockQuote(this); }
}
