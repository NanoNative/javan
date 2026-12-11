package javan;

import javan.analysis.EntryPoint;
import javan.classfile.ClassFile;
import javan.classfile.CodeAttribute;
import javan.classfile.CodeException;
import javan.classfile.FieldInfo;
import javan.classfile.FieldRef;
import javan.classfile.Instruction;
import javan.classfile.MethodInfo;
import javan.classfile.MethodRef;
import javan.verify.Diagnostic;
import javan.verify.StaticVerifier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.parallel.ExecutionMode.CONCURRENT;

@Execution(CONCURRENT)
final class EntryAnchoredTypedHandlerAdmissionTest {
    private static final CodeException HANDLER =
        new CodeException(0, 14, 15, Optional.of("java/lang/RuntimeException"));

    @Test
    void acceptsCanonicalEntryAnchoredTypedHandler() {
        assertThat(verify(canonicalInstructions(), List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .doesNotContain("JAVAN014");
    }

    @Test
    void acceptsApplicationDoubleReturnConvertedToInt() {
        assertThat(verifyApplicationDoubleToInt())
            .extracting(Diagnostic::code)
            .doesNotContain("JAVAN014");
    }

    @Test
    void rejectsMultipleHandlers() {
        assertThat(verify(
            canonicalInstructions(),
            List.of(HANDLER, new CodeException(0, 14, 15, Optional.of("java/lang/Exception"))),
            2,
            2
        )).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void acceptsCatchAllHandlerThatReturnsAfterFailure() {
        assertThat(verify(
            canonicalInstructions(),
            List.of(new CodeException(0, 14, 15, Optional.empty())),
            2,
            2
        )).extracting(Diagnostic::code).doesNotContain("JAVAN014");
    }

    @Test
    void rejectsApplicationCatchType() {
        assertThat(verify(
            canonicalInstructions(),
            List.of(new CodeException(0, 14, 15, Optional.of("com/acme/Failure"))),
            2,
            2
        )).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void rejectsNonEntryProtectedRange() {
        assertThat(verify(
            canonicalInstructions(),
            List.of(new CodeException(1, 14, 15, Optional.of("java/lang/RuntimeException"))),
            2,
            2
        )).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void rejectsEmptyProtectedRange() {
        assertThat(verify(
            canonicalInstructions(),
            List.of(new CodeException(0, 0, 15, Optional.of("java/lang/RuntimeException"))),
            2,
            2
        )).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void rejectsHandlerInsideProtectedRange() {
        assertThat(verify(
            canonicalInstructions(),
            List.of(new CodeException(0, 15, 14, Optional.of("java/lang/RuntimeException"))),
            2,
            2
        )).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void rejectsOversizedOperandStack() {
        assertThat(verify(canonicalInstructions(), List.of(HANDLER), 65, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsOversizedLocalTable() {
        assertThat(verify(canonicalInstructions(), List.of(HANDLER), 2, 257))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsHandlerWithoutCatchStore() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 15, plain(15, 0, "nop"));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsOverwrittenCatchLocal() {
        final List<Instruction> instructions = List.of(
            plain(0, 42, "aload_0"),
            string(1, "cipher"),
            invoke(3, 185, "invokeinterface", new MethodRef(
                "java/util/Map",
                "get",
                "(Ljava/lang/Object;)Ljava/lang/Object;"
            )),
            classInstruction(8, "java/lang/String"),
            invoke(11, 184, "invokestatic", new MethodRef(
                "java/lang/Long",
                "parseLong",
                "(Ljava/lang/String;)J"
            )),
            plain(14, 173, "lreturn"),
            plain(15, 76, "astore_1"),
            plain(16, 1, "aconst_null"),
            plain(17, 76, "astore_1"),
            plain(18, 9, "lconst_0"),
            plain(19, 173, "lreturn")
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsProtectedRangeWithoutTypedSite() {
        final List<Instruction> instructions = List.of(
            plain(0, 42, "aload_0"),
            string(1, "cipher"),
            plain(3, 87, "pop"),
            plain(4, 87, "pop"),
            plain(5, 9, "lconst_0"),
            plain(14, 173, "lreturn"),
            plain(15, 76, "astore_1"),
            plain(16, 9, "lconst_0"),
            plain(17, 173, "lreturn")
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsClassNameCallWhenBranchCanBypassClassLookup() {
        final List<Instruction> instructions = List.of(
            plain(0, 3, "iconst_0"),
            branch(1, 153, "ifeq", 8),
            plain(4, 1, "aconst_null"),
            branch(5, 167, "goto", 13),
            string(8, "java.lang.String"),
            invoke(10, 184, "invokestatic", new MethodRef(
                "java/lang/Class", "forName", "(Ljava/lang/String;)Ljava/lang/Class;"
            )),
            invoke(13, 182, "invokevirtual", new MethodRef(
                "java/lang/Class", "getName", "()Ljava/lang/String;"
            )),
            plain(16, 87, "pop"),
            plain(17, 9, "lconst_0"),
            plain(18, 173, "lreturn"),
            plain(19, 76, "astore_1"),
            plain(20, 9, "lconst_0"),
            plain(21, 173, "lreturn")
        );
        final CodeException handler =
            new CodeException(8, 16, 19, Optional.of("java/lang/ClassNotFoundException"));

        assertThat(verify(instructions, List.of(handler), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void acceptsIsolatedFinalStaticReceiverInTypedCatch() {
        final List<Instruction> instructions = List.of(
            plain(0, 0, "nop"),
            staticRandom(1),
            plain(4, 3, "iconst_0"),
            invoke(5, 182, "invokevirtual", new MethodRef(
                "java/security/SecureRandom", "nextInt", "(I)I"
            )),
            plain(8, 87, "pop"),
            plain(9, 177, "return"),
            plain(10, 75, "astore_0"),
            plain(11, 177, "return")
        );
        assertThat(verifyStaticFinal(instructions, new CodeException(
            1, 8, 10, Optional.of("java/lang/IllegalArgumentException")
        ))).extracting(Diagnostic::code).doesNotContain("JAVAN014");
    }

    @Test
    void rejectsBranchThatBypassesFinalStaticReceiver() {
        final List<Instruction> instructions = List.of(
            plain(0, 1, "aconst_null"),
            branch(1, 167, "goto", 7),
            staticRandom(4),
            plain(7, 3, "iconst_0"),
            invoke(8, 182, "invokevirtual", new MethodRef(
                "java/security/SecureRandom", "nextInt", "(I)I"
            )),
            plain(11, 87, "pop"),
            plain(12, 177, "return"),
            plain(13, 75, "astore_0"),
            plain(14, 177, "return")
        );
        assertThat(verifyStaticFinal(instructions, new CodeException(
            4, 11, 13, Optional.of("java/lang/IllegalArgumentException")
        ))).extracting(Diagnostic::code).contains("JAVAN014");
    }

    @Test
    void rejectsBranchInsideProtectedRange() {
        final List<Instruction> instructions = List.of(
            branch(0, 167, "goto", 14),
            plain(3, 0, "nop"),
            plain(14, 173, "lreturn"),
            plain(15, 76, "astore_1"),
            plain(16, 9, "lconst_0"),
            plain(17, 173, "lreturn")
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsAthrowInsideProtectedRange() {
        final List<Instruction> instructions = List.of(
            plain(0, 42, "aload_0"),
            string(1, "cipher"),
            invoke(3, 185, "invokeinterface", new MethodRef(
                "java/util/Map",
                "get",
                "(Ljava/lang/Object;)Ljava/lang/Object;"
            )),
            plain(8, 191, "athrow"),
            plain(14, 173, "lreturn"),
            plain(15, 76, "astore_1"),
            plain(16, 9, "lconst_0"),
            plain(17, 173, "lreturn")
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsMonitorInsideProtectedRange() {
        final List<Instruction> instructions = replace(
            canonicalInstructions(),
            11,
            plain(11, 194, "monitorenter")
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsConstructorInsideProtectedRange() {
        final List<Instruction> instructions = replace(
            canonicalInstructions(),
            11,
            invoke(11, 183, "invokespecial", new MethodRef("com/acme/Main", "<init>", "()V"))
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsFieldReadInsideProtectedRange() {
        final List<Instruction> instructions = replace(
            canonicalInstructions(),
            11,
            plain(11, 180, "getfield")
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsLocalMutationBeforeFinalTypedSite() {
        final List<Instruction> instructions = List.of(
            plain(0, 42, "aload_0"),
            string(1, "cipher"),
            invoke(3, 185, "invokeinterface", new MethodRef(
                "java/util/Map",
                "get",
                "(Ljava/lang/Object;)Ljava/lang/Object;"
            )),
            classInstruction(8, "java/lang/String"),
            plain(11, 76, "astore_1"),
            plain(12, 43, "aload_1"),
            invoke(13, 184, "invokestatic", new MethodRef(
                "java/lang/Long",
                "parseLong",
                "(Ljava/lang/String;)J"
            )),
            plain(16, 173, "lreturn"),
            plain(17, 77, "astore_2"),
            plain(18, 9, "lconst_0"),
            plain(19, 173, "lreturn")
        );
        final CodeException handler =
            new CodeException(0, 16, 17, Optional.of("java/lang/RuntimeException"));

        assertThat(verify(instructions, List.of(handler), 2, 3))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsOperandStackCategoryMismatch() {
        final List<Instruction> instructions = replace(
            canonicalInstructions(),
            0,
            plain(0, 3, "iconst_0")
        );

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForDefaultedMapLookup() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/Map", "getOrDefault", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapMembership() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/Map", "containsKey", "(Ljava/lang/Object;)Z")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapPutIfAbsent() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/Map", "putIfAbsent", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapRemoval() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/Map", "remove", "(Ljava/lang/Object;)Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapReplacement() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/Map", "replace", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapPutAll() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/Map", "putAll", "(Ljava/util/Map;)V")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapCopyOf() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/Map", "copyOf", "(Ljava/util/Map;)Ljava/util/Map;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapSingleEntryFactory() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapPairFactory() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMultiEntryMapFactory() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/Map", "of", "(Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Map;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForMapEntryArrayFactory() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/Map", "ofEntries", "([Ljava/util/Map$Entry;)Ljava/util/Map;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForSetFactory() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/Set", "of", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/Set;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForSetCopyOf() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/Set", "copyOf", "(Ljava/util/Collection;)Ljava/util/Set;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForListCopyOf() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/List", "copyOf", "(Ljava/util/Collection;)Ljava/util/List;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForListFactory() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 184, "invokestatic",
            new MethodRef("java/util/List", "of", "(Ljava/lang/Object;)Ljava/util/List;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForListEndpoint() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/List", "getFirst", "()Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForIndexedListGet() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/List", "get", "(I)Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForIndexedListSet() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/List", "set", "(ILjava/lang/Object;)Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForIndexedListRemove() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/List", "remove", "(I)Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForListEndpointRemove() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/List", "removeFirst", "()Ljava/lang/Object;")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsInvalidTypedHandlerForListEndpointAdd() {
        final List<Instruction> instructions = replace(canonicalInstructions(), 3, invoke(3, 185, "invokeinterface",
            new MethodRef("java/util/List", "addLast", "(Ljava/lang/Object;)V")));

        assertThat(verify(instructions, List.of(HANDLER), 2, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    @Test
    void rejectsDeclaredMaxStackBelowObservedWidth() {
        assertThat(verify(canonicalInstructions(), List.of(HANDLER), 1, 2))
            .extracting(Diagnostic::code)
            .contains("JAVAN014");
    }

    private static List<Diagnostic> verify(
        final List<Instruction> instructions,
        final List<CodeException> handlers,
        final int maxStack,
        final int maxLocals
    ) {
        final MethodInfo method = new MethodInfo(
            0x0008,
            "parse",
            "(Ljava/util/Map;)J",
            Optional.of(new CodeAttribute(
                maxStack,
                maxLocals,
                new byte[16],
                handlers.size(),
                handlers,
                instructions
            ))
        );
        final ClassFile classFile = new ClassFile(
            69,
            "com/acme/Main",
            "java/lang/Object",
            0x0011,
            List.of(),
            List.of(),
            List.of(method),
            Path.of("Main.class"),
            true
        );
        return new StaticVerifier().verify(
            Map.of(classFile.name(), classFile),
            List.of(new EntryPoint(classFile.name(), method.name(), method.descriptor()))
        );
    }

    private static List<Diagnostic> verifyStaticFinal(
        final List<Instruction> instructions,
        final CodeException handler
    ) {
        final MethodInfo method = new MethodInfo(
            0x0008, "test", "()V", Optional.of(new CodeAttribute(
                2, 1, new byte[16], 1, List.of(handler), instructions
            ))
        );
        final ClassFile classFile = new ClassFile(
            69, "com/acme/Main", "java/lang/Object", 0x0011, List.of(),
            List.of(new FieldInfo(0x0018, "RANDOM", "Ljava/security/SecureRandom;")),
            List.of(method), Path.of("Main.class"), true
        );
        return new StaticVerifier().verify(
            Map.of(classFile.name(), classFile),
            List.of(new EntryPoint(classFile.name(), method.name(), method.descriptor()))
        );
    }

    private static Instruction staticRandom(final int offset) {
        return new Instruction(
            offset, 178, "getstatic", new byte[]{0, 1}, Optional.empty(),
            Optional.of(new FieldRef("com/acme/Main", "RANDOM", "Ljava/security/SecureRandom;")),
            Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty(), Optional.empty()
        );
    }

    private static List<Diagnostic> verifyApplicationDoubleToInt() {
        final MethodInfo parse = new MethodInfo(
            0x0008,
            "parse",
            "()I",
            Optional.of(new CodeAttribute(
                2,
                1,
                new byte[8],
                1,
                List.of(new CodeException(0, 4, 5, Optional.of("java/lang/IllegalArgumentException"))),
                List.of(
                    invoke(0, 184, "invokestatic", new MethodRef("com/acme/Main", "value", "()D")),
                    plain(3, 142, "d2i"),
                    plain(4, 172, "ireturn"),
                    plain(5, 75, "astore_0"),
                    plain(6, 2, "iconst_m1"),
                    plain(7, 172, "ireturn")
                )
            ))
        );
        final MethodInfo value = new MethodInfo(
            0x0008,
            "value",
            "()D",
            Optional.of(new CodeAttribute(
                2,
                0,
                new byte[2],
                0,
                List.of(),
                List.of(plain(0, 14, "dconst_0"), plain(1, 175, "dreturn"))
            ))
        );
        final ClassFile classFile = new ClassFile(
            69,
            "com/acme/Main",
            "java/lang/Object",
            0x0011,
            List.of(),
            List.of(),
            List.of(parse, value),
            Path.of("Main.class"),
            true
        );
        return new StaticVerifier().verify(
            Map.of(classFile.name(), classFile),
            List.of(new EntryPoint(classFile.name(), parse.name(), parse.descriptor()))
        );
    }

    private static List<Instruction> canonicalInstructions() {
        return List.of(
            plain(0, 42, "aload_0"),
            string(1, "cipher"),
            invoke(3, 185, "invokeinterface", new MethodRef(
                "java/util/Map",
                "get",
                "(Ljava/lang/Object;)Ljava/lang/Object;"
            )),
            classInstruction(8, "java/lang/String"),
            invoke(11, 184, "invokestatic", new MethodRef(
                "java/lang/Long",
                "parseLong",
                "(Ljava/lang/String;)J"
            )),
            plain(14, 173, "lreturn"),
            plain(15, 76, "astore_1"),
            plain(16, 9, "lconst_0"),
            plain(17, 173, "lreturn")
        );
    }

    private static List<Instruction> replace(
        final List<Instruction> instructions,
        final int offset,
        final Instruction replacement
    ) {
        final List<Instruction> result = new ArrayList<>();
        for (final Instruction instruction : instructions) {
            result.add(instruction.offset() == offset ? replacement : instruction);
        }
        return List.copyOf(result);
    }

    private static Instruction branch(
        final int offset,
        final int opcode,
        final String mnemonic,
        final int target
    ) {
        final int displacement = target - offset;
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[]{(byte) (displacement >>> 8), (byte) displacement},
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }

    private static Instruction invoke(
        final int offset,
        final int opcode,
        final String mnemonic,
        final MethodRef methodRef
    ) {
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

    private static Instruction string(final int offset, final String value) {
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

    private static Instruction classInstruction(final int offset, final String className) {
        return new Instruction(
            offset,
            192,
            "checkcast",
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

    private static Instruction plain(final int offset, final int opcode, final String mnemonic) {
        return new Instruction(
            offset,
            opcode,
            mnemonic,
            new byte[0],
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()
        );
    }
}
