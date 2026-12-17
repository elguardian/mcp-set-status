package io.github.elguardian.mcpsetstatus.doc;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Writes a {@link Document} to an output stream, using a visitor internally. */
public interface DocWriter {

    void write(Document doc, OutputStream out) throws IOException;

    default String render(Document doc) throws IOException {
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        write(doc, buf);
        return buf.toString(StandardCharsets.UTF_8);
    }
}
