package io.github.elguardian.mcpsetstatus.doc;

/**
 * SPI for pluggable document formats. Implementations register via
 * {@code META-INF/services/io.github.elguardian.mcpsetstatus.doc.DocFormatProvider}.
 *
 * <p>Each format module (doc-asciidoc, doc-markdown) provides one implementation.
 * {@link DocFormats} discovers all registered providers at runtime.
 */
public interface DocFormatProvider {

    /** Format identifier: {@code "asciidoc"} or {@code "markdown"}. */
    String format();

    DocBuilder createBuilder();

    DocWriter createWriter();

    /** May return {@code null} if this format does not support parsing. */
    DocParser createParser();
}
