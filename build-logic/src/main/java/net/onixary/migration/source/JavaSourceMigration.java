package net.onixary.migration.source;

import com.sun.source.doctree.DocCommentTree;
import com.sun.source.doctree.ReferenceTree;
import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.PackageTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.DocTreePath;
import com.sun.source.util.DocTreePathScanner;
import com.sun.source.util.DocTrees;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Deque;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.ArrayType;
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

import net.onixary.migration.analysis.ClasspathRemapper;
import net.onixary.migration.mapping.CompositeMappings;
import net.onixary.migration.source.MigrationException.Problem;

/** Uses javac's binding model, then applies token-sized edits to the untouched original text. */
public final class JavaSourceMigration {
    private static final Pattern IMPORT = Pattern.compile("(?s)^import\\s+(static\\s+)?([\\w.$*]+)\\s*;$");

    private final CompositeMappings mappings;
    private final int sourceVersion;

    public JavaSourceMigration(CompositeMappings mappings, int sourceVersion) {
        this.mappings = mappings;
        this.sourceVersion = sourceVersion;
    }

    public List<MigratedSource> migrate(List<Path> selectedFiles, List<Path> targetClasspath, Path workDirectory) throws MigrationException {
        return migrate(selectedFiles, List.of(), targetClasspath, workDirectory, false);
    }

    /**
     * Adds an inverse-rewritten temporary view of unselected project sources to type analysis.
     * Those files are never emitted; they let a selected Yarn file resolve project-owned types
     * even while the real source set cannot be compiled because the selected files are affected.
     */
    public List<MigratedSource> migrate(List<Path> selectedFiles, List<Path> projectSourceFiles,
                                        List<Path> targetClasspath, Path workDirectory) throws MigrationException {
        return migrate(selectedFiles, projectSourceFiles, targetClasspath, workDirectory, false);
    }

    public List<MigratedSource> migrate(List<Path> selectedFiles, List<Path> projectSourceFiles,
                                        List<Path> targetClasspath, Path workDirectory, boolean skipUnresolved) throws MigrationException {
        try {
            Files.createDirectories(workDirectory);
            List<Path> analysisClasspath = new ClasspathRemapper(mappings).remap(targetClasspath, workDirectory.resolve("classpath"));
            List<Path> analysisFiles = new ArrayList<>(selectedFiles);
            if (!projectSourceFiles.isEmpty()) {
                JavaSourceMigration inverse = new JavaSourceMigration(mappings.inverse(), sourceVersion);
                List<Path> inverseClasspath = new ClasspathRemapper().remap(targetClasspath, workDirectory.resolve("inverse-classpath"));
                List<MigratedSource> shadows = new Run(projectSourceFiles, projectSourceFiles, inverseClasspath, true).run();
                Path shadowRoot = workDirectory.resolve("project-shadow");
                for (int i = 0; i < shadows.size(); i++) {
                    MigratedSource shadow = shadows.get(i);
                    Path shadowFile = shadowRoot.resolve(Integer.toString(i)).resolve(shadow.input().getFileName());
                    Files.createDirectories(shadowFile.getParent());
                    Files.writeString(shadowFile, shadow.source(), StandardCharsets.UTF_8);
                    analysisFiles.add(shadowFile);
                }
            }
            return new Run(selectedFiles, analysisFiles, analysisClasspath, skipUnresolved).run();
        } catch (IOException e) {
            throw new MigrationException("Cannot prepare source analysis: " + e.getMessage(), e);
        }
    }

    private final class Run {
        private final List<Path> inputs;
        private final List<Path> selectedInputs;
        private final Set<Path> selectedPaths;
        private final List<Path> classpath;
        private final boolean allowAnalysisErrors;
        private final List<Problem> problems = new ArrayList<>();
        private final Map<Path, List<String>> skippedByFile = new HashMap<>();
        private final Map<CompilationUnitTree, String> sourceText = new HashMap<>();
        private final Map<CompilationUnitTree, List<LexToken>> tokens = new HashMap<>();
        private JavaCompiler compiler;
        private StandardJavaFileManager fileManager;
        private JavacTask javac;
        private Trees trees;
        private DocTrees docTrees;
        private Elements elements;
        private Types types;
        private SourcePositions positions;
        private final Map<Element, Resolution> methodResolutions = new HashMap<>();

        Run(List<Path> selectedInputs, List<Path> inputs, List<Path> classpath, boolean allowAnalysisErrors) {
            this.inputs = inputs;
            this.selectedInputs = selectedInputs;
            this.selectedPaths = selectedInputs.stream().map(path -> path.toAbsolutePath().normalize()).collect(java.util.stream.Collectors.toSet());
            this.classpath = classpath;
            this.allowAnalysisErrors = allowAnalysisErrors;
        }

        List<MigratedSource> run() throws IOException, MigrationException {
            compiler = ToolProvider.getSystemJavaCompiler();
            if (compiler == null) {
                throw new MigrationException("migrateYarnToMojmap must run on a JDK, not a JRE");
            }
            DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
            fileManager = compiler.getStandardFileManager(diagnostics, null, StandardCharsets.UTF_8);
            try {
                List<java.io.File> files = inputs.stream().map(Path::toFile).toList();
                Iterable<? extends JavaFileObject> units = fileManager.getJavaFileObjectsFromFiles(files);
                List<String> options = List.of(
                        "-proc:none", "-implicit:none", "-Xlint:none", "--release", Integer.toString(sourceVersion),
                        "-Xmaxerrs", "10000", "-classpath", classpath.stream().map(Path::toString).collect(java.util.stream.Collectors.joining(File.pathSeparator))
                );
                javac = (JavacTask) compiler.getTask(null, fileManager, diagnostics, options, null, units);
                List<CompilationUnitTree> compilationUnits = new ArrayList<>();
                for (CompilationUnitTree unit : javac.parse()) {
                    compilationUnits.add(unit);
                    Path path = Path.of(unit.getSourceFile().toUri());
                    String text = Files.readString(path, StandardCharsets.UTF_8);
                    sourceText.put(unit, text);
                    tokens.put(unit, tokenize(text));
                }
                javac.analyze();
                for (Diagnostic<? extends JavaFileObject> diagnostic : diagnostics.getDiagnostics()) {
                    if (diagnostic.getKind() == Diagnostic.Kind.ERROR) {
                        Path file = diagnostic.getSource() == null ? null : Path.of(diagnostic.getSource().toUri());
                        if (file != null && selectedPaths.contains(file.toAbsolutePath().normalize())) {
                            Problem problem = new Problem(file, diagnostic.getLineNumber(), diagnostic.getColumnNumber(), "Java source could not be resolved: " + diagnostic.getMessage(null));
                            if (allowAnalysisErrors) {
                                skippedByFile.computeIfAbsent(file.toAbsolutePath().normalize(), ignored -> new ArrayList<>()).add(problem.toString());
                            } else {
                                problems.add(problem);
                            }
                        }
                    }
                }
                if (!problems.isEmpty()) {
                    throw new MigrationException(problems);
                }

                trees = Trees.instance(javac);
                docTrees = DocTrees.instance(javac);
                elements = javac.getElements();
                types = javac.getTypes();
                positions = trees.getSourcePositions();

                List<MigratedSource> results = new ArrayList<>();
                for (CompilationUnitTree unit : compilationUnits) {
                    Path sourcePath = Path.of(unit.getSourceFile().toUri()).toAbsolutePath().normalize();
                    if (!selectedPaths.contains(sourcePath)) {
                        continue;
                    }
                    results.add(rewrite(unit));
                    if (!allowAnalysisErrors && !problems.isEmpty()) {
                        break;
                    }
                }
                if (!allowAnalysisErrors && !problems.isEmpty()) {
                    throw new MigrationException(problems);
                }
                if (!allowAnalysisErrors) {
                    validateOutputCollisions(results);
                }
                return results;
            } finally {
                if (fileManager != null) {
                    fileManager.close();
                }
            }
        }

        private MigratedSource rewrite(CompilationUnitTree unit) throws MigrationException {
            String original = sourceText.get(unit);
            Map<Integer, TextEdit> edits = new LinkedHashMap<>();
            Editor editor = new Editor(unit, edits);
            editor.scan(unit, null);
            Path unitPath = Path.of(unit.getSourceFile().toUri()).toAbsolutePath().normalize();
            if (allowAnalysisErrors) {
                List<String> skipped = skippedByFile.computeIfAbsent(unitPath, ignored -> new ArrayList<>());
                problems.stream().map(Problem::toString).forEach(skipped::add);
                problems.clear();
                editor.failed = false;
            } else {
                checkMethodDeclarationCollisions(unit, editor);
            }
            if (!editor.failed) {
                rewriteJavadocReferences(unit, edits, editor);
                editor.addPlannedImports();
            }
            if (editor.failed) {
                return new MigratedSource(selectedInputs.get(indexOf(unit)), fallbackOutput(unit, original), original, false, 0, unresolved(unit));
            }
            List<TextEdit> ordered = new ArrayList<>(edits.values());
            ordered.sort(Comparator.comparingInt(TextEdit::start).thenComparingInt(TextEdit::end));
            for (int i = 1; i < ordered.size(); i++) {
                TextEdit previous = ordered.get(i - 1);
                TextEdit current = ordered.get(i);
                if (current.start() < previous.end()) {
                    if (allowAnalysisErrors) {
                        return new MigratedSource(selectedInputs.get(indexOf(unit)), fallbackOutput(unit, original), original, false, 0, unresolved(unit));
                    }
                    problems.add(problem(unit, current.start(), "Overlapping source rewrites: '" + previous.replacement() + "' and '" + current.replacement() + "'"));
                    return new MigratedSource(selectedInputs.get(indexOf(unit)), fallbackOutput(unit, original), original, false, 0, unresolved(unit));
                }
            }
            StringBuilder migrated = new StringBuilder(original);
            for (int i = ordered.size() - 1; i >= 0; i--) {
                TextEdit edit = ordered.get(i);
                migrated.replace(edit.start(), edit.end(), edit.replacement());
            }
            int changedEdits = (int) ordered.stream().filter(e -> !original.substring(e.start(), e.end()).equals(e.replacement())).count();
            return new MigratedSource(selectedInputs.get(indexOf(unit)), outputPath(unit, migrated.toString()), migrated.toString(), changedEdits > 0, changedEdits, unresolved(unit));
        }

        private List<String> unresolved(CompilationUnitTree unit) {
            Path path = Path.of(unit.getSourceFile().toUri()).toAbsolutePath().normalize();
            return List.copyOf(skippedByFile.getOrDefault(path, List.of()));
        }

        private int indexOf(CompilationUnitTree unit) {
            URI uri = unit.getSourceFile().toUri();
            Path path = Path.of(uri).toAbsolutePath().normalize();
            for (int i = 0; i < selectedInputs.size(); i++) {
                if (selectedInputs.get(i).toAbsolutePath().normalize().equals(path)) {
                    return i;
                }
            }
            return 0;
        }

        private void checkMethodDeclarationCollisions(CompilationUnitTree unit, Editor editor) {
            new TreePathScanner<Void, Void>() {
                @Override
                public Void visitClass(ClassTree tree, Void unused) {
                    Element element = trees.getElement(getCurrentPath());
                    if (element instanceof TypeElement type) {
                        Set<String> signatures = new HashSet<>();
                        for (Element member : type.getEnclosedElements()) {
                            if (!(member instanceof ExecutableElement method) || method.getKind() != ElementKind.METHOD) {
                                continue;
                            }
                            String name = editor.methodName(method);
                            if (name == null) {
                                name = method.getSimpleName().toString();
                            }
                            StringBuilder signature = new StringBuilder(name).append('(');
                            for (VariableElement parameter : method.getParameters()) {
                                signature.append(descriptor(types.erasure(parameter.asType())));
                            }
                            signature.append(')');
                            if (!signatures.add(signature.toString())) {
                                Tree declaration = trees.getTree(method);
                                long position = declaration == null ? positions.getStartPosition(unit, tree) : positions.getStartPosition(unit, declaration);
                                problems.add(problem(unit, position, "Methods collide after mapping: " + signature));
                            }
                        }
                    }
                    return super.visitClass(tree, unused);
                }
            }.scan(unit, null);
        }

        private final class Editor extends TreePathScanner<Void, Void> {
            private final CompilationUnitTree unit;
            private final Map<Integer, TextEdit> edits;
            private final Map<AnnotationTree, String> annotationText = new HashMap<>();
            private final Deque<MixinContext> mixinContexts = new ArrayDeque<>();
            private final String sourcePackage;
            private final Map<String, String> reservedSimpleNames = new LinkedHashMap<>();
            private final Map<String, PlannedImport> plannedImports = new LinkedHashMap<>();
            private final Set<String> emittedImports = new HashSet<>();
            boolean failed;

            Editor(CompilationUnitTree unit, Map<Integer, TextEdit> edits) {
                this.unit = unit;
                this.edits = edits;
                this.sourcePackage = unit.getPackageName() == null ? "" : unit.getPackageName().toString();
                initializeReservedNames();
            }

            @Override
            public Void visitClass(ClassTree tree, Void unused) {
                List<String> targets = mixinTargets(tree);
                mixinContexts.push(new MixinContext(targets));
                try {
                    return super.visitClass(tree, unused);
                } finally {
                    mixinContexts.pop();
                }
            }

            @Override
            public Void visitAnnotation(AnnotationTree tree, Void unused) {
                rewriteAnnotation(tree);
                return super.visitAnnotation(tree, unused);
            }

            @Override
            public Void visitImport(ImportTree tree, Void unused) {
                rewriteImport(tree);
                return null;
            }

            @Override
            public Void visitIdentifier(IdentifierTree tree, Void unused) {
                Element element = trees.getElement(getCurrentPath());
                if (element == null) {
                    return null;
                }
                if (insideMappedTypeSelect()) {
                    return null;
                }
                Resolution resolution = resolve(element);
                if (resolution.target != null) {
                    long start = positions.getStartPosition(unit, tree);
                    long end = positions.getEndPosition(unit, tree);
                    String replacement = resolution.type ? allocateTargetName(resolution.target) : resolution.target;
                    addEdit((int) start, (int) end, replacement);
                }
                return null;
            }

            @Override
            public Void visitMemberSelect(MemberSelectTree tree, Void unused) {
                if (tree.getIdentifier().contentEquals("class") || tree.getIdentifier().contentEquals("this") || tree.getIdentifier().contentEquals("super")) {
                    return super.visitMemberSelect(tree, unused);
                }
                Element element = trees.getElement(getCurrentPath());
                if (element == null) {
                    return super.visitMemberSelect(tree, unused);
                }
                Resolution resolution = resolve(element);
                if (resolution.target != null) {
                    if (element instanceof TypeElement) {
                        long start = positions.getStartPosition(unit, tree);
                        long end = positions.getEndPosition(unit, tree);
                        addEdit((int) start, (int) end, allocateTargetName(resolution.target));
                        return null;
                    }
                    LexToken token = lastIdentifier(unit, tree);
                    if (token != null) {
                        addEdit(token.start, token.end, resolution.target);
                        return super.visitMemberSelect(tree, unused);
                    }
                }
                return super.visitMemberSelect(tree, unused);
            }

            @Override
            public Void visitMethod(MethodTree tree, Void unused) {
                Element element = trees.getElement(getCurrentPath());
                if (element instanceof ExecutableElement method && method.getKind() != ElementKind.CONSTRUCTOR) {
                    Resolution resolution = resolve(method);
                    if (resolution.target != null) {
                        LexToken token = methodNameToken(unit, tree, method.getSimpleName().toString());
                        if (token == null) {
                            problems.add(problem(unit, positions.getStartPosition(unit, tree), "Cannot locate the declaration of method " + method));
                        } else {
                            addEdit(token.start, token.end, resolution.target);
                        }
                    }
                }
                return super.visitMethod(tree, unused);
            }

            private boolean insideMappedTypeSelect() {
                TreePath parent = getCurrentPath().getParentPath();
                while (parent != null && parent.getLeaf() instanceof MemberSelectTree) {
                    MemberSelectTree select = (MemberSelectTree) parent.getLeaf();
                    if (select.getIdentifier().contentEquals("class") || select.getIdentifier().contentEquals("this") || select.getIdentifier().contentEquals("super")) {
                        parent = parent.getParentPath();
                        continue;
                    }
                    Element parentElement = trees.getElement(parent);
                    if (parentElement instanceof TypeElement) {
                        return true;
                    }
                    parent = parent.getParentPath();
                }
                return false;
            }

            private void rewriteImport(ImportTree tree) {
                if (!(tree.getQualifiedIdentifier() instanceof ExpressionTree expression)) {
                    return;
                }
                long start = positions.getStartPosition(unit, tree);
                long end = positions.getEndPosition(unit, tree);
                if (start < 0 || end < 0) {
                    return;
                }
                String original = sourceText.get(unit).substring((int) start, (int) end);
                Matcher matcher = IMPORT.matcher(original);
                if (!matcher.matches()) {
                    return;
                }
                boolean isStatic = matcher.group(1) != null;
                String qualified = matcher.group(2);
                if (qualified.endsWith(".*")) {
                    String owner = qualified.substring(0, qualified.length() - 2);
                    String mapped;
                    if (isStatic) {
                        TypeElement type = elements.getTypeElement(owner);
                        mapped = type == null ? null : mappedType(type);
                    } else {
                        try {
                            mapped = mappings.mapPackage(owner).orElse(null);
                        } catch (IllegalArgumentException ambiguous) {
                            if (allowAnalysisErrors) {
                                mapped = null;
                            } else {
                                problems.add(problem(unit, start, ambiguous.getMessage()));
                                failed = true;
                                mapped = null;
                            }
                        }
                    }
                    if (mapped != null) {
                        addEdit((int) start, (int) end, "import " + (isStatic ? "static " : "") + mapped + ".*;");
                    }
                    return;
                }

                TreePath expressionPath = new TreePath(getCurrentPath(), expression);
                Element element = trees.getElement(expressionPath);
                if (element == null) {
                    if (isStatic) {
                        int dot = qualified.lastIndexOf('.');
                        if (dot > 0) {
                            TypeElement ownerType = elements.getTypeElement(qualified.substring(0, dot));
                            if (ownerType != null) {
                                String memberName = qualified.substring(dot + 1);
                                Set<String> targetNames = new LinkedHashSet<>();
                                for (Element member : elements.getAllMembers(ownerType)) {
                                    if (!member.getSimpleName().contentEquals(memberName)) {
                                        continue;
                                    }
                                    Resolution memberResolution = resolve(member);
                                    if (memberResolution.target != null) {
                                        targetNames.add(memberResolution.target);
                                    }
                                }
                                if (!targetNames.isEmpty()) {
                                    String mappedOwner = mappedType(ownerType);
                                    String owner = mappedOwner == null ? canonicalClassName(ownerType) : canonicalName(mappedOwner);
                                    String replacement = targetNames.stream()
                                            .map(name -> "import static " + owner + '.' + name + ';')
                                            .collect(java.util.stream.Collectors.joining(System.lineSeparator()));
                                    addEdit((int) start, (int) end, replacement);
                                }
                            }
                        }
                    }
                    return;
                }
                Resolution resolution = resolve(element);
                if (resolution.target == null) {
                    return;
                }
                String mapped;
                if (element instanceof TypeElement) {
                    String canonical = canonicalName(resolution.target);
                    String allocated = allocateTargetName(resolution.target);
                    PlannedImport plan = plannedImports.get(canonical);
                    if (allocated.equals(canonical) || plan == null || !plan.needsImport() || !emittedImports.add(canonical)) {
                        addEdit((int) start, (int) end, "");
                    } else {
                        addEdit((int) start, (int) end, "import " + canonical + ";");
                    }
                    return;
                } else {
                    Element enclosing = element.getEnclosingElement();
                    if (!(enclosing instanceof TypeElement ownerType)) {
                        return;
                    }
                    String mappedOwner = mappedType(ownerType);
                    String owner = mappedOwner == null ? canonicalClassName(ownerType) : canonicalName(mappedOwner);
                    mapped = owner + '.' + resolution.target;
                }
                addEdit((int) start, (int) end, "import " + (isStatic ? "static " : "") + mapped + ";");
            }

            private Resolution resolve(Element element) {
                if (element instanceof TypeElement type) {
                    String source = binaryName(type);
                    if (!mappings.isKnownSourceType(source)) {
                        return Resolution.none();
                    }
                    String target = mappings.mapType(source).orElse(null);
                    if (target == null) {
                        problems.add(problem(unit, positions.getStartPosition(unit, findTree(element)), "Yarn type has no Mojmap target: " + source));
                        failed = true;
                        return Resolution.none();
                    }
                    return new Resolution(target, true);
                }
                if (element instanceof ExecutableElement method) {
                    Resolution direct = directMember(method, true);
                    if (direct != null) {
                        return direct;
                    }
                    Resolution overridden = resolveOverride(method);
                    return overridden == null ? Resolution.none() : overridden;
                }
                if (element instanceof VariableElement variable && (variable.getKind() == ElementKind.FIELD || variable.getKind() == ElementKind.ENUM_CONSTANT)) {
                    Resolution direct = directMember(variable, false);
                    return direct == null ? Resolution.none() : direct;
                }
                return Resolution.none();
            }

            private Resolution directMember(Element member, boolean method) {
                Element enclosing = member.getEnclosingElement();
                if (!(enclosing instanceof TypeElement ownerType)) {
                    return null;
                }
                String owner = binaryName(ownerType);
                String name = member.getSimpleName().toString();
                String descriptor;
                boolean known;
                String target;
                if (method) {
                    descriptor = methodDescriptor((ExecutableElement) member);
                    known = mappings.isKnownSourceMethod(owner, name, descriptor);
                    target = mappings.mapMethod(owner, name, descriptor).orElse(null);
                } else {
                    descriptor = descriptor(types.erasure(member.asType()));
                    known = mappings.isKnownSourceField(owner, name, descriptor);
                    target = mappings.mapField(owner, name, descriptor).orElse(null);
                }
                if (target != null) {
                    return new Resolution(target, false);
                }
                if (known) {
                    Tree declaration = findTree(member);
                    long position = declaration == null ? -1 : positions.getStartPosition(unit, declaration);
                    problems.add(problem(unit, position, "Yarn member has no Mojmap target: " + owner + '.' + name + descriptor));
                    failed = true;
                }
                return null;
            }

            private Resolution resolveOverride(ExecutableElement method) {
                if (methodResolutions.containsKey(method)) {
                    return methodResolutions.get(method);
                }
                if (!(method.getEnclosingElement() instanceof TypeElement owner)) {
                    return null;
                }
                // Break recursive interface cycles before inspecting ancestors.
                methodResolutions.put(method, Resolution.none());
                Set<String> targets = new LinkedHashSet<>();
                for (TypeElement superType : allSupertypes(owner)) {
                    for (Element candidateElement : superType.getEnclosedElements()) {
                        if (!(candidateElement instanceof ExecutableElement candidate) || candidate.getKind() != ElementKind.METHOD) {
                            continue;
                        }
                        if (!candidate.getSimpleName().equals(method.getSimpleName()) || candidate.getParameters().size() != method.getParameters().size()) {
                            continue;
                        }
                        boolean overrides;
                        try {
                            overrides = elements.overrides(method, candidate, owner);
                        } catch (IllegalArgumentException e) {
                            overrides = false;
                        }
                        if (!overrides) {
                            continue;
                        }
                        Resolution candidateResolution = resolve(candidate);
                        if (candidateResolution.target != null) {
                            targets.add(candidateResolution.target);
                        }
                    }
                }
                Resolution result;
                if (targets.size() > 1) {
                    Tree declaration = findTree(method);
                    long position = declaration == null ? -1 : positions.getStartPosition(unit, declaration);
                    problems.add(problem(unit, position, "Overridden Minecraft methods require different target names: " + targets));
                    failed = true;
                    result = Resolution.none();
                } else {
                    result = targets.isEmpty() ? Resolution.none() : new Resolution(targets.iterator().next(), false);
                }
                methodResolutions.put(method, result);
                return result;
            }

            private Set<TypeElement> allSupertypes(TypeElement type) {
                Set<TypeElement> result = new LinkedHashSet<>();
                collectSupertypes(type.asType(), result);
                result.remove(type);
                return result;
            }

            private void collectSupertypes(TypeMirror mirror, Set<TypeElement> result) {
                for (TypeMirror supertype : types.directSupertypes(mirror)) {
                    if (supertype instanceof DeclaredType declared && declared.asElement() instanceof TypeElement type) {
                        if (result.add(type)) {
                            collectSupertypes(supertype, result);
                        }
                    }
                }
            }

            private String mappedType(TypeElement type) {
                String source = binaryName(type);
                return mappings.mapType(source).map(JavaSourceMigration::canonicalName).orElse(null);
            }

            String methodName(ExecutableElement method) {
                Resolution resolution = resolve(method);
                return resolution.target;
            }

            private String methodDescriptor(ExecutableElement method) {
                StringBuilder descriptor = new StringBuilder("(");
                for (VariableElement parameter : method.getParameters()) {
                    descriptor.append(descriptor(types.erasure(parameter.asType())));
                }
                descriptor.append(')');
                if (method.getKind() == ElementKind.CONSTRUCTOR) {
                    descriptor.append('V');
                } else {
                    descriptor.append(descriptor(types.erasure(method.getReturnType())));
                }
                return descriptor.toString();
            }

            private void initializeReservedNames() {
                for (Tree declaration : unit.getTypeDecls()) {
                    if (declaration instanceof ClassTree type) {
                        reservedSimpleNames.put(type.getSimpleName().toString(), "<declared:" + type.getSimpleName() + '>');
                    }
                }
                for (ImportTree importTree : unit.getImports()) {
                    if (importTree.isStatic() || importTree.getQualifiedIdentifier().toString().endsWith(".*")) {
                        continue;
                    }
                    String qualified = importTree.getQualifiedIdentifier().toString();
                    TreePath path = TreePath.getPath(unit, importTree.getQualifiedIdentifier());
                    Element imported = path == null ? null : trees.getElement(path);
                    if (imported instanceof TypeElement type) {
                        String internal = binaryName(type);
                        if (mappings.isKnownSourceType(internal)) {
                            continue; // The import itself is rewritten to the mapped target type.
                        }
                    }
                    reservedSimpleNames.put(qualified.substring(qualified.lastIndexOf('.') + 1), qualified);
                }
            }

            /** Reserves a simple name for an import or qualifies this use if another declaration owns it. */
            String allocateTargetName(String targetInternalName) {
                String canonical = canonicalName(targetInternalName);
                int dot = canonical.lastIndexOf('.');
                String simple = dot < 0 ? canonical : canonical.substring(dot + 1);
                String targetPackage = dot < 0 ? "" : canonical.substring(0, dot);
                String owner = reservedSimpleNames.get(simple);
                if (owner != null) {
                    return owner.equals(canonical) ? simple : canonical;
                }
                reservedSimpleNames.put(simple, canonical);
                if (targetPackage.isEmpty() || targetPackage.equals("java.lang") || targetPackage.equals(sourcePackage)) {
                    return simple;
                }
                plannedImports.put(canonical, new PlannedImport(simple, true));
                return simple;
            }

            void addPlannedImports() {
                List<String> missing = new ArrayList<>();
                for (Map.Entry<String, PlannedImport> entry : plannedImports.entrySet()) {
                    if (entry.getValue().needsImport() && !emittedImports.contains(entry.getKey())) {
                        missing.add("import " + entry.getKey() + ";");
                    }
                }
                if (missing.isEmpty()) {
                    return;
                }
                String lineSeparator = sourceText.get(unit).contains("\r\n") ? "\r\n" : "\n";
                String block = String.join(lineSeparator, missing);
                long lastImportEnd = -1;
                for (ImportTree importTree : unit.getImports()) {
                    lastImportEnd = Math.max(lastImportEnd, positions.getEndPosition(unit, importTree));
                }
                if (lastImportEnd >= 0) {
                    addEdit((int) lastImportEnd, (int) lastImportEnd, lineSeparator + block);
                    return;
                }
                PackageTree packageTree = unit.getPackage();
                if (packageTree != null) {
                    long packageEnd = positions.getEndPosition(unit, packageTree);
                    addEdit((int) packageEnd, (int) packageEnd, lineSeparator + lineSeparator + block);
                } else {
                    addEdit(0, 0, block + lineSeparator + lineSeparator);
                }
            }

            private void addEdit(int start, int end, String replacement) {
                if (start < 0 || end < start || end > sourceText.get(unit).length()) {
                    return;
                }
                TextEdit edit = new TextEdit(start, end, replacement);
                TextEdit old = edits.putIfAbsent(start, edit);
                if (old != null && old.end != end) {
                    problems.add(problem(unit, start, "Two different rewrites start at the same source position"));
                    failed = true;
                }
            }

            private List<String> mixinTargets(ClassTree type) {
                List<String> result = new ArrayList<>();
                for (AnnotationTree annotation : type.getModifiers().getAnnotations()) {
                    if (!simpleName(annotation.getAnnotationType().toString()).equals("Mixin")) {
                        continue;
                    }
                    for (ExpressionTree expression : annotationExpressions(annotation)) {
                        collectMixinTargets(annotation, expression, result);
                    }
                }
                return result;
            }

            private void collectMixinTargets(AnnotationTree annotation, ExpressionTree expression, List<String> result) {
                for (ExpressionTree item : flattenArray(expression)) {
                    Element element = null;
                    if (item.getKind() == Tree.Kind.MEMBER_SELECT && item instanceof MemberSelectTree select
                            && select.getIdentifier().contentEquals("class")) {
                        TreePath path = TreePath.getPath(unit, select.getExpression());
                        element = path == null ? null : trees.getElement(path);
                    }
                    if (element instanceof TypeElement type) {
                        result.add(binaryName(type));
                    } else if (item instanceof LiteralTree literal && literal.getValue() instanceof String value) {
                        String internal = value.replace('.', '/');
                        if (mappings.isKnownSourceType(internal)) {
                            result.add(internal);
                        }
                    }
                }
            }

            private void rewriteAnnotation(AnnotationTree annotation) {
                String annotationName = simpleName(annotation.getAnnotationType().toString());
                MixinContext context = mixinContexts.peek();
                for (Map.Entry<String, ExpressionTree> argument : annotationArguments(annotation).entrySet()) {
                    String attribute = argument.getKey();
                    ExpressionTree expression = argument.getValue();
                    if (annotationName.equals("Mixin") && attribute.equals("targets")) {
                        rewriteStringExpressions(expression, this::mapDottedType);
                    } else if (context != null && annotationName.equals("At") && attribute.equals("target")) {
                        rewriteStringExpressions(expression, this::mapAtTarget);
                    } else if (context != null && (annotationName.equals("Accessor") || annotationName.equals("Invoker"))
                            && (attribute.equals("value"))) {
                        boolean method = annotationName.equals("Invoker");
                        rewriteStringExpressions(expression, value -> mapMixinMember(context, value, method));
                    } else if (context != null && isMethodSelectorAnnotation(annotationName) && attribute.equals("method")) {
                        rewriteStringExpressions(expression, value -> mapMethodSelector(context, value));
                    }
                }
            }

            private boolean isMethodSelectorAnnotation(String name) {
                return switch (name) {
                    case "Inject", "Redirect", "ModifyArg", "ModifyArgs", "ModifyConstant", "ModifyVariable", "WrapOperation", "WrapWithCondition" -> true;
                    default -> false;
                };
            }

            private void rewriteStringExpressions(ExpressionTree expression, java.util.function.UnaryOperator<String> mapper) {
                for (ExpressionTree item : flattenArray(expression)) {
                    if (!(item instanceof LiteralTree literal) || !(literal.getValue() instanceof String value)) {
                        continue;
                    }
                    String mapped = mapper.apply(value);
                    if (mapped != null && !mapped.equals(value)) {
                        long start = positions.getStartPosition(unit, item);
                        long end = positions.getEndPosition(unit, item);
                        addEdit((int) start, (int) end, quoteJava(mapped));
                    }
                }
            }

            private String mapDottedType(String value) {
                String internal = value.replace('.', '/');
                if (!mappings.isKnownSourceType(internal)) {
                    return value;
                }
                String target = mappings.mapType(internal).orElse(null);
                if (target == null) {
                    problems.add(problem(unit, -1, "Mixin target has no Mojmap type: " + value));
                    failed = true;
                    return value;
                }
                return canonicalName(target);
            }

            private String mapMixinMember(MixinContext context, String sourceName, boolean method) {
                if (sourceName.contains("*") || sourceName.contains("(")) {
                    failMixin("Accessor/Invoker name must be one concrete member: " + sourceName);
                    return sourceName;
                }
                Set<String> targets = new LinkedHashSet<>();
                for (String owner : context.targets()) {
                    TypeElement type = lookupType(owner);
                    if (type == null) {
                        continue;
                    }
                    for (Element member : elements.getAllMembers(type)) {
                        if (!member.getSimpleName().contentEquals(sourceName)) {
                            continue;
                        }
                        if (method && member instanceof ExecutableElement executable) {
                            Resolution resolution = resolve(executable);
                            if (resolution.target != null) {
                                targets.add(resolution.target);
                            }
                        } else if (!method && member instanceof VariableElement variable && variable.getKind() == ElementKind.FIELD) {
                            Resolution resolution = directMember(variable, false);
                            if (resolution != null && resolution.target != null) {
                                targets.add(resolution.target);
                            }
                        }
                    }
                    if (method) {
                        for (String name : mappings.targetMethodNames(owner, sourceName)) {
                            targets.add(name);
                        }
                    } else {
                        for (String name : mappings.targetFieldNames(owner, sourceName)) {
                            targets.add(name);
                        }
                    }
                }
                if (targets.size() > 1) {
                    failMixin("Mixin member name is ambiguous after mapping: " + sourceName + " -> " + targets);
                    return sourceName;
                }
                return targets.isEmpty() ? sourceName : targets.iterator().next();
            }

            private String mapMethodSelector(MixinContext context, String selector) {
                if (selector.startsWith("L")) {
                    return mapAtTarget(selector);
                }
                if (selector.contains("*")) {
                    failMixin("Wildcard Mixin method selectors cannot be mapped safely: " + selector);
                    return selector;
                }
                int open = selector.indexOf('(');
                String sourceName = open < 0 ? selector : selector.substring(0, open);
                String descriptor = open < 0 ? null : mappings.mapDescriptor(selector.substring(open));
                Set<String> targets = new LinkedHashSet<>();
                for (String owner : context.targets()) {
                    if (descriptor != null) {
                        mappings.mapMethod(owner, sourceName, selector.substring(open)).ifPresent(targets::add);
                    } else {
                        targets.addAll(mappings.targetMethodNames(owner, sourceName));
                        TypeElement type = lookupType(owner);
                        if (type != null) {
                            for (Element member : elements.getAllMembers(type)) {
                                if (member instanceof ExecutableElement method && member.getSimpleName().contentEquals(sourceName)) {
                                    Resolution resolution = resolve(method);
                                    if (resolution.target != null) {
                                        targets.add(resolution.target);
                                    }
                                }
                            }
                        }
                    }
                }
                if (targets.size() > 1) {
                    failMixin("Mixin method selector maps to several names: " + selector + " -> " + targets);
                    return selector;
                }
                if (targets.isEmpty()) {
                    return selector;
                }
                return targets.iterator().next() + (descriptor == null ? "" : descriptor);
            }

            private String mapAtTarget(String selector) {
                if (!selector.startsWith("L")) {
                    return selector;
                }
                int ownerEnd = selector.indexOf(';');
                if (ownerEnd < 2) {
                    failMixin("Malformed Mixin target descriptor: " + selector);
                    return selector;
                }
                String sourceOwner = selector.substring(1, ownerEnd);
                String targetOwner = sourceOwner;
                if (mappings.isKnownSourceType(sourceOwner)) {
                    targetOwner = mappings.mapType(sourceOwner).orElse(null);
                    if (targetOwner == null) {
                        failMixin("Mixin target type has no Mojmap name: " + sourceOwner);
                        return selector;
                    }
                }
                String rest = selector.substring(ownerEnd + 1);
                if (rest.isEmpty()) {
                    return 'L' + targetOwner + ';';
                }
                int open = rest.indexOf('(');
                if (open >= 0) {
                    String sourceName = rest.substring(0, open);
                    String sourceDescriptor = rest.substring(open);
                    String targetName = mappings.mapMethod(sourceOwner, sourceName, sourceDescriptor).orElse(sourceName);
                    return 'L' + targetOwner + ';' + targetName + mappings.mapDescriptor(sourceDescriptor);
                }
                int colon = rest.indexOf(':');
                String sourceName = colon < 0 ? rest : rest.substring(0, colon);
                String suffix = colon < 0 ? "" : rest.substring(colon);
                String targetName = mappings.targetFieldNames(sourceOwner, sourceName).stream().findFirst().orElse(sourceName);
                return 'L' + targetOwner + ';' + targetName + suffix;
            }

            private TypeElement lookupType(String internalName) {
                return elements.getTypeElement(canonicalName(internalName));
            }

            private Map<String, ExpressionTree> annotationArguments(AnnotationTree annotation) {
                Map<String, ExpressionTree> result = new LinkedHashMap<>();
                for (ExpressionTree argument : annotation.getArguments()) {
                    if (argument instanceof AssignmentTree assignment) {
                        result.put(assignment.getVariable().toString(), assignment.getExpression());
                    } else {
                        result.put("value", argument);
                    }
                }
                return result;
            }

            private List<ExpressionTree> annotationExpressions(AnnotationTree annotation) {
                return new ArrayList<>(annotationArguments(annotation).values());
            }

            private List<ExpressionTree> flattenArray(ExpressionTree expression) {
                if (expression instanceof NewArrayTree array) {
                    List<ExpressionTree> result = new ArrayList<>();
                    if (array.getInitializers() != null) {
                        for (ExpressionTree initializer : array.getInitializers()) {
                            result.addAll(flattenArray(initializer));
                        }
                    }
                    return result;
                }
                return List.of(expression);
            }

            private String simpleName(String qualified) {
                int dot = qualified.lastIndexOf('.');
                return dot < 0 ? qualified : qualified.substring(dot + 1);
            }

            private String quoteJava(String value) {
                return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r") + "\"";
            }

            private void failMixin(String message) {
                problems.add(problem(unit, -1, message));
                failed = true;
            }
        }

        private Tree findTree(Element element) {
            return trees.getTree(element);
        }

        private void rewriteJavadocReferences(CompilationUnitTree unit, Map<Integer, TextEdit> edits, Editor editor) {
            new TreePathScanner<Void, Void>() {
                @Override
                public Void scan(Tree tree, Void unused) {
                    if (tree == null) {
                        return null;
                    }
                    TreePath path = new TreePath(getCurrentPath() == null ? new TreePath(unit) : getCurrentPath(), tree);
                    DocCommentTree comment = docTrees.getDocCommentTree(path);
                    if (comment != null) {
                        new DocTreePathScanner<Void, Void>() {
                            @Override
                            public Void visitReference(ReferenceTree reference, Void ignored) {
                                Element element = docTrees.getElement(getCurrentPath());
                                String mapped = mapDocReference(reference.getSignature(), element, editor);
                                if (mapped != null && !mapped.equals(reference.getSignature())) {
                                    long start = docTrees.getSourcePositions().getStartPosition(unit, comment, reference);
                                    long end = docTrees.getSourcePositions().getEndPosition(unit, comment, reference);
                                    if (start >= 0 && end >= start) {
                                        TextEdit edit = new TextEdit((int) start, (int) end, mapped);
                                        edits.putIfAbsent(edit.start(), edit);
                                    }
                                }
                                return super.visitReference(reference, ignored);
                            }
                        }.scan(new DocTreePath(path, comment), null);
                    }
                    return super.scan(tree, unused);
                }
            }.scan(unit, null);
        }

        private String mapDocReference(String signature, Element element, Editor editor) {
            if (element instanceof TypeElement type) {
                String target = mappings.mapType(binaryName(type)).orElse(null);
                if (target == null) {
                    return null;
                }
                return editor.allocateTargetName(target);
            }
            Resolution resolved = resolveDocElement(element);
            if (resolved.target == null) {
                return null;
            }
            int hash = signature.indexOf('#');
            int paren = signature.indexOf('(');
            String suffix = paren < 0 ? "" : signature.substring(paren);
            if (hash < 0) {
                return resolved.target + suffix;
            }
            String ownerText = signature.substring(0, hash);
            String owner = "";
            if (!ownerText.isEmpty() && element.getEnclosingElement() instanceof TypeElement ownerType) {
                String mappedOwner = mappings.mapType(binaryName(ownerType)).map(editor::allocateTargetName).orElse(null);
                if (mappedOwner != null) {
                    owner = mappedOwner;
                } else {
                    owner = ownerText;
                }
            }
            return owner + '#' + resolved.target + suffix;
        }

        private Resolution resolveDocElement(Element element) {
            if (element instanceof ExecutableElement method) {
                String owner = binaryName((TypeElement) method.getEnclosingElement());
                String name = method.getSimpleName().toString();
                String descriptor = methodDescriptor(method);
                String target = mappings.mapMethod(owner, name, descriptor).orElse(null);
                if (target != null) {
                    return new Resolution(target, false);
                }
                return new ResolutionAccess().resolve(method);
            }
            if (element instanceof VariableElement field && field.getKind() == ElementKind.FIELD) {
                String owner = binaryName((TypeElement) field.getEnclosingElement());
                String name = field.getSimpleName().toString();
                String descriptor = descriptor(types.erasure(field.asType()));
                return mappings.mapField(owner, name, descriptor).map(target -> new Resolution(target, false)).orElse(Resolution.none());
            }
            return Resolution.none();
        }

        private LexToken lastIdentifier(CompilationUnitTree unit, Tree tree) {
            long start = positions.getStartPosition(unit, tree);
            long end = positions.getEndPosition(unit, tree);
            LexToken result = null;
            for (LexToken token : tokens.get(unit)) {
                if (token.start() < start || token.end() > end) {
                    continue;
                }
                if (token.kind() == TokenKind.IDENTIFIER) {
                    result = token;
                }
            }
            return result;
        }

        private LexToken methodNameToken(CompilationUnitTree unit, MethodTree method, String expected) {
            long start = positions.getStartPosition(unit, method);
            long end = method.getBody() == null
                    ? positions.getEndPosition(unit, method)
                    : positions.getStartPosition(unit, method.getBody());
            List<LexToken> unitTokens = tokens.get(unit);
            for (int i = 0; i < unitTokens.size(); i++) {
                LexToken token = unitTokens.get(i);
                if (token.start() < start || token.end() > end || token.kind() != TokenKind.IDENTIFIER || !token.text().equals(expected)) {
                    continue;
                }
                for (int next = i + 1; next < unitTokens.size(); next++) {
                    LexToken following = unitTokens.get(next);
                    if (following.start() >= end) {
                        break;
                    }
                    if (following.text().equals("(")) {
                        return token;
                    }
                    if (following.kind() == TokenKind.IDENTIFIER || following.text().equals(".") || following.text().equals("@")) {
                        continue;
                    }
                    break;
                }
            }
            return null;
        }

        private Resolution resolve(Element element) {
            // Used by collision checks as well as the editor; an Editor records all diagnostics.
            return new ResolutionAccess().resolve(element);
        }

        private final class ResolutionAccess {
            Resolution resolve(Element element) {
                if (element instanceof TypeElement type) {
                    return mappings.mapType(binaryName(type)).map(t -> new Resolution(t, true)).orElse(Resolution.none());
                }
                if (element instanceof ExecutableElement method) {
                    String owner = binaryName((TypeElement) method.getEnclosingElement());
                    String name = method.getSimpleName().toString();
                    String desc = methodDescriptor(method);
                    String target = mappings.mapMethod(owner, name, desc).orElse(null);
                    if (target != null) {
                        return new Resolution(target, false);
                    }
                    Resolution cached = methodResolutions.get(method);
                    if (cached != null) {
                        return cached;
                    }
                    Set<String> targets = new LinkedHashSet<>();
                    TypeElement ownerType = (TypeElement) method.getEnclosingElement();
                    for (TypeMirror superMirror : types.directSupertypes(ownerType.asType())) {
                        collectResolvedOverrides(method, ownerType, superMirror, targets, new HashSet<>());
                    }
                    Resolution result = targets.size() == 1 ? new Resolution(targets.iterator().next(), false) : Resolution.none();
                    methodResolutions.put(method, result);
                    return result;
                }
                return Resolution.none();
            }

            private void collectResolvedOverrides(ExecutableElement method, TypeElement owner, TypeMirror superMirror, Set<String> targets, Set<String> seen) {
                if (!(superMirror instanceof DeclaredType declared) || !(declared.asElement() instanceof TypeElement superType) || !seen.add(binaryName(superType))) {
                    return;
                }
                for (Element candidateElement : superType.getEnclosedElements()) {
                    if (candidateElement instanceof ExecutableElement candidate && candidate.getKind() == ElementKind.METHOD
                            && candidate.getSimpleName().equals(method.getSimpleName()) && candidate.getParameters().size() == method.getParameters().size()) {
                        try {
                            if (elements.overrides(method, candidate, owner)) {
                                Resolution candidateResolution = resolve(candidate);
                                if (candidateResolution.target != null) {
                                    targets.add(candidateResolution.target);
                                }
                            }
                        } catch (IllegalArgumentException ignored) {
                            // A malformed or unresolved candidate cannot provide a safe target name.
                        }
                    }
                }
                for (TypeMirror parent : types.directSupertypes(superMirror)) {
                    collectResolvedOverrides(method, owner, parent, targets, seen);
                }
            }
        }

        private String methodDescriptor(ExecutableElement method) {
            StringBuilder descriptor = new StringBuilder("(");
            for (VariableElement parameter : method.getParameters()) {
                descriptor.append(descriptor(types.erasure(parameter.asType())));
            }
            descriptor.append(')');
            descriptor.append(method.getKind() == ElementKind.CONSTRUCTOR ? 'V' : descriptor(types.erasure(method.getReturnType())));
            return descriptor.toString();
        }

        private String descriptor(TypeMirror erased) {
            TypeKind kind = erased.getKind();
            return switch (kind) {
                case BOOLEAN -> "Z";
                case BYTE -> "B";
                case SHORT -> "S";
                case INT -> "I";
                case LONG -> "J";
                case CHAR -> "C";
                case FLOAT -> "F";
                case DOUBLE -> "D";
                case VOID -> "V";
                case ARRAY -> '[' + descriptor(((ArrayType) erased).getComponentType());
                case DECLARED -> "L" + binaryName((TypeElement) ((DeclaredType) erased).asElement()) + ';';
                case ERROR -> {
                    // Tolerant inverse analysis may still retain a named error type while another unrelated
                    // compilation unit is incomplete. Its printed name is sufficient to identify this signature.
                    String name = erased.toString();
                    yield "L" + name.replace('.', '/') + ';';
                }
                default -> throw new IllegalArgumentException("Unsupported erased type in a mapped signature: " + erased);
            };
        }

        private String binaryName(TypeElement type) {
            return elements.getBinaryName(type).toString().replace('.', '/');
        }

        private void validateOutputCollisions(List<MigratedSource> results) throws MigrationException {
            Map<String, Path> outputs = new HashMap<>();
            for (MigratedSource result : results) {
                Path previous = outputs.putIfAbsent(result.outputRelativePath(), result.input());
                if (previous != null) {
                    problems.add(new Problem(result.input(), -1, -1, "Several selected sources map to the same output: " + result.outputRelativePath()));
                }
            }
            if (!problems.isEmpty()) {
                throw new MigrationException(problems);
            }
        }

        private String fallbackOutput(CompilationUnitTree unit, String source) {
            Path input = selectedInputs.get(indexOf(unit));
            return input.getFileName().toString();
        }

        private String outputPath(CompilationUnitTree unit, String source) {
            String packageName = unit.getPackageName() == null ? "" : unit.getPackageName().toString();
            String fileName = selectedInputs.get(indexOf(unit)).getFileName().toString();
            String publicType = null;
            for (Tree declaration : unit.getTypeDecls()) {
                if (declaration instanceof ClassTree classTree && classTree.getModifiers().getFlags().contains(Modifier.PUBLIC)) {
                    publicType = classTree.getSimpleName().toString();
                    break;
                }
            }
            ResolvedOutputName mappedName = mappedDeclarationName(unit, publicType);
            if (mappedName != null) {
                packageName = mappedName.packageName;
                fileName = mappedName.simpleName + ".java";
            } else if (publicType != null) {
                fileName = publicType + ".java";
            }
            return (packageName.isEmpty() ? "" : packageName.replace('.', '/') + '/') + fileName;
        }

        private ResolvedOutputName mappedDeclarationName(CompilationUnitTree unit, String publicType) {
            if (publicType == null) {
                return null;
            }
            for (Tree declaration : unit.getTypeDecls()) {
                if (!(declaration instanceof ClassTree classTree) || !classTree.getSimpleName().contentEquals(publicType)) {
                    continue;
                }
                Element element = trees.getElement(new TreePath(new TreePath(unit), declaration));
                if (element instanceof TypeElement type) {
                    String target = mappings.mapType(binaryName(type)).orElse(null);
                    if (target != null) {
                        String canonical = canonicalName(target);
                        int dot = canonical.lastIndexOf('.');
                        return new ResolvedOutputName(dot < 0 ? "" : canonical.substring(0, dot), dot < 0 ? canonical : canonical.substring(dot + 1));
                    }
                }
                break;
            }
            return null;
        }

        private Problem problem(CompilationUnitTree unit, long position, String message) {
            Path file = Path.of(unit.getSourceFile().toUri());
            long line = 1;
            long column = 1;
            if (position >= 0) {
                String text = sourceText.get(unit);
                int safe = (int) Math.min(position, text.length());
                for (int i = 0; i < safe; i++) {
                    if (text.charAt(i) == '\n') {
                        line++;
                        column = 1;
                    } else {
                        column++;
                    }
                }
            } else {
                line = -1;
                column = -1;
            }
            return new Problem(file, line, column, message);
        }

        private List<LexToken> tokenize(String source) {
            List<LexToken> result = new ArrayList<>();
            int i = 0;
            while (i < source.length()) {
                char c = source.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                    continue;
                }
                if (c == '/' && i + 1 < source.length() && source.charAt(i + 1) == '/') {
                    i += 2;
                    while (i < source.length() && source.charAt(i) != '\n' && source.charAt(i) != '\r') {
                        i++;
                    }
                    continue;
                }
                if (c == '/' && i + 1 < source.length() && source.charAt(i + 1) == '*') {
                    i += 2;
                    while (i + 1 < source.length() && !(source.charAt(i) == '*' && source.charAt(i + 1) == '/')) {
                        i++;
                    }
                    i = Math.min(source.length(), i + 2);
                    continue;
                }
                int start = i;
                if (c == '"' && source.startsWith("\"\"\"", i)) {
                    i += 3;
                    while (i < source.length() && !source.startsWith("\"\"\"", i)) {
                        i += source.charAt(i) == '\\' ? 2 : 1;
                    }
                    i = Math.min(source.length(), i + 3);
                    result.add(new LexToken(TokenKind.STRING, start, i, source.substring(start, i)));
                    continue;
                }
                if (c == '"' || c == '\'') {
                    char quote = c;
                    i++;
                    while (i < source.length()) {
                        char current = source.charAt(i++);
                        if (current == '\\' && i < source.length()) {
                            i++;
                        } else if (current == quote) {
                            break;
                        }
                    }
                    result.add(new LexToken(TokenKind.STRING, start, i, source.substring(start, i)));
                    continue;
                }
                if (Character.isJavaIdentifierStart(c)) {
                    i++;
                    while (i < source.length() && Character.isJavaIdentifierPart(source.charAt(i))) {
                        i++;
                    }
                    result.add(new LexToken(TokenKind.IDENTIFIER, start, i, source.substring(start, i)));
                    continue;
                }
                i++;
                result.add(new LexToken(TokenKind.OTHER, start, i, source.substring(start, i)));
            }
            return result;
        }
    }

    private record ResolvedOutputName(String packageName, String simpleName) {
    }

    private record MixinContext(List<String> targets) {
    }

    private record PlannedImport(String simpleName, boolean needsImport) {
    }

    private record Resolution(String target, boolean type) {
        static Resolution none() {
            return new Resolution(null, false);
        }
    }

    private record TextEdit(int start, int end, String replacement) {
    }

    private static String canonicalName(String internalName) {
        return internalName.replace('/', '.').replace('$', '.');
    }

    private static String canonicalClassName(TypeElement type) {
        return type.getQualifiedName().toString();
    }

    private enum TokenKind { IDENTIFIER, STRING, OTHER }

    private record LexToken(TokenKind kind, int start, int end, String text) {
    }
}
