package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.*;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Document adapter over {@link MdDoc} — supports query methods (sections, taskItems)
 * backed by the commonmark AST. Rendering is handled by {@link MarkdownWriter}.
 */
public final class MarkdownDocument implements Document {

    public final MdDoc mdDoc;

    MarkdownDocument(MdDoc mdDoc) { this.mdDoc = mdDoc; }

    /** Not populated — use {@link MarkdownWriter} to render. */
    @Override public List<Node> nodes() { return List.of(); }

    @Override public Stream<Section> sections()          { return mdDoc.sections(); }
    @Override public Optional<Section> section(String h) { return mdDoc.section(h); }
    @Override public Stream<Item> taskItems(Predicate<Section> f) { return mdDoc.taskItems(f); }
    @Override public Section insertSectionBefore(int level, String newHeading, String... anchors) {
        return mdDoc.insertSectionBefore(level, newHeading, anchors);
    }
}
