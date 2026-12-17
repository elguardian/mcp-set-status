package io.github.elguardian.mcpsetstatus.doc.asciidoc;

import io.github.elguardian.mcpsetstatus.doc.*;

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

/** Renders a {@link Document} to AsciiDoc via the visitor pattern. */
public final class AsciiDocWriter implements DocWriter, DocVisitor<Void> {

    private Writer out;

    @Override
    public void write(Document doc, OutputStream stream) throws IOException {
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
        write("=".repeat(h.level()) + " " + h.text() + "\n\n");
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
        write("* ");
        if (item.checked())       write("[x] ");
        else if (!item.subBlocks().isEmpty() || item.content().stream().anyMatch(n -> true)) write("[ ] ");
        item.content().forEach(n -> n.accept(this));
        write("\n");
        if (!item.subBlocks().isEmpty()) {
            write("+\n");
            item.subBlocks().forEach(n -> n.accept(this));
        }
        return null;
    }

    @Override
    public Void visitBlockQuote(BlockQuoteNode bq) {
        write("____\n");
        bq.content().forEach(n -> n.accept(this));
        // strip trailing newline added by text nodes before closing delimiter
        write("\n____\n\n");
        return null;
    }

    @Override
    public Void visitRule(RuleNode r) {
        write("'''\n\n");
        return null;
    }

    @Override
    public Void visitRaw(RawNode r) {
        write(r.verbatim());
        if (!r.verbatim().endsWith("\n")) write("\n");
        write("\n");
        return null;
    }

    // ── inline nodes ──────────────────────────────────────────────────────────

    @Override public Void visitText(TextNode t)   { write(t.text()); return null; }
    @Override public Void visitLink(LinkNode l)   { write("link:" + l.url() + "[" + l.label() + "]"); return null; }
    @Override public Void visitBold(BoldNode b)   { write("*" + b.text() + "*"); return null; }
    @Override public Void visitItalic(ItalicNode i){ write("_" + i.text() + "_"); return null; }
    @Override public Void visitCode(CodeNode c)   { write("`" + c.text() + "`"); return null; }

    // ── helpers ───────────────────────────────────────────────────────────────

    private void write(String s) {
        try { out.write(s); } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }
}
