package net.onixary.migration.source;

import java.nio.file.Path;
import java.util.List;

public final class MigrationException extends Exception {
    public record Problem(Path file, long line, long column, String message) {
        @Override
        public String toString() {
            String location = file == null ? "<migration>" : file.toString();
            if (line > 0) {
                location += ':' + Long.toString(line);
                if (column > 0) {
                    location += ':' + Long.toString(column);
                }
            }
            return location + ": " + message;
        }
    }

    private final List<Problem> problems;

    public MigrationException(String message) {
        this(List.of(new Problem(null, -1, -1, message)));
    }

    public MigrationException(String message, Throwable cause) {
        super(message, cause);
        this.problems = List.of(new Problem(null, -1, -1, message));
    }

    public MigrationException(List<Problem> problems) {
        this.problems = List.copyOf(problems);
    }

    public List<Problem> problems() {
        return problems;
    }

    @Override
    public String getMessage() {
        return problems.stream().map(Problem::toString).reduce((a, b) -> a + System.lineSeparator() + b).orElse("Mapping migration failed");
    }
}
