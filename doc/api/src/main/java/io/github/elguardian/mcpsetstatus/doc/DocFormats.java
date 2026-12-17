package io.github.elguardian.mcpsetstatus.doc;

import java.util.List;
import java.util.ServiceLoader;
import java.util.stream.StreamSupport;

/**
 * Thin factory — the single entry point for document building, parsing and writing.
 * Implementations are discovered at runtime via {@link DocFormatProvider} and ServiceLoader:
 * add {@code doc-asciidoc} and/or {@code doc-markdown} to the classpath.
 *
 * <pre>
 * // Build and render AsciiDoc:
 * Document doc = DocFormats.asciidoc().h1("Title").build();
 * String adoc = DocFormats.asciidocWriter().render(doc);
 *
 * // Parse and query Markdown:
 * Document parsed = DocFormats.markdownParser().parse(fileContent);
 * parsed.sections().forEach(...);
 * </pre>
 */
public final class DocFormats {

    private DocFormats() {}

    private static final List<DocFormatProvider> PROVIDERS =
            StreamSupport.stream(ServiceLoader.load(DocFormatProvider.class).spliterator(), false)
                    .toList();

    private static DocFormatProvider provider(String format) {
        return PROVIDERS.stream()
                .filter(p -> p.format().equals(format))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No doc format provider for '" + format + "'. "
                        + "Add mcp-set-status-doc-" + format + " to the classpath."));
    }

    // ── builders ──────────────────────────────────────────────────────────────

    public static DocBuilder asciidoc()  { return provider("asciidoc").createBuilder(); }
    public static DocBuilder markdown()  { return provider("markdown").createBuilder(); }

    // ── writers ───────────────────────────────────────────────────────────────

    public static DocWriter asciidocWriter()  { return provider("asciidoc").createWriter(); }
    public static DocWriter markdownWriter()  { return provider("markdown").createWriter(); }

    // ── parsers ───────────────────────────────────────────────────────────────

    public static DocParser markdownParser() {
        DocParser p = provider("markdown").createParser();
        if (p == null) throw new IllegalStateException("markdown format provider does not support parsing");
        return p;
    }
}
