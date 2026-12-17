package io.github.elguardian.mcpsettools.asciidoc;

import io.github.elguardian.mcpsettools.markdown.Block;
import io.github.elguardian.mcpsettools.markdown.Inline;

import java.util.function.Consumer;

/** Builds block content (used in blockquotes and item sub-blocks). */
final class AdocBlock implements Block {

    private final StringBuilder sb = new StringBuilder();

    @Override
    public Block line(String text) {
        if (text != null && !text.isEmpty()) sb.append(text).append(" +\n");
        return this;
    }

    @Override
    public Block line(Consumer<Inline> content) {
        AdocInline inline = new AdocInline();
        content.accept(inline);
        String rendered = inline.render();
        if (!rendered.isEmpty()) sb.append(rendered).append(" +\n");
        return this;
    }

    String render() {
        // Strip trailing " +\n" from the last line so the block ends cleanly
        String s = sb.toString();
        if (s.endsWith(" +\n")) s = s.substring(0, s.length() - 3) + "\n";
        return s;
    }
}
