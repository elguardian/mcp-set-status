package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.DocParser;
import io.github.elguardian.mcpsetstatus.doc.Document;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Parses CommonMark Markdown from an {@link InputStream} into a queryable {@link Document}. */
public final class MarkdownParser implements DocParser {

    @Override
    public Document parse(InputStream in) throws IOException {
        String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        return new MarkdownDocument((MdDoc) MdDoc.parse(text));
    }
}
