package io.github.elguardian.mcpsetstatus.doc.asciidoc;

import io.github.elguardian.mcpsetstatus.doc.*;

/** ServiceLoader registration for the AsciiDoc format. */
public final class AsciiDocFormatProvider implements DocFormatProvider {

    @Override public String format()           { return "asciidoc"; }
    @Override public DocBuilder createBuilder() { return new AsciiDocBuilder(); }
    @Override public DocWriter createWriter()   { return new AsciiDocWriter(); }
    @Override public DocParser createParser()   { return null; } // generation only
}
