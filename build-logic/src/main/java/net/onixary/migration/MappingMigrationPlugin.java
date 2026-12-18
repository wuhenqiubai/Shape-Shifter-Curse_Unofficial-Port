package net.onixary.migration;

import java.io.File;
import java.util.concurrent.Callable;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;

/** Registers the migration task without adding anything to the mod's runtime or published classpaths. */
public final class MappingMigrationPlugin implements Plugin<Project> {
    @Override
    public void apply(Project project) {
        project.getPluginManager().withPlugin("java", ignored -> {
            SourceSet main = project.getExtensions().getByType(SourceSetContainer.class).getByName("main");
            project.getRepositories().maven(repository -> {
                repository.setName("Fabric mapping artifacts");
                repository.setUrl(project.uri("https://maven.fabricmc.net/"));
                repository.content(content -> content.includeGroup("net.fabricmc"));
            });

            project.getTasks().register("migrateYarnToMojmap", MigrateYarnToMojmapTask.class, task -> {
                task.setGroup("mapping migration");
                task.setDescription("Migrates selected Java files from an explicit Yarn mapping to this project's Loom mappings.");
                task.getProjectDirectory().set(project.getLayout().getProjectDirectory());
                task.getOutputDirectory().convention(project.getLayout().getBuildDirectory().dir("mapping-migration/yarn-to-mojmap"));
                task.getLoomMappingsFile().set(project.provider((Callable<File>) () -> {
                    Object loom = project.getExtensions().findByName("loom");
                    if (loom == null) {
                        throw new IllegalStateException("migrateYarnToMojmap requires Fabric Loom to be applied to this project");
                    }
                    try {
                        return (File) loom.getClass().getMethod("getMappingsFile").invoke(loom);
                    } catch (ReflectiveOperationException e) {
                        throw new IllegalStateException("The installed Fabric Loom does not expose getMappingsFile()", e);
                    }
                }));
                task.getAnalysisClasspath().from(main.getCompileClasspath());
                task.dependsOn(main.getCompileClasspath().getBuildDependencies());
                task.getProjectSourceFiles().from(main.getAllSource());
                task.getSourceVersion().convention(project.provider(() -> {
                    Object configured = project.findProperty("java_version");
                    return configured == null ? 21 : Integer.parseInt(configured.toString());
                }));
                task.getSkipUnresolved().convention(false);
            });
        });
    }
}
