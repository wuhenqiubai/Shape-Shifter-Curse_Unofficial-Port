package net.onixary.migration;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.UntrackedTask;
import org.gradle.api.tasks.options.Option;

/** Deliberately untracked: Gradle must not retain a mapping payload in its execution or build cache. */
@UntrackedTask(because = "Migration uses Loom's user-cached semantic mappings and must not cache mapping data")
public abstract class MigrateYarnToMojmapTask extends DefaultTask {
    @Internal
    public abstract DirectoryProperty getProjectDirectory();

    @Internal
    public abstract DirectoryProperty getOutputDirectory();

    @Internal
    public abstract Property<File> getLoomMappingsFile();

    @Internal
    public abstract ConfigurableFileCollection getAnalysisClasspath();

    @Internal
    public abstract ConfigurableFileCollection getProjectSourceFiles();

    @Internal
    public abstract ListProperty<String> getSelectedFiles();

    @Internal
    @Option(option = "yarn-mappings", description = "Explicit Yarn Tiny v2 coordinate, for example net.fabricmc:yarn:1.21.1+build.3:v2")
    public abstract Property<String> getYarnMappings();

    @Internal
    @Option(option = "skip-unresolved", description = "Keep unresolved references unchanged and publish the resolvable edits with diagnostics")
    public abstract Property<Boolean> getSkipUnresolved();

    @Internal
    public abstract Property<Integer> getSourceVersion();

    @Option(option = "files", description = "Java files to migrate; repeat the option or separate paths with commas")
    public void setFiles(List<String> files) {
        getSelectedFiles().set(files);
    }

    @Option(option = "output", description = "Directory for migrated copies and manifest.json")
    public void setOutput(String path) {
        getOutputDirectory().fileValue(getProject().file(path));
    }

    @TaskAction
    public void migrate() {
        if (!getSelectedFiles().isPresent() || getSelectedFiles().get().isEmpty()) {
            throw new GradleException("Specify at least one Java file with --files path/to/File.java");
        }
        if (!getYarnMappings().isPresent() || getYarnMappings().get().isBlank()) {
            throw new GradleException("Specify the source mapping explicitly with --yarn-mappings net.fabricmc:yarn:<minecraft>+build.<n>:v2");
        }

        File loomMappings = getLoomMappingsFile().getOrNull();
        if (loomMappings == null || !loomMappings.isFile()) {
            throw new GradleException("Loom did not provide the current project's mapping file. Configure the project's mappings before running this task.");
        }

        String coordinate = getYarnMappings().get().trim();
        String minecraftVersion = String.valueOf(getProject().findProperty("minecraft_version"));
        YarnCoordinate.validate(coordinate, minecraftVersion);

        List<Path> classpath = getAnalysisClasspath().getFiles().stream().map(File::toPath).toList();
        List<Path> projectSources = getProjectSourceFiles().getFiles().stream().map(File::toPath).toList();
        try {
            MappingMigrationService service = new MappingMigrationService(getProject(), getLogger());
            MappingMigrationService.Summary summary = service.migrate(
                    getProjectDirectory().get().getAsFile().toPath(),
                    getOutputDirectory().get().getAsFile().toPath(),
                    expandFiles(getSelectedFiles().get()),
                    loomMappings.toPath(),
                    coordinate,
                    classpath,
                    projectSources,
                    getSkipUnresolved().getOrElse(false),
                    getSourceVersion().get()
            );
            getLogger().lifecycle("Migrated {} file(s): {} changed, {} unchanged, {} unresolved reference(s). Output: {}",
                    summary.files(), summary.changed(), summary.unchanged(), summary.unresolved(), getOutputDirectory().get().getAsFile());
        } catch (Exception e) {
            throw new GradleException(e.getMessage(), e);
        }
    }

    private static List<String> expandFiles(List<String> values) {
        Set<String> result = new LinkedHashSet<>();
        for (String value : values) {
            for (String part : value.split(",")) {
                String trimmed = part.trim();
                if (!trimmed.isEmpty()) {
                    result.add(trimmed);
                }
            }
        }
        return new ArrayList<>(result);
    }
}
