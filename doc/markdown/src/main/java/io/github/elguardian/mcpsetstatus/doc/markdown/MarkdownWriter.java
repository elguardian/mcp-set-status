package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.Document;
import io.github.elguardian.mcpsetstatus.doc.DocWriter;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Renders a Markdown {@link Document} by delegating to commonmark's own renderer. */
public final class MarkdownWriter implements DocWriter {

    @Override
    public void write(Document doc, OutputStream out) throws IOException {
        if (!(doc instanceof MarkdownDocument md)) {
            throw new IllegalArgumentException("MarkdownWriter requires a document built by MarkdownBuilder or parsed by MarkdownParser");
        }
        out.write(md.mdDoc.render().getBytes(StandardCharsets.UTF_8));
    }
}
