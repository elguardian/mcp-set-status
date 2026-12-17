package io.github.elguardian.mcpsetstatus.status;


import io.github.elguardian.mcpsetstatus.doc.DocFormats;
import io.github.elguardian.mcpsetstatus.doc.Item;
import io.github.elguardian.mcpsetstatus.doc.Section;

import java.util.List;

/** Applies status-domain parsing rules over MdDoc (FYI exclusion, section names). */
final class TodoParser {

    private TodoParser() {}

    /** Unchecked task items from all sections except FYI / no-action sections. */
    static List<String> uncheckedItems(String content) {
        return DocFormats.markdownParser().parse(content)
                .taskItems(s -> !s.heading().toLowerCase().contains("fyi")
                        && !s.heading().toLowerCase().contains("no action"))
                .filter(item -> !item.checked())
                .map(Item::render)
                .toList();
    }

    /** All items (checked and unchecked) from the "My tasks" section. */
    static List<String> myTasksSection(String content) {
        return DocFormats.markdownParser().parse(content)
                .section("My tasks")
                .stream()
                .flatMap(Section::items)
                .map(Item::render)
                .toList();
    }
}
