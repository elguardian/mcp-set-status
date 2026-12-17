package io.github.elguardian.mcpsetstatus.connectors;

import java.io.IOException;
import java.time.Instant;

public interface ContributingConnector extends Connector {
    Contributions fetchContributions(Instant from, Instant to)
            throws IOException, InterruptedException;
}
