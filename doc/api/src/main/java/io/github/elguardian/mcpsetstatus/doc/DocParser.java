package io.github.elguardian.mcpsetstatus.doc;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Parses a byte stream into a {@link Document}. */
public interface DocParser {

    Document parse(InputStream in) throws IOException;

    default Document parse(String text) throws IOException {
        return parse(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
    }
}
