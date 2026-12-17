package io.github.elguardian.mcpsetstatus.doc;

/**
 * Visitor over the document AST. All methods default to {@code null} so implementations
 * only override what they handle. Use {@code DocVisitor<Void>} for side-effecting visitors
 * (writers), {@code DocVisitor<String>} for renderers that return strings.
 */
public interface DocVisitor<R> {

    // ── block nodes ───────────────────────────────────────────────────────────

    default R visitDocument(Document doc) { return null; }
    default R visitHeading(HeadingNode node) { return null; }
    default R visitParagraph(ParagraphNode node) { return null; }
    default R visitList(ListNode node) { return null; }
    default R visitItem(TaskItemNode node) { return null; }
    default R visitBlockQuote(BlockQuoteNode node) { return null; }
    default R visitRule(RuleNode node) { return null; }
    default R visitRaw(RawNode node) { return null; }

    // ── inline nodes ──────────────────────────────────────────────────────────

    default R visitText(TextNode node) { return null; }
    default R visitLink(LinkNode node) { return null; }
    default R visitBold(BoldNode node) { return null; }
    default R visitItalic(ItalicNode node) { return null; }
    default R visitCode(CodeNode node) { return null; }
}
