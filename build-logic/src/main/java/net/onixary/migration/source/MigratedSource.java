package net.onixary.migration.source;

import java.nio.file.Path;
import java.util.List;

public record MigratedSource(Path input, String outputRelativePath, String source, boolean changed, int edits, List<String> unresolved) {
}
