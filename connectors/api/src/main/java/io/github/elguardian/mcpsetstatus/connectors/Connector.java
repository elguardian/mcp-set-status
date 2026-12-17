package io.github.elguardian.mcpsetstatus.connectors;

import java.io.IOException;
import java.util.List;

public interface Connector {
    String kind();
    String name();

    List<ItemEvents> fetch(FetchQuery query) throws IOException, InterruptedException;
}
