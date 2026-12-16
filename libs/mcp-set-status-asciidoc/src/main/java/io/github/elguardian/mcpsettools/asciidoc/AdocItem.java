package io.github.elguardian.mcpsettools.asciidoc;

import io.github.elguardian.mcpsettools.markdown.Block;
import io.github.elguardian.mcpsettools.markdown.Item;

import java.util.function.Consumer;

/** An AsciiDoc list item — task (checked / unchecked) or plain. */
public final class AdocItem implements Item {

    enum Kind { CHECKED, UNCHECKED, PLAIN }

    private final Kind kind;
    private final AdocInline inline = new AdocInline();
    private String subBlock;

    private AdocItem(Kind kind, String initialText) {
        this.kind = kind;
        if (initialText != null && !initialText.isEmpty()) inline.text(initialText);
    }

    public static Item unchecked(String text) { return new AdocItem(Kind.UNCHECKED, text); }
    public static Item checked(String text)   { return new AdocItem(Kind.CHECKED,   text); }
    public static Item plain(String text)     { return new AdocItem(Kind.PLAIN,     text); }

    /** Re-parse is not supported — use the factories. */
    public static Item parse(String line) {
        if (line == null) return plain("");
        String t = line.strip();
        if (t.startsWith("* [x]") || t.startsWith("* [X]")) return unchecked(t.substring(5).strip());
        if (t.startsWith("* [ ]"))  return unchecked(t.substring(5).strip());
        if (t.startsWith("* "))     return plain(t.substring(2).strip());
        return plain(t);
    }

    // ── inline builder ────────────────────────────────────────────────────────

    @Override public Item text(String text)           { inline.text(text);        return this; }
    @Override public Item link(String url, String lbl){ inline.link(url, lbl);    return this; }
    @Override public Item bold(String text)           { inline.bold(text);        return this; }
    @Override public Item italic(String text)         { inline.italic(text);      return this; }
    @Override public Item code(String text)           { inline.code(text);        return this; }

    @Override
    public Item quote(Consumer<Block> content) {
        AdocBlock block = new AdocBlock();
        content.accept(block);
        subBlock = block.render();
        return this;
    }

    // ── query ─────────────────────────────────────────────────────────────────

    @Override public boolean isTask()  { return kind != Kind.PLAIN; }
    @Override public boolean checked() { return kind == Kind.CHECKED; }
    @Override public String text()     { return inline.render(); }

    @Override
    public String render() {
        StringBuilder sb = new StringBuilder("* ");
        if (kind == Kind.CHECKED)   sb.append("[x] ");
        else if (kind == Kind.UNCHECKED) sb.append("[ ] ");
        sb.append(inline.render());
        if (subBlock != null && !subBlock.isBlank()) {
            sb.append("\n+\n____\n").append(subBlock.strip()).append("\n____");
        }
        return sb.toString();
    }
}
