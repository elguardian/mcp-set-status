package io.github.elguardian.mcpsetstatus.doc;

import io.github.elguardian.mcpsetstatus.doc.asciidoc.AsciiDocBuilder;
import io.github.elguardian.mcpsetstatus.doc.asciidoc.AsciiDocWriter;
import io.github.elguardian.mcpsetstatus.doc.markdown.MarkdownBuilder;
import io.github.elguardian.mcpsetstatus.doc.markdown.MarkdownParser;
import io.github.elguardian.mcpsetstatus.doc.markdown.MarkdownWriter;

/**
 * Thin factory — the single entry point for document building, parsing and writing.
 *
 * <pre>
 * // Build and render AsciiDoc:
 * Document doc = DocFormats.asciidoc().h1("Title").h2("Section").build();
 * String adoc = DocFormats.asciidocWriter().render(doc);
 *
 * // Build and render Markdown (e.g. for TODO files):
 * Document todo = DocFormats.markdown().h1("TODO").taskList(...).build();
 * String md = DocFormats.markdownWriter().render(todo);
 *
 * // Parse Markdown for carry-forward / query:
 * Document parsed = DocFormats.markdownParser().parse(fileContent);
 * parsed.sections().forEach(...);
 * </pre>
 */
public final class DocFormats {

    private DocFormats() {}

    // ── builders ──────────────────────────────────────────────────────────────

    /** Fresh AsciiDoc builder. */
    public static DocBuilder asciidoc()  { return new AsciiDocBuilder(); }

    /** Fresh Markdown builder. */
    public static DocBuilder markdown()  { return new MarkdownBuilder(); }

    // ── writers ───────────────────────────────────────────────────────────────

    /** Writer that renders a document built by {@link #asciidoc()} as AsciiDoc. */
    public static DocWriter asciidocWriter()  { return new AsciiDocWriter(); }

    /** Writer that renders a document built or parsed by the Markdown path as CommonMark. */
    public static DocWriter markdownWriter()  { return new MarkdownWriter(); }

    // ── parsers ───────────────────────────────────────────────────────────────

    /** Parser that reads CommonMark Markdown from an InputStream into a queryable Document. */
    public static DocParser markdownParser()  { return new MarkdownParser(); }
}
