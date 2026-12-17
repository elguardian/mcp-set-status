package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Builds a format-agnostic {@link Document} AST for rendering by {@link MarkdownWriter}.
 * Uses the same {@link DocBuildHelpers} as {@code AsciiDocBuilder} — the AST is format-agnostic,
 * the writer determines the output syntax.
 */
public final class MarkdownBuilder implements DocBuilder {

    private final List<Node> nodes = new ArrayList<>();

    @Override public DocBuilder h(int level, String text) { nodes.add(new HeadingNode(Math.max(1, level), safe(text))); return this; }
    @Override public DocBuilder h1(String t) { return h(1, t); }
    @Override public DocBuilder h2(String t) { return h(2, t); }
    @Override public DocBuilder h3(String t) { return h(3, t); }

    @Override
    public DocBuilder para(Consumer<Inline> content) {
        DocBuildHelpers.InlineBuilder b = new DocBuildHelpers.InlineBuilder();
        content.accept(b);
        if (!b.nodes.isEmpty()) nodes.add(new ParagraphNode(List.copyOf(b.nodes)));
        return this;
    }

    @Override public DocBuilder taskList(Consumer<io.github.elguardian.mcpsetstatus.doc.List> c) { return addList(c); }
    @Override public DocBuilder list(Consumer<io.github.elguardian.mcpsetstatus.doc.List> c)     { return addList(c); }

    private DocBuilder addList(Consumer<io.github.elguardian.mcpsetstatus.doc.List> content) {
        DocBuildHelpers.ListBuilder lb = new DocBuildHelpers.ListBuilder();
        content.accept(lb);
        if (!lb.items.isEmpty()) nodes.add(new ListNode(java.util.Collections.unmodifiableList(lb.items)));
        return this;
    }

    @Override
    public DocBuilder quote(Consumer<Block> content) {
        DocBuildHelpers.BlockBuilder bb = new DocBuildHelpers.BlockBuilder();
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

    private static String safe(String s) { return s != null ? s : ""; }
}
