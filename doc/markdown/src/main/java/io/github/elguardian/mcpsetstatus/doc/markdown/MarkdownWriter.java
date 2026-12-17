package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.*;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/**
 * Renders a {@link Document} to CommonMark Markdown via the visitor pattern.
 *
 * <p>For documents produced by {@link MarkdownBuilder} (a {@link SimpleDocument}),
 * the visitor traverses the AST and writes Markdown syntax directly.
 * For documents produced by {@link MarkdownParser} (a {@link MarkdownDocument}),
 * rendering delegates to commonmark's own renderer so that parsed-then-modified
 * documents (e.g. after {@code insertSectionBefore}) round-trip correctly.
 */
public final class MarkdownWriter implements DocWriter, DocVisitor<Void> {

    private Writer out;

    @Override
    public void write(Document doc, OutputStream stream) throws IOException {
        if (doc instanceof MarkdownDocument md) {
            // Parsed document — delegate to commonmark's renderer for correct round-trip
            stream.write(md.mdDoc.render().getBytes(StandardCharsets.UTF_8));
            return;
        }
        this.out = new OutputStreamWriter(stream, StandardCharsets.UTF_8);
        visitDocument(doc);
        this.out.flush();
    }

    @Override
    public Void visitDocument(Document doc) {
        doc.nodes().forEach(n -> n.accept(this));
        return null;
    }

    @Override
    public Void visitHeading(HeadingNode h) {
        write("#".repeat(h.level()) + " " + h.text() + "\n\n");
        return null;
    }

    @Override
    public Void visitParagraph(ParagraphNode p) {
        p.content().forEach(n -> n.accept(this));
        write("\n\n");
        return null;
    }

    @Override
    public Void visitList(ListNode list) {
        list.items().forEach(item -> item.accept(this));
        write("\n");
        return null;
    }

    @Override
    public Void visitItem(TaskItemNode item) {
        if (item.checked())   write("- [x] ");
        else                  write("- [ ] ");
        item.content().forEach(n -> n.accept(this));
        write("\n");
        if (!item.subBlocks().isEmpty()) {
            item.subBlocks().forEach(n -> n.accept(this));
        }
        return null;
    }

    @Override
    public Void visitBlockQuote(BlockQuoteNode bq) {
        write("> ");
        bq.content().forEach(n -> n.accept(this));
        write("\n");
        return null;
    }

    @Override
    public Void visitRule(RuleNode r) {
        write("---\n\n");
        return null;
    }

    @Override
    public Void visitRaw(RawNode r) {
        write(r.verbatim());
        if (!r.verbatim().endsWith("\n")) write("\n");
        return null;
    }

    // ── inline nodes ──────────────────────────────────────────────────────────

    @Override public Void visitText(TextNode t)    { write(t.text()); return null; }
    @Override public Void visitLink(LinkNode l)    { write("[" + l.label() + "](" + l.url() + ")"); return null; }
    @Override public Void visitBold(BoldNode b)    { write("**" + b.text() + "**"); return null; }
    @Override public Void visitItalic(ItalicNode i){ write("_" + i.text() + "_"); return null; }
    @Override public Void visitCode(CodeNode c)    { write("`" + c.text() + "`"); return null; }

    private void write(String s) {
        try { out.write(s); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }
}
