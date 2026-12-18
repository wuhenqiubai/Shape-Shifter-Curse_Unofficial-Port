package net.onixary.migration.mapping;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Yarn named -> intermediary -> the Mojmap names Loom uses for the current project. */
public final class CompositeMappings {
    public record MemberKey(String owner, String name, String descriptor) {
    }

    public record MemberTarget(String name, String descriptor) {
    }

    private record IntermediaryMember(String owner, String name, String descriptor) {
    }

    private record ReverseMember(boolean method, String targetOwner, String targetName, String sourceName, String sourceDescriptor) {
    }

    private final Map<String, String> sourceTypes;
    private final Map<String, String> targetTypes;
    private final Map<MemberKey, String> sourceFields;
    private final Map<MemberKey, String> sourceMethods;
    private final Map<MemberKey, MemberTarget> targetFields;
    private final Map<MemberKey, MemberTarget> targetMethods;
    private final Set<MemberKey> knownSourceFields;
    private final Set<MemberKey> knownSourceMethods;
    private final Set<String> knownSourceTypes;
    private final Map<String, String> packageMappings;
    private final Set<String> ambiguousPackages;

    private CompositeMappings(Builder b) {
        sourceTypes = Collections.unmodifiableMap(b.sourceTypes);
        targetTypes = Collections.unmodifiableMap(b.targetTypes);
        sourceFields = Collections.unmodifiableMap(b.sourceFields);
        sourceMethods = Collections.unmodifiableMap(b.sourceMethods);
        targetFields = Collections.unmodifiableMap(b.targetFields);
        targetMethods = Collections.unmodifiableMap(b.targetMethods);
        knownSourceFields = Collections.unmodifiableSet(b.knownSourceFields);
        knownSourceMethods = Collections.unmodifiableSet(b.knownSourceMethods);
        knownSourceTypes = Collections.unmodifiableSet(b.knownSourceTypes);
        packageMappings = Collections.unmodifiableMap(b.packageMappings);
        ambiguousPackages = Collections.unmodifiableSet(b.ambiguousPackages);
    }

    public static CompositeMappings compose(TinyMappings yarn, TinyMappings mojmap) {
        yarn.requireNamespaces("intermediary", "named");
        mojmap.requireNamespaces("intermediary", "named");
        Builder b = new Builder();

        Map<String, TinyMappings.Type> mojmapByIntermediary = new HashMap<>();
        for (TinyMappings.Type type : mojmap.types("intermediary").values()) {
            mojmapByIntermediary.put(mojmap.name(type, "intermediary"), type);
        }

        Map<IntermediaryMember, String> mojmapFields = new HashMap<>();
        Map<IntermediaryMember, String> mojmapMethods = new HashMap<>();
        for (TinyMappings.Type type : mojmapByIntermediary.values()) {
            String owner = mojmap.name(type, "intermediary");
            for (TinyMappings.Member field : type.fields()) {
                String desc = mojmap.remapDescriptor(field.descriptorInFirstNamespace(), mojmap.firstNamespace(), "intermediary");
                mojmapFields.put(new IntermediaryMember(owner, intermediaryMemberName(mojmap, field), desc), mojmapName(mojmap, field));
            }
            for (TinyMappings.Member method : type.methods()) {
                String desc = mojmap.remapDescriptor(method.descriptorInFirstNamespace(), mojmap.firstNamespace(), "intermediary");
                mojmapMethods.put(new IntermediaryMember(owner, intermediaryMemberName(mojmap, method), desc), mojmapName(mojmap, method));
            }
        }

        for (TinyMappings.Type yarnType : yarn.types("named").values()) {
            String sourceName = yarn.name(yarnType, "named");
            String intermediaryName = yarn.name(yarnType, "intermediary");
            b.knownSourceTypes.add(sourceName);
            TinyMappings.Type targetType = mojmapByIntermediary.get(intermediaryName);
            if (targetType == null) {
                continue;
            }
            String targetName = mojmap.name(targetType, "named");
            b.sourceTypes.put(sourceName, targetName);
            b.targetTypes.put(targetName, sourceName);
            b.recordPackage(sourceName, targetName);

            for (TinyMappings.Member field : yarnType.fields()) {
                String desc = yarn.remapDescriptor(field.descriptorInFirstNamespace(), yarn.firstNamespace(), "named");
                MemberKey key = new MemberKey(sourceName, sourceNamedMemberName(yarn, field), desc);
                b.knownSourceFields.add(key);
                String intermediaryDescriptor = yarn.remapDescriptor(field.descriptorInFirstNamespace(), yarn.firstNamespace(), "intermediary");
                String targetFieldName = mojmapFields.get(new IntermediaryMember(intermediaryName, intermediaryMemberName(yarn, field), intermediaryDescriptor));
                if (targetFieldName != null) {
                    b.sourceFields.put(key, targetFieldName);
                    b.reverseMembers.add(new ReverseMember(false, targetName, targetFieldName, sourceNamedMemberName(yarn, field), desc));
                }
            }
            for (TinyMappings.Member method : yarnType.methods()) {
                String desc = yarn.remapDescriptor(method.descriptorInFirstNamespace(), yarn.firstNamespace(), "named");
                MemberKey key = new MemberKey(sourceName, sourceNamedMemberName(yarn, method), desc);
                b.knownSourceMethods.add(key);
                String intermediaryDescriptor = yarn.remapDescriptor(method.descriptorInFirstNamespace(), yarn.firstNamespace(), "intermediary");
                String targetMethodName = mojmapMethods.get(new IntermediaryMember(intermediaryName, intermediaryMemberName(yarn, method), intermediaryDescriptor));
                if (targetMethodName != null) {
                    b.sourceMethods.put(key, targetMethodName);
                    b.reverseMembers.add(new ReverseMember(true, targetName, targetMethodName, sourceNamedMemberName(yarn, method), desc));
                }
            }
        }
        for (ReverseMember member : b.reverseMembers) {
            String targetDescriptor = remapDescriptor(member.sourceDescriptor(), b.sourceTypes);
            MemberKey key = new MemberKey(member.targetOwner(), member.targetName(), targetDescriptor);
            MemberTarget target = new MemberTarget(member.sourceName(), member.sourceDescriptor());
            if (member.method()) {
                b.targetMethods.putIfAbsent(key, target);
            } else {
                b.targetFields.putIfAbsent(key, target);
            }
        }
        return new CompositeMappings(b);
    }

    private static String intermediaryMemberName(TinyMappings mappings, TinyMappings.Member member) {
        int index = mappings.namespaces().indexOf("intermediary");
        String value = member.names()[index];
        return value == null || value.isEmpty() ? null : value;
    }

    private static String sourceNamedMemberName(TinyMappings mappings, TinyMappings.Member member) {
        return member.names()[mappings.namespaces().indexOf("named")];
    }

    private static String mojmapName(TinyMappings mappings, TinyMappings.Member member) {
        return member.names()[mappings.namespaces().indexOf("named")];
    }

    private static String remapDescriptor(String descriptor, Map<String, String> classNames) {
        StringBuilder out = new StringBuilder(descriptor.length());
        for (int i = 0; i < descriptor.length(); i++) {
            char c = descriptor.charAt(i);
            if (c != 'L') {
                out.append(c);
                continue;
            }
            int end = descriptor.indexOf(';', i);
            if (end < 0) {
                throw new IllegalArgumentException("Unterminated descriptor: " + descriptor);
            }
            String name = descriptor.substring(i + 1, end);
            out.append('L').append(classNames.getOrDefault(name, name)).append(';');
            i = end;
        }
        return out.toString();
    }

    public Optional<String> mapType(String yarnInternalName) {
        return Optional.ofNullable(sourceTypes.get(yarnInternalName));
    }

    public boolean isKnownSourceType(String name) {
        return knownSourceTypes.contains(name);
    }

    public Optional<String> mapField(String owner, String name, String descriptor) {
        return Optional.ofNullable(sourceFields.get(new MemberKey(owner, name, descriptor)));
    }

    public boolean isKnownSourceField(String owner, String name, String descriptor) {
        return knownSourceFields.contains(new MemberKey(owner, name, descriptor));
    }

    public Optional<String> mapMethod(String owner, String name, String descriptor) {
        return Optional.ofNullable(sourceMethods.get(new MemberKey(owner, name, descriptor)));
    }

    public boolean isKnownSourceMethod(String owner, String name, String descriptor) {
        return knownSourceMethods.contains(new MemberKey(owner, name, descriptor));
    }

    public List<String> targetMethodNames(String owner, String sourceName) {
        List<String> result = new ArrayList<>();
        for (Map.Entry<MemberKey, String> entry : sourceMethods.entrySet()) {
            if (entry.getKey().owner().equals(owner) && entry.getKey().name().equals(sourceName) && !result.contains(entry.getValue())) {
                result.add(entry.getValue());
            }
        }
        Collections.sort(result);
        return result;
    }

    public List<String> targetFieldNames(String owner, String sourceName) {
        List<String> result = new ArrayList<>();
        for (Map.Entry<MemberKey, String> entry : sourceFields.entrySet()) {
            if (entry.getKey().owner().equals(owner) && entry.getKey().name().equals(sourceName) && !result.contains(entry.getValue())) {
                result.add(entry.getValue());
            }
        }
        Collections.sort(result);
        return result;
    }

    public Optional<String> mapPackage(String sourcePackage) {
        if (ambiguousPackages.contains(sourcePackage)) {
            throw new IllegalArgumentException("Source package maps to several target packages: " + sourcePackage);
        }
        return Optional.ofNullable(packageMappings.get(sourcePackage));
    }

    /** Converts a Yarn-named JVM descriptor after a method/field has selected its declaration. */
    public String mapDescriptor(String descriptor) {
        return remapDescriptor(descriptor, sourceTypes);
    }

    // Maps used to turn Loom's target-named analysis classpath back into the source namespace.
    public Map<String, String> targetToSourceTypes() {
        return targetTypes;
    }

    public Map<MemberKey, MemberTarget> targetToSourceFields() {
        return targetFields;
    }

    public Map<MemberKey, MemberTarget> targetToSourceMethods() {
        return targetMethods;
    }

    /** The same identities reversed; used only to prepare temporary analysis sources. */
    public CompositeMappings inverse() {
        Builder reversed = new Builder();
        for (Map.Entry<String, String> entry : targetTypes.entrySet()) {
            String target = entry.getKey();
            String source = entry.getValue();
            reversed.sourceTypes.put(target, source);
            reversed.targetTypes.put(source, target);
            reversed.knownSourceTypes.add(target);
            reversed.recordPackage(target, source);
        }
        for (Map.Entry<MemberKey, MemberTarget> entry : targetFields.entrySet()) {
            MemberKey key = entry.getKey();
            reversed.sourceFields.put(key, entry.getValue().name());
            reversed.knownSourceFields.add(key);
        }
        for (Map.Entry<MemberKey, MemberTarget> entry : targetMethods.entrySet()) {
            MemberKey key = entry.getKey();
            reversed.sourceMethods.put(key, entry.getValue().name());
            reversed.knownSourceMethods.add(key);
        }
        return new CompositeMappings(reversed);
    }

    private static final class Builder {
        final Map<String, String> sourceTypes = new LinkedHashMap<>();
        final Map<String, String> targetTypes = new LinkedHashMap<>();
        final Map<MemberKey, String> sourceFields = new LinkedHashMap<>();
        final Map<MemberKey, String> sourceMethods = new LinkedHashMap<>();
        final Map<MemberKey, MemberTarget> targetFields = new LinkedHashMap<>();
        final Map<MemberKey, MemberTarget> targetMethods = new LinkedHashMap<>();
        final Set<MemberKey> knownSourceFields = new HashSet<>();
        final Set<MemberKey> knownSourceMethods = new HashSet<>();
        final Set<String> knownSourceTypes = new HashSet<>();
        final Map<String, String> packageMappings = new LinkedHashMap<>();
        final Set<String> ambiguousPackages = new HashSet<>();
        final List<ReverseMember> reverseMembers = new ArrayList<>();

        void recordPackage(String source, String target) {
            String sourcePackage = packageOf(source);
            String targetPackage = packageOf(target);
            String previous = packageMappings.putIfAbsent(sourcePackage, targetPackage);
            if (previous != null && !previous.equals(targetPackage)) {
                packageMappings.remove(sourcePackage);
                ambiguousPackages.add(sourcePackage);
            }
        }

        private static String packageOf(String internalName) {
            int slash = internalName.lastIndexOf('/');
            return slash < 0 ? "" : internalName.substring(0, slash).replace('/', '.');
        }
    }
}
