package net.onixary.migration;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import net.onixary.migration.mapping.CompositeMappings;
import net.onixary.migration.mapping.TinyMappings;
import net.onixary.migration.source.JavaSourceMigration;
import net.onixary.migration.source.MigratedSource;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.logging.Logger;

public final class MappingMigrationService {
    public record Summary(int files, int changed, int unchanged, int unresolved) {
    }

    private final Project project;
    private final Logger logger;

    public MappingMigrationService(Project project, Logger logger) {
        this.project = project;
        this.logger = logger;
    }

    public Summary migrate(Path projectDirectory, Path outputDirectory, List<String> requestedFiles,
                           Path loomMappings, String yarnCoordinate, List<Path> analysisClasspath, int sourceVersion) throws Exception {
        return migrate(projectDirectory, outputDirectory, requestedFiles, loomMappings, yarnCoordinate, analysisClasspath, List.of(), sourceVersion);
    }

    public Summary migrate(Path projectDirectory, Path outputDirectory, List<String> requestedFiles,
                           Path loomMappings, String yarnCoordinate, List<Path> analysisClasspath,
                           List<Path> projectSourceFiles, int sourceVersion) throws Exception {
        return migrate(projectDirectory, outputDirectory, requestedFiles, loomMappings, yarnCoordinate,
                analysisClasspath, projectSourceFiles, false, sourceVersion);
    }

    public Summary migrate(Path projectDirectory, Path outputDirectory, List<String> requestedFiles,
                           Path loomMappings, String yarnCoordinate, List<Path> analysisClasspath,
                           List<Path> projectSourceFiles, boolean skipUnresolved, int sourceVersion) throws Exception {
        Path temp = Files.createTempDirectory("ssc-mapping-migration-");
        try {
            Path projectRoot = projectDirectory.toRealPath();
            List<Path> selected = selectFiles(projectRoot, requestedFiles);
            Path output = outputDirectory.toAbsolutePath().normalize();
            validateOutput(projectRoot, output, selected);

            YarnCoordinate coordinate = YarnCoordinate.validate(yarnCoordinate, String.valueOf(project.findProperty("minecraft_version")));
            Path yarnMapping = resolveYarnMapping(coordinate, temp);
            TinyMappings yarn = TinyMappings.read(materializeTiny(yarnMapping, temp.resolve("yarn-mapping")));
            TinyMappings target = TinyMappings.read(loomMappings);
            CompositeMappings composite = CompositeMappings.compose(yarn, target);

            Path work = temp.resolve("analysis");
            Set<Path> selectedPaths = selected.stream().map(path -> path.toAbsolutePath().normalize()).collect(java.util.stream.Collectors.toSet());
            List<Path> unselectedProjectSources = projectSourceFiles.stream()
                    .filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().endsWith(".java"))
                    .map(path -> path.toAbsolutePath().normalize())
                    .filter(path -> !selectedPaths.contains(path))
                    .distinct()
                    .toList();
            List<MigratedSource> migrated = new JavaSourceMigration(composite, sourceVersion)
                    .migrate(selected, unselectedProjectSources, analysisClasspath, work, skipUnresolved);
            Path result = temp.resolve("result");
            Files.createDirectories(result);
            writeResult(result, projectRoot, migrated);
            publish(result, output);

            int changed = (int) migrated.stream().filter(MigratedSource::changed).count();
            int unresolved = migrated.stream().mapToInt(source -> source.unresolved().size()).sum();
            return new Summary(migrated.size(), changed, migrated.size() - changed, unresolved);
        } finally {
            deleteTree(temp);
        }
    }

    private List<Path> selectFiles(Path projectRoot, List<String> requestedFiles) throws IOException {
        Set<Path> unique = new java.util.LinkedHashSet<>();
        for (String requested : requestedFiles) {
            if (requested == null || requested.isBlank()) {
                continue;
            }
            Path supplied = Path.of(requested);
            Path candidate = supplied.isAbsolute() ? supplied : projectRoot.resolve(supplied);
            candidate = candidate.toAbsolutePath().normalize();
            if (!Files.isRegularFile(candidate)) {
                throw new IllegalArgumentException("Selected source is not a regular file: " + requested);
            }
            Path real = candidate.toRealPath();
            if (!real.startsWith(projectRoot)) {
                throw new IllegalArgumentException("Selected source is outside the project: " + requested);
            }
            if (!real.getFileName().toString().endsWith(".java")) {
                throw new IllegalArgumentException("Only .java source files can be migrated: " + requested);
            }
            unique.add(real);
        }
        if (unique.isEmpty()) {
            throw new IllegalArgumentException("No Java files were selected");
        }
        return new ArrayList<>(unique);
    }

    private static void validateOutput(Path projectRoot, Path output, List<Path> selected) {
        if (output.equals(projectRoot)) {
            throw new IllegalArgumentException("The migration output cannot be the project directory");
        }
        for (Path input : selected) {
            if (input.startsWith(output)) {
                throw new IllegalArgumentException("The migration output cannot contain an input source: " + input);
            }
        }
    }

    private Path resolveYarnMapping(YarnCoordinate coordinate, Path temp) throws IOException {
        Configuration detached = project.getConfigurations().detachedConfiguration(
                project.getDependencies().create(coordinate.artifactNotation())
        );
        detached.setTransitive(false);
        File artifact = detached.getFiles().stream().filter(File::isFile).findFirst()
                .orElseThrow(() -> new IOException("Fabric repository did not provide a Yarn v2 artifact for " + coordinate.artifactNotation()));
        return artifact.toPath();
    }

    private Path materializeTiny(Path artifact, Path workDirectory) throws IOException {
        byte[] header = new byte[4];
        int read;
        try (InputStream in = Files.newInputStream(artifact)) {
            read = in.read(header);
        }
        if (read >= 4 && header[0] == 'P' && header[1] == 'K' && header[2] == 3 && header[3] == 4) {
            Files.createDirectories(workDirectory);
            try (ZipFile zip = new ZipFile(artifact.toFile())) {
                ZipEntry entry = zip.stream().filter(e -> !e.isDirectory() && e.getName().endsWith(".tiny")).findFirst()
                        .orElseThrow(() -> new IOException("Yarn artifact contains no Tiny mapping: " + artifact.getFileName()));
                Path output = workDirectory.resolve("mappings.tiny");
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, output);
                }
                return output;
            }
        }
        return artifact;
    }

    private void writeResult(Path result, Path projectRoot, List<MigratedSource> migrated) throws IOException {
        StringBuilder manifest = new StringBuilder();
        manifest.append("{\n  \"schema\": 1,\n  \"sourceNamespace\": \"yarn\",\n  \"targetNamespace\": \"mojmap\",\n  \"files\": [\n");
        for (int i = 0; i < migrated.size(); i++) {
            MigratedSource source = migrated.get(i);
            Path relativeOutput = Path.of(source.outputRelativePath()).normalize();
            if (relativeOutput.isAbsolute() || relativeOutput.startsWith("..")) {
                throw new IOException("Unsafe migrated output path: " + source.outputRelativePath());
            }
            Path destination = result.resolve(relativeOutput);
            Files.createDirectories(destination.getParent());
            Files.writeString(destination, source.source(), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW);
            manifest.append("    {\"input\": \"").append(json(projectRoot.relativize(source.input())))
                    .append("\", \"output\": \"").append(json(relativeOutput))
                    .append("\", \"status\": \"").append(source.changed() ? "changed" : "unchanged")
                    .append("\", \"edits\": ").append(source.edits()).append(", \"unresolved\": [");
            for (int diagnostic = 0; diagnostic < source.unresolved().size(); diagnostic++) {
                manifest.append("\"").append(json(source.unresolved().get(diagnostic))).append("\"");
                if (diagnostic + 1 < source.unresolved().size()) {
                    manifest.append(", ");
                }
            }
            manifest.append("]}");
            if (i + 1 < migrated.size()) {
                manifest.append(',');
            }
            manifest.append('\n');
        }
        manifest.append("  ]\n}\n");
        Files.writeString(result.resolve("manifest.json"), manifest, StandardCharsets.UTF_8);
    }

    private static String json(Path path) {
        return json(path.toString().replace('\\', '/'));
    }

    private static String json(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r");
    }

    private void publish(Path completeResult, Path output) throws IOException {
        Path parent = output.getParent();
        if (parent == null) {
            throw new IOException("The output directory must have a parent: " + output);
        }
        Files.createDirectories(parent);
        if (Files.exists(output) && !Files.isRegularFile(output.resolve("manifest.json"))) {
            throw new IOException("Refusing to replace an existing directory not produced by this migration task: " + output);
        }
        Path staging = parent.resolve("." + output.getFileName() + ".staging-" + UUID.randomUUID());
        try {
            copyTree(completeResult, staging);
            if (Files.exists(output)) {
                deleteTree(output);
            }
            try {
                Files.move(staging, output, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(staging, output);
            }
        } finally {
            deleteTree(staging);
        }
    }

    private static void copyTree(Path source, Path target) throws IOException {
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.sorted().toList()) {
                Path destination = target.resolve(source.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(destination);
                } else {
                    Files.createDirectories(destination.getParent());
                    Files.copy(path, destination, StandardCopyOption.COPY_ATTRIBUTES);
                }
            }
        }
    }

    private static void deleteTree(Path root) {
        if (root == null || !Files.exists(root)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException ignored) {
            // Best-effort cleanup of temporary/previous task output.
        }
    }
}
