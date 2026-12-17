package io.github.elguardian.mcpsetstatus.status;

import io.github.elguardian.mcpsetstatus.doc.DocFormats;
import io.github.elguardian.mcpsetstatus.doc.Document;
import io.github.elguardian.mcpsetstatus.doc.Item;
import io.github.elguardian.mcpsetstatus.doc.Section;

import java.io.IOException;
import java.util.List;

/** Applies status-domain parsing rules over MdDoc (FYI exclusion, section names). */
final class TodoParser {

    private TodoParser() {}

    static List<String> uncheckedItems(String content) throws IOException {
        return DocFormats.markdownParser().parse(content)
                .taskItems(s -> !s.heading().toLowerCase().contains("fyi")
                        && !s.heading().toLowerCase().contains("no action"))
                .filter(item -> !item.checked())
                .map(Item::text)
                .toList();
    }

    static List<String> myTasksSection(String content) throws IOException {
        return DocFormats.markdownParser().parse(content)
                .section("My tasks")
                .stream()
                .flatMap(Section::items)
                .map(Item::text)
                .toList();
    }
}
