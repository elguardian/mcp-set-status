package io.github.elguardian.mcpsetstatus.doc;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** Default Document implementation backed by a flat list of nodes. */
public final class SimpleDocument implements Document {

    private final List<Node> nodes;

    public SimpleDocument(List<Node> nodes) {
        this.nodes = List.copyOf(nodes);
    }

    @Override
    public List<Node> nodes() {
        return nodes;
    }

    @Override
    public Stream<Section> sections() {
        // Sections not supported for generated docs — only parsed Markdown carries sections.
        return Stream.empty();
    }

    @Override
    public Optional<Section> section(String headingText) {
        return Optional.empty();
    }

    @Override
    public Stream<Item> taskItems(Predicate<Section> sectionFilter) {
        return Stream.empty();
    }
}
