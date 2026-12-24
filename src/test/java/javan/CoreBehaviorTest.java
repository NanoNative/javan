package javan;

import javan.analysis.CallGraph;
import javan.analysis.CallEdge;
import javan.analysis.EntryPoint;
import javan.analysis.GeneratedObjectCloneSupport;
import javan.analysis.ReachabilityAnalyzer;
import javan.build.BindingLanguage;
import javan.build.BuildKind;
import javan.build.LibraryFormat;
import javan.classfile.BootstrapArgument;
import javan.classfile.ClassFile;
import javan.classfile.CodeAttribute;
import javan.classfile.CodeException;
import javan.classfile.DynamicRef;
import javan.classfile.FieldInfo;
import javan.classfile.FieldRef;
import javan.classfile.Instruction;
import javan.classfile.MethodInfo;
import javan.classfile.RecordComponentInfo;
import javan.cli.Command;
import javan.cli.Options;
import javan.codegen.CCodegen;
import javan.codegen.BytecodeToIR;
import javan.codegen.MethodDescriptor;
import javan.codegen.NativeLinker;
import javan.compat.BytecodeSupport;
import javan.compat.ExactMethodSupport;
import javan.compat.JdkCallSupport;
import javan.compat.NetworkApiSupport;
import javan.ir.IrClass;
import javan.ir.IrDispatch;
import javan.ir.IrDispatchTarget;
import javan.ir.IrExpression;
import javan.ir.IrField;
import javan.ir.IrFunction;
import javan.ir.IrInstruction;
import javan.ir.IrLocal;
import javan.ir.IrMethodMetadata;
import javan.ir.IrParameter;
import javan.ir.IrProgram;
import javan.ir.IrReflectedClass;
import javan.ir.IrSourceLocation;
import javan.ir.IrType;
import javan.profile.Profile;
import javan.util.Files2;
import javan.util.ProcessRunner;
import javan.util.Strings2;
import javan.verify.Diagnostic;
import javan.verify.ForbiddenApiRules;
import javan.classfile.MethodRef;
import javan.verify.StaticVerifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

final class CoreBehaviorTest {
    @TempDir
    private Path tempDir;

    @Test
    void stringsHexLongUsesUnsignedLowercaseText() {
        assertThat(Strings2.hexLong(-1L)).isEqualTo("ffffffffffffffff");
    }

    @Test
    void stringsReplaceCharRewritesOnlyMatchingCharacters() {
        assertThat(Strings2.replaceChar("a/b/c", '/', '.')).isEqualTo("a.b.c");
    }

    @Test
    void optionsParseBuildAndRunArguments() {
        final Options options = Options.parse(new String[]{
            "run",
            "app",
            "--main", "com.acme.Main",
            "--classes", "classes",
            "--classpath", "a.jar" + java.io.File.pathSeparator + "b.jar",
            "-o", "native-app",
            "--kind", "sharedlib",
            "--profile", "strict",
            "--export", "com.acme.Math.add",
            "--bindings", "c,rust",
            "--release",
            "--target", "linux-aarch64",
            "--",
            "one",
            "two"
        });

        assertThat(options.command()).isEqualTo(Command.RUN);
        assertThat(options.target()).contains(Path.of("app"));
        assertThat(options.mainClass()).contains("com.acme.Main");
        assertThat(options.classFolders()).containsExactly(Path.of("classes"));
        assertThat(options.classpathEntries()).containsExactly(Path.of("a.jar"), Path.of("b.jar"));
        assertThat(options.outputName()).contains("native-app");
        assertThat(options.buildKind()).isEqualTo(BuildKind.SHAREDLIB);
        assertThat(options.libraryFormats()).containsExactly(LibraryFormat.SHARED);
        assertThat(options.profile()).isEqualTo(Profile.STRICT);
        assertThat(options.exports()).containsExactly("com.acme.Math.add");
        assertThat(options.bindings()).containsExactly(BindingLanguage.C, BindingLanguage.RUST);
        assertThat(options.release()).isTrue();
        assertThat(options.targetTriple()).contains("linux-aarch64");
        assertThat(options.passthroughArgs()).containsExactly("one", "two");
    }

    @Test
    void optionsParseJarBuildKind() {
        final Options options = Options.parse(new String[]{"build", ".", "--kind", "jar"});

        assertThat(options.buildKind()).isEqualTo(BuildKind.JAR);
    }

    @Test
    void optionsParseJarAlias() {
        final Options options = Options.parse(new String[]{"build", ".", "--jar"});

        assertThat(options.buildKind()).isEqualTo(BuildKind.JAR);
    }

    @Test
    void optionsParseLibraryAliasWithBothFormats() {
        final Options options = Options.parse(new String[]{"build", ".", "--library", "--format", "both"});

        assertThat(options.buildKind()).isEqualTo(BuildKind.LIBRARY);
        assertThat(options.libraryFormats()).containsExactly(LibraryFormat.STATIC, LibraryFormat.SHARED);
    }

    @Test
    void optionsParseLibAliasWithStaticFormat() {
        final Options options = Options.parse(new String[]{"build", ".", "--lib", "--format", "static"});

        assertThat(options.buildKind()).isEqualTo(BuildKind.LIBRARY);
        assertThat(options.libraryFormats()).containsExactly(LibraryFormat.STATIC);
    }

    @Test
    void optionsParseLibraryKindWithSharedFormat() {
        final Options options = Options.parse(new String[]{"build", ".", "--kind", "library", "--format", "shared"});

        assertThat(options.buildKind()).isEqualTo(BuildKind.LIBRARY);
        assertThat(options.libraryFormats()).containsExactly(LibraryFormat.SHARED);
    }

    @Test
    void optionsRejectFormatForAppBuild() {
        assertThatThrownBy(() -> Options.parse(new String[]{"build", ".", "--format", "shared"}))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("--format requires --library");
    }

    @Test
    void optionsRejectContradictoryStaticLibraryFormat() {
        assertThatThrownBy(() -> Options.parse(new String[]{"build", ".", "--kind", "staticlib", "--format", "shared"}))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("--kind staticlib only supports --format static");
    }

    @Test
    void optionsRejectContradictorySharedLibraryFormat() {
        assertThatThrownBy(() -> Options.parse(new String[]{"build", ".", "--kind", "sharedlib", "--format", "static"}))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("--kind sharedlib only supports --format shared");
    }

    @Test
    void buildResultWithoutArtifactDoesNotPass() {
        final Javan.BuildResult result = new Javan.BuildResult(Optional.empty(), List.of());

        assertThat(result.pass()).isFalse();
    }

    @Test
    void buildResultWithFatalDiagnosticDoesNotPass() {
        final Javan.BuildResult result = new Javan.BuildResult(
            Optional.of(tempDir.resolve("app")),
            List.of(Diagnostic.error(
                "JAVAN031",
                "unsupported reachable JDK call",
                "com/acme/Main",
                "main()V",
                "java/lang/System.exit(I)V",
                "unsupported",
                "remove the call"
            ))
        );

        assertThat(result.pass()).isFalse();
    }

    @Test
    void buildResultWithArtifactAndWarningsPasses() {
        final Javan.BuildResult result = new Javan.BuildResult(
            Optional.of(tempDir.resolve("app")),
            List.of(Diagnostic.warning(
                "JAVAN130",
                "unsupported bytecode in unreachable code",
                "com/acme/Main",
                "dead()V",
                "invokedynamic",
                "unreachable",
                "remove dead code"
            ))
        );

        assertThat(result.pass()).isTrue();
    }

    @Test
    void entryPointEqualityPreservesRecordNullSemantics() {
        final EntryPoint left = new EntryPoint(null, null, null);
        final EntryPoint right = new EntryPoint(null, null, null);

        assertThat(left).isEqualTo(right);
        assertThat(left.hashCode()).isZero();
    }

    @Test
    void fileScannerIncludesNestedPackageNamedBuild() throws Exception {
        final Path classFile = tempDir.resolve("classes/javan/build/Foo.class");
        Files.createDirectories(classFile.getParent());
        Files.write(classFile, new byte[]{0});

        assertThat(Files2.findClassFiles(tempDir.resolve("classes"))).containsExactly(classFile);
    }

    @Test
    void commandRejectsUnknownValue() {
        assertThat(Command.parse("missing")).isEmpty();
    }

    @Test
    void profileParsesCliValues() {
        assertThat(Profile.parse("core")).contains(Profile.CORE);
        assertThat(Profile.parse("service")).contains(Profile.SERVICE);
        assertThat(Profile.parse("library")).contains(Profile.LIBRARY);
        assertThat(Profile.parse("strict")).contains(Profile.STRICT);
        assertThat(Profile.parse("missing")).isEmpty();
    }

    @Test
    void profileParsesAsciiCaseInsensitiveCliValues() {
        assertThat(Profile.parse("CORE")).contains(Profile.CORE);
    }

    @Test
    void profileReportsStableCliName() {
        assertThat(Profile.CORE.cliName()).isEqualTo("core");
        assertThat(Profile.SERVICE.cliName()).isEqualTo("service");
        assertThat(Profile.LIBRARY.cliName()).isEqualTo("library");
        assertThat(Profile.STRICT.cliName()).isEqualTo("strict");
    }

    @Test
    void stringsDetectNullAsBlank() {
        assertThat(Strings2.isBlank(null)).isTrue();
    }

    @Test
    void stringsDetectAsciiWhitespaceAsBlank() {
        assertThat(Strings2.isBlank(" \t\n\r\f")).isTrue();
    }

    @Test
    void stringsDetectVisibleCharactersAsNotBlank() {
        assertThat(Strings2.isBlank(" x ")).isFalse();
    }

    @Test
    void executableNameNormalizesAsciiNames() {
        assertThat(Strings2.executableName("com.acme.Hello Tool")).isEqualTo("hello-tool");
    }

    @Test
    void executableNameFallsBackForBlankValue() {
        assertThat(Strings2.executableName(" \t")).isEqualTo("app");
    }

    @Test
    void nativeLibraryLinkerReportsSharedAndStaticFailures() throws Exception {
        final Path badC = Files.writeString(tempDir.resolve("bad.c"), "int main(void) { return ;\n");
        final Path runtimeC = Files.writeString(tempDir.resolve("runtime.c"), "void runtime(void) {}\n");
        final NativeLinker linker = new NativeLinker();

        assertThatThrownBy(() -> linker.linkSharedLibrary(tempDir, badC, runtimeC, tempDir.resolve("libbad.dylib")))
            .isInstanceOf(IOException.class)
            .hasMessageContaining("Native shared library link failed");
        assertThatThrownBy(() -> linker.linkStaticLibrary(tempDir, badC, runtimeC, tempDir.resolve("libbad.a")))
            .isInstanceOf(IOException.class)
            .hasMessageContaining("Native compile failed");
    }

    @Test
    void nativeLibraryLinkerBuildsSharedLibrary() throws Exception {
        final Path libraryC = Files.writeString(tempDir.resolve("library.c"), "int javan_add(int a, int b) { return a + b; }\n");
        final Path runtimeC = Files.writeString(tempDir.resolve("runtime.c"), "void javan_runtime(void) {}\n");
        final Path output = tempDir.resolve("libok.dylib");

        final Path linked = new NativeLinker().linkSharedLibrary(tempDir, libraryC, runtimeC, output);

        assertThat(linked).isEqualTo(output);
        assertThat(output).isRegularFile();
    }

    @Test
    void nativeLibraryLinkerBuildsStaticLibrary() throws Exception {
        final Path libraryC = Files.writeString(tempDir.resolve("library.c"), "int javan_add(int a, int b) { return a + b; }\n");
        final Path runtimeC = Files.writeString(tempDir.resolve("runtime.c"), "void javan_runtime(void) {}\n");
        final Path output = tempDir.resolve("libok.a");

        final Path linked = new NativeLinker().linkStaticLibrary(tempDir, libraryC, runtimeC, output);

        assertThat(linked).isEqualTo(output);
        assertThat(output).isRegularFile();
    }

    @Test
    void bytecodeSupportClassifiesNativeRejectedAndUnknownOpcodes() {
        assertThat(BytecodeSupport.classify(190)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
        assertThat(BytecodeSupport.classify(188)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
        assertThat(BytecodeSupport.classify(197)).isEqualTo(BytecodeSupport.Status.RECOGNIZED_REJECTED);
        assertThat(BytecodeSupport.classify(255)).isEqualTo(BytecodeSupport.Status.UNKNOWN_FATAL);
        assertThat(BytecodeSupport.mnemonic(190)).isEqualTo("arraylength");
        assertThat(BytecodeSupport.mnemonic(255)).isEqualTo("opcode_255");
        assertThat(BytecodeSupport.mnemonic(-1)).isEqualTo("opcode_-1");
        assertThat(BytecodeSupport.knownOpcodes()).contains(0, 201).doesNotContain(255);
        assertThat(BytecodeSupport.nativeSupportedOpcodes())
            .contains(47, 48, 49, 80, 81, 82, 126, 146, 165, 166, 168, 169, 170, 171, 186, 188, 190, 200, 201)
            .doesNotContain(197);
        assertThat(BytecodeSupport.knownOpcodes()).containsExactlyElementsOf(BytecodeSupport.knownOpcodes());
    }

    @Test
    void bytecodeSupportClassifiesLongNegationAsNativeSupported() {
        assertThat(BytecodeSupport.classify(117)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
    }

    @Test
    void bytecodeSupportClassifiesDoubleToIntAsNativeSupported() {
        assertThat(BytecodeSupport.classify(142)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
    }

    @Test
    void bytecodeSupportClassifiesDoubleToLongAsNativeSupported() {
        assertThat(BytecodeSupport.classify(143)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
    }

    @Test
    void bytecodeSupportClassifiesDoubleToFloatAsNativeSupported() {
        assertThat(BytecodeSupport.classify(144)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
    }

    @Test
    void bytecodeSupportClassifiesLongToDoubleAsNativeSupported() {
        assertThat(BytecodeSupport.classify(138)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
    }

    @Test
    void bytecodeSupportClassifiesFloatToDoubleAsNativeSupported() {
        assertThat(BytecodeSupport.classify(141)).isEqualTo(BytecodeSupport.Status.NATIVE_SUPPORTED);
    }

    @Test
    void bytecodeSupportPublishesDoubleToInt() {
        assertThat(BytecodeSupport.nativeSupportedOpcodes()).contains(142);
    }

    @Test
    void bytecodeSupportPublishesDoubleToLong() {
        assertThat(BytecodeSupport.nativeSupportedOpcodes()).contains(143);
    }

    @Test
    void bytecodeSupportPublishesDoubleToFloat() {
        assertThat(BytecodeSupport.nativeSupportedOpcodes()).contains(144);
    }

    @Test
    void bytecodeSupportPublishesFloatToDouble() {
        assertThat(BytecodeSupport.nativeSupportedOpcodes()).contains(141);
    }

    @Test
    void bytecodeSupportPublishesLongNegation() {
        assertThat(BytecodeSupport.nativeSupportedOpcodes()).contains(117);
    }

    @Test
    void bytecodeSupportOpcodeListsAreSortedAndReadOnly() {
        final List<Integer> opcodes = BytecodeSupport.knownOpcodes();

        assertThat(opcodes).hasSize(202);
        assertThat(opcodes.isEmpty()).isFalse();
        assertThat(opcodes.contains(Integer.valueOf(0))).isTrue();
        assertThat(opcodes.contains(Integer.valueOf(255))).isFalse();
        assertThat(opcodes.contains("0")).isFalse();
        assertThat(opcodes.containsAll(List.of(0, 201))).isTrue();
        assertThat(opcodes.containsAll(List.of(0, 255))).isFalse();
        assertThat(opcodes.toArray()).hasSize(202);
        assertThat(opcodes.toArray(new Object[0])).hasSize(202);
        final Integer[] padded = opcodes.toArray(new Integer[203]);
        assertThat(padded[0]).isEqualTo(0);
        assertThat(padded[201]).isEqualTo(201);
        assertThat(padded[202]).isNull();
        assertThat(opcodes).containsExactlyElementsOf(BytecodeSupport.knownOpcodes());
        assertThatThrownBy(() -> opcodes.add(255)).isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> opcodes.remove(Integer.valueOf(0))).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void bytecodeSupportClassificationMatchesPublishedOpcodeTables() {
        final List<Integer> supported = BytecodeSupport.nativeSupportedOpcodes();
        final List<Integer> known = BytecodeSupport.knownOpcodes();

        for (int opcode = 0; opcode <= 201; opcode++) {
            final BytecodeSupport.Status expected = supported.contains(opcode)
                ? BytecodeSupport.Status.NATIVE_SUPPORTED
                : known.contains(opcode)
                    ? BytecodeSupport.Status.RECOGNIZED_REJECTED
                    : BytecodeSupport.Status.UNKNOWN_FATAL;
            assertThat(BytecodeSupport.classify(opcode))
                .as("opcode %s", opcode)
                .isEqualTo(expected);
        }
    }

    @Test
    void forbiddenRulesRejectDynamicApis() {
        final ForbiddenApiRules rules = new ForbiddenApiRules();

        assertThat(rules.forbiddenReason(new MethodRef("java/lang/Class", "forName", "(Ljava/lang/String;)Ljava/lang/Class;"))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/Class",
            "forName",
            "(Ljava/lang/String;ZLjava/lang/ClassLoader;)Ljava/lang/Class;"
        ))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/Class",
            "getDeclaredMethod",
            "(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;"
        ))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/Class",
            "getMethod",
            "(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;"
        ))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/ClassLoader", "loadClass", "(Ljava/lang/String;)Ljava/lang/Class;"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/ClassLoader", "getSystemClassLoader", "()Ljava/lang/ClassLoader;"))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/ClassLoader", "getSystemResourceAsStream", "(Ljava/lang/String;)Ljava/io/InputStream;"))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/ClassLoader", "getResourceAsStream", "(Ljava/lang/String;)Ljava/io/InputStream;"))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/ClassLoader$NativeLibrary", "load", "()V"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/reflect/Proxy", "newProxyInstance", "()Ljava/lang/Object;"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/reflect/Method", "getName", "()Ljava/lang/String;"
        ))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/reflect/Method", "getDeclaringClass", "()Ljava/lang/Class;"
        ))).isEmpty();
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/reflect/Method", "getParameterCount", "()I"
        ))).isEmpty();
        assertThat(List.of(
            new MethodRef("java/lang/reflect/Method", "getParameterTypes", "()[Ljava/lang/Class;"),
            new MethodRef("java/lang/reflect/Method", "getReturnType", "()Ljava/lang/Class;"),
            new MethodRef("java/lang/reflect/Method", "getModifiers", "()I"),
            new MethodRef("java/lang/reflect/Method", "canAccess", "(Ljava/lang/Object;)Z"),
            new MethodRef("java/lang/reflect/Method", "setAccessible", "(Z)V"),
            new MethodRef("java/lang/reflect/Method", "trySetAccessible", "()Z"),
            new MethodRef("java/lang/reflect/Method", "isAccessible", "()Z"),
            new MethodRef("java/lang/reflect/AccessibleObject", "canAccess", "(Ljava/lang/Object;)Z"),
            new MethodRef("java/lang/reflect/AccessibleObject", "setAccessible", "(Z)V"),
            new MethodRef("java/lang/reflect/AccessibleObject", "trySetAccessible", "()Z"),
            new MethodRef("java/lang/reflect/AccessibleObject", "isAccessible", "()Z"),
            new MethodRef(
                "java/lang/reflect/Method",
                "invoke",
                "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;"
            )
        )).allSatisfy(call -> assertThat(rules.forbiddenReason(call)).isEmpty());
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/reflect/Method", "getModifiers", "()J"
        ))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef(
            "java/lang/reflect/Method", "canAccess", "()Z"
        ))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/invoke/MethodHandle", "invokeExact", "()V"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/invoke/MethodHandles", "lookup", "()V"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/instrument/Instrumentation", "addTransformer", "()V"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/io/ObjectInputStream", "readObject", "()Ljava/lang/Object;"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/io/ObjectOutputStream", "writeObject", "(Ljava/lang/Object;)V"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/System", "load", "(Ljava/lang/String;)V"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/System", "loadLibrary", "(Ljava/lang/String;)V"))).isPresent();
        assertThat(rules.forbiddenReason(new MethodRef("java/lang/System", "currentTimeMillis", "()J"))).isEmpty();
    }

    @Test
    void diagnosticFormatsEmptyFields() {
        final Diagnostic diagnostic = Diagnostic.warning("JAVAN199", "message", "", "", "", "", "");

        assertThat(diagnostic.format()).contains("warning[JAVAN199]", "  -");
    }

    @Test
    void diagnosticFormatsRuntimeFallbackCodeAsError() {
        final Diagnostic diagnostic = Diagnostic.warning("JAVAN900", "message", "Class", "method", "subject", "reason", "fix");

        assertThat(diagnostic.format()).contains("error[JAVAN900]");
    }

    @Test
    void diagnosticFormatsNullCodeAsWarning() {
        final Diagnostic diagnostic = Diagnostic.error(null, "message", "Class", "method", "subject", "reason", "fix");

        assertThat(diagnostic.format()).contains("warning[null]");
    }

    @Test
    void staticVerifierAcceptsPrimitiveNewArrayTypes() {
        for (final int atype : List.of(4, 5, 6, 7, 8, 9, 10, 11)) {
            final List<Diagnostic> diagnostics = verifyNewArray(atype, true);

            assertThat(diagnostics).isEmpty();
        }
    }

    @Test
    void staticVerifierRejectsReachableUnknownNewArrayTypes() {
        final Map<Integer, String> unsupported = Map.of(99, "atype-99");

        for (final Map.Entry<Integer, String> entry : unsupported.entrySet()) {
            final List<Diagnostic> diagnostics = verifyNewArray(entry.getKey(), true);

            assertThat(diagnostics).hasSize(1);
            assertThat(diagnostics.getFirst().error()).isTrue();
            assertThat(diagnostics.getFirst().subject()).isEqualTo("newarray " + entry.getValue());
        }
    }

    @Test
    void staticVerifierWarnsForUnreachableUnknownNewArrayTypes() {
        final List<Diagnostic> diagnostics = verifyNewArray(99, false);

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().error()).isFalse();
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN130");
        assertThat(diagnostics.getFirst().subject()).isEqualTo("newarray atype-99");
    }

    @Test
    void staticVerifierRejectsMalformedNewArrayInstruction() {
        final List<Diagnostic> diagnostics = verifyNewArrayOperands(new byte[0], true);

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().error()).isTrue();
        assertThat(diagnostics.getFirst().subject()).isEqualTo("newarray atype--1");
    }

    @Test
    void staticVerifierAcceptsSupportedListAddCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 185, "invokeinterface", new MethodRef("java/util/List", "add", "(Ljava/lang/Object;)Z")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsUnsupportedListStreamCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 185, "invokeinterface", new MethodRef("java/util/List", "stream", "()Ljava/util/stream/Stream;")),
            true
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN031");
        assertThat(diagnostics.getFirst().subject()).isEqualTo("java/util/List.stream()Ljava/util/stream/Stream;");
    }

    @Test
    void staticVerifierAcceptsReachableSocketLifecycleCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 183, "invokespecial", new MethodRef("java/net/Socket", "<init>", "()V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedHttpCallEvenWhenUnreachable() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 184, "invokestatic", new MethodRef("java/net/http/HttpClient", "newHttpClient", "()Ljava/net/http/HttpClient;")),
            false
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void networkApiSupportClassifiesSocketHttpAndJdkHttpServerOwners() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/net/ServerSocket", "<init>", "()V")))
            .containsExactly("network", "socket");
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/net/http/HttpClient", "newHttpClient", "()Ljava/net/http/HttpClient;")))
            .containsExactly("network", "http");
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("com/sun/net/httpserver/HttpServer", "create", "()Lcom/sun/net/httpserver/HttpServer;")))
            .containsExactly("network", "http");
    }

    @Test
    void networkApiSupportClassifiesSocketAddressOwner() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/net/SocketAddress", "toString", "()Ljava/lang/String;")))
            .containsExactly("network", "socket");
    }

    @Test
    void networkApiSupportClassifiesInetSocketAddressOwner() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/net/InetSocketAddress", "<init>", "(Ljava/lang/String;I)V")))
            .containsExactly("network", "socket");
    }

    @Test
    void networkApiSupportClassifiesInetAddressOwner() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/net/InetAddress", "getByName", "(Ljava/lang/String;)Ljava/net/InetAddress;")))
            .containsExactly("network", "socket");
    }

    @Test
    void jdkCallSupportAcceptsInetAddressLoopbackCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/InetAddress", "getLoopbackAddress", "()Ljava/net/InetAddress;"))).isTrue();
    }

    @Test
    void jdkCallSupportClassifiesInetSocketAddressRuntimeModules() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/net/InetSocketAddress", "getPort", "()I")))
            .containsExactly("network", "socket");
    }

    @Test
    void jdkCallSupportAcceptsSocketStringPortConstructor() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "<init>", "(Ljava/lang/String;I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketInetAddressPortConstructor() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "<init>", "(Ljava/net/InetAddress;I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsInetAddressGetByNameCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/InetAddress", "getByName", "(Ljava/lang/String;)Ljava/net/InetAddress;"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsInetAddressGetAllByNameCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/InetAddress", "getAllByName", "(Ljava/lang/String;)[Ljava/net/InetAddress;"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketGetSoTimeoutCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "getSoTimeout", "()I"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketSetSoTimeoutCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "setSoTimeout", "(I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketGetReuseAddressCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "getReuseAddress", "()Z"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketSetReuseAddressCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "setReuseAddress", "(Z)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketGetReceiveBufferSizeCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "getReceiveBufferSize", "()I"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketSetReceiveBufferSizeCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "setReceiveBufferSize", "(I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketGetSendBufferSizeCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "getSendBufferSize", "()I"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketSetSendBufferSizeCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/Socket", "setSendBufferSize", "(I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsServerSocketGetSoTimeoutCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/ServerSocket", "getSoTimeout", "()I"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsServerSocketGetReceiveBufferSizeCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/ServerSocket", "getReceiveBufferSize", "()I"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsServerSocketSetReceiveBufferSizeCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/ServerSocket", "setReceiveBufferSize", "(I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsServerSocketSetSoTimeoutCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/ServerSocket", "setSoTimeout", "(I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsServerSocketPortConstructor() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/ServerSocket", "<init>", "(I)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsSocketInputStreamReadCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/io/InputStream", "read", "()I"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsClassGetResourceAsStreamCall() {
        final MethodRef method = new MethodRef("java/lang/Class", "getResourceAsStream", "(Ljava/lang/String;)Ljava/io/InputStream;");

        assertThat(JdkCallSupport.isSupported(method)).isTrue();
        assertThat(JdkCallSupport.runtimeModules(method)).containsExactly("resources");
    }

    @Test
    void jdkCallSupportAcceptsInputStreamReadAllBytesCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/io/InputStream", "readAllBytes", "()[B"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsClassLoaderGetSystemResourceAsStreamCall() {
        final MethodRef method = new MethodRef("java/lang/ClassLoader", "getSystemResourceAsStream", "(Ljava/lang/String;)Ljava/io/InputStream;");

        assertThat(JdkCallSupport.isSupported(method)).isTrue();
        assertThat(JdkCallSupport.runtimeModules(method)).containsExactly("resources");
    }

    @Test
    void jdkCallSupportAcceptsClassLoaderGetSystemClassLoaderCall() {
        final MethodRef method = new MethodRef("java/lang/ClassLoader", "getSystemClassLoader", "()Ljava/lang/ClassLoader;");

        assertThat(JdkCallSupport.isSupported(method)).isTrue();
        assertThat(JdkCallSupport.runtimeModules(method)).containsExactly("resources");
    }

    @Test
    void jdkCallSupportAcceptsClassLoaderInstanceResourceStreamCall() {
        final MethodRef method = new MethodRef("java/lang/ClassLoader", "getResourceAsStream", "(Ljava/lang/String;)Ljava/io/InputStream;");

        assertThat(JdkCallSupport.isSupported(method)).isTrue();
        assertThat(JdkCallSupport.runtimeModules(method)).containsExactly("resources");
    }

    @Test
    void jdkCallSupportAcceptsSocketOutputStreamWriteByteArrayCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/io/OutputStream", "write", "([B)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsHttpClientSendCalls() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/URI", "create", "(Ljava/lang/String;)Ljava/net/URI;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/URI", "getRawPath", "()Ljava/lang/String;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/URI", "getRawQuery", "()Ljava/lang/String;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpClient", "newHttpClient", "()Ljava/net/http/HttpClient;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest", "newBuilder", "(Ljava/net/URI;)Ljava/net/http/HttpRequest$Builder;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest$Builder", "GET", "()Ljava/net/http/HttpRequest$Builder;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest$Builder", "header", "(Ljava/lang/String;Ljava/lang/String;)Ljava/net/http/HttpRequest$Builder;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest$BodyPublishers", "ofString", "(Ljava/lang/String;)Ljava/net/http/HttpRequest$BodyPublisher;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest$Builder", "POST", "(Ljava/net/http/HttpRequest$BodyPublisher;)Ljava/net/http/HttpRequest$Builder;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest$BodyPublishers", "ofByteArray", "([B)Ljava/net/http/HttpRequest$BodyPublisher;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest$Builder", "PUT", "(Ljava/net/http/HttpRequest$BodyPublisher;)Ljava/net/http/HttpRequest$Builder;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpRequest$Builder", "build", "()Ljava/net/http/HttpRequest;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpResponse$BodyHandlers", "ofString", "()Ljava/net/http/HttpResponse$BodyHandler;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpResponse$BodyHandlers", "ofByteArray", "()Ljava/net/http/HttpResponse$BodyHandler;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpClient", "send", "(Ljava/net/http/HttpRequest;Ljava/net/http/HttpResponse$BodyHandler;)Ljava/net/http/HttpResponse;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpResponse", "statusCode", "()I"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/net/http/HttpResponse", "body", "()Ljava/lang/Object;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpServer", "create", "(Ljava/net/InetSocketAddress;I)Lcom/sun/net/httpserver/HttpServer;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpServer", "getAddress", "()Ljava/net/InetSocketAddress;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpServer", "createContext", "(Ljava/lang/String;Lcom/sun/net/httpserver/HttpHandler;)Lcom/sun/net/httpserver/HttpContext;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpServer", "start", "()V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpServer", "stop", "(I)V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpExchange", "sendResponseHeaders", "(IJ)V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpExchange", "getRequestMethod", "()Ljava/lang/String;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpExchange", "getRequestURI", "()Ljava/net/URI;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpExchange", "getRequestHeaders", "()Lcom/sun/net/httpserver/Headers;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpExchange", "getRequestBody", "()Ljava/io/InputStream;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/Headers", "getFirst", "(Ljava/lang/String;)Ljava/lang/String;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpExchange", "getResponseBody", "()Ljava/io/OutputStream;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("com/sun/net/httpserver/HttpExchange", "close", "()V"))).isTrue();
    }

    @Test
    void staticVerifierAcceptsSupportedSocketConstructorCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 183, "invokespecial", new MethodRef("java/net/Socket", "<init>", "(Ljava/lang/String;I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedSocketInetAddressConstructorCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 183, "invokespecial", new MethodRef("java/net/Socket", "<init>", "(Ljava/net/InetAddress;I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableInetAddressGetByNameCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 184, "invokestatic", new MethodRef("java/net/InetAddress", "getByName", "(Ljava/lang/String;)Ljava/net/InetAddress;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableInetAddressGetAllByNameCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 184, "invokestatic", new MethodRef("java/net/InetAddress", "getAllByName", "(Ljava/lang/String;)[Ljava/net/InetAddress;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketGetSoTimeoutCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "getSoTimeout", "()I")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketSetSoTimeoutCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "setSoTimeout", "(I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketGetReuseAddressCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "getReuseAddress", "()Z")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketSetReuseAddressCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "setReuseAddress", "(Z)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketGetReceiveBufferSizeCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "getReceiveBufferSize", "()I")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketSetReceiveBufferSizeCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "setReceiveBufferSize", "(I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketGetSendBufferSizeCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "getSendBufferSize", "()I")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableSocketSetSendBufferSizeCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/Socket", "setSendBufferSize", "(I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableServerSocketGetSoTimeoutCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/ServerSocket", "getSoTimeout", "()I")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableServerSocketGetReceiveBufferSizeCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/ServerSocket", "getReceiveBufferSize", "()I")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableServerSocketSetReceiveBufferSizeCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/ServerSocket", "setReceiveBufferSize", "(I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableServerSocketSetSoTimeoutCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/ServerSocket", "setSoTimeout", "(I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedServerSocketConstructorCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 183, "invokespecial", new MethodRef("java/net/ServerSocket", "<init>", "(I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedSocketInputStreamReadCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/io/InputStream", "read", "()I")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedSocketOutputStreamWriteCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/io/OutputStream", "write", "([B)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedInetAddressLoopbackCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 184, "invokestatic", new MethodRef("java/net/InetAddress", "getLoopbackAddress", "()Ljava/net/InetAddress;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedHttpClientSendCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 182, "invokevirtual", new MethodRef("java/net/http/HttpClient", "send", "(Ljava/net/http/HttpRequest;Ljava/net/http/HttpResponse$BodyHandler;)Ljava/net/http/HttpResponse;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedHttpServerCreateCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 184, "invokestatic", new MethodRef("com/sun/net/httpserver/HttpServer", "create", "(Ljava/net/InetSocketAddress;I)Lcom/sun/net/httpserver/HttpServer;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedHttpRequestPostCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 185, "invokeinterface", new MethodRef("java/net/http/HttpRequest$Builder", "POST", "(Ljava/net/http/HttpRequest$BodyPublisher;)Ljava/net/http/HttpRequest$Builder;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedHttpRequestPutCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 185, "invokeinterface", new MethodRef("java/net/http/HttpRequest$Builder", "PUT", "(Ljava/net/http/HttpRequest$BodyPublisher;)Ljava/net/http/HttpRequest$Builder;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void networkApiSupportClassifiesDatagramSocketOwner() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/net/DatagramSocket", "<init>", "()V")))
            .containsExactly("network", "socket");
    }

    @Test
    void networkApiSupportClassifiesDatagramPacketOwner() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/net/DatagramPacket", "<init>", "([BI)V")))
            .containsExactly("network", "socket");
    }

    @Test
    void networkApiSupportClassifiesTlsOwner() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("javax/net/ssl/SSLSocketFactory", "getDefault", "()Ljavax/net/SocketFactory;")))
            .containsExactly("network", "tls");
    }

    @Test
    void networkApiSupportClassifiesCertificateOwner() {
        assertThat(NetworkApiSupport.runtimeModules(new MethodRef("java/security/cert/CertificateFactory", "getInstance", "(Ljava/lang/String;)Ljava/security/cert/CertificateFactory;")))
            .containsExactly("network", "certificates");
    }

    @Test
    void networkApiSupportIgnoresNonNetworkOwner() {
        final MethodRef methodRef = new MethodRef("java/lang/String", "length", "()I");

        assertThat(NetworkApiSupport.runtimeModules(methodRef)).isEmpty();
        assertThat(NetworkApiSupport.isNetworkCall(methodRef)).isFalse();
    }

    @Test
    void staticVerifierAcceptsSupportedPathResolveCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 185, "invokeinterface", new MethodRef("java/nio/file/Path", "resolve", "(Ljava/lang/String;)Ljava/nio/file/Path;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsSupportedPathsGetCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 184, "invokestatic", new MethodRef("java/nio/file/Paths", "get", "(Ljava/lang/String;[Ljava/lang/String;)Ljava/nio/file/Path;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void jdkCallSupportAcceptsArrayListIndexedAdd() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/ArrayList", "add", "(ILjava/lang/Object;)V"))).isTrue();
    }

    @Test
    void jdkCallSupportClassifiesListRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/util/List", "of", "()Ljava/util/List;")))
            .containsExactly("collections");
    }

    @Test
    void jdkCallSupportClassifiesMapRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/util/HashMap", "put", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")))
            .containsExactly("maps");
    }

    @Test
    void jdkCallSupportClassifiesOptionalRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/util/Optional", "of", "(Ljava/lang/Object;)Ljava/util/Optional;")))
            .containsExactly("optional");
    }

    @Test
    void jdkCallSupportClassifiesFilesystemRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/nio/file/Files", "readString", "(Ljava/nio/file/Path;)Ljava/lang/String;")))
            .containsExactly("filesystem");
    }

    @Test
    void jdkCallSupportClassifiesFileTimeRuntimeModules() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/nio/file/attribute/FileTime", "toMillis", "()J")))
            .containsExactly("filesystem", "time");
    }

    @Test
    void jdkCallSupportClassifiesDurationRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/time/Duration", "ofMillis", "(J)Ljava/time/Duration;")))
            .containsExactly("time");
    }

    @Test
    void jdkCallSupportClassifiesThreadRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesThreadConstructorRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesNamedThreadConstructorRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/String;)V")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesRunnableNamedThreadConstructorRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;Ljava/lang/String;)V")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesThreadGetIdRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "getId", "()J")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesThreadThreadIdRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "threadId", "()J")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesThreadSleepRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "sleep", "(J)V")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesThreadSleepDurationRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "sleep", "(Ljava/time/Duration;)V")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesThreadJoinDurationRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "join", "(Ljava/time/Duration;)Z")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesThreadIsAliveRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Thread", "isAlive", "()Z")))
            .containsExactly("threads");
    }

    @Test
    void jdkCallSupportClassifiesEnvironmentRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/System", "getProperty", "(Ljava/lang/String;)Ljava/lang/String;")))
            .containsExactly("environment");
    }

    @Test
    void jdkCallSupportClassifiesArraycopyRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/System", "arraycopy", "(Ljava/lang/Object;ILjava/lang/Object;II)V")))
            .containsExactly("arrays");
    }

    @Test
    void jdkCallSupportClassifiesMathRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Math", "abs", "(I)I")))
            .containsExactly("math");
    }

    @Test
    void jdkCallSupportClassifiesIoRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")))
            .containsExactly("io");
    }

    @Test
    void jdkCallSupportClassifiesExceptionRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")))
            .containsExactly("exceptions");
    }

    @Test
    void jdkCallSupportClassifiesManagedHeapRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/Integer", "valueOf", "(I)Ljava/lang/Integer;")))
            .containsExactly("managed-heap");
    }

    @Test
    void jdkCallSupportClassifiesProcessRuntimeModule() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/lang/System", "exit", "(I)V")))
            .containsExactly("process");
    }

    @Test
    void jdkCallSupportIgnoresUnsupportedRuntimeModuleCandidate() {
        assertThat(JdkCallSupport.runtimeModules(new MethodRef("java/util/Collection", "stream", "()Ljava/util/stream/Stream;")))
            .isEmpty();
    }

    @Test
    void nativeSubstitutionsClassifyProcessRuntimeModule() {
        assertThat(javan.compat.JavanNativeSubstitutions.runtimeModules(new MethodRef(
            "javan/util/ProcessRunner",
            "run",
            "(Ljava/nio/file/Path;Ljava/util/List;)Ljavan/util/ProcessRunner$Result;"
        )))
            .containsExactly("process");
    }

    @Test
    void nativeSubstitutionsClassifyDirectoryPreparationAsFilesystem() {
        assertThat(javan.compat.JavanNativeSubstitutions.runtimeModules(new MethodRef(
            "javan/util/Files2",
            "createDirectoriesIfPossible",
            "(Ljava/nio/file/Path;)Z"
        )))
            .containsExactly("filesystem");
    }

    @Test
    void jdkCallSupportRejectsUnknownCollectionCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/Collection", "stream", "()Ljava/util/stream/Stream;"))).isFalse();
    }

    @Test
    void jdkCallSupportAcceptsCollectionContains() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/Collection", "contains", "(Ljava/lang/Object;)Z"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsCollectionIsEmpty() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/Collection", "isEmpty", "()Z"))).isTrue();
    }

    @Test
    void jdkCallSupportRejectsUnknownIteratorCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/Iterator", "forEachRemaining", "(Ljava/util/function/BiConsumer;)V"))).isFalse();
    }

    @Test
    void jdkCallSupportAcceptsMapIsEmpty() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/Map", "isEmpty", "()Z"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsMapClear() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/Map", "clear", "()V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsHashMapClear() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/util/HashMap", "clear", "()V"))).isTrue();
    }

    @Test
    void jdkCallSupportRejectsUnknownDirectoryStreamCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/nio/file/DirectoryStream", "spliterator", "()Ljava/util/Spliterator;"))).isFalse();
    }

    @Test
    void jdkCallSupportAcceptsFileTimeToMillis() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/nio/file/attribute/FileTime", "toMillis", "()J"))).isTrue();
    }

    @Test
    void jdkCallSupportRejectsUnknownFileTimeCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/nio/file/attribute/FileTime", "toInstant", "()Ljava/time/Instant;"))).isFalse();
    }

    @Test
    void jdkCallSupportAcceptsDurationOfMillis() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/time/Duration", "ofMillis", "(J)Ljava/time/Duration;"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsDurationOfSeconds() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/time/Duration", "ofSeconds", "(J)Ljava/time/Duration;"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsDurationToMillis() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/time/Duration", "toMillis", "()J"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsCurrentThreadInterruptStateCalls() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "<init>", "()V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/String;)V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;Ljava/lang/String;)V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "getId", "()J"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "threadId", "()J"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "sleep", "(J)V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "sleep", "(Ljava/time/Duration;)V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "join", "(Ljava/time/Duration;)Z"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "interrupted", "()Z"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "interrupt", "()V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "isInterrupted", "()Z"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "isAlive", "()Z"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "start", "()V"))).isTrue();
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "join", "()V"))).isTrue();
    }

    @Test
    void jdkCallSupportRejectsThreadIsAliveWrongDescriptor() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Thread", "isAlive", "(I)Z"))).isFalse();
    }

    @Test
    void jdkCallSupportRejectsUnknownDurationCall() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/time/Duration", "ofNanos", "(J)Ljava/time/Duration;"))).isFalse();
    }

    @Test
    void jdkCallSupportAcceptsThrowableStringConstructor() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V"))).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsMatchExceptionCauseConstructor() {
        assertThat(JdkCallSupport.isSupported(
            new MethodRef("java/lang/MatchException", "<init>", "(Ljava/lang/String;Ljava/lang/Throwable;)V")
        )).isTrue();
    }

    @Test
    void jdkCallSupportAcceptsEnumSyntheticConstructor() {
        assertThat(JdkCallSupport.isSupported(new MethodRef("java/lang/Enum", "<init>", "(Ljava/lang/String;I)V"))).isTrue();
    }

    @Test
    void staticVerifierAcceptsEnumSyntheticConstructorCall() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 183, "invokespecial", new MethodRef("java/lang/Enum", "<init>", "(Ljava/lang/String;I)V")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierStillWarnsForEnumValueOf() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            instruction(0, 184, "invokestatic", new MethodRef("java/lang/Enum", "valueOf", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;")),
            false
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN131");
    }

    @Test
    void staticVerifierAcceptsReachableExactCatchNullEnumLookupMethod() {
        final MethodInfo method = exactCatchNullEnumLookupMethod();
        final ClassFile enumLookupSupport = classWithMethods("com/acme/EnumLookupSupport", "java/lang/Object", 0, List.of(), method);

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(enumLookupSupport.name(), enumLookupSupport),
            List.of(new EntryPoint("com/acme/EnumLookupSupport", "enumOf", "(Ljava/lang/Object;Ljava/lang/Class;)Ljava/lang/Enum;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableExactCatchNullFallibleApplyMethod() {
        final MethodInfo method = exactCatchNullFallibleApplyMethod();
        final ClassFile functionOrNull = classWithMethods(
            "com/acme/FallibleFunction",
            "java/lang/Object",
            0x0200,
            List.of(),
            method
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(functionOrNull.name(), functionOrNull),
            List.of(new EntryPoint("com/acme/FallibleFunction", "apply", "(Ljava/lang/Object;)Ljava/lang/Object;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableTypedExactCatchNullFallibleApplyMethod() {
        final MethodInfo method = exactCatchNullFallibleApplyMethod(
            "com/acme/ThrowingMapper",
            "(Ljava/lang/String;)Ljava/lang/String;"
        );
        final ClassFile functionOrNull = classWithMethods(
            "com/acme/ThrowingMapper",
            "java/lang/Object",
            0x0200,
            List.of(),
            method
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(functionOrNull.name(), functionOrNull),
            List.of(new EntryPoint("com/acme/ThrowingMapper", "apply", "(Ljava/lang/String;)Ljava/lang/String;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void exactMethodSupportDetectsTemporalOfLoopFallbackShape() {
        final MethodInfo method = exactTemporalOfLoopFallbackMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactTemporalOfLoopFallbackMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsTemporalStringBridgeShape() {
        final MethodInfo method = exactTemporalStringBridgeMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactTemporalStringBridgeMethod(register, method)).isTrue();
        assertThat(ExactMethodSupport.exactTemporalStringBridgeTargetInternalName(register, method))
            .contains("java/sql/Timestamp");
    }

    @Test
    void exactMethodSupportDetectsCalendarOfEpochMillisShape() {
        final MethodInfo method = exactCalendarOfEpochMillisMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactCalendarOfEpochMillisMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsCalendarOfDateShape() {
        final MethodInfo method = exactCalendarOfDateMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactCalendarOfDateMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsCalendarOfLocalTimeShape() {
        final MethodInfo method = exactCalendarOfLocalTimeMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactCalendarOfLocalTimeMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsThrowableStringOfShape() {
        final MethodInfo method = exactThrowableStringOfMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactThrowableStringOfMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsUnsupportedTemporalConversionLambdaShape() {
        final MethodInfo method = exactUnsupportedTemporalConversionLambdaMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactUnsupportedTemporalConversionLambdaMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsUnsupportedTemporalSqlDateValueOfLambdaShape() {
        final MethodInfo method = exactUnsupportedTemporalSqlDateValueOfLambdaMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactUnsupportedTemporalConversionLambdaMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsUnsupportedTemporalSqlTimestampFromLongLambdaShape() {
        final MethodInfo method = exactUnsupportedTemporalSqlTimestampFromLongLambdaMethod();
        final ClassFile register = classWithMethods(
            "com/acme/TemporalSupport",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactUnsupportedTemporalConversionLambdaMethod(register, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsZonedDateTimeEpochMillisBoxingLambdaShape() {
        final MethodInfo method = exactTemporalEpochMillisBoxingLambdaMethod(
            "lambda$static$200",
            "java/time/ZonedDateTime",
            "toInstant"
        );
        final ClassFile owner = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactUnsupportedTemporalConversionLambdaMethod(owner, method)).isTrue();
    }

    @Test
    void exactMethodSupportDetectsOffsetDateTimeEpochMillisBoxingLambdaShape() {
        final MethodInfo method = exactTemporalEpochMillisBoxingLambdaMethod(
            "lambda$static$201",
            "java/time/OffsetDateTime",
            "toInstant"
        );
        final ClassFile owner = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            method
        );

        assertThat(ExactMethodSupport.isExactUnsupportedTemporalConversionLambdaMethod(owner, method)).isTrue();
    }

    @Test
    void staticVerifierSkipsUnreachableGeneratedEnumValueOfBody() {
        final MethodInfo method = generatedEnumValueOfMethod(0x0008, instruction(0, 18, "ldc"));
        final ClassFile enumClass = classWithMethods("com/acme/Color", "java/lang/Enum", 0x4000, List.of(), method);

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(enumClass.name(), enumClass), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierSkipsUnreachableGeneratedEnumValueOfBodyWithResolvedClassLiteral() {
        final MethodInfo method = generatedEnumValueOfMethod(0x0008, classInstruction(0, 18, "ldc", "com/acme/Color"));
        final ClassFile enumClass = classWithMethods("com/acme/Color", "java/lang/Enum", 0x4000, List.of(), method);

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(enumClass.name(), enumClass), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierWarnsForReachableGeneratedEnumValueOfBody() {
        final MethodInfo method = generatedEnumValueOfMethod(0x0008, instruction(0, 18, "ldc"));
        final ClassFile enumClass = classWithMethods("com/acme/Color", "java/lang/Enum", 0x4000, List.of(), method);

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(enumClass.name(), enumClass),
            List.of(new EntryPoint("com/acme/Color", "valueOf", "(Ljava/lang/String;)Lcom/acme/Color;"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN031");
    }

    @Test
    void staticVerifierWarnsForNonStaticEnumValueOfShape() {
        final MethodInfo method = generatedEnumValueOfMethod(0, instruction(0, 18, "ldc"));
        final ClassFile enumClass = classWithMethods("com/acme/Color", "java/lang/Enum", 0x4000, List.of(), method);

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(enumClass.name(), enumClass), List.of());

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN131");
    }

    @Test
    void reachabilityRejectsDirectEnumValueOfEntry() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Color", classWithMethods(
                    "com/acme/Color",
                    "java/lang/Enum",
                    0x4000,
                    List.of(),
                    methodInfo("valueOf", "(Ljava/lang/String;)Lcom/acme/Color;")
                )
            ),
            List.of(new EntryPoint("com/acme/Color", "valueOf", "(Ljava/lang/String;)Lcom/acme/Color;"))
        );

        assertThat(graph.diagnostics()).hasSize(1);
        assertThat(graph.diagnostics().getFirst().code()).isEqualTo("JAVAN015");
    }

    @Test
    void reachabilityRejectsReachableEnumValueOf() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 184, "invokestatic", new MethodRef("com/acme/Color", "valueOf", "(Ljava/lang/String;)Lcom/acme/Color;")))
                ),
                "com/acme/Color", classWithMethods("com/acme/Color", "java/lang/Enum", 0x4000, List.of())
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).hasSize(1);
        assertThat(graph.diagnostics().getFirst().code()).isEqualTo("JAVAN015");
        assertThat(graph.diagnostics().getFirst().subject()).isEqualTo("com/acme/Color.valueOf(Ljava/lang/String;)Lcom/acme/Color;");
    }

    @Test
    void jdkCallSupportRejectsNoopConstructorWithArguments() {
        assertThat(JdkCallSupport.isNoopPlatformConstructor(new MethodRef("java/lang/Object", "<init>", "(Ljava/lang/String;)V"))).isFalse();
    }

    @Test
    void staticVerifierAcceptsAssignableSuperclassInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(
            Map.of("com/acme/Child", typeClass("com/acme/Child", "com/acme/MissingBase", 0, List.of())),
            "com/acme/MissingBase",
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsDirectInterfaceInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(
            Map.of("com/acme/Child", typeClass("com/acme/Child", "java/lang/Object", 0, List.of("com/acme/MissingInterface"))),
            "com/acme/MissingInterface",
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsInheritedInterfaceInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(
            Map.of(
                "com/acme/Child", typeClass("com/acme/Child", "java/lang/Object", 0, List.of("com/acme/KnownInterface")),
                "com/acme/KnownInterface", typeClass("com/acme/KnownInterface", "java/lang/Object", 0x0200, List.of("com/acme/MissingInterface"))
            ),
            "com/acme/MissingInterface",
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsObjectInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(Map.of(), "java/lang/Object", true);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsBooleanWrapperInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(Map.of(), "java/lang/Boolean", true);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsCollectionInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(Map.of(), "java/util/Collection", true);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMapInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(Map.of(), "java/util/Map", true);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMapEntryInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(Map.of(), "java/util/Map$Entry", true);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsInstanceofTargetWhenSuperclassChainEnds() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(
            Map.of("com/acme/Child", typeClass("com/acme/Child", "", 0, List.of())),
            "com/acme/MissingBase",
            true
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN045");
    }

    @Test
    void staticVerifierRejectsInstanceofTargetWhenSuperclassCycleCannotProveAssignable() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(
            Map.of(
                "com/acme/A", typeClass("com/acme/A", "com/acme/B", 0, List.of()),
                "com/acme/B", typeClass("com/acme/B", "com/acme/A", 0, List.of())
            ),
            "com/acme/MissingBase",
            true
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN045");
    }

    @Test
    void staticVerifierRejectsInstanceofTargetWhenInterfaceMetadataIsMissing() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(
            Map.of("com/acme/Child", typeClass("com/acme/Child", "java/lang/Object", 0, List.of("com/acme/KnownInterface"))),
            "com/acme/MissingInterface",
            true
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN045");
    }

    @Test
    void staticVerifierRejectsInstanceofTargetWhenInterfaceWasAlreadyVisited() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(
            Map.of(
                "com/acme/Child", typeClass("com/acme/Child", "java/lang/Object", 0, List.of("com/acme/A", "com/acme/B")),
                "com/acme/A", typeClass("com/acme/A", "java/lang/Object", 0x0200, List.of("com/acme/B")),
                "com/acme/B", typeClass("com/acme/B", "java/lang/Object", 0x0200, List.of())
            ),
            "com/acme/MissingInterface",
            true
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN045");
    }

    @Test
    void staticVerifierRejectsUnsupportedReachableInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(Map.of(), "java/util/List", true);

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN045");
    }

    @Test
    void staticVerifierWarnsForUnsupportedUnreachableInstanceofTarget() {
        final List<Diagnostic> diagnostics = verifyInstanceOf(Map.of(), "java/util/List", false);

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN145");
    }

    @Test
    void staticVerifierRejectsReachableLocaleCheckcast() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            classInstruction(0, 192, "checkcast", "java/util/Locale"),
            true
        );

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN045");
    }

    @Test
    void staticVerifierWarnsForUnreachableLocaleCheckcast() {
        final List<Diagnostic> diagnostics = verifyInstruction(
            classInstruction(0, 192, "checkcast", "java/util/Locale"),
            false
        );

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN145");
    }

    @Test
    void staticVerifierIgnoresInstanceofWithoutClassMetadata() {
        final List<Diagnostic> diagnostics = verifyInstruction(instruction(0, 193, "instanceof"), true);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void reachabilityRejectsEmptyEntryPoints() {
        assertThatThrownBy(() -> new ReachabilityAnalyzer().analyze(Map.of(), List.of()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Reachability requires at least one entry point");
    }

    @Test
    void reachabilityPreservesRootAndEdgeOrderOnRepeatedAnalysis() {
        final EntryPoint first = new EntryPoint("com/acme/Main", "z", "()V");
        final EntryPoint second = new EntryPoint("com/acme/Main", "a", "()V");
        final EntryPoint shared = new EntryPoint("com/acme/Main", "shared", "()V");
        final MethodRef sharedCall = new MethodRef("com/acme/Main", "shared", "()V");
        final Map<String, ClassFile> classes = Map.of("com/acme/Main", classWithMethods(
            "com/acme/Main", "java/lang/Object", 0, List.of(),
            methodInfo("z", "()V", instruction(0, 184, "invokestatic", sharedCall), instruction(3, 177, "return")),
            methodInfo("a", "()V", instruction(0, 184, "invokestatic", sharedCall), instruction(3, 177, "return")),
            new MethodInfo(0x0008, "shared", "()V",
                Optional.of(new CodeAttribute(0, 0, new byte[]{(byte) 177}, 0,
                    List.of(instruction(0, 177, "return")))))
        ));
        final ReachabilityAnalyzer analyzer = new ReachabilityAnalyzer();
        final CallGraph graph = analyzer.analyze(classes, List.of(first, second));
        assertThat(graph.entryPoint()).isEqualTo(first);
        assertThat(graph.reachableMethods()).containsExactly(first, second, shared);
        assertThat(graph.callEdges()).containsExactly(new CallEdge(first, shared), new CallEdge(second, shared));
        assertThat(graph.diagnostics()).isEmpty();

        final CallGraph repeated = analyzer.analyze(classes, List.of(second, first));
        assertThat(repeated.entryPoint()).isEqualTo(second);
        assertThat(repeated.reachableMethods()).containsExactly(second, first, shared);
        assertThat(repeated.callEdges()).containsExactly(new CallEdge(second, shared), new CallEdge(first, shared));
        assertThat(repeated.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityReportsMissingEntryMethod() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods("com/acme/Main", "java/lang/Object", 0, List.of())),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).hasSize(1);
        assertThat(graph.diagnostics().getFirst().code()).isEqualTo("JAVAN011");
    }

    @Test
    void reachabilityReportsMissingEntryClass() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).hasSize(1);
        assertThat(graph.diagnostics().getFirst().code()).isEqualTo("JAVAN011");
        assertThat(graph.diagnostics().getFirst().subject()).isEqualTo("com/acme/Main.main([Ljava/lang/String;)V");
    }

    @Test
    void reachabilityReportsMissingApplicationCallTarget() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 184, "invokestatic", new MethodRef("com/acme/Missing", "call", "()V")))
            )),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).hasSize(1);
        assertThat(graph.diagnostics().getFirst().subject()).isEqualTo("com/acme/Missing.call()V");
    }

    @Test
    void reachabilityReportsInterfaceCallWithoutImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 185, "invokeinterface", new MethodRef("com/acme/Handler", "handle", "()V")))
            )),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).hasSize(1);
        assertThat(graph.diagnostics().getFirst().code()).isEqualTo("JAVAN012");
    }

    @Test
    void reachabilityAcceptsOptionalOrElseGetDirectSupplierLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "supply",
                    "()Ljava/lang/Object;",
                    instruction(0, 184, "invokestatic", new MethodRef("java/util/Optional", "empty", "()Ljava/util/Optional;")),
                    invokeDynamicInstruction(1, new DynamicRef(
                        "get",
                        "()Ljava/util/function/Supplier;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "()Ljava/lang/Object;",
                            "invokestatic com/acme/Main.lambda$supply$0:()Ljava/lang/Object;",
                            "()Ljava/lang/Object;"
                        ),
                        List.of(
                            BootstrapArgument.methodType("()Ljava/lang/Object;"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$supply$0", "()Ljava/lang/Object;")
                            ),
                            BootstrapArgument.methodType("()Ljava/lang/Object;")
                        )
                    )),
                    instruction(2, 182, "invokevirtual", new MethodRef(
                        "java/util/Optional",
                        "orElseGet",
                        "(Ljava/util/function/Supplier;)Ljava/lang/Object;"
                    )),
                    instruction(3, 176, "areturn")
                ),
                methodInfo(
                    "lambda$supply$0",
                    "()Ljava/lang/Object;",
                    instruction(0, 1, "aconst_null"),
                    instruction(1, 176, "areturn")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "supply", "()Ljava/lang/Object;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityDoesNotMaterializeOptionalOrElseThrowInlineSupplier() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "supply",
                    "(Ljava/lang/String;)V",
                    instruction(0, 184, "invokestatic", new MethodRef(
                        "java/util/Optional",
                        "empty",
                        "()Ljava/util/Optional;"
                    )),
                    instruction(1, 42, "aload_0"),
                    invokeDynamicInstruction(2, new DynamicRef(
                        "get",
                        "(Ljava/lang/String;)Ljava/util/function/Supplier;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "()Ljava/lang/Object;",
                            "invokestatic com/acme/Main.lambda$supply$0:(Ljava/lang/String;)Ljava/lang/IllegalArgumentException;",
                            "()Ljava/lang/IllegalArgumentException;"
                        ),
                        List.of(
                            BootstrapArgument.methodType("()Ljava/lang/Object;"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef(
                                    "com/acme/Main",
                                    "lambda$supply$0",
                                    "(Ljava/lang/String;)Ljava/lang/IllegalArgumentException;"
                                )
                            ),
                            BootstrapArgument.methodType(
                                "()Ljava/lang/IllegalArgumentException;"
                            )
                        )
                    )),
                    instruction(3, 182, "invokevirtual", new MethodRef(
                        "java/util/Optional",
                        "orElseThrow",
                        "(Ljava/util/function/Supplier;)Ljava/lang/Object;"
                    )),
                    instruction(4, 87, "pop"),
                    instruction(5, 1, "aconst_null"),
                    instruction(6, 185, "invokeinterface", new MethodRef(
                        "java/util/function/Supplier",
                        "get",
                        "()Ljava/lang/Object;"
                    )),
                    instruction(7, 87, "pop"),
                    instruction(8, 177, "return")
                ),
                methodInfo(
                    "lambda$supply$0",
                    "(Ljava/lang/String;)Ljava/lang/IllegalArgumentException;",
                    instruction(0, 1, "aconst_null"),
                    instruction(1, 176, "areturn")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "supply", "(Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics())
            .extracting(Diagnostic::code)
            .containsExactly("JAVAN012");
    }

    @Test
    void reachabilityAcceptsOptionalIfPresentMaterializedConsumerLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "consume",
                    "(Ljava/util/Optional;)V",
                    instruction(0, 42, "aload_0"),
                    invokeDynamicInstruction(1, new DynamicRef(
                        "accept",
                        "()Ljava/util/function/Consumer;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "(Ljava/lang/Object;)V",
                            "invokestatic com/acme/Main.lambda$consume$0:(Ljava/lang/Object;)V",
                            "(Ljava/lang/Object;)V"
                        ),
                        List.of(
                            BootstrapArgument.methodType("(Ljava/lang/Object;)V"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$consume$0", "(Ljava/lang/Object;)V")
                            ),
                            BootstrapArgument.methodType("(Ljava/lang/Object;)V")
                        )
                    )),
                    instruction(2, 182, "invokevirtual", new MethodRef(
                        "java/util/Optional",
                        "ifPresent",
                        "(Ljava/util/function/Consumer;)V"
                    )),
                    instruction(3, 177, "return")
                ),
                methodInfo(
                    "lambda$consume$0",
                    "(Ljava/lang/Object;)V",
                    instruction(0, 177, "return")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "consume", "(Ljava/util/Optional;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsObjectsRequireNonNullElseGetDirectSupplierLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "supply",
                    "(Ljava/lang/Object;)Ljava/lang/Object;",
                    instruction(0, 42, "aload_0"),
                    invokeDynamicInstruction(1, new DynamicRef(
                        "get",
                        "()Ljava/util/function/Supplier;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "()Ljava/lang/Object;",
                            "invokestatic com/acme/Main.lambda$supplyElse$0:()Ljava/lang/Object;",
                            "()Ljava/lang/Object;"
                        ),
                        List.of(
                            BootstrapArgument.methodType("()Ljava/lang/Object;"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$supplyElse$0", "()Ljava/lang/Object;")
                            ),
                            BootstrapArgument.methodType("()Ljava/lang/Object;")
                        )
                    )),
                    instruction(2, 184, "invokestatic", new MethodRef(
                        "java/util/Objects",
                        "requireNonNullElseGet",
                        "(Ljava/lang/Object;Ljava/util/function/Supplier;)Ljava/lang/Object;"
                    )),
                    instruction(3, 176, "areturn")
                ),
                methodInfo(
                    "lambda$supplyElse$0",
                    "()Ljava/lang/Object;",
                    instruction(0, 1, "aconst_null"),
                    instruction(1, 176, "areturn")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "supply", "(Ljava/lang/Object;)Ljava/lang/Object;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsFunctionApplyDirectConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "apply",
                        "(Ljava/lang/Object;)Ljava/lang/Object;",
                        classInstruction(0, 187, "new", "com/acme/Loader"),
                        instruction(3, 42, "aload_0"),
                        instruction(4, 185, "invokeinterface", new MethodRef(
                            "java/util/function/Function",
                            "apply",
                            "(Ljava/lang/Object;)Ljava/lang/Object;"
                        )),
                        instruction(9, 176, "areturn")
                    )
                ),
                "com/acme/Loader", classWithMethods(
                    "com/acme/Loader",
                    "java/lang/Object",
                    0,
                    List.of("java/util/function/Function"),
                    methodInfo(
                        "apply",
                        "(Ljava/lang/Object;)Ljava/lang/Object;",
                        instruction(0, 42, "aload_0"),
                        instruction(1, 176, "areturn")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "apply", "(Ljava/lang/Object;)Ljava/lang/Object;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsFunctionApplyDirectLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "apply",
                    "(Ljava/lang/Object;)Ljava/lang/Object;",
                    invokeDynamicInstruction(0, new DynamicRef(
                        "apply",
                        "()Ljava/util/function/Function;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "(Ljava/lang/Object;)Ljava/lang/Object;",
                            "invokestatic com/acme/Main.lambda$apply$0:(Ljava/lang/Object;)Ljava/lang/Object;",
                            "(Ljava/lang/Object;)Ljava/lang/Object;"
                        ),
                        List.of(
                            BootstrapArgument.methodType("(Ljava/lang/Object;)Ljava/lang/Object;"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$apply$0", "(Ljava/lang/Object;)Ljava/lang/Object;")
                            ),
                            BootstrapArgument.methodType("(Ljava/lang/Object;)Ljava/lang/Object;")
                        )
                    )),
                    instruction(1, 42, "aload_0"),
                    instruction(2, 185, "invokeinterface", new MethodRef(
                        "java/util/function/Function",
                        "apply",
                        "(Ljava/lang/Object;)Ljava/lang/Object;"
                    )),
                    instruction(7, 176, "areturn")
                ),
                methodInfo(
                    "lambda$apply$0",
                    "(Ljava/lang/Object;)Ljava/lang/Object;",
                    instruction(0, 42, "aload_0"),
                    instruction(1, 176, "areturn")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "apply", "(Ljava/lang/Object;)Ljava/lang/Object;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityRejectsFunctionUseReachedThroughUnsupportedCallerFlow() {
        final MethodRef consume = new MethodRef(
            "com/acme/Helper",
            "consume",
            "(Ljava/util/function/Function;)V"
        );
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    new MethodInfo(
                        0x0008,
                        "main",
                        "()V",
                        Optional.of(new CodeAttribute(
                            2,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                zeroCaptureFunctionLambda(0, "com/acme/Main", "lambda$main$0"),
                                instruction(1, 75, "astore_0"),
                                instruction(2, 42, "aload_0"),
                                instruction(3, 184, "invokestatic", consume),
                                instruction(6, 1, "aconst_null"),
                                instruction(7, 184, "invokestatic", new MethodRef(
                                    "com/acme/Main",
                                    "unsupported",
                                    "(Ljava/util/function/Function;)V"
                                )),
                                instruction(10, 177, "return")
                            )
                        ))
                    ),
                    new MethodInfo(
                        0x0008,
                        "unsupported",
                        "(Ljava/util/function/Function;)V",
                        Optional.of(new CodeAttribute(
                            1,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 196, "wide"),
                                instruction(1, 42, "aload_0"),
                                instruction(2, 184, "invokestatic", consume),
                                instruction(5, 177, "return")
                            )
                        ))
                    ),
                    new MethodInfo(
                        0x0008,
                        "lambda$main$0",
                        "(Ljava/lang/Object;)Ljava/lang/Object;",
                        Optional.of(new CodeAttribute(
                            1,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 42, "aload_0"),
                                instruction(1, 176, "areturn")
                            )
                        ))
                    )
                ),
                "com/acme/Helper", classWithMethods(
                    "com/acme/Helper",
                    "java/lang/Object",
                    0,
                    List.of(),
                    new MethodInfo(
                        0x0008,
                        "consume",
                        "(Ljava/util/function/Function;)V",
                        Optional.of(new CodeAttribute(
                            2,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 42, "aload_0"),
                                instruction(1, 1, "aconst_null"),
                                instruction(2, 185, "invokeinterface", new MethodRef(
                                    "java/util/function/Function",
                                    "apply",
                                    "(Ljava/lang/Object;)Ljava/lang/Object;"
                                )),
                                instruction(7, 87, "pop"),
                                instruction(8, 177, "return")
                            )
                        ))
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "()V"))
        );

        assertThat(graph.diagnostics())
            .extracting(Diagnostic::code)
            .containsExactly("JAVAN012");
    }

    @Test
    void reachabilityRejectsInheritedFunctionUseReachedThroughUnsupportedCallerFlow() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    new MethodInfo(
                        0x0008,
                        "main",
                        "()V",
                        Optional.of(new CodeAttribute(
                            2,
                            0,
                            new byte[0],
                            0,
                            List.of(
                                classInstruction(0, 187, "new", "com/acme/Base"),
                                zeroCaptureFunctionLambda(3, "com/acme/Main", "lambda$main$0"),
                                instruction(4, 182, "invokevirtual", new MethodRef(
                                    "com/acme/Base",
                                    "consume",
                                    "(Ljava/util/function/Function;)V"
                                )),
                                classInstruction(7, 187, "new", "com/acme/Sub"),
                                instruction(10, 1, "aconst_null"),
                                instruction(11, 184, "invokestatic", new MethodRef(
                                    "com/acme/Main",
                                    "unsupported",
                                    "(Lcom/acme/Sub;Ljava/util/function/Function;)V"
                                )),
                                instruction(14, 177, "return")
                            )
                        ))
                    ),
                    new MethodInfo(
                        0x0008,
                        "unsupported",
                        "(Lcom/acme/Sub;Ljava/util/function/Function;)V",
                        Optional.of(new CodeAttribute(
                            2,
                            2,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 196, "wide"),
                                instruction(1, 42, "aload_0"),
                                instruction(2, 43, "aload_1"),
                                instruction(3, 182, "invokevirtual", new MethodRef(
                                    "com/acme/Sub",
                                    "consume",
                                    "(Ljava/util/function/Function;)V"
                                )),
                                instruction(6, 177, "return")
                            )
                        ))
                    ),
                    new MethodInfo(
                        0x0008,
                        "lambda$main$0",
                        "(Ljava/lang/Object;)Ljava/lang/Object;",
                        Optional.of(new CodeAttribute(
                            1,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 42, "aload_0"),
                                instruction(1, 176, "areturn")
                            )
                        ))
                    )
                ),
                "com/acme/Base", classWithMethods(
                    "com/acme/Base",
                    "java/lang/Object",
                    0,
                    List.of(),
                    new MethodInfo(
                        0x0010,
                        "consume",
                        "(Ljava/util/function/Function;)V",
                        Optional.of(new CodeAttribute(
                            2,
                            2,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 43, "aload_1"),
                                instruction(1, 1, "aconst_null"),
                                instruction(2, 185, "invokeinterface", new MethodRef(
                                    "java/util/function/Function",
                                    "apply",
                                    "(Ljava/lang/Object;)Ljava/lang/Object;"
                                )),
                                instruction(7, 87, "pop"),
                                instruction(8, 177, "return")
                            )
                        ))
                    )
                ),
                "com/acme/Sub", classWithMethods(
                    "com/acme/Sub",
                    "com/acme/Base",
                    0x0010,
                    List.of()
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "()V"))
        );

        assertThat(graph.diagnostics())
            .extracting(Diagnostic::code)
            .containsExactly("JAVAN012");
    }

    @Test
    void reachabilityRejectsFunctionUseWhenHandlerTargetIsMalformed() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    new MethodInfo(
                        0x0008,
                        "main",
                        "()V",
                        Optional.of(new CodeAttribute(
                            2,
                            1,
                            new byte[0],
                            1,
                            List.of(new CodeException(
                                0,
                                6,
                                999,
                                Optional.of("java/lang/RuntimeException")
                            )),
                            List.of(
                                zeroCaptureFunctionLambda(0, "com/acme/Main", "lambda$main$0"),
                                instruction(1, 75, "astore_0"),
                                instruction(2, 42, "aload_0"),
                                instruction(3, 184, "invokestatic", new MethodRef(
                                    "com/acme/Helper",
                                    "consume",
                                    "(Ljava/util/function/Function;)V"
                                )),
                                instruction(6, 177, "return")
                            )
                        ))
                    ),
                    new MethodInfo(
                        0x0008,
                        "lambda$main$0",
                        "(Ljava/lang/Object;)Ljava/lang/Object;",
                        Optional.of(new CodeAttribute(
                            1,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 42, "aload_0"),
                                instruction(1, 176, "areturn")
                            )
                        ))
                    )
                ),
                "com/acme/Helper", classWithMethods(
                    "com/acme/Helper",
                    "java/lang/Object",
                    0,
                    List.of(),
                    new MethodInfo(
                        0x0008,
                        "consume",
                        "(Ljava/util/function/Function;)V",
                        Optional.of(new CodeAttribute(
                            2,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 42, "aload_0"),
                                instruction(1, 1, "aconst_null"),
                                instruction(2, 185, "invokeinterface", new MethodRef(
                                    "java/util/function/Function",
                                    "apply",
                                    "(Ljava/lang/Object;)Ljava/lang/Object;"
                                )),
                                instruction(7, 87, "pop"),
                                instruction(8, 177, "return")
                            )
                        ))
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "()V"))
        );

        assertThat(graph.diagnostics())
            .extracting(Diagnostic::code)
            .containsExactly("JAVAN012");
    }

    @Test
    void reachabilityAcceptsOptionalFlatMapDirectConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "flatMapValue",
                        "(Ljava/util/Optional;)Ljava/util/Optional;",
                        instruction(0, 42, "aload_0"),
                        classInstruction(1, 187, "new", "com/acme/Loader"),
                        instruction(4, 182, "invokevirtual", new MethodRef(
                            "java/util/Optional",
                            "flatMap",
                            "(Ljava/util/function/Function;)Ljava/util/Optional;"
                        )),
                        instruction(7, 176, "areturn")
                    )
                ),
                "com/acme/Loader", classWithMethods(
                    "com/acme/Loader",
                    "java/lang/Object",
                    0,
                    List.of("java/util/function/Function"),
                    methodInfo(
                        "apply",
                        "(Ljava/lang/Object;)Ljava/lang/Object;",
                        instruction(0, 42, "aload_0"),
                        instruction(1, 176, "areturn")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "flatMapValue", "(Ljava/util/Optional;)Ljava/util/Optional;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsOptionalOrDirectConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "orValue",
                        "(Ljava/util/Optional;)Ljava/util/Optional;",
                        instruction(0, 42, "aload_0"),
                        classInstruction(1, 187, "new", "com/acme/FallbackSupplier"),
                        instruction(4, 182, "invokevirtual", new MethodRef(
                            "java/util/Optional",
                            "or",
                            "(Ljava/util/function/Supplier;)Ljava/util/Optional;"
                        )),
                        instruction(7, 176, "areturn")
                    )
                ),
                "com/acme/FallbackSupplier", classWithMethods(
                    "com/acme/FallbackSupplier",
                    "java/lang/Object",
                    0,
                    List.of("java/util/function/Supplier"),
                    methodInfo(
                        "get",
                        "()Ljava/lang/Object;",
                        instruction(0, 1, "aconst_null"),
                        instruction(1, 176, "areturn")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "orValue", "(Ljava/util/Optional;)Ljava/util/Optional;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsSupplierGetDirectConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "supply",
                        "()Ljava/lang/Object;",
                        classInstruction(0, 187, "new", "com/acme/FallbackSupplier"),
                        instruction(3, 185, "invokeinterface", new MethodRef(
                            "java/util/function/Supplier",
                            "get",
                            "()Ljava/lang/Object;"
                        )),
                        instruction(8, 176, "areturn")
                    )
                ),
                "com/acme/FallbackSupplier", classWithMethods(
                    "com/acme/FallbackSupplier",
                    "java/lang/Object",
                    0,
                    List.of("java/util/function/Supplier"),
                    methodInfo(
                        "get",
                        "()Ljava/lang/Object;",
                        instruction(0, 1, "aconst_null"),
                        instruction(1, 176, "areturn")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "supply", "()Ljava/lang/Object;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsSupplierGetDirectLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "supply",
                    "()Ljava/lang/Object;",
                    invokeDynamicInstruction(0, new DynamicRef(
                        "get",
                        "()Ljava/util/function/Supplier;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "()Ljava/lang/Object;",
                            "invokestatic com/acme/Main.lambda$get$0:()Ljava/lang/Object;",
                            "()Ljava/lang/Object;"
                        ),
                        List.of(
                            BootstrapArgument.methodType("()Ljava/lang/Object;"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$get$0", "()Ljava/lang/Object;")
                            ),
                            BootstrapArgument.methodType("()Ljava/lang/Object;")
                        )
                    )),
                    instruction(1, 185, "invokeinterface", new MethodRef(
                        "java/util/function/Supplier",
                        "get",
                        "()Ljava/lang/Object;"
                    )),
                    instruction(6, 176, "areturn")
                ),
                methodInfo(
                    "lambda$get$0",
                    "()Ljava/lang/Object;",
                    instruction(0, 1, "aconst_null"),
                    instruction(1, 176, "areturn")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "supply", "()Ljava/lang/Object;"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsPredicateTestDirectConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "test",
                        "(Ljava/lang/Object;Ljava/util/function/Predicate;)Z",
                        instruction(0, 43, "aload_1"),
                        instruction(1, 42, "aload_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef(
                            "java/util/function/Predicate",
                            "test",
                            "(Ljava/lang/Object;)Z"
                        )),
                        instruction(7, 172, "ireturn")
                    )
                ),
                "com/acme/Matcher", classWithMethods(
                    "com/acme/Matcher",
                    "java/lang/Object",
                    0,
                    List.of("java/util/function/Predicate"),
                    methodInfo(
                        "test",
                        "(Ljava/lang/Object;)Z",
                        instruction(0, 4, "iconst_1"),
                        instruction(1, 172, "ireturn")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "test", "(Ljava/lang/Object;Ljava/util/function/Predicate;)Z"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsPredicateTestDirectLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "test",
                    "(Ljava/lang/Object;)Z",
                    invokeDynamicInstruction(0, new DynamicRef(
                        "test",
                        "()Ljava/util/function/Predicate;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "(Ljava/lang/Object;)Z",
                            "invokestatic com/acme/Main.lambda$test$0:(Ljava/lang/Object;)Z",
                            "(Ljava/lang/Object;)Z"
                        ),
                        List.of(
                            BootstrapArgument.methodType("(Ljava/lang/Object;)Z"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$test$0", "(Ljava/lang/Object;)Z")
                            ),
                            BootstrapArgument.methodType("(Ljava/lang/Object;)Z")
                        )
                    )),
                    instruction(1, 42, "aload_0"),
                    instruction(2, 185, "invokeinterface", new MethodRef(
                        "java/util/function/Predicate",
                        "test",
                        "(Ljava/lang/Object;)Z"
                    )),
                    instruction(7, 172, "ireturn")
                ),
                methodInfo(
                    "lambda$test$0",
                    "(Ljava/lang/Object;)Z",
                    instruction(0, 4, "iconst_1"),
                    instruction(1, 172, "ireturn")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "test", "(Ljava/lang/Object;)Z"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsConsumerAcceptDirectConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "consume",
                        "(Ljava/lang/Object;Ljava/util/function/Consumer;)V",
                        instruction(0, 43, "aload_1"),
                        instruction(1, 42, "aload_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef(
                            "java/util/function/Consumer",
                            "accept",
                            "(Ljava/lang/Object;)V"
                        )),
                        instruction(7, 177, "return")
                    )
                ),
                "com/acme/Printer", classWithMethods(
                    "com/acme/Printer",
                    "java/lang/Object",
                    0,
                    List.of("java/util/function/Consumer"),
                    methodInfo(
                        "accept",
                        "(Ljava/lang/Object;)V",
                        instruction(0, 177, "return")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "consume", "(Ljava/lang/Object;Ljava/util/function/Consumer;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsConsumerAcceptDirectLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "consume",
                    "(Ljava/lang/Object;)V",
                    invokeDynamicInstruction(0, new DynamicRef(
                        "accept",
                        "()Ljava/util/function/Consumer;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "(Ljava/lang/Object;)V",
                            "invokestatic com/acme/Main.lambda$consume$0:(Ljava/lang/Object;)V",
                            "(Ljava/lang/Object;)V"
                        ),
                        List.of(
                            BootstrapArgument.methodType("(Ljava/lang/Object;)V"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$consume$0", "(Ljava/lang/Object;)V")
                            ),
                            BootstrapArgument.methodType("(Ljava/lang/Object;)V")
                        )
                    )),
                    instruction(1, 42, "aload_0"),
                    instruction(2, 185, "invokeinterface", new MethodRef(
                        "java/util/function/Consumer",
                        "accept",
                        "(Ljava/lang/Object;)V"
                    )),
                    instruction(7, 177, "return")
                ),
                methodInfo(
                    "lambda$consume$0",
                    "(Ljava/lang/Object;)V",
                    instruction(0, 177, "return")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "consume", "(Ljava/lang/Object;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsBiConsumerAcceptDirectConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "consume",
                        "(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiConsumer;)V",
                        instruction(0, 44, "aload_2"),
                        instruction(1, 42, "aload_0"),
                        instruction(2, 43, "aload_1"),
                        instruction(3, 185, "invokeinterface", new MethodRef(
                            "java/util/function/BiConsumer",
                            "accept",
                            "(Ljava/lang/Object;Ljava/lang/Object;)V"
                        )),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Printer", classWithMethods(
                    "com/acme/Printer",
                    "java/lang/Object",
                    0,
                    List.of("java/util/function/BiConsumer"),
                    methodInfo(
                        "accept",
                        "(Ljava/lang/Object;Ljava/lang/Object;)V",
                        instruction(0, 177, "return")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "consume", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/util/function/BiConsumer;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsBiConsumerAcceptDirectLambda() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo(
                    "consume",
                    "(Ljava/lang/Object;Ljava/lang/Object;)V",
                    invokeDynamicInstruction(0, new DynamicRef(
                        "accept",
                        "()Ljava/util/function/BiConsumer;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "(Ljava/lang/Object;Ljava/lang/Object;)V",
                            "invokestatic com/acme/Main.lambda$consume$0:(Ljava/lang/Object;Ljava/lang/Object;)V",
                            "(Ljava/lang/Object;Ljava/lang/Object;)V"
                        ),
                        List.of(
                            BootstrapArgument.methodType("(Ljava/lang/Object;Ljava/lang/Object;)V"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef("com/acme/Main", "lambda$consume$0", "(Ljava/lang/Object;Ljava/lang/Object;)V")
                            ),
                            BootstrapArgument.methodType("(Ljava/lang/Object;Ljava/lang/Object;)V")
                        )
                    )),
                    instruction(1, 42, "aload_0"),
                    instruction(2, 43, "aload_1"),
                    instruction(3, 185, "invokeinterface", new MethodRef(
                        "java/util/function/BiConsumer",
                        "accept",
                        "(Ljava/lang/Object;Ljava/lang/Object;)V"
                    )),
                    instruction(8, 177, "return")
                ),
                methodInfo(
                    "lambda$consume$0",
                    "(Ljava/lang/Object;Ljava/lang/Object;)V",
                    instruction(0, 177, "return")
                )
            )),
            List.of(new EntryPoint("com/acme/Main", "consume", "(Ljava/lang/Object;Ljava/lang/Object;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityResolvesSpecialNonConstructorCall() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 183, "invokespecial", new MethodRef("com/acme/Base", "helper", "()V")))
                ),
                "com/acme/Base", classWithMethods("com/acme/Base", "java/lang/Object", 0, List.of(), methodInfo("helper", "()V"))
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/Base", "helper", "()V"));
    }

    @Test
    void reachabilityRecordsDirectCallEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint helper = new EntryPoint("com/acme/Base", "helper", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 183, "invokespecial", new MethodRef("com/acme/Base", "helper", "()V")))
                ),
                "com/acme/Base", classWithMethods("com/acme/Base", "java/lang/Object", 0, List.of(), methodInfo("helper", "()V"))
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, helper, CallEdge.Kind.CALL));
    }

    @Test
    void reachabilityResolvesInheritedVirtualTarget() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "com/acme/Child"),
                        instruction(3, 182, "invokevirtual", new MethodRef("com/acme/Base", "value", "()I"))
                    )
                ),
                "com/acme/Base", classWithMethods("com/acme/Base", "java/lang/Object", 0, List.of(), methodInfo("value", "()I")),
                "com/acme/Child", classWithMethods("com/acme/Child", "com/acme/Base", 0, List.of())
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/Base", "value", "()I"));
    }

    @Test
    void reachabilitySkipsAbstractVirtualTargetWithoutCode() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "com/acme/Leaf"),
                        instruction(3, 182, "invokevirtual", new MethodRef("com/acme/Base", "value", "()I"))
                    )
                ),
                "com/acme/Base", classWithMethods(
                    "com/acme/Base",
                    "java/lang/Object",
                    0x0400,
                    List.of(),
                    new MethodInfo(0x0401, "value", "()I", Optional.empty())
                ),
                "com/acme/Leaf", classWithMethods(
                    "com/acme/Leaf",
                    "com/acme/Base",
                    0,
                    List.of(),
                    methodInfo("value", "()I")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/Leaf", "value", "()I"));
        assertThat(graph.reachableMethods()).doesNotContain(new EntryPoint("com/acme/Base", "value", "()I"));
    }

    @Test
    void reachabilityResolvesInterfaceCallWithConcreteImplementation() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "com/acme/HandlerImpl"),
                        instruction(3, 185, "invokeinterface", new MethodRef("com/acme/Handler", "handle", "()V"))
                    )
                ),
                "com/acme/Handler", classWithMethods(
                    "com/acme/Handler",
                    "java/lang/Object",
                    0x0200,
                    List.of(),
                    new MethodInfo(0x0401, "handle", "()V", Optional.empty())
                ),
                "com/acme/HandlerImpl", classWithMethods(
                    "com/acme/HandlerImpl",
                    "java/lang/Object",
                    0,
                    List.of("com/acme/Handler"),
                    methodInfo("handle", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/HandlerImpl", "handle", "()V"));
    }

    @Test
    void reachabilityUsesLeastInstantiatedTypeFixpoint() {
        final EntryPoint live = new EntryPoint("com/acme/LiveHandler", "handle", "()V");
        final EntryPoint dead = new EntryPoint("com/acme/DeadHandler", "handle", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef(
                            "com/acme/Factory",
                            "create",
                            "()Lcom/acme/Handler;"
                        )),
                        instruction(3, 185, "invokeinterface", new MethodRef("com/acme/Handler", "handle", "()V"))
                    )
                ),
                "com/acme/Factory", classWithMethods(
                    "com/acme/Factory",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "create",
                        "()Lcom/acme/Handler;",
                        classInstruction(0, 187, "new", "com/acme/LiveHandler"),
                        instruction(3, 176, "areturn")
                    )
                ),
                "com/acme/Handler", classWithMethods(
                    "com/acme/Handler",
                    "java/lang/Object",
                    0x0200,
                    List.of(),
                    new MethodInfo(0x0401, "handle", "()V", Optional.empty())
                ),
                "com/acme/LiveHandler", classWithMethods(
                    "com/acme/LiveHandler",
                    "java/lang/Object",
                    0,
                    List.of("com/acme/Handler"),
                    methodInfo("handle", "()V")
                ),
                "com/acme/DeadHandler", classWithMethods(
                    "com/acme/DeadHandler",
                    "java/lang/Object",
                    0,
                    List.of("com/acme/Handler"),
                    methodInfo(
                        "handle",
                        "()V",
                        classInstruction(0, 187, "new", "com/acme/DeadHandler"),
                        instruction(3, 177, "return")
                    )
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(live).doesNotContain(dead);
        assertThat(graph.instantiatedTypes().types())
            .contains("com/acme/LiveHandler")
            .doesNotContain("com/acme/DeadHandler");
    }

    @Test
    void reachabilityResolvesVirtualCallToFinalClassExactly() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 182, "invokevirtual", new MethodRef("com/acme/Leaf", "value", "()I")))
                ),
                "com/acme/Leaf", classWithMethods(
                    "com/acme/Leaf",
                    "java/lang/Object",
                    0x0010,
                    List.of(),
                    methodInfo("value", "()I")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/Leaf", "value", "()I"));
    }

    @Test
    void reachabilityEnqueuesClassInitializerForStaticCall() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 184, "invokestatic", new MethodRef("com/acme/Util", "helper", "()V")))
                ),
                "com/acme/Util", classWithMethods(
                    "com/acme/Util",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo("<clinit>", "()V"),
                    methodInfo("helper", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(
            new EntryPoint("com/acme/Util", "<clinit>", "()V"),
            new EntryPoint("com/acme/Util", "helper", "()V")
        );
    }

    @Test
    void reachabilityKeepsThreadStartWithoutRunnableTargetsAtEntryOnly() {
        final EntryPoint entry = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")))
            )),
            List.of(entry)
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).containsExactly(entry);
    }

    @Test
    void reachabilityFindsRunnableTargetsThroughInterfaceInheritanceForThreadStart() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "java/lang/Thread"),
                        instruction(1, 89, "dup"),
                        classInstruction(2, 187, "new", "com/acme/TaskImpl"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/TaskImpl", "<init>", "()V")),
                        instruction(5, 183, "invokespecial", new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V")),
                        instruction(6, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(7, 177, "return")
                    )
                ),
                "com/acme/TaskLike", classWithMethods(
                    "com/acme/TaskLike",
                    "java/lang/Object",
                    0x0200,
                    List.of("java/lang/Runnable"),
                    methodInfo("run", "()V")
                ),
                "com/acme/TaskImpl", classWithMethods(
                    "com/acme/TaskImpl",
                    "java/lang/Object",
                    0,
                    List.of("com/acme/TaskLike"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/TaskImpl", "run", "()V"));
    }

    @Test
    void reachabilityRecordsThreadStartTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "java/lang/Thread"),
                        instruction(1, 89, "dup"),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 183, "invokespecial", new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V")),
                        instruction(6, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(7, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsVirtualThreadStartTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "com/acme/Task"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(3, 184, "invokestatic", new MethodRef("java/lang/Thread", "startVirtualThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualBuilderStartTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualNamedBuilderStartTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualBuilderUnstartedTaskEdgeAfterStart() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(6, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualNamedBuilderAliasUnstartedTaskEdgeAfterStart() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 43, "aload_1"),
                        classInstruction(5, 187, "new", "com/acme/Task"),
                        instruction(6, 89, "dup"),
                        instruction(7, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(9, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(10, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualFactoryNewThreadTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(7, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualFactoryAliasNewThreadTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 76, "astore_1"),
                        instruction(3, 43, "aload_1"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(9, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualFactoryAliasSlotZeroNewThreadTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(9, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualFactoryAliasSlotTwoNewThreadTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 77, "astore_2"),
                        instruction(3, 44, "aload_2"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(9, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualNamedFactoryAliasNewThreadTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(4, 76, "astore_1"),
                        instruction(5, 43, "aload_1"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(10, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(11, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualFactoryAliasSlotThreeNewThreadTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 78, "astore_3"),
                        instruction(3, 45, "aload_3"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(9, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualFactoryGenericAliasNewThreadTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instructionOperands(2, 58, "astore", 4),
                        instructionOperands(4, 25, "aload", 4),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(10, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(11, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualBuilderLocalAliasTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 43, "aload_1"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualNamedBuilderLocalAliasTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 43, "aload_1"),
                        classInstruction(5, 187, "new", "com/acme/Task"),
                        instruction(6, 89, "dup"),
                        instruction(7, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(9, 87, "pop"),
                        instruction(10, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualBuilderLocalAliasSlotZeroTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualBuilderLocalAliasSlotTwoTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 77, "astore_2"),
                        instruction(2, 44, "aload_2"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualBuilderLocalAliasSlotThreeTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 78, "astore_3"),
                        instruction(2, 45, "aload_3"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityRecordsThreadOfVirtualBuilderGenericAliasSlotTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instructionOperands(1, 58, "astore", 5),
                        instructionOperands(2, 25, "aload", 5),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualBuilderAliasSlotMismatch() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 44, "aload_2"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualBuilderUnstartedAliasSlotMismatchAfterStart() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 44, "aload_2"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualFactoryAliasSlotMismatch() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 76, "astore_1"),
                        instruction(3, 44, "aload_2"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 75, "astore_0"),
                        instruction(9, 42, "aload_0"),
                        instruction(10, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(11, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualFactoryNewThreadWithRunnableParameter() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "(Ljava/lang/Runnable;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "(Ljava/lang/Runnable;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(7, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualStartWithPrebuiltRunnableAlias() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        classInstruction(0, 187, "new", "com/acme/Task"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(5, 43, "aload_1"),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 75, "astore_0"),
                        instruction(8, 42, "aload_0"),
                        instruction(9, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(10, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualFactoryNewThreadWithPrebuiltRunnableAlias() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        classInstruction(0, 187, "new", "com/acme/Task"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(6, 43, "aload_1"),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 75, "astore_0"),
                        instruction(9, 42, "aload_0"),
                        instruction(10, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(11, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualStartViaStaticBuilderHelper() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint helper = new EntryPoint("com/acme/Main", "builder", "()Ljava/lang/Thread$Builder$OfVirtual;");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 75, "astore_0"),
                        instruction(6, 42, "aload_0"),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(8, 177, "return")
                    ),
                    methodInfo(
                        "builder",
                        "()Ljava/lang/Thread$Builder$OfVirtual;",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 176, "areturn")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.reachableMethods()).contains(helper);
        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualFactoryViaStaticHelper() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint helper = new EntryPoint("com/acme/Main", "factory", "()Ljava/util/concurrent/ThreadFactory;");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("com/acme/Main", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 75, "astore_0"),
                        instruction(6, 42, "aload_0"),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(8, 177, "return")
                    ),
                    methodInfo(
                        "factory",
                        "()Ljava/util/concurrent/ThreadFactory;",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 176, "areturn")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.reachableMethods()).contains(helper);
        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualStartViaParameterizedStaticBuilderHelper() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint helper = new EntryPoint("com/acme/Main", "builder", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 18, "ldc"),
                        instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 75, "astore_0"),
                        instruction(7, 42, "aload_0"),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(9, 177, "return")
                    ),
                    new MethodInfo(
                        0x0008,
                        "builder",
                        "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;",
                        Optional.of(new CodeAttribute(
                            2,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(1, 42, "aload_0"),
                                instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(3, 176, "areturn")
                            )
                        ))
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.reachableMethods()).contains(helper);
        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualFactoryViaParameterizedStaticHelper() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint helper = new EntryPoint("com/acme/Main", "factory", "(Ljava/lang/String;J)Ljava/util/concurrent/ThreadFactory;");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 18, "ldc"),
                        instruction(1, 10, "lconst_1"),
                        instruction(2, 184, "invokestatic", new MethodRef("com/acme/Main", "factory", "(Ljava/lang/String;J)Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 75, "astore_0"),
                        instruction(8, 42, "aload_0"),
                        instruction(9, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(10, 177, "return")
                    ),
                    new MethodInfo(
                        0x0008,
                        "factory",
                        "(Ljava/lang/String;J)Ljava/util/concurrent/ThreadFactory;",
                        Optional.of(new CodeAttribute(
                            4,
                            3,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(1, 42, "aload_0"),
                                instruction(2, 31, "lload_1"),
                                instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;J)Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                                instruction(5, 176, "areturn")
                            )
                        ))
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.reachableMethods()).contains(helper);
        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualStartViaInheritanceStaticBuilderHelper() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint helper = new EntryPoint("com/acme/Main", "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 3, "iconst_0"),
                        instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 75, "astore_0"),
                        instruction(7, 42, "aload_0"),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(9, 177, "return")
                    ),
                    new MethodInfo(
                        0x0008,
                        "builder",
                        "(Z)Ljava/lang/Thread$Builder$OfVirtual;",
                        Optional.of(new CodeAttribute(
                            2,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(1, 26, "iload_0"),
                                instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(3, 176, "areturn")
                            )
                        ))
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.reachableMethods()).contains(helper);
        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityTracksThreadOfVirtualFactoryViaInheritanceStaticHelper() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint helper = new EntryPoint("com/acme/Main", "factory", "(Z)Ljava/util/concurrent/ThreadFactory;");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 3, "iconst_0"),
                        instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "factory", "(Z)Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 75, "astore_0"),
                        instruction(7, 42, "aload_0"),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(9, 177, "return")
                    ),
                    new MethodInfo(
                        0x0008,
                        "factory",
                        "(Z)Ljava/util/concurrent/ThreadFactory;",
                        Optional.of(new CodeAttribute(
                            2,
                            1,
                            new byte[0],
                            0,
                            List.of(
                                instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(1, 26, "iload_0"),
                                instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                                instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                                instruction(4, 176, "areturn")
                            )
                        ))
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.reachableMethods()).contains(helper);
        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualStartWithRunnableParameterAlias() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "(Ljava/lang/Runnable;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "(Ljava/lang/Runnable;)V",
                        instruction(0, 42, "aload_0"),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 43, "aload_1"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 75, "astore_0"),
                        instruction(6, 42, "aload_0"),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualFactoryNewThreadWithoutDup() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 75, "astore_0"),
                        instruction(6, 42, "aload_0"),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualNamedFactoryAliasSlotMismatch() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(4, 76, "astore_1"),
                        instruction(5, 44, "aload_2"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(10, 75, "astore_0"),
                        instruction(11, 42, "aload_0"),
                        instruction(12, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(13, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualFactoryReceiverWithoutStore() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 43, "aload_1"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 75, "astore_0"),
                        instruction(8, 42, "aload_0"),
                        instruction(9, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(10, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualFactoryReceiverWithoutLoad() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 3, "iconst_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 75, "astore_0"),
                        instruction(8, 42, "aload_0"),
                        instruction(9, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(10, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForThreadOfVirtualFactoryNewWithoutClassMetadata() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 187, "new"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 75, "astore_0"),
                        instruction(7, 42, "aload_0"),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(9, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilitySkipsThreadOfVirtualFactoryThreadSubclassTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "()V");
        final EntryPoint run = new EntryPoint("com/acme/WorkerThread", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(2, 187, "new", "com/acme/WorkerThread"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/WorkerThread", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 75, "astore_0"),
                        instruction(7, 42, "aload_0"),
                        instruction(8, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(9, 177, "return")
                    )
                ),
                "com/acme/WorkerThread", classWithMethods(
                    "com/acme/WorkerThread",
                    "java/lang/Thread",
                    0,
                    List.of(),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).doesNotContain(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForDirectThreadFactoryNewThreadWithoutStore() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "(Ljava/util/concurrent/ThreadFactory;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "(Ljava/util/concurrent/ThreadFactory;)V",
                        instruction(0, 42, "aload_0"),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 75, "astore_0"),
                        instruction(6, 42, "aload_0"),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityFallsBackToRunnableTargetsForDirectThreadFactoryNewThreadWithNonConstructorInvoke() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "(Ljava/util/concurrent/ThreadFactory;)V");
        final EntryPoint run = new EntryPoint("com/acme/Task", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "(Ljava/util/concurrent/ThreadFactory;)V",
                        instruction(0, 42, "aload_0"),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 182, "invokevirtual", new MethodRef("com/acme/Task", "run", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 75, "astore_0"),
                        instruction(6, 42, "aload_0"),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).contains(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilitySkipsThreadOfVirtualBuilderThreadSubclassTaskEdge() {
        final EntryPoint main = new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V");
        final EntryPoint run = new EntryPoint("com/acme/WorkerThread", "run", "()V");
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(1, 187, "new", "com/acme/WorkerThread"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/WorkerThread", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ),
                "com/acme/WorkerThread", classWithMethods(
                    "com/acme/WorkerThread",
                    "java/lang/Thread",
                    0,
                    List.of(),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(main)
        );

        assertThat(graph.callEdges()).doesNotContain(new CallEdge(main, run, CallEdge.Kind.THREAD_START_TASK));
    }

    @Test
    void reachabilityKeepsOnlyConstructedRunnableTargetsForThreadStart() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "java/lang/Thread"),
                        instruction(1, 89, "dup"),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 183, "invokespecial", new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V")),
                        instruction(6, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(7, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                ),
                "com/acme/OtherTask", classWithMethods(
                    "com/acme/OtherTask",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/Task", "run", "()V"));
        assertThat(graph.reachableMethods()).doesNotContain(new EntryPoint("com/acme/OtherTask", "run", "()V"));
    }

    @Test
    void reachabilityKeepsOnlyConstructedRunnableTargetsForNamedThreadStart() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "([Ljava/lang/String;)V",
                        classInstruction(0, 187, "new", "java/lang/Thread"),
                        instruction(1, 89, "dup"),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        classInstruction(5, 18, "ldc", "worker"),
                        instruction(6, 183, "invokespecial", new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;Ljava/lang/String;)V")),
                        instruction(7, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(8, 177, "return")
                    )
                ),
                "com/acme/Task", classWithMethods(
                    "com/acme/Task",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                ),
                "com/acme/OtherTask", classWithMethods(
                    "com/acme/OtherTask",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/Task", "run", "()V"));
        assertThat(graph.reachableMethods()).doesNotContain(new EntryPoint("com/acme/OtherTask", "run", "()V"));
    }

    @Test
    void reachabilityFallsBackToAllRunnableTargetsWhenThreadRunnableTargetIsUnknown() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "(Ljava/lang/Runnable;)V",
                        classInstruction(0, 187, "new", "java/lang/Thread"),
                        instruction(1, 89, "dup"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V")),
                        instruction(4, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(5, 177, "return")
                    )
                ),
                "com/acme/TaskA", classWithMethods(
                    "com/acme/TaskA",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("run", "()V")
                ),
                "com/acme/TaskB", classWithMethods(
                    "com/acme/TaskB",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "(Ljava/lang/Runnable;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(
            new EntryPoint("com/acme/TaskA", "run", "()V"),
            new EntryPoint("com/acme/TaskB", "run", "()V")
        );
    }

    @Test
    void reachabilityFallsBackToAllRunnableTargetsWhenThreadRunnableTargetReloadsFromLocal() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "()V",
                        classInstruction(0, 187, "new", "com/acme/TaskA"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/TaskA", "<init>", "()V")),
                        instruction(3, 75, "astore_0"),
                        classInstruction(4, 187, "new", "com/acme/TaskB"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/TaskB", "<init>", "()V")),
                        instruction(7, 87, "pop"),
                        classInstruction(8, 187, "new", "java/lang/Thread"),
                        instruction(9, 89, "dup"),
                        instruction(10, 42, "aload_0"),
                        instruction(11, 183, "invokespecial", new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V")),
                        instruction(12, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(13, 177, "return")
                    )
                ),
                "com/acme/TaskA", classWithMethods(
                    "com/acme/TaskA",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                ),
                "com/acme/TaskB", classWithMethods(
                    "com/acme/TaskB",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("<init>", "()V"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "()V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(
            new EntryPoint("com/acme/TaskA", "run", "()V"),
            new EntryPoint("com/acme/TaskB", "run", "()V")
        );
    }

    @Test
    void reachabilityFallbackSkipsAbstractRunnableTargetsWithoutCode() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo(
                        "main",
                        "(Ljava/lang/Runnable;)V",
                        classInstruction(0, 187, "new", "java/lang/Thread"),
                        instruction(1, 89, "dup"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/lang/Thread", "<init>", "(Ljava/lang/Runnable;)V")),
                        instruction(4, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(5, 177, "return")
                    )
                ),
                "com/acme/AbstractTask", classWithMethods(
                    "com/acme/AbstractTask",
                    "java/lang/Object",
                    0x0400,
                    List.of("java/lang/Runnable"),
                    new MethodInfo(0x0401, "run", "()V", Optional.empty())
                ),
                "com/acme/TaskB", classWithMethods(
                    "com/acme/TaskB",
                    "java/lang/Object",
                    0,
                    List.of("java/lang/Runnable"),
                    methodInfo("run", "()V")
                )
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "(Ljava/lang/Runnable;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
        assertThat(graph.reachableMethods()).contains(new EntryPoint("com/acme/TaskB", "run", "()V"));
        assertThat(graph.reachableMethods()).doesNotContain(new EntryPoint("com/acme/AbstractTask", "run", "()V"));
    }

    @Test
    void reachabilityReportsUnresolvedVirtualTarget() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(
                "com/acme/Main", classWithMethods(
                    "com/acme/Main",
                    "java/lang/Object",
                    0,
                    List.of(),
                    methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 182, "invokevirtual", new MethodRef("com/acme/Base", "missing", "()V")))
                ),
                "com/acme/Base", classWithMethods("com/acme/Base", "java/lang/Object", 0, List.of()),
                "com/acme/Child", classWithMethods("com/acme/Child", "com/acme/Base", 0, List.of())
            ),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).hasSize(1);
        assertThat(graph.diagnostics().getFirst().code()).isEqualTo("JAVAN012");
    }

    @Test
    void reachabilityAcceptsSupportedPrimitiveArrayClone() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 182, "invokevirtual", new MethodRef("[I", "clone", "()Ljava/lang/Object;")))
            )),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void reachabilityAcceptsBooleanArrayClone() {
        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of("com/acme/Main", classWithMethods(
                "com/acme/Main",
                "java/lang/Object",
                0,
                List.of(),
                methodInfo("main", "([Ljava/lang/String;)V", instruction(0, 182, "invokevirtual", new MethodRef("[Z", "clone", "()Ljava/lang/Object;")))
            )),
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );

        assertThat(graph.diagnostics()).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableObjectCloneForCloneableClass() {
        final ClassFile box = objectCloneClass("java/lang/Object", List.of("java/lang/Cloneable"));

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(box.name(), box),
            List.of(new EntryPoint(box.name(), "copy", "()Ljava/lang/Object;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void generatedObjectCloneSupportRejectsSupportedDiagnosticRequestsAndNonExactDescriptors() {
        final MethodRef wrongDescriptor = new MethodRef(
            "java/lang/Object",
            "clone",
            "()Ljava/lang/String;"
        );

        assertThat(GeneratedObjectCloneSupport.isObjectClone(wrongDescriptor)).isFalse();
        assertThatThrownBy(() -> GeneratedObjectCloneSupport.reason(
            GeneratedObjectCloneSupport.Status.SUPPORTED
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("supported object clone has no diagnostic");
        assertThatThrownBy(() -> GeneratedObjectCloneSupport.fix(
            GeneratedObjectCloneSupport.Status.SUPPORTED
        ))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("supported object clone has no diagnostic");
    }

    @Test
    void staticVerifierAcceptsObjectCloneDeclaredByNonCloneableBaseForCloneableSubtype() {
        final ClassFile base = objectCloneClass("java/lang/Object", List.of());
        final ClassFile child = classWithMethods(
            "com/acme/Child",
            base.name(),
            0,
            List.of("java/lang/Cloneable")
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(base.name(), base, child.name(), child),
            List.of(new EntryPoint(base.name(), "copy", "()Ljava/lang/Object;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierReportsExternalLayoutForCloneableSubtypeOfNonCloneableBase() {
        final ClassFile base = objectCloneClass(
            "java/util/concurrent/atomic/AtomicInteger",
            List.of()
        );
        final ClassFile child = classWithMethods(
            "com/acme/Child",
            base.name(),
            0,
            List.of("java/lang/Cloneable")
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(base.name(), base, child.name(), child),
            List.of(new EntryPoint(base.name(), "copy", "()Ljava/lang/Object;"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.error()).isTrue();
            assertThat(diagnostic.code()).isEqualTo("JAVAN050");
            assertThat(diagnostic.reason()).contains("external superclass");
        });
    }

    @Test
    void staticVerifierReportsCyclicLayoutForCloneableSubtypeOfNonCloneableBase() {
        final ClassFile base = objectCloneClass("com/acme/Other", List.of());
        final ClassFile other = classWithMethods(
            "com/acme/Other",
            base.name(),
            0,
            List.of()
        );
        final ClassFile child = classWithMethods(
            "com/acme/Child",
            base.name(),
            0,
            List.of("java/lang/Cloneable")
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(base.name(), base, other.name(), other, child.name(), child),
            List.of(new EntryPoint(base.name(), "copy", "()Ljava/lang/Object;"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.error()).isTrue();
            assertThat(diagnostic.code()).isEqualTo("JAVAN050");
            assertThat(diagnostic.reason()).contains("cyclic superclass hierarchy");
        });
    }

    @Test
    void staticVerifierRejectsReachableObjectCloneWithoutCloneableMarker() {
        final ClassFile box = objectCloneClass("java/lang/Object", List.of());

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(box.name(), box),
            List.of(new EntryPoint(box.name(), "copy", "()Ljava/lang/Object;"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.error()).isTrue();
            assertThat(diagnostic.code()).isEqualTo("JAVAN050");
            assertThat(diagnostic.message()).isEqualTo("Object.clone requires a supported Cloneable class");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/Object.clone()Ljava/lang/Object;");
        });
    }

    @Test
    void staticVerifierWarnsForUnreachableObjectCloneWithoutCloneableMarker() {
        final ClassFile box = objectCloneClass("java/lang/Object", List.of());

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(box.name(), box), List.of());

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.error()).isFalse();
            assertThat(diagnostic.code()).isEqualTo("JAVAN150");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/Object.clone()Ljava/lang/Object;");
        });
    }

    @Test
    void staticVerifierRejectsObjectCloneWithExternalSuperclassState() {
        final ClassFile box = objectCloneClass(
            "java/util/concurrent/atomic/AtomicInteger",
            List.of("java/lang/Cloneable")
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(box.name(), box),
            List.of(new EntryPoint(box.name(), "copy", "()Ljava/lang/Object;"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.error()).isTrue();
            assertThat(diagnostic.code()).isEqualTo("JAVAN050");
            assertThat(diagnostic.reason()).contains("external superclass");
        });
    }

    @Test
    void staticVerifierRejectsObjectCloneWithCyclicGeneratedHierarchy() {
        final ClassFile box = objectCloneClass("com/acme/Other", List.of("java/lang/Cloneable"));
        final ClassFile other = classWithMethods(
            "com/acme/Other",
            "com/acme/Box",
            0,
            List.of()
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(box.name(), box, other.name(), other),
            List.of(new EntryPoint(box.name(), "copy", "()Ljava/lang/Object;"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.error()).isTrue();
            assertThat(diagnostic.code()).isEqualTo("JAVAN050");
            assertThat(diagnostic.reason()).contains("cyclic superclass hierarchy");
        });
    }

    @Test
    void staticVerifierIgnoresUnreachableSubstitutedProcessRunnerRunBody() {
        final ClassFile processRunner = classWithMethods(
            "javan/util/ProcessRunner",
            "java/lang/Object",
            0,
            List.of(),
            processRunnerRunFallbackMethod()
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(processRunner.name(), processRunner), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierStillRejectsReachableSubstitutedProcessRunnerRunBody() {
        final ClassFile processRunner = classWithMethods(
            "javan/util/ProcessRunner",
            "java/lang/Object",
            0,
            List.of(),
            processRunnerRunFallbackMethod()
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(processRunner.name(), processRunner),
            List.of(new EntryPoint(
                "javan/util/ProcessRunner",
                "run",
                "(Ljava/nio/file/Path;Ljava/util/List;)Ljavan/util/ProcessRunner$Result;"
            ))
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014", "JAVAN031", "JAVAN031", "JAVAN031");
    }

    @Test
    void staticVerifierIgnoresUnreachableHostOnlyClassFileReaderInputStreamOverload() {
        final ClassFile reader = classWithMethods(
            "javan/classfile/ClassFileReader",
            "java/lang/Object",
            0,
            List.of(),
            hostOnlyUnsupportedInputStreamMethod("(Ljava/io/InputStream;Ljava/nio/file/Path;)Ljavan/classfile/ClassFile;")
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(reader.name(), reader), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierIgnoresUnreachableHostOnlyClassMetadataReaderInputStreamOverload() {
        final ClassFile reader = classWithMethods(
            "javan/compat/ClassMetadataReader",
            "java/lang/Object",
            0,
            List.of(),
            hostOnlyUnsupportedInputStreamMethod("(Ljava/io/InputStream;Ljava/nio/file/Path;)Ljavan/compat/ClassMetadata;")
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(reader.name(), reader), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableHostOnlyInputStreamOverload() {
        final String descriptor = "(Ljava/io/InputStream;Ljava/nio/file/Path;)Ljavan/classfile/ClassFile;";
        final ClassFile reader = classWithMethods(
            "javan/classfile/ClassFileReader",
            "java/lang/Object",
            0,
            List.of(),
            hostOnlyUnsupportedInputStreamMethod(descriptor)
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(reader.name(), reader),
            List.of(new EntryPoint(reader.name(), "read", descriptor))
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN031");
    }

    @Test
    void staticVerifierIgnoresUnreachableHostOnlyJavanHomePropertiesHelper() {
        final ClassFile javanHome = classWithMethods(
            "javan/toolchain/JavanHome",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo("property", "(Ljava/util/Properties;)Ljava/lang/String;", instruction(
                0,
                182,
                "invokevirtual",
                new MethodRef("java/util/Properties", "getProperty", "(Ljava/lang/String;)Ljava/lang/String;")
            ))
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(javanHome.name(), javanHome), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableHostOnlyJavanHomePropertiesHelper() {
        final String descriptor = "(Ljava/util/Properties;)Ljava/lang/String;";
        final ClassFile javanHome = classWithMethods(
            "javan/toolchain/JavanHome",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo("property", descriptor, instruction(
                0,
                182,
                "invokevirtual",
                new MethodRef("java/util/Properties", "getProperty", "(Ljava/lang/String;)Ljava/lang/String;")
            ))
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(javanHome.name(), javanHome),
            List.of(new EntryPoint(javanHome.name(), "property", descriptor))
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN031");
    }

    @Test
    void staticVerifierIgnoresUnreachableHostOnlyCliRunFacade() {
        final String descriptor = "(Ljava/nio/file/Path;Ljava/io/PrintStream;Ljava/io/PrintStream;[Ljava/lang/String;)I";
        final ClassFile cli = classWithMethods(
            "javan/cli/Cli",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0,
                "run",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    5,
                    new byte[0],
                    1,
                    List.of(new CodeException(0, 4, 4, Optional.of("java/lang/InterruptedException"))),
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "interrupt", "()V")),
                        instruction(2, 5, "iconst_2"),
                        instruction(3, 172, "ireturn"),
                        instruction(4, 6, "iconst_3")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(cli.name(), cli), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableHostOnlyCliRunFacade() {
        final String descriptor = "(Ljava/nio/file/Path;Ljava/io/PrintStream;Ljava/io/PrintStream;[Ljava/lang/String;)I";
        final ClassFile cli = classWithMethods(
            "javan/cli/Cli",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0,
                "run",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    5,
                    new byte[0],
                    1,
                    List.of(new CodeException(0, 4, 4, Optional.of("java/lang/InterruptedException"))),
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "interrupt", "()V")),
                        instruction(2, 5, "iconst_2"),
                        instruction(3, 172, "ireturn"),
                        instruction(4, 6, "iconst_3")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(cli.name(), cli),
            List.of(new EntryPoint(cli.name(), "run", descriptor))
        );

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsReachableCurrentThreadStart() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN075");
            assertThat(diagnostic.subject()).isEqualTo("Thread.currentThread().start()");
        });
    }

    @Test
    void staticVerifierWarnsAboutUnreachableCurrentThreadStartInApplicationCode() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(main.name(), main), List.of());

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN175");
            assertThat(diagnostic.subject()).isEqualTo("Thread.currentThread().start()");
        });
    }

    @Test
    void staticVerifierRejectsReachableCurrentThreadJoin() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN075");
            assertThat(diagnostic.subject()).isEqualTo("Thread.currentThread().join()");
        });
    }

    @Test
    void staticVerifierWarnsAboutUnreachableCurrentThreadJoinInApplicationCode() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(main.name(), main), List.of());

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN175");
            assertThat(diagnostic.subject()).isEqualTo("Thread.currentThread().join()");
        });
    }

    @Test
    void staticVerifierRejectsReachableDuplicateThreadStartOnSameLocal() {
        final String descriptor = "(Ljava/lang/Thread;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "startTwice",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "startTwice", descriptor))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN075");
            assertThat(diagnostic.subject()).isEqualTo("duplicate Thread.start() on local 0");
        });
    }

    @Test
    void staticVerifierWarnsAboutUnreachableDuplicateThreadStartOnSameLocal() {
        final String descriptor = "(Ljava/lang/Thread;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "startTwice",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(main.name(), main), List.of());

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN175");
            assertThat(diagnostic.subject()).isEqualTo("duplicate Thread.start() on local 0");
        });
    }

    @Test
    void staticVerifierWarnsAboutReachableThreadSleepBlockingWait() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 9, "lconst_0"),
                        instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN178");
            assertThat(diagnostic.subject()).isEqualTo("Thread.sleep(long)");
        });
    }

    @Test
    void staticVerifierWarnsAboutReachableThreadJoinBlockingWait() {
        final String descriptor = "(Ljava/lang/Thread;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "joinWorker",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "joinWorker", descriptor))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN178");
            assertThat(diagnostic.subject()).isEqualTo("Thread.join()");
        });
    }

    @Test
    void staticVerifierWarnsAboutReachableThreadJoinDurationBlockingWait() {
        final String descriptor = "(Ljava/lang/Thread;Ljava/time/Duration;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "joinWorker",
                descriptor,
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 43, "aload_1"),
                        instruction(2, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "(Ljava/time/Duration;)Z")),
                        instruction(3, 87, "pop"),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "joinWorker", descriptor))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN178");
            assertThat(diagnostic.subject()).isEqualTo("Thread.join(Duration)");
        });
    }

    @Test
    void staticVerifierAcceptsBranchExclusiveThreadStartOnSameLocal() {
        final String descriptor = "(Ljava/lang/Thread;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "startOncePerBranch",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 3, "iconst_0"),
                        instruction(1, 153, "ifeq"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(4, 167, "goto"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "startOncePerBranch", descriptor))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsBackToBackThreadStartsOnDifferentLocals() {
        final String descriptor = "(Ljava/lang/Thread;Ljava/lang/Thread;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "startDifferentThreads",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(2, 43, "aload_1"),
                        instruction(3, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "startDifferentThreads", descriptor))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsCurrentThreadStoredBeforeStart() {
        final String descriptor = "()V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 58, "astore"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 182, "invokevirtual", new MethodRef("java/lang/Thread", "start", "()V")),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsOnlyDeterministicStringConcatInvokedynamic() {
        assertThat(verifyInvokedynamic(new DynamicRef(
            "makeConcatWithConstants",
            "(ICFD[Ljava/lang/String;)Ljava/lang/String;",
            "java/lang/invoke/StringConcatFactory",
            "makeConcatWithConstants",
            "()V",
            List.of("value \u0001 \u0001 \u0001 \u0001 \u0001")
        ), true)).isEmpty();
        assertThat(verifyInvokedynamic(new DynamicRef(
            "makeConcat",
            "(JZ)Ljava/lang/String;",
            "java/lang/invoke/StringConcatFactory",
            "makeConcat",
            "()V",
            List.of()
        ), true)).isEmpty();

        final List<DynamicRef> rejected = List.of(
            new DynamicRef("dyn", "(I)Ljava/lang/String;", "other/Factory", "makeConcat", "()V", List.of()),
            new DynamicRef("dyn", "(ILjava/lang/String;", "java/lang/invoke/StringConcatFactory", "makeConcat", "()V", List.of()),
            new DynamicRef("dyn", "(I)I", "java/lang/invoke/StringConcatFactory", "makeConcat", "()V", List.of()),
            new DynamicRef("dyn", "(Ljava/lang/String)Ljava/lang/String;", "java/lang/invoke/StringConcatFactory", "makeConcat", "()V", List.of()),
            new DynamicRef("dyn", "([)Ljava/lang/String;", "java/lang/invoke/StringConcatFactory", "makeConcat", "()V", List.of()),
            new DynamicRef("dyn", "([Q)Ljava/lang/String;", "java/lang/invoke/StringConcatFactory", "makeConcat", "()V", List.of()),
            new DynamicRef("dyn", "([Ljava/lang/String)Ljava/lang/String;", "java/lang/invoke/StringConcatFactory", "makeConcat", "()V", List.of()),
            new DynamicRef("dyn", "([Ljava/lang/String;)Ljava/lang/String;", "java/lang/invoke/StringConcatFactory", "makeConcatWithConstants", "()V", List.of()),
            new DynamicRef("dyn", "(I)Ljava/lang/String;", "java/lang/invoke/StringConcatFactory", "makeConcatWithConstants", "()V", List.of("\u0002"))
        );

        for (final DynamicRef dynamicRef : rejected) {
            final List<Diagnostic> diagnostics = verifyInvokedynamic(dynamicRef, true);
            assertThat(diagnostics).hasSize(1);
            assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN030");
            assertThat(diagnostics.getFirst().subject()).isEqualTo("invokedynamic");
        }

        final List<Diagnostic> warnings = verifyInvokedynamic(rejected.getFirst(), false);
        assertThat(warnings).hasSize(1);
        assertThat(warnings.getFirst().code()).isEqualTo("JAVAN130");
    }

    @Test
    void staticVerifierIgnoresUnreachableJavacRecordObjectMethods() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod("java/lang/Record", "toString", "()Ljava/lang/String;", false);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierIgnoresUnreachableJavacRecordHashCodeMethod() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod("java/lang/Record", "hashCode", "()I", false);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierIgnoresUnreachableJavacRecordEqualsMethod() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod("java/lang/Record", "equals", "(Ljava/lang/Object;)Z", false);

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableJavacRecordEqualsMethodForObjectFields() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod(
            "java/lang/Record",
            "equals",
            "(Ljava/lang/Object;)Z",
            List.of(new javan.classfile.FieldInfo(0x0012, "value", "Ljava/lang/String;")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableJavacRecordHashCodeMethod() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod(
            "java/lang/Record",
            "hashCode",
            "()I",
            List.of(new javan.classfile.FieldInfo(0x0012, "value", "I")),
            true
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsMalformedRecordGenericSignature() {
        final String malformed = "Ljava/util/List<Ljava/lang/String;";
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod(
            "java/lang/Record",
            "hashCode",
            "()I",
            List.of(new FieldInfo(
                0x0012,
                "value",
                "Ljava/util/List;",
                Optional.of(malformed)
            )),
            true
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::message, Diagnostic::subject)
            .containsExactly(tuple("JAVAN030", "unsupported record component type", malformed));
    }

    @Test
    void staticVerifierRejectsCyclicRecordComponentHierarchy() {
        final List<FieldInfo> fields = List.of(new FieldInfo(0x0012, "value", "Lcom/acme/Leaf;"));
        final MethodInfo method = methodInfo("equals", "(Ljava/lang/Object;)Z", new Instruction(
            0,
            186,
            "invokedynamic",
            new byte[]{0, 1, 0, 0},
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(recordObjectMethodsDynamic("equals", "(Ljava/lang/Object;)Z", fields))
        ));
        final ClassFile record = new ClassFile(
            69,
            "com/acme/Message",
            "java/lang/Record",
            0x0010,
            List.of(),
            fields,
            List.of(method),
            Optional.empty(),
            Optional.of(List.of(new RecordComponentInfo("value", "Lcom/acme/Leaf;"))),
            Path.of("com/acme/Message.class"),
            true
        );
        final ClassFile leaf = hierarchyClass("com/acme/Leaf", "com/acme/Cycle");
        final ClassFile cycle = hierarchyClass("com/acme/Cycle", "com/acme/Leaf");

        assertThat(new StaticVerifier().verify(
            Map.of(record.name(), record, leaf.name(), leaf, cycle.name(), cycle),
            List.of(new EntryPoint(record.name(), method.name(), method.descriptor()))
        )).extracting(Diagnostic::code).containsExactly("JAVAN030");
    }

    @Test
    void staticVerifierRejectsReachableJavacRecordObjectToStringMethod() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod("java/lang/Record", "toString", "()Ljava/lang/String;", true);

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN030");
    }

    @Test
    void staticVerifierWarnsForUnreachableObjectMethodsBootstrapOutsideRecords() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod("java/lang/Object", "toString", "()Ljava/lang/String;", false);

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN130");
    }

    @Test
    void staticVerifierWarnsForUnreachableObjectMethodsBootstrapOnNonObjectRecordMethod() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod("java/lang/Record", "describe", "()Ljava/lang/String;", false);

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN130");
    }

    @Test
    void staticVerifierWarnsForUnreachableRecordObjectMethodWithoutDynamicMetadata() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod(
            "java/lang/Record",
            "toString",
            "()Ljava/lang/String;",
            Optional.empty(),
            false
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN130");
    }

    @Test
    void staticVerifierWarnsForUnreachableRecordObjectMethodWithDifferentBootstrapOwner() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod(
            "java/lang/Record",
            "toString",
            "()Ljava/lang/String;",
            Optional.of(new DynamicRef("toString", "()Ljava/lang/String;", "other/Factory", "bootstrap", "()V", List.of())),
            false
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN130");
    }

    @Test
    void staticVerifierWarnsForUnreachableRecordObjectMethodWithDifferentBootstrapName() {
        final List<Diagnostic> diagnostics = verifyRecordObjectMethod(
            "java/lang/Record",
            "toString",
            "()Ljava/lang/String;",
            Optional.of(new DynamicRef(
                "toString",
                "()Ljava/lang/String;",
                "java/lang/runtime/ObjectMethods",
                "other",
                "()V",
                List.of("not-a-concat-recipe")
            )),
            false
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN130");
        assertThat(diagnostics.getFirst().reason())
            .contains("arguments=1")
            .doesNotContain("recipeLength", "constantPlaceholder");
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringLengthCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "length", "()I"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 182, "invokevirtual", new MethodRef("java/lang/String", "length", "()I")),
            instruction(2, 87, "pop"),
            instruction(3, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.length()I");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringCharAtCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "charAt", "(I)C"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 3, "iconst_0"),
            instruction(2, 182, "invokevirtual", new MethodRef("java/lang/String", "charAt", "(I)C")),
            instruction(3, 87, "pop"),
            instruction(4, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.charAt(I)C");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringSubstringStartCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "substring", "(I)Ljava/lang/String;"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 3, "iconst_0"),
            instruction(2, 182, "invokevirtual", new MethodRef("java/lang/String", "substring", "(I)Ljava/lang/String;")),
            instruction(3, 87, "pop"),
            instruction(4, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.substring(I)Ljava/lang/String;");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringSubstringRangeCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "substring", "(II)Ljava/lang/String;"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 3, "iconst_0"),
            instruction(2, 4, "iconst_1"),
            instruction(3, 182, "invokevirtual", new MethodRef("java/lang/String", "substring", "(II)Ljava/lang/String;")),
            instruction(4, 87, "pop"),
            instruction(5, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.substring(II)Ljava/lang/String;");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringIndexOfCharCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "indexOf", "(I)I"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 3, "iconst_0"),
            instruction(2, 182, "invokevirtual", new MethodRef("java/lang/String", "indexOf", "(I)I")),
            instruction(3, 87, "pop"),
            instruction(4, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.indexOf(I)I");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringIndexOfCharFromIndexCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "indexOf", "(II)I"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 3, "iconst_0"),
            instruction(2, 4, "iconst_1"),
            instruction(3, 182, "invokevirtual", new MethodRef("java/lang/String", "indexOf", "(II)I")),
            instruction(4, 87, "pop"),
            instruction(5, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.indexOf(II)I");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringIndexOfSubstringCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "indexOf", "(Ljava/lang/String;)I"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            stringInstruction(1, "a"),
            instruction(2, 182, "invokevirtual", new MethodRef("java/lang/String", "indexOf", "(Ljava/lang/String;)I")),
            instruction(3, 87, "pop"),
            instruction(4, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.indexOf(Ljava/lang/String;)I");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringIndexOfSubstringFromIndexCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "indexOf", "(Ljava/lang/String;I)I"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            stringInstruction(1, "a"),
            instruction(2, 3, "iconst_0"),
            instruction(3, 182, "invokevirtual", new MethodRef("java/lang/String", "indexOf", "(Ljava/lang/String;I)I")),
            instruction(4, 87, "pop"),
            instruction(5, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.indexOf(Ljava/lang/String;I)I");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringLastIndexOfCall() {
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            new MethodRef("java/lang/String", "lastIndexOf", "(I)I"),
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 3, "iconst_0"),
            instruction(2, 182, "invokevirtual", new MethodRef("java/lang/String", "lastIndexOf", "(I)I")),
            instruction(3, 87, "pop"),
            instruction(4, 177, "return")
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN046");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/String.lastIndexOf(I)I");
        });
    }

    @Test
    void staticVerifierRejectsReachableNonAsciiStringLocaleLowerCaseCall() {
        final MethodRef target = new MethodRef(
            "java/lang/String",
            "toLowerCase",
            "(Ljava/util/Locale;)Ljava/lang/String;"
        );
        final List<Diagnostic> diagnostics = verifyStringSemanticMethod(
            target,
            true,
            stringInstruction(0, "cafe\u00e9"),
            instruction(1, 178, "getstatic", new FieldRef("java/util/Locale", "ROOT", "Ljava/util/Locale;")),
            instruction(2, 182, "invokevirtual", target),
            instruction(3, 87, "pop"),
            instruction(4, 177, "return")
        );

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN046");
    }

    @Test
    void staticVerifierRejectsUnsupportedExceptionHandlerShapes() {
        assertThat(verifyExceptionTable(List.of(
            new Instruction(0, 187, "new", new byte[0], Optional.empty(), Optional.empty(), Optional.of("java/lang/IllegalStateException"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
            new Instruction(1, 183, "invokespecial", new byte[0], Optional.of(new MethodRef("java/lang/IllegalStateException", "<init>", "()V")), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
            new Instruction(2, 191, "athrow", new byte[0], Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())
        ), new CodeException(0, 3, 3, Optional.of("java/lang/Throwable")))).isEmpty();
        assertThat(verifyExceptionTable(List.of(
            new Instruction(0, 187, "new", new byte[0], Optional.empty(), Optional.empty(), Optional.of("java/lang/AssertionError"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
            new Instruction(1, 183, "invokespecial", new byte[0], Optional.of(new MethodRef("java/lang/AssertionError", "<init>", "()V")), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
            new Instruction(2, 191, "athrow", new byte[0], Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())
        ), new CodeException(0, 3, 3, Optional.of("java/lang/AssertionError")))).isEmpty();

        final List<Instruction> explicitThrow = List.of(
            new Instruction(0, 187, "new", new byte[0], Optional.empty(), Optional.empty(), Optional.of("java/lang/IllegalStateException"), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
            new Instruction(1, 183, "invokespecial", new byte[0], Optional.of(new MethodRef("java/lang/IllegalStateException", "<init>", "()V")), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
            new Instruction(2, 191, "athrow", new byte[0], Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())
        );
        final List<List<Diagnostic>> rejected = List.of(
            verifyExceptionTable(explicitThrow, new CodeException(0, 3, 3, Optional.of("java/lang/String"))),
            verifyExceptionTable(List.of(
                new Instruction(0, 183, "invokespecial", new byte[0], Optional.of(new MethodRef("java/lang/Object", "<init>", "()V")), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
                new Instruction(1, 191, "athrow", new byte[0], Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())
            ), new CodeException(0, 2, 2, Optional.of("java/lang/IllegalStateException"))),
            verifyExceptionTable(List.of(
                new Instruction(0, 182, "invokevirtual", new byte[0], Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()),
                new Instruction(1, 191, "athrow", new byte[0], Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty())
            ), new CodeException(0, 2, 2, Optional.of("java/lang/IllegalStateException")))
        );

        for (final List<Diagnostic> diagnostics : rejected) {
            assertThat(diagnostics).hasSize(1);
            assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
        }
    }

    @Test
    void staticVerifierRejectsBoundedBranchIntoHandlerBody() {
        final ClassFile helper = exceptionThrowingHelper();
        final List<Diagnostic> diagnostics = verifyExceptionTable(
            Map.of(helper.name(), helper),
            List.of(
                instruction(0, 184, "invokestatic", new MethodRef(helper.name(), "fail", "()V")),
                instructionOperands(2, 167, "goto", 0, 4),
                instruction(5, 75, "astore_0"),
                instruction(6, 0, "nop"),
                instruction(7, 177, "return"),
                instruction(8, 184, "invokestatic", new MethodRef(helper.name(), "fail", "()V")),
                instructionOperands(10, 167, "goto", 0, 6),
                instruction(13, 75, "astore_0"),
                instruction(14, 177, "return"),
                instruction(16, 177, "return")
            ),
            List.of(
                new CodeException(0, 2, 5, Optional.of("java/lang/IllegalStateException")),
                new CodeException(8, 10, 13, Optional.of("java/lang/IllegalStateException"))
            )
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsUnresolvedInterfaceCallInBoundedRange() {
        final ClassFile helper = exceptionThrowingHelper();
        final ClassFile action = new ClassFile(
            69,
            "com/acme/Action",
            "java/lang/Object",
            0x0601,
            List.of(),
            List.of(),
            List.of(new MethodInfo(0x0401, "run", "()V", Optional.empty())),
            Path.of("Action.class"),
            true
        );
        final List<Diagnostic> diagnostics = verifyExceptionTable(
            Map.of(helper.name(), helper, action.name(), action),
            List.of(
                instruction(0, 185, "invokeinterface", new MethodRef(action.name(), "run", "()V")),
                instruction(1, 184, "invokestatic", new MethodRef(helper.name(), "fail", "()V")),
                instructionOperands(2, 167, "goto", 0, 6),
                instruction(5, 75, "astore_0"),
                instruction(6, 177, "return"),
                instruction(8, 185, "invokeinterface", new MethodRef(action.name(), "run", "()V")),
                instruction(9, 184, "invokestatic", new MethodRef(helper.name(), "fail", "()V")),
                instructionOperands(10, 167, "goto", 0, 6),
                instruction(13, 75, "astore_0"),
                instruction(14, 177, "return"),
                instruction(16, 177, "return")
            ),
            List.of(
                new CodeException(0, 2, 5, Optional.of("java/lang/IllegalStateException")),
                new CodeException(8, 10, 13, Optional.of("java/lang/IllegalStateException"))
            )
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsUnknownAthrowInBoundedRange() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(
            List.of(
                instruction(0, 42, "aload_0"),
                classInstruction(1, 192, "checkcast", "com/acme/Main"),
                instruction(2, 191, "athrow"),
                instructionOperands(3, 167, "goto", 0, 6),
                instruction(6, 75, "astore_0"),
                instruction(7, 177, "return"),
                instruction(9, 42, "aload_0"),
                classInstruction(10, 192, "checkcast", "com/acme/Main"),
                instruction(11, 191, "athrow"),
                instructionOperands(12, 167, "goto", 0, 6),
                instruction(15, 75, "astore_0"),
                instruction(16, 177, "return"),
                instruction(18, 177, "return")
            ),
            List.of(
                new CodeException(0, 3, 6, Optional.of("java/lang/IllegalStateException")),
                new CodeException(9, 12, 15, Optional.of("java/lang/IllegalStateException"))
            )
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsExplicitThrowRangeWithFinallyRethrowHandler() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(7, 18, "ldc"),
            instruction(8, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(9, 42, "aload_0"),
            instruction(10, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsTypedCatchWrappingFinallyRethrowHandler() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(3, 89, "dup"),
            instruction(4, 18, "ldc"),
            instruction(6, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(9, 191, "athrow"),
            instruction(10, 76, "astore_1"),
            instruction(11, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(14, 18, "ldc"),
            instruction(16, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(19, 43, "aload_1"),
            instruction(20, 191, "athrow"),
            instruction(21, 76, "astore_1"),
            instruction(22, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(25, 43, "aload_1"),
            instruction(26, 182, "invokevirtual", new MethodRef("java/lang/IllegalStateException", "getMessage", "()Ljava/lang/String;")),
            instruction(29, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(32, 177, "return")
        ), List.of(
            new CodeException(0, 11, 10, Optional.empty()),
            new CodeException(0, 21, 21, Optional.of("java/lang/IllegalStateException"))
        ));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsTypedCatchWrappingAliasedFinallyRethrowHandler() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(3, 89, "dup"),
            instruction(4, 18, "ldc"),
            instruction(6, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(9, 191, "athrow"),
            instruction(10, 76, "astore_1"),
            instruction(11, 43, "aload_1"),
            instruction(12, 77, "astore_2"),
            instruction(13, 184, "invokestatic", new MethodRef("java/lang/Thread", "yield", "()V")),
            instruction(16, 44, "aload_2"),
            instruction(17, 191, "athrow"),
            instruction(18, 76, "astore_1"),
            instruction(19, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(22, 43, "aload_1"),
            instruction(23, 182, "invokevirtual", new MethodRef("java/lang/IllegalStateException", "getMessage", "()Ljava/lang/String;")),
            instruction(26, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(29, 177, "return")
        ), List.of(
            new CodeException(0, 11, 10, Optional.empty()),
            new CodeException(0, 18, 18, Optional.of("java/lang/IllegalStateException"))
        ));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsCatchAllReturnBeforeUnreachableRethrow() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 177, "return"),
            instruction(7, 42, "aload_0"),
            instruction(8, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsCatchAllWithGotoToRethrow() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instructionOperands(6, 167, "goto", 0, 3),
            instruction(7, 42, "aload_0"),
            instruction(8, 191, "athrow"),
            instruction(9, 42, "aload_0"),
            instruction(10, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsCatchAllWithNullBranchBeforeRethrow() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 42, "aload_0"),
            instructionOperands(7, 198, "ifnull", 0, 2),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsCatchAllThatCastsBeforeRethrow() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/AssertionError"),
            instruction(1, 89, "dup"),
            instruction(2, 183, "invokespecial", new MethodRef("java/lang/AssertionError", "<init>", "()V")),
            instruction(3, 191, "athrow"),
            instruction(4, 75, "astore_0"),
            instruction(5, 42, "aload_0"),
            classInstruction(6, 192, "checkcast", "java/lang/RuntimeException"),
            instruction(7, 191, "athrow")
        ), new CodeException(0, 4, 4, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsCatchAllWithExcessiveSwitchFanout() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 177, "return"),
            instruction(1, 75, "astore_0"),
            instruction(2, 3, "iconst_0"),
            tableSwitchInstruction(3, 8_193, 4),
            instruction(4, 42, "aload_0"),
            instruction(5, 191, "athrow")
        ), new CodeException(0, 1, 1, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsCatchAllDupWithoutThrowableOnStack() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 89, "dup"),
            instruction(7, 42, "aload_0"),
            instruction(8, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsCatchAllWithWideGoto() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instructionOperands(6, 200, "goto_w", 0, 0, 0, 3),
            instruction(9, 42, "aload_0"),
            instruction(10, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsCatchAllWithInvalidGotoTarget() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instructionOperands(6, 167, "goto", 0, 100)
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsCatchAllWithInvalidConditionalTarget() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 3, "iconst_0"),
            instructionOperands(7, 153, "ifeq", 0, 100),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsCatchAllWithTableSwitchPathsRethrowing() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 3, "iconst_0"),
            tableSwitchInstruction(7, 1, 8),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsCatchAllWithInvalidTableSwitchDefault() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 3, "iconst_0"),
            tableSwitchInstruction(7, 1, 100, 8),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsCatchAllWithInvalidTableSwitchCase() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 3, "iconst_0"),
            tableSwitchInstruction(7, 1, 8, 100),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsNonTerminatingCatchAllLoop() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instructionOperands(6, 167, "goto", 0, 0)
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsCatchAllWithOneRethrowPerConditionalPath() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 3, "iconst_0"),
            instructionOperands(7, 153, "ifeq", 0, 3),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow"),
            instruction(10, 42, "aload_0"),
            instruction(11, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsCatchAllWithIfNonNullPathsRethrowing() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 1, "aconst_null"),
            instructionOperands(7, 199, "ifnonnull", 0, 3),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow"),
            instruction(10, 42, "aload_0"),
            instruction(11, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsCatchAllExceedingThrowableAliasBudget() {
        final List<Instruction> instructions = new java.util.ArrayList<>(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0")
        ));
        int offset = 6;
        for (int local = 1; local <= 128; local++) {
            instructions.add(instruction(offset, 42, "aload_0"));
            offset++;
            instructions.add(instructionOperands(offset, 58, "astore", local));
            offset++;
        }
        instructions.add(instruction(offset, 42, "aload_0"));
        instructions.add(instruction(offset + 1, 191, "athrow"));

        final List<Diagnostic> diagnostics = verifyExceptionTable(
            List.copyOf(instructions),
            new CodeException(0, 5, 5, Optional.empty())
        );

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsCatchAllAfterCaughtThrowableIsOverwrittenWithNull() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instructionOperands(5, 58, "astore", 0),
            instruction(6, 1, "aconst_null"),
            instruction(7, 89, "dup"),
            instructionOperands(8, 58, "astore", 0),
            instructionOperands(9, 25, "aload", 0),
            instruction(10, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsCatchAllRethrowAfterSameLocalAssignment() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 42, "aload_0"),
            instruction(7, 75, "astore_0"),
            instruction(8, 42, "aload_0"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsCatchAllRethrowThroughLowerLocalAlias() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 77, "astore_2"),
            instruction(6, 44, "aload_2"),
            instruction(7, 76, "astore_1"),
            instruction(8, 43, "aload_1"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.empty()));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsProtectedCallToGeneratedNonThrowingPrimitiveHelper() {
        final ClassFile helper = classWithMethods(
            "com/acme/Helper",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "value",
                "()I",
                instruction(0, 0, "nop"),
                instruction(1, 1, "aconst_null"),
                instruction(2, 87, "pop"),
                instruction(3, 3, "iconst_0"),
                instruction(4, 59, "istore_0"),
                instruction(5, 26, "iload_0"),
                instruction(6, 116, "ineg"),
                instruction(7, 172, "ireturn")
            )
        );
        final List<Diagnostic> diagnostics = verifyExceptionTable(
            Map.of(helper.name(), helper),
            List.of(
                instruction(0, 184, "invokestatic", new MethodRef("com/acme/Helper", "value", "()I")),
                instruction(3, 75, "astore_0")
            ),
            new CodeException(0, 3, 3, Optional.of("java/lang/IllegalStateException"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsEntryAnchoredLongNegation() {
        final MethodInfo method = entryAnchoredLongNegationMethod(new MethodRef(
            "java/lang/Long",
            "parseLong",
            "(Ljava/lang/String;)J"
        ));
        final ClassFile classFile = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            method
        );
        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(classFile.name(), classFile),
            List.of(new EntryPoint(classFile.name(), method.name(), method.descriptor()))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsEntryAnchoredLongNegationOfInt() {
        final MethodInfo method = entryAnchoredLongNegationMethod(new MethodRef(
            "java/lang/Integer",
            "parseInt",
            "(Ljava/lang/String;)I"
        ));
        final ClassFile classFile = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            method
        );
        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(classFile.name(), classFile),
            List.of(new EntryPoint(classFile.name(), method.name(), method.descriptor()))
        );

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsProtectedCallToGeneratedArrayReadHelper() {
        final List<Diagnostic> diagnostics = verifyProtectedGeneratedHelper(
            "()I",
            instruction(0, 46, "iaload"),
            instruction(1, 172, "ireturn")
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsProtectedCallToGeneratedArrayWriteHelper() {
        final List<Diagnostic> diagnostics = verifyProtectedGeneratedHelper(
            "()V",
            instruction(0, 79, "iastore"),
            instruction(1, 177, "return")
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsProtectedCallToGeneratedIntegerDivisionHelper() {
        final List<Diagnostic> diagnostics = verifyProtectedGeneratedHelper(
            "()I",
            instruction(0, 108, "idiv"),
            instruction(1, 172, "ireturn")
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsProtectedCallToGeneratedAllocationHelper() {
        final List<Diagnostic> diagnostics = verifyProtectedGeneratedHelper(
            "()Ljava/lang/Object;",
            classInstruction(0, 187, "new", "java/lang/Object"),
            instruction(1, 176, "areturn")
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsExplicitThrowRangeWithInstructionBeforeProtectedRange() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 0, "nop"),
            classInstruction(1, 187, "new", "java/lang/IllegalStateException"),
            instruction(2, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "()V")),
            instruction(3, 191, "athrow")
        ), new CodeException(1, 4, 4, Optional.of("java/lang/IllegalStateException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsExplicitThrowRangeWithNop() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(explicitThrowInstructions(instruction(1, 0, "nop")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsExplicitThrowRangeWithLdcW() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(explicitThrowInstructions(instruction(1, 19, "ldc_w")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsExplicitThrowRangeWithLdc2W() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(explicitThrowInstructions(instruction(1, 20, "ldc2_w")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsInterruptedSleepHandlerShape() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(3, 18, "ldc"),
            instruction(4, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedSleepHandlerCaughtAsException() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/Exception")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedSleepHandlerWithLongLoad() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 30, "lload_0"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedSleepHandlerWithLongConstOpcode() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 10, "lconst_1"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedJoinHandlerShape() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(3, 18, "ldc"),
            instruction(4, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedJoinHandlerWithCurrentThreadAndBooleanPrintln() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "()V")),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
            instruction(3, 182, "invokevirtual", new MethodRef("java/lang/Thread", "isInterrupted", "()Z")),
            instruction(4, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(5, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Z)V")),
            instruction(6, 75, "astore_0")
        ), new CodeException(0, 6, 6, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedObjectWaitHandlerShape() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Object", "wait", "()V")),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN076");
    }

    @Test
    void staticVerifierAcceptsInterruptedTimedObjectWaitHandlerShape() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 182, "invokevirtual", new MethodRef("java/lang/Object", "wait", "(J)V")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN076");
    }

    @Test
    void staticVerifierAcceptsInterruptedHandlerWithSystemErr() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "err", "Ljava/io/PrintStream;")),
            instruction(3, 18, "ldc"),
            instruction(4, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedHandlerWithObjectPrintln() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(3, 42, "aload_0"),
            instruction(4, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/Object;)V")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedHandlerWithLongPrintln() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(3, 10, "lconst_1"),
            instruction(4, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(J)V")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierAcceptsInterruptedHandlerWithIntPrintln() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(3, 4, "iconst_1"),
            instruction(4, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(I)V")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN178");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithoutWaitCall() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(1, 18, "ldc"),
            instruction(2, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(Ljava/lang/String;)V")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsReachableNotifyAllAsSynchronization() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/lang/Object"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/lang/Object", "<init>", "()V")),
                        instruction(3, 182, "invokevirtual", new MethodRef("java/lang/Object", "notifyAll", "()V")),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN076");
            assertThat(diagnostic.subject()).isEqualTo("Object.notifyAll()");
        });
    }

    @Test
    void staticVerifierAcceptsUnreachableThreadLocalConstructor() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/lang/ThreadLocal"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/lang/ThreadLocal", "<init>", "()V")),
                        instruction(3, 87, "pop"),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(main.name(), main), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsUnreachableInheritableThreadLocalConstructor() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/lang/InheritableThreadLocal"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/lang/InheritableThreadLocal", "<init>", "()V")),
                        instruction(3, 87, "pop"),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(main.name(), main), List.of());

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierWarnsAboutUnreachableUnsupportedThreadLocalGetDescriptor() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/lang/ThreadLocal"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/lang/ThreadLocal", "<init>", "()V")),
                        instruction(3, 182, "invokevirtual", new MethodRef("java/lang/ThreadLocal", "get", "()I")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(main.name(), main), List.of());

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN177");
            assertThat(diagnostic.subject()).isEqualTo("java/lang/ThreadLocal.get()I");
        });
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderStartViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 43, "aload_1"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderNameStart() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualStartViaStaticBuilderHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                classInstruction(1, 187, "new", "com/acme/Task"),
                instruction(2, 89, "dup"),
                instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(5, 87, "pop"),
                instruction(6, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "builder",
                "()Ljava/lang/Thread$Builder$OfVirtual;",
                Optional.of(new CodeAttribute(
                    2,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"), new EntryPoint(main.name(), "builder", "()Ljava/lang/Thread$Builder$OfVirtual;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryViaStaticHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 184, "invokestatic", new MethodRef("com/acme/Main", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                classInstruction(1, 187, "new", "com/acme/Task"),
                instruction(2, 89, "dup"),
                instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(5, 87, "pop"),
                instruction(6, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "factory",
                "()Ljava/util/concurrent/ThreadFactory;",
                Optional.of(new CodeAttribute(
                    2,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(
                new EntryPoint(main.name(), "main", "()V"),
                new EntryPoint(main.name(), "factory", "()Ljava/util/concurrent/ThreadFactory;")
            )
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualStartViaInheritanceStaticBuilderHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 3, "iconst_0"),
                instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                classInstruction(2, 187, "new", "com/acme/Task"),
                instruction(3, 89, "dup"),
                instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(6, 87, "pop"),
                instruction(7, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "builder",
                "(Z)Ljava/lang/Thread$Builder$OfVirtual;",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 26, "iload_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"), new EntryPoint(main.name(), "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualStartViaBipushInheritanceStaticBuilderHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 4, "iconst_1"),
                instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                classInstruction(2, 187, "new", "com/acme/Task"),
                instruction(3, 89, "dup"),
                instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(6, 87, "pop"),
                instruction(7, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "builder",
                "(Z)Ljava/lang/Thread$Builder$OfVirtual;",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instructionOperands(1, 16, "bipush", 1),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"), new EntryPoint(main.name(), "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryViaInheritanceStaticHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 3, "iconst_0"),
                instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "factory", "(Z)Ljava/util/concurrent/ThreadFactory;")),
                classInstruction(2, 187, "new", "com/acme/Task"),
                instruction(3, 89, "dup"),
                instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(6, 87, "pop"),
                instruction(7, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "factory",
                "(Z)Ljava/util/concurrent/ThreadFactory;",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 26, "iload_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(4, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(
                new EntryPoint(main.name(), "main", "()V"),
                new EntryPoint(main.name(), "factory", "(Z)Ljava/util/concurrent/ThreadFactory;")
            )
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualStartViaIntParameterizedInheritanceHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 3, "iconst_0"),
                instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "(I)Ljava/lang/Thread$Builder$OfVirtual;")),
                classInstruction(2, 187, "new", "com/acme/Task"),
                instruction(3, 89, "dup"),
                instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(6, 87, "pop"),
                instruction(7, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "builder",
                "(I)Ljava/lang/Thread$Builder$OfVirtual;",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 26, "iload_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"), new EntryPoint(main.name(), "builder", "(I)Ljava/lang/Thread$Builder$OfVirtual;"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.inheritInheritableThreadLocals(boolean)"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.start(Runnable)")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualStartViaNonBooleanLdcInheritanceHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 3, "iconst_0"),
                instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                classInstruction(2, 187, "new", "com/acme/Task"),
                instruction(3, 89, "dup"),
                instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(6, 87, "pop"),
                instruction(7, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "builder",
                "(Z)Ljava/lang/Thread$Builder$OfVirtual;",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        intInstruction(1, 18, "ldc", 2),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"), new EntryPoint(main.name(), "builder", "(Z)Ljava/lang/Thread$Builder$OfVirtual;"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.inheritInheritableThreadLocals(boolean)"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.start(Runnable)")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryViaIntParameterizedInheritanceHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 3, "iconst_0"),
                instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "factory", "(I)Ljava/util/concurrent/ThreadFactory;")),
                classInstruction(2, 187, "new", "com/acme/Task"),
                instruction(3, 89, "dup"),
                instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(6, 87, "pop"),
                instruction(7, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "factory",
                "(I)Ljava/util/concurrent/ThreadFactory;",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 26, "iload_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "inheritInheritableThreadLocals", "(Z)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(4, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(
                new EntryPoint(main.name(), "main", "()V"),
                new EntryPoint(main.name(), "factory", "(I)Ljava/util/concurrent/ThreadFactory;")
            )
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.inheritInheritableThreadLocals(boolean)"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderNameStartViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 43, "aload_1"),
                        classInstruction(5, 187, "new", "com/acme/Task"),
                        instruction(6, 89, "dup"),
                        instruction(7, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(9, 87, "pop"),
                        instruction(10, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderNameCounterStart() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 10, "lconst_1"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;J)Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableGenericThreadBuilderNameCounterStartViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 10, "lconst_1"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "name", "(Ljava/lang/String;J)Ljava/lang/Thread$Builder;")),
                        instruction(4, 76, "astore_1"),
                        instruction(5, 43, "aload_1"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(10, 87, "pop"),
                        instruction(11, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualDiscardedNameMutationStartViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 43, "aload_1"),
                        instruction(3, 18, "ldc"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 43, "aload_1"),
                        classInstruction(7, 187, "new", "com/acme/Task"),
                        instruction(8, 89, "dup"),
                        instruction(9, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(10, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(11, 87, "pop"),
                        instruction(12, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualDiscardedNameCounterMutationUnstartedViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 43, "aload_1"),
                        instruction(3, 18, "ldc"),
                        instruction(4, 10, "lconst_1"),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;J)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(6, 87, "pop"),
                        instruction(7, 43, "aload_1"),
                        classInstruction(8, 187, "new", "com/acme/Task"),
                        instruction(9, 89, "dup"),
                        instruction(10, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(11, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(12, 87, "pop"),
                        instruction(13, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderUnstarted() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderUnstartedViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 43, "aload_1"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderNameUnstartedViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 43, "aload_1"),
                        classInstruction(5, 187, "new", "com/acme/Task"),
                        instruction(6, 89, "dup"),
                        instruction(7, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(9, 87, "pop"),
                        instruction(10, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderStartViaLocalAliasSlotZero() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderStartViaLocalAliasSlotTwo() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 77, "astore_2"),
                        instruction(2, 44, "aload_2"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderStartViaLocalAliasSlotThree() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    4,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 78, "astore_3"),
                        instruction(2, 45, "aload_3"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderStartViaGenericLocalAliasSlot() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    6,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instructionOperands(1, 58, "astore", 5),
                        instructionOperands(2, 25, "aload", 5),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableGenericThreadBuilderStartViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 43, "aload_1"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableGenericThreadBuilderFactoryNewThreadViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 43, "aload_1"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThread() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 87, "pop"),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualNamedFactoryNewThread() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThreadViaWideLocalAliasSlot() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    6,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instructionOperands(2, 58, "astore", 5),
                        instructionOperands(3, 25, "aload", 5),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThreadViaLocalAliasSlotZero() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThreadViaLocalAliasSlotTwo() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 77, "astore_2"),
                        instruction(3, 44, "aload_2"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualNamedFactoryNewThreadViaLocalAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(4, 76, "astore_1"),
                        instruction(5, 43, "aload_1"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(10, 87, "pop"),
                        instruction(11, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThreadViaLocalAliasSlotThree() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    4,
                    4,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 78, "astore_3"),
                        instruction(3, 45, "aload_3"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThreadViaGenericLocalAliasSlot() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    5,
                    5,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instructionOperands(2, 58, "astore", 4),
                        instructionOperands(4, 25, "aload", 4),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(10, 87, "pop"),
                        instruction(11, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableGenericThreadBuilderStartParameter() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Thread$Builder;Ljava/lang/Runnable;)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 43, "aload_1"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(3, 87, "pop"),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Thread$Builder;Ljava/lang/Runnable;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN077", "Thread.Builder.start(Runnable)"));
    }

    @Test
    void staticVerifierRejectsReachableGenericThreadBuilderUnstartedParameter() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Thread$Builder;Ljava/lang/Runnable;)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 43, "aload_1"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(3, 87, "pop"),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Thread$Builder;Ljava/lang/Runnable;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN077", "Thread.Builder.unstarted(Runnable)"));
    }

    @Test
    void staticVerifierRejectsReachableGenericThreadBuilderNameParameter() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Thread$Builder;)V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder;")),
                        instruction(3, 87, "pop"),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Thread$Builder;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN077", "Thread.Builder.name(...)"));
    }

    @Test
    void staticVerifierRejectsReachableGenericThreadBuilderFactoryParameter() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Thread$Builder;)V",
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 87, "pop"),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Thread$Builder;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN077", "Thread.Builder.factory()"));
    }

    @Test
    void staticVerifierRejectsReachableGenericThreadBuilderInheritInheritableThreadLocalsParameter() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Thread$Builder$OfVirtual;)V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 3, "iconst_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef(
                            "java/lang/Thread$Builder$OfVirtual",
                            "inheritInheritableThreadLocals",
                            "(Z)Ljava/lang/Thread$Builder$OfVirtual;"
                        )),
                        instruction(3, 87, "pop"),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Thread$Builder$OfVirtual;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN077", "Thread.Builder.OfVirtual.inheritInheritableThreadLocals(boolean)"));
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderDisableInheritanceStart() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 3, "iconst_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef(
                            "java/lang/Thread$Builder$OfVirtual",
                            "inheritInheritableThreadLocals",
                            "(Z)Ljava/lang/Thread$Builder$OfVirtual;"
                        )),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryAliasSlotMismatch() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 76, "astore_1"),
                        instruction(3, 44, "aload_2"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualStartWithPrebuiltRunnableAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Task"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(5, 43, "aload_1"),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualUnstartedWithPrebuiltRunnableAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Task"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(5, 43, "aload_1"),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThreadWithPrebuiltRunnableAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Task"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(6, 43, "aload_1"),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualStartWithNestedRunnableAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Task"),
                        instruction(1, 89, "dup"),
                        instruction(2, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(3, 76, "astore_1"),
                        instruction(4, 43, "aload_1"),
                        instruction(5, 77, "astore_2"),
                        instruction(6, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(7, 44, "aload_2"),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(9, 87, "pop"),
                        instruction(10, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableDiscardedThreadOfVirtualBuilderExpression() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                instruction(1, 87, "pop"),
                instruction(2, 177, "return")
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableDiscardedThreadOfVirtualNamedBuilderExpression() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                instruction(1, 18, "ldc"),
                instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                instruction(3, 87, "pop"),
                instruction(4, 177, "return")
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableDiscardedThreadOfVirtualFactoryExpression() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                instruction(2, 87, "pop"),
                instruction(3, 177, "return")
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualStartThroughObjectAliasCheckcast() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 192, "checkcast", "java/lang/Thread$Builder$OfVirtual"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualFactoryNewThreadThroughObjectAliasCheckcast() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        classInstruction(4, 192, "checkcast", "java/util/concurrent/ThreadFactory"),
                        classInstruction(5, 187, "new", "com/acme/Task"),
                        instruction(6, 89, "dup"),
                        instruction(7, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(9, 87, "pop"),
                        instruction(10, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorFromObjectAliasCheckcast() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        classInstruction(4, 192, "checkcast", "java/util/concurrent/ThreadFactory"),
                        instruction(5, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newThreadPerTaskExecutor", "(Ljava/util/concurrent/ThreadFactory;)Ljava/util/concurrent/ExecutorService;")),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        classInstruction(8, 187, "new", "com/acme/Task"),
                        instruction(9, 89, "dup"),
                        instruction(10, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(11, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "execute", "(Ljava/lang/Runnable;)V")),
                        instruction(12, 43, "aload_1"),
                        instruction(13, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdown", "()V")),
                        instruction(14, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualStartThroughObjectAliasCheckcastWithNonLoadReceiver() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 87, "pop"),
                        instruction(2, 3, "iconst_0"),
                        classInstruction(3, 192, "checkcast", "java/lang/Thread$Builder$OfVirtual"),
                        classInstruction(4, 187, "new", "com/acme/Task"),
                        instruction(5, 89, "dup"),
                        instruction(6, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(8, 87, "pop"),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN077");
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryNewThreadWithRunnableParameter() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Runnable;)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Runnable;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryNewThreadWithRunnableParameterAlias() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Runnable;)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(4, 43, "aload_1"),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 87, "pop"),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Runnable;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualStartViaParameterizedBuilderHelper() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "main",
                "()V",
                instruction(0, 18, "ldc"),
                instruction(1, 184, "invokestatic", new MethodRef("com/acme/Main", "builder", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                classInstruction(2, 187, "new", "com/acme/Task"),
                instruction(3, 89, "dup"),
                instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                instruction(5, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                instruction(6, 87, "pop"),
                instruction(7, 177, "return")
            ),
            new MethodInfo(
                0x0008,
                "builder",
                "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 42, "aload_0"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 176, "areturn")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(
                new EntryPoint(main.name(), "main", "()V"),
                new EntryPoint(main.name(), "builder", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")
            )
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualStartWithRunnableParameterAlias() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "(Ljava/lang/Runnable;)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 43, "aload_1"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "(Ljava/lang/Runnable;)V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.start(Runnable)")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryNewThreadWithoutDup() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(2, 187, "new", "com/acme/Task"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualNamedFactoryAliasSlotMismatch() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 18, "ldc"),
                        instruction(2, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "name", "(Ljava/lang/String;)Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(4, 76, "astore_1"),
                        instruction(5, 44, "aload_2"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(10, 87, "pop"),
                        instruction(11, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.name(...)"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryReceiverWithoutStore() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 43, "aload_1"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryReceiverWithoutLoad() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 3, "iconst_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryNewWithoutClassMetadata() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 187, "new"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 87, "pop"),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualFactoryThreadSubclassTask() {
        final ClassFile task = classWithMethods(
            "com/acme/WorkerThread",
            "java/lang/Thread",
            0,
            List.of(),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        classInstruction(2, 187, "new", "com/acme/WorkerThread"),
                        instruction(3, 89, "dup"),
                        instruction(4, 183, "invokespecial", new MethodRef("com/acme/WorkerThread", "<init>", "()V")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "newThread", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(6, 87, "pop"),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.factory()")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualBuilderAliasSlotMismatch() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 44, "aload_2"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.start(Runnable)")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualBuilderUnstartedAliasSlotMismatch() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 76, "astore_1"),
                        instruction(2, 44, "aload_2"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "unstarted", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.unstarted(Runnable)")
            );
    }

    @Test
    void staticVerifierRejectsReachableThreadOfVirtualBuilderThreadSubclassTask() {
        final ClassFile task = classWithMethods(
            "com/acme/WorkerThread",
            "java/lang/Thread",
            0,
            List.of(),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        classInstruction(1, 187, "new", "com/acme/WorkerThread"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/WorkerThread", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "start", "(Ljava/lang/Runnable;)Ljava/lang/Thread;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactlyInAnyOrder(
                tuple("JAVAN077", "Thread.ofVirtual()"),
                tuple("JAVAN077", "Thread.Builder.OfVirtual.start(Runnable)")
            );
    }

    @Test
    void reachabilityTracksVirtualThreadExecutorExecuteTask() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "execute", "(Ljava/lang/Runnable;)V")),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
        assertThat(graph.callEdges()).contains(new CallEdge(
            new EntryPoint(main.name(), "main", "()V"),
            new EntryPoint(task.name(), "run", "()V"),
            CallEdge.Kind.THREAD_START_TASK
        ));
    }

    @Test
    void reachabilityTracksVirtualThreadExecutorSubmitTask() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "submit", "(Ljava/lang/Runnable;)Ljava/util/concurrent/Future;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
        assertThat(graph.callEdges()).contains(new CallEdge(
            new EntryPoint(main.name(), "main", "()V"),
            new EntryPoint(task.name(), "run", "()V"),
            CallEdge.Kind.THREAD_START_TASK
        ));
    }

    @Test
    void reachabilityTracksScheduledThreadPoolExecutorScheduleTask() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    5,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 9, "lconst_0"),
                        instruction(10, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "MILLISECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(11, 182, "invokevirtual", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "schedule", "(Ljava/lang/Runnable;JLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(12, 87, "pop"),
                        instruction(13, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
        assertThat(graph.callEdges()).contains(new CallEdge(
            new EntryPoint(main.name(), "main", "()V"),
            new EntryPoint(task.name(), "run", "()V"),
            CallEdge.Kind.THREAD_START_TASK
        ));
    }

    @Test
    void reachabilityTracksInheritedScheduledThreadPoolExecutorScheduleOnApplicationSubclass() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile scheduler = classWithMethods(
            "com/acme/Scheduler",
            "java/util/concurrent/ScheduledThreadPoolExecutor",
            0,
            List.of(),
            new MethodInfo(
                0,
                "<init>",
                "(I)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 27, "iload_1"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    5,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Scheduler"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Scheduler", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 9, "lconst_0"),
                        instruction(10, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "MILLISECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(11, 182, "invokevirtual", new MethodRef("com/acme/Scheduler", "schedule", "(Ljava/lang/Runnable;JLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(12, 87, "pop"),
                        instruction(13, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, scheduler.name(), scheduler, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
        assertThat(graph.callEdges()).contains(new CallEdge(
            new EntryPoint(main.name(), "main", "()V"),
            new EntryPoint(task.name(), "run", "()V"),
            CallEdge.Kind.THREAD_START_TASK
        ));
    }

    @Test
    void reachabilityTracksInheritedScheduledThreadPoolExecutorScheduleAtFixedRateOnApplicationSubclass() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile scheduler = classWithMethods(
            "com/acme/Scheduler",
            "java/util/concurrent/ScheduledThreadPoolExecutor",
            0,
            List.of(),
            new MethodInfo(
                0,
                "<init>",
                "(I)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 27, "iload_1"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    8,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Scheduler"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Scheduler", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 9, "lconst_0"),
                        instruction(10, 10, "lconst_1"),
                        instruction(11, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "MILLISECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(12, 182, "invokevirtual", new MethodRef("com/acme/Scheduler", "scheduleAtFixedRate", "(Ljava/lang/Runnable;JJLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(13, 87, "pop"),
                        instruction(14, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, scheduler.name(), scheduler, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
        assertThat(graph.callEdges()).contains(new CallEdge(
            new EntryPoint(main.name(), "main", "()V"),
            new EntryPoint(task.name(), "run", "()V"),
            CallEdge.Kind.THREAD_START_TASK
        ));
    }

    @Test
    void reachabilityTracksScheduledExecutorServiceScheduleAtFixedRateTask() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    8,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        classInstruction(8, 187, "new", "com/acme/Task"),
                        instruction(9, 89, "dup"),
                        instruction(10, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(11, 9, "lconst_0"),
                        instruction(12, 10, "lconst_1"),
                        instruction(13, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(14, 185, "invokeinterface", new MethodRef("java/util/concurrent/ScheduledExecutorService", "scheduleAtFixedRate", "(Ljava/lang/Runnable;JJLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(15, 87, "pop"),
                        instruction(16, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
        assertThat(graph.callEdges()).contains(new CallEdge(
            new EntryPoint(main.name(), "main", "()V"),
            new EntryPoint(task.name(), "run", "()V"),
            CallEdge.Kind.THREAD_START_TASK
        ));
    }

    @Test
    void reachabilityTracksScheduledExecutorServiceScheduleWithFixedDelayTask() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    8,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        classInstruction(8, 187, "new", "com/acme/Task"),
                        instruction(9, 89, "dup"),
                        instruction(10, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(11, 9, "lconst_0"),
                        instruction(12, 10, "lconst_1"),
                        instruction(13, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(14, 185, "invokeinterface", new MethodRef("java/util/concurrent/ScheduledExecutorService", "scheduleWithFixedDelay", "(Ljava/lang/Runnable;JJLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(15, 87, "pop"),
                        instruction(16, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
        assertThat(graph.callEdges()).contains(new CallEdge(
            new EntryPoint(main.name(), "main", "()V"),
            new EntryPoint(task.name(), "run", "()V"),
            CallEdge.Kind.THREAD_START_TASK
        ));
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorExecute() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "execute", "(Ljava/lang/Runnable;)V")),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorClose() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "close", "()V")),
                        instruction(4, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorSubmit() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "submit", "(Ljava/lang/Runnable;)Ljava/util/concurrent/Future;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableFutureCancel() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    4,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "submit", "(Ljava/lang/Runnable;)Ljava/util/concurrent/Future;")),
                        instruction(7, 76, "astore_1"),
                        instruction(8, 43, "aload_1"),
                        instruction(9, 4, "iconst_1"),
                        instruction(10, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "cancel", "(Z)Z")),
                        instruction(11, 87, "pop"),
                        instruction(12, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledThreadPoolExecutorSchedule() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    5,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 9, "lconst_0"),
                        instruction(10, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "MILLISECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(11, 182, "invokevirtual", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "schedule", "(Ljava/lang/Runnable;JLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(12, 87, "pop"),
                        instruction(13, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledThreadPoolExecutorShutdownViaExecutorServiceAlias() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdown", "()V")),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledThreadPoolExecutorAwaitTerminationViaExecutorServiceAlias() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    4,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        instruction(8, 10, "lconst_1"),
                        instruction(9, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(10, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "awaitTermination", "(JLjava/util/concurrent/TimeUnit;)Z")),
                        instruction(11, 87, "pop"),
                        instruction(12, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledThreadPoolExecutorShutdownNowViaExecutorServiceAlias() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdownNow", "()Ljava/util/List;")),
                        instruction(9, 87, "pop"),
                        instruction(10, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledFutureStateQueriesFromSchedule() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    6,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 9, "lconst_0"),
                        instruction(10, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(11, 182, "invokevirtual", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "schedule", "(Ljava/lang/Runnable;JLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(12, 76, "astore_1"),
                        instruction(13, 43, "aload_1"),
                        instruction(14, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "isDone", "()Z")),
                        instruction(15, 87, "pop"),
                        instruction(16, 43, "aload_1"),
                        instruction(17, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "isCancelled", "()Z")),
                        instruction(18, 87, "pop"),
                        instruction(19, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledFutureCancelFromFixedRateSchedule() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    8,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        classInstruction(6, 187, "new", "com/acme/Task"),
                        instruction(7, 89, "dup"),
                        instruction(8, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(9, 9, "lconst_0"),
                        instruction(10, 10, "lconst_1"),
                        instruction(11, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(12, 182, "invokevirtual", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "scheduleAtFixedRate", "(Ljava/lang/Runnable;JJLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(13, 76, "astore_1"),
                        instruction(14, 43, "aload_1"),
                        instruction(15, 4, "iconst_1"),
                        instruction(16, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "cancel", "(Z)Z")),
                        instruction(17, 87, "pop"),
                        instruction(18, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledFutureStateQueriesFromScheduledExecutorServiceAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    6,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        classInstruction(8, 187, "new", "com/acme/Task"),
                        instruction(9, 89, "dup"),
                        instruction(10, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(11, 9, "lconst_0"),
                        instruction(12, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(13, 185, "invokeinterface", new MethodRef("java/util/concurrent/ScheduledExecutorService", "schedule", "(Ljava/lang/Runnable;JLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(14, 77, "astore_2"),
                        instruction(15, 44, "aload_2"),
                        instruction(16, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "isDone", "()Z")),
                        instruction(17, 87, "pop"),
                        instruction(18, 44, "aload_2"),
                        instruction(19, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "isCancelled", "()Z")),
                        instruction(20, 87, "pop"),
                        instruction(21, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableScheduledFutureCancelFromScheduledExecutorServiceFixedDelayAlias() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    8,
                    3,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        classInstruction(8, 187, "new", "com/acme/Task"),
                        instruction(9, 89, "dup"),
                        instruction(10, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(11, 9, "lconst_0"),
                        instruction(12, 10, "lconst_1"),
                        instruction(13, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(14, 185, "invokeinterface", new MethodRef("java/util/concurrent/ScheduledExecutorService", "scheduleWithFixedDelay", "(Ljava/lang/Runnable;JJLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(15, 77, "astore_2"),
                        instruction(16, 44, "aload_2"),
                        instruction(17, 4, "iconst_1"),
                        instruction(18, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "cancel", "(Z)Z")),
                        instruction(19, 87, "pop"),
                        instruction(20, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableInheritedScheduledThreadPoolExecutorShutdownViaExecutorServiceAlias() {
        final ClassFile scheduler = classWithMethods(
            "com/acme/Scheduler",
            "java/util/concurrent/ScheduledThreadPoolExecutor",
            0,
            List.of(),
            new MethodInfo(
                0,
                "<init>",
                "(I)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 27, "iload_1"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Scheduler"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Scheduler", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdown", "()V")),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, scheduler.name(), scheduler),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableInheritedScheduledThreadPoolExecutorAwaitTerminationViaExecutorServiceAlias() {
        final ClassFile scheduler = classWithMethods(
            "com/acme/Scheduler",
            "java/util/concurrent/ScheduledThreadPoolExecutor",
            0,
            List.of(),
            new MethodInfo(
                0,
                "<init>",
                "(I)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 27, "iload_1"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    4,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Scheduler"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Scheduler", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        instruction(8, 10, "lconst_1"),
                        instruction(9, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(10, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "awaitTermination", "(JLjava/util/concurrent/TimeUnit;)Z")),
                        instruction(11, 87, "pop"),
                        instruction(12, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, scheduler.name(), scheduler),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableInheritedScheduledThreadPoolExecutorShutdownNowViaExecutorServiceAlias() {
        final ClassFile scheduler = classWithMethods(
            "com/acme/Scheduler",
            "java/util/concurrent/ScheduledThreadPoolExecutor",
            0,
            List.of(),
            new MethodInfo(
                0,
                "<init>",
                "(I)V",
                Optional.of(new CodeAttribute(
                    2,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 27, "iload_1"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "com/acme/Scheduler"),
                        instruction(1, 89, "dup"),
                        instruction(2, 4, "iconst_1"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Scheduler", "<init>", "(I)V")),
                        instruction(4, 75, "astore_0"),
                        instruction(5, 42, "aload_0"),
                        instruction(6, 76, "astore_1"),
                        instruction(7, 43, "aload_1"),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdownNow", "()Ljava/util/List;")),
                        instruction(9, 87, "pop"),
                        instruction(10, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, scheduler.name(), scheduler),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadFactoryStaticField() {
        final ClassFile main = new ClassFile(
            69,
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            List.of(new FieldInfo(0x0008, "FACTORY", "Ljava/util/concurrent/ThreadFactory;")),
            List.of(
                new MethodInfo(
                    0x0008,
                    "main",
                    "()V",
                    Optional.of(new CodeAttribute(
                        2,
                        1,
                        new byte[0],
                        0,
                        List.of(
                            instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                            instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                            instruction(2, 179, "putstatic", new FieldRef("com/acme/Main", "FACTORY", "Ljava/util/concurrent/ThreadFactory;")),
                            instruction(3, 178, "getstatic", new FieldRef("com/acme/Main", "FACTORY", "Ljava/util/concurrent/ThreadFactory;")),
                            instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "toString", "()Ljava/lang/String;")),
                            instruction(5, 87, "pop"),
                            instruction(6, 177, "return")
                        )
                    ))
                )
            ),
            Path.of("Main.class"),
            true
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    void staticVerifierAcceptsReachableVirtualThreadExecutorStaticField() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = new ClassFile(
            69,
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            List.of(new FieldInfo(0x0008, "EXECUTOR", "Ljava/util/concurrent/ExecutorService;")),
            List.of(
                new MethodInfo(
                    0x0008,
                    "main",
                    "()V",
                    Optional.of(new CodeAttribute(
                        4,
                        1,
                        new byte[0],
                        0,
                        List.of(
                            instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                            instruction(1, 179, "putstatic", new FieldRef("com/acme/Main", "EXECUTOR", "Ljava/util/concurrent/ExecutorService;")),
                            instruction(2, 178, "getstatic", new FieldRef("com/acme/Main", "EXECUTOR", "Ljava/util/concurrent/ExecutorService;")),
                            classInstruction(3, 187, "new", "com/acme/Task"),
                            instruction(4, 89, "dup"),
                            instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                            instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "execute", "(Ljava/lang/Runnable;)V")),
                            instruction(7, 178, "getstatic", new FieldRef("com/acme/Main", "EXECUTOR", "Ljava/util/concurrent/ExecutorService;")),
                            instruction(8, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "close", "()V")),
                            instruction(9, 177, "return")
                        )
                    ))
                )
            ),
            Path.of("Main.class"),
            true
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsReachableVirtualThreadExecutorStaticFieldWithoutMatchingPutStatic() {
        final ClassFile main = new ClassFile(
            69,
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            List.of(new FieldInfo(0x0008, "EXECUTOR", "Ljava/util/concurrent/ExecutorService;")),
            List.of(
                new MethodInfo(
                    0x0008,
                    "main",
                    "()V",
                    Optional.of(new CodeAttribute(
                        1,
                        1,
                        new byte[0],
                        0,
                        List.of(
                            instruction(0, 178, "getstatic", new FieldRef("com/acme/Main", "EXECUTOR", "Ljava/util/concurrent/ExecutorService;")),
                            instruction(1, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "close", "()V")),
                            instruction(2, 177, "return")
                        )
                    ))
                )
            ),
            Path.of("Main.class"),
            true
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN077");
            assertThat(diagnostic.subject()).isEqualTo("ExecutorService.close()");
        });
    }

    @Test
    void staticVerifierAcceptsReachableLockSupportParkAndUnpark() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "currentThread", "()Ljava/lang/Thread;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 184, "invokestatic", new MethodRef("java/util/concurrent/locks/LockSupport", "unpark", "(Ljava/lang/Thread;)V")),
                        instruction(4, 184, "invokestatic", new MethodRef("java/util/concurrent/locks/LockSupport", "park", "()V")),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN178", "LockSupport.park()"));
    }

    @Test
    void staticVerifierAcceptsReachableLockSupportParkNanos() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 9, "lconst_0"),
                        instruction(1, 184, "invokestatic", new MethodRef("java/util/concurrent/locks/LockSupport", "parkNanos", "(J)V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN178", "LockSupport.parkNanos(long)"));
    }

    @Test
    void staticVerifierAcceptsReachableLockSupportParkUntil() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 9, "lconst_0"),
                        instruction(1, 184, "invokestatic", new MethodRef("java/util/concurrent/locks/LockSupport", "parkUntil", "(J)V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN178", "LockSupport.parkUntil(long)"));
    }

    @Test
    void staticVerifierRejectsReachableLockSupportBlockerOverload() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 1, "aconst_null"),
                        instruction(1, 9, "lconst_0"),
                        instruction(2, 184, "invokestatic", new MethodRef("java/util/concurrent/locks/LockSupport", "parkNanos", "(Ljava/lang/Object;J)V")),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .containsExactly(tuple("JAVAN031", "java/util/concurrent/locks/LockSupport.parkNanos(Ljava/lang/Object;J)V"));
    }

    @Test
    void staticVerifierAcceptsReachableFactoryBackedThreadPerTaskExecutorExecute() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    4,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newThreadPerTaskExecutor", "(Ljava/util/concurrent/ThreadFactory;)Ljava/util/concurrent/ExecutorService;")),
                        instruction(3, 75, "astore_0"),
                        instruction(4, 42, "aload_0"),
                        classInstruction(5, 187, "new", "com/acme/Task"),
                        instruction(6, 89, "dup"),
                        instruction(7, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(8, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "execute", "(Ljava/lang/Runnable;)V")),
                        instruction(9, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderToString() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "toString", "()Ljava/lang/String;")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderHashCode() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "hashCode", "()I")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableThreadOfVirtualBuilderEquals() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 42, "aload_0"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "equals", "(Ljava/lang/Object;)Z")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadFactoryToString() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "toString", "()Ljava/lang/String;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadFactoryHashCode() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "hashCode", "()I")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadFactoryEquals() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        instruction(4, 42, "aload_0"),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "equals", "(Ljava/lang/Object;)Z")),
                        instruction(6, 87, "pop"),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorToString() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "toString", "()Ljava/lang/String;")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorHashCode() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "hashCode", "()I")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorEquals() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 42, "aload_0"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "equals", "(Ljava/lang/Object;)Z")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorAwaitTermination() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    4,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 10, "lconst_1"),
                        instruction(4, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(5, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "awaitTermination", "(JLjava/util/concurrent/TimeUnit;)Z")),
                        instruction(6, 87, "pop"),
                        instruction(7, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadExecutorShutdownNow() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdownNow", "()Ljava/util/List;")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsReachableVirtualThreadFutureStateQueries() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    4,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newVirtualThreadPerTaskExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        classInstruction(3, 187, "new", "com/acme/Task"),
                        instruction(4, 89, "dup"),
                        instruction(5, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "submit", "(Ljava/lang/Runnable;)Ljava/util/concurrent/Future;")),
                        instruction(7, 76, "astore_1"),
                        instruction(8, 43, "aload_1"),
                        instruction(9, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "isDone", "()Z")),
                        instruction(10, 87, "pop"),
                        instruction(11, 43, "aload_1"),
                        instruction(12, 4, "iconst_1"),
                        instruction(13, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "cancel", "(Z)Z")),
                        instruction(14, 87, "pop"),
                        instruction(15, 43, "aload_1"),
                        instruction(16, 185, "invokeinterface", new MethodRef("java/util/concurrent/Future", "isCancelled", "()Z")),
                        instruction(17, 87, "pop"),
                        instruction(18, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsMalformedVirtualThreadBuilderToStringDescriptor() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "toString", "()I")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .contains(tuple("JAVAN077", "java/lang/Thread$Builder$OfVirtual.toString()I"));
    }

    @Test
    void staticVerifierRejectsMalformedVirtualThreadBuilderHashCodeDescriptor() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "hashCode", "()Ljava/lang/String;")),
                        instruction(4, 87, "pop"),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .contains(tuple("JAVAN077", "java/lang/Thread$Builder$OfVirtual.hashCode()Ljava/lang/String;"));
    }

    @Test
    void staticVerifierRejectsMalformedVirtualThreadBuilderEqualsDescriptor() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 75, "astore_0"),
                        instruction(2, 42, "aload_0"),
                        instruction(3, 1, "aconst_null"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "equals", "(Ljava/lang/Object;)Ljava/lang/String;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .contains(tuple("JAVAN077", "java/lang/Thread$Builder$OfVirtual.equals(Ljava/lang/Object;)Ljava/lang/String;"));
    }

    @Test
    void staticVerifierRejectsMalformedVirtualThreadFactoryToStringDescriptor() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/lang/Thread", "ofVirtual", "()Ljava/lang/Thread$Builder$OfVirtual;")),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/lang/Thread$Builder$OfVirtual", "factory", "()Ljava/util/concurrent/ThreadFactory;")),
                        instruction(2, 75, "astore_0"),
                        instruction(3, 42, "aload_0"),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ThreadFactory", "toString", "()I")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics)
            .extracting(Diagnostic::code, Diagnostic::subject)
            .contains(tuple("JAVAN031", "java/util/concurrent/ThreadFactory.toString()I"));
    }

    @Test
    void reachabilityConservativelyTracksExecutorExecuteTaskForUnknownExecutorReceiver() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final String descriptor = "(Ljava/util/concurrent/ExecutorService;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "execute", "(Ljava/lang/Runnable;)V")),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
    }

    @Test
    void reachabilityConservativelyTracksScheduledExecutorServiceScheduleTaskForUnknownReceiver() {
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final String descriptor = "(Ljava/util/concurrent/ScheduledExecutorService;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    5,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 9, "lconst_0"),
                        instruction(5, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(6, 185, "invokeinterface", new MethodRef("java/util/concurrent/ScheduledExecutorService", "schedule", "(Ljava/lang/Runnable;JLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(7, 87, "pop"),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(graph.reachableMethods()).contains(new EntryPoint(task.name(), "run", "()V"));
    }

    @Test
    void reachabilityFallsBackToAllRunnableTargetsWhenScheduledRunnableCannotBeInferred() {
        final ClassFile taskA = classWithMethods(
            "com/acme/TaskA",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final ClassFile taskB = classWithMethods(
            "com/acme/TaskB",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );
        final String descriptor = "(Ljava/util/concurrent/ScheduledExecutorService;Ljava/lang/Runnable;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    5,
                    2,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 43, "aload_1"),
                        instruction(2, 9, "lconst_0"),
                        instruction(3, 178, "getstatic", new FieldRef("java/util/concurrent/TimeUnit", "SECONDS", "Ljava/util/concurrent/TimeUnit;")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ScheduledExecutorService", "schedule", "(Ljava/lang/Runnable;JLjava/util/concurrent/TimeUnit;)Ljava/util/concurrent/ScheduledFuture;")),
                        instruction(5, 87, "pop"),
                        instruction(6, 177, "return")
                    )
                ))
            )
        );

        final CallGraph graph = new ReachabilityAnalyzer().analyze(
            Map.of(main.name(), main, taskA.name(), taskA, taskB.name(), taskB),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(graph.reachableMethods()).contains(
            new EntryPoint(taskA.name(), "run", "()V"),
            new EntryPoint(taskB.name(), "run", "()V")
        );
    }

    @Test
    void staticVerifierRejectsReachableExecutorExecuteWithUnknownReceiver() {
        final String descriptor = "(Ljava/util/concurrent/ExecutorService;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    3,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        classInstruction(1, 187, "new", "com/acme/Task"),
                        instruction(2, 89, "dup"),
                        instruction(3, 183, "invokespecial", new MethodRef("com/acme/Task", "<init>", "()V")),
                        instruction(4, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "execute", "(Ljava/lang/Runnable;)V")),
                        instruction(5, 177, "return")
                    )
                ))
            )
        );
        final ClassFile task = classWithMethods(
            "com/acme/Task",
            "java/lang/Object",
            0,
            List.of("java/lang/Runnable"),
            methodInfo("<init>", "()V"),
            methodInfo("run", "()V")
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main, task.name(), task),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN077");
            assertThat(diagnostic.subject()).isEqualTo("Executor.execute(Runnable)");
        });
    }

    @Test
    void staticVerifierRejectsReachableThreadPerTaskExecutorWithUnknownFactory() {
        final String descriptor = "(Ljava/util/concurrent/ThreadFactory;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newThreadPerTaskExecutor", "(Ljava/util/concurrent/ThreadFactory;)Ljava/util/concurrent/ExecutorService;")),
                        instruction(2, 87, "pop"),
                        instruction(3, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN077");
            assertThat(diagnostic.subject()).isEqualTo("Executors.newThreadPerTaskExecutor(ThreadFactory)");
        });
    }

    @Test
    void staticVerifierRejectsReachableExecutorServiceCloseWithUnknownReceiver() {
        final String descriptor = "(Ljava/util/concurrent/ExecutorService;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "close", "()V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN077");
            assertThat(diagnostic.subject()).isEqualTo("ExecutorService.close()");
        });
    }

    @Test
    void staticVerifierRejectsReachableScheduledThreadPoolExecutorShutdownAliasWithoutSupportedConstruction() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    2,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        classInstruction(0, 187, "new", "java/util/concurrent/ScheduledThreadPoolExecutor"),
                        instruction(1, 4, "iconst_1"),
                        instruction(2, 183, "invokespecial", new MethodRef("java/util/concurrent/ScheduledThreadPoolExecutor", "<init>", "(I)V")),
                        instruction(3, 75, "astore_0"),
                        instruction(4, 42, "aload_0"),
                        instruction(5, 76, "astore_1"),
                        instruction(6, 43, "aload_1"),
                        instruction(7, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdown", "()V")),
                        instruction(8, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN077");
            assertThat(diagnostic.subject()).isEqualTo("ExecutorService.shutdown()");
        });
    }

    @Test
    void staticVerifierRejectsReachableExecutorsFactoryAsConcurrencyRuntimeApi() {
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                "()V",
                Optional.of(new CodeAttribute(
                    1,
                    0,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 184, "invokestatic", new MethodRef("java/util/concurrent/Executors", "newSingleThreadExecutor", "()Ljava/util/concurrent/ExecutorService;")),
                        instruction(1, 87, "pop"),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", "()V"))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN077");
            assertThat(diagnostic.subject()).isEqualTo("Executors.newSingleThreadExecutor()");
        });
    }

    @Test
    void staticVerifierRejectsReachableExecutorServiceMethodAsConcurrencyRuntimeApi() {
        final String descriptor = "(Ljava/util/concurrent/ExecutorService;)V";
        final ClassFile main = classWithMethods(
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            new MethodInfo(
                0x0008,
                "main",
                descriptor,
                Optional.of(new CodeAttribute(
                    1,
                    1,
                    new byte[0],
                    0,
                    List.of(
                        instruction(0, 42, "aload_0"),
                        instruction(1, 185, "invokeinterface", new MethodRef("java/util/concurrent/ExecutorService", "shutdown", "()V")),
                        instruction(2, 177, "return")
                    )
                ))
            )
        );

        final List<Diagnostic> diagnostics = new StaticVerifier().verify(
            Map.of(main.name(), main),
            List.of(new EntryPoint(main.name(), "main", descriptor))
        );

        assertThat(diagnostics).singleElement().satisfies(diagnostic -> {
            assertThat(diagnostic.code()).isEqualTo("JAVAN077");
            assertThat(diagnostic.subject()).isEqualTo("ExecutorService.shutdown()");
        });
    }

    @Test
    void staticVerifierRejectsMalformedSynchronizedMonitorHandler() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 194, "monitorenter"),
            instruction(2, 42, "aload_0"),
            instruction(3, 195, "monitorexit"),
            instruction(4, 177, "return"),
            instruction(5, 76, "astore_1")
        ), new CodeException(0, 4, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN076", "JAVAN014");
    }

    @Test
    void staticVerifierAcceptsSynchronizedMonitorHandlerShape() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 194, "monitorenter"),
            instruction(2, 42, "aload_0"),
            instruction(3, 195, "monitorexit"),
            instruction(4, 177, "return"),
            instruction(5, 76, "astore_1"),
            instruction(6, 43, "aload_1"),
            instruction(7, 195, "monitorexit"),
            instruction(8, 43, "aload_1"),
            instruction(9, 191, "athrow")
        ), new CodeException(0, 4, 5, Optional.empty()));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN076");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithUnsupportedPrintlnDescriptor() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(3, 182, "invokevirtual", new MethodRef("java/io/PrintStream", "println", "(F)V")),
            instruction(4, 75, "astore_0")
        ), new CodeException(0, 4, 4, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithMissingFieldRef() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic"),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithNonSystemFieldOwner() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("com/acme/Console", "out", "Ljava/io/PrintStream;")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithWrongSystemField() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "in", "Ljava/io/InputStream;")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithUnsupportedStaticMethod() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/System", "currentTimeMillis", "()J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithWrongSleepDescriptor() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 4, "iconst_1"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(I)V")),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithWrongJoinDescriptor() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Thread", "join", "(I)V")),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithMissingPrintlnMethodRef() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 20, "ldc2_w"),
            instruction(1, 184, "invokestatic", new MethodRef("java/lang/Thread", "sleep", "(J)V")),
            instruction(2, 178, "getstatic", new FieldRef("java/lang/System", "out", "Ljava/io/PrintStream;")),
            instruction(3, 182, "invokevirtual"),
            instruction(4, 75, "astore_0")
        ), new CodeException(0, 4, 4, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsInterruptedHandlerWithUnsupportedProtectedCall() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 42, "aload_0"),
            instruction(1, 182, "invokevirtual", new MethodRef("java/lang/Object", "toString", "()Ljava/lang/String;")),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/InterruptedException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsMathMultiplyExactHandlerWithLoadedOperands() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 30, "lload_0"),
            instruction(1, 28, "iload_2"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "multiplyExact", "(JI)J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMathMultiplyExactIntHandlerWithLoadedOperands() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 26, "iload_0"),
            instruction(1, 27, "iload_1"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "multiplyExact", "(II)I")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMathAddExactLongHandlerWithLoadedOperands() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 30, "lload_0"),
            instruction(1, 32, "lload_2"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "addExact", "(JJ)J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMathAddExactLongHandlerWithConstants() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 9, "lconst_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "addExact", "(JJ)J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMathSubtractExactLongHandlerWithLoadedOperands() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 30, "lload_0"),
            instruction(1, 32, "lload_2"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "subtractExact", "(JJ)J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMathSubtractExactLongHandlerWithConstants() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 9, "lconst_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "subtractExact", "(JJ)J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsMathSubtractExactLongHandlerWithLongAddition() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 9, "lconst_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 97, "ladd"),
            instruction(3, 10, "lconst_1"),
            instruction(4, 184, "invokestatic", new MethodRef("java/lang/Math", "subtractExact", "(JJ)J")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsMathAddExactLongHandlerWithLongAddition() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 9, "lconst_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 97, "ladd"),
            instruction(3, 10, "lconst_1"),
            instruction(4, 184, "invokestatic", new MethodRef("java/lang/Math", "addExact", "(JJ)J")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsMathMultiplyExactLongLongHandlerWithLoadedOperands() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 30, "lload_0"),
            instruction(1, 32, "lload_2"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "multiplyExact", "(JJ)J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMathMultiplyExactLongLongHandlerWithConstants() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 9, "lconst_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 184, "invokestatic", new MethodRef("java/lang/Math", "multiplyExact", "(JJ)J")),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsMathMultiplyExactLongLongHandlerWithLongAddition() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 9, "lconst_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 97, "ladd"),
            instruction(3, 10, "lconst_1"),
            instruction(4, 184, "invokestatic", new MethodRef("java/lang/Math", "multiplyExact", "(JJ)J")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsMathMultiplyExactIntHandlerWithIntAddition() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 4, "iconst_1"),
            instruction(1, 5, "iconst_2"),
            instruction(2, 96, "iadd"),
            instruction(3, 4, "iconst_1"),
            instruction(4, 184, "invokestatic", new MethodRef("java/lang/Math", "multiplyExact", "(II)I")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierRejectsMathMultiplyExactHandlerWithLongAddition() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            instruction(0, 9, "lconst_0"),
            instruction(1, 10, "lconst_1"),
            instruction(2, 97, "ladd"),
            instruction(3, 4, "iconst_1"),
            instruction(4, 184, "invokestatic", new MethodRef("java/lang/Math", "multiplyExact", "(JI)J")),
            instruction(5, 75, "astore_0")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/ArithmeticException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsExplicitThrowRangeWithPop() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(explicitThrowInstructions(instruction(1, 87, "pop")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsMatchExceptionCauseConstructorWithNullCause() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/MatchException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 1, "aconst_null"),
            instruction(4, 183, "invokespecial", new MethodRef(
                "java/lang/MatchException",
                "<init>",
                "(Ljava/lang/String;Ljava/lang/Throwable;)V"
            )),
            instruction(5, 191, "athrow")
        ), new CodeException(0, 6, 6, Optional.of("java/lang/MatchException")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsExplicitThrowConstructorWithoutMethodRef() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 183, "invokespecial"),
            instruction(2, 191, "athrow")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/IllegalStateException")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsPlatformThrowableConstructorWithNewCause() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            classInstruction(3, 187, "new", "java/lang/RuntimeException"),
            instruction(4, 89, "dup"),
            instruction(5, 18, "ldc"),
            instruction(6, 183, "invokespecial", new MethodRef("java/lang/RuntimeException", "<init>", "(Ljava/lang/String;)V")),
            instruction(7, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "(Ljava/lang/String;Ljava/lang/Throwable;)V")),
            instruction(8, 191, "athrow")
        ), new CodeException(0, 9, 9, Optional.of("java/lang/IllegalStateException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierRejectsCaughtCauseUsedAfterHandlerReturns() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalArgumentException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 177, "return"),
            classInstruction(7, 187, "new", "java/lang/IllegalStateException"),
            instruction(8, 89, "dup"),
            instruction(9, 18, "ldc"),
            instruction(10, 42, "aload_0"),
            instruction(11, 183, "invokespecial", new MethodRef(
                "java/lang/IllegalStateException",
                "<init>",
                "(Ljava/lang/String;Ljava/lang/Throwable;)V"
            )),
            instruction(12, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/IllegalArgumentException")));

        assertThat(diagnostics).extracting(Diagnostic::code).containsExactly("JAVAN031");
    }

    @Test
    void staticVerifierRejectsCaughtCauseAfterSecondHandlerEntry() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalArgumentException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 0, "nop"),
            instruction(7, 76, "astore_1"),
            classInstruction(8, 187, "new", "java/lang/IllegalStateException"),
            instruction(9, 89, "dup"),
            instruction(10, 18, "ldc"),
            instruction(11, 42, "aload_0"),
            instruction(12, 183, "invokespecial", new MethodRef(
                "java/lang/IllegalStateException",
                "<init>",
                "(Ljava/lang/String;Ljava/lang/Throwable;)V"
            )),
            instruction(13, 191, "athrow")
        ), List.of(
            new CodeException(0, 5, 5, Optional.of("java/lang/IllegalArgumentException")),
            new CodeException(0, 5, 7, Optional.of("java/lang/RuntimeException"))
        ));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN031");
    }

    @Test
    void staticVerifierRejectsCaughtCauseAfterCauseLocalOverwrite() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalArgumentException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 1, "aconst_null"),
            instruction(7, 75, "astore_0"),
            classInstruction(8, 187, "new", "java/lang/IllegalStateException"),
            instruction(9, 89, "dup"),
            instruction(10, 18, "ldc"),
            instruction(11, 42, "aload_0"),
            instruction(12, 183, "invokespecial", new MethodRef(
                "java/lang/IllegalStateException",
                "<init>",
                "(Ljava/lang/String;Ljava/lang/Throwable;)V"
            )),
            instruction(13, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/IllegalArgumentException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN031");
    }

    @Test
    void staticVerifierRejectsCaughtCauseAfterDirectRethrow() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalArgumentException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 42, "aload_0"),
            instruction(7, 191, "athrow"),
            classInstruction(8, 187, "new", "java/lang/IllegalStateException"),
            instruction(9, 89, "dup"),
            instruction(10, 18, "ldc"),
            instruction(11, 42, "aload_0"),
            instruction(12, 183, "invokespecial", new MethodRef(
                "java/lang/IllegalStateException",
                "<init>",
                "(Ljava/lang/String;Ljava/lang/Throwable;)V"
            )),
            instruction(13, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/IllegalArgumentException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN031");
    }

    @Test
    void staticVerifierRejectsCaughtCauseAfterNullControlBranch() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalArgumentException"),
            instruction(1, 89, "dup"),
            instruction(2, 18, "ldc"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalArgumentException", "<init>", "(Ljava/lang/String;)V")),
            instruction(4, 191, "athrow"),
            instruction(5, 75, "astore_0"),
            instruction(6, 42, "aload_0"),
            instructionOperands(7, 198, "ifnull", 0, 2),
            classInstruction(8, 187, "new", "java/lang/IllegalStateException"),
            instruction(9, 89, "dup"),
            instruction(10, 18, "ldc"),
            instruction(11, 42, "aload_0"),
            instruction(12, 183, "invokespecial", new MethodRef(
                "java/lang/IllegalStateException",
                "<init>",
                "(Ljava/lang/String;Ljava/lang/Throwable;)V"
            )),
            instruction(13, 191, "athrow")
        ), new CodeException(0, 5, 5, Optional.of("java/lang/IllegalArgumentException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN031");
    }

    @Test
    void staticVerifierRejectsProtectedThrowableWrapperWithUnsupportedInvokeDynamic() {
        final List<Diagnostic> diagnostics = verifyExceptionTable(List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            instruction(1, 89, "dup"),
            invokeDynamicInstruction(2, new DynamicRef(
                "run",
                "()Ljava/lang/Runnable;",
                "java/lang/invoke/LambdaMetafactory",
                "metafactory",
                "",
                List.of()
            )),
            instruction(3, 191, "athrow")
        ), new CodeException(0, 4, 4, Optional.of("java/lang/IllegalStateException")));

        assertThat(diagnostics).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsEnumSwitchMapNoSuchFieldHandler() {
        assertThat(verifyEnumSwitchMapExceptionTable(enumSwitchMapInstructions(5))).isEmpty();
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithoutHandlerInstruction() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(
            enumSwitchMapInstructions(5),
            new CodeException(0, 5, 99, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerThatDoesNotStoreException() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            enumSwitchMapInstructions(5).get(0),
            enumSwitchMapInstructions(5).get(1),
            enumSwitchMapInstructions(5).get(2),
            enumSwitchMapInstructions(5).get(3),
            enumSwitchMapInstructions(5).get(4),
            instruction(5, 177, "return")
        ));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsEnumSwitchMapPopHandler() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            enumSwitchMapInstructions(5).get(0),
            enumSwitchMapInstructions(5).get(1),
            enumSwitchMapInstructions(5).get(2),
            enumSwitchMapInstructions(5).get(3),
            enumSwitchMapInstructions(5).get(4),
            instruction(5, 87, "pop")
        ));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithUnsupportedLowStoreOpcode() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            enumSwitchMapInstructions(5).get(0),
            enumSwitchMapInstructions(5).get(1),
            enumSwitchMapInstructions(5).get(2),
            enumSwitchMapInstructions(5).get(3),
            enumSwitchMapInstructions(5).get(4),
            instruction(5, 74, "lstore_3")
        ));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithoutArrayStore() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 178, "getstatic", new FieldRef("com/acme/Main$1", "$SwitchMap$com$acme$Color", "[I")),
            instruction(1, 75, "astore_0")
        ), new CodeException(0, 1, 1, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithEmptyProtectedRange() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(1, 75, "astore_0")
        ), new CodeException(0, 0, 1, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsEnumSwitchMapHandlerWithBipushIndex() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 16, "bipush"),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsEnumSwitchMapHandlerWithSipushIndex() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 17, "sipush"),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsEnumSwitchMapHandlerWithWideAloadAndAstore() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 25, "aload"),
            instruction(1, 79, "iastore"),
            instruction(2, 58, "astore")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithUnsupportedProtectedInstruction() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 178, "getstatic", new FieldRef("com/acme/Main$1", "$SwitchMap$com$acme$Color", "[I")),
            instruction(1, 0, "nop"),
            instruction(2, 79, "iastore"),
            instruction(3, 75, "astore_0")
        ), new CodeException(0, 3, 3, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithGetstaticMissingFieldRef() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 178, "getstatic"),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithInvokevirtualMissingMethodRef() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 182, "invokevirtual"),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithInvokevirtualMissingOwner() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 182, "invokevirtual", new MethodRef("com/acme/MissingColor", "ordinal", "()I")),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithUnsupportedWideLoadOpcode() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 46, "iaload"),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithNonEnumField() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 178, "getstatic", new FieldRef("com/acme/Other", "RED", "Lcom/acme/Other;")),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithNonEnumOrdinalOwner() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(
            Map.of("com/acme/Other", typeClass("com/acme/Other", "java/lang/Object", 0, List.of())),
            List.of(
                instruction(0, 182, "invokevirtual", new MethodRef("com/acme/Other", "ordinal", "()I")),
                instruction(1, 79, "iastore"),
                instruction(2, 75, "astore_0")
            ),
            new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsEnumSwitchMapHandlerWithNonOrdinalMethod() {
        final List<Diagnostic> diagnostics = verifyEnumSwitchMapExceptionTable(List.of(
            instruction(0, 182, "invokevirtual", new MethodRef("com/acme/Color", "name", "()Ljava/lang/String;")),
            instruction(1, 79, "iastore"),
            instruction(2, 75, "astore_0")
        ), new CodeException(0, 2, 2, Optional.of("java/lang/NoSuchFieldError")));

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierAcceptsSyntheticSwitchMapClassShape() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0x1000,
            "<clinit>",
            List.of(new FieldInfo(0x1008, "$SwitchMap$com$acme$Color", "[I")),
            new CodeException(0, 0, 0, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).isEmpty();
    }

    @Test
    void staticVerifierAcceptsEclipseSyntheticSwitchTableMethodShape() {
        assertThat(verifyEclipseSyntheticSwitchTableMethod(0x1008)).isEmpty();
    }

    @Test
    void staticVerifierRejectsSpoofedEclipseSwitchTableMethodShapes() {
        final String switchTable = "$SWITCH_TABLE$com$acme$Color";
        final List<List<Diagnostic>> diagnostics = List.of(
            verifyEclipseSyntheticSwitchTableMethod(0x0008, switchTable, "()[I", switchTable, "java/lang/NoSuchFieldError"),
            verifyEclipseSyntheticSwitchTableMethod(0x1000, switchTable, "()[I", switchTable, "java/lang/NoSuchFieldError"),
            verifyEclipseSyntheticSwitchTableMethod(0x1008, "switchTable", "()[I", "switchTable", "java/lang/NoSuchFieldError"),
            verifyEclipseSyntheticSwitchTableMethod(0x1008, switchTable, "()V", switchTable, "java/lang/NoSuchFieldError"),
            verifyEclipseSyntheticSwitchTableMethod(0x1008, switchTable, "()[I", "values", "java/lang/NoSuchFieldError"),
            verifyEclipseSyntheticSwitchTableMethod(0x1008, switchTable, "()[I", switchTable, "java/lang/RuntimeException")
        );

        for (final List<Diagnostic> rejected : diagnostics) {
            assertThat(rejected).extracting(Diagnostic::code).contains("JAVAN014");
        }
    }

    @Test
    void staticVerifierRejectsSwitchMapClassWhenNotSynthetic() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0,
            "<clinit>",
            List.of(new FieldInfo(0x1008, "$SwitchMap$com$acme$Color", "[I")),
            new CodeException(0, 0, 0, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsSyntheticSwitchMapClassWhenInitializerNameDiffers() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0x1000,
            "main",
            List.of(new FieldInfo(0x1008, "$SwitchMap$com$acme$Color", "[I")),
            new CodeException(0, 0, 0, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsSyntheticSwitchMapClassWithoutSwitchMapFields() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0x1000,
            "<clinit>",
            List.of(),
            new CodeException(0, 0, 0, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsSyntheticSwitchMapClassWithWrongFieldName() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0x1000,
            "<clinit>",
            List.of(new FieldInfo(0x1008, "values", "[I")),
            new CodeException(0, 0, 0, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsSyntheticSwitchMapClassWithWrongFieldDescriptor() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0x1000,
            "<clinit>",
            List.of(new FieldInfo(0x1008, "$SwitchMap$com$acme$Color", "[Ljava/lang/String;")),
            new CodeException(0, 0, 0, Optional.of("java/lang/NoSuchFieldError"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsSyntheticSwitchMapClassWithoutCatchType() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0x1000,
            "<clinit>",
            List.of(new FieldInfo(0x1008, "$SwitchMap$com$acme$Color", "[I")),
            new CodeException(0, 0, 0, Optional.empty())
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void staticVerifierRejectsSyntheticSwitchMapClassWithWrongCatchType() {
        final List<Diagnostic> diagnostics = verifySyntheticSwitchMapClass(
            0x1000,
            "<clinit>",
            List.of(new FieldInfo(0x1008, "$SwitchMap$com$acme$Color", "[I")),
            new CodeException(0, 0, 0, Optional.of("java/lang/String"))
        );

        assertThat(diagnostics).hasSize(1);
        assertThat(diagnostics.getFirst().code()).isEqualTo("JAVAN014");
    }

    @Test
    void filesHelpersHandleMissingAndIgnoredPaths() throws Exception {
        final Path ignored = tempDir.resolve("target/generated.java");
        Files.createDirectories(ignored.getParent());
        Files.writeString(ignored, "class Generated {}\n");

        assertThat(Files2.readStringIfExists(tempDir.resolve("missing.txt"))).isEmpty();
        assertThat(Files2.findJavaSources(tempDir)).isEmpty();
        assertThat(Files2.containsClassFile(tempDir)).isFalse();
        assertThat(Files2.newestModified(List.of(tempDir.resolve("missing")), ".class")).isZero();
        assertThat(Files2.deleteRecursive(tempDir.resolve("missing"))).isEqualTo(tempDir.resolve("missing"));
    }

    private static List<Diagnostic> verifyNewArray(final int atype, final boolean reachable) {
        return verifyNewArrayOperands(new byte[]{(byte) atype}, reachable);
    }

    private static List<Diagnostic> verifyNewArrayOperands(final byte[] operands, final boolean reachable) {
        return verifyInstruction(new Instruction(
            0,
            188,
            "newarray",
            operands,
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        ), reachable);
    }

    private static List<Diagnostic> verifyInvokedynamic(final DynamicRef dynamicRef, final boolean reachable) {
        return verifyInstruction(new Instruction(
            0,
            186,
            "invokedynamic",
            new byte[]{0, 1, 0, 0},
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(dynamicRef)
        ), reachable);
    }

    private static List<Diagnostic> verifyRecordObjectMethod(
        final String superName,
        final String methodName,
        final String descriptor,
        final boolean reachable
    ) {
        return verifyRecordObjectMethod(superName, methodName, descriptor, List.of(), reachable);
    }

    private static List<Diagnostic> verifyRecordObjectMethod(
        final String superName,
        final String methodName,
        final String descriptor,
        final List<javan.classfile.FieldInfo> fields,
        final boolean reachable
    ) {
        return verifyRecordObjectMethod(
            superName,
            methodName,
            descriptor,
            Optional.of(recordObjectMethodsDynamic(methodName, descriptor, fields)),
            fields,
            reachable
        );
    }

    private static DynamicRef recordObjectMethodsDynamic(
        final String methodName,
        final String descriptor,
        final List<javan.classfile.FieldInfo> fields
    ) {
        final String owner = "com/acme/Message";
        final String dynamicDescriptor = "equals".equals(methodName)
            ? "(L" + owner + ";Ljava/lang/Object;)Z"
            : "hashCode".equals(methodName) ? "(L" + owner + ";)I" : descriptor;
        final List<BootstrapArgument> arguments = new java.util.ArrayList<>();
        arguments.add(BootstrapArgument.classLiteral(owner));
        final StringBuilder fieldNames = new StringBuilder();
        for (int index = 0; index < fields.size(); index++) {
            if (index > 0) {
                fieldNames.append(';');
            }
            final javan.classfile.FieldInfo field = fields.get(index);
            fieldNames.append(field.name());
        }
        arguments.add(BootstrapArgument.string(fieldNames.toString()));
        for (final javan.classfile.FieldInfo field : fields) {
            arguments.add(BootstrapArgument.methodHandle(
                1,
                new MethodRef(owner, field.name(), field.descriptor())
            ));
        }
        return new DynamicRef(
            methodName,
            dynamicDescriptor,
            "java/lang/runtime/ObjectMethods",
            "bootstrap",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/TypeDescriptor;"
                + "Ljava/lang/Class;Ljava/lang/String;[Ljava/lang/invoke/MethodHandle;)Ljava/lang/Object;",
            6,
            arguments.stream().map(BootstrapArgument::text).toList(),
            arguments
        );
    }

    private static List<Diagnostic> verifyRecordObjectMethod(
        final String superName,
        final String methodName,
        final String descriptor,
        final Optional<DynamicRef> dynamicRef,
        final boolean reachable
    ) {
        return verifyRecordObjectMethod(superName, methodName, descriptor, dynamicRef, List.of(), reachable);
    }

    private static List<Diagnostic> verifyRecordObjectMethod(
        final String superName,
        final String methodName,
        final String descriptor,
        final Optional<DynamicRef> dynamicRef,
        final List<javan.classfile.FieldInfo> fields,
        final boolean reachable
    ) {
        final MethodInfo method = methodInfo(methodName, descriptor, new Instruction(
            0,
            186,
            "invokedynamic",
            new byte[]{0, 1, 0, 0},
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            dynamicRef
        ));
        final ClassFile classFile = new ClassFile(
            69,
            "com/acme/Message",
            superName,
            0x0010,
            List.of(),
            List.copyOf(fields),
            List.of(method),
            Optional.empty(),
            Optional.of(fields.stream()
                .map(field -> new RecordComponentInfo(field.name(), field.descriptor(), field.signature()))
                .toList()),
            Path.of("com/acme/Message.class"),
            true
        );
        final List<EntryPoint> reachableMethods;
        if (reachable) {
            reachableMethods = List.of(new EntryPoint(classFile.name(), methodName, descriptor));
        } else {
            reachableMethods = List.of();
        }
        return new StaticVerifier().verify(Map.of(classFile.name(), classFile), reachableMethods);
    }

    private static ClassFile hierarchyClass(final String name, final String superName) {
        return new ClassFile(
            69,
            name,
            superName,
            0x0010,
            List.of(),
            List.of(),
            List.of(),
            Path.of(name + ".class"),
            true
        );
    }

    private static List<Diagnostic> verifyStringSemanticMethod(
        final MethodRef target,
        final boolean reachable,
        final Instruction... instructions
    ) {
        final MethodInfo method = new MethodInfo(
            0,
            "main",
            "([Ljava/lang/String;)V",
            Optional.of(new CodeAttribute(4, 1, new byte[0], 0, List.of(instructions)))
        );
        final ClassFile classFile = classWithMethods("com/acme/Main", "java/lang/Object", 0, List.of(), method);
        final List<EntryPoint> reachableMethods = reachable
            ? List.of(new EntryPoint(classFile.name(), method.name(), method.descriptor()))
            : List.of();
        final List<Diagnostic> diagnostics = new StaticVerifier().verify(Map.of(classFile.name(), classFile), reachableMethods);
        assertThat(diagnostics).allMatch(diagnostic -> diagnostic.subject().equals(target.display()));
        return diagnostics;
    }

    private static List<Diagnostic> verifyExceptionTable(final List<Instruction> instructions, final CodeException exception) {
        return verifyExceptionTable(Map.of(), instructions, exception);
    }

    private static List<Diagnostic> verifyExceptionTable(final List<Instruction> instructions, final List<CodeException> exceptions) {
        return verifyExceptionTable(Map.of(), instructions, exceptions);
    }

    private static List<Diagnostic> verifyExceptionTable(final List<Instruction> instructions) {
        return verifyExceptionTable(instructions, new CodeException(0, instructions.size(), instructions.size(), Optional.of("java/lang/IllegalStateException")));
    }

    private static ClassFile exceptionThrowingHelper() {
        return classWithMethods(
            "com/acme/Helper",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo(
                "fail",
                "()V",
                classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
                instruction(1, 89, "dup"),
                instruction(2, 183, "invokespecial", new MethodRef(
                    "java/lang/IllegalStateException",
                    "<init>",
                    "()V"
                )),
                instruction(3, 191, "athrow")
            )
        );
    }

    private static List<Diagnostic> verifyProtectedGeneratedHelper(
        final String descriptor,
        final Instruction... helperInstructions
    ) {
        final ClassFile helper = classWithMethods(
            "com/acme/Helper",
            "java/lang/Object",
            0,
            List.of(),
            methodInfo("value", descriptor, helperInstructions)
        );
        return verifyExceptionTable(
            Map.of(helper.name(), helper),
            List.of(
                instruction(0, 184, "invokestatic", new MethodRef(helper.name(), "value", descriptor)),
                instruction(3, 75, "astore_0")
            ),
            new CodeException(0, 3, 3, Optional.of("java/lang/IllegalStateException"))
        );
    }

    private static List<Instruction> explicitThrowInstructions(final Instruction protectedInstruction) {
        return List.of(
            classInstruction(0, 187, "new", "java/lang/IllegalStateException"),
            protectedInstruction,
            instruction(2, 87, "pop"),
            instruction(3, 183, "invokespecial", new MethodRef("java/lang/IllegalStateException", "<init>", "()V")),
            instruction(4, 191, "athrow")
        );
    }

    private static List<Diagnostic> verifyEnumSwitchMapExceptionTable(final List<Instruction> instructions) {
        return verifyEnumSwitchMapExceptionTable(
            instructions,
            new CodeException(0, 5, 5, Optional.of("java/lang/NoSuchFieldError"))
        );
    }

    private static List<Diagnostic> verifyEnumSwitchMapExceptionTable(final List<Instruction> instructions, final CodeException exception) {
        return verifyEnumSwitchMapExceptionTable(Map.of(), instructions, exception);
    }

    private static List<Diagnostic> verifyEnumSwitchMapExceptionTable(
        final Map<String, ClassFile> extraClasses,
        final List<Instruction> instructions,
        final CodeException exception
    ) {
        final ClassFile enumClass = new ClassFile(
            69,
            "com/acme/Color",
            "java/lang/Enum",
            0x4000,
            List.of(),
            List.of(new FieldInfo(0x4008, "RED", "Lcom/acme/Color;")),
            List.of(),
            Path.of("Color.class"),
            true
        );
        final ClassFile switchMap = exceptionClassFile("com/acme/Main$1", instructions, exception);
        final Map<String, ClassFile> classes = new java.util.LinkedHashMap<>();
        classes.put(switchMap.name(), switchMap);
        classes.put(enumClass.name(), enumClass);
        classes.putAll(extraClasses);
        return new StaticVerifier().verify(
            classes,
            List.of(new EntryPoint(switchMap.name(), "main", "([Ljava/lang/String;)V"))
        );
    }

    private static List<Diagnostic> verifySyntheticSwitchMapClass(
        final int accessFlags,
        final String methodName,
        final List<FieldInfo> fields,
        final CodeException exception
    ) {
        final MethodInfo method = new MethodInfo(
            0,
            methodName,
            "()V",
            Optional.of(new CodeAttribute(
                1,
                1,
                new byte[]{(byte) 177},
                1,
                List.of(exception),
                List.of(instruction(0, 177, "return"))
            ))
        );
        final ClassFile switchMap = new ClassFile(
            69,
            "com/acme/Main$1",
            "java/lang/Object",
            accessFlags,
            List.of(),
            fields,
            List.of(method),
            Path.of("Main$1.class"),
            true
        );
        return new StaticVerifier().verify(
            Map.of(switchMap.name(), switchMap),
            List.of(new EntryPoint(switchMap.name(), methodName, "()V"))
        );
    }

    private static List<Diagnostic> verifyEclipseSyntheticSwitchTableMethod(final int methodAccessFlags) {
        final String switchTable = "$SWITCH_TABLE$com$acme$Color";
        return verifyEclipseSyntheticSwitchTableMethod(
            methodAccessFlags,
            switchTable,
            "()[I",
            switchTable,
            "java/lang/NoSuchFieldError"
        );
    }

    private static List<Diagnostic> verifyEclipseSyntheticSwitchTableMethod(
        final int methodAccessFlags,
        final String methodName,
        final String methodDescriptor,
        final String fieldName,
        final String catchType
    ) {
        final MethodInfo method = new MethodInfo(
            methodAccessFlags,
            methodName,
            methodDescriptor,
            Optional.of(new CodeAttribute(
                3,
                1,
                new byte[0],
                1,
                List.of(new CodeException(0, 5, 6, Optional.of(catchType))),
                List.of(
                    instruction(0, 42, "aload_0"),
                    instruction(1, 178, "getstatic", new FieldRef("com/acme/Color", "RED", "Lcom/acme/Color;")),
                    instruction(2, 182, "invokevirtual", new MethodRef("com/acme/Color", "ordinal", "()I")),
                    instruction(3, 4, "iconst_1"),
                    instruction(4, 79, "iastore"),
                    instructionOperands(5, 167, "goto", 0, 2),
                    instruction(6, 87, "pop"),
                    instruction(7, 42, "aload_0"),
                    instruction(8, 176, "areturn")
                )
            ))
        );
        final ClassFile switchTable = new ClassFile(
            69,
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            List.of(new FieldInfo(0x100A, fieldName, "[I")),
            List.of(method),
            Path.of("Main.class"),
            true
        );
        final ClassFile enumClass = new ClassFile(
            69,
            "com/acme/Color",
            "java/lang/Enum",
            0x4000,
            List.of(),
            List.of(new FieldInfo(0x4008, "RED", "Lcom/acme/Color;")),
            List.of(),
            Path.of("Color.class"),
            true
        );
        return new StaticVerifier().verify(
            Map.of(switchTable.name(), switchTable, enumClass.name(), enumClass),
            List.of(new EntryPoint(switchTable.name(), method.name(), method.descriptor()))
        );
    }

    private static List<Diagnostic> verifyExceptionTable(
        final Map<String, ClassFile> extraClasses,
        final List<Instruction> instructions,
        final CodeException exception
    ) {
        return verifyExceptionTable(extraClasses, instructions, List.of(exception));
    }

    private static List<Diagnostic> verifyExceptionTable(
        final Map<String, ClassFile> extraClasses,
        final List<Instruction> instructions,
        final List<CodeException> exceptions
    ) {
        final ClassFile classFile = exceptionClassFile("com/acme/Main", instructions, exceptions);
        final Map<String, ClassFile> classes = new java.util.LinkedHashMap<>();
        classes.put(classFile.name(), classFile);
        classes.putAll(extraClasses);
        return new StaticVerifier().verify(
            classes,
            List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
        );
    }

    private static ClassFile exceptionClassFile(final String className, final List<Instruction> instructions, final CodeException exception) {
        return exceptionClassFile(className, instructions, List.of(exception));
    }

    private static ClassFile exceptionClassFile(final String className, final List<Instruction> instructions, final List<CodeException> exceptions) {
        final MethodInfo method = new MethodInfo(
            0,
            "main",
            "([Ljava/lang/String;)V",
            Optional.of(new CodeAttribute(
                2,
                1,
                new byte[]{(byte) 191},
                exceptions.size(),
                exceptions,
                instructions
            ))
        );
        return new ClassFile(
            69,
            className,
            "java/lang/Object",
            0,
            List.of(),
            List.of(),
            List.of(method),
            Path.of("Main.class"),
            true
        );
    }

    private static List<Instruction> enumSwitchMapInstructions(final int handlerOffset) {
        return List.of(
            instruction(0, 178, "getstatic", new FieldRef("com/acme/Main$1", "$SwitchMap$com$acme$Color", "[I")),
            instruction(1, 178, "getstatic", new FieldRef("com/acme/Color", "RED", "Lcom/acme/Color;")),
            instruction(2, 182, "invokevirtual", new MethodRef("com/acme/Color", "ordinal", "()I")),
            instruction(3, 4, "iconst_1"),
            instruction(4, 79, "iastore"),
            instruction(handlerOffset, 75, "astore_0")
        );
    }

    private static Instruction instruction(final int offset, final int opcode, final String mnemonic) {
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[0],
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            normalizedIntValue(opcode, new byte[0]),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Instruction instructionOperands(final int offset, final int opcode, final String mnemonic, final int... operands) {
        final byte[] bytes = new byte[operands.length];
        for (int index = 0; index < operands.length; index++) {
            bytes[index] = (byte) operands[index];
        }
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            bytes,
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            normalizedIntValue(opcode, bytes),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Instruction tableSwitchInstruction(
        final int offset,
        final int entries,
        final int targetOffset
    ) {
        return tableSwitchInstruction(offset, entries, targetOffset, targetOffset);
    }

    private static Instruction tableSwitchInstruction(
        final int offset,
        final int entries,
        final int defaultTargetOffset,
        final int caseTargetOffset
    ) {
        final int padding = Math.floorMod(-(offset + 1), 4);
        final byte[] operands = new byte[padding + 12 + entries * 4];
        putInt(operands, padding, defaultTargetOffset - offset);
        putInt(operands, padding + 4, 0);
        putInt(operands, padding + 8, entries - 1);
        for (int index = 0; index < entries; index++) {
            putInt(operands, padding + 12 + index * 4, caseTargetOffset - offset);
        }
        return new Instruction(
            offset,
            170,
            "tableswitch",
            operands,
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static void putInt(final byte[] target, final int offset, final int value) {
        target[offset] = (byte) (value >>> 24);
        target[offset + 1] = (byte) (value >>> 16);
        target[offset + 2] = (byte) (value >>> 8);
        target[offset + 3] = (byte) value;
    }

    private static Instruction stringInstruction(final int offset, final String value) {
        return new Instruction(
            offset,
            18,
            "ldc",
            new byte[0],
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(value),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Instruction intInstruction(final int offset, final int opcode, final String mnemonic, final int value) {
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[0],
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(value),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Optional<Integer> normalizedIntValue(final int opcode, final byte[] operands) {
        return switch (opcode) {
            case 2 -> Optional.of(-1);
            case 3 -> Optional.of(0);
            case 4 -> Optional.of(1);
            case 5 -> Optional.of(2);
            case 6 -> Optional.of(3);
            case 7 -> Optional.of(4);
            case 8 -> Optional.of(5);
            case 16 -> operands.length == 1 ? Optional.of((int) operands[0]) : Optional.empty();
            case 17 -> operands.length == 2 ? Optional.of(signedShort(operands[0], operands[1])) : Optional.empty();
            default -> Optional.empty();
        };
    }

    private static int signedShort(final byte high, final byte low) {
        final int unsigned = ((high & 0xFF) << 8) | (low & 0xFF);
        return unsigned > Short.MAX_VALUE ? unsigned - 0x1_0000 : unsigned;
    }

    private static Instruction instruction(final int offset, final int opcode, final String mnemonic, final FieldRef fieldRef) {
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[0],
            Optional.empty(),
            Optional.of(fieldRef),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Instruction instruction(final int offset, final int opcode, final String mnemonic, final MethodRef methodRef) {
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[0],
            Optional.of(methodRef),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Instruction classInstruction(final int offset, final int opcode, final String mnemonic, final String className) {
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[0],
            Optional.empty(),
            Optional.empty(),
            Optional.of(className),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static List<Diagnostic> verifyInstruction(final Instruction instruction, final boolean reachable) {
        return verifyInstruction(Map.of(), instruction, reachable);
    }

    private static List<Diagnostic> verifyInstruction(
        final Map<String, ClassFile> extraClasses,
        final Instruction instruction,
        final boolean reachable
    ) {
        final MethodInfo method = new MethodInfo(
            0,
            "main",
            "([Ljava/lang/String;)V",
            Optional.of(new CodeAttribute(
                1,
                1,
                new byte[]{(byte) 188},
                0,
                List.of(instruction)
            ))
        );
        final ClassFile classFile = new ClassFile(
            69,
            "com/acme/Main",
            "java/lang/Object",
            0,
            List.of(),
            List.of(),
            List.of(method),
            Path.of("Main.class"),
            true
        );
        final List<EntryPoint> reachableMethods = reachable
            ? List.of(new EntryPoint("com/acme/Main", "main", "([Ljava/lang/String;)V"))
            : List.of();
        final Map<String, ClassFile> classes = new java.util.LinkedHashMap<>();
        classes.put(classFile.name(), classFile);
        classes.putAll(extraClasses);
        return new StaticVerifier().verify(classes, reachableMethods);
    }

    private static List<Diagnostic> verifyInstanceOf(
        final Map<String, ClassFile> extraClasses,
        final String className,
        final boolean reachable
    ) {
        return verifyInstruction(extraClasses, classInstruction(0, 193, "instanceof", className), reachable);
    }

    private static ClassFile typeClass(
        final String name,
        final String superName,
        final int accessFlags,
        final List<String> interfaces
    ) {
        return new ClassFile(
            69,
            name,
            superName,
            accessFlags,
            List.copyOf(interfaces),
            List.of(),
            List.of(),
            Path.of(name + ".class"),
            true
        );
    }

    private static ClassFile classWithMethods(
        final String name,
        final String superName,
        final int accessFlags,
        final List<String> interfaces,
        final MethodInfo... methods
    ) {
        return new ClassFile(
            69,
            name,
            superName,
            accessFlags,
            List.copyOf(interfaces),
            List.of(),
            List.of(methods),
            Path.of(name + ".class"),
            true
        );
    }

    private static ClassFile objectCloneClass(final String superName, final List<String> interfaces) {
        return classWithMethods(
            "com/acme/Box",
            superName,
            0,
            interfaces,
            methodInfo(
                "copy",
                "()Ljava/lang/Object;",
                instruction(0, 42, "aload_0"),
                instruction(1, 183, "invokespecial", new MethodRef("java/lang/Object", "clone", "()Ljava/lang/Object;")),
                instruction(2, 176, "areturn")
            )
        );
    }

    private static MethodInfo methodInfo(final String name, final String descriptor, final Instruction... instructions) {
        return new MethodInfo(
            0,
            name,
            descriptor,
            Optional.of(new CodeAttribute(2, 1, new byte[0], 0, List.of(instructions)))
        );
    }

    private static MethodInfo entryAnchoredLongNegationMethod(final MethodRef parser) {
        return new MethodInfo(
            0x0008,
            "value",
            "(Ljava/lang/String;)J",
            Optional.of(new CodeAttribute(
                2,
                2,
                new byte[0],
                1,
                List.of(new CodeException(0, 3, 4, Optional.of("java/lang/NumberFormatException"))),
                List.of(
                    instruction(0, 42, "aload_0"),
                    instruction(1, 184, "invokestatic", parser),
                    instruction(2, 117, "lneg"),
                    instruction(3, 173, "lreturn"),
                    instruction(4, 76, "astore_1"),
                    instruction(5, 9, "lconst_0"),
                    instruction(6, 173, "lreturn")
                )
            ))
        );
    }

    private static MethodInfo generatedEnumValueOfMethod(final int accessFlags, final Instruction firstInstruction) {
        final MethodRef enumValueOf = new MethodRef("java/lang/Enum", "valueOf", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;");
        return new MethodInfo(
            accessFlags,
            "valueOf",
            "(Ljava/lang/String;)Lcom/acme/Color;",
            Optional.of(new CodeAttribute(
                2,
                1,
                new byte[0],
                0,
                List.of(
                    firstInstruction,
                    instruction(1, 42, "aload_0"),
                    instruction(2, 184, "invokestatic", enumValueOf),
                    classInstruction(3, 192, "checkcast", "com/acme/Color"),
                    instruction(4, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactCatchNullEnumLookupMethod() {
        return new MethodInfo(
            0x0008,
            "enumOf",
            "(Ljava/lang/Object;Ljava/lang/Class;)Ljava/lang/Enum;",
            Optional.of(new CodeAttribute(
                2,
                4,
                new byte[0],
                3,
                List.of(
                    new CodeException(0, 36, 48, Optional.of("java/lang/IllegalArgumentException")),
                    new CodeException(37, 38, 48, Optional.of("java/lang/IllegalArgumentException")),
                    new CodeException(39, 47, 48, Optional.of("java/lang/IllegalArgumentException"))
                ),
                List.of(
                    instruction(0, 42, "aload_0"),
                    classInstruction(1, 193, "instanceof", "java/lang/Number"),
                    instruction(4, 153, "ifeq"),
                    instruction(7, 42, "aload_0"),
                    classInstruction(8, 192, "checkcast", "java/lang/Number"),
                    instruction(11, 182, "invokevirtual", new MethodRef("java/lang/Number", "intValue", "()I")),
                    instruction(14, 61, "istore_2"),
                    instruction(15, 43, "aload_1"),
                    instruction(16, 182, "invokevirtual", new MethodRef("java/lang/Class", "getEnumConstants", "()[Ljava/lang/Object;")),
                    classInstruction(19, 192, "checkcast", "[Ljava/lang/Enum;"),
                    instruction(22, 78, "astore_3"),
                    instruction(23, 28, "iload_2"),
                    instruction(24, 155, "iflt"),
                    instruction(27, 28, "iload_2"),
                    instruction(28, 45, "aload_3"),
                    instruction(29, 190, "arraylength"),
                    instruction(30, 162, "if_icmpge"),
                    instruction(33, 45, "aload_3"),
                    instruction(34, 28, "iload_2"),
                    instruction(35, 50, "aaload"),
                    instruction(36, 176, "areturn"),
                    instruction(37, 1, "aconst_null"),
                    instruction(38, 176, "areturn"),
                    instruction(39, 43, "aload_1"),
                    instruction(40, 42, "aload_0"),
                    instruction(41, 184, "invokestatic", new MethodRef("java/lang/String", "valueOf", "(Ljava/lang/Object;)Ljava/lang/String;")),
                    instruction(44, 184, "invokestatic", new MethodRef("java/lang/Enum", "valueOf", "(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;")),
                    instruction(47, 176, "areturn"),
                    instruction(48, 77, "astore_2"),
                    instruction(49, 1, "aconst_null"),
                    instruction(50, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactCatchNullFallibleApplyMethod() {
        return exactCatchNullFallibleApplyMethod(
            "com/acme/FallibleFunction",
            "(Ljava/lang/Object;)Ljava/lang/Object;"
        );
    }

    private static MethodInfo exactCatchNullFallibleApplyMethod(
        final String owner,
        final String descriptor
    ) {
        return new MethodInfo(
            0,
            "apply",
            descriptor,
            Optional.of(new CodeAttribute(
                2,
                3,
                new byte[0],
                1,
                List.of(new CodeException(0, 7, 8, Optional.of("java/lang/Exception"))),
                List.of(
                    instruction(0, 42, "aload_0"),
                    instruction(1, 43, "aload_1"),
                    instruction(2, 185, "invokeinterface", new MethodRef(owner, "applyWithException", descriptor)),
                    instruction(7, 176, "areturn"),
                    instruction(8, 77, "astore_2"),
                    instruction(9, 1, "aconst_null"),
                    instruction(10, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactTemporalOfLoopFallbackMethod() {
        return new MethodInfo(
            0x0008,
            "temporalOf",
            "(Ljava/lang/Class;Ljava/lang/String;Ljava/util/function/Function;)Ljava/lang/Object;",
            Optional.of(new CodeAttribute(
                3,
                8,
                new byte[0],
                2,
                List.of(
                    new CodeException(24, 36, 37, Optional.of("java/time/format/DateTimeParseException")),
                    new CodeException(39, 53, 54, Optional.of("java/lang/Exception"))
                ),
                List.of(
                    fieldInstruction(0, 178, "getstatic", new FieldRef("com/acme/TemporalSupport", "DATE_TIME_FORMATTERS", "[Ljava/time/format/DateTimeFormatter;")),
                    instruction(3, 78, "astore_3"),
                    instruction(4, 45, "aload_3"),
                    instruction(5, 190, "arraylength"),
                    instruction(6, 54, "istore"),
                    instruction(8, 3, "iconst_0"),
                    instruction(9, 54, "istore"),
                    instruction(11, 21, "iload"),
                    instruction(13, 21, "iload"),
                    instruction(15, 162, "if_icmpge"),
                    instruction(18, 45, "aload_3"),
                    instruction(19, 21, "iload"),
                    instruction(21, 50, "aaload"),
                    instruction(22, 58, "astore"),
                    instruction(24, 44, "aload_2"),
                    instruction(25, 25, "aload"),
                    instruction(27, 43, "aload_1"),
                    instruction(28, 182, "invokevirtual", new MethodRef("java/time/format/DateTimeFormatter", "parse", "(Ljava/lang/CharSequence;)Ljava/time/temporal/TemporalAccessor;")),
                    instruction(31, 185, "invokeinterface", new MethodRef("java/util/function/Function", "apply", "(Ljava/lang/Object;)Ljava/lang/Object;")),
                    instruction(36, 176, "areturn"),
                    instruction(37, 58, "astore"),
                    instruction(39, 43, "aload_1"),
                    instruction(40, 184, "invokestatic", new MethodRef("java/lang/Long", "parseLong", "(Ljava/lang/String;)J")),
                    instruction(43, 184, "invokestatic", new MethodRef("com/acme/TemporalSupport", "toTimestampMs", "(J)J")),
                    instruction(46, 184, "invokestatic", new MethodRef("java/lang/Long", "valueOf", "(J)Ljava/lang/Long;")),
                    instruction(49, 42, "aload_0"),
                    instruction(50, 184, "invokestatic", new MethodRef("com/acme/ValueCoercionSupport", "convertObj", "(Ljava/lang/Object;Ljava/lang/Class;)Ljava/lang/Object;")),
                    instruction(53, 176, "areturn"),
                    instruction(54, 58, "astore"),
                    instruction(56, 132, "iinc"),
                    instruction(59, 167, "goto"),
                    instruction(62, 1, "aconst_null"),
                    instruction(63, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactTemporalStringBridgeMethod() {
        return new MethodInfo(
            0x0008,
            "lambda$static$134",
            "(Ljava/lang/String;)Ljava/sql/Timestamp;",
            Optional.of(new CodeAttribute(
                2,
                1,
                new byte[0],
                0,
                List.of(
                    classInstruction(0, 18, "ldc", "java/sql/Timestamp"),
                    instruction(2, 42, "aload_0"),
                    invokeDynamicInstruction(3, new DynamicRef(
                        "apply",
                        "()Ljava/util/function/Function;",
                        "java/lang/invoke/LambdaMetafactory",
                        "metafactory",
                        "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                            + "Ljava/lang/invoke/CallSite;",
                        List.of(
                            "(Ljava/lang/Object;)Ljava/lang/Object;",
                            "invokestatic com/acme/TemporalSupport.lambda$null$133:(Ljava/time/temporal/TemporalAccessor;)Ljava/sql/Timestamp;",
                            "(Ljava/time/temporal/TemporalAccessor;)Ljava/sql/Timestamp;"
                        ),
                        List.of(
                            BootstrapArgument.methodType("(Ljava/lang/Object;)Ljava/lang/Object;"),
                            BootstrapArgument.methodHandle(
                                6,
                                new MethodRef(
                                    "com/acme/TemporalSupport",
                                    "lambda$null$133",
                                    "(Ljava/time/temporal/TemporalAccessor;)Ljava/sql/Timestamp;"
                                )
                            ),
                            BootstrapArgument.methodType("(Ljava/time/temporal/TemporalAccessor;)Ljava/sql/Timestamp;")
                        )
                    )),
                    instruction(8, 184, "invokestatic", new MethodRef(
                        "com/acme/TemporalSupport",
                        "temporalOf",
                        "(Ljava/lang/Class;Ljava/lang/String;Ljava/util/function/Function;)Ljava/lang/Object;"
                    )),
                    classInstruction(11, 192, "checkcast", "java/sql/Timestamp"),
                    instruction(14, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactCalendarOfEpochMillisMethod() {
        return new MethodInfo(
            0x0008,
            "calendarOf",
            "(J)Ljava/util/Calendar;",
            Optional.of(new CodeAttribute(
                3,
                3,
                new byte[0],
                0,
                List.of(
                    instruction(0, 184, "invokestatic", new MethodRef("java/util/Calendar", "getInstance", "()Ljava/util/Calendar;")),
                    instruction(3, 77, "astore_2"),
                    instruction(4, 44, "aload_2"),
                    instruction(5, 30, "lload_0"),
                    instruction(6, 182, "invokevirtual", new MethodRef("java/util/Calendar", "setTimeInMillis", "(J)V")),
                    instruction(9, 44, "aload_2"),
                    instruction(10, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactCalendarOfDateMethod() {
        return new MethodInfo(
            0x0008,
            "calendarOf",
            "(Ljava/util/Date;)Ljava/util/Calendar;",
            Optional.of(new CodeAttribute(
                2,
                2,
                new byte[0],
                0,
                List.of(
                    instruction(0, 184, "invokestatic", new MethodRef("java/util/Calendar", "getInstance", "()Ljava/util/Calendar;")),
                    instruction(3, 76, "astore_1"),
                    instruction(4, 184, "invokestatic", new MethodRef("java/util/Calendar", "getInstance", "()Ljava/util/Calendar;")),
                    instruction(7, 42, "aload_0"),
                    instruction(8, 182, "invokevirtual", new MethodRef("java/util/Calendar", "setTime", "(Ljava/util/Date;)V")),
                    instruction(11, 43, "aload_1"),
                    instruction(12, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactCalendarOfLocalTimeMethod() {
        return new MethodInfo(
            0x0008,
            "calendarOf",
            "(Ljava/time/LocalTime;)Ljava/util/Calendar;",
            Optional.of(new CodeAttribute(
                3,
                2,
                new byte[0],
                0,
                List.of(
                    instruction(0, 184, "invokestatic", new MethodRef("java/util/Calendar", "getInstance", "()Ljava/util/Calendar;")),
                    instruction(3, 76, "astore_1"),
                    instruction(4, 43, "aload_1"),
                    instruction(5, 16, "bipush"),
                    instruction(7, 42, "aload_0"),
                    instruction(8, 182, "invokevirtual", new MethodRef("java/time/LocalTime", "getHour", "()I")),
                    instruction(11, 182, "invokevirtual", new MethodRef("java/util/Calendar", "set", "(II)V")),
                    instruction(14, 43, "aload_1"),
                    instruction(15, 16, "bipush"),
                    instruction(17, 42, "aload_0"),
                    instruction(18, 182, "invokevirtual", new MethodRef("java/time/LocalTime", "getMinute", "()I")),
                    instruction(21, 182, "invokevirtual", new MethodRef("java/util/Calendar", "set", "(II)V")),
                    instruction(24, 43, "aload_1"),
                    instruction(25, 16, "bipush"),
                    instruction(27, 42, "aload_0"),
                    instruction(28, 182, "invokevirtual", new MethodRef("java/time/LocalTime", "getSecond", "()I")),
                    instruction(31, 182, "invokevirtual", new MethodRef("java/util/Calendar", "set", "(II)V")),
                    instruction(34, 43, "aload_1"),
                    instruction(35, 16, "bipush"),
                    instruction(37, 42, "aload_0"),
                    instruction(38, 182, "invokevirtual", new MethodRef("java/time/LocalTime", "getNano", "()I")),
                    instruction(41, 18, "ldc"),
                    instruction(43, 108, "idiv"),
                    instruction(44, 182, "invokevirtual", new MethodRef("java/util/Calendar", "set", "(II)V")),
                    instruction(47, 43, "aload_1"),
                    instruction(48, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactThrowableStringOfMethod() {
        return new MethodInfo(
            0x0008,
            "stringOf",
            "(Ljava/lang/Throwable;)Ljava/lang/String;",
            Optional.of(new CodeAttribute(
                3,
                3,
                new byte[0],
                0,
                List.of(
                    classInstruction(0, 187, "new", "java/lang/StringBuilder"),
                    instruction(3, 89, "dup"),
                    instruction(4, 183, "invokespecial", new MethodRef("java/lang/StringBuilder", "<init>", "()V")),
                    instruction(7, 76, "astore_1"),
                    instruction(8, 43, "aload_1"),
                    instruction(9, 42, "aload_0"),
                    instruction(10, 182, "invokevirtual", new MethodRef("java/lang/StringBuilder", "append", "(Ljava/lang/Object;)Ljava/lang/StringBuilder;")),
                    fieldInstruction(13, 178, "getstatic", new FieldRef("com/acme/TemporalSupport", "LINE_SEPARATOR", "Ljava/lang/String;")),
                    instruction(16, 182, "invokevirtual", new MethodRef("java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;")),
                    instruction(19, 87, "pop"),
                    instruction(20, 43, "aload_1"),
                    instruction(21, 42, "aload_0"),
                    instruction(22, 3, "iconst_0"),
                    instruction(23, 184, "invokestatic", new MethodRef("com/acme/TemporalSupport", "extractCause", "(Ljava/lang/StringBuilder;Ljava/lang/Throwable;Z)V")),
                    instruction(26, 42, "aload_0"),
                    instruction(27, 182, "invokevirtual", new MethodRef("java/lang/Throwable", "getCause", "()Ljava/lang/Throwable;")),
                    instruction(30, 77, "astore_2"),
                    instruction(31, 44, "aload_2"),
                    instruction(32, 198, "ifnull"),
                    instruction(35, 43, "aload_1"),
                    instruction(36, 18, "ldc"),
                    instruction(38, 182, "invokevirtual", new MethodRef("java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;")),
                    instruction(41, 44, "aload_2"),
                    instruction(42, 182, "invokevirtual", new MethodRef("java/lang/StringBuilder", "append", "(Ljava/lang/Object;)Ljava/lang/StringBuilder;")),
                    fieldInstruction(45, 178, "getstatic", new FieldRef("com/acme/TemporalSupport", "LINE_SEPARATOR", "Ljava/lang/String;")),
                    instruction(48, 182, "invokevirtual", new MethodRef("java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;")),
                    instruction(51, 87, "pop"),
                    instruction(52, 43, "aload_1"),
                    instruction(53, 44, "aload_2"),
                    instruction(54, 3, "iconst_0"),
                    instruction(55, 184, "invokestatic", new MethodRef("com/acme/TemporalSupport", "extractCause", "(Ljava/lang/StringBuilder;Ljava/lang/Throwable;Z)V")),
                    instruction(58, 44, "aload_2"),
                    instruction(59, 182, "invokevirtual", new MethodRef("java/lang/Throwable", "getCause", "()Ljava/lang/Throwable;")),
                    instruction(62, 77, "astore_2"),
                    instruction(63, 167, "goto"),
                    instruction(66, 43, "aload_1"),
                    instruction(67, 182, "invokevirtual", new MethodRef("java/lang/StringBuilder", "toString", "()Ljava/lang/String;")),
                    instruction(70, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactUnsupportedTemporalConversionLambdaMethod() {
        return new MethodInfo(
            0x0008,
            "lambda$static$117",
            "(Ljava/sql/Timestamp;)Ljava/util/Date;",
            Optional.of(new CodeAttribute(
                4,
                1,
                new byte[0],
                0,
                List.of(
                    classInstruction(0, 187, "new", "java/util/Date"),
                    instruction(3, 89, "dup"),
                    instruction(4, 42, "aload_0"),
                    instruction(5, 182, "invokevirtual", new MethodRef("java/sql/Timestamp", "getTime", "()J")),
                    instruction(8, 183, "invokespecial", new MethodRef("java/util/Date", "<init>", "(J)V")),
                    instruction(11, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactUnsupportedTemporalSqlDateValueOfLambdaMethod() {
        return new MethodInfo(
            0x0008,
            "lambda$static$79",
            "(Ljava/time/LocalTime;)Ljava/sql/Date;",
            Optional.of(new CodeAttribute(
                1,
                1,
                new byte[0],
                0,
                List.of(
                    fieldInstruction(0, 178, "getstatic", new FieldRef("java/time/LocalDate", "MIN", "Ljava/time/LocalDate;")),
                    instruction(3, 184, "invokestatic", new MethodRef("java/sql/Date", "valueOf", "(Ljava/time/LocalDate;)Ljava/sql/Date;")),
                    instruction(6, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactUnsupportedTemporalSqlTimestampFromLongLambdaMethod() {
        return new MethodInfo(
            0x0008,
            "lambda$static$30",
            "(Ljava/lang/Long;)Ljava/sql/Timestamp;",
            Optional.of(new CodeAttribute(
                4,
                1,
                new byte[0],
                0,
                List.of(
                    classInstruction(0, 187, "new", "java/sql/Timestamp"),
                    instruction(3, 89, "dup"),
                    instruction(4, 42, "aload_0"),
                    instruction(5, 182, "invokevirtual", new MethodRef("java/lang/Long", "longValue", "()J")),
                    instruction(8, 184, "invokestatic", new MethodRef("com/acme/TemporalSupport", "toTimestampMs", "(J)J")),
                    instruction(11, 183, "invokespecial", new MethodRef("java/sql/Timestamp", "<init>", "(J)V")),
                    instruction(14, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo exactTemporalEpochMillisBoxingLambdaMethod(
        final String methodName,
        final String temporalOwner,
        final String temporalMethod
    ) {
        return new MethodInfo(
            0x0008,
            methodName,
            "(L" + temporalOwner + ";)Ljava/lang/Long;",
            Optional.of(new CodeAttribute(
                3,
                1,
                new byte[0],
                0,
                List.of(
                    instruction(0, 42, "aload_0"),
                    instruction(1, 182, "invokevirtual", new MethodRef(temporalOwner, temporalMethod, "()Ljava/time/Instant;")),
                    instruction(4, 182, "invokevirtual", new MethodRef("java/time/Instant", "toEpochMilli", "()J")),
                    instruction(7, 184, "invokestatic", new MethodRef("java/lang/Long", "valueOf", "(J)Ljava/lang/Long;")),
                    instruction(10, 176, "areturn")
                )
            ))
        );
    }

    private static MethodInfo processRunnerRunFallbackMethod() {
        return new MethodInfo(
            0,
            "run",
            "(Ljava/nio/file/Path;Ljava/util/List;)Ljavan/util/ProcessRunner$Result;",
            Optional.of(new CodeAttribute(
                4,
                5,
                new byte[0],
                1,
                List.of(new CodeException(0, 4, 4, Optional.of("java/io/IOException"))),
                List.of(
                    instruction(0, 184, "invokestatic", new MethodRef(
                        "java/nio/file/Files",
                        "createTempFile",
                        "(Ljava/lang/String;Ljava/lang/String;[Ljava/nio/file/attribute/FileAttribute;)Ljava/nio/file/Path;"
                    )),
                    instruction(1, 183, "invokespecial", new MethodRef("java/lang/ProcessBuilder", "<init>", "(Ljava/util/List;)V")),
                    instruction(2, 182, "invokevirtual", new MethodRef("java/lang/ProcessBuilder", "start", "()Ljava/lang/Process;")),
                    instruction(3, 176, "areturn"),
                    instruction(4, 176, "areturn")
                )
            ))
        );
    }

    private static Instruction fieldInstruction(final int offset, final int opcode, final String mnemonic, final FieldRef fieldRef) {
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[0],
            Optional.empty(),
            Optional.of(fieldRef),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Instruction invokeDynamicInstruction(final int offset, final DynamicRef dynamicRef) {
        return new Instruction(
            offset,
            186,
            "invokedynamic",
            new byte[0],
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.of(dynamicRef)
        );
    }

    private static Instruction zeroCaptureFunctionLambda(
        final int offset,
        final String owner,
        final String implementationName
    ) {
        final MethodRef implementation = new MethodRef(
            owner,
            implementationName,
            "(Ljava/lang/Object;)Ljava/lang/Object;"
        );
        return invokeDynamicInstruction(offset, new DynamicRef(
            "apply",
            "()Ljava/util/function/Function;",
            "java/lang/invoke/LambdaMetafactory",
            "metafactory",
            "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;"
                + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)"
                + "Ljava/lang/invoke/CallSite;",
            List.of(
                "(Ljava/lang/Object;)Ljava/lang/Object;",
                "invokestatic " + owner + "." + implementationName
                    + ":(Ljava/lang/Object;)Ljava/lang/Object;",
                "(Ljava/lang/Object;)Ljava/lang/Object;"
            ),
            List.of(
                BootstrapArgument.methodType("(Ljava/lang/Object;)Ljava/lang/Object;"),
                BootstrapArgument.methodHandle(6, implementation),
                BootstrapArgument.methodType("(Ljava/lang/Object;)Ljava/lang/Object;")
            )
        ));
    }

    private static MethodInfo hostOnlyUnsupportedInputStreamMethod(final String descriptor) {
        return new MethodInfo(
            0,
            "read",
            descriptor,
            Optional.of(new CodeAttribute(
                2,
                3,
                new byte[0],
                0,
                List.of(
                    instruction(0, 42, "aload_0"),
                    instruction(1, 4, "iconst_1"),
                    instruction(2, 182, "invokevirtual", new MethodRef("java/io/InputStream", "readNBytes", "(I)[B")),
                    instruction(3, 176, "areturn")
                )
            ))
        );
    }

    @Test
    void processRunnerReportsTimeoutAndMissingCommand() throws Exception {
        final ProcessRunner runner = new ProcessRunner(Duration.ofMillis(50));

        assertThat(runner.commandExists("definitely-not-a-javan-command")).isFalse();
        assertThat(runner.firstAvailable(List.of("definitely-not-a-javan-command", "java")).orElseThrow())
            .endsWith("java");
        assertThat(runner.run(tempDir, List.of("sh", "-c", "sleep 1")).exitCode()).isEqualTo(124);
    }

    @Test
    void processRunnerCapturesFailingProcess() throws Exception {
        final ProcessRunner.Result result = new ProcessRunner().run(tempDir, List.of("sh", "-c", "echo out; echo err >&2; exit 7"));

        assertThat(result.exitCode()).isEqualTo(7);
        assertThat(result.stdout()).isEqualTo("out\n");
        assertThat(result.stderr()).isEqualTo("err\n");
    }

    @Test
    void processRunnerCapturesLargeStderrWithoutDeadlock() throws Exception {
        final ProcessRunner.Result result = new ProcessRunner(Duration.ofSeconds(5)).run(
            tempDir,
            List.of("sh", "-c", "i=0; while [ $i -lt 5000 ]; do echo compiler-warning-$i >&2; i=$((i + 1)); done")
        );

        assertThat(result.exitCode()).isZero();
        assertThat(result.stderr()).contains("compiler-warning-0", "compiler-warning-4999");
    }

    @Test
    void cCodegenEmitsHelperAndEscapesControlCharacters() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(
                new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.callStaticVoid("helper_symbol"),
                    IrInstruction.printlnLiteral("line\nquote\"slash\\tab\tcarriage\rcontrol\u0001"),
                    IrInstruction.returnVoid()
                )),
                new IrFunction("com/acme/Helper", "print", "()V", "helper_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.printlnLiteral("helper"),
                    IrInstruction.returnVoid()
                ))
            ),
            "main_symbol"
        );

        final Path generated = new CCodegen().generate(program, tempDir);

        assertThat(Files.readString(generated)).contains(
            "int JAVAN_PROGRAM_MAIN(int argc, char** argv) {",
            "static void helper_symbol(void);",
            "helper_symbol();",
            "line\\nquote\\\"slash\\\\tab\\tcarriage\\rcontrol\\001"
        );
    }

    @Test
    void cCodegenEmitsCMainOnlyForProgramEntry() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(
                new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.returnVoid()
                )),
                new IrFunction("com/acme/Helper", "help", "()V", "helper_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.returnVoid()
                ))
            ),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains("int JAVAN_PROGRAM_MAIN(int argc, char** argv) {");
        assertThat(generated).doesNotContain("static void main_symbol(void)");
        assertThat(generated).contains("static void helper_symbol(void);", "static void helper_symbol(void) {");
    }

    @Test
    void cCodegenClearsEarlyEntryReturnSourceContextOnce() throws Exception {
        final String generated = generatedEarlyEntryReturn();

        assertThat(generated.split("javan_source_clear\\(&javan_source_context_0\\);", -1)).hasSize(2);
    }

    @Test
    void cCodegenPopsEarlyEntryReturnRootFrameOnce() throws Exception {
        final String generated = generatedEarlyEntryReturn();

        assertThat(generated.split("javan_root_frame_pop\\(javan_roots_main_symbol\\);", -1)).hasSize(2);
    }

    @Test
    void cCodegenRunsEarlyEntryReturnCleanupInOrder() throws Exception {
        final String generated = generatedEarlyEntryReturn();

        assertThat(generated).containsSubsequence(
            "javan_source_clear(&javan_source_context_0);",
            "goto javan_entry_epilogue;",
            "javan_entry_epilogue:",
            "javan_wait_for_non_current_threads();",
            "javan_root_frame_pop(javan_roots_main_symbol);",
            "return 0;"
        );
    }

    private String generatedEarlyEntryReturn() throws Exception {
        final IrSourceLocation location = new IrSourceLocation(
            "com/acme/Main",
            "main",
            "([Ljava/lang/String;)V",
            1,
            Optional.of("Main.java"),
            Optional.of(10)
        );
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction(
                "com/acme/Main",
                "main",
                "([Ljava/lang/String;)V",
                "main_symbol",
                IrType.VOID,
                List.of(),
                List.of(new IrLocal(IrType.OBJECT, "root")),
                List.of(IrInstruction.returnVoid().withSourceLocation(location))
            )),
            "main_symbol"
        );
        return Files.readString(new CCodegen().generate(program, tempDir));
    }

    @Test
    void cCodegenChunksLongStringLiterals() throws Exception {
        final String longText = "x".repeat(400);
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                IrInstruction.printlnObject(IrExpression.stringLiteral(longText)),
                IrInstruction.returnVoid()
            ))),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains("\"" + "x".repeat(120) + "\"");
        for (final String line : generated.split("\\R")) {
            assertThat(line.length()).isLessThan(220);
        }
    }

    @Test
    void cCodegenEmitsLibraryExportsInitializersAndDispatches() throws Exception {
        final EntryPoint exportEntry = new EntryPoint("com/acme/Api", "touch", "()V");
        final IrProgram program = new IrProgram(
            List.of(new IrClass(
                "com/acme/Api",
                "javan_class_com_acme_Api",
                List.of(),
                List.of(new IrField(IrType.INT, "count", "field_count"))
            )),
            List.of(
                new IrFunction("com/acme/Api", "<clinit>", "()V", "javan_com_acme_Api__clinit___V", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.assignStaticFieldInt("com/acme/Api", "count", IrExpression.intLiteral(1)),
                    IrInstruction.returnVoid()
                )),
                new IrFunction(exportEntry.className(), exportEntry.methodName(), exportEntry.descriptor(), BytecodeToIR.symbol(exportEntry), IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.returnVoid()
                )),
                new IrFunction("com/acme/Api", "answer", "(Lcom/acme/Api;)I", "javan_com_acme_Api_answer__Lcom_acme_Api__I", IrType.INT, List.of(new IrParameter(IrType.OBJECT, "self")), List.of(), List.of(
                    IrInstruction.returnInt(IrExpression.intLiteral(42))
                ))
            ),
            List.of(new IrDispatch(
                "javan_dispatch_com_acme_Api_answer__Lcom_acme_Api__I",
                IrType.INT,
                List.of(new IrParameter(IrType.OBJECT, "self")),
                List.of(new IrDispatchTarget("com/acme/Api", "javan_com_acme_Api_answer__Lcom_acme_Api__I"))
            )),
            BytecodeToIR.symbol(exportEntry),
            List.of(),
            Map.of("com/acme/Api", List.of()),
            Map.of()
        );

        final String generated = Files.readString(new CCodegen().generateLibrary(
            program,
            tempDir,
            List.of(new javan.build.ExportedMethod(exportEntry, "javan_export_com_acme_Api_touch_void", List.of(), javan.build.AbiType.VOID))
        ));

        assertThat(generated).contains(
            "static int javan_static_com_acme_Api_field_count = 0;",
            "static int javan_dispatch_com_acme_Api_answer__Lcom_acme_Api__I(void* self);",
            "javan_dispatch_com_acme_Api_answer__Lcom_acme_Api__I(void* self) {",
            "void javan_export_com_acme_Api_touch_void(void) {",
            "javan_library_init();",
            "javan_register_generated_type_descriptors();",
            "javan_register_generated_roots();",
            "javan_gc_safe_point();",
            "javan_initialize_com_acme_Api();",
            "javan_com_acme_Api__clinit___V();",
            "javan_com_acme_Api_touch___V();"
        );
    }

    @Test
    void cCodegenEmitsStaticRootInventoryForObjectStaticFieldsOnly() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(new IrClass(
                "com/acme/State",
                "javan_class_com_acme_State",
                List.of(),
                List.of(
                    new IrField(IrType.INT, "count", "field_count"),
                    new IrField(IrType.OBJECT, "root", "field_root"),
                    new IrField(IrType.OBJECT, "items", "field_items")
                )
            )),
            List.of(new IrFunction(
                "com/acme/Main",
                "main",
                "([Ljava/lang/String;)V",
                "main_symbol",
                IrType.VOID,
                List.of(),
                List.of(),
                List.of(IrInstruction.returnVoid())
            )),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "static int javan_static_com_acme_State_field_count = 0;",
            "static void* javan_static_com_acme_State_field_root = 0;",
            "static void* javan_static_com_acme_State_field_items = 0;",
            "static void** javan_static_roots[] = {",
            "(void**) &javan_static_com_acme_State_field_root,",
            "(void**) &javan_static_com_acme_State_field_items",
            "javan_register_static_roots(javan_static_roots, 2);",
            "javan_register_generated_roots();",
            "javan_gc_safe_point();"
        );
        assertThat(generated).doesNotContain("&javan_static_com_acme_State_field_count");
        assertThat(generated.indexOf("javan_register_generated_roots();")).isLessThan(generated.lastIndexOf("return 0;"));
    }

    @Test
    void cCodegenEmitsTypeDescriptorsForObjectInstanceFieldsOnly() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(new IrClass(
                "com/acme/Node",
                "javan_class_com_acme_Node",
                List.of(
                    new IrField(IrType.INT, "count", "field_count"),
                    new IrField(IrType.OBJECT, "child", "field_child"),
                    new IrField(IrType.DOUBLE, "weight", "field_weight"),
                    new IrField(IrType.OBJECT, "items", "field_items")
                )
            )),
            List.of(new IrFunction(
                "com/acme/Main",
                "main",
                "([Ljava/lang/String;)V",
                "main_symbol",
                IrType.VOID,
                List.of(),
                List.of(),
                List.of(IrInstruction.returnVoid())
            )),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "#include <stddef.h>",
            "static unsigned long javan_type_fields_com_acme_Node[] = {",
            "(unsigned long) offsetof(struct javan_class_com_acme_Node, field_child),",
            "(unsigned long) offsetof(struct javan_class_com_acme_Node, field_items)",
            "static JavanTypeDescriptor javan_type_descriptors[] = {",
            "{1, \"com.acme.Node\", \"com/acme/Node\", \"java/lang/Object\", 0, 2, javan_type_fields_com_acme_Node}",
            "javan_register_type_descriptors(javan_type_descriptors, 1);",
            "javan_register_generated_type_descriptors();",
            "javan_gc_safe_point();"
        );
        assertThat(generated).doesNotContain(
            "offsetof(struct javan_class_com_acme_Node, field_count)",
            "offsetof(struct javan_class_com_acme_Node, field_weight)"
        );
    }

    @Test
    void cCodegenEmitsRootFramesForObjectParametersAndLocalsOnly() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(new IrClass("com/acme/Node", "javan_class_com_acme_Node", List.of())),
            List.of(new IrFunction(
                "com/acme/Node",
                "pick",
                "(Lcom/acme/Node;I)Lcom/acme/Node;",
                "pick_symbol",
                IrType.OBJECT,
                List.of(new IrParameter(IrType.OBJECT, "self"), new IrParameter(IrType.INT, "count")),
                List.of(new IrLocal(IrType.OBJECT, "tmp"), new IrLocal(IrType.INT, "index")),
                List.of(
                    IrInstruction.assignObject("tmp", IrExpression.objectLocal("self")),
                    IrInstruction.returnObject(IrExpression.objectLocal("tmp"))
                )
            )),
            "pick_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "void** javan_roots_pick_symbol[] = {",
            "(void**) &self,",
            "(void**) &tmp",
            "javan_root_frame_push(javan_roots_pick_symbol, 2);",
            "javan_gc_safe_point();",
            "void* javan_return_value = tmp;",
            "javan_runtime_lock_enter();",
            "*result = javan_return_value;",
            "javan_runtime_lock_leave();",
            "javan_gc_safe_point();",
            "javan_root_frame_pop(javan_roots_pick_symbol);",
            "return;"
        );
        assertThat(generated).doesNotContain(
            "(void**) &count",
            "(void**) &index",
            "javan_generated_return_root"
        );
        assertThat(generated.indexOf("javan_root_frame_push(javan_roots_pick_symbol, 2);"))
            .isLessThan(generated.indexOf("javan_gc_safe_point();"));
        assertThat(generated.indexOf("javan_gc_safe_point();"))
            .isLessThan(generated.indexOf("void* javan_return_value = tmp;"));
        assertThat(generated.indexOf("void* javan_return_value = tmp;"))
            .isLessThan(generated.indexOf("*result = javan_return_value;"));
        assertThat(generated.indexOf("*result = javan_return_value;"))
            .isLessThan(generated.indexOf("javan_root_frame_pop(javan_roots_pick_symbol);"));
    }

    @Test
    void cCodegenDoesNotHoldTheRuntimeLockAcrossOpaqueBlockingObjectCalls() throws Exception {
        final IrFunction function = new IrFunction(
            "com/acme/Main",
            "main",
            "()V",
            "main_symbol",
            IrType.VOID,
            List.of(),
            List.of(
                new IrLocal(IrType.OBJECT, "server"),
                new IrLocal(IrType.OBJECT, "accepted"),
                new IrLocal(IrType.OBJECT, "reference"),
                new IrLocal(IrType.OBJECT, "current")
            ),
            List.of(
                IrInstruction.assignObject(
                    "accepted",
                    IrExpression.objectCall(
                        "javan_server_socket_accept",
                        List.of(IrExpression.objectLocal("server"))
                    )
                ),
                IrInstruction.assignObject(
                    "current",
                    IrExpression.objectCall(
                        "javan_atomic_reference_get",
                        List.of(IrExpression.objectLocal("reference"))
                    )
                ),
                IrInstruction.returnVoid()
            )
        );
        final IrProgram program = new IrProgram(List.of(), List.of(function), "main_symbol");

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "javan_root_frame_push(javan_expr_roots, 1);\n"
                + "        javan_expr_tmp_0 = javan_server_socket_accept(server);\n"
                + "        javan_runtime_lock_enter();\n"
                + "        accepted = javan_expr_tmp_0;",
            "javan_root_frame_push(javan_expr_roots, 1);\n"
                + "        javan_runtime_lock_enter();\n"
                + "        javan_expr_tmp_0 = javan_atomic_reference_get(reference);\n"
                + "        javan_runtime_lock_leave();\n"
                + "        javan_runtime_lock_enter();\n"
                + "        current = javan_expr_tmp_0;"
        );
    }

    @TestFactory
    java.util.stream.Stream<DynamicTest> cCodegenRootsNonBlockingRequestValuesBeforeReleasingTheLock() {
        return List.of(
            Map.entry("javan_stringbuilder_new", 0),
            Map.entry("javan_stringbuilder_to_string", 1),
            Map.entry("javan_string_get_bytes_charset", 2),
            Map.entry("javan_http_exchange_input_stream_read_all_bytes", 1),
            Map.entry("javan_uri_get_raw_path", 1),
            Map.entry("javan_uri_get_raw_query", 1),
            Map.entry("javan_http_headers_get_first", 2)
        ).stream().map(entry -> DynamicTest.dynamicTest(entry.getKey(), () -> {
            final List<IrParameter> parameters = java.util.stream.IntStream.range(0, entry.getValue())
                .mapToObj(index -> new IrParameter(IrType.OBJECT, "arg" + index)).toList();
            final List<IrExpression> arguments = parameters.stream()
                .map(parameter -> IrExpression.objectLocal(parameter.name())).toList();
            final String descriptor = "(" + "Ljava/lang/Object;".repeat(entry.getValue()) + ")V";
            final IrFunction function = new IrFunction("com/acme/Main", "main", descriptor, "main_symbol", IrType.VOID,
                parameters, List.of(new IrLocal(IrType.OBJECT, "value")), List.of(
                    IrInstruction.assignObject("value", IrExpression.objectCall(entry.getKey(), arguments)),
                    IrInstruction.returnVoid()));
            final String generated = Files.readString(new CCodegen().generate(
                new IrProgram(List.of(), List.of(function), "main_symbol"), tempDir.resolve(entry.getKey())));
            final String callArguments = parameters.stream().map(IrParameter::name)
                .collect(java.util.stream.Collectors.joining(", "));

            assertThat(generated).contains("javan_runtime_lock_enter();\n"
                + "        javan_expr_tmp_0 = " + entry.getKey() + "(" + callArguments + ");\n"
                + "        javan_runtime_lock_leave();");
        }));
    }

    @Test
    void cCodegenFreesByteArrayExportInputsAfterAbiResultIsCreated() throws Exception {
        final EntryPoint exportEntry = new EntryPoint("com/acme/Bytes", "echo", "([B)[B");
        final IrProgram program = new IrProgram(
            List.of(new IrClass("com/acme/Bytes", "javan_class_com_acme_Bytes", List.of())),
            List.of(new IrFunction(
                exportEntry.className(),
                exportEntry.methodName(),
                exportEntry.descriptor(),
                BytecodeToIR.symbol(exportEntry),
                IrType.OBJECT,
                List.of(new IrParameter(IrType.OBJECT, "data")),
                List.of(),
                List.of(IrInstruction.returnObject(IrExpression.objectLocal("data")))
            )),
            BytecodeToIR.symbol(exportEntry)
        );

        final String generated = Files.readString(new CCodegen().generateLibrary(
            program,
            tempDir,
            List.of(new javan.build.ExportedMethod(
                exportEntry,
                "javan_export_com_acme_Bytes_echo_bytes",
                List.of(javan.build.AbiType.BYTE_ARRAY),
                javan.build.AbiType.BYTE_ARRAY
            ))
        ));

        assertThat(generated).contains(
            "void* arg0_array = 0;",
            "void* javan_export_object_result = 0;",
            "void** javan_export_roots[] = {",
            "(void**) &arg0_array,",
            "(void**) &javan_export_object_result",
            "javan_root_frame_push(javan_export_roots, 2);",
            "arg0_array = javan_byte_array_from(arg0.data, arg0.length);",
            "javan_com_acme_Bytes_echo___B__B((void**) &javan_export_object_result, arg0_array);",
            "JavanByteArray javan_export_result = javan_byte_array_export(javan_export_object_result);",
            "javan_root_frame_pop(javan_export_roots);",
            "return javan_export_result;"
        );
        assertThat(generated.indexOf("javan_root_frame_push(javan_export_roots, 2);"))
            .isLessThan(generated.indexOf("arg0_array = javan_byte_array_from(arg0.data, arg0.length);"));
        assertThat(generated.indexOf("javan_com_acme_Bytes_echo___B__B((void**) &javan_export_object_result, arg0_array);"))
            .isLessThan(generated.indexOf("javan_byte_array_export"));
        final int byteArrayExport = generated.indexOf("javan_byte_array_export");
        assertThat(byteArrayExport)
            .isLessThan(generated.indexOf("javan_root_frame_pop(javan_export_roots);", byteArrayExport));
        assertThat(generated).doesNotContain("javan_free(arg0_array);");
    }

    @Test
    void cCodegenRootsStringExportResultUntilAbiCopyCompletes() throws Exception {
        final EntryPoint exportEntry = new EntryPoint("com/acme/Text", "greet", "(Ljava/lang/String;)Ljava/lang/String;");
        final IrProgram program = new IrProgram(
            List.of(new IrClass("com/acme/Text", "javan_class_com_acme_Text", List.of())),
            List.of(new IrFunction(
                exportEntry.className(),
                exportEntry.methodName(),
                exportEntry.descriptor(),
                BytecodeToIR.symbol(exportEntry),
                IrType.OBJECT,
                List.of(new IrParameter(IrType.OBJECT, "name")),
                List.of(),
                List.of(IrInstruction.returnObject(IrExpression.stringConcat(
                    "\u0001!",
                    List.of(IrExpression.objectLocal("name"))
                )))
            )),
            BytecodeToIR.symbol(exportEntry)
        );

        final String generated = Files.readString(new CCodegen().generateLibrary(
            program,
            tempDir,
            List.of(new javan.build.ExportedMethod(
                exportEntry,
                "javan_export_com_acme_Text_greet_string",
                List.of(javan.build.AbiType.STRING),
                javan.build.AbiType.STRING
            ))
        ));

        assertThat(generated).contains(
            "void* arg0_string = 0;",
            "void* javan_export_object_result = 0;",
            "void** javan_export_roots[] = {",
            "(void**) &arg0_string,",
            "(void**) &javan_export_object_result",
            "javan_root_frame_push(javan_export_roots, 2);",
            "arg0_string = javan_string_from(arg0);",
            "javan_com_acme_Text_greet__Ljava_lang_String__Ljava_lang_String_((void**) &javan_export_object_result, arg0_string);",
            "char* javan_export_result = javan_string_export((const char*) javan_export_object_result);",
            "javan_root_frame_pop(javan_export_roots);",
            "return javan_export_result;"
        );
        assertThat(generated.indexOf("javan_root_frame_push(javan_export_roots, 2);"))
            .isLessThan(generated.indexOf("arg0_string = javan_string_from(arg0);"));
        assertThat(generated.indexOf("arg0_string = javan_string_from(arg0);"))
            .isLessThan(generated.indexOf("javan_com_acme_Text_greet__Ljava_lang_String__Ljava_lang_String_((void**) &javan_export_object_result, arg0_string);"));
        assertThat(generated.indexOf("javan_com_acme_Text_greet__Ljava_lang_String__Ljava_lang_String_((void**) &javan_export_object_result, arg0_string);"))
            .isLessThan(generated.indexOf("javan_string_export"));
        final int stringExport = generated.indexOf("javan_string_export");
        assertThat(stringExport)
            .isLessThan(generated.indexOf("javan_root_frame_pop(javan_export_roots);", stringExport));
    }

    @Test
    void cCodegenRejectsMalformedFieldReadMetadata() {
        for (final String value : List.of("missing-separator", "com/acme/Point#")) {
            final IrProgram program = new IrProgram(
                List.of(new IrClass("com/acme/Point", "javan_class_com_acme_Point", List.of())),
                List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.printlnInt(new IrExpression(
                        IrExpression.Kind.FIELD_INT,
                        IrType.INT,
                        value,
                        List.of(IrExpression.objectLocal("value"))
                    ))
                ))),
                "main_symbol"
            );

            assertThatThrownBy(() -> new CCodegen().generate(program, tempDir))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Invalid owner field value");
        }
    }

    @Test
    void cCodegenRejectsFieldAssignmentAsValueExpression() {
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                IrInstruction.printlnInt(IrExpression.intFieldAssignment(
                    IrExpression.objectLocal("value"),
                    IrExpression.intLiteral(1)
                ))
            ))),
            "main_symbol"
        );

        assertThatThrownBy(() -> new CCodegen().generate(program, tempDir))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("assignment is not a value expression");
    }

    @Test
    void cCodegenRejectsArrayAssignmentAsValueExpression() {
        final List<IrExpression> assignments = List.of(
            IrExpression.objectArrayAssignment(IrExpression.objectLocal("array"), IrExpression.intLiteral(0), IrExpression.objectNull()),
            IrExpression.intArrayAssignment(IrExpression.objectLocal("array"), IrExpression.intLiteral(0), IrExpression.intLiteral(1)),
            IrExpression.byteArrayAssignment(IrExpression.objectLocal("array"), IrExpression.intLiteral(0), IrExpression.intLiteral(1)),
            IrExpression.shortArrayAssignment(IrExpression.objectLocal("array"), IrExpression.intLiteral(0), IrExpression.intLiteral(1)),
            IrExpression.charArrayAssignment(IrExpression.objectLocal("array"), IrExpression.intLiteral(0), IrExpression.intLiteral(1))
        );

        for (final IrExpression assignment : assignments) {
            final IrProgram program = new IrProgram(
                List.of(),
                List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.printlnInt(assignment)
                ))),
                "main_symbol"
            );

            assertThatThrownBy(() -> new CCodegen().generate(program, tempDir))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("assignment is not a value expression");
        }
    }

    @Test
    void cCodegenRejectsNonStringConcatArguments() {
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                IrInstruction.printlnObject(IrExpression.stringConcat("\u0001", List.of(IrExpression.intLiteral(1))))
            ))),
            "main_symbol"
        );

        assertThatThrownBy(() -> new CCodegen().generate(program, tempDir))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("string concat arguments must be preconverted");
    }

    @Test
    void methodDescriptorCreatesDeterministicParameters() {
        final MethodDescriptor descriptor = MethodDescriptor.parse("(IJLjava/lang/String;)V");

        assertThat(descriptor.parameters())
            .extracting(parameter -> parameter.type() + ":" + parameter.name())
            .containsExactly("INT:arg0", "LONG:arg1", "OBJECT:arg2");
    }

    @Test
    void cCodegenEmitsObjectStructFieldsAssignmentsAndReturns() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(
                new IrClass("com/acme/Empty", "javan_class_com_acme_Empty", List.of()),
                new IrClass("com/acme/Message", "javan_class_com_acme_Message", List.of(
                    new IrField(IrType.OBJECT, "text", "field_text")
                ))
            ),
            List.of(
                new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(
                    new IrLocal(IrType.OBJECT, "message")
                ), List.of(
                    IrInstruction.assignObject("message", IrExpression.objectAllocation("com/acme/Message")),
                    IrInstruction.assignFieldObject("com/acme/Message", "text", IrExpression.objectLocal("message"), IrExpression.stringLiteral("hello")),
                    IrInstruction.printlnObject(IrExpression.objectField("com/acme/Message", "text", IrExpression.objectLocal("message"))),
                    IrInstruction.returnVoid()
                )),
                new IrFunction("com/acme/Message", "text", "()Ljava/lang/String;", "message_text", IrType.OBJECT, List.of(), List.of(), List.of(
                    IrInstruction.returnObject(IrExpression.stringLiteral("returned"))
                ))
            ),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "struct javan_class_com_acme_Empty",
            "int _javan_type_id;",
            "char _javan_empty;",
            "void message_text(void** result)",
            "javan_expr_tmp_0 = javan_new_com_acme_Message();",
            "message = javan_expr_tmp_0;",
            "((struct javan_class_com_acme_Message*) message)->field_text = (void*) \"hello\";",
            "javan_expr_tmp_0 = ((struct javan_class_com_acme_Message*) message)->field_text;",
            "javan_println_object_value(javan_expr_tmp_0);",
            "void* javan_return_value = (void*) \"returned\";",
            "*result = javan_return_value;",
            "return;"
        );
        assertThat(generated).doesNotContain("javan_generated_return_root");
    }

    @Test
    void cCodegenEmitsClosedWorldDispatchStubs() throws Exception {
        final List<IrParameter> dispatchParameters = List.of(new IrParameter(IrType.OBJECT, "self"));
        final IrProgram program = new IrProgram(
            List.of(
                new IrClass("com/acme/A", "javan_class_com_acme_A", List.of()),
                new IrClass("com/acme/B", "javan_class_com_acme_B", List.of())
            ),
            List.of(
                new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.returnVoid()
                )),
                new IrFunction("com/acme/A", "v", "()V", "a_void", IrType.VOID, dispatchParameters, List.of(), List.of(
                    IrInstruction.returnVoid()
                )),
                new IrFunction("com/acme/A", "i", "()I", "a_int", IrType.INT, dispatchParameters, List.of(), List.of(
                    IrInstruction.returnInt(IrExpression.intLiteral(7))
                )),
                new IrFunction("com/acme/A", "l", "()J", "a_long", IrType.LONG, dispatchParameters, List.of(), List.of(
                    IrInstruction.returnLong(IrExpression.longLiteral(9L))
                )),
                new IrFunction("com/acme/A", "f", "()F", "a_float", IrType.FLOAT, dispatchParameters, List.of(), List.of(
                    IrInstruction.returnFloat(IrExpression.floatLiteral(1.25f))
                )),
                new IrFunction("com/acme/A", "d", "()D", "a_double", IrType.DOUBLE, dispatchParameters, List.of(), List.of(
                    IrInstruction.returnDouble(IrExpression.doubleLiteral(2.5))
                )),
                new IrFunction("com/acme/A", "o", "()Ljava/lang/String;", "a_object", IrType.OBJECT, dispatchParameters, List.of(), List.of(
                    IrInstruction.returnObject(IrExpression.stringLiteral("ok"))
                ))
            ),
            List.of(
                new IrDispatch("dispatch_void", IrType.VOID, dispatchParameters, List.of(new IrDispatchTarget("com/acme/A", "a_void"))),
                new IrDispatch("dispatch_int", IrType.INT, dispatchParameters, List.of(new IrDispatchTarget("com/acme/A", "a_int"))),
                new IrDispatch("dispatch_long", IrType.LONG, dispatchParameters, List.of(new IrDispatchTarget("com/acme/A", "a_long"))),
                new IrDispatch("dispatch_float", IrType.FLOAT, dispatchParameters, List.of(new IrDispatchTarget("com/acme/A", "a_float"))),
                new IrDispatch("dispatch_double", IrType.DOUBLE, dispatchParameters, List.of(new IrDispatchTarget("com/acme/A", "a_double"))),
                new IrDispatch("dispatch_object", IrType.OBJECT, dispatchParameters, List.of(new IrDispatchTarget("com/acme/A", "a_object")))
            ),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "struct javan_object_header",
            "object->_javan_type_id = 1;",
            "static void dispatch_void(void* self)",
            "static int dispatch_int(void* self)",
            "static long long dispatch_long(void* self)",
            "static float dispatch_float(void* self)",
            "static double dispatch_double(void* self)",
            "static void dispatch_object(void** result, void* self)",
            "switch (((struct javan_object_header*) self)->_javan_type_id)",
            "a_void(self); return;",
            "return a_int(self);",
            "return a_long(self);",
            "return a_float(self);",
            "return a_double(self);",
            "a_object(result, self); return;",
            "return;",
            "return 0;",
            "return 0LL;",
            "return 0.0f;",
            "return 0.0;"
        );
        assertThat(generated).doesNotContain("*result = (void*) 0;");
    }

    @Test
    void cCodegenEmitsThreadRunnableBridgeUsingRunnableDispatch() throws Exception {
        final List<IrParameter> dispatchParameters = List.of(new IrParameter(IrType.OBJECT, "self"));
        final IrProgram program = new IrProgram(
            List.of(new IrClass("com/acme/Task", "javan_class_com_acme_Task", List.of())),
            List.of(
                new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                    IrInstruction.returnVoid()
                )),
                new IrFunction("com/acme/Task", "run", "()V", "task_run", IrType.VOID, dispatchParameters, List.of(), List.of(
                    IrInstruction.returnVoid()
                ))
            ),
            List.of(new IrDispatch(
                "javan_dispatch_java_lang_Runnable_run___V",
                IrType.VOID,
                dispatchParameters,
                List.of(new IrDispatchTarget("com/acme/Task", "task_run"))
            )),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "void javan_thread_run_target(void* target);",
            "void javan_thread_run_target(void* target) {",
            "javan_dispatch_java_lang_Runnable_run___V(target);"
        );
    }

    @Test
    void cCodegenEmitsThreadRunnableBridgePanicWhenRunnableDispatchIsAbsent() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                IrInstruction.returnVoid()
            ))),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "void javan_thread_run_target(void* target);",
            "void javan_thread_run_target(void* target) {",
            "javan_panic(\"Thread.start with Runnable target has no closed-world Runnable.run implementation\")"
        );
    }

    @Test
    void cCodegenEmitsLiveThreadDrainBeforeMainReturn() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                IrInstruction.returnVoid()
            ))),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains("javan_wait_for_non_current_threads();");
    }

    @Test
    void nativeLinkerFailsWhenSourceIsInvalid() throws Exception {
        final Path invalid = tempDir.resolve("invalid.c");
        final Path runtime = tempDir.resolve("runtime.c");
        Files.writeString(invalid, "int main( { return 0; }\n");
        Files.writeString(runtime, "");

        assertThatThrownBy(() -> new NativeLinker().link(tempDir, invalid, runtime, tempDir.resolve("out")))
            .isInstanceOf(IOException.class)
            .hasMessageContaining("Native link failed");
    }

    @Test
    void methodDescriptorRejectsUnsupportedShapes() {
        assertThatThrownBy(() -> MethodDescriptor.parse("bad"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Invalid method descriptor");
        assertThatThrownBy(() -> MethodDescriptor.parse("(Lbad)V"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Unsupported method parameter descriptor");
        assertThatThrownBy(() -> MethodDescriptor.parse("()Lbad"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Unsupported method return descriptor");
        assertThatThrownBy(() -> MethodDescriptor.parse("([)V"))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Unsupported method parameter descriptor");
        assertThatThrownBy(() -> MethodDescriptor.parse("()["))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Unsupported method return descriptor");
    }

    @Test
    void methodDescriptorParsesObjectAndArrayParameters() {
        final MethodDescriptor descriptor = MethodDescriptor.parse("(Lcom/acme/Point;[Ljava/lang/String;[I[Z[B[C[SZJFD)D");

        assertThat(descriptor.parameterTypes()).containsExactly(
            IrType.OBJECT,
            IrType.OBJECT,
            IrType.OBJECT,
            IrType.OBJECT,
            IrType.OBJECT,
            IrType.OBJECT,
            IrType.OBJECT,
            IrType.INT,
            IrType.LONG,
            IrType.FLOAT,
            IrType.DOUBLE
        );
        assertThat(descriptor.returnType()).isEqualTo(IrType.DOUBLE);
    }

    @Test
    void cCodegenEmitsPrimitivePrintlnVariants() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction("com/acme/Main", "main", "([Ljava/lang/String;)V", "main_symbol", IrType.VOID, List.of(), List.of(), List.of(
                IrInstruction.printlnBoolean(IrExpression.intLiteral(1)),
                IrInstruction.printlnFloat(IrExpression.floatLiteral(1.25f)),
                IrInstruction.printlnDouble(IrExpression.doubleLiteral(2.5))
            ))),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "javan_println_bool(1);",
            "javan_println_float(1.25);",
            "javan_println_double(2.5);"
        );
    }

    @Test
    void cCodegenEmitsPrimitiveArrayVariants() throws Exception {
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(new IrFunction(
                "com/acme/Main",
                "main",
                "([Ljava/lang/String;)V",
                "main_symbol",
                IrType.VOID,
                List.of(),
                List.of(
                    new IrLocal(IrType.OBJECT, "bytes"),
                    new IrLocal(IrType.OBJECT, "shorts"),
                    new IrLocal(IrType.OBJECT, "chars"),
                    new IrLocal(IrType.OBJECT, "longs"),
                    new IrLocal(IrType.OBJECT, "floats"),
                    new IrLocal(IrType.OBJECT, "doubles")
                ),
                List.of(
                    IrInstruction.assignObject("bytes", IrExpression.byteArrayAllocation(IrExpression.intLiteral(2))),
                    IrInstruction.assignObject("shorts", IrExpression.shortArrayAllocation(IrExpression.intLiteral(2))),
                    IrInstruction.assignObject("chars", IrExpression.charArrayAllocation(IrExpression.intLiteral(2))),
                    IrInstruction.assignObject("longs", IrExpression.longArrayAllocation(IrExpression.intLiteral(2))),
                    IrInstruction.assignObject("floats", IrExpression.floatArrayAllocation(IrExpression.intLiteral(2))),
                    IrInstruction.assignObject("doubles", IrExpression.doubleArrayAllocation(IrExpression.intLiteral(2))),
                    IrInstruction.assignArrayByte(IrExpression.objectLocal("bytes"), IrExpression.intLiteral(0), IrExpression.intLiteral(-2)),
                    IrInstruction.assignArrayShort(IrExpression.objectLocal("shorts"), IrExpression.intLiteral(0), IrExpression.intLiteral(300)),
                    IrInstruction.assignArrayChar(IrExpression.objectLocal("chars"), IrExpression.intLiteral(0), IrExpression.intLiteral(65)),
                    IrInstruction.assignArrayLong(IrExpression.objectLocal("longs"), IrExpression.intLiteral(0), IrExpression.longLiteral(7L)),
                    IrInstruction.assignArrayFloat(IrExpression.objectLocal("floats"), IrExpression.intLiteral(0), IrExpression.floatLiteral(1.25f)),
                    IrInstruction.assignArrayDouble(IrExpression.objectLocal("doubles"), IrExpression.intLiteral(0), IrExpression.doubleLiteral(2.5)),
                    IrInstruction.printlnInt(IrExpression.byteArrayLoad(IrExpression.objectLocal("bytes"), IrExpression.intLiteral(0))),
                    IrInstruction.printlnInt(IrExpression.shortArrayLoad(IrExpression.objectLocal("shorts"), IrExpression.intLiteral(0))),
                    IrInstruction.printlnInt(IrExpression.charArrayLoad(IrExpression.objectLocal("chars"), IrExpression.intLiteral(0))),
                    IrInstruction.printlnLong(IrExpression.longArrayLoad(IrExpression.objectLocal("longs"), IrExpression.intLiteral(0))),
                    IrInstruction.printlnFloat(IrExpression.floatArrayLoad(IrExpression.objectLocal("floats"), IrExpression.intLiteral(0))),
                    IrInstruction.printlnDouble(IrExpression.doubleArrayLoad(IrExpression.objectLocal("doubles"), IrExpression.intLiteral(0)))
                )
            )),
            "main_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "javan_expr_tmp_0 = javan_byte_array_new(2);",
            "bytes = javan_expr_tmp_0;",
            "javan_expr_tmp_0 = javan_short_array_new(2);",
            "shorts = javan_expr_tmp_0;",
            "javan_expr_tmp_0 = javan_char_array_new(2);",
            "chars = javan_expr_tmp_0;",
            "javan_expr_tmp_0 = javan_long_array_new(2);",
            "longs = javan_expr_tmp_0;",
            "javan_expr_tmp_0 = javan_float_array_new(2);",
            "floats = javan_expr_tmp_0;",
            "javan_expr_tmp_0 = javan_double_array_new(2);",
            "doubles = javan_expr_tmp_0;",
            "javan_byte_array_set(bytes, 0, -2);",
            "javan_short_array_set(shorts, 0, 300);",
            "javan_char_array_set(chars, 0, 65);",
            "javan_long_array_set(longs, 0, 7LL);",
            "javan_float_array_set(floats, 0, 1.25);",
            "javan_double_array_set(doubles, 0, 2.5);",
            "javan_println_int(javan_byte_array_get(bytes, 0));",
            "javan_println_int(javan_short_array_get(shorts, 0));",
            "javan_println_int(javan_char_array_get(chars, 0));",
            "javan_println_long(javan_long_array_get(longs, 0));",
            "javan_println_float(javan_float_array_get(floats, 0));",
            "javan_println_double(javan_double_array_get(doubles, 0));"
        );
    }

    @Test
    void methodDescriptorParsesObjectAndArrayReturns() {
        assertThat(MethodDescriptor.parse("()Ljava/lang/String;").returnType()).isEqualTo(IrType.OBJECT);
        assertThat(MethodDescriptor.parse("()[Ljava/lang/String;").returnType()).isEqualTo(IrType.OBJECT);
    }

    @Test
    void cCodegenPublishesArrayCopiesIntoRootedExpressionTemporaries() throws Exception {
        final IrFunction copyFunction = new IrFunction(
            "com/acme/Arrays",
            "copy",
            "([I)[I",
            "copy_array_symbol",
            IrType.OBJECT,
            List.of(new IrParameter(IrType.OBJECT, "source")),
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_arrays_copy_of_int",
                List.of(
                    IrExpression.objectLocal("source"),
                    IrExpression.arrayLength(IrExpression.objectLocal("source"))
                )
            )))
        );
        final IrFunction rangeFunction = new IrFunction(
            "com/acme/Arrays",
            "range",
            "([B)[B",
            "copy_range_symbol",
            IrType.OBJECT,
            List.of(new IrParameter(IrType.OBJECT, "source")),
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_arrays_copy_of_range_byte",
                List.of(
                    IrExpression.objectLocal("source"),
                    IrExpression.intLiteral(0),
                    IrExpression.intLiteral(1)
                )
            )))
        );
        final IrProgram program = new IrProgram(
            List.of(),
            List.of(copyFunction, rangeFunction),
            "copy_array_symbol"
        );

        final String generated = Files.readString(new CCodegen().generate(program, tempDir));

        assertThat(generated).contains(
            "void* javan_expr_tmp_0 = 0;",
            "(void**) &javan_expr_tmp_0",
            "javan_root_frame_push(javan_expr_roots, 1);",
            "javan_arrays_copy_of_int_into((void**) &javan_expr_tmp_0, source, javan_array_length(source));",
            "void* javan_return_value = javan_expr_tmp_0;",
            "javan_expr_tmp_0 = javan_arrays_copy_of_range_byte(source, 0, 1);"
        );
        assertThat(generated).doesNotContain(
            "javan_expr_tmp_0 = javan_arrays_copy_of_int(source, javan_array_length(source));",
            "javan_arrays_copy_of_range_byte_into"
        );
        assertThat(generated.indexOf("javan_root_frame_push(javan_expr_roots, 1);"))
            .isLessThan(generated.indexOf("javan_arrays_copy_of_int_into((void**) &javan_expr_tmp_0"));
    }

    @Test
    void cCodegenEmitsObjectCloneHelpersOnlyWhenUsed() throws Exception {
        final IrClass cloneableClass = new IrClass(
            "com/acme/Box",
            "javan_class_com_acme_Box",
            List.of(
                new IrField(IrType.INT, "baseCount", "field_javan_super_0"),
                new IrField(IrType.OBJECT, "payload", "field_javan_super_1"),
                new IrField(IrType.OBJECT, "label", "field_label")
            ),
            List.of(),
            List.of(),
            true
        );
        final IrClass nonCloneableClass = new IrClass(
            "com/acme/Other",
            "javan_class_com_acme_Other",
            List.of(),
            List.of(),
            List.of(),
            false
        );
        final IrFunction noCloneFunction = new IrFunction(
            "com/acme/Main",
            "main",
            "([Ljava/lang/String;)V",
            "main_symbol",
            IrType.VOID,
            List.of(),
            List.of(),
            List.of(IrInstruction.returnVoid())
        );
        final IrProgram noCloneProgram = new IrProgram(
            List.of(cloneableClass),
            List.of(noCloneFunction),
            "main_symbol"
        );

        final String noCloneGenerated = Files.readString(new CCodegen().generate(noCloneProgram, tempDir));

        assertThat(noCloneGenerated).doesNotContain("javan_generated_object_clone", "javan_clone_com_acme_Box");

        final IrFunction cloneFunction = new IrFunction(
            "com/acme/Box",
            "copy",
            "()Ljava/lang/Object;",
            "copy_symbol",
            IrType.OBJECT,
            List.of(new IrParameter(IrType.OBJECT, "self")),
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_generated_object_clone",
                List.of(IrExpression.objectLocal("self"))
            )))
        );
        final IrProgram cloneProgram = new IrProgram(
            List.of(cloneableClass, nonCloneableClass),
            List.of(cloneFunction),
            "copy_symbol"
        );

        final String cloneGenerated = Files.readString(new CCodegen().generate(cloneProgram, tempDir));

        assertThat(cloneGenerated).contains(
            "static void javan_generated_object_clone(void** result, void* value);",
            "static void javan_clone_com_acme_Box(void** result, void* value) {",
            "\tif (result == 0) {",
            "\t\tjavan_panic(\"invalid object clone result\");",
            "\tstruct javan_class_com_acme_Box* source = (struct javan_class_com_acme_Box*) value;",
            "\tstruct javan_class_com_acme_Box* copy = (struct javan_class_com_acme_Box*) 0;",
            "\tvoid** javan_clone_roots[] = {",
            "\t\t(void**) &source,",
            "\t\tresult",
            "\t};",
            "\tjavan_root_frame_push(javan_clone_roots, 2);",
            "\tjavan_runtime_lock_enter();",
            "\t*result = javan_new_com_acme_Box();",
            "\tcopy = (struct javan_class_com_acme_Box*) *result;",
            "\tcopy->field_javan_super_0 = source->field_javan_super_0;",
            "\tcopy->field_javan_super_1 = source->field_javan_super_1;",
            "\tcopy->field_label = source->field_label;",
            "\tjavan_runtime_lock_leave();",
            "\tjavan_root_frame_pop(javan_clone_roots);",
            "javan_generated_object_clone((void**) &javan_expr_tmp_0, self);",
            "\tif (header->_javan_runtime_state != 0 || header->_javan_runtime_kind != 0) {",
            "\t\tjavan_panic(\"runtime-attached object clone is not supported\");",
            "\t\tcase 1:",
            "\t\t\tjavan_clone_com_acme_Box(result, value);",
            "\t\t\treturn;",
            "\t\tdefault:",
            "\t\t\tjavan_panic(\"CloneNotSupportedException\");"
        );
        assertThat(cloneGenerated).doesNotContain("\t*result = (void*) 0;");
        assertThat(cloneGenerated.indexOf("\tjavan_root_frame_push(javan_clone_roots, 2);"))
            .isLessThan(cloneGenerated.indexOf("\tjavan_runtime_lock_enter();"));
        assertThat(cloneGenerated.indexOf("\tjavan_runtime_lock_enter();"))
            .isLessThan(cloneGenerated.indexOf("\t*result = javan_new_com_acme_Box();"));
        assertThat(cloneGenerated.indexOf("\tcopy->field_javan_super_0 = source->field_javan_super_0;"))
            .isLessThan(cloneGenerated.indexOf("\tjavan_runtime_lock_leave();"));
        assertThat(cloneGenerated.indexOf("\tcopy->field_javan_super_1 = source->field_javan_super_1;"))
            .isLessThan(cloneGenerated.indexOf("\tjavan_runtime_lock_leave();"));
        assertThat(cloneGenerated.indexOf("\tcopy->field_label = source->field_label;"))
            .isLessThan(cloneGenerated.indexOf("\tjavan_runtime_lock_leave();"));
        assertThat(cloneGenerated.indexOf("\tjavan_runtime_lock_leave();"))
            .isLessThan(cloneGenerated.indexOf("\tjavan_root_frame_pop(javan_clone_roots);"));
        assertThat(cloneGenerated.indexOf("javan_root_frame_push(javan_expr_roots, 1);"))
            .isLessThan(cloneGenerated.indexOf("javan_generated_object_clone((void**) &javan_expr_tmp_0, self);"));
    }

    @Test
    void cCodegenEmitsClassForNameTableOnlyWhenUsed() throws Exception {
        final IrClass classInfo = new IrClass(
            "com/acme/Main",
            "javan_class_com_acme_Main",
            List.of(),
            List.of(),
            List.of(),
            false
        );
        final IrFunction plain = new IrFunction(
            "com/acme/Main",
            "main",
            "()V",
            "main_symbol",
            IrType.VOID,
            List.of(),
            List.of(),
            List.of(IrInstruction.returnVoid())
        );
        final String plainGenerated = Files.readString(new CCodegen().generate(
            new IrProgram(List.of(classInfo), List.of(plain), "main_symbol"),
            tempDir.resolve("plain-class-lookup")
        ));

        assertThat(plainGenerated).doesNotContain("javan_generated_class_for_name");

        final IrFunction lookup = new IrFunction(
            "com/acme/Main",
            "lookup",
            "(Ljava/lang/String;)Ljava/lang/Class;",
            "lookup_symbol",
            IrType.OBJECT,
            List.of(new IrParameter(IrType.OBJECT, "name")),
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_generated_class_for_name",
                List.of(IrExpression.objectLocal("name"))
            )))
        );
        final String lookupGenerated = Files.readString(new CCodegen().generate(
            new IrProgram(List.of(classInfo), List.of(lookup), "lookup_symbol"),
            tempDir.resolve("used-class-lookup")
        ));

        assertThat(lookupGenerated).contains(
            "JAVAN_PROGRAM_LINKAGE void* javan_generated_class_for_name(void* name_value) {",
            "javan_string_equals(name, \"com.acme.Main\")",
            "return javan_runtime_class_for_name_known(name_value);"
        );
    }

    @Test
    void cCodegenEmitsMethodMetadataOnlyForReachableLookupKinds() throws Exception {
        final IrClass classInfo = new IrClass(
            "com/acme/Main",
            "javan_class_com_acme_Main",
            List.of(),
            List.of(),
            List.of(),
            false
        );
        final IrFunction plain = new IrFunction(
            "com/acme/Main",
            "main",
            "()V",
            "main_symbol",
            IrType.VOID,
            List.of(),
            List.of(),
            List.of(IrInstruction.returnVoid())
        );
        final List<IrReflectedClass> metadata = List.of(new IrReflectedClass(
            "com/acme/Main",
            List.of(new IrMethodMetadata(
                "com/acme/Main", "com/acme/Main", "main", List.of(), "V", 9, true, true, List.of()
            ))
        ));
        final IrProgram plainProgram = new IrProgram(
            List.of(classInfo), List.of(plain), List.of(), "main_symbol", List.of(), Map.of(), Map.of(),
            Map.of("com/acme/Main", 1), metadata
        );

        final String plainGenerated = Files.readString(new CCodegen().generate(
            plainProgram, tempDir.resolve("plain-method-lookup")
        ));

        assertThat(plainGenerated).doesNotContain(
            "JavanMethodMetadata",
            "javan_generated_class_get_declared_method",
            "javan_generated_class_get_method"
        );

        final IrFunction lookup = new IrFunction(
            "com/acme/Main",
            "lookup",
            "()Ljava/lang/reflect/Method;",
            "lookup_symbol",
            IrType.OBJECT,
            List.of(),
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_generated_class_get_declared_method",
                List.of(IrExpression.objectNull(), IrExpression.objectNull(), IrExpression.objectNull())
            )))
        );
        final IrProgram lookupProgram = new IrProgram(
            List.of(classInfo), List.of(lookup), List.of(), "lookup_symbol", List.of(), Map.of(), Map.of(),
            Map.of("com/acme/Main", 1), metadata
        );

        final String lookupGenerated = Files.readString(new CCodegen().generate(
            lookupProgram, tempDir.resolve("used-method-lookup")
        ));

        assertThat(lookupGenerated).contains(
            "static const JavanMethodMetadata javan_method_metadata_0 = ",
            "{JAVAN_METHOD_METADATA_MAGIC, 0, 9, 1, 1, 0, NULL, \"main\", \"com.acme.Main\", \"com.acme.Main\", \"void\", NULL}",
            "JAVAN_PROGRAM_LINKAGE void* javan_generated_class_get_declared_method("
        ).doesNotContain("javan_generated_class_get_method");

        final IrMethodMetadata inherited = new IrMethodMetadata(
            "com/acme/Base", "com/acme/Base", "work", List.of("I"), "[Ljava/lang/String;", 1, true, true,
            List.of()
        );
        final IrProgram publicProgram = new IrProgram(
            List.of(classInfo),
            List.of(new IrFunction(
                "com/acme/Main",
                "publicLookup",
                "()Ljava/lang/reflect/Method;",
                "public_lookup_symbol",
                IrType.OBJECT,
                List.of(),
                List.of(),
                List.of(IrInstruction.returnObject(IrExpression.objectCall(
                    "javan_generated_class_get_method",
                    List.of(IrExpression.objectNull(), IrExpression.objectNull(), IrExpression.objectNull())
                )))
            )),
            List.of(),
            "public_lookup_symbol",
            List.of(),
            Map.of(),
            Map.of(),
            Map.of("com/acme/Main", 1),
            List.of(new IrReflectedClass("com/acme/Main", List.of(), List.of(inherited)))
        );

        final String publicGenerated = Files.readString(new CCodegen().generate(
            publicProgram, tempDir.resolve("public-method-lookup")
        ));

        assertThat(publicGenerated).contains(
            "static const char* javan_method_parameter_types_0[] = {\"int\"};",
            "static const JavanMethodMetadata javan_method_metadata_0 = ",
            "{JAVAN_METHOD_METADATA_MAGIC, 1, 1, 1, 1, 0, NULL, \"work\", \"com.acme.Base\", \"com.acme.Base\", \"[Ljava.lang.String;\", javan_method_parameter_types_0}",
            "JAVAN_PROGRAM_LINKAGE void* javan_generated_class_get_method("
        ).doesNotContain("javan_generated_class_get_declared_method");
    }
}
