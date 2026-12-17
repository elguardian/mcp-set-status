package io.github.elguardian.mcpsetstatus.doc;

import java.util.function.Consumer;

/**
 * Fluent document builder. Call build methods, then {@link #build()} to produce
 * the immutable {@link Document} AST.
 *
 * <p>Use {@link io.github.elguardian.mcpsetstatus.doc.DocFormats} to get an instance:
 * <pre>
 *   Document doc = DocFormats.asciidoc().h1("Title").h2("Section").build();
 *   String out = DocFormats.asciidocWriter().render(doc);
 * </pre>
 */
public interface DocBuilder {

    DocBuilder h(int level, String text);
    DocBuilder h1(String text);
    DocBuilder h2(String text);
    DocBuilder h3(String text);
    DocBuilder para(Consumer<Inline> content);
    DocBuilder taskList(Consumer<List> content);
    DocBuilder list(Consumer<List> content);
    DocBuilder quote(Consumer<Block> content);
    DocBuilder rule();
    DocBuilder raw(String verbatim);

    /** Seals the builder and returns the immutable document. */
    Document build();
}
