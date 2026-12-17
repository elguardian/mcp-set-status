package io.github.elguardian.mcpsetstatus.doc.asciidoc;

import io.github.elguardian.mcpsetstatus.doc.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Builds a {@link Document} whose nodes can be rendered by {@link AsciiDocWriter}. */
public final class AsciiDocBuilder implements DocBuilder {

    private final List<Node> nodes = new ArrayList<>();

    @Override public DocBuilder h(int level, String text) { nodes.add(new HeadingNode(Math.max(1, level), safe(text))); return this; }
    @Override public DocBuilder h1(String t) { return h(1, t); }
    @Override public DocBuilder h2(String t) { return h(2, t); }
    @Override public DocBuilder h3(String t) { return h(3, t); }

    @Override
    public DocBuilder para(Consumer<Inline> content) {
        InlineBuilder b = new InlineBuilder();
        content.accept(b);
        if (!b.nodes.isEmpty()) nodes.add(new ParagraphNode(List.copyOf(b.nodes)));
        return this;
    }

    @Override
    public DocBuilder taskList(Consumer<List> content) {
        return addList(content);
    }

    @Override
    public DocBuilder list(Consumer<List> content) {
        return addList(content);
    }

    private DocBuilder addList(Consumer<List> content) {
        ListBuilder lb = new ListBuilder();
        content.accept(lb);
        if (!lb.items.isEmpty()) nodes.add(new ListNode(java.util.Collections.unmodifiableList(lb.items)));
        return this;
    }

    @Override
    public DocBuilder quote(Consumer<Block> content) {
        BlockBuilder bb = new BlockBuilder();
        content.accept(bb);
        nodes.add(new BlockQuoteNode(List.copyOf(bb.nodes)));
        return this;
    }

    @Override public DocBuilder rule()           { nodes.add(new RuleNode()); return this; }
    @Override public DocBuilder raw(String text) { if (text != null && !text.isBlank()) nodes.add(new RawNode(text)); return this; }

    @Override
    public Document build() {
        return new SimpleDocument(nodes);
    }

    // ── internal builder helpers ──────────────────────────────────────────────

    static final class InlineBuilder implements Inline {
        final List<InlineNode> nodes = new ArrayList<>();

        @Override public Inline text(String t)           { if (t != null && !t.isEmpty()) nodes.add(new TextNode(t)); return this; }
        @Override public Inline link(String url, String label) { if (url != null) nodes.add(new LinkNode(url, safe(label))); return this; }
        @Override public Inline bold(String t)           { if (t != null && !t.isEmpty()) nodes.add(new BoldNode(t)); return this; }
        @Override public Inline italic(String t)         { if (t != null && !t.isEmpty()) nodes.add(new ItalicNode(t)); return this; }
        @Override public Inline code(String t)           { if (t != null && !t.isEmpty()) nodes.add(new CodeNode(t)); return this; }
        @Override public Inline raw(String t)            { if (t != null && !t.isEmpty()) nodes.add(new TextNode(t)); return this; }
    }

    static final class BlockBuilder implements Block {
        final List<InlineNode> nodes = new ArrayList<>();

        @Override public Block line(String text) { if (text != null && !text.isEmpty()) nodes.add(new TextNode(text)); return this; }
        @Override public Block line(Consumer<Inline> content) {
            InlineBuilder b = new InlineBuilder();
            content.accept(b);
            nodes.addAll(b.nodes);
            if (!b.nodes.isEmpty()) nodes.add(new TextNode("\n"));
            return this;
        }
    }

    static final class ListBuilder implements List {
        final java.util.List<TaskItemNode> items = new ArrayList<>();

        @Override public List unchecked(String text)              { return item(false, text, null); }
        @Override public List unchecked(Consumer<Item> builder)   { return item(false, null, builder); }
        @Override public List checked(String text)                { return item(true, text, null); }
        @Override public List item(String text)                   { return item(false, text, null); }
        @Override public List item(Consumer<Item> builder)        { return item(false, null, builder); }

        @Override
        public List item(Item prebuilt) {
            if (prebuilt instanceof ItemBuilder ib) {
                items.add(ib.build());
            }
            return this;
        }

        private List item(boolean checked, String text, Consumer<Item> builder) {
            ItemBuilder ib = new ItemBuilder(checked);
            if (text != null) ib.text(text);
            if (builder != null) builder.accept(ib);
            items.add(ib.build());
            return this;
        }
    }

    static final class ItemBuilder implements Item {
        private final boolean checked;
        private final InlineBuilder inline = new InlineBuilder();
        private final java.util.List<Node> subBlocks = new ArrayList<>();

        ItemBuilder(boolean checked) { this.checked = checked; }

        @Override public Item text(String t)           { inline.text(t); return this; }
        @Override public Item link(String url, String l){ inline.link(url, l); return this; }
        @Override public Item bold(String t)           { inline.bold(t); return this; }
        @Override public Item italic(String t)         { inline.italic(t); return this; }
        @Override public Item code(String t)           { inline.code(t); return this; }
        @Override public Item quote(Consumer<Block> c) {
            BlockBuilder bb = new BlockBuilder();
            c.accept(bb);
            subBlocks.add(new BlockQuoteNode(List.copyOf(bb.nodes)));
            return this;
        }

        @Override public boolean isTask()  { return true; }
        @Override public boolean checked() { return checked; }
        @Override public String text()     { return inline.nodes.stream().filter(n -> n instanceof TextNode t).map(n -> ((TextNode) n).text()).reduce("", String::concat); }
        @Override public String render()   { return (checked ? "* [x] " : "* [ ] ") + text(); }

        TaskItemNode build() {
            return new TaskItemNode(checked, List.copyOf(inline.nodes), List.copyOf(subBlocks));
        }
    }

    private static String safe(String s) { return s != null ? s : ""; }
}
