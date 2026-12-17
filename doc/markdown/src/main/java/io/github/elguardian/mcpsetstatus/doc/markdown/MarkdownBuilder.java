package io.github.elguardian.mcpsetstatus.doc.markdown;

import io.github.elguardian.mcpsetstatus.doc.*;

import java.util.function.Consumer;

/**
 * Builds a {@link Document} whose nodes can be rendered as CommonMark Markdown.
 * Delegates to {@link MdDoc} internally.
 */
public final class MarkdownBuilder implements DocBuilder {

    private final MdDoc delegate = (MdDoc) MdDoc.create();

    @Override public DocBuilder h(int level, String text) { delegate.h(level, text); return this; }
    @Override public DocBuilder h1(String t) { delegate.h1(t); return this; }
    @Override public DocBuilder h2(String t) { delegate.h2(t); return this; }
    @Override public DocBuilder h3(String t) { delegate.h3(t); return this; }

    @Override public DocBuilder para(Consumer<Inline> c) { delegate.para(c); return this; }
    @Override public DocBuilder taskList(Consumer<List> c) { delegate.taskList(c); return this; }
    @Override public DocBuilder list(Consumer<List> c)    { delegate.list(c); return this; }
    @Override public DocBuilder quote(Consumer<Block> c)  { delegate.quote(c); return this; }
    @Override public DocBuilder rule()           { delegate.rule(); return this; }
    @Override public DocBuilder raw(String text) { delegate.raw(text); return this; }

    @Override
    public Document build() {
        return new MarkdownDocument(delegate);
    }
}
