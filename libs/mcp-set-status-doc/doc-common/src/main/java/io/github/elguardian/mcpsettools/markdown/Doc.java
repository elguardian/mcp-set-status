package io.github.elguardian.mcpsettools.markdown;

import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Entry point for building, parsing, querying and mutating documents.
 * Use the implementation-specific factories ({@code MdDoc.create()}, {@code AdocDoc.create()})
 * rather than these interface-level defaults, which delegate to Markdown for backward compat.
 */
public interface Doc {

    // ── factories ─────────────────────────────────────────────────────────────

    /** @deprecated Use {@code MdDoc.create()} or {@code AdocDoc.create()} explicitly. */
    @Deprecated
    static Doc create()               { throw new UnsupportedOperationException("Use MdDoc.create() or AdocDoc.create()"); }
    static Doc parse(String markdown) { throw new UnsupportedOperationException("Use MdDoc.parse(markdown)"); }

    // ── build ─────────────────────────────────────────────────────────────────

    Doc h(int level, String text);
    Doc h1(String text);
    Doc h2(String text);
    Doc h3(String text);
    Doc para(Consumer<Inline> content);
    Doc taskList(Consumer<List> content);
    Doc list(Consumer<List> content);
    Doc quote(Consumer<Block> content);
    Doc rule();
    Doc raw(String verbatimMarkdown);

    // ── query ─────────────────────────────────────────────────────────────────

    Stream<Section> sections();
    Optional<Section> section(String headingText);
    Stream<Item> taskItems(Predicate<Section> sectionFilter);

    // ── mutate ────────────────────────────────────────────────────────────────

    Section insertSectionBefore(int level, String newHeading, String... anchors);

    // ── output ────────────────────────────────────────────────────────────────

    String render();
}
