package io.github.elguardian.mcpsettools.asciidoc;

import io.github.elguardian.mcpsettools.markdown.Block;
import io.github.elguardian.mcpsettools.markdown.Doc;
import io.github.elguardian.mcpsettools.markdown.Inline;
import io.github.elguardian.mcpsettools.markdown.Item;
import io.github.elguardian.mcpsettools.markdown.Section;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Fluent AsciiDoc document builder. No external dependencies — emits AsciiDoc syntax as strings.
 *
 * <p>Use {@link #create()} to get an instance. Call build methods, then {@link #render()}.
 *
 * <pre>
 * = Heading (h1)
 * == Section (h2)
 * === Subsection (h3)
 *
 * * [ ] unchecked task
 * * [x] checked task
 * * plain list item
 *
 * ____
 * blockquote
 * ____
 *
 * link:url[label]  *bold*  _italic_  `code`
 * </pre>
 */
public final class AdocDoc implements Doc {

    private final StringBuilder sb = new StringBuilder();

    private AdocDoc() {}

    public static Doc create() {
        return new AdocDoc();
    }

    // ── build ─────────────────────────────────────────────────────────────────

    @Override
    public Doc h(int level, String text) {
        sb.append("=".repeat(Math.max(1, level))).append(" ").append(safe(text)).append("\n\n");
        return this;
    }

    @Override public Doc h1(String text) { return h(1, text); }
    @Override public Doc h2(String text) { return h(2, text); }
    @Override public Doc h3(String text) { return h(3, text); }

    @Override
    public Doc para(Consumer<Inline> content) {
        AdocInline inline = new AdocInline();
        content.accept(inline);
        String text = inline.render();
        if (!text.isBlank()) sb.append(text).append("\n\n");
        return this;
    }

    @Override
    public Doc taskList(Consumer<io.github.elguardian.mcpsettools.markdown.List> content) {
        AdocList list = new AdocList();
        content.accept(list);
        String rendered = list.render();
        if (!rendered.isBlank()) sb.append(rendered).append("\n");
        return this;
    }

    @Override
    public Doc list(Consumer<io.github.elguardian.mcpsettools.markdown.List> content) {
        return taskList(content);
    }

    @Override
    public Doc quote(Consumer<Block> content) {
        AdocBlock block = new AdocBlock();
        content.accept(block);
        String text = block.render();
        if (!text.isBlank()) sb.append("____\n").append(text).append("\n____\n\n");
        return this;
    }

    @Override
    public Doc rule() {
        sb.append("'''\n\n");
        return this;
    }

    @Override
    public Doc raw(String verbatim) {
        if (verbatim != null && !verbatim.isBlank()) sb.append(verbatim).append("\n\n");
        return this;
    }

    // ── query / mutate — not supported for generation-only doc ────────────────

    @Override
    public Stream<Section> sections() { return Stream.empty(); }

    @Override
    public Optional<Section> section(String headingText) { return Optional.empty(); }

    @Override
    public Stream<Item> taskItems(Predicate<Section> sectionFilter) { return Stream.empty(); }

    @Override
    public Section insertSectionBefore(int level, String newHeading, String... anchors) {
        throw new UnsupportedOperationException("AdocDoc is generation-only; parsing is not supported");
    }

    // ── output ────────────────────────────────────────────────────────────────

    @Override
    public String render() {
        return sb.toString();
    }

    static String safe(String s) {
        return s != null ? s : "";
    }
}
