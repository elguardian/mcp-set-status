package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.Block;
import io.github.elguardian.mcpsetstatus.doc.Inline;
import io.github.elguardian.mcpsetstatus.doc.Item;
import io.github.elguardian.mcpsetstatus.doc.Section;
import io.github.elguardian.mcpsetstatus.doc.markdown.MdShared;
import org.commonmark.node.*;
// Use FQN for our Document to avoid clash with org.commonmark.node.Document

import java.util.ArrayList;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Entry point: build, parse, query and mutate CommonMark markdown documents. */
public final class MdDoc {

    private final Document document;

    private MdDoc(Document document) {
        this.document = document;
    }

    // ── factories ─────────────────────────────────────────────────────────────

    public static MdDoc create() {
        return new MdDoc(new Document());
    }

    public static MdDoc parse(String markdown) {
        return new MdDoc((Document) MdShared.PARSER.parse(markdown != null ? markdown : ""));
    }

    // ── build ─────────────────────────────────────────────────────────────────

    public MdDoc h(int level, String text) {
        document.appendChild(MdShared.heading(level, text));
        return this;
    }

    public MdDoc h1(String text) { document.appendChild(MdShared.heading(1, text)); return this; }
    public MdDoc h2(String text) { document.appendChild(MdShared.heading(2, text)); return this; }
    public MdDoc h3(String text) { document.appendChild(MdShared.heading(3, text)); return this; }

    public MdDoc para(Consumer<Inline> content) {
        Paragraph p = new Paragraph();
        content.accept(new MdInline(p));
        document.appendChild(p);
        return this;
    }

    public MdDoc taskList(Consumer<io.github.elguardian.mcpsetstatus.doc.List> content) {
        MdList list = new MdList();
        content.accept(list);
        document.appendChild(list.node);
        return this;
    }

    public MdDoc list(Consumer<io.github.elguardian.mcpsetstatus.doc.List> content) {
        MdList list = new MdList();
        content.accept(list);
        document.appendChild(list.node);
        return this;
    }

    public MdDoc quote(Consumer<Block> content) {
        MdBlock block = new MdBlock();
        content.accept(block);
        BlockQuote bq = new BlockQuote();
        bq.appendChild(block.paragraph);
        document.appendChild(bq);
        return this;
    }

    public MdDoc rule() {
        document.appendChild(new ThematicBreak());
        return this;
    }

    public MdDoc raw(String verbatimMarkdown) {
        HtmlBlock block = new HtmlBlock();
        block.setLiteral(verbatimMarkdown != null ? verbatimMarkdown : "");
        document.appendChild(block);
        return this;
    }

    // ── query ─────────────────────────────────────────────────────────────────

    public Stream<Section> sections() {
        java.util.List<Section> sections = new ArrayList<>();
        for (Node block = document.getFirstChild(); block != null; block = block.getNext()) {
            if (block instanceof Heading h) sections.add(new MdSection(h));
        }
        return sections.stream();
    }

    public Optional<Section> section(String headingText) {
        return sections()
                .filter(s -> s.heading().equalsIgnoreCase(headingText.trim()))
                .findFirst();
    }

    public Stream<Item> taskItems(Predicate<Section> sectionFilter) {
        return sections().filter(sectionFilter).flatMap(Section::taskItems);
    }

    // ── mutate ────────────────────────────────────────────────────────────────

    public Section insertSectionBefore(int level, String newHeading, String... anchors) {
        Optional<Section> existing = section(newHeading);
        if (existing.isPresent()) return existing.get();

        Heading h = MdShared.heading(level, newHeading);
        BulletList list = MdShared.bulletList();

        Node anchor = null;
        outer:
        for (Node block = document.getFirstChild(); block != null; block = block.getNext()) {
            if (block instanceof Heading bh) {
                String text = MdShared.extractText(bh).toLowerCase();
                for (String a : anchors) {
                    if (text.startsWith(a.toLowerCase())) { anchor = block; break outer; }
                }
            }
        }

        if (anchor != null) {
            anchor.insertBefore(h);
            anchor.insertBefore(list);
        } else {
            document.appendChild(h);
            document.appendChild(list);
        }
        return new MdSection(h);
    }


    /** Called by MarkdownBuilder.build() to wrap this into a queryable Document. */
    public io.github.elguardian.mcpsetstatus.doc.Document build() {
        return new MarkdownDocument(this);
    }

    /** Package-private: used by MarkdownWriter and MarkdownDocument. */
    String render() {
        return MdShared.RENDERER.render(document);
    }

    org.commonmark.node.Document node() {
        return document;
    }
}
