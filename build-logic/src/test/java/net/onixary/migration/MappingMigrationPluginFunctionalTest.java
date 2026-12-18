package net.onixary.migration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import net.onixary.migration.source.MappingFixture;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.junit.jupiter.api.Test;

class MappingMigrationPluginFunctionalTest {
    private static final String COORDINATE = "net.fabricmc:yarn:1.21.1+build.3:v2";

    @Test
    void registersAndRunsThePerFileTaskThroughTheGradleCli() throws IOException {
        Path project = Path.of("build/tmp/mapping-migration-functional", UUID.randomUUID().toString()).toAbsolutePath();
        Files.createDirectories(project);
        Path fixture = project.resolve("fixture");
        MappingFixture.writeTargetApi(fixture);
        Files.copy(fixture.resolve("target-api.jar"), project.resolve("target-api.jar"), StandardCopyOption.REPLACE_EXISTING);
        MappingFixture.writeTiny(project, "target.tiny", MappingFixture.MOJMAP_TINY);
        writeLocalRepository(project.resolve("repo"));
        Path source = project.resolve("src/legacy/Example.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, """
                package sample;
                import yarn.api.OldEntity;
                public class Example extends OldEntity {
                    public void oldTick() { oldValue = oldScale(2); removedOldApi(); }
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(project.resolve("settings.gradle"), "rootProject.name = 'migration-fixture'\n", StandardCharsets.UTF_8);
        Files.writeString(project.resolve("build.gradle"), """
                plugins {
                    id 'java'
                    id 'ssc.mapping-migration'
                }
                ext.minecraft_version = '1.21.1'
                class FakeLoom {
                    File mappingsFile
                    File getMappingsFile() { mappingsFile }
                }
                extensions.add('loom', new FakeLoom(mappingsFile: file('target.tiny')))
                repositories {
                    maven { url = uri('repo') }
                }
                dependencies {
                    implementation files('target-api.jar')
                }
                """, StandardCharsets.UTF_8);

        BuildResult result = GradleRunner.create()
                .withProjectDir(project.toFile())
                .withPluginClasspath()
                .withArguments(
                        "migrateYarnToMojmap",
                        "--files", "src/legacy/Example.java",
                        "--files", "./src/legacy/Example.java",
                        "--yarn-mappings", COORDINATE,
                        "--skip-unresolved",
                        "--offline", "--console=plain")
                .build();

        assertTrue(result.getOutput().contains("Migrated 1 file(s): 1 changed, 0 unchanged"));
        Path output = project.resolve("build/mapping-migration/yarn-to-mojmap");
        assertTrue(Files.readString(output.resolve("sample/Example.java")).contains("public void newTick()"));
        assertTrue(Files.readString(output.resolve("sample/Example.java")).contains("removedOldApi()"));
        assertTrue(Files.isRegularFile(output.resolve("manifest.json")));
        assertTrue(Files.readString(output.resolve("manifest.json")).contains("removedOldApi"));
        assertTrue(Files.readString(source).contains("public void oldTick()"));
    }

    private static void writeLocalRepository(Path repository) throws IOException {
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
    }
}
