package net.onixary.migration.analysis;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.stream.Stream;

import net.onixary.migration.mapping.CompositeMappings;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.commons.ClassRemapper;
import org.objectweb.asm.commons.Remapper;

/** Builds an ephemeral source-named view of Loom's target-named compile classpath. */
public final class ClasspathRemapper {
    private final InverseRemapper remapper = new InverseRemapper();

    /** Identity mode used to unpack target-named jars without keeping Windows file handles open. */
    public ClasspathRemapper() {
    }

    public ClasspathRemapper(CompositeMappings mappings) {
        remapper.types.putAll(mappings.targetToSourceTypes());
        remapper.fields.putAll(mappings.targetToSourceFields());
        remapper.methods.putAll(mappings.targetToSourceMethods());
    }

    public List<Path> remap(List<Path> inputs, Path workDirectory) throws IOException {
        Files.createDirectories(workDirectory);
        List<Path> output = new ArrayList<>();
        int index = 0;
        for (Path input : inputs) {
            if (!Files.exists(input)) {
                continue;
            }
            if (Files.isDirectory(input)) {
                Path directory = workDirectory.resolve("classes-" + index++);
                remapDirectory(input, directory);
                output.add(directory);
            } else if (input.getFileName().toString().endsWith(".jar")) {
                Path directory = workDirectory.resolve("classes-" + index++);
                remapJar(input, directory);
                output.add(directory);
            }
        }
        return output;
    }

    private void remapDirectory(Path input, Path output) throws IOException {
        Files.createDirectories(output);
        try (Stream<Path> paths = Files.walk(input)) {
            for (Path source : paths.filter(Files::isRegularFile).toList()) {
                Path relative = input.relativize(source);
                String name = relative.toString().replace('\\', '/');
                Path target = output.resolve(relative);
                Files.createDirectories(target.getParent());
                if (name.equals("module-info.class") || name.endsWith("/module-info.class")) {
                    continue;
                }
                if (name.endsWith(".class")) {
                    byte[] bytes = Files.readAllBytes(source);
                    byte[] remapped = remapClass(bytes);
                    String mappedName = remapper.map(name.substring(0, name.length() - 6)) + ".class";
                    target = output.resolve(mappedName);
                    Files.createDirectories(target.getParent());
                    Files.write(target, remapped);
                } else {
                    Files.copy(source, target);
                }
            }
        }
    }

    private void remapJar(Path input, Path output) throws IOException {
        Files.createDirectories(output);
        try (JarFile jar = new JarFile(input.toFile())) {
            var entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || !name.endsWith(".class") || name.equals("module-info.class") || name.endsWith("/module-info.class")) {
                    continue;
                }
                if (name.startsWith("META-INF/versions/")) {
                    // The base classes carry the API used by the source resolver; versioned copies have identical names.
                    continue;
                }
                byte[] bytes;
                try (InputStream in = jar.getInputStream(entry)) {
                    bytes = in.readAllBytes();
                }
                String outputName = remapper.map(name.substring(0, name.length() - 6)) + ".class";
                Path destination = output.resolve(outputName);
                Files.createDirectories(destination.getParent());
                Files.write(destination, remapClass(bytes));
            }
        } catch (IOException e) {
            throw new IOException("Cannot build the Yarn analysis view of " + input + ": " + e.getMessage(), e);
        }
    }

    private byte[] remapClass(byte[] bytes) {
        ClassReader reader = new ClassReader(bytes);
        ClassWriter writer = new ClassWriter(0);
        reader.accept(new ClassRemapper(writer, remapper), 0);
        return writer.toByteArray();
    }

    private static final class InverseRemapper extends Remapper {
        final Map<String, String> types;
        final Map<CompositeMappings.MemberKey, CompositeMappings.MemberTarget> fields;
        final Map<CompositeMappings.MemberKey, CompositeMappings.MemberTarget> methods;

        InverseRemapper() {
            this.types = new java.util.HashMap<>();
            this.fields = new java.util.HashMap<>();
            this.methods = new java.util.HashMap<>();
        }

        @Override
        public String map(String internalName) {
            return types.getOrDefault(internalName, internalName);
        }

        @Override
        public String mapFieldName(String owner, String name, String descriptor) {
            CompositeMappings.MemberTarget target = fields.get(new CompositeMappings.MemberKey(owner, name, descriptor));
            return target == null ? name : target.name();
        }

        @Override
        public String mapMethodName(String owner, String name, String descriptor) {
            CompositeMappings.MemberTarget target = methods.get(new CompositeMappings.MemberKey(owner, name, descriptor));
            return target == null ? name : target.name();
        }
    }
}
