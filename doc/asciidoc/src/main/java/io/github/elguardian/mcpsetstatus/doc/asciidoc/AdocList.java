package io.github.elguardian.mcpsetstatus.doc.asciidoc;

import io.github.elguardian.mcpsetstatus.doc.Item;

import java.util.ArrayList;
import java.util.function.Consumer;

/** Builds an AsciiDoc unordered list. */
final class AdocList implements io.github.elguardian.mcpsetstatus.markdown.List {

    private final java.util.List<AdocItem> items = new ArrayList<>();

    @Override
    public io.github.elguardian.mcpsetstatus.markdown.List unchecked(String text) {
        items.add((AdocItem) AdocItem.unchecked(text));
        return this;
    }

    @Override
    public io.github.elguardian.mcpsetstatus.markdown.List unchecked(Consumer<Item> builder) {
        AdocItem item = (AdocItem) AdocItem.unchecked(null);
        builder.accept(item);
        items.add(item);
        return this;
    }

    @Override
    public io.github.elguardian.mcpsetstatus.markdown.List checked(String text) {
        items.add((AdocItem) AdocItem.checked(text));
        return this;
    }

    @Override
    public io.github.elguardian.mcpsetstatus.markdown.List item(String text) {
        items.add((AdocItem) AdocItem.plain(text));
        return this;
    }

    @Override
    public io.github.elguardian.mcpsetstatus.markdown.List item(Consumer<Item> builder) {
        AdocItem item = (AdocItem) AdocItem.plain(null);
        builder.accept(item);
        items.add(item);
        return this;
    }

    @Override
    public io.github.elguardian.mcpsetstatus.markdown.List item(Item prebuilt) {
        if (prebuilt instanceof AdocItem ai) {
            items.add(ai);
        } else {
            // Wrap unknown item by re-rendering it as plain text
            items.add((AdocItem) AdocItem.plain(prebuilt.text()));
        }
        return this;
    }

    String render() {
        if (items.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (AdocItem item : items) sb.append(item.render()).append("\n");
        return sb.toString();
    }
}
