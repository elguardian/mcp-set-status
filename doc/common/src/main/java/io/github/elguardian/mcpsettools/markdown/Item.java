package io.github.elguardian.mcpsettools.markdown;

import java.util.function.Consumer;

/** A list item — task (checked or unchecked) or plain. */
public interface Item {

    // ── factories ─────────────────────────────────────────────────────────────

    /** @deprecated Use {@code MdItem.unchecked(text)} or {@code AdocItem.unchecked(text)}. */
    @Deprecated static Item unchecked(String text)     { throw new UnsupportedOperationException("Use MdItem or AdocItem"); }
    @Deprecated static Item checked(String text)       { throw new UnsupportedOperationException("Use MdItem or AdocItem"); }
    @Deprecated static Item plain(String text)         { throw new UnsupportedOperationException("Use MdItem or AdocItem"); }
    @Deprecated static Item parse(String markdownLine) { throw new UnsupportedOperationException("Use MdItem.parse()"); }

    // ── inline builder ────────────────────────────────────────────────────────

    Item text(String text);
    Item link(String url, String label);
    Item bold(String text);
    Item italic(String text);
    Item code(String text);
    Item quote(Consumer<Block> content);

    // ── query ─────────────────────────────────────────────────────────────────

    boolean isTask();
    boolean checked();
    String text();
    String render();
}
