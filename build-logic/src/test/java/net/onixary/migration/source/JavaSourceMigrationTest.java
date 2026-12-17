package net.onixary.migration.source;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import net.onixary.migration.mapping.CompositeMappings;
import net.onixary.migration.mapping.TinyMappings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavaSourceMigrationTest {
    @TempDir
    Path temp;

    @Test
    void mapsReferencesOverridesOverloadsAndStaticImports() throws Exception {
        Path targetJar = MappingFixture.writeTargetApi(temp);
        TinyMappings yarn = TinyMappings.read(MappingFixture.writeTiny(temp, "yarn.tiny", MappingFixture.YARN_TINY));
        TinyMappings target = TinyMappings.read(MappingFixture.writeTiny(temp, "target.tiny", MappingFixture.MOJMAP_TINY));
        CompositeMappings composite = CompositeMappings.compose(yarn, target);
        assertTrue(composite.targetToSourceFields().containsKey(new CompositeMappings.MemberKey(
                "target/api/NewEntity", "newValue", "I")), composite.targetToSourceFields().toString());
        Path input = temp.resolve("old/Example.java");
        Files.createDirectories(input.getParent());
        Files.writeString(input, """
                package sample;

                import yarn.api.OldEntity;
                import yarn.api.OldBehavior;
                import static yarn.api.OldEntity.oldMake;

                /** OldEntity plain text stays. See {@link OldEntity#oldScale(int)} and {@link #oldTick()}. */
                public class Example extends OldEntity implements OldBehavior {
                    // OldEntity and oldTick inside comments are intentionally untouched.
                    @Override public void oldTick() {
                        int oldValue = 9;
                        oldValue = oldScale(oldValue);
                        this.oldValue = oldValue;
                    }

                    public int call() {
                        oldTick();
                        oldUse(2);
                        oldUse("four");
                        String text = oldIdentity("ok");
                        return this.oldValue + new OldEntity().oldValue + oldMake() + text.length() + oldDefault();
                    }
                }
                """, StandardCharsets.UTF_8);

        List<MigratedSource> result = new JavaSourceMigration(composite, 21)
                .migrate(List.of(input), List.of(targetJar), temp.resolve("work"));

        assertEquals(1, result.size());
        String migrated = result.getFirst().source();
        assertTrue(result.getFirst().changed());
        assertTrue(migrated.contains("public void newTick()"));
        assertTrue(migrated.contains("this.newValue = oldValue"));
        assertTrue(migrated.contains("newScale(oldValue)"));
        assertTrue(migrated.contains("newUseNumber(2)"));
        assertTrue(migrated.contains("newUseText(\"four\")"));
        assertTrue(migrated.contains("newIdentity(\"ok\")"));
        assertTrue(migrated.contains("new NewEntity().newValue"));
        assertTrue(migrated.contains("newMake()"));
        assertTrue(migrated.contains("import target.api.NewEntity;"));
        assertTrue(migrated.contains("import static target.api.NewEntity.newMake;"));
        assertTrue(migrated.contains("implements NewBehavior"));
        assertTrue(migrated.contains("import target.api.NewBehavior;"));
        assertTrue(migrated.contains("newDefault()"));
        assertTrue(migrated.contains("int oldValue = 9"));
        assertTrue(migrated.contains("OldEntity and oldTick inside comments are intentionally untouched"));
        assertTrue(migrated.contains("{@link NewEntity#newScale(int)}"));
        assertTrue(migrated.contains("{@link #newTick()}"));

        Path outputSource = temp.resolve("migrated/sample/Example.java");
        Files.createDirectories(outputSource.getParent());
        Files.writeString(outputSource, migrated, StandardCharsets.UTF_8);
        Path classes = temp.resolve("migrated-classes");
        MappingFixture.compile(List.of(outputSource), List.of(targetJar), classes);

        try (URLClassLoader loader = new URLClassLoader(new URL[]{classes.toUri().toURL(), targetJar.toUri().toURL()}, null)) {
            Class<?> type = loader.loadClass("sample.Example");
            Object instance = type.getConstructor().newInstance();
            Method call = type.getMethod("call");
            assertEquals(50, call.invoke(instance));
        }
    }

    @Test
    void refusesToInventATargetForAKnownYarnMember() throws Exception {
        Path targetJar = MappingFixture.writeTargetApi(temp);
        TinyMappings yarn = TinyMappings.read(MappingFixture.writeTiny(temp, "yarn.tiny", MappingFixture.YARN_TINY));
        String incomplete = MappingFixture.MOJMAP_TINY.replace("\tm\t(I)I\tnewScale\tb\tmethod_2\n", "");
        TinyMappings target = TinyMappings.read(MappingFixture.writeTiny(temp, "target.tiny", incomplete));
        CompositeMappings composite = CompositeMappings.compose(yarn, target);
        Path input = temp.resolve("Broken.java");
        Files.writeString(input, "import yarn.api.OldEntity; class Broken { int x(OldEntity e) { return e.oldScale(2); } }", StandardCharsets.UTF_8);

        MigrationException error = assertThrows(MigrationException.class,
                () -> new JavaSourceMigration(composite, 21).migrate(List.of(input), List.of(targetJar), temp.resolve("work")));

        assertFalse(error.problems().isEmpty());
        assertFalse(error.getMessage().isBlank());
    }

    @Test
    void mapsMixinTargetsMembersAndDescriptors() throws Exception {
        Path targetJar = MappingFixture.writeTargetApi(temp);
        TinyMappings yarn = TinyMappings.read(MappingFixture.writeTiny(temp, "yarn.tiny", MappingFixture.YARN_TINY));
        TinyMappings target = TinyMappings.read(MappingFixture.writeTiny(temp, "target.tiny", MappingFixture.MOJMAP_TINY));
        CompositeMappings composite = CompositeMappings.compose(yarn, target);
        Path input = temp.resolve("old/OldMixin.java");
        Files.createDirectories(input.getParent());
        Files.writeString(input, """
                package sample;
                import yarn.api.OldEntity;
                import org.spongepowered.asm.mixin.Accessor;
                import org.spongepowered.asm.mixin.At;
                import org.spongepowered.asm.mixin.Inject;
                import org.spongepowered.asm.mixin.Mixin;

                @Mixin(value = OldEntity.class)
                abstract class OldMixin {
                    @Accessor("oldValue") abstract int read();
                    @Inject(method = {"oldTick", "oldScale"}, at = @At(value = "INVOKE", target = "Lyarn/api/OldEntity;oldScale(I)I"))
                    abstract void hook();
                }
                """, StandardCharsets.UTF_8);

        List<MigratedSource> result = new JavaSourceMigration(composite, 21)
                .migrate(List.of(input), List.of(targetJar), temp.resolve("work-mixin"));
        String migrated = result.getFirst().source();

        assertTrue(migrated.contains("@Mixin(value = NewEntity.class)"));
        assertTrue(migrated.contains("import target.api.NewEntity;"));
        assertTrue(migrated.contains("@Accessor(\"newValue\")"));
        assertTrue(migrated.contains("method = {\"newTick\", \"newScale\"}"));
        assertTrue(migrated.contains("target = \"Ltarget/api/NewEntity;newScale(I)I\""));

        Path outputSource = temp.resolve("migrated-mixin/sample/OldMixin.java");
        Files.createDirectories(outputSource.getParent());
        Files.writeString(outputSource, migrated, StandardCharsets.UTF_8);
        MappingFixture.compile(List.of(outputSource), List.of(targetJar), temp.resolve("migrated-mixin-classes"));
    }

    @Test
    void qualifiesMappedTypesWhenTheirTargetNameIsAlreadyDeclaredLocally() throws Exception {
        Path targetJar = MappingFixture.writeTargetApi(temp);
        TinyMappings yarn = TinyMappings.read(MappingFixture.writeTiny(temp, "yarn.tiny", MappingFixture.YARN_TINY));
        TinyMappings target = TinyMappings.read(MappingFixture.writeTiny(temp, "target.tiny", MappingFixture.MOJMAP_TINY));
        CompositeMappings composite = CompositeMappings.compose(yarn, target);
        Path input = temp.resolve("old/Conflict.java");
        Files.createDirectories(input.getParent());
        Files.writeString(input, """
                package sample;
                import yarn.api.OldEntity;
                class NewEntity {}
                class Conflict { OldEntity value; }
                """, StandardCharsets.UTF_8);

        String migrated = new JavaSourceMigration(composite, 21)
                .migrate(List.of(input), List.of(targetJar), temp.resolve("work-conflict")).getFirst().source();

        assertTrue(migrated.contains("target.api.NewEntity value;"));
        assertFalse(migrated.contains("import target.api.NewEntity;"));
        Path outputSource = temp.resolve("migrated-conflict/sample/Conflict.java");
        Files.createDirectories(outputSource.getParent());
        Files.writeString(outputSource, migrated, StandardCharsets.UTF_8);
        MappingFixture.compile(List.of(outputSource), List.of(targetJar), temp.resolve("migrated-conflict-classes"));
    }

    @Test
    void resolvesProjectTypesFromUncompiledUnselectedSources() throws Exception {
        Path targetJar = MappingFixture.writeTargetApi(temp);
        TinyMappings yarn = TinyMappings.read(MappingFixture.writeTiny(temp, "yarn.tiny", MappingFixture.YARN_TINY));
        TinyMappings target = TinyMappings.read(MappingFixture.writeTiny(temp, "target.tiny", MappingFixture.MOJMAP_TINY));
        CompositeMappings composite = CompositeMappings.compose(yarn, target);
        Path helper = temp.resolve("project/ProjectHelper.java");
        Files.createDirectories(helper.getParent());
        Files.writeString(helper, """
                package sample;
                public class ProjectHelper {
                    public static int read(target.api.NewEntity entity) { return entity.newValue; }
                }
                """, StandardCharsets.UTF_8);
        Path input = temp.resolve("old/UsesHelper.java");
        Files.createDirectories(input.getParent());
        Files.writeString(input, """
                package sample;
                import static sample.ProjectHelper.read;
                public class UsesHelper {
                    public int call(yarn.api.OldEntity entity) { return read(entity) + entity.oldValue; }
                }
                """, StandardCharsets.UTF_8);

        List<MigratedSource> result = new JavaSourceMigration(composite, 21)
                .migrate(List.of(input), List.of(helper), List.of(targetJar), temp.resolve("work-project-source"));

        assertEquals(1, result.size());
        String migrated = result.getFirst().source();
        assertTrue(migrated.contains("call(NewEntity entity)"));
        assertTrue(migrated.contains("import target.api.NewEntity;"));
        assertTrue(migrated.contains("return read(entity) + entity.newValue"));
    }

    @Test
    void skipUnresolvedKeepsOnlyThePartsWhoseBindingsAreKnown() throws Exception {
        Path targetJar = MappingFixture.writeTargetApi(temp);
        TinyMappings yarn = TinyMappings.read(MappingFixture.writeTiny(temp, "yarn.tiny", MappingFixture.YARN_TINY));
        TinyMappings target = TinyMappings.read(MappingFixture.writeTiny(temp, "target.tiny", MappingFixture.MOJMAP_TINY));
        CompositeMappings composite = CompositeMappings.compose(yarn, target);
        Path input = temp.resolve("Partial.java");
        Files.writeString(input, """
                class Partial {
                    int call(yarn.api.OldEntity entity) {
                        return entity.oldScale(entity.oldValue) + entity.removedOldApi();
                    }
                }
                """, StandardCharsets.UTF_8);

        List<MigratedSource> result = new JavaSourceMigration(composite, 21)
                .migrate(List.of(input), List.of(), List.of(targetJar), temp.resolve("work-partial"), true);

        String migrated = result.getFirst().source();
        assertTrue(migrated.contains("call(NewEntity entity)"));
        assertTrue(migrated.contains("import target.api.NewEntity;"));
        assertTrue(migrated.contains("entity.newScale(entity.newValue)"));
        assertTrue(migrated.contains("entity.removedOldApi()"));
        assertFalse(result.getFirst().unresolved().isEmpty());
    }
}
