package io.github.elguardian.mcpsetstatus.doc;

import java.util.function.Consumer;

/** Builds multi-line block content (used in blockquotes). */
public interface Block {
    Block line(String text);
    Block line(Consumer<Inline> content);
}
