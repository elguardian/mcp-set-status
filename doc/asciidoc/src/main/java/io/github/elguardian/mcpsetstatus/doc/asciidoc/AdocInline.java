package io.github.elguardian.mcpsetstatus.doc.asciidoc;

import io.github.elguardian.mcpsetstatus.doc.Inline;

/** Builds inline AsciiDoc content inside a paragraph or list item. */
final class AdocInline implements Inline {

    private final StringBuilder sb = new StringBuilder();

    @Override
    public Inline text(String text) {
        if (text != null && !text.isEmpty()) sb.append(escape(text));
        return this;
    }

    @Override
    public Inline link(String url, String displayText) {
        if (url != null) sb.append("link:").append(url).append("[").append(AdocDoc.safe(displayText)).append("]");
        return this;
    }

    @Override
    public Inline bold(String text) {
        if (text != null && !text.isEmpty()) sb.append("*").append(text).append("*");
        return this;
    }

    @Override
    public Inline italic(String text) {
        if (text != null && !text.isEmpty()) sb.append("_").append(text).append("_");
        return this;
    }

    @Override
    public Inline code(String text) {
        if (text != null && !text.isEmpty()) sb.append("`").append(text).append("`");
        return this;
    }

    @Override
    public Inline raw(String inlineText) {
        if (inlineText != null) sb.append(inlineText);
        return this;
    }

    String render() {
        return sb.toString();
    }

    /** Escape AsciiDoc special characters in plain text. */
    private static String escape(String s) {
        return s.replace("*", "\\*").replace("_", "\\_").replace("`", "\\`");
    }
}
