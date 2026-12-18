package net.onixary.migration.mapping;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The subset of Tiny v2 needed for source names, descriptors and member signatures. */
public final class TinyMappings {
    public record Member(String descriptorInFirstNamespace, String[] names) {
    }

    public record Type(String[] names, List<Member> fields, List<Member> methods) {
    }

    private final List<String> namespaces;
    private final Map<String, Map<String, Type>> typesByNamespace;

    private TinyMappings(List<String> namespaces, Map<String, Map<String, Type>> typesByNamespace) {
        this.namespaces = List.copyOf(namespaces);
        this.typesByNamespace = typesByNamespace;
    }

    public static TinyMappings read(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        if (lines.isEmpty() || !lines.getFirst().startsWith("tiny\t2\t")) {
            throw new IOException("Expected a Tiny v2 mapping file: " + path);
        }

        String[] header = lines.getFirst().split("\t");
        if (header.length < 4) {
            throw new IOException("Tiny v2 mapping has no namespaces: " + path);
        }
        List<String> namespaces = new ArrayList<>();
        for (int i = 3; i < header.length; i++) {
            namespaces.add(unescape(header[i]));
        }

        List<RawType> rawTypes = new ArrayList<>();
        RawType currentType = null;
        Member currentField = null;
        Member currentMethod = null;
        for (int lineNumber = 2; lineNumber <= lines.size(); lineNumber++) {
            String line = lines.get(lineNumber - 1);
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            String[] parts = line.split("\t", -1);
            try {
                // Member lines start with one tab, so splitting keeps an empty first field.
                if (line.startsWith("\t")) {
                    if (parts.length > 1 && parts[1].equals("f")) {
                        if (parts.length < 3 || !line.startsWith("\tf\t")) {
                            continue;
                        }
                        requireType(currentType, path, lineNumber);
                        currentField = new Member(unescape(parts[2]), readNames(parts, 3, namespaces.size()));
                        currentType.fields.add(currentField);
                        currentMethod = null;
                    } else if (parts.length > 1 && parts[1].equals("m")) {
                        requireType(currentType, path, lineNumber);
                        currentMethod = new Member(unescape(parts[2]), readNames(parts, 3, namespaces.size()));
                        currentType.methods.add(currentMethod);
                        currentField = null;
                    }
                    continue;
                }
                switch (parts[0]) {
                    case "c" -> {
                        currentType = new RawType(readNames(parts, 1, namespaces.size()));
                        rawTypes.add(currentType);
                        currentField = null;
                        currentMethod = null;
                    }
                    default -> {
                        // Parameters, local variables and mapping properties do not participate in member identity.
                    }
                }
            } catch (RuntimeException e) {
                throw new IOException("Malformed Tiny v2 mapping at " + path + ':' + lineNumber + ": " + e.getMessage(), e);
            }
        }

        Map<String, Map<String, Type>> byNamespace = new LinkedHashMap<>();
        for (String namespace : namespaces) {
            byNamespace.put(namespace, null);
        }
        Map<String, Map<String, Type>> built = new LinkedHashMap<>();
        for (String namespace : namespaces) {
            built.put(namespace, new LinkedHashMap<>());
        }
        for (RawType raw : rawTypes) {
            String[] completed = completeNames(raw.names);
            Type type = new Type(completed, Collections.unmodifiableList(raw.fields), Collections.unmodifiableList(raw.methods));
            for (int i = 0; i < namespaces.size(); i++) {
                built.get(namespaces.get(i)).put(completed[i], type);
            }
        }
        for (String namespace : namespaces) {
            byNamespace.put(namespace, Collections.unmodifiableMap(built.get(namespace)));
        }
        return new TinyMappings(namespaces, Collections.unmodifiableMap(byNamespace));
    }

    private static void requireType(RawType type, Path path, int line) throws IOException {
        if (type == null) {
            throw new IOException("Member before first class at " + path + ':' + line);
        }
    }

    private static String[] readNames(String[] parts, int offset, int count) {
        if (parts.length < offset + count) {
            throw new IllegalArgumentException("expected " + count + " names");
        }
        String[] names = new String[count];
        for (int i = 0; i < count; i++) {
            names[i] = unescape(parts[offset + i]);
        }
        return names;
    }

    private static String[] completeNames(String[] names) {
        String[] result = names.clone();
        String previous = null;
        for (int i = 0; i < result.length; i++) {
            if (result[i] == null || result[i].isEmpty()) {
                result[i] = previous == null ? "" : previous;
            } else {
                previous = result[i];
            }
        }
        return result;
    }

    private static String unescape(String value) {
        if (value.indexOf('\\') < 0) {
            return value;
        }
        StringBuilder out = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != '\\' || i + 1 >= value.length()) {
                out.append(c);
                continue;
            }
            char escaped = value.charAt(++i);
            out.append(switch (escaped) {
                case 'n' -> '\n';
                case 'r' -> '\r';
                case 't' -> '\t';
                case '0' -> '\0';
                default -> escaped;
            });
        }
        return out.toString();
    }

    public List<String> namespaces() {
        return namespaces;
    }

    public String firstNamespace() {
        return namespaces.getFirst();
    }

    public void requireNamespaces(String... required) {
        for (String namespace : required) {
            if (!namespaces.contains(namespace)) {
                throw new IllegalArgumentException("Mapping does not contain namespace '" + namespace + "': " + namespaces);
            }
        }
    }

    public Map<String, Type> types(String namespace) {
        Map<String, Type> types = typesByNamespace.get(namespace);
        if (types == null) {
            throw new IllegalArgumentException("Unknown mapping namespace '" + namespace + "': " + namespaces);
        }
        return types;
    }

    public String name(Type type, String namespace) {
        int index = namespaces.indexOf(namespace);
        if (index < 0) {
            throw new IllegalArgumentException("Unknown mapping namespace '" + namespace + "': " + namespaces);
        }
        return type.names()[index];
    }

    /** Changes class names inside a JVM descriptor from one namespace to another. */
    public String remapDescriptor(String descriptor, String fromNamespace, String toNamespace) {
        Map<String, Type> sourceTypes = types(fromNamespace);
        StringBuilder out = new StringBuilder(descriptor.length());
        for (int i = 0; i < descriptor.length(); i++) {
            char c = descriptor.charAt(i);
            if (c != 'L') {
                out.append(c);
                continue;
            }
            int end = descriptor.indexOf(';', i);
            if (end < 0) {
                throw new IllegalArgumentException("Unterminated class name in JVM descriptor: " + descriptor);
            }
            String oldName = descriptor.substring(i + 1, end);
            Type type = sourceTypes.get(oldName);
            String newName = type == null ? oldName : name(type, toNamespace);
            if (newName == null || newName.isEmpty()) {
                newName = oldName;
            }
            out.append('L').append(newName).append(';');
            i = end;
        }
        return out.toString();
    }

    private static final class RawType {
        final String[] names;
        final List<Member> fields = new ArrayList<>();
        final List<Member> methods = new ArrayList<>();

        RawType(String[] names) {
            this.names = names;
        }
    }
}
