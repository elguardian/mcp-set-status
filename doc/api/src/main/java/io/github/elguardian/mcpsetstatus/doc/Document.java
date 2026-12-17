package io.github.elguardian.mcpsetstatus.doc;

import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Immutable document AST — the result of a {@link DocBuilder}. Can be visited and queried. */
public interface Document {

    java.util.List<Node> nodes();

    // ── query ─────────────────────────────────────────────────────────────────

    Stream<Section> sections();
    Optional<Section> section(String headingText);
    Stream<Item> taskItems(Predicate<Section> sectionFilter);

    /** Finds or inserts a section — only supported by parsed documents (MarkdownDocument). */
    default Section insertSectionBefore(int level, String newHeading, String... anchors) {
        throw new UnsupportedOperationException("insertSectionBefore is only supported by MarkdownDocument");
    }

    // ── visitor entry point ───────────────────────────────────────────────────

    default <R> R accept(DocVisitor<R> visitor) {
        return visitor.visitDocument(this);
    }
}
