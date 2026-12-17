package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.*;

/** ServiceLoader registration for the Markdown format. */
public final class MarkdownFormatProvider implements DocFormatProvider {

    @Override public String format()           { return "markdown"; }
    @Override public DocBuilder createBuilder() { return new MarkdownBuilder(); }
    @Override public DocWriter createWriter()   { return new MarkdownWriter(); }
    @Override public DocParser createParser()   { return new MarkdownParser(); }
}
