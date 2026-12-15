package net.onixary.migration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import net.onixary.migration.source.MappingFixture;
import org.gradle.api.Project;
import org.gradle.testfixtures.ProjectBuilder;
import org.junit.jupiter.api.Test;

class MappingMigrationServiceTest {
    private static final String COORDINATE = "net.fabricmc:yarn:1.21.1+build.3:v2";

    private Path temp;

    @org.junit.jupiter.api.BeforeEach
    void createTestWorkspace() throws IOException {
        // ProjectBuilder owns a user-home cache until the Gradle services are reclaimed.
        temp = Path.of("build/tmp/mapping-migration-service-tests", UUID.randomUUID().toString()).toAbsolutePath();
        Files.createDirectories(temp);
    }

    @Test
    void publishesCopiesManifestAndDeduplicatesSelection() throws Exception {
        Project project = project();
        Path projectDirectory = project.getProjectDir().toPath();
        Path targetJar = MappingFixture.writeTargetApi(temp.resolve("fixture"));
        Path targetMappings = MappingFixture.writeTiny(temp.resolve("fixture"), "target.tiny", MappingFixture.MOJMAP_TINY);
        Path input = projectDirectory.resolve("src/legacy/Example.java");
        Files.createDirectories(input.getParent());
        String original = """
                import yarn.api.OldEntity;
                class Example extends OldEntity { public void oldTick() { oldValue = oldScale(2); } }
                """;
        Files.writeString(input, original, StandardCharsets.UTF_8);

        Path output = projectDirectory.resolve("build/mapping-migration/yarn-to-mojmap");
        MappingMigrationService.Summary summary = new MappingMigrationService(project, project.getLogger()).migrate(
                projectDirectory, output,
                List.of("src/legacy/Example.java", "./src/legacy/Example.java"),
                targetMappings, COORDINATE, List.of(targetJar), 21);

        assertEquals(1, summary.files());
        assertEquals(1, summary.changed());
        assertEquals(original, Files.readString(input, StandardCharsets.UTF_8));
        Path migrated = output.resolve("Example.java");
        assertTrue(Files.isRegularFile(migrated));
        assertTrue(Files.readString(migrated).contains("void newTick()"));
        String manifest = Files.readString(output.resolve("manifest.json"));
        assertTrue(manifest.contains("\"input\": \"src/legacy/Example.java\""));
        assertTrue(manifest.contains("\"output\": \"Example.java\""));
        assertTrue(manifest.contains("\"status\": \"changed\""));
        assertFalse(manifest.contains("newTick"));
        assertFalse(manifest.contains("OldEntity"));

        MappingMigrationService.Summary repeated = new MappingMigrationService(project, project.getLogger()).migrate(
                projectDirectory, output, List.of("src/legacy/Example.java"), targetMappings, COORDINATE, List.of(targetJar), 21);
        assertEquals(1, repeated.files());
        assertTrue(Files.isRegularFile(output.resolve("manifest.json")));
        assertFalse(Files.exists(output.resolve("manifest.json.staging")));
    }

    @Test
    void failureLeavesNoPartialOutputAndRejectsFilesOutsideProject() throws Exception {
        Project project = project();
        Path projectDirectory = project.getProjectDir().toPath();
        Path targetJar = MappingFixture.writeTargetApi(temp.resolve("fixture"));
        Path targetMappings = MappingFixture.writeTiny(temp.resolve("fixture"), "target.tiny", MappingFixture.MOJMAP_TINY);
        Path input = projectDirectory.resolve("Broken.java");
        Files.writeString(input, "import yarn.api.OldEntity; class Broken { void x(OldEntity e) { e.missing(); } }", StandardCharsets.UTF_8);
        Path output = projectDirectory.resolve("failed-output");

        assertThrows(Exception.class, () -> new MappingMigrationService(project, project.getLogger()).migrate(
                projectDirectory, output, List.of("Broken.java"), targetMappings, COORDINATE, List.of(targetJar), 21));
        assertFalse(Files.exists(output));

        Path outside = temp.resolve("Outside.java");
        Files.writeString(outside, "class Outside {}", StandardCharsets.UTF_8);
        assertThrows(IllegalArgumentException.class, () -> new MappingMigrationService(project, project.getLogger()).migrate(
                projectDirectory, output, List.of(outside.toString()), targetMappings, COORDINATE, List.of(targetJar), 21));
        assertFalse(Files.exists(output));
    }

    private Project project() throws IOException {
        Path projectDirectory = temp.resolve("project");
        Files.createDirectories(projectDirectory);
        Project project = ProjectBuilder.builder().withProjectDir(projectDirectory.toFile()).build();
        project.getExtensions().getExtraProperties().set("minecraft_version", "1.21.1");
        Path repository = localRepository();
        project.getRepositories().maven(entry -> entry.setUrl(repository.toUri()));
        return project;
    }

    private Path localRepository() throws IOException {
        Path repository = temp.resolve("repo");
        Path version = repository.resolve("net/fabricmc/yarn/1.21.1+build.3");
        Files.createDirectories(version);
        String stem = "yarn-1.21.1+build.3";
        Files.writeString(version.resolve(stem + ".pom"), """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>net.fabricmc</groupId><artifactId>yarn</artifactId><version>1.21.1+build.3</version>
                </project>
                """, StandardCharsets.UTF_8);
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(version.resolve(stem + "-v2.jar")))) {
            out.putNextEntry(new ZipEntry("mappings/mappings.tiny"));
            out.write(MappingFixture.YARN_TINY.getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
        return repository;
    }
}
