package io.github.elguardian.mcpsetstatus.doc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Shared internal builder helpers — inline, block, list and item accumulate AST nodes.
 * Used by both AsciiDocBuilder and MarkdownBuilder (the AST is format-agnostic).
 */
public final class DocBuildHelpers {

    private DocBuildHelpers() {}

    public static final class InlineBuilder implements Inline {
        public final List<InlineNode> nodes = new ArrayList<>();

        @Override public Inline text(String t)           { if (t != null && !t.isEmpty()) nodes.add(new TextNode(t)); return this; }
        @Override public Inline link(String url, String l){ if (url != null) nodes.add(new LinkNode(url, l != null ? l : "")); return this; }
        @Override public Inline bold(String t)           { if (t != null && !t.isEmpty()) nodes.add(new BoldNode(t)); return this; }
        @Override public Inline italic(String t)         { if (t != null && !t.isEmpty()) nodes.add(new ItalicNode(t)); return this; }
        @Override public Inline code(String t)           { if (t != null && !t.isEmpty()) nodes.add(new CodeNode(t)); return this; }
        @Override public Inline raw(String t)            { if (t != null && !t.isEmpty()) nodes.add(new TextNode(t)); return this; }
    }

    public static final class BlockBuilder implements Block {
        public final List<InlineNode> nodes = new ArrayList<>();

        @Override public Block line(String text) {
            if (text != null && !text.isEmpty()) nodes.add(new TextNode(text));
            return this;
        }
        @Override public Block line(Consumer<Inline> content) {
            InlineBuilder b = new InlineBuilder();
            content.accept(b);
            nodes.addAll(b.nodes);
            if (!b.nodes.isEmpty()) nodes.add(new TextNode("\n"));
            return this;
        }
    }

    public static final class ListBuilder implements io.github.elguardian.mcpsetstatus.doc.List {
        public final java.util.List<TaskItemNode> items = new ArrayList<>();

        @Override public io.github.elguardian.mcpsetstatus.doc.List unchecked(String text)            { return item(false, text, null); }
        @Override public io.github.elguardian.mcpsetstatus.doc.List unchecked(Consumer<Item> builder) { return item(false, null, builder); }
        @Override public io.github.elguardian.mcpsetstatus.doc.List checked(String text)              { return item(true, text, null); }
        @Override public io.github.elguardian.mcpsetstatus.doc.List checked(Consumer<Item> builder)   { return item(true, null, builder); }
        @Override public io.github.elguardian.mcpsetstatus.doc.List item(String text)                 { return item(false, text, null); }
        @Override public io.github.elguardian.mcpsetstatus.doc.List item(Consumer<Item> builder)      { return item(false, null, builder); }

        @Override
        public io.github.elguardian.mcpsetstatus.doc.List item(Item prebuilt) {
            if (prebuilt instanceof ItemBuilder ib) items.add(ib.build());
            return this;
        }

        private io.github.elguardian.mcpsetstatus.doc.List item(boolean checked, String text, Consumer<Item> builder) {
            ItemBuilder ib = new ItemBuilder(checked);
            if (text != null) ib.text(text);
            if (builder != null) builder.accept(ib);
            items.add(ib.build());
            return this;
        }
    }

    public static final class ItemBuilder implements Item {
        public final boolean checked;
        public final InlineBuilder inline = new InlineBuilder();
        public final java.util.List<Node> subBlocks = new ArrayList<>();

        public ItemBuilder(boolean checked) { this.checked = checked; }

        @Override public Item text(String t)            { inline.text(t); return this; }
        @Override public Item link(String url, String l){ inline.link(url, l); return this; }
        @Override public Item bold(String t)            { inline.bold(t); return this; }
        @Override public Item italic(String t)          { inline.italic(t); return this; }
        @Override public Item code(String t)            { inline.code(t); return this; }
        @Override public Item quote(Consumer<Block> c)  {
            BlockBuilder bb = new BlockBuilder();
            c.accept(bb);
            subBlocks.add(new BlockQuoteNode(java.util.List.copyOf(bb.nodes)));
            return this;
        }

        @Override public boolean isTask()  { return true; }
        @Override public boolean checked() { return checked; }
        @Override public String text()     { return inline.nodes.stream().filter(n -> n instanceof TextNode t).map(n -> ((TextNode) n).text()).reduce("", String::concat); }
        @Override public String render()   { return (checked ? "- [x] " : "- [ ] ") + text(); }

        public TaskItemNode build() {
            return new TaskItemNode(checked, java.util.List.copyOf(inline.nodes), java.util.List.copyOf(subBlocks));
        }
    }
}
