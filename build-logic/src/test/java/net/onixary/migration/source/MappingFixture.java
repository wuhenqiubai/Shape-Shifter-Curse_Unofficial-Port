package net.onixary.migration.source;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import javax.tools.JavaCompiler;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

public final class MappingFixture {
    public static final String YARN_TINY = """
            tiny\t2\t0\tofficial\tintermediary\tnamed
            c\ta\tnet/minecraft/class_1\tyarn/api/OldEntity
            \tf\tI\ta\tfield_1\toldValue
            \tm\t()V\ta\tmethod_1\toldTick
            \tm\t(I)I\tb\tmethod_2\toldScale
            \tm\t()I\tc\tmethod_3\toldMake
            \tm\t(I)V\td\tmethod_4\toldUse
            \tm\t(Ljava/lang/String;)V\te\tmethod_5\toldUse
            \tm\t(Ljava/lang/Object;)Ljava/lang/Object;\tf\tmethod_6\toldIdentity
            c\tb\tnet/minecraft/class_2\tyarn/api/OldBehavior
            \tm\t()I\td\tmethod_7\toldDefault
            """;

    public static final String MOJMAP_TINY = """
            tiny\t2\t0\tnamed\tofficial\tintermediary
            c\ttarget/api/NewEntity\ta\tnet/minecraft/class_1
            \tf\tI\tnewValue\ta\tfield_1
            \tm\t()V\tnewTick\ta\tmethod_1
            \tm\t(I)I\tnewScale\tb\tmethod_2
            \tm\t()I\tnewMake\tc\tmethod_3
            \tm\t(I)V\tnewUseNumber\td\tmethod_4
            \tm\t(Ljava/lang/String;)V\tnewUseText\te\tmethod_5
            \tm\t(Ljava/lang/Object;)Ljava/lang/Object;\tnewIdentity\tf\tmethod_6
            c\ttarget/api/NewBehavior\tb\tnet/minecraft/class_2
            \tm\t()I\tnewDefault\td\tmethod_7
            """;

    private MappingFixture() {
    }

    public static Path writeTargetApi(Path root) throws IOException {
        Path sourceRoot = root.resolve("target-src");
        Path source = sourceRoot.resolve("target/api/NewEntity.java");
        Files.createDirectories(source.getParent());
        Files.writeString(source, """
                package target.api;
                public class NewEntity {
                    public int newValue = 3;
                    public void newTick() { newValue++; }
                    public int newScale(int value) { return value * newValue; }
                    public static int newMake() { return 7; }
                    public void newUseNumber(int value) { newValue += value; }
                    public void newUseText(String value) { newValue += value.length(); }
                    public <T> T newIdentity(T value) { return value; }
                }
                """, StandardCharsets.UTF_8);
        Path behavior = sourceRoot.resolve("target/api/NewBehavior.java");
        Files.writeString(behavior, """
                package target.api;
                public interface NewBehavior { default int newDefault() { return 5; } }
                """, StandardCharsets.UTF_8);
        writeAnnotation(sourceRoot, "Mixin", "@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.TYPE) public @interface Mixin { Class<?>[] value() default {}; String[] targets() default {}; }");
        writeAnnotation(sourceRoot, "Accessor", "@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Accessor { String value(); }");
        writeAnnotation(sourceRoot, "Invoker", "@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Invoker { String value(); }");
        writeAnnotation(sourceRoot, "At", "@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface At { String value() default \"\"; String target() default \"\"; }");
        writeAnnotation(sourceRoot, "Inject", "@Retention(RetentionPolicy.RUNTIME) @Target(ElementType.METHOD) public @interface Inject { String[] method(); At[] at() default {}; }");
        Path classes = root.resolve("target-classes");
        List<Path> sources;
        try (var paths = Files.walk(sourceRoot)) {
            sources = paths.filter(path -> path.toString().endsWith(".java")).toList();
        }
        compile(sources, List.of(), classes);
        Path jar = root.resolve("target-api.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            try (var paths = Files.walk(classes)) {
                for (Path file : paths.filter(Files::isRegularFile).toList()) {
                    String name = classes.relativize(file).toString().replace('\\', '/');
                    out.putNextEntry(new JarEntry(name));
                    Files.copy(file, out);
                    out.closeEntry();
                }
            }
        }
        return jar;
    }

    private static void writeAnnotation(Path sourceRoot, String name, String body) throws IOException {
        Path file = sourceRoot.resolve("org/spongepowered/asm/mixin/" + name + ".java");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "package org.spongepowered.asm.mixin; import java.lang.annotation.*; " + body + "\n", StandardCharsets.UTF_8);
    }

    public static Path writeTiny(Path root, String name, String content) throws IOException {
        Path path = root.resolve(name);
        Files.writeString(path, content, StandardCharsets.UTF_8);
        return path;
    }

    static void compile(List<Path> sources, List<Path> classpath, Path output) throws IOException {
        Files.createDirectories(output);
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        try (StandardJavaFileManager files = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            List<String> options = new ArrayList<>();
            options.add("-proc:none");
            options.add("-d");
            options.add(output.toString());
            if (!classpath.isEmpty()) {
                options.add("-classpath");
                options.add(classpath.stream().map(Path::toString).reduce((a, b) -> a + java.io.File.pathSeparator + b).orElseThrow());
            }
            boolean ok = compiler.getTask(null, files, diagnostic -> System.err.println(diagnostic), options, null,
                    files.getJavaFileObjectsFromPaths(sources)).call();
            if (!ok) {
                throw new IOException("Fixture compilation failed");
            }
        }
    }
}
