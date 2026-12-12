package javan.codegen;

import javan.ir.IrFunction;
import javan.analysis.CMethodSymbols;
import javan.analysis.EntryPoint;
import javan.ir.IrMaterializedLambdaTarget;
import javan.build.AbiType;
import javan.build.ExportedMethod;
import javan.build.NativeInteropConfig;
import javan.classfile.MethodRef;
import javan.ir.IrClass;
import javan.ir.IrDispatch;
import javan.ir.IrDispatchTarget;
import javan.ir.IrExpression;
import javan.ir.IrFieldMetadata;
import javan.ir.IrInstruction;
import javan.ir.IrMethodMetadata;
import javan.ir.IrProgram;
import javan.ir.IrReflectedClass;
import javan.ir.IrSourceLocation;
import javan.ir.IrType;
import javan.optimizer.EscapeAnalyzer;
import javan.util.Files2;
import javan.util.Strings2;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Emits portable C for the initial javan IR profile.
 */
public final class CCodegen {
    private static final EscapeAnalyzer.StackAllocationSite[] NO_STACK_ALLOCATIONS =
        new EscapeAnalyzer.StackAllocationSite[0];
    private static final int PROGRAM_UNIT_BUCKETS = 64;
    private static final String PROGRAM_HEADER = "javan_program.h";
    private static final String PROGRAM_MANIFEST = "javan_program.sources";
    private static final String PROGRAM_MANIFEST_VERSION = "javan-generated-sources-v1";
    private static final String GENERATED_METHOD_INVOKE_SYMBOL = "javan_generated_method_invoke";
    private static final String RUNNABLE_RUN_DISPATCH_SYMBOL = BytecodeToIR.dispatchSymbol(new MethodRef("java/lang/Runnable", "run", "()V"));
    private static final String HTTP_HANDLER_HANDLE_DISPATCH_SYMBOL = BytecodeToIR.dispatchSymbol(
        new MethodRef("com/sun/net/httpserver/HttpHandler", "handle", "(Lcom/sun/net/httpserver/HttpExchange;)V")
    );
    private static final String MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL = "javan_materialized_lambda_apply_object";
    private static final String MATERIALIZED_LAMBDA_LONG_OBJECT_APPLY_SYMBOL = "javan_materialized_lambda_apply_long_object";
    private static final String MATERIALIZED_LAMBDA_OBJECT2_APPLY_SYMBOL = "javan_materialized_lambda_apply_object2";
    private static final String MATERIALIZED_LAMBDA_SUPPLIER_APPLY_SYMBOL = "javan_materialized_lambda_apply_supplier";
    private static final String MATERIALIZED_LAMBDA_BOOLEAN_APPLY_SYMBOL = "javan_materialized_lambda_apply_boolean";
    private static final String MATERIALIZED_LAMBDA_VOID_APPLY_SYMBOL = "javan_materialized_lambda_apply_void";
    private static final String MATERIALIZED_LAMBDA_VOID2_APPLY_SYMBOL = "javan_materialized_lambda_apply_void2";
    private static final String EXACT_ENUM_LOOKUP_SYMBOL = "javan_exact_enum_lookup";
    private static final String EXACT_CATCH_NULL_APPLY_SYMBOL = "javan_exact_catch_null_apply";
    private static final String EXACT_TEMPORAL_OF_UNSUPPORTED_SYMBOL = "javan_exact_temporal_of_unsupported";
    private static final String EXACT_TEMPORAL_STRING_BRIDGE_UNSUPPORTED_SYMBOL = "javan_exact_temporal_string_bridge_unsupported";
    private static final String EXACT_CALENDAR_OF_MILLIS_UNSUPPORTED_SYMBOL = "javan_exact_calendar_of_millis_unsupported";
    private static final String EXACT_CALENDAR_OF_DATE_UNSUPPORTED_SYMBOL = "javan_exact_calendar_of_date_unsupported";
    private static final String EXACT_CALENDAR_OF_LOCAL_TIME_UNSUPPORTED_SYMBOL = "javan_exact_calendar_of_local_time_unsupported";
    private static final String EXACT_THROWABLE_STRING_OF_UNSUPPORTED_SYMBOL = "javan_exact_throwable_string_of_unsupported";
    private static final String TEMPORAL_CONVERSION_LAMBDA_UNSUPPORTED_SYMBOL = "javan_temporal_conversion_lambda_unsupported";
    private static final String GENERATED_ENUM_BY_NAME_SYMBOL = "javan_generated_enum_by_name";
    private static final String GENERATED_ENUM_BY_ORDINAL_SYMBOL = "javan_generated_enum_by_ordinal";
    private static final String GENERATED_OBJECT_CLONE_SYMBOL = "javan_generated_object_clone";
    private static final String OBJECT_EQUALS_DISPATCH = BytecodeToIR.dispatchSymbol(
        new MethodRef("java/lang/Object", "equals", "(Ljava/lang/Object;)Z")
    );
    private static final String RECORD_REFERENCE_EQUALS_DISPATCH = "javan_dispatch_record_reference_equals";
    private static final String COLLECTION_EQUALS_DISPATCH = BytecodeToIR.COLLECTION_EQUALS_DISPATCH;
    private static final String RECORD_REFERENCE_HASH_CODE_DISPATCH = "javan_dispatch_record_reference_hash_code";
    private static final String FALLIBLE_APPLY_METHOD_NAME = "applyWithException";

    /**
     * Writes the generated C program.
     *
     * @param program IR program
     * @param generatedDirectory output directory
     * @return generated main C file
     * @throws IOException when writing fails
     */
    public Path generate(final IrProgram program, final Path generatedDirectory) throws IOException {
        return generate(program, generatedDirectory, NativeInteropConfig.empty());
    }

    /**
     * Writes the generated C program with declared native imports.
     *
     * @param program IR program
     * @param generatedDirectory output directory
     * @param nativeInterop declared native imports
     * @return generated main C file
     * @throws IOException when writing fails
     * @throws IllegalArgumentException when a native import descriptor is unsupported
     */
    public Path generate(
        final IrProgram program,
        final Path generatedDirectory,
        final NativeInteropConfig nativeInterop
    ) throws IOException {
        return generate(
            program,
            generatedDirectory,
            nativeInterop,
            new EscapeAnalyzer.StackAllocationPlan(List.of())
        );
    }

    /**
     * Writes the generated C program with declared native imports and proven stack allocations.
     *
     * @param program IR program
     * @param generatedDirectory output directory
     * @param nativeInterop declared native imports
     * @param stackAllocations proven release stack allocations
     * @return generated main C file
     * @throws IOException when writing fails
     * @throws IllegalArgumentException when a native import descriptor is unsupported
     */
    public Path generate(
        final IrProgram program,
        final Path generatedDirectory,
        final NativeInteropConfig nativeInterop,
        final EscapeAnalyzer.StackAllocationPlan stackAllocations
    ) throws IOException {
        validateNativeWrapperNamespace(program, nativeInterop);
        validateImportedNativeDescriptors(nativeInterop);
        final NativeWrapperSymbols nativeWrapperSymbols = NativeWrapperSymbols.create(nativeInterop);
        final CodegenFeatures features = codegenFeatures(program);
        final List<String> objectResultSymbols = objectResultSymbols(program, features);
        final StringBuilder c = new StringBuilder();
        c.append("#include \"javan_runtime.h\"").append(System.lineSeparator());
        c.append("#define JAVAN_PROGRAM_LINKAGE static").append(System.lineSeparator());
        c.append("#define JAVAN_PROGRAM_MAIN main").append(System.lineSeparator());
        if (features.nonFiniteFloatingLiteral()) {
            c.append("#include <math.h>").append(System.lineSeparator());
        }
        c.append("#include <stddef.h>").append(System.lineSeparator());
        c.append("#include <stdio.h>").append(System.lineSeparator()).append(System.lineSeparator());
        emitObjectHeader(c);
        for (final IrClass classInfo : program.classes()) {
            emitStruct(classInfo, c);
        }
        if (!program.classes().isEmpty()) {
            c.append(System.lineSeparator());
        }
        emitTypeDescriptors(program, features, c);
        c.append(System.lineSeparator());
        if (features.methodMetadata()) {
            emitMethodMetadata(program, c);
            c.append(System.lineSeparator());
        }
        final boolean emittedStaticFields = emitStaticFields(program, c);
        if (emittedStaticFields) {
            c.append(System.lineSeparator());
        }
        emitStaticRootInventory(program, c);
        c.append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            c.append("static void* ")
                .append(allocatorSymbol(classInfo.jvmName()))
                .append("(void);")
                .append(System.lineSeparator());
        }
        for (final IrFunction function : program.functions()) {
            if (!function.symbol().equals(program.entryFunction()) || features.methodInvocation()) {
                emitSignature(function, c, true);
                c.append(";").append(System.lineSeparator());
            }
        }
        emitImportedNativeSignatures(nativeInterop, nativeWrapperSymbols, c);
        for (final IrDispatch dispatch : program.dispatches()) {
            emitDispatchSignature(dispatch, c);
            c.append(";").append(System.lineSeparator());
        }
        emitClassInitializationPrototypes(program, c);
        emitRuntimeHelperPrototypes(features, c);
        if (features.methodInvocation()) {
            c.append("static void ").append(GENERATED_METHOD_INVOKE_SYMBOL)
                .append("(void** result, void* method, void* target, void* arguments, void* caller, void* caller_nest);")
                .append(System.lineSeparator());
        }
        if (features.constructorLookup()) {
            c.append("static void javan_generated_class_get_declared_constructor(void** result, void* type, void* parameters, int public_only);\n");
        }
        if (features.constructorInvocation()) {
            c.append("static void javan_generated_constructor_invoke(void** result, void* constructor, void* arguments, void* caller, void* caller_nest);\n");
        }
        if (!program.materializedLambdaTargets().isEmpty()) {
            c.append("static void ").append(MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, void* arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_LONG_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, int64_t arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_OBJECT2_APPLY_SYMBOL).append("(void** result, void* self, void* first_arg, void* second_arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_SUPPLIER_APPLY_SYMBOL).append("(void** result, void* self);").append(System.lineSeparator());
            c.append("static int ").append(MATERIALIZED_LAMBDA_BOOLEAN_APPLY_SYMBOL).append("(void* self, void* arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_VOID_APPLY_SYMBOL).append("(void* self, void* arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_VOID2_APPLY_SYMBOL).append("(void* self, void* first_arg, void* second_arg);").append(System.lineSeparator());
        }
        c.append(System.lineSeparator());
        emitAllocators(program, c);
        emitGeneratedObjectHelpers(program, features, c);
        if (features.classForName()) {
            emitClassForNameHelper(program, c);
        }
        if (features.declaredFieldMetadata()) {
            emitFieldLookupHelper(program, c);
        }
        if (features.declaredFieldsEnumeration()) {
            emitFieldEnumerationHelper(program, c);
        }
        if (features.fieldGetObject()) {
            emitFieldObjectAccessHelper(program, c);
        }
        if (features.fieldSetObject()) {
            emitFieldObjectSetHelper(program, c);
        }
        if (features.fieldGetInt()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_int");
        }
        if (features.fieldGetBoolean()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_boolean");
        }
        if (features.fieldGetByte()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_byte");
        }
        if (features.fieldGetShort()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_short");
        }
        if (features.fieldGetChar()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_char");
        }
        if (features.fieldGetLong()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_long");
        }
        if (features.fieldGetDouble()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_double");
        }
        if (features.fieldGetFloat()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_float");
        }
        if (features.fieldSetInt()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_int");
        }
        if (features.fieldSetBoolean()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_boolean");
        }
        if (features.fieldSetByte()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_byte");
        }
        if (features.fieldSetShort()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_short");
        }
        if (features.fieldSetChar()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_char");
        }
        if (features.fieldSetLong()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_long");
        }
        if (features.fieldSetDouble()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_double");
        }
        if (features.fieldSetFloat()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_float");
        }
        if (features.declaredMethodMetadata()) {
            emitMethodLookupHelper(program, c, true);
        }
        if (features.publicMethodMetadata()) {
            emitMethodLookupHelper(program, c, false);
        }
        if (features.methodInvocation()) {
            emitMethodInvocationHelper(program, c);
        }
        if (features.constructorLookup()) {
            emitConstructorLookupHelper(program, c);
        }
        if (features.constructorInvocation()) {
            emitConstructorInvocationHelper(program, c);
        }
        emitRecordShapeExactTypeHelper(program, c);
        emitEnumOrdinalHelpers(program, c);
        emitGeneratedEnumOrdinalHelper(program, c);
        emitExactEnumLookupHelpers(program, c);
        emitExactFunctionOrNullHelpers(program, c);
        emitExactTemporalBridgeHelpers(c);
        emitThreadHelpers(program, c);
        emitHttpServerHelpers(program, c);
        emitMaterializedLambdaHelpers(program, nativeWrapperSymbols, c);
        emitImportedNativeWrappers(nativeInterop, nativeWrapperSymbols, c);
        emitClassInitializationWrappers(program, nativeWrapperSymbols, c);
        for (final IrDispatch dispatch : program.dispatches()) {
            emitDispatch(program, dispatch, c);
        }
        for (final IrFunction function : program.functions()) {
            emitFunction(program, function, objectResultSymbols, nativeWrapperSymbols, stackAllocations, c, true);
            if (features.methodInvocation() && function.symbol().equals(program.entryFunction())) {
                emitFunction(program, function, objectResultSymbols, nativeWrapperSymbols, stackAllocations, c, false);
            }
        }
        return Files2.writeString(generatedDirectory.resolve("main.c"), c.toString());
    }

    /**
     * Writes a generated application as deterministic C translation units.
     *
     * <p>Application builds use this inventory directly so compilation, caching, portable-source
     * transfer, and fixed-point verification share the same source order.</p>
     *
     * @param program IR program
     * @param generatedDirectory output directory
     * @param nativeInterop declared native imports
     * @param stackAllocations proven release stack allocations
     * @return immutable generated-source inventory
     * @throws IOException when writing fails
     */
    public GeneratedC generateProgram(
        final IrProgram program,
        final Path generatedDirectory,
        final NativeInteropConfig nativeInterop,
        final EscapeAnalyzer.StackAllocationPlan stackAllocations
    ) throws IOException {
        validateNativeWrapperNamespace(program, nativeInterop);
        validateImportedNativeDescriptors(nativeInterop);
        final Path manifestPath = generatedDirectory.resolve(PROGRAM_MANIFEST);
        Files.deleteIfExists(manifestPath);
        final NativeWrapperSymbols nativeWrapperSymbols = NativeWrapperSymbols.create(nativeInterop);
        final CodegenFeatures features = codegenFeatures(program);
        final List<String> objectResultSymbols = objectResultSymbols(program, features);

        final StringBuilder header = new StringBuilder();
        emitProgramHeader(program, nativeInterop, nativeWrapperSymbols, features, header);

        final StringBuilder core = new StringBuilder();
        core.append("#include \"").append(PROGRAM_HEADER).append("\"")
            .append(System.lineSeparator()).append(System.lineSeparator());
        emitProgramCore(program, nativeInterop, nativeWrapperSymbols, features, core);
        for (final IrFunction function : program.functions()) {
            if (function.symbol().equals(program.entryFunction())) {
                emitFunction(program, function, objectResultSymbols, nativeWrapperSymbols, stackAllocations, core, true);
            }
        }

        final Path unitsDirectory = generatedDirectory.resolve("units");
        Files2.deleteRecursive(unitsDirectory);
        final List<List<IrFunction>> buckets = functionBuckets(program, features);
        final List<Path> relativeSources = new ArrayList<>();
        relativeSources.add(Path.of("main.c"));
        for (int bucket = 0; bucket < buckets.size(); bucket++) {
            final List<IrFunction> functions = buckets.get(bucket);
            if (functions.isEmpty()) {
                continue;
            }
            final String unit = (bucket < 10 ? "0" : "") + bucket;
            final Path relative = Path.of("units", "functions-" + unit + ".c");
            final StringBuilder source = new StringBuilder();
            source.append("#include \"../").append(PROGRAM_HEADER).append("\"")
                .append(System.lineSeparator()).append(System.lineSeparator());
            for (final IrFunction function : functions) {
                emitFunction(program, function, objectResultSymbols, nativeWrapperSymbols, stackAllocations, source, false, false);
            }
            Files2.writeString(generatedDirectory.resolve(relative), source.toString());
            relativeSources.add(relative);
        }

        header.append("#endif").append(System.lineSeparator());
        final Path headerPath = Files2.writeString(generatedDirectory.resolve(PROGRAM_HEADER), header.toString());
        final Path mainPath = Files2.writeString(generatedDirectory.resolve("main.c"), core.toString());
        final StringBuilder manifest = new StringBuilder(PROGRAM_MANIFEST_VERSION).append('\n');
        for (final Path relative : relativeSources) {
            manifest.append(validatedRelativeSource(relative)).append('\n');
        }
        Files2.writeString(manifestPath, manifest.toString());
        final List<Path> sources = new ArrayList<>(relativeSources.size());
        for (final Path relative : relativeSources) {
            sources.add(generatedDirectory.resolve(relative));
        }
        return new GeneratedC(mainPath, headerPath, sources, manifestPath);
    }

    private static void emitProgramHeader(
        final IrProgram program,
        final NativeInteropConfig nativeInterop,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final CodegenFeatures features,
        final StringBuilder header
    ) {
        header.append("#ifndef JAVAN_PROGRAM_H").append(System.lineSeparator());
        header.append("#define JAVAN_PROGRAM_H").append(System.lineSeparator());
        header.append("#define JAVAN_PROGRAM_LINKAGE").append(System.lineSeparator());
        header.append("#ifndef JAVAN_PROGRAM_MAIN").append(System.lineSeparator());
        header.append("#define JAVAN_PROGRAM_MAIN main").append(System.lineSeparator());
        header.append("#endif").append(System.lineSeparator());
        header.append("#include \"javan_runtime.h\"").append(System.lineSeparator());
        if (features.nonFiniteFloatingLiteral()) {
            header.append("#include <math.h>").append(System.lineSeparator());
        }
        header.append("#include <stddef.h>").append(System.lineSeparator());
        header.append("#include <stdio.h>").append(System.lineSeparator()).append(System.lineSeparator());
        emitObjectHeader(header);
        for (final IrClass classInfo : program.classes()) {
            emitStruct(classInfo, header);
        }
        header.append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            header.append("void* ").append(allocatorSymbol(classInfo.jvmName())).append("(void);")
                .append(System.lineSeparator());
            for (final javan.ir.IrField field : classInfo.staticFields()) {
                header.append("extern ").append(field.type().cName()).append(' ')
                    .append(staticFieldSymbol(classInfo.jvmName(), field.name())).append(';')
                    .append(System.lineSeparator());
            }
        }
        for (final IrFunction function : program.functions()) {
            emitSignature(function, header, false);
            header.append(';').append(System.lineSeparator());
        }
        for (final IrClass classInfo : program.classes()) {
            if (!classInfo.enumConstants().isEmpty()) {
                header.append("int ").append(enumOrdinalSymbol(classInfo.jvmName()))
                    .append("(void* value);").append(System.lineSeparator());
            }
        }
        emitImportedNativeSignatures(nativeInterop, nativeWrapperSymbols, header, false);
        for (final IrDispatch dispatch : program.dispatches()) {
            emitDispatchSignature(dispatch, header, false);
            header.append(';').append(System.lineSeparator());
        }
        emitClassInitializationPrototypes(program, header, false);
        emitRuntimeHelperPrototypes(features, header, false);
        emitProgramHelperPrototypes(program, features, header);
    }

    private static void emitProgramHelperPrototypes(
        final IrProgram program,
        final CodegenFeatures features,
        final StringBuilder header
    ) {
        header.append("void* javan_generated_object_get_class(void* value);\n");
        if (features.classForName()) {
            header.append("void* javan_generated_class_for_name(void* name_value, int initialize, void* loader);\n");
        }
        if (features.declaredFieldMetadata()) {
            header.append("int javan_generated_class_get_declared_field(void** result, void* class_value, void* name_value);\n");
        }
        if (features.declaredFieldsEnumeration()) {
            header.append("int javan_generated_class_get_declared_fields(void** result, void* class_value);\n");
        }
        if (features.fieldGetObject()) {
            header.append("void javan_generated_field_get(void** result, void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldSetObject()) {
            header.append("int javan_generated_field_set(void* field, void* target, void* caller, void* caller_nest, void* new_value);\n");
        }
        if (features.fieldGetInt()) {
            header.append("int javan_generated_field_get_int(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldGetBoolean()) {
            header.append("int javan_generated_field_get_boolean(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldGetByte()) {
            header.append("int javan_generated_field_get_byte(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldGetShort()) {
            header.append("int javan_generated_field_get_short(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldGetChar()) {
            header.append("int javan_generated_field_get_char(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldGetLong()) {
            header.append("long long javan_generated_field_get_long(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldGetDouble()) {
            header.append("double javan_generated_field_get_double(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldGetFloat()) {
            header.append("float javan_generated_field_get_float(void* field, void* target, void* caller, void* caller_nest);\n");
        }
        if (features.fieldSetInt()) {
            header.append("int javan_generated_field_set_int(void* field, void* target, void* caller, void* caller_nest, int new_value);\n");
        }
        if (features.fieldSetBoolean()) {
            header.append("int javan_generated_field_set_boolean(void* field, void* target, void* caller, void* caller_nest, int new_value);\n");
        }
        if (features.fieldSetByte()) {
            header.append("int javan_generated_field_set_byte(void* field, void* target, void* caller, void* caller_nest, int new_value);\n");
        }
        if (features.fieldSetShort()) {
            header.append("int javan_generated_field_set_short(void* field, void* target, void* caller, void* caller_nest, int new_value);\n");
        }
        if (features.fieldSetChar()) {
            header.append("int javan_generated_field_set_char(void* field, void* target, void* caller, void* caller_nest, int new_value);\n");
        }
        if (features.fieldSetLong()) {
            header.append("int javan_generated_field_set_long(void* field, void* target, void* caller, void* caller_nest, long long new_value);\n");
        }
        if (features.fieldSetDouble()) {
            header.append("int javan_generated_field_set_double(void* field, void* target, void* caller, void* caller_nest, double new_value);\n");
        }
        if (features.fieldSetFloat()) {
            header.append("int javan_generated_field_set_float(void* field, void* target, void* caller, void* caller_nest, float new_value);\n");
        }
        if (features.declaredMethodMetadata()) {
            header.append("void* javan_generated_class_get_declared_method(void* class_value, void* name_value, void* parameter_types);\n");
        }
        if (features.publicMethodMetadata()) {
            header.append("void* javan_generated_class_get_method(void* class_value, void* name_value, void* parameter_types);\n");
        }
        if (features.methodInvocation()) {
            header.append("void ").append(GENERATED_METHOD_INVOKE_SYMBOL)
                .append("(void** result, void* method, void* target, void* arguments, void* caller, void* caller_nest);\n");
        }
        if (features.constructorLookup()) {
            header.append("void javan_generated_class_get_declared_constructor(void** result, void* type, void* parameters, int public_only);\n");
        }
        if (features.constructorInvocation()) {
            header.append("void javan_generated_constructor_invoke(void** result, void* constructor, void* arguments, void* caller, void* caller_nest);\n");
        }
        emitServiceLoaderPrototypes(features, header);
        header.append("void* ").append(EXACT_ENUM_LOOKUP_SYMBOL).append("(void* value, void* class_value);\n");
        header.append("void ").append(EXACT_CATCH_NULL_APPLY_SYMBOL).append("(void** result, void* self, void* arg);\n");
        header.append("void* ").append(EXACT_TEMPORAL_OF_UNSUPPORTED_SYMBOL).append("(void* class_value, void* text, void* function);\n");
        header.append("void* ").append(EXACT_TEMPORAL_STRING_BRIDGE_UNSUPPORTED_SYMBOL).append("(void* text, void* target_name);\n");
        header.append("void* ").append(EXACT_CALENDAR_OF_MILLIS_UNSUPPORTED_SYMBOL).append("(long long value);\n");
        header.append("void* ").append(EXACT_CALENDAR_OF_DATE_UNSUPPORTED_SYMBOL).append("(void* value);\n");
        header.append("void* ").append(EXACT_CALENDAR_OF_LOCAL_TIME_UNSUPPORTED_SYMBOL).append("(void* value);\n");
        header.append("void* ").append(EXACT_THROWABLE_STRING_OF_UNSUPPORTED_SYMBOL).append("(void* value);\n");
        header.append("void* ").append(TEMPORAL_CONVERSION_LAMBDA_UNSUPPORTED_SYMBOL).append("(void* method_display);\n");
        if (!program.materializedLambdaTargets().isEmpty()) {
            header.append("void ").append(MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, void* arg);\n");
            header.append("void ").append(MATERIALIZED_LAMBDA_LONG_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, int64_t arg);\n");
            header.append("void ").append(MATERIALIZED_LAMBDA_OBJECT2_APPLY_SYMBOL).append("(void** result, void* self, void* first_arg, void* second_arg);\n");
            header.append("void ").append(MATERIALIZED_LAMBDA_SUPPLIER_APPLY_SYMBOL).append("(void** result, void* self);\n");
            header.append("int ").append(MATERIALIZED_LAMBDA_BOOLEAN_APPLY_SYMBOL).append("(void* self, void* arg);\n");
            header.append("void ").append(MATERIALIZED_LAMBDA_VOID_APPLY_SYMBOL).append("(void* self, void* arg);\n");
            header.append("void ").append(MATERIALIZED_LAMBDA_VOID2_APPLY_SYMBOL).append("(void* self, void* first_arg, void* second_arg);\n");
        }
    }

    private static void emitServiceLoaderPrototypes(final CodegenFeatures features, final StringBuilder header) {
        final String[] symbols = {
            "javan_generated_service_loader_load",
            "javan_generated_service_loader_load_module",
            "javan_generated_service_loader_load_installed",
            "javan_generated_service_loader_load_installed_module"
        };
        for (final String symbol : symbols) {
            if (features.calls(symbol)) {
                header.append("void* ").append(symbol).append("(void* service);\n");
            }
        }
    }

    private static void emitProgramCore(
        final IrProgram program,
        final NativeInteropConfig nativeInterop,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final CodegenFeatures features,
        final StringBuilder core
    ) {
        emitTypeDescriptors(program, features, core);
        core.append(System.lineSeparator());
        if (features.methodMetadata()) {
            emitMethodMetadata(program, core);
            core.append(System.lineSeparator());
        }
        emitStaticFields(program, core, false);
        emitStaticRootInventory(program, core);
        core.append(System.lineSeparator());
        emitAllocators(program, core, false);
        emitGeneratedObjectHelpers(program, features, core);
        if (features.classForName()) {
            emitClassForNameHelper(program, core);
        }
        if (features.declaredFieldMetadata()) {
            emitFieldLookupHelper(program, core);
        }
        if (features.declaredFieldsEnumeration()) {
            emitFieldEnumerationHelper(program, core);
        }
        if (features.fieldGetObject()) {
            emitFieldObjectAccessHelper(program, core);
        }
        if (features.fieldSetObject()) {
            emitFieldObjectSetHelper(program, core);
        }
        if (features.fieldGetInt()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_int");
        }
        if (features.fieldGetBoolean()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_boolean");
        }
        if (features.fieldGetByte()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_byte");
        }
        if (features.fieldGetShort()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_short");
        }
        if (features.fieldGetChar()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_char");
        }
        if (features.fieldGetLong()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_long");
        }
        if (features.fieldGetDouble()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_double");
        }
        if (features.fieldGetFloat()) {
            emitFieldPrimitiveAccessHelper(program, core, "get_float");
        }
        if (features.fieldSetInt()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_int");
        }
        if (features.fieldSetBoolean()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_boolean");
        }
        if (features.fieldSetByte()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_byte");
        }
        if (features.fieldSetShort()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_short");
        }
        if (features.fieldSetChar()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_char");
        }
        if (features.fieldSetLong()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_long");
        }
        if (features.fieldSetDouble()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_double");
        }
        if (features.fieldSetFloat()) {
            emitFieldPrimitiveAccessHelper(program, core, "set_float");
        }
        if (features.declaredMethodMetadata()) {
            emitMethodLookupHelper(program, core, true);
        }
        if (features.publicMethodMetadata()) {
            emitMethodLookupHelper(program, core, false);
        }
        if (features.methodInvocation()) {
            emitMethodInvocationHelper(program, core);
        }
        if (features.constructorLookup()) {
            emitConstructorLookupHelper(program, core);
        }
        if (features.constructorInvocation()) {
            emitConstructorInvocationHelper(program, core);
        }
        emitRecordShapeExactTypeHelper(program, core);
        emitEnumOrdinalHelpers(program, core);
        emitGeneratedEnumOrdinalHelper(program, core);
        emitExactEnumLookupHelpers(program, core);
        emitExactFunctionOrNullHelpers(program, core);
        emitExactTemporalBridgeHelpers(core);
        emitThreadHelpers(program, core);
        emitHttpServerHelpers(program, core);
        emitMaterializedLambdaHelpers(program, nativeWrapperSymbols, core);
        emitImportedNativeWrappers(nativeInterop, nativeWrapperSymbols, core);
        emitClassInitializationWrappers(program, nativeWrapperSymbols, core, false);
        for (final IrDispatch dispatch : program.dispatches()) {
            emitDispatch(program, dispatch, core, false);
        }
    }

    private static List<List<IrFunction>> functionBuckets(final IrProgram program, final CodegenFeatures features) {
        final List<List<IrFunction>> buckets = new ArrayList<>(PROGRAM_UNIT_BUCKETS);
        for (int index = 0; index < PROGRAM_UNIT_BUCKETS; index++) {
            buckets.add(new ArrayList<>());
        }
        for (final IrFunction function : program.functions()) {
            if (function.symbol().equals(program.entryFunction()) && !features.methodInvocation()) {
                continue;
            }
            buckets.get(ownerBucket(function.owner())).add(function);
        }
        final List<List<IrFunction>> immutable = new ArrayList<>(buckets.size());
        for (final List<IrFunction> bucket : buckets) {
            immutable.add(List.copyOf(bucket));
        }
        return List.copyOf(immutable);
    }

    private static int ownerBucket(final String owner) {
        long hash = -3750763034362895579L;
        for (int index = 0; index < owner.length(); index++) {
            hash = (hash ^ (owner.charAt(index) & 255)) * 1099511628211L;
            hash = (hash ^ (owner.charAt(index) >>> 8)) * 1099511628211L;
        }
        return (int) (hash & (PROGRAM_UNIT_BUCKETS - 1));
    }

    private static String validatedRelativeSource(final Path source) {
        final Path normalized = source.normalize();
        if (source.isAbsolute() || !source.equals(normalized) || source.getNameCount() == 0
            || containsParentSegment(source) || !source.toString().endsWith(".c")) {
            throw new IllegalArgumentException("Invalid generated C source path: " + source);
        }
        return source.toString().replace('\\', '/');
    }

    private static boolean containsParentSegment(final Path source) {
        for (int index = 0; index < source.getNameCount(); index++) {
            if ("..".equals(source.getName(index).toString())) return true;
        }
        return false;
    }

    /** Generated application source inventory in deterministic compilation order. */
    public record GeneratedC(Path main, Path header, List<Path> sources, Path manifest) {
        public GeneratedC {
            main = Objects.requireNonNull(main, "main");
            header = Objects.requireNonNull(header, "header");
            sources = List.copyOf(Objects.requireNonNull(sources, "sources"));
            manifest = Objects.requireNonNull(manifest, "manifest");
            if (sources.isEmpty() || !sources.getFirst().equals(main)) {
                throw new IllegalArgumentException("Generated sources must start with main.c");
            }
        }
    }

    /**
     * Writes generated C for a native library.
     *
     * @param program IR program
     * @param generatedDirectory output directory
     * @param exports library exports
     * @return generated C file
     * @throws IOException when writing fails
     */
    public Path generateLibrary(
        final IrProgram program,
        final Path generatedDirectory,
        final List<ExportedMethod> exports
    ) throws IOException {
        return generateLibrary(program, generatedDirectory, exports, NativeInteropConfig.empty());
    }

    /**
     * Writes generated C for a native library with declared native imports.
     *
     * @param program IR program
     * @param generatedDirectory output directory
     * @param exports library exports
     * @param nativeInterop declared native imports
     * @return generated C file
     * @throws IOException when writing fails
     * @throws IllegalArgumentException when a native import descriptor is unsupported
     */
    public Path generateLibrary(
        final IrProgram program,
        final Path generatedDirectory,
        final List<ExportedMethod> exports,
        final NativeInteropConfig nativeInterop
    ) throws IOException {
        return generateLibrary(
            program,
            generatedDirectory,
            exports,
            nativeInterop,
            new EscapeAnalyzer.StackAllocationPlan(List.of())
        );
    }

    /**
     * Writes generated C for a native library with declared imports and proven stack allocations.
     *
     * @param program IR program
     * @param generatedDirectory output directory
     * @param exports library exports
     * @param nativeInterop declared native imports
     * @param stackAllocations proven release stack allocations
     * @return generated C file
     * @throws IOException when writing fails
     * @throws IllegalArgumentException when a native import descriptor is unsupported
     */
    public Path generateLibrary(
        final IrProgram program,
        final Path generatedDirectory,
        final List<ExportedMethod> exports,
        final NativeInteropConfig nativeInterop,
        final EscapeAnalyzer.StackAllocationPlan stackAllocations
    ) throws IOException {
        validateNativeWrapperNamespace(program, nativeInterop);
        validateImportedNativeDescriptors(nativeInterop);
        final NativeWrapperSymbols nativeWrapperSymbols = NativeWrapperSymbols.create(nativeInterop);
        final CodegenFeatures features = codegenFeatures(program);
        final List<String> objectResultSymbols = objectResultSymbols(program, features);
        final StringBuilder c = new StringBuilder();
        c.append("#include \"javan_runtime.h\"").append(System.lineSeparator());
        c.append("#define JAVAN_PROGRAM_LINKAGE static").append(System.lineSeparator());
        if (features.nonFiniteFloatingLiteral()) {
            c.append("#include <math.h>").append(System.lineSeparator());
        }
        c.append("#include <stddef.h>").append(System.lineSeparator());
        c.append("#include <stdio.h>").append(System.lineSeparator()).append(System.lineSeparator());
        emitObjectHeader(c);
        for (final IrClass classInfo : program.classes()) {
            emitStruct(classInfo, c);
        }
        if (!program.classes().isEmpty()) {
            c.append(System.lineSeparator());
        }
        emitTypeDescriptors(program, features, c);
        c.append(System.lineSeparator());
        if (features.methodMetadata()) {
            emitMethodMetadata(program, c);
            c.append(System.lineSeparator());
        }
        final boolean emittedStaticFields = emitStaticFields(program, c);
        if (emittedStaticFields) {
            c.append(System.lineSeparator());
        }
        emitStaticRootInventory(program, c);
        c.append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            c.append("static void* ")
                .append(allocatorSymbol(classInfo.jvmName()))
                .append("(void);")
                .append(System.lineSeparator());
        }
        for (final IrFunction function : program.functions()) {
            emitSignature(function, c, true);
            c.append(";").append(System.lineSeparator());
        }
        emitImportedNativeSignatures(nativeInterop, nativeWrapperSymbols, c);
        for (final IrDispatch dispatch : program.dispatches()) {
            emitDispatchSignature(dispatch, c);
            c.append(";").append(System.lineSeparator());
        }
        emitClassInitializationPrototypes(program, c);
        emitRuntimeHelperPrototypes(features, c);
        if (features.methodInvocation()) {
            c.append("static void ").append(GENERATED_METHOD_INVOKE_SYMBOL)
                .append("(void** result, void* method, void* target, void* arguments, void* caller, void* caller_nest);")
                .append(System.lineSeparator());
        }
        if (features.constructorLookup()) {
            c.append("static void javan_generated_class_get_declared_constructor(void** result, void* type, void* parameters, int public_only);\n");
        }
        if (features.constructorInvocation()) {
            c.append("static void javan_generated_constructor_invoke(void** result, void* constructor, void* arguments, void* caller, void* caller_nest);\n");
        }
        if (!program.materializedLambdaTargets().isEmpty()) {
            c.append("static void ").append(MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, void* arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_LONG_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, int64_t arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_OBJECT2_APPLY_SYMBOL).append("(void** result, void* self, void* first_arg, void* second_arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_SUPPLIER_APPLY_SYMBOL).append("(void** result, void* self);").append(System.lineSeparator());
            c.append("static int ").append(MATERIALIZED_LAMBDA_BOOLEAN_APPLY_SYMBOL).append("(void* self, void* arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_VOID_APPLY_SYMBOL).append("(void* self, void* arg);").append(System.lineSeparator());
            c.append("static void ").append(MATERIALIZED_LAMBDA_VOID2_APPLY_SYMBOL).append("(void* self, void* first_arg, void* second_arg);").append(System.lineSeparator());
        }
        c.append(System.lineSeparator());
        emitAllocators(program, c);
        emitGeneratedObjectHelpers(program, features, c);
        if (features.classForName()) {
            emitClassForNameHelper(program, c);
        }
        if (features.declaredFieldMetadata()) {
            emitFieldLookupHelper(program, c);
        }
        if (features.declaredFieldsEnumeration()) {
            emitFieldEnumerationHelper(program, c);
        }
        if (features.fieldGetObject()) {
            emitFieldObjectAccessHelper(program, c);
        }
        if (features.fieldSetObject()) {
            emitFieldObjectSetHelper(program, c);
        }
        if (features.fieldGetInt()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_int");
        }
        if (features.fieldGetBoolean()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_boolean");
        }
        if (features.fieldGetByte()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_byte");
        }
        if (features.fieldGetShort()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_short");
        }
        if (features.fieldGetChar()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_char");
        }
        if (features.fieldGetLong()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_long");
        }
        if (features.fieldGetDouble()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_double");
        }
        if (features.fieldGetFloat()) {
            emitFieldPrimitiveAccessHelper(program, c, "get_float");
        }
        if (features.fieldSetInt()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_int");
        }
        if (features.fieldSetBoolean()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_boolean");
        }
        if (features.fieldSetByte()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_byte");
        }
        if (features.fieldSetShort()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_short");
        }
        if (features.fieldSetChar()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_char");
        }
        if (features.fieldSetLong()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_long");
        }
        if (features.fieldSetDouble()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_double");
        }
        if (features.fieldSetFloat()) {
            emitFieldPrimitiveAccessHelper(program, c, "set_float");
        }
        if (features.declaredMethodMetadata()) {
            emitMethodLookupHelper(program, c, true);
        }
        if (features.publicMethodMetadata()) {
            emitMethodLookupHelper(program, c, false);
        }
        if (features.methodInvocation()) {
            emitMethodInvocationHelper(program, c);
        }
        if (features.constructorLookup()) {
            emitConstructorLookupHelper(program, c);
        }
        if (features.constructorInvocation()) {
            emitConstructorInvocationHelper(program, c);
        }
        emitRecordShapeExactTypeHelper(program, c);
        emitEnumOrdinalHelpers(program, c);
        emitGeneratedEnumOrdinalHelper(program, c);
        emitExactEnumLookupHelpers(program, c);
        emitExactFunctionOrNullHelpers(program, c);
        emitThreadHelpers(program, c);
        emitHttpServerHelpers(program, c);
        emitMaterializedLambdaHelpers(program, nativeWrapperSymbols, c);
        emitImportedNativeWrappers(nativeInterop, nativeWrapperSymbols, c);
        emitClassInitializationWrappers(program, nativeWrapperSymbols, c);
        for (final IrDispatch dispatch : program.dispatches()) {
            emitDispatch(program, dispatch, c);
        }
        for (final IrFunction function : program.functions()) {
            emitFunction(program, function, objectResultSymbols, nativeWrapperSymbols, stackAllocations, c, false);
        }
        emitLibraryInitializer(program, nativeWrapperSymbols, c);
        for (final ExportedMethod export : exports) {
            emitExportWrapper(program, export, nativeWrapperSymbols, false, c);
            emitResultWrapper(export, false, c);
            if (export.hasString()) {
                emitExportWrapper(program, export, nativeWrapperSymbols, true, c);
                emitResultWrapper(export, true, c);
            }
        }
        return Files2.writeString(generatedDirectory.resolve("library.c"), c.toString());
    }

    private static void emitObjectHeader(final StringBuilder c) {
        // Declared in javan_runtime.h so runtime helpers and generated code share one object layout.
    }

    private static CodegenFeatures codegenFeatures(final IrProgram program) {
        final Set<String> calls = new LinkedHashSet<>();
        boolean nonFiniteFloatingLiteral = false;
        final List<IrFunction> functions = program.functions();
        for (int functionIndex = 0; functionIndex < functions.size(); functionIndex++) {
            final List<IrInstruction> instructions = functions.get(functionIndex).instructions();
            for (int instructionIndex = 0; instructionIndex < instructions.size(); instructionIndex++) {
                final IrInstruction instruction = instructions.get(instructionIndex);
                if (instruction.expression().isPresent()
                    && collectCodegenFeatures(instruction.expression().orElseThrow(), calls)) {
                    nonFiniteFloatingLiteral = true;
                }
            }
        }
        return new CodegenFeatures(
            Set.copyOf(calls),
            nonFiniteFloatingLiteral
        );
    }

    private static boolean collectCodegenFeatures(final IrExpression expression, final Set<String> calls) {
        if (expression.kind() == IrExpression.Kind.CALL) {
            calls.add(expression.value());
        }
        if (expression.kind() == IrExpression.Kind.ARRAY_ASSIGN_OBJECT) {
            calls.add("javan_object_array_set");
        }
        boolean nonFiniteFloatingLiteral = isNonFiniteFloatingLiteral(expression.value())
            && (expression.kind() == IrExpression.Kind.FLOAT_LITERAL
                || expression.kind() == IrExpression.Kind.DOUBLE_LITERAL);
        final List<IrExpression> arguments = expression.arguments();
        for (int index = 0; index < arguments.size(); index++) {
            if (collectCodegenFeatures(arguments.get(index), calls)) {
                nonFiniteFloatingLiteral = true;
            }
        }
        return nonFiniteFloatingLiteral;
    }

    private static List<String> objectResultSymbols(final IrProgram program, final CodegenFeatures features) {
        final List<String> result = new java.util.ArrayList<>();
        for (final IrFunction function : program.functions()) {
            if (function.returnType() == javan.ir.IrType.OBJECT) {
                result.add(function.symbol());
            }
        }
        for (final IrDispatch dispatch : program.dispatches()) {
            if (dispatch.returnType() == javan.ir.IrType.OBJECT) {
                result.add(dispatch.symbol());
            }
        }
        if (features.methodInvocation()) {
            result.add(GENERATED_METHOD_INVOKE_SYMBOL);
        }
        if (features.constructorInvocation()) {
            result.add("javan_generated_constructor_invoke");
        }
        if (features.constructorLookup()) {
            result.add("javan_generated_class_get_declared_constructor");
        }
        if (features.fieldGetObject()) {
            result.add("javan_generated_field_get");
        }
        result.add("javan_method_get_parameter_types");
        result.add("javan_hashmap_new_with_expected_mappings_into");
        result.add("javan_linkedhashmap_new_with_expected_mappings_into");
        result.add("javan_map_get_or_default_java_into");
        result.add("javan_map_put_if_absent_java_into");
        result.add("javan_map_replace_java_into");
        result.add("javan_map_get_java_into");
        result.add("javan_map_put_java_into");
        result.add("javan_map_pair_java_into");
        result.add("javan_map_copy_of_java_into");
        result.add("javan_map_of_entries_java_into");
        result.add("javan_map_triple_java_into");
        result.add("javan_map_quadruple_java_into");
        result.add("javan_map_quintuple_java_into");
        result.add("javan_map_sextuple_java_into");
        result.add("javan_map_septuple_java_into");
        result.add("javan_map_octuple_java_into");
        result.add("javan_map_nonuple_java_into");
        result.add("javan_map_decuple_java_into");
        result.add("javan_map_remove_java_into");
        result.add("javan_map_key_set_into");
        result.add("javan_map_entry_set_into");
        result.add("javan_map_values_into");
        result.add("javan_list_iterator_into");
        result.add("javan_list_iterator_at_into");
        result.add(EXACT_CATCH_NULL_APPLY_SYMBOL);
        if (!program.materializedLambdaTargets().isEmpty()) {
            result.add(MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL);
            result.add(MATERIALIZED_LAMBDA_LONG_OBJECT_APPLY_SYMBOL);
            result.add(MATERIALIZED_LAMBDA_OBJECT2_APPLY_SYMBOL);
            result.add(MATERIALIZED_LAMBDA_SUPPLIER_APPLY_SYMBOL);
        }
        return List.copyOf(result);
    }

    private static void emitRuntimeHelperPrototypes(final CodegenFeatures features, final StringBuilder c) {
        emitRuntimeHelperPrototypes(features, c, true);
    }

    private static void emitRuntimeHelperPrototypes(
        final CodegenFeatures features,
        final StringBuilder c,
        final boolean isStatic
    ) {
        c.append("void javan_thread_run_target(void* target);").append(System.lineSeparator());
        if (features.generatedObjectClone()) {
            if (isStatic) c.append("static ");
            c.append("void ")
                .append(GENERATED_OBJECT_CLONE_SYMBOL)
                .append("(void** result, void* value);")
                .append(System.lineSeparator());
        }
    }

    private static void emitGeneratedObjectHelpers(
        final IrProgram program,
        final CodegenFeatures features,
        final StringBuilder c
    ) {
        emitGeneratedObjectClassHelpers(program, c);
        emitServiceLoaderHelpers(program, features, c);
        if (features.generatedObjectClone()) {
            emitGeneratedObjectCloneHelpers(program, c);
        }
    }

    private static void emitServiceLoaderHelpers(
        final IrProgram program,
        final CodegenFeatures features,
        final StringBuilder c
    ) {
        final boolean regular = features.calls("javan_generated_service_loader_load");
        final boolean module = features.calls("javan_generated_service_loader_load_module");
        final boolean installed = features.calls("javan_generated_service_loader_load_installed");
        final boolean installedModule = features.calls("javan_generated_service_loader_load_installed_module");
        if (!regular && !module && !installed && !installedModule) {
            return;
        }
        c.append("static void* javan_generated_service_provider(int service_type_id, int provider_index) {")
            .append(System.lineSeparator());
        c.append("    void* provider = NULL;").append(System.lineSeparator());
        c.append("    void** roots[] = { &provider };").append(System.lineSeparator());
        c.append("    javan_root_frame_push(roots, 1);").append(System.lineSeparator());
        c.append("    switch (service_type_id) {").append(System.lineSeparator());
        for (final java.util.Map.Entry<String, java.util.List<javan.classfile.ServiceProvider>> entry
            : program.serviceProviders().entrySet()) {
            final Integer typeId = program.classTypeIds().get(entry.getKey());
            if (typeId == null) {
                continue;
            }
            c.append("        case ").append(typeId.intValue()).append(":").append(System.lineSeparator());
            c.append("            switch (provider_index) {").append(System.lineSeparator());
            for (int index = 0; index < entry.getValue().size(); index++) {
                final javan.classfile.ServiceProvider declaration = entry.getValue().get(index);
                c.append("                case ").append(index).append(":").append(System.lineSeparator());
                if (program.classInitializationDependencies().containsKey(declaration.provider())) {
                    c.append("                    ").append(classInitializationSymbol(declaration.provider())).append("();")
                        .append(System.lineSeparator());
                    c.append("                    if (javan_pending_has()) break;").append(System.lineSeparator());
                }
                if (declaration.factoryMethod()) {
                    final IrFunction factory = serviceProviderFactory(program, declaration.provider());
                    c.append("                    ").append(factory.symbol()).append("(&provider);")
                        .append(System.lineSeparator());
                } else {
                    c.append("                    provider = ").append(allocatorSymbol(declaration.provider())).append("();")
                        .append(System.lineSeparator());
                    c.append("                    ").append(CMethodSymbols.symbol(new EntryPoint(
                        declaration.provider(), "<init>", "()V"
                    ))).append("(provider);").append(System.lineSeparator());
                }
                c.append("                    break;").append(System.lineSeparator());
            }
            c.append("                default: break;").append(System.lineSeparator());
            c.append("            }").append(System.lineSeparator());
            c.append("            break;").append(System.lineSeparator());
        }
        c.append("        default: break;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    javan_root_frame_pop(roots);").append(System.lineSeparator());
        c.append("    return javan_pending_has() == 0 ? provider : NULL;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
        c.append("static int javan_generated_service_provider_count(int service_type_id) {")
            .append(System.lineSeparator());
        c.append("    switch (service_type_id) {").append(System.lineSeparator());
        for (final java.util.Map.Entry<String, java.util.List<javan.classfile.ServiceProvider>> entry
            : program.serviceProviders().entrySet()) {
            final Integer typeId = program.classTypeIds().get(entry.getKey());
            if (typeId != null) {
                c.append("        case ").append(typeId.intValue()).append(": return ")
                    .append(entry.getValue().size()).append(";").append(System.lineSeparator());
            }
        }
        c.append("        default: return 0;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
        if (regular) {
            c.append("JAVAN_PROGRAM_LINKAGE void* javan_generated_service_loader_load(void* service) {")
                .append(System.lineSeparator());
            c.append("    return javan_service_loader_new(service, javan_generated_service_provider, ")
                .append("javan_generated_service_provider_count);")
                .append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
        }
        if (installed || installedModule) {
            c.append("static int javan_generated_service_provider_count_installed(int service_type_id) {")
                .append(System.lineSeparator());
            c.append("    (void) service_type_id;").append(System.lineSeparator());
            c.append("    return 0;").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
            if (installed) {
                c.append("JAVAN_PROGRAM_LINKAGE void* javan_generated_service_loader_load_installed(void* service) {")
                    .append(System.lineSeparator());
                c.append("    return javan_service_loader_new(service, javan_generated_service_provider, ")
                    .append("javan_generated_service_provider_count_installed);")
                    .append(System.lineSeparator());
                c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
            }
        }
        if (module || installedModule) {
            c.append("static int javan_generated_service_loader_module_uses(int service_type_id) {")
                .append(System.lineSeparator());
            c.append("    switch (service_type_id) {").append(System.lineSeparator());
            for (final String service : program.serviceUses()) {
                final Integer typeId = program.classTypeIds().get(service);
                if (typeId != null) {
                    c.append("        case ").append(typeId.intValue()).append(": return 1;")
                        .append(System.lineSeparator());
                }
            }
            c.append("        default: return 0;").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
            if (module) {
                emitModuleServiceLoader(c, "javan_generated_service_loader_load_module",
                    "javan_generated_service_provider_count");
            }
            if (installedModule) {
                emitModuleServiceLoader(c, "javan_generated_service_loader_load_installed_module",
                    "javan_generated_service_provider_count_installed");
            }
        }
    }

    private static void emitModuleServiceLoader(
        final StringBuilder c,
        final String symbol,
        final String counter
    ) {
        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(symbol).append("(void* service) {").append(System.lineSeparator());
        c.append("    if (javan_generated_service_loader_module_uses(javan_class_exact_type_id(service)) == 0) {")
            .append(System.lineSeparator());
        c.append("        javan_pending_throw(\"java/util/ServiceConfigurationError\", ")
            .append("javan_string_from(\"module does not declare uses\"), NULL, NULL, NULL, -1, -1, NULL);")
            .append(System.lineSeparator());
        c.append("        return NULL;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return javan_service_loader_new(service, javan_generated_service_provider, ")
            .append(counter).append(");").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static IrFunction serviceProviderFactory(final IrProgram program, final String provider) {
        for (final IrFunction function : program.functions()) {
            if (provider.equals(function.owner()) && "provider".equals(function.name())
                && function.descriptor().startsWith("()L")) {
                return function;
            }
        }
        throw new IllegalStateException("Missing reachable service provider factory: " + provider);
    }

    private static void emitStruct(final IrClass classInfo, final StringBuilder c) {
        c.append("struct ").append(classInfo.symbol()).append(" {").append(System.lineSeparator());
        c.append("    int _javan_type_id;").append(System.lineSeparator());
        c.append("    void* _javan_runtime_state;").append(System.lineSeparator());
        c.append("    int _javan_runtime_kind;").append(System.lineSeparator());
        c.append("    int _javan_runtime_reserved;").append(System.lineSeparator());
        if (classInfo.fields().isEmpty()) {
            c.append("    char _javan_empty;").append(System.lineSeparator());
        } else {
            for (final javan.ir.IrField field : classInfo.fields()) {
                c.append("    ")
                    .append(field.type().cName())
                    .append(' ')
                    .append(field.symbol())
                    .append(";")
                    .append(System.lineSeparator());
            }
        }
        c.append("};").append(System.lineSeparator());
    }

    private static void emitTypeDescriptors(final IrProgram program, final CodegenFeatures features, final StringBuilder c) {
        final java.util.Map<String, Integer> ids = typeIds(program);
        for (final IrClass classInfo : program.classes()) {
            final List<javan.ir.IrField> objectFields = objectFields(classInfo.fields());
            if (objectFields.isEmpty()) {
                continue;
            }
            c.append("static unsigned long ")
                .append(typeFieldOffsetsSymbol(classInfo.jvmName()))
                .append("[] = {")
                .append(System.lineSeparator());
            for (int index = 0; index < objectFields.size(); index++) {
                c.append("    (unsigned long) offsetof(struct ")
                    .append(classInfo.symbol())
                    .append(", ")
                    .append(objectFields.get(index).symbol())
                    .append(")");
                if (index < objectFields.size() - 1) {
                    c.append(',');
                }
                c.append(System.lineSeparator());
            }
            c.append("};").append(System.lineSeparator());
        }
        if (!program.classes().isEmpty()) {
            c.append("static JavanTypeDescriptor javan_type_descriptors[] = {").append(System.lineSeparator());
            for (int index = 0; index < program.classes().size(); index++) {
                final IrClass classInfo = program.classes().get(index);
                final List<javan.ir.IrField> objectFields = objectFields(classInfo.fields());
                c.append("    {")
                    .append(ids.get(classInfo.jvmName()).intValue())
                    .append(", \"")
                    .append(escapeCString(displayClassName(classInfo.jvmName())))
                    .append("\", \"")
                    .append(escapeCString(classInfo.jvmName()))
                    .append("\", \"")
                    .append(escapeCString(classInfo.superName()))
                    .append("\", ")
                    .append(classInfo.enumClass() ? 1 : 0)
                    .append(", ")
                    .append(objectFields.size())
                    .append(", ");
                if (objectFields.isEmpty()) {
                    c.append("(unsigned long*) 0");
                } else {
                    c.append(typeFieldOffsetsSymbol(classInfo.jvmName()));
                }
                c.append("}");
                if (index < program.classes().size() - 1) {
                    c.append(',');
                }
                c.append(System.lineSeparator());
            }
            c.append("};").append(System.lineSeparator());
        }
        if (features.classAssignability()) {
            c.append("static int javan_generated_type_assignable(int target, int actual) {").append(System.lineSeparator());
            c.append("    (void) actual;").append(System.lineSeparator());
            c.append("    switch (target) {").append(System.lineSeparator());
            for (final IrClass classInfo : program.classes()) {
                if (classInfo.assignableTypeIds().isEmpty()) {
                    continue;
                }
                c.append("        case ").append(ids.get(classInfo.jvmName()).intValue())
                    .append(": switch (actual) {").append(System.lineSeparator());
                for (int index = 0; index < classInfo.assignableTypeIds().size(); index++) {
                    c.append("            case ").append(classInfo.assignableTypeIds().get(index).intValue())
                        .append(':').append(System.lineSeparator());
                }
                c.append("                return 1;").append(System.lineSeparator());
                c.append("            default: return 0;").append(System.lineSeparator());
                c.append("        }").append(System.lineSeparator());
            }
            c.append("        default: return 0;").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator());
        }
        c.append("static void javan_register_generated_type_descriptors(void) {").append(System.lineSeparator());
        c.append("    javan_register_type_assignability(")
            .append(features.classAssignability() ? "javan_generated_type_assignable" : "(int (*)(int, int)) 0")
            .append(");").append(System.lineSeparator());
        if (program.classes().isEmpty()) {
            c.append("    javan_register_type_descriptors((JavanTypeDescriptor*) 0, 0);").append(System.lineSeparator());
        } else {
            c.append("    javan_register_type_descriptors(javan_type_descriptors, ")
                .append(program.classes().size())
                .append(");")
                .append(System.lineSeparator());
        }
        c.append("}").append(System.lineSeparator());
    }

    private static List<javan.ir.IrField> objectFields(final List<javan.ir.IrField> fields) {
        final List<javan.ir.IrField> result = new java.util.ArrayList<>();
        for (final javan.ir.IrField field : fields) {
            if (field.type() == javan.ir.IrType.OBJECT) {
                result.add(field);
            }
        }
        return List.copyOf(result);
    }

    private static boolean emitStaticFields(final IrProgram program, final StringBuilder c) {
        return emitStaticFields(program, c, true);
    }

    private static boolean emitStaticFields(
        final IrProgram program,
        final StringBuilder c,
        final boolean isStatic
    ) {
        boolean emitted = false;
        for (final IrClass classInfo : program.classes()) {
            for (final javan.ir.IrField field : classInfo.staticFields()) {
                if (isStatic) c.append("static ");
                c.append(field.type().cName())
                    .append(' ')
                    .append(staticFieldSymbol(classInfo.jvmName(), field.name()))
                    .append(" = ").append(staticFieldInitializer(field.type(), field.initialValueBits())).append(';')
                    .append(System.lineSeparator());
                emitted = true;
            }
        }
        return emitted;
    }

    private static String staticFieldInitializer(final IrType type, final long bits) {
        if (type == IrType.LONG) {
            return longLiteral(Long.toString(bits));
        }
        if (bits == 0 || (type != IrType.FLOAT && type != IrType.DOUBLE)) {
            return Long.toString(bits);
        }
        // Build a typed C constant from the IEEE fields without converting through a Java float or double.
        final boolean binary32 = type == IrType.FLOAT;
        final int fractionWidth = binary32 ? 23 : 52;
        final int exponentMask = binary32 ? 0xff : 0x7ff;
        final long implicitBit = 1L << fractionWidth;
        final long fraction = bits & (implicitBit - 1);
        final int storedExponent = (int) (bits >>> fractionWidth) & exponentMask;
        final String sign = bits < 0 ? "-" : "";
        final String suffix = binary32 ? "f" : "";
        if (storedExponent == exponentMask) {
            if (fraction == 0) {
                return sign + "__builtin_inf" + suffix + "()";
            }
            final long quietBit = implicitBit >>> 1;
            final String signaling = (fraction & quietBit) == 0 ? "s" : "";
            return sign + "__builtin_nan" + signaling + suffix
                + "(\"0x" + Long.toHexString(fraction & (quietBit - 1)) + "\")";
        }
        final int bias = exponentMask >>> 1;
        final long significand = storedExponent == 0 ? fraction : implicitBit | fraction;
        final int exponent = Math.max(storedExponent, 1) - bias - fractionWidth;
        return sign + "0x" + Long.toHexString(significand) + "p" + exponent + suffix;
    }

    private static void emitStaticRootInventory(final IrProgram program, final StringBuilder c) {
        final List<String> roots = staticObjectRootSymbols(program);
        if (!roots.isEmpty()) {
            c.append("static void** javan_static_roots[] = {").append(System.lineSeparator());
            for (int index = 0; index < roots.size(); index++) {
                c.append("    (void**) &").append(roots.get(index));
                if (index < roots.size() - 1) {
                    c.append(',');
                }
                c.append(System.lineSeparator());
            }
            c.append("};").append(System.lineSeparator());
        }
        c.append("static void javan_register_generated_roots(void) {").append(System.lineSeparator());
        if (roots.isEmpty()) {
            c.append("    javan_register_static_roots((void***) 0, 0);").append(System.lineSeparator());
        } else {
            c.append("    javan_register_static_roots(javan_static_roots, ")
                .append(roots.size())
                .append(");")
                .append(System.lineSeparator());
        }
        c.append("}").append(System.lineSeparator());
    }

    private static List<String> staticObjectRootSymbols(final IrProgram program) {
        final List<String> result = new java.util.ArrayList<>();
        for (final IrClass classInfo : program.classes()) {
            for (final javan.ir.IrField field : classInfo.staticFields()) {
                if (field.type() == javan.ir.IrType.OBJECT) {
                    result.add(staticFieldSymbol(classInfo.jvmName(), field.name()));
                }
            }
        }
        return List.copyOf(result);
    }

    private static void emitAllocators(final IrProgram program, final StringBuilder c) {
        emitAllocators(program, c, true);
    }

    private static void emitAllocators(final IrProgram program, final StringBuilder c, final boolean isStatic) {
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        for (final IrClass classInfo : program.classes()) {
            if (isStatic) c.append("static ");
            c.append("void* ")
                .append(allocatorSymbol(classInfo.jvmName()))
                .append("(void) {")
                .append(System.lineSeparator());
            c.append("    struct ")
                .append(classInfo.symbol())
                .append("* object = (struct ")
                .append(classInfo.symbol())
                .append("*) javan_alloc(sizeof(struct ")
                .append(classInfo.symbol())
                .append("));")
                .append(System.lineSeparator());
            c.append("    object->_javan_type_id = ")
                .append(typeIds.get(classInfo.jvmName()).intValue())
                .append(";")
                .append(System.lineSeparator());
            c.append("    object->_javan_runtime_state = (void*) 0;").append(System.lineSeparator());
            c.append("    object->_javan_runtime_kind = 0;").append(System.lineSeparator());
            c.append("    object->_javan_runtime_reserved = 0;").append(System.lineSeparator());
            c.append("    javan_register_object((void*) object, ")
                .append(typeIds.get(classInfo.jvmName()).intValue())
                .append(");")
                .append(System.lineSeparator());
            c.append("    return (void*) object;").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
        }
    }

    private static void emitEnumOrdinalHelpers(final IrProgram program, final StringBuilder c) {
        for (final IrClass classInfo : program.classes()) {
            if (classInfo.enumConstants().isEmpty()) {
                continue;
            }
            c.append("JAVAN_PROGRAM_LINKAGE int ")
                .append(enumOrdinalSymbol(classInfo.jvmName()))
                .append("(void* value) {")
                .append(System.lineSeparator());
            for (int index = 0; index < classInfo.enumConstants().size(); index++) {
                c.append("    if (javan_string_equals((const char*) value, \"")
                    .append(escapeCString(classInfo.enumConstants().get(index)))
                    .append("\")) { return ")
                    .append(index)
                    .append("; }")
                    .append(System.lineSeparator());
            }
            c.append("    javan_panic(\"invalid enum constant\");").append(System.lineSeparator());
            c.append("    return -1;").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
        }
    }

    private static void emitGeneratedEnumOrdinalHelper(final IrProgram program, final StringBuilder c) {
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        c.append("static int javan_generated_enum_ordinal(int enum_type_id, void* value) {").append(System.lineSeparator());
        c.append("    if (enum_type_id == 0) {").append(System.lineSeparator());
        c.append("        if (value == 0) return -1;").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            for (final String constant : classInfo.enumConstants()) {
                c.append("        if (value == ").append(staticFieldSymbol(classInfo.jvmName(), constant))
                    .append(") return ").append(typeIds.get(classInfo.jvmName()).intValue()).append(";")
                    .append(System.lineSeparator());
            }
        }
        c.append("        return -1;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    switch (enum_type_id) {").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            if (classInfo.enumConstants().isEmpty()) {
                continue;
            }
            c.append("        case ").append(typeIds.get(classInfo.jvmName()).intValue()).append(":")
                .append(System.lineSeparator());
            for (int index = 0; index < classInfo.enumConstants().size(); index++) {
                c.append("            if (value == ")
                    .append(staticFieldSymbol(classInfo.jvmName(), classInfo.enumConstants().get(index)))
                    .append(") { return ")
                    .append(index)
                    .append("; }")
                    .append(System.lineSeparator());
            }
            c.append("            return -1;").append(System.lineSeparator());
        }
        c.append("        default: return -1;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitRecordShapeExactTypeHelper(final IrProgram program, final StringBuilder c) {
        if (!hasRecordShapeEnumResolver(program)) {
            return;
        }
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        c.append("static int javan_generated_record_shape_exact_type(void* value, int expected_type_id) {")
            .append(System.lineSeparator());
        c.append("    if (value == 0) { return 1; }").append(System.lineSeparator());
        c.append("    switch (expected_type_id) {").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            if (classInfo.enumConstants().isEmpty() || !recordShapeUsesOwner(program, classInfo.jvmName())) {
                continue;
            }
            c.append("        case ")
                .append(typeIds.get(classInfo.jvmName()).intValue())
                .append(": return ");
            for (int index = 0; index < classInfo.enumConstants().size(); index++) {
                if (index > 0) {
                    c.append(" || ");
                }
                c.append("value == ")
                    .append(staticFieldSymbol(classInfo.jvmName(), classInfo.enumConstants().get(index)));
            }
            c.append(";").append(System.lineSeparator());
        }
        c.append("        default: return 0;")
            .append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static boolean hasEnumConstants(final IrProgram program) {
        for (final IrClass classInfo : program.classes()) {
            if (!classInfo.enumConstants().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasRecordShapeEnumResolver(final IrProgram program) {
        for (final IrClass classInfo : program.classes()) {
            if (!classInfo.enumConstants().isEmpty() && recordShapeUsesOwner(program, classInfo.jvmName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean recordShapeUsesOwner(final IrProgram program, final String owner) {
        for (final IrDispatch dispatch : program.dispatches()) {
            if (!RECORD_REFERENCE_EQUALS_DISPATCH.equals(dispatch.symbol())
                && !RECORD_REFERENCE_HASH_CODE_DISPATCH.equals(dispatch.symbol())) {
                continue;
            }
            for (final IrDispatchTarget target : dispatch.targets()) {
                if (owner.equals(target.owner())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void emitExactEnumLookupHelpers(final IrProgram program, final StringBuilder c) {
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        c.append("static void* ").append(GENERATED_ENUM_BY_NAME_SYMBOL).append("(void* class_value, void* name_value) {").append(System.lineSeparator());
        c.append("    void* printable = javan_printable_object_string(name_value);").append(System.lineSeparator());
        c.append("    switch (javan_class_exact_type_id(class_value)) {").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            if (classInfo.enumConstants().isEmpty()) {
                continue;
            }
            c.append("        case ").append(typeIds.get(classInfo.jvmName()).intValue()).append(":").append(System.lineSeparator());
            emitClassInitialization(program, classInfo.jvmName(), c);
            for (final String constant : classInfo.enumConstants()) {
                c.append("            if (javan_string_equals((const char*) printable, ")
                    .append(emitCStringLiteral(constant))
                    .append(")) { return ")
                    .append(staticFieldSymbol(classInfo.jvmName(), constant))
                    .append("; }")
                    .append(System.lineSeparator());
            }
            c.append("            return 0;").append(System.lineSeparator());
        }
        c.append("        default: return 0;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("static void* ").append(GENERATED_ENUM_BY_ORDINAL_SYMBOL).append("(void* class_value, int ordinal) {").append(System.lineSeparator());
        c.append("    switch (javan_class_exact_type_id(class_value)) {").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            if (classInfo.enumConstants().isEmpty()) {
                continue;
            }
            c.append("        case ").append(typeIds.get(classInfo.jvmName()).intValue()).append(":").append(System.lineSeparator());
            emitClassInitialization(program, classInfo.jvmName(), c);
            c.append("            switch (ordinal) {").append(System.lineSeparator());
            for (int index = 0; index < classInfo.enumConstants().size(); index++) {
                final String constant = classInfo.enumConstants().get(index);
                c.append("                case ").append(index).append(": return ")
                    .append(staticFieldSymbol(classInfo.jvmName(), constant))
                    .append(";")
                    .append(System.lineSeparator());
            }
            c.append("                default: return 0;").append(System.lineSeparator());
            c.append("            }").append(System.lineSeparator());
        }
        c.append("        default: return 0;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(EXACT_ENUM_LOOKUP_SYMBOL).append("(void* value, void* class_value) {").append(System.lineSeparator());
        c.append("    if (javan_is_supported_number(value) != 0) {").append(System.lineSeparator());
        c.append("        return ").append(GENERATED_ENUM_BY_ORDINAL_SYMBOL)
            .append("(class_value, javan_number_int_value(value));")
            .append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return ").append(GENERATED_ENUM_BY_NAME_SYMBOL).append("(class_value, value);").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitExactFunctionOrNullHelpers(final IrProgram program, final StringBuilder c) {
        final java.util.Set<String> bridgeOwners = new java.util.LinkedHashSet<>();
        for (final IrFunction function : program.functions()) {
            if ("apply".equals(function.name()) && isExactCatchNullBridge(function)) {
                bridgeOwners.add(function.owner());
            }
        }
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        final List<IrFunction> concreteTargets = new java.util.ArrayList<>();
        for (final IrFunction function : program.functions()) {
            if (bridgeOwners.contains(function.owner())) {
                continue;
            }
            if (!FALLIBLE_APPLY_METHOD_NAME.equals(function.name())) {
                continue;
            }
            if (!hasUnaryReferenceObjectShape(function)) {
                continue;
            }
            concreteTargets.add(function);
        }
        c.append("JAVAN_PROGRAM_LINKAGE void ").append(EXACT_CATCH_NULL_APPLY_SYMBOL).append("(void** result, void* self, void* arg) {").append(System.lineSeparator());
        c.append("    if (result == 0) {").append(System.lineSeparator());
        c.append("        javan_panic(\"invalid catch-null function result\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    if (self == 0) {").append(System.lineSeparator());
        c.append("        javan_panic(\"catch-null function receiver is null\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    struct javan_object_header* header = (struct javan_object_header*) self;").append(System.lineSeparator());
        if (!program.materializedLambdaTargets().isEmpty()) {
            c.append("    if (header->_javan_type_id == 0) {").append(System.lineSeparator());
            c.append("        if (header->_javan_runtime_kind != JAVAN_RUNTIME_KIND_MATERIALIZED_LAMBDA) {").append(System.lineSeparator());
            c.append("            javan_panic(\"unsupported catch-null function receiver shape\");").append(System.lineSeparator());
            c.append("        }").append(System.lineSeparator());
            emitRecoverableFunctionOrNullCall(c, MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL, List.of("self", "arg"));
            c.append("    }").append(System.lineSeparator());
        } else {
            c.append("    if (header->_javan_type_id == 0) {").append(System.lineSeparator());
            c.append("        javan_panic(\"unsupported catch-null function receiver shape\");").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
        }
        c.append("    switch (header->_javan_type_id) {").append(System.lineSeparator());
        for (final IrFunction target : concreteTargets) {
            final Integer typeId = typeIds.get(target.owner());
            if (typeId == null) {
                continue;
            }
            c.append("        case ").append(typeId.intValue()).append(": {").append(System.lineSeparator());
            emitRecoverableFunctionOrNullCall(c, target.symbol(), List.of("self", "arg"), 12);
            c.append("        }").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported catch-null function receiver shape\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static boolean isExactCatchNullBridge(final IrFunction function) {
        if (!hasUnaryReferenceObjectShape(function)) {
            return false;
        }
        if (function.instructions().size() != 1) {
            return false;
        }
        final IrInstruction instruction = function.instructions().getFirst();
        if (instruction.op() != IrInstruction.Op.RETURN_OBJECT || instruction.expression().isEmpty()) {
            return false;
        }
        final IrExpression expression = instruction.expression().orElseThrow();
        return expression.kind() == IrExpression.Kind.CALL
            && EXACT_CATCH_NULL_APPLY_SYMBOL.equals(expression.value());
    }

    private static boolean hasUnaryReferenceObjectShape(final IrFunction function) {
        return function.parameters().size() == 2
            && function.parameters().get(0).type() == IrType.OBJECT
            && function.parameters().get(1).type() == IrType.OBJECT
            && function.returnType() == IrType.OBJECT;
    }

    private static void emitExactTemporalBridgeHelpers(final StringBuilder c) {
        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(EXACT_TEMPORAL_OF_UNSUPPORTED_SYMBOL)
            .append("(void* class_value, void* text, void* function) {").append(System.lineSeparator());
        c.append("    (void) text;").append(System.lineSeparator());
        c.append("    (void) function;").append(System.lineSeparator());
        c.append("    const char* class_name = (const char*) javan_printable_object_string(class_value);").append(System.lineSeparator());
        c.append("    char message[256];").append(System.lineSeparator());
        c.append("    if (class_name != 0) {").append(System.lineSeparator());
        c.append("        snprintf(message, sizeof(message), \"unsupported exact temporal conversion runtime for %s\", class_name);").append(System.lineSeparator());
        c.append("    } else {").append(System.lineSeparator());
        c.append("        snprintf(message, sizeof(message), \"unsupported exact temporal conversion runtime\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    javan_panic(message);").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(EXACT_TEMPORAL_STRING_BRIDGE_UNSUPPORTED_SYMBOL)
            .append("(void* text, void* target_name) {").append(System.lineSeparator());
        c.append("    (void) text;").append(System.lineSeparator());
        c.append("    const char* target = (const char*) javan_printable_object_string(target_name);").append(System.lineSeparator());
        c.append("    char message[256];").append(System.lineSeparator());
        c.append("    if (target != 0) {").append(System.lineSeparator());
        c.append("        snprintf(message, sizeof(message), \"unsupported exact temporal registration bridge runtime for %s\", target);").append(System.lineSeparator());
        c.append("    } else {").append(System.lineSeparator());
        c.append("        snprintf(message, sizeof(message), \"unsupported exact temporal registration bridge runtime\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    javan_panic(message);").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(EXACT_CALENDAR_OF_MILLIS_UNSUPPORTED_SYMBOL)
            .append("(long long value) {").append(System.lineSeparator());
        c.append("    (void) value;").append(System.lineSeparator());
        c.append("    javan_panic(\"unsupported exact Calendar conversion runtime from epoch millis\");").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(EXACT_CALENDAR_OF_DATE_UNSUPPORTED_SYMBOL)
            .append("(void* value) {").append(System.lineSeparator());
        c.append("    (void) value;").append(System.lineSeparator());
        c.append("    javan_panic(\"unsupported exact Calendar conversion runtime from java.util.Date\");").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(EXACT_CALENDAR_OF_LOCAL_TIME_UNSUPPORTED_SYMBOL)
            .append("(void* value) {").append(System.lineSeparator());
        c.append("    (void) value;").append(System.lineSeparator());
        c.append("    javan_panic(\"unsupported exact Calendar conversion runtime from java.time.LocalTime\");").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(EXACT_THROWABLE_STRING_OF_UNSUPPORTED_SYMBOL)
            .append("(void* value) {").append(System.lineSeparator());
        c.append("    (void) value;").append(System.lineSeparator());
        c.append("    javan_panic(\"unsupported exact Throwable string rendering runtime\");").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void* ").append(TEMPORAL_CONVERSION_LAMBDA_UNSUPPORTED_SYMBOL)
            .append("(void* method_display) {").append(System.lineSeparator());
        c.append("    char message[512];").append(System.lineSeparator());
        c.append("    const char* method_text = (const char*) javan_printable_object_string(method_display);").append(System.lineSeparator());
        c.append("    snprintf(message, sizeof(message), \"unsupported temporal conversion lambda runtime: %s\", method_text);")
            .append(System.lineSeparator());
        c.append("    javan_panic(message);").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitRecoverableFunctionOrNullCall(
        final StringBuilder c,
        final String symbol,
        final List<String> arguments
    ) {
        emitRecoverableFunctionOrNullCall(c, symbol, arguments, 8);
    }

    private static void emitRecoverableFunctionOrNullCall(
        final StringBuilder c,
        final String symbol,
        final List<String> arguments,
        final int indent
    ) {
        final StringBuilder paddingBuilder = new StringBuilder();
        for (int index = 0; index < indent; index++) {
            paddingBuilder.append(' ');
        }
        final String padding = paddingBuilder.toString();
        final StringBuilder argumentsBuilder = new StringBuilder();
        for (int index = 0; index < arguments.size(); index++) {
            if (index > 0) {
                argumentsBuilder.append(", ");
            }
            argumentsBuilder.append(arguments.get(index));
        }
        c.append(padding).append("JavanPanicScope javan_function_or_null_scope;").append(System.lineSeparator());
        c.append(padding).append("jmp_buf javan_function_or_null_target;").append(System.lineSeparator());
        c.append(padding).append("void* javan_function_or_null_result = 0;").append(System.lineSeparator());
        c.append(padding).append("void** javan_function_or_null_roots[] = {").append(System.lineSeparator());
        c.append(padding).append("    (void**) &javan_function_or_null_result").append(System.lineSeparator());
        c.append(padding).append("};").append(System.lineSeparator());
        c.append(padding).append("javan_root_frame_push(javan_function_or_null_roots, 1);").append(System.lineSeparator());
        c.append(padding).append("javan_panic_scope_push(&javan_function_or_null_scope, &javan_function_or_null_target);").append(System.lineSeparator());
        c.append(padding).append("if (setjmp(javan_function_or_null_target) != 0) {").append(System.lineSeparator());
        c.append(padding).append("    javan_root_frame_pop(javan_function_or_null_roots);").append(System.lineSeparator());
        c.append(padding).append("    javan_clear_error();").append(System.lineSeparator());
        c.append(padding).append("    return;").append(System.lineSeparator());
        c.append(padding).append("}").append(System.lineSeparator());
        c.append(padding).append(symbol)
            .append("((void**) &javan_function_or_null_result")
            .append(argumentsBuilder.length() == 0 ? "" : ", ")
            .append(argumentsBuilder.toString())
            .append(");")
            .append(System.lineSeparator());
        c.append(padding).append("if (javan_pending_has() != 0) {").append(System.lineSeparator());
        c.append(padding).append("    if (javan_pending_type_assignable_to((void*) \"java/lang/Exception\") != 0) {")
            .append(System.lineSeparator());
        c.append(padding).append("        javan_pending_clear();").append(System.lineSeparator());
        c.append(padding).append("        javan_panic_scope_pop(&javan_function_or_null_scope);")
            .append(System.lineSeparator());
        c.append(padding).append("        javan_root_frame_pop(javan_function_or_null_roots);")
            .append(System.lineSeparator());
        c.append(padding).append("        return;").append(System.lineSeparator());
        c.append(padding).append("    }").append(System.lineSeparator());
        c.append(padding).append("    javan_panic_scope_pop(&javan_function_or_null_scope);")
            .append(System.lineSeparator());
        c.append(padding).append("    javan_root_frame_pop(javan_function_or_null_roots);")
            .append(System.lineSeparator());
        c.append(padding).append("    javan_pending_panic();").append(System.lineSeparator());
        c.append(padding).append("    return;").append(System.lineSeparator());
        c.append(padding).append("}").append(System.lineSeparator());
        c.append(padding).append("javan_panic_scope_pop(&javan_function_or_null_scope);").append(System.lineSeparator());
        c.append(padding).append("javan_runtime_lock_enter();").append(System.lineSeparator());
        c.append(padding).append("*result = javan_function_or_null_result;").append(System.lineSeparator());
        c.append(padding).append("javan_runtime_lock_leave();").append(System.lineSeparator());
        c.append(padding).append("javan_root_frame_pop(javan_function_or_null_roots);").append(System.lineSeparator());
        c.append(padding).append("return;").append(System.lineSeparator());
    }

    private static void emitGeneratedObjectClassHelpers(final IrProgram program, final StringBuilder c) {
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        c.append("void* javan_generated_object_get_class(void* value) {").append(System.lineSeparator());
        c.append("    if (value == 0) {").append(System.lineSeparator());
        c.append("        javan_panic(\"null object has no class\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    switch (((struct javan_object_header*) value)->_javan_type_id) {").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            final int typeId = typeIds.get(classInfo.jvmName()).intValue();
            c.append("        case ").append(typeId).append(": return javan_runtime_class_literal(")
                .append(emitCStringLiteral(displayClassName(classInfo.jvmName())))
                .append(", ")
                .append(typeId)
                .append(", ")
                .append(classInfo.enumClass() ? 1 : 0)
                .append(", 0, 1, ")
                .append(typeId)
                .append(");")
                .append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported generated object type\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitClassForNameHelper(final IrProgram program, final StringBuilder c) {
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        c.append("JAVAN_PROGRAM_LINKAGE void* javan_generated_class_for_name(void* name_value, int initialize, void* loader) {")
            .append(System.lineSeparator());
        c.append("    if (name_value == NULL) {").append(System.lineSeparator());
        c.append("        return NULL;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    if (loader != NULL && !javan_is_system_class_loader(loader)) return NULL;")
            .append(System.lineSeparator());
        c.append("    int bootstrap_only = loader == NULL;").append(System.lineSeparator());
        c.append("    const char* name = (const char*) name_value;").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            final int typeId = typeIds.get(classInfo.jvmName()).intValue();
            c.append("    if (!bootstrap_only && javan_string_equals(name, ")
                .append(emitCStringLiteral(displayClassName(classInfo.jvmName())))
                .append(")) {")
                .append(System.lineSeparator());
            c.append("        if (initialize) {").append(System.lineSeparator());
            emitClassInitialization(program, classInfo.jvmName(), c);
            c.append("        }").append(System.lineSeparator());
            c.append("        return javan_runtime_class_literal(")
                .append(emitCStringLiteral(displayClassName(classInfo.jvmName())))
                .append(", ")
                .append(typeId)
                .append(", ")
                .append(classInfo.enumClass() ? 1 : 0)
                .append(", 0, 1, ")
                .append(typeId)
                .append(");")
                .append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
        }
        c.append("    return javan_runtime_class_for_name_known(name_value, bootstrap_only);")
            .append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitMethodMetadata(final IrProgram program, final StringBuilder c) {
        for (final Map.Entry<IrMethodMetadata, Integer> entry : methodMetadataSymbols(program).entrySet()) {
            final IrMethodMetadata method = entry.getKey();
            final int symbol = entry.getValue().intValue();
            if (!method.parameterDescriptors().isEmpty()) {
                c.append("static const char* ")
                    .append(methodParameterMetadataSymbol(symbol))
                    .append("[] = {");
                for (int index = 0; index < method.parameterDescriptors().size(); index++) {
                    if (index > 0) {
                        c.append(", ");
                    }
                    c.append(emitCStringLiteral(reflectionTypeName(method.parameterDescriptors().get(index))));
                }
                c.append("};").append(System.lineSeparator());
            }
            if (!method.protectedOverrideCallerJvmNames().isEmpty()) {
                c.append("static const char* ")
                    .append(methodOverrideCallerMetadataSymbol(symbol))
                    .append("[] = {");
                for (int index = 0; index < method.protectedOverrideCallerJvmNames().size(); index++) {
                    if (index > 0) {
                        c.append(", ");
                    }
                    c.append(emitCStringLiteral(displayClassName(
                        method.protectedOverrideCallerJvmNames().get(index)
                    )));
                }
                c.append("};").append(System.lineSeparator());
            }
            c.append("static const JavanMethodMetadata ")
                .append(methodMetadataSymbol(symbol))
                .append(" = {JAVAN_METHOD_METADATA_MAGIC, ")
                .append(method.parameterDescriptors().size())
                .append(", ")
                .append(method.modifiers())
                .append(", ")
                .append(method.declaringPublic() ? 1 : 0)
                .append(", ")
                .append(method.overrideAllowed() ? 1 : 0)
                .append(", ")
                .append(method.protectedOverrideCallerJvmNames().size())
                .append(", ")
                .append(method.protectedOverrideCallerJvmNames().isEmpty()
                    ? "NULL"
                    : methodOverrideCallerMetadataSymbol(symbol))
                .append(", ")
                .append(emitCStringLiteral(method.name()))
                .append(", ")
                .append(emitCStringLiteral(displayClassName(method.declaringJvmName())))
                .append(", ")
                .append(emitCStringLiteral(displayClassName(method.declaringNestJvmName())))
                .append(", ")
                .append(emitCStringLiteral(reflectionTypeName(method.returnDescriptor())))
                .append(", ")
                .append(method.parameterDescriptors().isEmpty()
                    ? "NULL"
                    : methodParameterMetadataSymbol(symbol))
                .append("};")
                .append(System.lineSeparator());
        }
    }

    private static void emitFieldLookupHelper(final IrProgram program, final StringBuilder c) {
        c.append("JAVAN_PROGRAM_LINKAGE int javan_generated_class_get_declared_field(void** result, void* class_value, void* name_value) {")
            .append(System.lineSeparator());
        c.append("    *result = NULL;").append(System.lineSeparator());
        for (final IrReflectedClass classInfo : program.reflectedClasses()) {
            for (final IrFieldMetadata field : classInfo.declaredFields()) {
                c.append("    if (javan_class_name_equals(class_value, ")
                    .append(emitCStringLiteral(displayClassName(field.declaringJvmName())))
                    .append(") && javan_string_equals((const char*) name_value, ")
                    .append(emitCStringLiteral(field.name())).append(")) {").append(System.lineSeparator());
                c.append("        static const JavanMethodMetadata metadata = {JAVAN_METHOD_METADATA_MAGIC, 0, ")
                    .append(field.modifiers()).append(", ").append(field.declaringPublic() ? 1 : 0)
                    .append(", 0, 0, NULL, ").append(emitCStringLiteral(field.name())).append(", ")
                    .append(emitCStringLiteral(displayClassName(field.declaringJvmName()))).append(", ")
                    .append(emitCStringLiteral(displayClassName(field.declaringNestJvmName()))).append(", ")
                    .append(emitCStringLiteral(reflectionTypeName(field.descriptor()))).append(", NULL};")
                    .append(System.lineSeparator());
                c.append("        javan_field_new_into(result, &metadata);").append(System.lineSeparator());
                c.append("        return 1;").append(System.lineSeparator());
                c.append("    }").append(System.lineSeparator());
            }
        }
        c.append("    if (javan_class_is_array(class_value) || javan_class_is_primitive(class_value) || javan_class_is_compiled(class_value)) return 0;")
            .append(System.lineSeparator());
        c.append("    return -1;").append(System.lineSeparator()).append("}")
            .append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitFieldEnumerationHelper(final IrProgram program, final StringBuilder c) {
        c.append("JAVAN_PROGRAM_LINKAGE int javan_generated_class_get_declared_fields(void** result, void* class_value) {\n");
        c.append("    *result = NULL;\n");
        c.append("    if (javan_class_is_array(class_value) || javan_class_is_primitive(class_value)) {\n")
            .append("        javan_runtime_lock_enter(); *result = javan_object_array_new(0, \"[Ljava.lang.reflect.Field;\"); javan_runtime_lock_leave(); return 1;\n    }\n");
        for (final IrReflectedClass owner : program.reflectedClasses()) {
            if (!owner.declaredFieldsEnumerable()) continue;
            c.append("    if (javan_class_name_equals(class_value, ")
                .append(emitCStringLiteral(displayClassName(owner.jvmName()))).append(")) {\n")
                .append("        javan_runtime_lock_enter();\n")
                .append("        void* field = NULL; void** roots[] = { &field }; javan_root_frame_push(roots, 1);\n")
                .append("        *result = javan_object_array_new(").append(owner.declaredFields().size())
                .append(", \"[Ljava.lang.reflect.Field;\");\n");
            for (int index = 0; index < owner.declaredFields().size(); index++) {
                final IrFieldMetadata field = owner.declaredFields().get(index);
                c.append("        { static const JavanMethodMetadata metadata = {JAVAN_METHOD_METADATA_MAGIC, 0, ")
                    .append(field.modifiers()).append(", ").append(field.declaringPublic() ? 1 : 0)
                    .append(", 0, 0, NULL, ").append(emitCStringLiteral(field.name())).append(", ")
                    .append(emitCStringLiteral(displayClassName(field.declaringJvmName()))).append(", ")
                    .append(emitCStringLiteral(displayClassName(field.declaringNestJvmName()))).append(", ")
                    .append(emitCStringLiteral(reflectionTypeName(field.descriptor()))).append(", NULL};\n")
                    .append("          javan_field_new_into(&field, &metadata); javan_object_array_set(*result, ")
                    .append(index).append(", field); }\n");
            }
            c.append("        javan_root_frame_pop(roots); javan_runtime_lock_leave(); return 1;\n    }\n");
        }
        c.append("    return -1;\n}\n\n");
    }

    private static void emitFieldObjectAccessHelper(final IrProgram program, final StringBuilder c) {
        c.append("JAVAN_PROGRAM_LINKAGE void javan_generated_field_get(void** result, void* field, void* target, void* caller, void* caller_nest) {\n")
            .append("    const JavanMethodMetadata* metadata = javan_method_metadata(field);\n");
        for (final IrReflectedClass owner : program.reflectedClasses()) {
            for (final IrFieldMetadata field : owner.declaredFields()) {
                if ((field.modifiers() & 0x0040) != 0) continue;
                IrClass layout = null;
                for (final IrClass candidate : program.classes()) {
                    if (candidate.jvmName().equals(field.declaringJvmName())) layout = candidate;
                }
                if (layout == null) continue;
                final boolean staticField = (field.modifiers() & 0x0008) != 0;
                c.append("    if (javan_string_equals(metadata->declaring_name, ")
                    .append(emitCStringLiteral(displayClassName(field.declaringJvmName())))
                    .append(") && javan_string_equals(metadata->name, ")
                    .append(emitCStringLiteral(field.name())).append(")) {\n");
                emitReflectiveFieldAccessGuard(program, c, field, staticField, "return;");
                final String value = staticField ? staticFieldSymbol(field.declaringJvmName(), field.name())
                    : "((struct " + layout.symbol() + "*) target)->" + fieldSymbol(field.name());
                final String converted = switch (field.descriptor()) {
                    case "B" -> "javan_i2b(" + value + ")";
                    case "S" -> "javan_i2s(" + value + ")";
                    case "C" -> "(" + value + " & 65535)";
                    case "Z" -> "(" + value + " & 1)";
                    default -> value;
                };
                final String result = field.descriptor().startsWith("L") || field.descriptor().startsWith("[")
                    ? converted : reflectiveBox(field.descriptor()) + "(" + converted + ")";
                c.append("        javan_runtime_lock_enter();\n")
                    .append("        *result = ").append(result).append(";\n")
                    .append("        javan_runtime_lock_leave();\n")
                    .append("        return;\n    }\n");
            }
        }
        c.append("    javan_pending_throw(\"java/lang/UnsupportedOperationException\", NULL, NULL, NULL, NULL, -1, -1, NULL);\n}\n\n");
    }

    private static void emitFieldObjectSetHelper(final IrProgram program, final StringBuilder c) {
        c.append("JAVAN_PROGRAM_LINKAGE int javan_generated_field_set(void* field, void* target, void* caller, void* caller_nest, void* new_value) {\n")
            .append("    const JavanMethodMetadata* metadata = javan_method_metadata(field);\n");
        for (final IrReflectedClass owner : program.reflectedClasses()) {
            for (final IrFieldMetadata field : owner.declaredFields()) {
                if ((field.modifiers() & (0x0040 | 0x0010)) != 0) continue;
                IrClass layout = null;
                for (final IrClass candidate : program.classes()) {
                    if (candidate.jvmName().equals(field.declaringJvmName())) layout = candidate;
                }
                if (layout == null) continue;
                final boolean staticField = (field.modifiers() & 0x0008) != 0;
                c.append("    if (javan_string_equals(metadata->declaring_name, ")
                    .append(emitCStringLiteral(displayClassName(field.declaringJvmName())))
                    .append(") && javan_string_equals(metadata->name, ")
                    .append(emitCStringLiteral(field.name())).append(")) {\n");
                emitReflectiveFieldAccessGuard(program, c, field, staticField, "return 0;");
                final String destination = staticField ? staticFieldSymbol(field.declaringJvmName(), field.name())
                    : "((struct " + layout.symbol() + "*) target)->" + fieldSymbol(field.name());
                if (field.descriptor().startsWith("L") || field.descriptor().startsWith("[")) {
                    c.append("        if (javan_field_type_supported(field) == 0) { javan_pending_throw(\"java/lang/UnsupportedOperationException\", NULL, NULL, NULL, NULL, -1, -1, NULL); return 0; }\n")
                        .append("        void* converted = NULL;\n")
                        .append("        javan_runtime_lock_enter();\n")
                        .append("        if (javan_reflection_convert_value(new_value, 0, ")
                        .append(emitCStringLiteral(reflectionTypeName(field.descriptor())))
                        .append(", &converted) == 0) { javan_runtime_lock_leave(); return 0; }\n")
                        .append("        ").append(destination).append(" = converted;\n")
                        .append("        javan_runtime_lock_leave();\n")
                        .append("        return 0;\n    }\n");
                    continue;
                }
                final String cType = switch (field.descriptor()) {
                    case "J" -> "long long";
                    case "F" -> "float";
                    case "D" -> "double";
                    default -> "int";
                };
                c.append("        ").append(cType).append(" converted = 0;\n")
                    .append("        javan_runtime_lock_enter();\n")
                    .append("        if (javan_reflection_convert_value(new_value, '")
                    .append(field.descriptor()).append("', NULL, &converted) == 0) { javan_runtime_lock_leave(); return 0; }\n")
                    .append("        ").append(destination).append(" = converted;\n")
                    .append("        javan_runtime_lock_leave();\n")
                    .append("        return 0;\n    }\n");
            }
        }
        c.append("    javan_pending_throw(\"java/lang/UnsupportedOperationException\", NULL, NULL, NULL, NULL, -1, -1, NULL); return 0;\n}\n\n");
    }

    private static void emitReflectiveFieldAccessGuard(
        final IrProgram program,
        final StringBuilder c,
        final IrFieldMetadata field,
        final boolean staticField,
        final String failureReturn
    ) {
        if (!staticField) {
            c.append("        if (target == NULL) { javan_pending_throw(\"java/lang/NullPointerException\", NULL, NULL, NULL, NULL, -1, -1, NULL); ")
                .append(failureReturn).append(" }\n");
        }
        c.append(staticField ? "        int access = javan_method_can_access(field, NULL, caller, caller_nest);\n" : "        int access = javan_method_can_access(field, target, caller, caller_nest);\n")
            .append("        if (access < 0 && !javan_field_caller_can_access(field, target, caller, caller_nest)) access = 0;\n")
            .append("        if (access < 0) { javan_pending_throw(\"java/lang/IllegalArgumentException\", NULL, NULL, NULL, NULL, -1, -1, NULL); ")
            .append(failureReturn).append(" }\n")
            .append("        if (access == 0) { javan_pending_throw(\"java/lang/IllegalAccessException\", NULL, NULL, NULL, NULL, -1, -1, NULL); ")
            .append(failureReturn).append(" }\n");
        if (staticField && program.classInitializationDependencies().containsKey(field.declaringJvmName())) {
            c.append("        ").append(classInitializationSymbol(field.declaringJvmName())).append("();\n")
                .append("        if (javan_pending_has()) ").append(failureReturn).append("\n");
        }
    }

    private static void emitFieldPrimitiveAccessHelper(final IrProgram program, final StringBuilder c, final String operation) {
        final boolean write = operation.startsWith("set_");
        final boolean wide = operation.endsWith("_long");
        final boolean doubleValue = operation.endsWith("_double");
        final boolean floatValue = operation.endsWith("_float");
        final boolean booleanValue = operation.endsWith("_boolean");
        final boolean byteValue = operation.endsWith("_byte");
        final boolean shortValue = operation.endsWith("_short");
        final boolean charValue = operation.endsWith("_char");
        final boolean smallIntegralWrite = write && (byteValue || shortValue || charValue);
        if (doubleValue && !write) c.append("JAVAN_PROGRAM_LINKAGE double javan_generated_field_");
        else if (floatValue && !write) c.append("JAVAN_PROGRAM_LINKAGE float javan_generated_field_");
        else c.append(wide && !write ? "JAVAN_PROGRAM_LINKAGE long long javan_generated_field_" : "JAVAN_PROGRAM_LINKAGE int javan_generated_field_");
        c
            .append(operation).append("(void* field, void* target, void* caller, void* caller_nest")
            .append(write ? doubleValue ? ", double new_value) {\n" : floatValue ? ", float new_value) {\n" : wide ? ", long long new_value) {\n" : ", int new_value) {\n" : ") {\n")
            .append("    const JavanMethodMetadata* metadata = javan_method_metadata(field);\n");
        for (final IrReflectedClass owner : program.reflectedClasses()) {
            for (final IrFieldMetadata field : owner.declaredFields()) {
                if (!(write ? booleanValue ? "Z".equals(field.descriptor())
                    : smallIntegralWrite ? true
                    : doubleValue ? "D".equals(field.descriptor())
                    : floatValue ? List.of("F", "D").contains(field.descriptor())
                    : wide ? List.of("J", "F", "D").contains(field.descriptor())
                    : List.of("I", "J", "F", "D").contains(field.descriptor())
                    : booleanValue ? "Z".equals(field.descriptor())
                    : "get_byte".equals(operation) ? "B".equals(field.descriptor())
                    : "get_short".equals(operation) ? List.of("B", "S").contains(field.descriptor())
                    : "get_char".equals(operation) ? "C".equals(field.descriptor())
                    : doubleValue ? List.of("B", "S", "C", "I", "J", "F", "D").contains(field.descriptor())
                    : floatValue ? List.of("B", "S", "C", "I", "J", "F").contains(field.descriptor())
                    : wide ? List.of("B", "S", "C", "I", "J").contains(field.descriptor())
                    : List.of("B", "S", "C", "I").contains(field.descriptor()))
                    || (field.modifiers() & (0x0040 | (write ? 0x0010 : 0))) != 0) continue;
                IrClass layout = null;
                for (final IrClass candidate : program.classes()) {
                    if (candidate.jvmName().equals(field.declaringJvmName())) layout = candidate;
                }
                if (layout == null) continue;
                final boolean staticField = (field.modifiers() & 0x0008) != 0;
                c.append("    if (javan_string_equals(metadata->declaring_name, ")
                    .append(emitCStringLiteral(displayClassName(field.declaringJvmName())))
                    .append(") && javan_string_equals(metadata->name, ")
                    .append(emitCStringLiteral(field.name())).append(")) {\n");
                emitReflectiveFieldAccessGuard(program, c, field, staticField, "return 0;");
                final String value = staticField ? staticFieldSymbol(field.declaringJvmName(), field.name())
                    : "((struct " + layout.symbol() + "*) target)->" + fieldSymbol(field.name());
                final String converted = switch (field.descriptor()) {
                    case "B" -> "javan_i2b(" + value + ")";
                    case "S" -> "javan_i2s(" + value + ")";
                    case "C" -> "(" + value + " & 65535)";
                    case "Z" -> "(" + value + " & 1)";
                    default -> value;
                };
                if (write) {
                    if ((byteValue && !List.of("B", "S", "I", "J", "F", "D").contains(field.descriptor()))
                        || (shortValue && !List.of("S", "I", "J", "F", "D").contains(field.descriptor()))
                        || (charValue && !List.of("C", "I", "J", "F", "D").contains(field.descriptor()))) {
                        c.append("        javan_pending_throw(\"java/lang/IllegalArgumentException\", NULL, NULL, NULL, NULL, -1, -1, NULL); return 0;\n    }\n");
                    } else {
                        c.append("        ").append(value).append(booleanValue ? " = (new_value & 1); return 0;\n    }\n" : " = new_value; return 0;\n    }\n");
                    }
                } else {
                    c.append("        return ").append(converted).append(";\n    }\n");
                }
            }
        }
        c.append("    javan_pending_throw(\"java/lang/UnsupportedOperationException\", NULL, NULL, NULL, NULL, -1, -1, NULL); return 0;\n}\n\n");
    }

    private static void emitMethodLookupHelper(
        final IrProgram program,
        final StringBuilder c,
        final boolean declared
    ) {
        c.append("JAVAN_PROGRAM_LINKAGE void* ")
            .append(declared ? "javan_generated_class_get_declared_method" : "javan_generated_class_get_method")
            .append("(")
            .append("void* class_value, void* name_value, void* parameter_types) {")
            .append(System.lineSeparator());
        c.append("    if (class_value == NULL || name_value == NULL) return NULL;")
            .append(System.lineSeparator());
        c.append("    int parameter_count = parameter_types == NULL ? 0 : javan_array_length(parameter_types);")
            .append(System.lineSeparator());
        final List<IrReflectedClass> reflectedClasses = program.reflectedClasses();
        final Map<IrMethodMetadata, Integer> symbols = methodMetadataSymbols(program);
        for (final IrReflectedClass classInfo : reflectedClasses) {
            final List<IrMethodMetadata> methods = declared
                ? classInfo.declaredMethods()
                : classInfo.publicMethods();
            for (final IrMethodMetadata method : methods) {
                c.append("    if (");
                if (classInfo.arrayFamily()) {
                    c.append("javan_class_is_array(class_value) != 0");
                } else {
                    c.append("javan_class_name_equals(class_value, ")
                        .append(emitCStringLiteral(displayClassName(classInfo.jvmName())))
                        .append(")");
                }
                c.append(" && parameter_count == ").append(method.parameterDescriptors().size())
                    .append(" && javan_string_equals((const char*) name_value, ")
                    .append(emitCStringLiteral(method.name())).append(")");
                for (int parameter = 0; parameter < method.parameterDescriptors().size(); parameter++) {
                    c.append(" && javan_class_name_equals(javan_object_array_get(parameter_types, ")
                        .append(parameter).append("), ")
                        .append(emitCStringLiteral(reflectionTypeName(method.parameterDescriptors().get(parameter))))
                        .append(")");
                }
                c.append(") {").append(System.lineSeparator());
                c.append("        return javan_method_new(&")
                    .append(methodMetadataSymbol(symbols.get(method).intValue()))
                    .append(");").append(System.lineSeparator());
                c.append("    }").append(System.lineSeparator());
            }
        }
        c.append("    return NULL;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitMethodInvocationHelper(final IrProgram program, final StringBuilder c) {
        final Map<IrMethodMetadata, Integer> symbols = methodMetadataSymbols(program);
        c.append("JAVAN_PROGRAM_LINKAGE void ").append(GENERATED_METHOD_INVOKE_SYMBOL)
            .append("(void** result, void* method, void* target, void* arguments, void* caller, void* caller_nest) {")
            .append(System.lineSeparator());
        c.append("    const JavanMethodMetadata* metadata = javan_method_metadata(method);")
            .append(System.lineSeparator());
        for (final Map.Entry<IrMethodMetadata, Integer> entry : symbols.entrySet()) {
            final IrMethodMetadata reflected = entry.getKey();
            if ("<init>".equals(reflected.name())) {
                continue;
            }
            final String descriptor = BytecodeToIR.methodDescriptor(reflected);
            final boolean staticMethod = (reflected.modifiers() & 0x0008) != 0;
            final String direct = BytecodeToIR.symbol(new javan.analysis.EntryPoint(
                reflected.declaringJvmName(), reflected.name(), descriptor
            ));
            final String dispatch = BytecodeToIR.dispatchSymbol(new javan.classfile.MethodRef(
                reflected.declaringJvmName(), reflected.name(), descriptor
            ));
            final String targetSymbol = staticMethod ? direct : dispatch;
            if (staticMethod ? !containsFunction(program, direct) : !containsDispatch(program, dispatch)) {
                continue;
            }
            c.append("    if (metadata == &")
                .append(methodMetadataSymbol(entry.getValue().intValue()))
                .append(") {").append(System.lineSeparator());
            if (!staticMethod) {
                c.append("        if (target == NULL) {").append(System.lineSeparator());
                emitReflectiveFailure(c, "java/lang/NullPointerException", "target", "            ");
                c.append("        }").append(System.lineSeparator());
            }
            c.append("        int access = javan_method_can_access(method, ")
                .append(staticMethod ? "NULL" : "target")
                .append(", caller, caller_nest);").append(System.lineSeparator());
            c.append("        if (access < 0) {").append(System.lineSeparator());
            emitReflectiveFailure(c, "java/lang/IllegalArgumentException", "object is not an instance", "            ");
            c.append("        }").append(System.lineSeparator());
            c.append("        if (access == 0) {").append(System.lineSeparator());
            emitReflectiveFailure(c, "java/lang/IllegalAccessException", "method is not accessible", "            ");
            c.append("        }").append(System.lineSeparator());
            c.append("        if (javan_reflection_argument_count(arguments) != ")
                .append(reflected.parameterDescriptors().size()).append(") {")
                .append(System.lineSeparator());
            emitReflectiveFailure(c, "java/lang/IllegalArgumentException", "wrong number of arguments", "            ");
            c.append("        }").append(System.lineSeparator());
            emitReflectiveArguments(c, reflected);
            c.append("        if (javan_pending_has() != 0) return;").append(System.lineSeparator());
            c.append("        void* invocation_cause = NULL;").append(System.lineSeparator());
            c.append("        void** invocation_roots[] = { &invocation_cause };").append(System.lineSeparator());
            c.append("        javan_root_frame_push(invocation_roots, 1);").append(System.lineSeparator());
            if (staticMethod && program.classInitializationDependencies().containsKey(reflected.declaringJvmName())) {
                c.append("        ").append(classInitializationSymbol(reflected.declaringJvmName()))
                    .append("();").append(System.lineSeparator());
                c.append("        if (javan_pending_has()) {").append(System.lineSeparator());
                c.append("            javan_root_frame_pop(invocation_roots);").append(System.lineSeparator());
                c.append("            return;").append(System.lineSeparator());
                c.append("        }").append(System.lineSeparator());
            }
            emitReflectiveCall(c, reflected, targetSymbol, staticMethod);
            c.append("        if (javan_pending_has() != 0) {").append(System.lineSeparator());
            c.append("            javan_pending_catch_into(&invocation_cause);").append(System.lineSeparator());
            c.append("            javan_pending_throw_with_cause(\"java/lang/reflect/InvocationTargetException\", NULL, invocation_cause);")
                .append(System.lineSeparator());
            c.append("        }").append(System.lineSeparator());
            c.append("        javan_root_frame_pop(invocation_roots);").append(System.lineSeparator());
            c.append("        return;").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
        }
        emitReflectiveFailure(
            c,
            "java/lang/UnsupportedOperationException",
            "method target is outside the compiled invocation set",
            "    "
        );
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitConstructorLookupHelper(final IrProgram program, final StringBuilder c) {
        final Map<IrMethodMetadata, Integer> symbols = methodMetadataSymbols(program);
        c.append("JAVAN_PROGRAM_LINKAGE void javan_generated_class_get_declared_constructor(void** result, void* type, void* parameters, int public_only) {\n")
            .append("    if (type == NULL) return;\n")
            .append("    int count = parameters == NULL ? 0 : javan_array_length(parameters);\n");
        for (final IrReflectedClass reflectedClass : program.reflectedClasses()) {
            for (final IrMethodMetadata constructor : reflectedClass.declaredConstructors()) {
                c.append("    if (");
                if ((constructor.modifiers() & 1) == 0) c.append("!public_only && ");
                c.append("javan_class_name_equals(type, ")
                    .append(emitCStringLiteral(displayClassName(reflectedClass.jvmName())))
                    .append(") && count == ").append(constructor.parameterDescriptors().size());
                for (int index = 0; index < constructor.parameterDescriptors().size(); index++) {
                    c.append(" && javan_class_name_equals(javan_object_array_get(parameters, ")
                        .append(index).append("), ")
                        .append(emitCStringLiteral(reflectionTypeName(constructor.parameterDescriptors().get(index))))
                        .append(")");
                }
                c.append(") { javan_constructor_new_into(result, &")
                    .append(methodMetadataSymbol(symbols.get(constructor).intValue())).append("); return; }\n");
            }
        }
        c.append("    if (javan_class_is_array(type) || javan_class_is_primitive(type)) return;\n");
        for (final IrClass classInfo : program.classes()) {
            c.append("    if (javan_class_name_equals(type, ")
                .append(emitCStringLiteral(displayClassName(classInfo.jvmName())))
                .append(")) return;\n");
        }
        c.append("    javan_pending_throw(\"java/lang/UnsupportedOperationException\", ")
            .append("javan_string_from(\"platform constructor reflection is not supported\"), NULL, NULL, NULL, -1, -1, NULL);\n")
            .append("    return;\n}\n\n");
    }

    private static void emitConstructorInvocationHelper(final IrProgram program, final StringBuilder c) {
        final Map<IrMethodMetadata, Integer> symbols = methodMetadataSymbols(program);
        c.append("JAVAN_PROGRAM_LINKAGE void javan_generated_constructor_invoke(void** result, void* constructor, void* arguments, void* caller, void* caller_nest) {\n")
            .append("    const JavanMethodMetadata* metadata = javan_method_metadata(constructor);\n");
        for (final Map.Entry<IrMethodMetadata, Integer> entry : symbols.entrySet()) {
            final IrMethodMetadata constructor = entry.getKey();
            if (!"<init>".equals(constructor.name())) continue;
            final String symbol = BytecodeToIR.symbol(new javan.analysis.EntryPoint(
                constructor.declaringJvmName(), constructor.name(), BytecodeToIR.methodDescriptor(constructor)));
            if (!containsFunction(program, symbol)) continue;
            c.append("    if (metadata == &").append(methodMetadataSymbol(entry.getValue().intValue())).append(") {\n")
                .append("        if (javan_method_can_access(constructor, NULL, caller, caller_nest) == 0) {\n");
            emitReflectiveFailure(c, "java/lang/IllegalAccessException", "constructor is not accessible", "            ");
            c.append("        }\n");
            for (final IrReflectedClass type : program.reflectedClasses()) {
                if (!type.jvmName().equals(constructor.declaringJvmName())) continue;
                if (type.enumClass()) {
                    emitReflectiveFailure(c, "java/lang/IllegalArgumentException", "cannot construct enum", "        ");
                } else if (type.abstractClass()) {
                    emitReflectiveFailure(c, "java/lang/InstantiationException", "cannot construct abstract class", "        ");
                }
                break;
            }
            c.append("        if (javan_reflection_argument_count(arguments) != ")
                .append(constructor.parameterDescriptors().size()).append(") {\n");
            emitReflectiveFailure(c, "java/lang/IllegalArgumentException", "wrong number of arguments", "            ");
            c.append("        }\n");
            emitReflectiveArguments(c, constructor);
            c.append("        if (javan_pending_has()) return;\n")
                .append("        void* instance = NULL;\n        void* cause = NULL;\n")
                .append("        void** roots[] = {&instance, &cause};\n        javan_root_frame_push(roots, 2);\n");
            if (program.classInitializationDependencies().containsKey(constructor.declaringJvmName())) {
                c.append("        ").append(classInitializationSymbol(constructor.declaringJvmName())).append("();\n")
                    .append("        if (javan_pending_has()) { javan_root_frame_pop(roots); return; }\n");
            }
            c.append("        javan_runtime_lock_enter();\n        instance = ")
                .append(allocatorSymbol(constructor.declaringJvmName())).append("();\n")
                .append("        javan_runtime_lock_leave();\n")
                .append("        ").append(symbol).append("(instance");
            for (int index = 0; index < constructor.parameterDescriptors().size(); index++) {
                c.append(", invocation_arg_").append(index);
            }
            c.append(");\n        if (javan_pending_has()) {\n")
                .append("            javan_pending_catch_into(&cause);\n")
                .append("            javan_pending_throw_with_cause(\"java/lang/reflect/InvocationTargetException\", NULL, cause);\n")
                .append("        } else { *result = instance; }\n")
                .append("        javan_root_frame_pop(roots);\n        return;\n    }\n");
        }
        emitReflectiveFailure(c, "java/lang/UnsupportedOperationException", "constructor target is outside the compiled invocation set", "    ");
        c.append("}\n\n");
    }

    private static void emitReflectiveCall(
        final StringBuilder c,
        final IrMethodMetadata method,
        final String targetSymbol,
        final boolean staticMethod
    ) {
        final StringBuilder arguments = new StringBuilder();
        if (!staticMethod) {
            arguments.append("target");
        }
        for (int index = 0; index < method.parameterDescriptors().size(); index++) {
            if (!arguments.isEmpty()) {
                arguments.append(", ");
            }
            arguments.append("invocation_arg_").append(index);
        }
        final String argumentText = arguments.toString();
        final String returnDescriptor = method.returnDescriptor();
        if (returnDescriptor.startsWith("L") || returnDescriptor.startsWith("[")) {
            c.append("        ").append(targetSymbol).append("(result");
            if (!arguments.isEmpty()) {
                c.append(", ").append(argumentText);
            }
            c.append(");").append(System.lineSeparator());
            return;
        }
        if ("V".equals(returnDescriptor)) {
            c.append("        ").append(targetSymbol).append('(').append(argumentText).append(");")
                .append(System.lineSeparator());
            c.append("        *result = NULL;").append(System.lineSeparator());
            return;
        }
        c.append("        *result = ").append(reflectiveBox(returnDescriptor)).append('(')
            .append(targetSymbol).append('(').append(argumentText).append("));")
            .append(System.lineSeparator());
    }

    private static void emitReflectiveArguments(final StringBuilder c, final IrMethodMetadata method) {
        for (int index = 0; index < method.parameterDescriptors().size(); index++) {
            final String descriptor = method.parameterDescriptors().get(index);
            final String cType;
            if (descriptor.startsWith("L") || descriptor.startsWith("[")) {
                cType = "void*";
            } else if ("J".equals(descriptor)) {
                cType = "long long";
            } else if ("F".equals(descriptor)) {
                cType = "float";
            } else if ("D".equals(descriptor)) {
                cType = "double";
            } else {
                cType = "int";
            }
            c.append("        ").append(cType).append(" invocation_arg_").append(index)
                .append(" = ").append(reflectiveArgument(descriptor, index)).append(";")
                .append(System.lineSeparator());
        }
    }

    private static String reflectiveArgument(final String descriptor, final int index) {
        if (descriptor.startsWith("L") || descriptor.startsWith("[")) {
            return "javan_reflection_object_argument(arguments, " + index + ", "
                + emitCStringLiteral(reflectionTypeName(descriptor)) + ")";
        }
        if ("J".equals(descriptor)) {
            return "javan_reflection_long_argument(arguments, " + index + ")";
        }
        if ("F".equals(descriptor)) {
            return "javan_reflection_float_argument(arguments, " + index + ")";
        }
        if ("D".equals(descriptor)) {
            return "javan_reflection_double_argument(arguments, " + index + ")";
        }
        return "javan_reflection_int_argument(arguments, " + index + ", '" + descriptor + "')";
    }

    private static String reflectiveBox(final String descriptor) {
        if ("Z".equals(descriptor)) return "javan_boolean_value_of";
        if ("B".equals(descriptor)) return "javan_byte_value_of";
        if ("S".equals(descriptor)) return "javan_short_value_of";
        if ("C".equals(descriptor)) return "javan_character_value_of";
        if ("I".equals(descriptor)) return "javan_integer_value_of";
        if ("J".equals(descriptor)) return "javan_long_value_of";
        if ("F".equals(descriptor)) return "javan_float_value_of";
        if ("D".equals(descriptor)) return "javan_double_value_of";
        throw new IllegalArgumentException("unsupported reflective return: " + descriptor);
    }

    private static void emitReflectiveFailure(
        final StringBuilder c,
        final String type,
        final String message,
        final String indent
    ) {
        c.append(indent).append("javan_pending_throw(")
            .append(emitCStringLiteral(type)).append(", javan_string_from(")
            .append(emitCStringLiteral(message))
            .append("), NULL, NULL, NULL, -1, -1, NULL);")
            .append(System.lineSeparator());
        c.append(indent).append("return;").append(System.lineSeparator());
    }

    private static boolean containsFunction(final IrProgram program, final String symbol) {
        for (final IrFunction function : program.functions()) {
            if (function.symbol().equals(symbol)) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsDispatch(final IrProgram program, final String symbol) {
        for (final IrDispatch dispatch : program.dispatches()) {
            if (dispatch.symbol().equals(symbol)) {
                return true;
            }
        }
        return false;
    }

    private static Map<IrMethodMetadata, Integer> methodMetadataSymbols(final IrProgram program) {
        final Map<IrMethodMetadata, Integer> result = new LinkedHashMap<>();
        for (final IrReflectedClass reflectedClass : program.reflectedClasses()) {
            for (final IrMethodMetadata method : reflectedClass.declaredMethods()) {
                result.putIfAbsent(method, result.size());
            }
            for (final IrMethodMetadata method : reflectedClass.publicMethods()) {
                result.putIfAbsent(method, result.size());
            }
            for (final IrMethodMetadata constructor : reflectedClass.declaredConstructors()) {
                result.putIfAbsent(constructor, result.size());
            }
        }
        return result;
    }

    private static String methodMetadataSymbol(final int index) {
        return "javan_method_metadata_" + index;
    }

    private static String methodParameterMetadataSymbol(final int index) {
        return "javan_method_parameter_types_" + index;
    }

    private static String methodOverrideCallerMetadataSymbol(final int index) {
        return "javan_method_override_callers_" + index;
    }

    private static String reflectionTypeName(final String descriptor) {
        switch (descriptor) {
            case "Z": return "boolean";
            case "B": return "byte";
            case "S": return "short";
            case "C": return "char";
            case "I": return "int";
            case "J": return "long";
            case "F": return "float";
            case "D": return "double";
            case "V": return "void";
            default:
        }
        if (descriptor.startsWith("L")) {
            return descriptor.substring(1, descriptor.length() - 1).replace('/', '.');
        }
        return descriptor.replace('/', '.');
    }

    private static void emitDispatch(
        final IrProgram program,
        final IrDispatch dispatch,
        final StringBuilder c
    ) {
        emitDispatch(program, dispatch, c, true);
    }

    private static void emitDispatch(
        final IrProgram program,
        final IrDispatch dispatch,
        final StringBuilder c,
        final boolean isStatic
    ) {
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        boolean unavailableCollectionEquals = false;
        if (COLLECTION_EQUALS_DISPATCH.equals(dispatch.symbol())) {
            for (final IrDispatchTarget target : dispatch.targets()) {
                unavailableCollectionEquals |= BytecodeToIR.UNAVAILABLE_COLLECTION_EQUALS.equals(target.functionSymbol());
            }
        }
        if (unavailableCollectionEquals) {
            c.append("static int ").append(BytecodeToIR.UNAVAILABLE_COLLECTION_EQUALS)
                .append("(void* self, void* other) {\n")
                .append("    (void) self; (void) other;\n")
                .append("    javan_pending_throw(\"java/lang/UnsupportedOperationException\", ")
                .append("javan_string_from(\"set element equality is outside the compiled set\"), NULL, NULL, NULL, -1, -1, NULL);\n")
                .append("    return 0;\n}\n\n");
        }
        final boolean customMapHash = BytecodeToIR.MAP_CUSTOM_HASH_DISPATCH.equals(dispatch.symbol());
        final boolean customMapEquals = BytecodeToIR.MAP_CUSTOM_EQUALS_DISPATCH.equals(dispatch.symbol());
        if (customMapHash || customMapEquals) {
            final String unavailable = customMapHash ? BytecodeToIR.UNAVAILABLE_MAP_HASH : BytecodeToIR.UNAVAILABLE_MAP_EQUALS;
            for (final IrDispatchTarget target : dispatch.targets()) {
                if (unavailable.equals(target.functionSymbol())) {
                    c.append("static int ").append(unavailable)
                        .append(customMapHash ? "(void* self) {\n" : "(void* self, void* other) {\n")
                        .append(customMapHash ? "    (void) self;\n" : "    (void) self; (void) other;\n")
                        .append("    javan_pending_throw(\"java/lang/UnsupportedOperationException\", ")
                        .append("javan_string_from(\"map key method is outside the compiled set\"), NULL, NULL, NULL, -1, -1, NULL);\n")
                        .append("    return 0;\n}\n\n");
                    break;
                }
            }
        }
        emitDispatchSignature(dispatch, c, isStatic);
        c.append(" {").append(System.lineSeparator());
        if (BytecodeToIR.DEFAULT_OBJECT_HASH_DISPATCH.equals(dispatch.symbol())) {
            c.append("    switch (javan_object_registered_type_id(self)) {\n");
            for (final IrDispatchTarget target : dispatch.targets()) {
                c.append("        case ").append(typeIds.get(target.owner()).intValue())
                    .append(": return ").append(target.functionSymbol()).append("(self);\n");
            }
            c.append("        default: return javan_record_reference_identity_hash_code(self);\n    }\n}\n\n");
            return;
        }
        if (BytecodeToIR.OBJECT_STRING_DISPATCH.equals(dispatch.symbol())) {
            c.append("    switch (javan_object_registered_type_id(self)) {\n");
            for (final IrDispatchTarget target : dispatch.targets()) {
                c.append("        case ").append(typeIds.get(target.owner()).intValue()).append(": ");
                if (BytecodeToIR.DEFAULT_OBJECT_STRING.equals(target.functionSymbol())) {
                    c.append("{ int hash = ").append(BytecodeToIR.DEFAULT_OBJECT_HASH_DISPATCH).append("(self); ")
                        .append("if (javan_pending_has()) return; javan_runtime_lock_enter(); ")
                        .append("*result = javan_default_object_string(self, hash); javan_runtime_lock_leave(); return; }\n");
                } else {
                    c.append(target.functionSymbol()).append("(").append(dispatchResultArguments(dispatch)).append("); return;\n");
                }
            }
            c.append("        default: break;\n    }\n")
                .append("    javan_runtime_lock_enter();\n")
                .append("    *result = javan_printable_object_string(self);\n")
                .append("    javan_runtime_lock_leave();\n    return;\n}\n\n");
            return;
        }
        c.append("    if (self == 0) {").append(System.lineSeparator());
        c.append("        javan_panic(\"null dispatch\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        if (BytecodeToIR.MAP_RECORD_EQUALS_DISPATCH.equals(dispatch.symbol())
            || BytecodeToIR.MAP_RECORD_HASH_DISPATCH.equals(dispatch.symbol())
            || BytecodeToIR.MAP_CUSTOM_EQUALS_DISPATCH.equals(dispatch.symbol())
            || BytecodeToIR.MAP_CUSTOM_HASH_DISPATCH.equals(dispatch.symbol())) {
            final boolean custom = BytecodeToIR.MAP_CUSTOM_EQUALS_DISPATCH.equals(dispatch.symbol())
                || BytecodeToIR.MAP_CUSTOM_HASH_DISPATCH.equals(dispatch.symbol());
            final boolean hash = BytecodeToIR.MAP_RECORD_HASH_DISPATCH.equals(dispatch.symbol())
                || BytecodeToIR.MAP_CUSTOM_HASH_DISPATCH.equals(dispatch.symbol());
            c.append("    switch (javan_object_registered_type_id(self)) {\n");
            for (final IrDispatchTarget target : dispatch.targets()) {
                c.append("        case ").append(typeIds.get(target.owner()).intValue())
                    .append(": return ").append(target.functionSymbol())
                    .append("(").append(dispatchArguments(dispatch)).append(");\n");
            }
            c.append("        default: return 0;\n    }\n}\n\n");
            c.append("static int (*javan_select_map_")
                .append(custom ? "custom_" : "record_")
                .append(hash ? "hash(void* self))(void*) {\n" : "equals(void* self))(void*, void*) {\n")
                .append("    switch (javan_object_registered_type_id(self)) {\n");
            for (final IrDispatchTarget target : dispatch.targets()) {
                c.append("        case ").append(typeIds.get(target.owner()).intValue())
                    .append(": return ").append(target.functionSymbol()).append(";\n");
            }
            c.append("        default: return 0;\n    }\n}\n\n");
            return;
        }
        if (COLLECTION_EQUALS_DISPATCH.equals(dispatch.symbol())) {
            c.append("    switch (javan_object_registered_type_id(self)) {").append(System.lineSeparator());
            for (final IrDispatchTarget target : dispatch.targets()) {
                c.append("        case ").append(typeIds.get(target.owner()).intValue())
                    .append(": return ").append(target.functionSymbol())
                    .append("(").append(dispatchArguments(dispatch)).append(");").append(System.lineSeparator());
            }
            c.append("        default: return -1;").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
            c.append("static int (*javan_select_collection_equals(void* self))(void*, void*) {")
                .append(System.lineSeparator());
            c.append("    switch (javan_object_registered_type_id(self)) {").append(System.lineSeparator());
            for (final IrDispatchTarget target : dispatch.targets()) {
                c.append("        case ").append(typeIds.get(target.owner()).intValue())
                    .append(": return ").append(target.functionSymbol()).append(";").append(System.lineSeparator());
            }
            c.append("        default: return 0;").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
            return;
        }
        if (OBJECT_EQUALS_DISPATCH.equals(dispatch.symbol())) {
            final List<IrClass> unresolved = new ArrayList<>();
            for (final IrClass classInfo : program.classes()) {
                boolean dispatched = false;
                for (final IrDispatchTarget target : dispatch.targets()) {
                    if (classInfo.jvmName().equals(target.owner())) {
                        dispatched = true;
                        break;
                    }
                }
                if (!dispatched && hasUnresolvedPlatformSuperclass(classInfo, program.classes())) {
                    unresolved.add(classInfo);
                }
            }
            if (!dispatch.targets().isEmpty() || !unresolved.isEmpty()) {
                c.append("    switch (javan_object_registered_type_id(self)) {").append(System.lineSeparator());
                for (final IrDispatchTarget target : dispatch.targets()) {
                    c.append("        case ").append(typeIds.get(target.owner()).intValue())
                        .append(": return ").append(target.functionSymbol())
                        .append("(").append(dispatchArguments(dispatch)).append(");").append(System.lineSeparator());
                }
                for (final IrClass classInfo : unresolved) {
                    c.append("        case ").append(typeIds.get(classInfo.jvmName()).intValue())
                        .append(": javan_panic(\"unsupported Object.equals inherited runtime receiver\"); return 0;")
                        .append(System.lineSeparator());
                }
                c.append("        default: break;").append(System.lineSeparator());
                c.append("    }").append(System.lineSeparator());
            }
            c.append("    return javan_object_virtual_equals(self, arg0);").append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
            return;
        }
        if (!RECORD_REFERENCE_EQUALS_DISPATCH.equals(dispatch.symbol())
            && !RECORD_REFERENCE_HASH_CODE_DISPATCH.equals(dispatch.symbol())) {
            for (final IrDispatchTarget target : dispatch.targets()) {
                final String constant = program.enumDispatchConstants().get(target.owner());
                if (constant == null) {
                    continue;
                }
                c.append("    if (javan_string_equals((const char*) javan_printable_object_string(self), ")
                    .append(emitCStringLiteral(constant))
                    .append(") != 0) {").append(System.lineSeparator());
                if (dispatch.returnType() == javan.ir.IrType.VOID) {
                    c.append("        ").append(target.functionSymbol()).append("(").append(dispatchArguments(dispatch)).append("); return;");
                } else if (dispatch.returnType() == javan.ir.IrType.OBJECT) {
                    c.append("        ").append(target.functionSymbol()).append("(").append(dispatchResultArguments(dispatch)).append("); return;");
                } else {
                    c.append("        return ").append(target.functionSymbol()).append("(").append(dispatchArguments(dispatch)).append(");");
                }
                c.append(System.lineSeparator()).append("    }").append(System.lineSeparator());
            }
        }
        c.append("    switch (((struct javan_object_header*) self)->_javan_type_id) {").append(System.lineSeparator());
        for (final IrDispatchTarget target : dispatch.targets()) {
            c.append("        case ")
                .append(typeIds.get(target.owner()).intValue())
                .append(": ");
            if (dispatch.returnType() == javan.ir.IrType.VOID) {
                c.append(target.functionSymbol()).append("(").append(dispatchArguments(dispatch)).append("); return;");
            } else if (dispatch.returnType() == javan.ir.IrType.OBJECT) {
                c.append(target.functionSymbol()).append("(").append(dispatchResultArguments(dispatch)).append("); return;");
            } else {
                c.append("return ").append(target.functionSymbol()).append("(").append(dispatchArguments(dispatch)).append(");");
            }
            c.append(System.lineSeparator());
        }
        if (RECORD_REFERENCE_EQUALS_DISPATCH.equals(dispatch.symbol())) {
            c.append("        default: return javan_record_reference_identity_equals(self, arg0);")
                .append(System.lineSeparator());
        } else if (RECORD_REFERENCE_HASH_CODE_DISPATCH.equals(dispatch.symbol())) {
            c.append("        default: return javan_record_reference_identity_hash_code(self);")
                .append(System.lineSeparator());
        } else {
            c.append("        default: javan_panic(\"unsupported dispatch target\");").append(System.lineSeparator());
        }
        c.append("    }").append(System.lineSeparator());
        emitDefaultReturn(dispatch.returnType(), c);
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static boolean hasUnresolvedPlatformSuperclass(final IrClass type, final List<IrClass> classes) {
        String parent = type.superName();
        final Set<String> visited = new LinkedHashSet<>();
        while (parent != null && !parent.isEmpty() && !"java/lang/Object".equals(parent)) {
            if (!visited.add(parent)) {
                return true;
            }
            IrClass found = null;
            for (final IrClass candidate : classes) {
                if (candidate.jvmName().equals(parent)) {
                    found = candidate;
                    break;
                }
            }
            if (found == null) {
                return true;
            }
            parent = found.superName();
        }
        return false;
    }

    private static void emitThreadHelpers(final IrProgram program, final StringBuilder c) {
        c.append("void javan_thread_run_target(void* target) {").append(System.lineSeparator());
        c.append("    if (target == 0) {").append(System.lineSeparator());
        c.append("        javan_panic(\"Thread.start target is null\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        if (hasDispatch(program, RUNNABLE_RUN_DISPATCH_SYMBOL)) {
            c.append("    ").append(RUNNABLE_RUN_DISPATCH_SYMBOL).append("(target);").append(System.lineSeparator());
        } else {
            c.append("    javan_panic(\"Thread.start with Runnable target has no closed-world Runnable.run implementation\");").append(System.lineSeparator());
        }
        c.append("    if (javan_pending_has() != 0) {").append(System.lineSeparator());
        c.append("        javan_pending_panic();").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitHttpServerHelpers(final IrProgram program, final StringBuilder c) {
        c.append("void javan_http_server_handle(void* handler, void* exchange) {").append(System.lineSeparator());
        c.append("    if (handler == 0 || exchange == 0) {").append(System.lineSeparator());
        c.append("        javan_panic(\"HttpServer handler or exchange is null\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        if (hasDispatch(program, HTTP_HANDLER_HANDLE_DISPATCH_SYMBOL)) {
            c.append("    ").append(HTTP_HANDLER_HANDLE_DISPATCH_SYMBOL).append("(handler, exchange);").append(System.lineSeparator());
        } else {
            c.append("    javan_panic(\"HttpServer.start has no closed-world HttpHandler.handle implementation\");").append(System.lineSeparator());
        }
        c.append("    if (javan_pending_has() != 0) {").append(System.lineSeparator());
        c.append("        javan_pending_panic();").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitMaterializedLambdaHelpers(
        final IrProgram program,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        if (program.materializedLambdaTargets().isEmpty()) {
            return;
        }
        c.append("JAVAN_PROGRAM_LINKAGE void ").append(MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, void* arg) {")
            .append(System.lineSeparator());
        c.append("    switch (javan_materialized_lambda_target_id(self)) {").append(System.lineSeparator());
        for (final IrMaterializedLambdaTarget target : program.materializedLambdaTargets()) {
            if (target.booleanResult() || target.voidResult()) {
                continue;
            }
            if (!materializedLambdaSingleObjectArgument(target)) {
                continue;
            }
            c.append("        case ").append(target.targetId()).append(": ");
            emitMaterializedLambdaInvocation(c, target, "result", "self", List.of("arg"), nativeWrapperSymbols);
            c.append("; return;").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported materialized object lambda target\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void ").append(MATERIALIZED_LAMBDA_LONG_OBJECT_APPLY_SYMBOL).append("(void** result, void* self, int64_t arg) {")
            .append(System.lineSeparator());
        c.append("    switch (javan_materialized_lambda_target_id(self)) {").append(System.lineSeparator());
        for (final IrMaterializedLambdaTarget target : program.materializedLambdaTargets()) {
            if (target.booleanResult() || target.voidResult() || !materializedLambdaSingleLongArgument(target)) {
                continue;
            }
            c.append("        case ").append(target.targetId()).append(": ");
            emitMaterializedLambdaInvocation(c, target, "result", "self", List.of("arg"), nativeWrapperSymbols);
            c.append("; return;").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported materialized long object lambda target\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void ").append(MATERIALIZED_LAMBDA_SUPPLIER_APPLY_SYMBOL).append("(void** result, void* self) {")
            .append(System.lineSeparator());
        c.append("    switch (javan_materialized_lambda_target_id(self)) {").append(System.lineSeparator());
        for (final IrMaterializedLambdaTarget target : program.materializedLambdaTargets()) {
            if (target.booleanResult()
                || target.voidResult()
                || materializedLambdaArity(target) != 0
                || !"java/util/function/Supplier".equals(target.interfaceOwner())
                || !"get".equals(target.interfaceMethodName())
                || !"()Ljava/lang/Object;".equals(target.interfaceMethodDescriptor())) {
                continue;
            }
            c.append("        case ").append(target.targetId()).append(": ");
            emitMaterializedLambdaInvocation(c, target, "result", "self", List.of(), nativeWrapperSymbols);
            c.append("; return;").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported materialized supplier lambda target\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void ").append(MATERIALIZED_LAMBDA_OBJECT2_APPLY_SYMBOL).append("(void** result, void* self, void* first_arg, void* second_arg) {")
            .append(System.lineSeparator());
        c.append("    switch (javan_materialized_lambda_target_id(self)) {").append(System.lineSeparator());
        for (final IrMaterializedLambdaTarget target : program.materializedLambdaTargets()) {
            if (target.booleanResult() || target.voidResult()) {
                continue;
            }
            if (materializedLambdaArity(target) != 2) {
                continue;
            }
            c.append("        case ").append(target.targetId()).append(": ");
            emitMaterializedLambdaInvocation(c, target, "result", "self", List.of("first_arg", "second_arg"), nativeWrapperSymbols);
            c.append("; return;").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported materialized two-argument object lambda target\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE int ").append(MATERIALIZED_LAMBDA_BOOLEAN_APPLY_SYMBOL).append("(void* self, void* arg) {")
            .append(System.lineSeparator());
        c.append("    switch (javan_materialized_lambda_target_id(self)) {").append(System.lineSeparator());
        for (final IrMaterializedLambdaTarget target : program.materializedLambdaTargets()) {
            if (!target.booleanResult() || target.voidResult()) {
                continue;
            }
            if (materializedLambdaArity(target) != 1) {
                continue;
            }
            c.append("        case ").append(target.targetId()).append(": return ");
            emitMaterializedLambdaInvocation(c, target, "", "self", List.of("arg"), nativeWrapperSymbols);
            c.append(";").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported materialized boolean lambda target\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    return 0;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void ").append(MATERIALIZED_LAMBDA_VOID_APPLY_SYMBOL).append("(void* self, void* arg) {")
            .append(System.lineSeparator());
        c.append("    switch (javan_materialized_lambda_target_id(self)) {").append(System.lineSeparator());
        for (final IrMaterializedLambdaTarget target : program.materializedLambdaTargets()) {
            if (!target.voidResult()) {
                continue;
            }
            if (materializedLambdaArity(target) != 1) {
                continue;
            }
            c.append("        case ").append(target.targetId()).append(": ");
            emitMaterializedLambdaInvocation(c, target, "", "self", List.of("arg"), nativeWrapperSymbols);
            c.append("; return;").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported materialized void lambda target\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());

        c.append("JAVAN_PROGRAM_LINKAGE void ").append(MATERIALIZED_LAMBDA_VOID2_APPLY_SYMBOL).append("(void* self, void* first_arg, void* second_arg) {")
            .append(System.lineSeparator());
        c.append("    switch (javan_materialized_lambda_target_id(self)) {").append(System.lineSeparator());
        for (final IrMaterializedLambdaTarget target : program.materializedLambdaTargets()) {
            if (!target.voidResult()) {
                continue;
            }
            if (materializedLambdaArity(target) != 2) {
                continue;
            }
            c.append("        case ").append(target.targetId()).append(": ");
            emitMaterializedLambdaInvocation(c, target, "", "self", List.of("first_arg", "second_arg"), nativeWrapperSymbols);
            c.append("; return;").append(System.lineSeparator());
        }
        c.append("        default: javan_panic(\"unsupported materialized two-argument void lambda target\");").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitMaterializedLambdaInvocation(
        final StringBuilder c,
        final IrMaterializedLambdaTarget target,
        final String resultExpression,
        final String selfExpression,
        final List<String> argumentExpressions,
        final NativeWrapperSymbols nativeWrapperSymbols
    ) {
        c.append(nativeWrapperSymbols.resolve(target.functionSymbol())).append("(");
        boolean first = resultExpression.length() == 0;
        if (!first) {
            c.append(resultExpression);
        }
        for (int index = 0; index < target.captureCount(); index++) {
            if (!first) {
                c.append(", ");
            }
            c.append("javan_materialized_lambda_capture(").append(selfExpression).append(", ").append(index).append(")");
            first = false;
        }
        if (!first && !argumentExpressions.isEmpty()) {
            c.append(", ");
        }
        for (int index = 0; index < argumentExpressions.size(); index++) {
            if (index > 0) {
                c.append(", ");
            }
            c.append(argumentExpressions.get(index));
        }
        c.append(")");
    }

    private static int materializedLambdaArity(final IrMaterializedLambdaTarget target) {
        return MethodDescriptor.parse(target.interfaceMethodDescriptor()).parameterTypes().size();
    }

    private static boolean materializedLambdaSingleObjectArgument(final IrMaterializedLambdaTarget target) {
        final List<IrType> parameterTypes = MethodDescriptor.parse(target.interfaceMethodDescriptor()).parameterTypes();
        return parameterTypes.size() == 1 && parameterTypes.getFirst() == IrType.OBJECT;
    }

    private static boolean materializedLambdaSingleLongArgument(final IrMaterializedLambdaTarget target) {
        final List<IrType> parameterTypes = MethodDescriptor.parse(target.interfaceMethodDescriptor()).parameterTypes();
        return parameterTypes.size() == 1 && parameterTypes.getFirst() == IrType.LONG;
    }

    private static void emitFunction(
        final IrProgram program,
        final IrFunction function,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final EscapeAnalyzer.StackAllocationPlan stackAllocations,
        final StringBuilder c,
        final boolean emitMain
    ) {
        emitFunction(program, function, objectResultSymbols, nativeWrapperSymbols, stackAllocations, c, emitMain, true);
    }

    private static void emitFunction(
        final IrProgram program,
        final IrFunction function,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final EscapeAnalyzer.StackAllocationPlan stackAllocations,
        final StringBuilder c,
        final boolean emitMain,
        final boolean functionStatic
    ) {
        final boolean entry = appEntry(emitMain, function, program);
        if (entry) {
            c.append("int JAVAN_PROGRAM_MAIN(int argc, char** argv) {").append(System.lineSeparator());
            c.append("    javan_runtime_prepare_command_line_args(&argc, &argv);").append(System.lineSeparator());
            c.append("    javan_runtime_set_executable_path(argc > 0 ? argv[0] : NULL);").append(System.lineSeparator());
            c.append("    javan_runtime_validate_floating_layout();").append(System.lineSeparator());
            c.append("    javan_runtime_profile_consume_args(&argc, &argv);").append(System.lineSeparator());
            c.append("    (void) argc;").append(System.lineSeparator());
            c.append("    (void) argv;").append(System.lineSeparator());
            emitEntryParameters(function, c);
        } else {
            emitSignature(function, c, functionStatic);
            c.append(" {").append(System.lineSeparator());
        }
        for (final javan.ir.IrLocal local : function.locals()) {
            c.append("    ").append(local.type().cName()).append(' ').append(local.name()).append(" = 0;").append(System.lineSeparator());
        }
        final List<EscapeAnalyzer.StackAllocationSite> functionStackAllocations = stackAllocationSitesFor(function, stackAllocations);
        final EscapeAnalyzer.StackAllocationSite[] stackAllocationsByInstruction = stackAllocationIndex(
            function.instructions().size(), functionStackAllocations
        );
        emitStackStorage(program, function, functionStackAllocations, c);
        final List<String> rootNames = objectRootNames(program, function, functionStackAllocations);
        final String rootFrameSymbol = rootFrameSymbol(function);
        final RootLivenessPlan rootLiveness = RootLivenessPlan.forFunction(function);
        emitRootFramePush(rootFrameSymbol, rootNames, c);
        if (entry) {
            c.append("    javan_register_generated_type_descriptors();").append(System.lineSeparator());
            c.append("    javan_register_generated_roots();").append(System.lineSeparator());
            c.append("    javan_register_enum_ordinal_resolver(")
                .append(hasEnumConstants(program) ? "javan_generated_enum_ordinal" : "(int (*)(int, void*)) 0")
                .append(");").append(System.lineSeparator());
            emitObjectMethodResolverRegistration(program, c);
            if (program.classInitializationDependencies().containsKey(function.owner())) {
                c.append("    ").append(classInitializationSymbol(function.owner())).append("();")
                    .append(System.lineSeparator());
                c.append("    if (javan_pending_has()) javan_pending_panic();").append(System.lineSeparator());
            }
            c.append("    javan_gc_safe_point();").append(System.lineSeparator());
        } else {
            c.append("    javan_gc_safe_point();").append(System.lineSeparator());
        }
        for (int index = 0; index < function.instructions().size(); index++) {
            final IrInstruction instruction = function.instructions().get(index);
            emitInstruction(
                index,
                instruction,
                entry,
                function.returnType(),
                rootFrameSymbol,
                !rootNames.isEmpty(),
                objectResultSymbols,
                nativeWrapperSymbols,
                stackAllocationsByInstruction,
                c
            );
            if (hasStatementSafePoint(instruction)) {
                rootLiveness.emitClearsAfter(index, c);
            }
            emitStatementSafePoint(instruction, c);
        }
        if (entry) {
            c.append("javan_entry_epilogue:").append(System.lineSeparator());
            c.append("    javan_wait_for_non_current_threads();").append(System.lineSeparator());
            emitRootFramePop(rootFrameSymbol, !rootNames.isEmpty(), c);
            c.append("    return 0;").append(System.lineSeparator());
        }
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static boolean hasDispatch(final IrProgram program, final String symbol) {
        for (final IrDispatch dispatch : program.dispatches()) {
            if (dispatch.symbol().equals(symbol)) {
                return true;
            }
        }
        return false;
    }

    private static void emitStackStorage(
        final IrProgram program,
        final IrFunction function,
        final List<EscapeAnalyzer.StackAllocationSite> stackAllocations,
        final StringBuilder c
    ) {
        for (final EscapeAnalyzer.StackAllocationSite site : stackAllocations) {
            if (site.kind() == IrExpression.Kind.OBJECT_ALLOCATION) {
                emitStackObjectStorage(program, function, site, c);
                continue;
            }
            final StackArrayLayout layout = stackArrayLayout(site.kind());
            c.append("    struct { JavanArrayHeader header; ")
                .append(layout.elementType())
                .append(" values[")
                .append(Math.max(1, site.length()))
                .append("]; } ")
                .append(stackArraySymbol(site.instructionIndex()))
                .append(" = {{")
                .append(site.length())
                .append(", sizeof(")
                .append(layout.elementType())
                .append("), ")
                .append(layout.runtimeKind())
                .append(", 0, \"")
                .append(layout.descriptor())
                .append("\"}, {0}};")
                .append(System.lineSeparator());
        }
    }

    private static void emitStackObjectStorage(
        final IrProgram program,
        final IrFunction function,
        final EscapeAnalyzer.StackAllocationSite site,
        final StringBuilder c
    ) {
        final IrExpression allocation = function.instructions().get(site.instructionIndex())
            .expression().orElseThrow();
        for (final IrClass classInfo : program.classes()) {
            if (classInfo.jvmName().equals(allocation.value())) {
                c.append("    struct ")
                    .append(classInfo.symbol())
                    .append(' ')
                    .append(stackObjectSymbol(site.instructionIndex()))
                    .append(" = {")
                    .append(program.classTypeIds().get(classInfo.jvmName()).intValue())
                    .append("};")
                    .append(System.lineSeparator());
                return;
            }
        }
        throw new IllegalArgumentException("stack object class is not lowered");
    }

    private static boolean sameFunction(
        final IrFunction function,
        final EscapeAnalyzer.StackAllocationSite site
    ) {
        return site.owner().equals(function.owner())
            && site.method().equals(function.name())
            && site.descriptor().equals(function.descriptor());
    }

    private static List<EscapeAnalyzer.StackAllocationSite> stackAllocationSitesFor(
        final IrFunction function,
        final EscapeAnalyzer.StackAllocationPlan plan
    ) {
        List<EscapeAnalyzer.StackAllocationSite> result = null;
        for (final EscapeAnalyzer.StackAllocationSite site : plan.sites()) {
            if (sameFunction(function, site)) {
                if (result == null) {
                    result = new ArrayList<>();
                }
                result.add(site);
            }
        }
        return result == null ? List.of() : List.copyOf(result);
    }

    private static EscapeAnalyzer.StackAllocationSite[] stackAllocationIndex(
        final int instructionCount,
        final List<EscapeAnalyzer.StackAllocationSite> stackAllocations
    ) {
        if (stackAllocations.isEmpty()) {
            return NO_STACK_ALLOCATIONS;
        }
        final EscapeAnalyzer.StackAllocationSite[] result = new EscapeAnalyzer.StackAllocationSite[instructionCount];
        for (final EscapeAnalyzer.StackAllocationSite site : stackAllocations) {
            final int instructionIndex = site.instructionIndex();
            if (instructionIndex < 0 || instructionIndex >= instructionCount || result[instructionIndex] != null) {
                throw new IllegalArgumentException("invalid stack allocation site");
            }
            result[instructionIndex] = site;
        }
        return result;
    }

    private static StackArrayLayout stackArrayLayout(final IrExpression.Kind kind) {
        if (kind == IrExpression.Kind.INT_ARRAY_ALLOCATION) {
            return new StackArrayLayout("int", "JAVAN_ARRAY_KIND_INT", "[I");
        }
        if (kind == IrExpression.Kind.LONG_ARRAY_ALLOCATION) {
            return new StackArrayLayout("long long", "JAVAN_ARRAY_KIND_LONG", "[J");
        }
        if (kind == IrExpression.Kind.FLOAT_ARRAY_ALLOCATION) {
            return new StackArrayLayout("float", "JAVAN_ARRAY_KIND_FLOAT", "[F");
        }
        if (kind == IrExpression.Kind.DOUBLE_ARRAY_ALLOCATION) {
            return new StackArrayLayout("double", "JAVAN_ARRAY_KIND_DOUBLE", "[D");
        }
        if (kind == IrExpression.Kind.BYTE_ARRAY_ALLOCATION) {
            return new StackArrayLayout("signed char", "JAVAN_ARRAY_KIND_BYTE", "[B");
        }
        if (kind == IrExpression.Kind.BOOLEAN_ARRAY_ALLOCATION) {
            return new StackArrayLayout("signed char", "JAVAN_ARRAY_KIND_BOOLEAN", "[Z");
        }
        if (kind == IrExpression.Kind.SHORT_ARRAY_ALLOCATION) {
            return new StackArrayLayout("short", "JAVAN_ARRAY_KIND_SHORT", "[S");
        }
        if (kind == IrExpression.Kind.CHAR_ARRAY_ALLOCATION) {
            return new StackArrayLayout("unsigned short", "JAVAN_ARRAY_KIND_CHAR", "[C");
        }
        throw new IllegalArgumentException("not a primitive array allocation");
    }

    private record StackArrayLayout(String elementType, String runtimeKind, String descriptor) {
    }

    private static String stackArraySymbol(final int instructionIndex) {
        return "javan_stack_array_" + instructionIndex;
    }

    private static String stackObjectSymbol(final int instructionIndex) {
        return "javan_stack_object_" + instructionIndex;
    }

    private static void emitStackAssignment(
        final StringBuilder c,
        final String target,
        final EscapeAnalyzer.StackAllocationSite site
    ) {
        c.append("    ")
            .append(target)
            .append(" = (void*) &")
            .append(site.kind() == IrExpression.Kind.OBJECT_ALLOCATION
                ? stackObjectSymbol(site.instructionIndex()) : stackArraySymbol(site.instructionIndex()))
            .append(";")
            .append(System.lineSeparator());
    }

    private static void emitObjectMethodResolverRegistration(
        final IrProgram program,
        final StringBuilder c
    ) {
        if (hasDispatch(program, COLLECTION_EQUALS_DISPATCH)) {
            c.append("    javan_register_collection_equals_resolver(")
                .append("javan_select_collection_equals").append(");").append(System.lineSeparator());
        }
        if (hasDispatch(program, BytecodeToIR.MAP_CUSTOM_EQUALS_DISPATCH)
            || hasDispatch(program, BytecodeToIR.MAP_CUSTOM_HASH_DISPATCH)) {
            c.append("    javan_register_map_custom_resolvers(")
                .append(hasDispatch(program, BytecodeToIR.MAP_CUSTOM_EQUALS_DISPATCH) ? "javan_select_map_custom_equals" : "0")
                .append(", ")
                .append(hasDispatch(program, BytecodeToIR.MAP_CUSTOM_HASH_DISPATCH) ? "javan_select_map_custom_hash" : "0")
                .append(");\n");
        }
        if (hasDispatch(program, BytecodeToIR.MAP_RECORD_EQUALS_DISPATCH)
            && hasDispatch(program, BytecodeToIR.MAP_RECORD_HASH_DISPATCH)) {
            c.append("    javan_register_map_record_resolvers(javan_select_map_record_equals, javan_select_map_record_hash);\n");
        }
        if (!hasDispatch(program, RECORD_REFERENCE_EQUALS_DISPATCH)
            && !hasDispatch(program, RECORD_REFERENCE_HASH_CODE_DISPATCH)) {
            return;
        }
        c.append("    javan_register_record_object_method_resolvers(")
            .append(hasDispatch(program, RECORD_REFERENCE_EQUALS_DISPATCH)
                ? RECORD_REFERENCE_EQUALS_DISPATCH
                : "(int (*)(void*, void*)) 0")
            .append(", ")
            .append(hasDispatch(program, RECORD_REFERENCE_HASH_CODE_DISPATCH)
                ? RECORD_REFERENCE_HASH_CODE_DISPATCH
                : "(int (*)(void*)) 0")
            .append(", ")
            .append(hasRecordShapeEnumResolver(program)
                ? "javan_generated_record_shape_exact_type"
                : "(int (*)(void*, int)) 0")
            .append(");")
            .append(System.lineSeparator());
    }

    private static boolean appEntry(final boolean emitMain, final IrFunction function, final IrProgram program) {
        if (!emitMain) {
            return false;
        }
        if (!function.symbol().equals(program.entryFunction())) {
            return false;
        }
        return true;
    }

    private static void emitLibraryInitializer(
        final IrProgram program,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        c.append("static int javan_library_initialized = 0;").append(System.lineSeparator());
        c.append("static void javan_library_init(void) {").append(System.lineSeparator());
        c.append("    if (javan_library_initialized != 0) {").append(System.lineSeparator());
        c.append("        return;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        c.append("    javan_runtime_validate_floating_layout();").append(System.lineSeparator());
        c.append("    javan_register_generated_type_descriptors();").append(System.lineSeparator());
        c.append("    javan_register_generated_roots();").append(System.lineSeparator());
        c.append("    javan_register_enum_ordinal_resolver(")
            .append(hasEnumConstants(program) ? "javan_generated_enum_ordinal" : "(int (*)(int, void*)) 0")
            .append(");").append(System.lineSeparator());
        emitObjectMethodResolverRegistration(program, c);
        c.append("    javan_gc_safe_point();").append(System.lineSeparator());
        c.append("    javan_library_initialized = 1;").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitExportWrapper(
        final IrProgram program,
        final ExportedMethod export,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final boolean utf16,
        final StringBuilder c
    ) {
        emitExportSignature(export, utf16, c);
        c.append(" {").append(System.lineSeparator());
        c.append("    jmp_buf javan_export_panic_target;").append(System.lineSeparator());
        c.append("    javan_panic_set_target(&javan_export_panic_target);").append(System.lineSeparator());
        c.append("    if (setjmp(javan_export_panic_target) != 0) {").append(System.lineSeparator());
        c.append("        javan_panic_clear_target(&javan_export_panic_target);").append(System.lineSeparator());
        emitExportWrapperDefaultReturn(export.returnType(), utf16, c);
        c.append("    }").append(System.lineSeparator());
        c.append("    javan_library_init();").append(System.lineSeparator());
        if (program.classInitializationDependencies().containsKey(export.entryPoint().className())) {
            c.append("    ").append(classInitializationSymbol(export.entryPoint().className())).append("();")
                .append(System.lineSeparator());
            emitExportPendingPanic(List.of(), false, c);
        }
        final List<Integer> objectArguments = objectExportArgumentIndexes(export);
        final AbiType returnType = export.returnType();
        final boolean objectReturn = returnType == AbiType.STRING
            || returnType == AbiType.BYTE_ARRAY
            || returnType == AbiType.OBJECT;
        for (final int index : objectArguments) {
            c.append("    void* ")
                .append(convertedExportArgumentName(export.parameterTypes().get(index), index))
                .append(" = 0;")
                .append(System.lineSeparator());
        }
        if (objectReturn) {
            c.append("    void* javan_export_object_result = 0;").append(System.lineSeparator());
        }
        emitExportWrapperRootFramePush(export, objectArguments, objectReturn, c);
        for (final int index : objectArguments) {
            final AbiType type = export.parameterTypes().get(index);
            c.append("    javan_runtime_lock_enter();").append(System.lineSeparator());
            if (type == AbiType.STRING) {
                c.append("    arg").append(index);
                if (utf16) {
                    c.append("_string = javan_string_from_utf16(arg");
                } else {
                    c.append("_string = javan_string_from(arg");
                }
                c.append(index)
                    .append(");")
                    .append(System.lineSeparator());
            } else if (type == AbiType.BYTE_ARRAY) {
                c.append("    arg").append(index).append("_array = javan_byte_array_from(arg")
                    .append(index)
                    .append(".data, arg")
                    .append(index)
                    .append(".length);")
                    .append(System.lineSeparator());
            }
            c.append("    javan_runtime_lock_leave();").append(System.lineSeparator());
        }
        final String internalSymbol = nativeWrapperSymbols.resolve(export.internalSymbol());
        final String call = internalSymbol + "(" + exportArguments(export) + ")";
        final String objectCall = internalSymbol
            + "((void**) &javan_export_object_result"
            + (export.parameterTypes().isEmpty() ? "" : ", " + exportArguments(export))
            + ")";
        if (returnType == AbiType.VOID) {
            c.append("    ").append(call).append(";").append(System.lineSeparator());
        } else if (objectReturn) {
            c.append("    ").append(objectCall).append(";").append(System.lineSeparator());
        } else {
            c.append("    ").append(returnType.cReturnName()).append(" javan_export_primitive_result = ")
                .append(call).append(";").append(System.lineSeparator());
        }
        emitExportPendingPanic(objectArguments, objectReturn, c);
        if (returnType == AbiType.STRING) {
            if (utf16) {
                c.append("    JavanUtf16String javan_export_result = javan_string_export_utf16((const char*) javan_export_object_result);");
            } else {
                c.append("    char* javan_export_result = javan_string_export((const char*) javan_export_object_result);");
            }
            c.append(System.lineSeparator());
        } else if (returnType == AbiType.BYTE_ARRAY) {
            c.append("    JavanByteArray javan_export_result = javan_byte_array_export(javan_export_object_result);")
                .append(System.lineSeparator());
        } else if (returnType == AbiType.OBJECT) {
            c.append("    JavanObjectHandle* javan_export_result = javan_object_handle_new(javan_export_object_result);")
                .append(System.lineSeparator());
        }
        emitExportWrapperCleanup(objectArguments, objectReturn, "    ", c);
        c.append("    javan_panic_clear_target(&javan_export_panic_target);").append(System.lineSeparator());
        if (objectReturn) {
            c.append("    return javan_export_result;").append(System.lineSeparator());
        } else if (returnType != AbiType.VOID) {
            c.append("    return javan_export_primitive_result;").append(System.lineSeparator());
        }
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitExportPendingPanic(
        final List<Integer> objectArguments,
        final boolean objectReturn,
        final StringBuilder c
    ) {
        c.append("    if (javan_pending_has() != 0) {").append(System.lineSeparator());
        emitExportWrapperCleanup(objectArguments, objectReturn, "        ", c);
        c.append("        javan_pending_panic();").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
    }

    private static void emitExportWrapperDefaultReturn(final AbiType type, final boolean utf16, final StringBuilder c) {
        if (type == AbiType.VOID) {
            c.append("        return;").append(System.lineSeparator());
        } else if (type == AbiType.STRING && utf16) {
            c.append("        JavanUtf16String result = { NULL, 0 };").append(System.lineSeparator());
            c.append("        return result;").append(System.lineSeparator());
        } else if (type == AbiType.STRING) {
            c.append("        return NULL;").append(System.lineSeparator());
        } else if (type == AbiType.BYTE_ARRAY) {
            c.append("        JavanByteArray javan_export_error_result;").append(System.lineSeparator());
            c.append("        javan_export_error_result.data = NULL;").append(System.lineSeparator());
            c.append("        javan_export_error_result.length = 0;").append(System.lineSeparator());
            c.append("        return javan_export_error_result;").append(System.lineSeparator());
        } else if (type == AbiType.OBJECT) {
            c.append("        return NULL;").append(System.lineSeparator());
        } else if (type == AbiType.LONG) {
            c.append("        return 0LL;").append(System.lineSeparator());
        } else if (type == AbiType.FLOAT) {
            c.append("        return 0.0f;").append(System.lineSeparator());
        } else if (type == AbiType.DOUBLE) {
            c.append("        return 0.0;").append(System.lineSeparator());
        } else {
            c.append("        return 0;").append(System.lineSeparator());
        }
    }

    private static void emitResultWrapper(final ExportedMethod export, final boolean utf16, final StringBuilder c) {
        emitResultWrapperSignature(export, utf16, c);
        c.append(" {").append(System.lineSeparator());
        if (export.returnType() != AbiType.VOID) {
            c.append("    if (out == NULL) {").append(System.lineSeparator());
            c.append("        return javan_result_error_message(\"JAVAN-ABI-NULL-OUT\", \"invalid native ABI call\", \"result output pointer is null\");").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            emitResultWrapperDefaultOut(export.returnType(), utf16, c);
        }
        if (utf16) {
            for (int index = 0; index < export.parameterTypes().size(); index++) {
                if (export.parameterTypes().get(index) == AbiType.STRING) {
                    c.append("    if (arg").append(index).append(".length < 0 || (arg").append(index)
                        .append(".data == NULL && arg").append(index).append(".length != 0)) {\n")
                        .append("        return javan_result_error_message(\"JAVAN-ABI-INVALID-UTF16\", \"invalid native ABI call\", \"invalid UTF-16 input\");\n")
                        .append("    }\n");
                }
            }
        }
        String callSymbol = export.symbol();
        if (utf16) {
            callSymbol = "javan_utf16_internal_" + export.symbol();
        }
        final String call = callSymbol + "(" + rawExportArguments(export) + ")";
        if (export.returnType() == AbiType.VOID) {
            c.append("    ").append(call).append(";").append(System.lineSeparator());
        } else {
            c.append("    ");
            if (utf16 && export.returnType() == AbiType.STRING) {
                c.append("JavanUtf16String");
            } else {
                c.append(export.returnType().cReturnName());
            }
            c.append(" javan_try_value = ").append(call).append(";").append(System.lineSeparator());
        }
        c.append("    if (javan_last_error() != NULL) {").append(System.lineSeparator());
        c.append("        return javan_result_error_from_last_error();").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
        if (export.returnType() != AbiType.VOID) {
            c.append("    *out = javan_try_value;").append(System.lineSeparator());
        }
        c.append("    return javan_result_ok();").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitResultWrapperSignature(final ExportedMethod export, final boolean utf16, final StringBuilder c) {
        c.append("JavanResult ");
        if (utf16) {
            c.append(export.utf16TrySymbol());
        } else {
            c.append(export.trySymbol());
        }
        c.append('(');
        boolean emitted = false;
        for (int index = 0; index < export.parameterTypes().size(); index++) {
            if (emitted) {
                c.append(", ");
            }
            final AbiType type = export.parameterTypes().get(index);
            if (utf16 && type == AbiType.STRING) {
                c.append("JavanUtf16View");
            } else {
                c.append(type.cName());
            }
            c.append(" arg").append(index);
            emitted = true;
        }
        if (export.returnType() != AbiType.VOID) {
            if (emitted) {
                c.append(", ");
            }
            if (utf16 && export.returnType() == AbiType.STRING) {
                c.append("JavanUtf16String");
            } else {
                c.append(export.returnType().cReturnName());
            }
            c.append("* out");
            emitted = true;
        }
        if (!emitted) {
            c.append("void");
        }
        c.append(')');
    }

    private static void emitResultWrapperDefaultOut(final AbiType type, final boolean utf16, final StringBuilder c) {
        if (type == AbiType.STRING && utf16) {
            c.append("    out->data = NULL;").append(System.lineSeparator());
            c.append("    out->length = 0;").append(System.lineSeparator());
        } else if (type == AbiType.STRING) {
            c.append("    *out = NULL;").append(System.lineSeparator());
        } else if (type == AbiType.BYTE_ARRAY) {
            c.append("    out->data = NULL;").append(System.lineSeparator());
            c.append("    out->length = 0;").append(System.lineSeparator());
        } else if (type == AbiType.OBJECT) {
            c.append("    *out = NULL;").append(System.lineSeparator());
        } else if (type == AbiType.LONG) {
            c.append("    *out = 0LL;").append(System.lineSeparator());
        } else if (type == AbiType.FLOAT) {
            c.append("    *out = 0.0f;").append(System.lineSeparator());
        } else if (type == AbiType.DOUBLE) {
            c.append("    *out = 0.0;").append(System.lineSeparator());
        } else {
            c.append("    *out = 0;").append(System.lineSeparator());
        }
    }

    private static List<Integer> objectExportArgumentIndexes(final ExportedMethod export) {
        final List<Integer> result = new java.util.ArrayList<>();
        for (int index = 0; index < export.parameterTypes().size(); index++) {
            final AbiType type = export.parameterTypes().get(index);
            if (type == AbiType.STRING || type == AbiType.BYTE_ARRAY) {
                result.add(index);
            }
        }
        return List.copyOf(result);
    }

    private static String rawExportArguments(final ExportedMethod export) {
        if (export.parameterTypes().isEmpty()) {
            return "";
        }
        final StringBuilder arguments = new StringBuilder();
        for (int index = 0; index < export.parameterTypes().size(); index++) {
            if (index > 0) {
                arguments.append(", ");
            }
            arguments.append("arg").append(index);
        }
        return arguments.toString();
    }

    private static String convertedExportArgumentName(final AbiType type, final int index) {
        if (type == AbiType.STRING) {
            return "arg" + index + "_string";
        }
        if (type == AbiType.BYTE_ARRAY) {
            return "arg" + index + "_array";
        }
        throw new IllegalArgumentException("ABI type is not converted through a Java object slot: " + type.name());
    }

    private static void emitExportWrapperRootFramePush(
        final ExportedMethod export,
        final List<Integer> objectArguments,
        final boolean objectReturn,
        final StringBuilder c
    ) {
        if (objectArguments.isEmpty() && !objectReturn) {
            return;
        }
        c.append("    void** javan_export_roots[] = {").append(System.lineSeparator());
        for (int position = 0; position < objectArguments.size(); position++) {
            final int argumentIndex = objectArguments.get(position);
            c.append("        (void**) &")
                .append(convertedExportArgumentName(export.parameterTypes().get(argumentIndex), argumentIndex));
            if (position < objectArguments.size() - 1 || objectReturn) {
                c.append(',');
            }
            c.append(System.lineSeparator());
        }
        if (objectReturn) {
            c.append("        (void**) &javan_export_object_result").append(System.lineSeparator());
        }
        c.append("    };").append(System.lineSeparator());
        c.append("    javan_root_frame_push(javan_export_roots, ")
            .append(objectArguments.size() + (objectReturn ? 1 : 0))
            .append(");")
            .append(System.lineSeparator());
    }

    private static void emitExportWrapperCleanup(
        final List<Integer> objectArguments,
        final boolean objectReturn,
        final String indent,
        final StringBuilder c
    ) {
        if (objectArguments.isEmpty() && !objectReturn) {
            return;
        }
        c.append(indent).append("javan_root_frame_pop(javan_export_roots);").append(System.lineSeparator());
    }

    private static void emitExportSignature(final ExportedMethod export, final boolean utf16, final StringBuilder c) {
        if (utf16) {
            c.append("static ");
        }
        if (utf16 && export.returnType() == AbiType.STRING) {
            c.append("JavanUtf16String");
        } else {
            c.append(export.returnType().cReturnName());
        }
        c.append(' ');
        if (utf16) {
            c.append("javan_utf16_internal_");
        }
        c.append(export.symbol()).append('(');
        if (export.parameterTypes().isEmpty()) {
            c.append("void");
        } else {
            for (int index = 0; index < export.parameterTypes().size(); index++) {
                if (index > 0) {
                    c.append(", ");
                }
                final AbiType type = export.parameterTypes().get(index);
                if (utf16 && type == AbiType.STRING) {
                    c.append("JavanUtf16View");
                } else {
                    c.append(type.cName());
                }
                c.append(" arg").append(index);
            }
        }
        c.append(')');
    }

    private static String exportArguments(final ExportedMethod export) {
        final StringBuilder arguments = new StringBuilder();
        for (int index = 0; index < export.parameterTypes().size(); index++) {
            if (index > 0) {
                arguments.append(", ");
            }
            final AbiType type = export.parameterTypes().get(index);
            if (type == AbiType.STRING) {
                arguments.append("arg").append(index).append("_string");
            } else if (type == AbiType.BYTE_ARRAY) {
                arguments.append("arg").append(index).append("_array");
            } else if (type == AbiType.OBJECT) {
                arguments.append("javan_object_handle_value(arg").append(index).append(")");
            } else {
                arguments.append("arg").append(index);
            }
        }
        return arguments.toString();
    }

    private static void emitEntryParameters(final IrFunction function, final StringBuilder c) {
        for (int index = 0; index < function.parameters().size(); index++) {
            final javan.ir.IrParameter parameter = function.parameters().get(index);
            if (index == 0 && parameter.type() == javan.ir.IrType.OBJECT) {
                c.append("    void* ")
                    .append(parameter.name())
                    .append(" = javan_string_array_from_args(argc, argv);")
                    .append(System.lineSeparator());
            }
        }
    }

    private static List<String> objectRootNames(final IrFunction function) {
        final List<String> result = new java.util.ArrayList<>();
        for (final javan.ir.IrParameter parameter : function.parameters()) {
            if (parameter.type() == javan.ir.IrType.OBJECT) {
                result.add(parameter.name());
            }
        }
        for (final javan.ir.IrLocal local : function.locals()) {
            if (local.type() == javan.ir.IrType.OBJECT) {
                result.add(local.name());
            }
        }
        return List.copyOf(result);
    }

    private static List<String> objectRootNames(
        final IrProgram program,
        final IrFunction function,
        final List<EscapeAnalyzer.StackAllocationSite> stackAllocations
    ) {
        final List<String> result = new java.util.ArrayList<>(objectRootNames(function));
        for (final EscapeAnalyzer.StackAllocationSite site : stackAllocations) {
            if (site.kind() != IrExpression.Kind.OBJECT_ALLOCATION) {
                continue;
            }
            final IrExpression allocation = function.instructions().get(site.instructionIndex())
                .expression().orElseThrow();
            for (final IrClass classInfo : program.classes()) {
                if (!classInfo.jvmName().equals(allocation.value())) {
                    continue;
                }
                final String object = stackObjectSymbol(site.instructionIndex());
                result.add(object + "._javan_runtime_state");
                for (final javan.ir.IrField field : classInfo.fields()) {
                    if (field.type() == IrType.OBJECT) {
                        result.add(object + "." + field.symbol());
                    }
                }
                break;
            }
        }
        return List.copyOf(result);
    }

    private static final class RootLivenessPlan {
        private static final int[] NO_SUCCESSORS = new int[0];

        private final java.util.Map<Integer, List<String>> clearsAfter;

        private RootLivenessPlan(final java.util.Map<Integer, List<String>> clearsAfter) {
            this.clearsAfter = clearsAfter;
        }

        static RootLivenessPlan forFunction(final IrFunction function) {
            final java.util.Map<Integer, List<String>> clears = new java.util.LinkedHashMap<>();
            final List<IrInstruction> instructions = function.instructions();
            final List<String> roots = objectRootNames(function);
            if (roots.isEmpty()) {
                return new RootLivenessPlan(clears);
            }
            final java.util.Optional<int[][]> controlFlow = successors(instructions);
            if (controlFlow.isEmpty()) {
                return new RootLivenessPlan(clears);
            }

            final java.util.Map<String, Integer> rootIndexes = rootIndexes(roots);
            final int rootWordCount = rootWordCount(roots.size());
            final long[][] uses = emptyRootSets(instructions.size(), rootWordCount);
            final long[][] defs = emptyRootSets(instructions.size(), rootWordCount);
            for (int index = 0; index < instructions.size(); index++) {
                final IrInstruction instruction = instructions.get(index);
                final java.util.Optional<javan.ir.IrExpression> expression = instruction.expression();
                if (expression.isPresent()) {
                    collectRootUses(expression.get(), rootIndexes, uses[index]);
                }
                final int assignedRoot = assignedObjectRoot(instruction, rootIndexes);
                if (assignedRoot >= 0) {
                    addRoot(defs[index], assignedRoot);
                }
            }

            final int[][] successors = controlFlow.orElseThrow();
            final Liveness liveness = liveness(instructions, uses, defs, successors);
            final long[][] clearSets = clearSets(
                function, instructions, rootIndexes, rootWordCount, defs, successors, liveness
            );
            for (int index = 0; index < clearSets.length; index++) {
                if (hasRoots(clearSets[index])) {
                    clears.put(Integer.valueOf(index), rootNames(clearSets[index], roots));
                }
            }
            return new RootLivenessPlan(clears);
        }

        void emitClearsAfter(final int instructionIndex, final StringBuilder c) {
            final List<String> roots = clearsAfter.get(instructionIndex);
            if (roots == null) {
                return;
            }
            c.append("    javan_runtime_lock_enter();").append(System.lineSeparator());
            for (final String root : roots) {
                c.append("    ").append(root).append(" = 0;").append(System.lineSeparator());
            }
            c.append("    javan_runtime_lock_leave();").append(System.lineSeparator());
        }

        private static void collectRootUses(
            final javan.ir.IrExpression expression,
            final java.util.Map<String, Integer> rootIndexes,
            final long[] result
        ) {
            if (expression.kind() == javan.ir.IrExpression.Kind.LOCAL && expression.type() == javan.ir.IrType.OBJECT) {
                final Integer rootIndex = rootIndexes.get(expression.value());
                if (rootIndex != null) {
                    addRoot(result, rootIndex.intValue());
                }
            }
            for (final javan.ir.IrExpression argument : expression.arguments()) {
                collectRootUses(argument, rootIndexes, result);
            }
        }

        private static int assignedObjectRoot(
            final IrInstruction instruction,
            final java.util.Map<String, Integer> rootIndexes
        ) {
            if (instruction.op() == IrInstruction.Op.ASSIGN_OBJECT) {
                final Integer rootIndex = rootIndexes.get(instruction.value().orElseThrow());
                if (rootIndex != null) {
                    return rootIndex.intValue();
                }
            }
            return -1;
        }

        private static Liveness liveness(
            final List<IrInstruction> instructions,
            final long[][] uses,
            final long[][] defs,
            final int[][] successors
        ) {
            final int rootWordCount = uses.length == 0 ? 0 : uses[0].length;
            final long[][] liveIn = emptyRootSets(instructions.size(), rootWordCount);
            final long[][] liveOut = emptyRootSets(instructions.size(), rootWordCount);
            final long[] nextIn = new long[rootWordCount];
            final long[] nextOut = new long[rootWordCount];
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int index = instructions.size() - 1; index >= 0; index--) {
                    clearRoots(nextOut);
                    for (final int successor : successors[index]) {
                        addRoots(nextOut, liveIn[successor]);
                    }
                    copyRootsInto(uses[index], nextIn);
                    addRootsExcept(nextIn, nextOut, defs[index]);
                    if (!sameRoots(liveOut[index], nextOut)) {
                        copyRootsInto(nextOut, liveOut[index]);
                        changed = true;
                    }
                    if (!sameRoots(liveIn[index], nextIn)) {
                        copyRootsInto(nextIn, liveIn[index]);
                        changed = true;
                    }
                }
            }
            return new Liveness(liveIn, liveOut);
        }

        private static long[][] clearSets(
            final IrFunction function,
            final List<IrInstruction> instructions,
            final java.util.Map<String, Integer> rootIndexes,
            final int rootWordCount,
            final long[][] defs,
            final int[][] successors,
            final Liveness liveness
        ) {
            final int[][] predecessors = predecessors(instructions.size(), successors);
            final long[][] mayIn = emptyRootSets(instructions.size(), rootWordCount);
            final long[][] mayOut = emptyRootSets(instructions.size(), rootWordCount);
            final long[][] clears = emptyRootSets(instructions.size(), rootWordCount);
            final long[] parameterRoots = objectParameterRootIndexes(function, rootIndexes, rootWordCount);
            final long[] nextIn = new long[rootWordCount];
            final long[] nextOut = new long[rootWordCount];
            final long[] nextClears = new long[rootWordCount];
            boolean changed = true;
            while (changed) {
                changed = false;
                for (int index = 0; index < instructions.size(); index++) {
                    clearRoots(nextIn);
                    if (index == 0) {
                        addRoots(nextIn, parameterRoots);
                    }
                    for (final int predecessor : predecessors[index]) {
                        addRoots(nextIn, mayOut[predecessor]);
                    }
                    copyRootsInto(nextIn, nextOut);
                    applyAssignmentMayState(instructions.get(index), defs[index], nextOut);
                    rootsToClearAfter(
                        instructions.get(index),
                        index,
                        nextOut,
                        liveness,
                        successors,
                        nextClears
                    );
                    if (instructions.get(index).op() != IrInstruction.Op.BRANCH_IF) {
                        removeRoots(nextOut, nextClears);
                    }
                    if (!sameRoots(mayIn[index], nextIn)) {
                        copyRootsInto(nextIn, mayIn[index]);
                        changed = true;
                    }
                    if (!sameRoots(mayOut[index], nextOut)) {
                        copyRootsInto(nextOut, mayOut[index]);
                        changed = true;
                    }
                    if (!sameRoots(clears[index], nextClears)) {
                        copyRootsInto(nextClears, clears[index]);
                        changed = true;
                    }
                }
            }
            return clears;
        }

        private static void applyAssignmentMayState(
            final IrInstruction instruction,
            final long[] defs,
            final long[] state
        ) {
            removeRoots(state, defs);
            if (!assignsObjectNull(instruction)) {
                addRoots(state, defs);
            }
        }

        private static void rootsToClearAfter(
            final IrInstruction instruction,
            final int instructionIndex,
            final long[] mayOut,
            final Liveness liveness,
            final int[][] successors,
            final long[] result
        ) {
            clearRoots(result);
            if (!hasStatementSafePoint(instruction)) {
                return;
            }
            copyRootsInto(mayOut, result);
            if (instruction.op() != IrInstruction.Op.BRANCH_IF) {
                removeRoots(result, liveness.liveOut()[instructionIndex]);
                return;
            }
            final int fallthrough = fallthroughSuccessor(instructionIndex, successors);
            if (fallthrough >= 0) {
                removeRoots(result, liveness.liveIn()[fallthrough]);
            }
        }

        private static int fallthroughSuccessor(final int instructionIndex, final int[][] successors) {
            final int fallthroughIndex = instructionIndex + 1;
            for (final int successor : successors[instructionIndex]) {
                if (successor == fallthroughIndex) {
                    return successor;
                }
            }
            return -1;
        }

        private static java.util.Optional<int[][]> successors(final List<IrInstruction> instructions) {
            final java.util.Map<String, Integer> labelTargets = new java.util.HashMap<>();
            for (int index = 0; index < instructions.size(); index++) {
                final IrInstruction instruction = instructions.get(index);
                if (instruction.op() != IrInstruction.Op.LABEL) {
                    continue;
                }
                final String label = instruction.value().orElseThrow();
                if (labelTargets.putIfAbsent(label, Integer.valueOf(index)) != null) {
                    return java.util.Optional.empty();
                }
            }
            final int[][] result = new int[instructions.size()][];
            for (int index = 0; index < instructions.size(); index++) {
                final IrInstruction instruction = instructions.get(index);
                switch (instruction.op()) {
                    case JUMP:
                        final Integer jumpTarget = labelTargets.get(instruction.value().orElseThrow());
                        if (jumpTarget == null) {
                            return java.util.Optional.empty();
                        }
                        result[index] = new int[]{jumpTarget.intValue()};
                        break;
                    case BRANCH_IF:
                        final Integer branchTarget = labelTargets.get(instruction.value().orElseThrow());
                        if (branchTarget == null) {
                            return java.util.Optional.empty();
                        }
                        result[index] = branchSuccessors(branchTarget.intValue(), index + 1, instructions.size());
                        break;
                    case PANIC:
                    case THROW_PENDING:
                    case PROPAGATE_PENDING:
                    case RETURN_VOID:
                    case RETURN_INT:
                    case RETURN_LONG:
                    case RETURN_FLOAT:
                    case RETURN_DOUBLE:
                    case RETURN_OBJECT:
                        result[index] = NO_SUCCESSORS;
                        break;
                    default:
                        result[index] = index + 1 < instructions.size() ? new int[]{index + 1} : NO_SUCCESSORS;
                        break;
                }
            }
            return java.util.Optional.of(result);
        }

        private static int[] branchSuccessors(final int target, final int next, final int size) {
            if (next >= size || target == next) {
                return new int[]{target};
            }
            return new int[]{target, next};
        }

        private static int[][] predecessors(final int size, final int[][] successors) {
            final int[] counts = new int[size];
            for (final int[] functionSuccessors : successors) {
                for (final int successor : functionSuccessors) {
                    counts[successor]++;
                }
            }
            final int[][] result = new int[size][];
            for (int index = 0; index < size; index++) {
                result[index] = new int[counts[index]];
            }
            final int[] next = new int[size];
            for (int index = 0; index < successors.length; index++) {
                for (final int successor : successors[index]) {
                    result[successor][next[successor]++] = index;
                }
            }
            return result;
        }

        private static long[] objectParameterRootIndexes(
            final IrFunction function,
            final java.util.Map<String, Integer> rootIndexes,
            final int rootWordCount
        ) {
            final long[] result = new long[rootWordCount];
            for (final javan.ir.IrParameter parameter : function.parameters()) {
                if (parameter.type() == javan.ir.IrType.OBJECT) {
                    final Integer rootIndex = rootIndexes.get(parameter.name());
                    if (rootIndex != null) {
                        addRoot(result, rootIndex.intValue());
                    }
                }
            }
            return result;
        }

        private static java.util.Map<String, Integer> rootIndexes(final List<String> roots) {
            final java.util.Map<String, Integer> result = new java.util.LinkedHashMap<>();
            for (int index = 0; index < roots.size(); index++) {
                result.put(roots.get(index), Integer.valueOf(index));
            }
            return result;
        }

        private static int rootWordCount(final int rootCount) {
            return (rootCount + Long.SIZE - 1) / Long.SIZE;
        }

        private static long[][] emptyRootSets(final int size, final int rootWordCount) {
            final long[][] result = new long[size][];
            for (int index = 0; index < size; index++) {
                result[index] = new long[rootWordCount];
            }
            return result;
        }

        private static List<String> rootNames(final long[] rootIndexes, final List<String> roots) {
            final List<String> result = new java.util.ArrayList<>();
            for (int rootIndex = 0; rootIndex < roots.size(); rootIndex++) {
                if (containsRoot(rootIndexes, rootIndex)) {
                    result.add(roots.get(rootIndex));
                }
            }
            return result;
        }

        private static void addRoot(final long[] roots, final int rootIndex) {
            roots[rootIndex / Long.SIZE] |= 1L << (rootIndex % Long.SIZE);
        }

        private static void addRoots(final long[] result, final long[] additions) {
            for (int index = 0; index < result.length; index++) {
                result[index] |= additions[index];
            }
        }

        private static void addRootsExcept(final long[] result, final long[] additions, final long[] excluded) {
            for (int index = 0; index < result.length; index++) {
                result[index] |= additions[index] & ~excluded[index];
            }
        }

        private static void removeRoots(final long[] result, final long[] removals) {
            for (int index = 0; index < result.length; index++) {
                result[index] &= ~removals[index];
            }
        }

        private static void clearRoots(final long[] roots) {
            for (int index = 0; index < roots.length; index++) {
                roots[index] = 0L;
            }
        }

        private static void copyRootsInto(final long[] source, final long[] target) {
            for (int index = 0; index < source.length; index++) {
                target[index] = source[index];
            }
        }

        private static boolean containsRoot(final long[] roots, final int rootIndex) {
            return (roots[rootIndex / Long.SIZE] & (1L << (rootIndex % Long.SIZE))) != 0L;
        }

        private static boolean hasRoots(final long[] roots) {
            for (final long rootWord : roots) {
                if (rootWord != 0L) {
                    return true;
                }
            }
            return false;
        }

        private static boolean sameRoots(final long[] left, final long[] right) {
            for (int index = 0; index < left.length; index++) {
                if (left[index] != right[index]) {
                    return false;
                }
            }
            return true;
        }


        private static boolean assignsObjectNull(final IrInstruction instruction) {
            final java.util.Optional<javan.ir.IrExpression> expression = instruction.expression();
            return expression.isPresent() && expression.get().kind() == javan.ir.IrExpression.Kind.OBJECT_NULL;
        }

        private record Liveness(long[][] liveIn, long[][] liveOut) {
        }
    }

    private static void emitRootFramePush(final String rootFrameSymbol, final List<String> rootNames, final StringBuilder c) {
        if (rootNames.isEmpty()) {
            return;
        }
        c.append("    void** ").append(rootFrameSymbol).append("[] = {").append(System.lineSeparator());
        for (int index = 0; index < rootNames.size(); index++) {
            c.append("        (void**) &").append(rootNames.get(index));
            if (index < rootNames.size() - 1) {
                c.append(',');
            }
            c.append(System.lineSeparator());
        }
        c.append("    };").append(System.lineSeparator());
        c.append("    javan_root_frame_push(")
            .append(rootFrameSymbol)
            .append(", ")
            .append(rootNames.size())
            .append(");")
            .append(System.lineSeparator());
    }

    private static void emitRootFramePop(final String rootFrameSymbol, final boolean hasRootFrame, final StringBuilder c) {
        emitRootFramePop(rootFrameSymbol, hasRootFrame, c, "    ");
    }

    private static void emitRootFramePop(
        final String rootFrameSymbol,
        final boolean hasRootFrame,
        final StringBuilder c,
        final String indent
    ) {
        if (hasRootFrame) {
            c.append(indent).append("javan_root_frame_pop(").append(rootFrameSymbol).append(");").append(System.lineSeparator());
        }
    }

    private static String emitExpressionScopeStart(final ExpressionPlan plan, final StringBuilder c) {
        if (plan.isEmpty()) {
            return "    ";
        }
        c.append("    {").append(System.lineSeparator());
        for (final ExpressionPlan.Temporary temporary : plan.temporaries()) {
            c.append("        ")
                .append(temporary.type().cName())
                .append(' ')
                .append(temporary.name())
                .append(" = 0;")
                .append(System.lineSeparator());
        }
        final java.util.List<String> rootTemporaries = plan.rootTemporaries();
        if (!rootTemporaries.isEmpty()) {
            c.append("        void** javan_expr_roots[] = {").append(System.lineSeparator());
            for (int index = 0; index < rootTemporaries.size(); index++) {
                c.append("            (void**) &").append(rootTemporaries.get(index));
                if (index < rootTemporaries.size() - 1) {
                    c.append(',');
                }
                c.append(System.lineSeparator());
            }
            c.append("        };").append(System.lineSeparator());
            c.append("        javan_root_frame_push(javan_expr_roots, ")
                .append(rootTemporaries.size())
                .append(");")
                .append(System.lineSeparator());
        }
        for (final ExpressionPlan.Assignment assignment : plan.assignments()) {
            if (assignment.collectorVisibleRootWrite()) {
                c.append("        javan_runtime_lock_enter();").append(System.lineSeparator());
            }
            c.append("        ").append(assignment.code()).append(System.lineSeparator());
            if (assignment.collectorVisibleRootWrite()) {
                c.append("        javan_runtime_lock_leave();").append(System.lineSeparator());
            }
        }
        return "        ";
    }

    private static void emitExpressionScopeEnd(final ExpressionPlan plan, final StringBuilder c) {
        if (!plan.isEmpty()) {
            if (plan.hasRootFrame()) {
                c.append("        javan_root_frame_pop(javan_expr_roots);").append(System.lineSeparator());
            }
            c.append("    }").append(System.lineSeparator());
        }
    }

    private static void emitPrintCall(
        final StringBuilder c,
        final String function,
        final String cast,
        final javan.ir.IrExpression expression,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String value = plan.expression(expression);
        final String indent = emitExpressionScopeStart(plan, c);
        c.append(indent)
            .append(function)
            .append("(")
            .append(cast)
            .append(value)
            .append(");")
            .append(System.lineSeparator());
        emitExpressionScopeEnd(plan, c);
    }

    private static void emitAssignment(
        final StringBuilder c,
        final String target,
        final javan.ir.IrExpression expression,
        final boolean collectorVisibleRootWrite,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String value = plan.expression(expression);
        final String indent = emitExpressionScopeStart(plan, c);
        if (collectorVisibleRootWrite) {
            c.append(indent).append("javan_runtime_lock_enter();").append(System.lineSeparator());
        }
        c.append(indent)
            .append(target)
            .append(" = ")
            .append(value)
            .append(";")
            .append(System.lineSeparator());
        if (collectorVisibleRootWrite) {
            c.append(indent).append("javan_runtime_lock_leave();").append(System.lineSeparator());
        }
        emitExpressionScopeEnd(plan, c);
    }

    private static void emitFieldAssignment(
        final StringBuilder c,
        final String[] ownerField,
        final java.util.List<javan.ir.IrExpression> arguments,
        final boolean collectorVisibleReferenceWrite,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String receiver = plan.expression(arguments.get(0));
        final String value = plan.expression(arguments.get(1));
        final String indent = emitExpressionScopeStart(plan, c);
        if (collectorVisibleReferenceWrite) {
            c.append(indent).append("javan_runtime_lock_enter();").append(System.lineSeparator());
        }
        c.append(indent)
            .append("((struct ")
            .append(classSymbol(ownerField[0]))
            .append("*) ")
            .append(receiver)
            .append(")->")
            .append(fieldSymbol(ownerField[1]))
            .append(" = ")
            .append(value)
            .append(";")
            .append(System.lineSeparator());
        if (collectorVisibleReferenceWrite) {
            c.append(indent).append("javan_runtime_lock_leave();").append(System.lineSeparator());
        }
        emitExpressionScopeEnd(plan, c);
    }

    private static void emitArraySet(
        final StringBuilder c,
        final String function,
        final java.util.List<javan.ir.IrExpression> arguments,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String array = plan.expression(arguments.get(0));
        final String index = plan.expression(arguments.get(1));
        final String value = plan.expression(arguments.get(2));
        final String indent = emitExpressionScopeStart(plan, c);
        c.append(indent)
            .append(function)
            .append("(")
            .append(array)
            .append(", ")
            .append(index)
            .append(", ")
            .append(value)
            .append(");")
            .append(System.lineSeparator());
        emitExpressionScopeEnd(plan, c);
    }

    private static void emitBranchIf(
        final StringBuilder c,
        final String label,
        final javan.ir.IrExpression condition,
        final String sourceContextSymbol,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String value = plan.expression(condition);
        if (plan.isEmpty()) {
            if (sourceContextSymbol.length() == 0) {
                c.append("    if (")
                    .append(value)
                    .append(") goto ")
                    .append(label)
                    .append(";")
                    .append(System.lineSeparator());
                return;
            }
            c.append("    if (")
                .append(value)
                .append(") {")
                .append(System.lineSeparator());
            emitSourceContextClear(c, "        ", sourceContextSymbol);
            c.append("        goto ")
                .append(label)
                .append(";")
                .append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            emitSourceContextClear(c, "    ", sourceContextSymbol);
            return;
        }
        final String indent = emitExpressionScopeStart(plan, c);
        c.append(indent)
            .append("if (")
            .append(value)
            .append(") {")
            .append(System.lineSeparator());
        if (sourceContextSymbol.length() > 0) {
            emitSourceContextClear(c, indent + "    ", sourceContextSymbol);
        }
        if (plan.hasRootFrame()) {
            c.append(indent).append("    javan_root_frame_pop(javan_expr_roots);").append(System.lineSeparator());
        }
        c.append(indent).append("    goto ").append(label).append(";").append(System.lineSeparator());
        c.append(indent).append("}").append(System.lineSeparator());
        if (sourceContextSymbol.length() > 0) {
            emitSourceContextClear(c, indent, sourceContextSymbol);
        }
        emitExpressionScopeEnd(plan, c);
    }

    private static final class ExpressionPlan {
        private final List<String> objectResultSymbols;
        private final NativeWrapperSymbols nativeWrapperSymbols;
        private final java.util.List<Temporary> temporaries = new java.util.ArrayList<>();
        private final java.util.List<Assignment> assignments = new java.util.ArrayList<>();

        private ExpressionPlan(
            final List<String> objectResultSymbols,
            final NativeWrapperSymbols nativeWrapperSymbols
        ) {
            this.objectResultSymbols = objectResultSymbols;
            this.nativeWrapperSymbols = nativeWrapperSymbols;
        }

        String expression(final javan.ir.IrExpression expression) {
            if (isGeneratedObjectResultCall(expression)) {
                final String arguments = expressionArguments(expression.arguments());
                final String temporary = "javan_expr_tmp_" + temporaries.size();
                temporaries.add(new Temporary(expression.type(), temporary));
                assignments.add(new Assignment(
                    expression.value()
                        + "((void**) &"
                        + temporary
                        + (arguments.isEmpty() ? "" : ", " + arguments)
                        + ");",
                    false
                ));
                return temporary;
            }
            if (usesRootedResultCall(expression)) {
                final String arguments = expressionArguments(expression.arguments());
                final String temporary = "javan_expr_tmp_" + temporaries.size();
                temporaries.add(new Temporary(expression.type(), temporary));
                assignments.add(new Assignment(
                    rootedResultCallSymbol(expression)
                        + "((void**) &"
                        + temporary
                        + (arguments.isEmpty() ? "" : ", " + arguments)
                        + ");",
                    false
                ));
                return temporary;
            }
            if (expression.kind() == javan.ir.IrExpression.Kind.STRING_CONCAT) {
                final String arguments = stringArguments(expression.arguments());
                final String temporary = "javan_expr_tmp_" + temporaries.size();
                temporaries.add(new Temporary(expression.type(), temporary));
                assignments.add(new Assignment(
                    "javan_string_concat_into((void**) &"
                        + temporary
                        + ", "
                        + emitJavaCStringLiteral(expression.value())
                        + ", "
                        + expression.arguments().size()
                        + ", (const char*[]){"
                        + arguments
                        + "});",
                    false
                ));
                return temporary;
            }
            final String raw = rawExpression(expression);
            if (!needsTemporary(expression)) {
                return raw;
            }
            final String temporary = "javan_expr_tmp_" + temporaries.size();
            temporaries.add(new Temporary(expression.type(), temporary));
            assignments.add(new Assignment(
                temporary + " = " + raw + ";",
                requiresCollectorVisibleRootWrite(expression)
            ));
            return temporary;
        }

        private static boolean requiresCollectorVisibleRootWrite(final javan.ir.IrExpression expression) {
            if (expression.type() != javan.ir.IrType.OBJECT) {
                return false;
            }
            if (expression.kind() != javan.ir.IrExpression.Kind.CALL) {
                return true;
            }
            // Only nonblocking calls may hold the lock through publication into a root.
            return switch (expression.value()) {
                case "javan_runtime_class_literal",
                    "javan_class_resource_as_stream",
                    "javan_class_loader_resource_as_stream",
                    "javan_loader_resource_as_stream",
                    "javan_runtime_class_get_name",
                    "javan_class_type_name",
                    "javan_class_simple_name",
                    "javan_class_package_name",
                    "javan_class_descriptor_string",
                    "javan_method_get_name",
                    "javan_printable_object_string",
                    "javan_string_from",
                    "javan_atomic_integer_new",
                    "javan_atomic_long_new",
                    "javan_atomic_boolean_new",
                    "javan_atomic_reference_new",
                    "javan_atomic_reference_get",
                    "javan_integer_value_of",
                    "javan_long_value_of",
                    "javan_float_value_of",
                    "javan_double_value_of",
                    "javan_boolean_value_of",
                    "javan_byte_value_of",
                    "javan_short_value_of",
                    "javan_character_value_of",
                    "javan_concurrent_hashmap_new",
                    "javan_hashmap_new_with_expected_mappings",
                    "javan_linkedhashmap_new_with_expected_mappings",
                    "javan_arraylist_new",
                    "javan_hashset_new",
                    "javan_hashset_new_with_expected_elements",
                    "javan_linkedhashset_new_with_expected_elements",
                    "javan_list_copy_of",
                    "javan_list_to_array",
                    "javan_list_of",
                    "javan_collections_empty_list",
                    "javan_list_of_java",
                    "javan_list_of_array",
                    "javan_list_unmodifiable",
                    "javan_list_iterator",
                    "javan_list_iterator_at",
                    "javan_list_get",
                    "javan_list_get_java",
                    "javan_list_get_first",
                    "javan_list_get_last",
                    "javan_arraylist_set_java",
                    "javan_arraylist_remove_at_java",
                    "javan_arraylist_remove_first_java",
                    "javan_arraylist_remove_last_java",
                    "javan_set_empty",
                    "javan_set_of_empty",
                    "javan_set_unmodifiable",
                    "javan_set_copy_of",
                    "javan_set_of_singleton",
                    "javan_set_of_pair",
                    "javan_set_of_triple",
                    "javan_set_of_quadruple",
                    "javan_set_of_quintuple",
                    "javan_set_of_sextuple",
                    "javan_set_of_septuple",
                    "javan_set_of_octuple",
                    "javan_set_of_nonuple",
                    "javan_set_of_decuple",
                    "javan_set_of_array",
                    "javan_map_entry_new",
                    "javan_map_entry_get_key",
                    "javan_map_entry_get_value",
                    "javan_map_empty",
                    "javan_map_of_empty",
                    "javan_map_singleton",
                    "javan_map_singleton_java",

                    "javan_map_unmodifiable",
                    "javan_map_get",
                    "javan_map_get_or_default",
                    "javan_map_put",
                    "javan_map_put_if_absent",
                    "javan_map_replace",
                    "javan_map_remove",
                    "javan_map_key_set",
                    "javan_map_entry_set",
                    "javan_map_values",
                    "javan_stringbuilder_new",
                    "javan_stringbuilder_to_string",
                    "javan_string_get_bytes_charset",
                    "javan_resource_input_stream_read_all_bytes",
                    "javan_http_exchange_input_stream_read_all_bytes",
                    "javan_uri_get_raw_path",
                    "javan_uri_get_raw_query",
                    "javan_http_headers_get_first" -> true;
                default -> false;
            };
        }

        private boolean isGeneratedObjectResultCall(final javan.ir.IrExpression expression) {
            return expression.kind() == javan.ir.IrExpression.Kind.CALL
                && expression.type() == javan.ir.IrType.OBJECT
                && objectResultSymbols.contains(expression.value());
        }

        boolean isEmpty() {
            return temporaries.isEmpty();
        }

        java.util.List<Temporary> temporaries() {
            return java.util.List.copyOf(temporaries);
        }

        java.util.List<Assignment> assignments() {
            return java.util.List.copyOf(assignments);
        }

        boolean hasRootFrame() {
            for (final Temporary temporary : temporaries) {
                if (temporary.type() == javan.ir.IrType.OBJECT) {
                    return true;
                }
            }
            return false;
        }

        java.util.List<String> rootTemporaries() {
            final java.util.List<String> result = new java.util.ArrayList<>();
            for (final Temporary temporary : temporaries) {
                if (temporary.type() == javan.ir.IrType.OBJECT) {
                    result.add(temporary.name());
                }
            }
            return java.util.List.copyOf(result);
        }

        private String rawExpression(final javan.ir.IrExpression expression) {
            switch (expression.kind()) {
                case INT_LITERAL:
                    return intLiteral(expression.value());
                case LONG_LITERAL:
                    return longLiteral(expression.value());
                case FLOAT_LITERAL:
                case DOUBLE_LITERAL:
                    return floatAndDoubleLiteral(expression.value());
                case LOCAL:
                    return expression.value();
                case OBJECT_NULL:
                    return "((void*) 0)";
                case STRING_LITERAL:
                    return "(void*) " + emitJavaCStringLiteral(expression.value());
                case STRING_CONCAT:
                    return "javan_string_concat("
                        + emitJavaCStringLiteral(expression.value())
                        + ", "
                        + expression.arguments().size()
                        + ", (const char*[]){"
                        + stringArguments(expression.arguments())
                        + "})";
                case INT_BINARY:
                    return signedIntegerBinary(expression, "javan_int");
                case LONG_BINARY:
                    return signedIntegerBinary(expression, "javan_long");
                case FLOAT_BINARY:
                case DOUBLE_BINARY:
                case INT_COMPARE:
                case OBJECT_COMPARE:
                    return "("
                        + expression(expression.arguments().get(0))
                        + " "
                        + expression.value()
                        + " "
                        + expression(expression.arguments().get(1))
                        + ")";
                case CALL:
                    return nativeWrapperSymbols.resolve(expression.value())
                        + "(" + expressionArguments(expression.arguments()) + ")";
                case OBJECT_ALLOCATION:
                    return allocatorSymbol(expression.value()) + "()";
                case OBJECT_ARRAY_ALLOCATION:
                    return "javan_object_array_new("
                        + expression(expression.arguments().get(0))
                        + ", "
                        + emitCStringLiteral(Strings2.isBlank(expression.value()) ? "[Ljava.lang.Object;" : expression.value())
                        + ")";
                case OBJECT_ARRAY_LOAD:
                    return "javan_object_array_get("
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case INT_ARRAY_ALLOCATION:
                    return "javan_int_array_new(" + expression(expression.arguments().get(0)) + ")";
                case INT_ARRAY_LOAD:
                    return ("pending".equals(expression.value())
                        ? "javan_int_array_get_pending("
                        : "javan_int_array_get(")
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case LONG_ARRAY_ALLOCATION:
                    return "javan_long_array_new(" + expression(expression.arguments().get(0)) + ")";
                case LONG_ARRAY_LOAD:
                    return ("pending".equals(expression.value())
                        ? "javan_long_array_get_pending("
                        : "javan_long_array_get(")
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case FLOAT_ARRAY_ALLOCATION:
                    return "javan_float_array_new(" + expression(expression.arguments().get(0)) + ")";
                case FLOAT_ARRAY_LOAD:
                    return ("pending".equals(expression.value())
                        ? "javan_float_array_get_pending("
                        : "javan_float_array_get(")
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case DOUBLE_ARRAY_ALLOCATION:
                    return "javan_double_array_new(" + expression(expression.arguments().get(0)) + ")";
                case DOUBLE_ARRAY_LOAD:
                    return ("pending".equals(expression.value())
                        ? "javan_double_array_get_pending("
                        : "javan_double_array_get(")
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case BYTE_ARRAY_ALLOCATION:
                    return "javan_byte_array_new(" + expression(expression.arguments().get(0)) + ")";
                case BOOLEAN_ARRAY_ALLOCATION:
                    return "javan_boolean_array_new(" + expression(expression.arguments().get(0)) + ")";
                case BYTE_ARRAY_LOAD:
                    return ("pending".equals(expression.value())
                        ? "javan_byte_array_get_pending("
                        : "javan_byte_array_get(")
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case SHORT_ARRAY_ALLOCATION:
                    return "javan_short_array_new(" + expression(expression.arguments().get(0)) + ")";
                case SHORT_ARRAY_LOAD:
                    return ("pending".equals(expression.value())
                        ? "javan_short_array_get_pending("
                        : "javan_short_array_get(")
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case CHAR_ARRAY_ALLOCATION:
                    return "javan_char_array_new(" + expression(expression.arguments().get(0)) + ")";
                case CHAR_ARRAY_LOAD:
                    return ("pending".equals(expression.value())
                        ? "javan_char_array_get_pending("
                        : "javan_char_array_get(")
                        + expression(expression.arguments().get(0))
                        + ", "
                        + expression(expression.arguments().get(1))
                        + ")";
                case ARRAY_LENGTH:
                    return "javan_array_length(" + expression(expression.arguments().get(0)) + ")";
                case FIELD_INT:
                case FIELD_LONG:
                case FIELD_FLOAT:
                case FIELD_DOUBLE:
                case FIELD_OBJECT:
                    return fieldAccess(expression);
                case STATIC_FIELD_INT:
                case STATIC_FIELD_LONG:
                case STATIC_FIELD_FLOAT:
                case STATIC_FIELD_DOUBLE:
                case STATIC_FIELD_OBJECT: {
                    final String[] ownerField = ownerField(expression.value());
                    return staticFieldSymbol(ownerField[0], ownerField[1]);
                }
                case FIELD_ASSIGN_INT:
                case FIELD_ASSIGN_LONG:
                case FIELD_ASSIGN_FLOAT:
                case FIELD_ASSIGN_DOUBLE:
                case FIELD_ASSIGN_OBJECT:
                case ARRAY_ASSIGN_OBJECT:
                case ARRAY_ASSIGN_INT:
                case ARRAY_ASSIGN_LONG:
                case ARRAY_ASSIGN_FLOAT:
                case ARRAY_ASSIGN_DOUBLE:
                case ARRAY_ASSIGN_BYTE:
                case ARRAY_ASSIGN_SHORT:
                case ARRAY_ASSIGN_CHAR:
                    throw new IllegalArgumentException("assignment is not a value expression");
                default:
                    throw new IllegalStateException("Unsupported IR expression kind");
            }
        }

        private String signedIntegerBinary(final javan.ir.IrExpression expression, final String prefix) {
            final String operator = expression.value();
            if (operator == null) {
                throw new IllegalStateException("Integer binary expression is missing its operator");
            }
            final String left = expression(expression.arguments().get(0));
            final String right = expression(expression.arguments().get(1));
            if ("+".equals(operator)) {
                return wrappingIntegerBinary(prefix, "add", left, right);
            }
            if ("-".equals(operator)) {
                return wrappingIntegerBinary(prefix, "subtract", left, right);
            }
            if ("*".equals(operator)) {
                return wrappingIntegerBinary(prefix, "multiply", left, right);
            }
            return new StringBuilder("(")
                .append(left)
                .append(" ")
                .append(operator)
                .append(" ")
                .append(right)
                .append(")")
                .toString();
        }

        private static String wrappingIntegerBinary(
            final String prefix,
            final String operation,
            final String left,
            final String right
        ) {
            return new StringBuilder(prefix)
                .append("_")
                .append(operation)
                .append("_wrapping(")
                .append(left)
                .append(", ")
                .append(right)
                .append(")")
                .toString();
        }

        private String expressionArguments(final List<javan.ir.IrExpression> arguments) {
            final StringBuilder result = new StringBuilder();
            for (int index = 0; index < arguments.size(); index++) {
                if (index > 0) {
                    result.append(", ");
                }
                result.append(expression(arguments.get(index)));
            }
            return result.toString();
        }

        private String stringArguments(final List<javan.ir.IrExpression> arguments) {
            final StringBuilder result = new StringBuilder();
            for (int index = 0; index < arguments.size(); index++) {
                if (index > 0) {
                    result.append(", ");
                }
                result.append(stringArgument(arguments.get(index)));
            }
            return result.toString();
        }

        private String fieldAccess(final javan.ir.IrExpression expression) {
            final String[] ownerField = ownerField(expression.value());
            return "((struct "
                + classSymbol(ownerField[0])
                + "*) "
                + expression(expression.arguments().get(0))
                + ")->"
                + fieldSymbol(ownerField[1]);
        }

        private String stringArgument(final javan.ir.IrExpression expression) {
            if (expression.type() == javan.ir.IrType.OBJECT) {
                return "(const char*) " + expression(expression);
            }
            throw new IllegalArgumentException("string concat arguments must be preconverted to object strings");
        }

        private static boolean needsTemporary(final javan.ir.IrExpression expression) {
            if (expression.type() == javan.ir.IrType.OBJECT) {
                switch (expression.kind()) {
                    case LOCAL:
                    case OBJECT_NULL:
                    case STRING_LITERAL:
                        return false;
                    default:
                        return true;
                }
            }
            if (expression.type() == javan.ir.IrType.VOID) {
                return false;
            }
            return expression.kind() == javan.ir.IrExpression.Kind.CALL;
        }

        private record Temporary(javan.ir.IrType type, String name) {
        }

        private record Assignment(String code, boolean collectorVisibleRootWrite) {
        }
    }

    private static String intLiteral(final String value) {
        if ("-2147483648".equals(value)) {
            return "(-2147483647 - 1)";
        }
        return value;
    }

    private static String longLiteral(final String value) {
        if ("-9223372036854775808".equals(value)) {
            return "(-9223372036854775807LL - 1LL)";
        }
        return value + "LL";
    }

    private static void emitInstruction(
        final int index,
        final IrInstruction instruction,
        final boolean entry,
        final javan.ir.IrType functionReturnType,
        final String rootFrameSymbol,
        final boolean hasRootFrame,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final EscapeAnalyzer.StackAllocationSite[] stackAllocationsByInstruction,
        final StringBuilder c
    ) {
        final boolean sourceContext = shouldEmitSourceContext(instruction);
        final String sourceContextSymbol = sourceContext ? sourceContextSymbol(index) : "";
        if (sourceContext) {
            emitSourceContextEnter(c, "    ", sourceContextSymbol, instruction.sourceLocation().orElseThrow());
        }
        switch (instruction.op()) {
            case INITIALIZE_CLASS:
                c.append("    ")
                    .append(classInitializationSymbol(instruction.value().orElseThrow()))
                    .append("();")
                    .append(System.lineSeparator());
                break;
            case PRINTLN_LITERAL:
                c.append("    javan_println(\"")
                    .append(escapeCString(instruction.value().orElseThrow()))
                    .append("\");")
                    .append(System.lineSeparator());
                break;
            case PRINTLN_INT:
                emitPrintCall(c, "javan_println_int", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_ERROR_INT:
                emitPrintCall(c, "javan_eprintln_int", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_LONG:
                emitPrintCall(c, "javan_println_long", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_ERROR_LONG:
                emitPrintCall(c, "javan_eprintln_long", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_FLOAT:
                emitPrintCall(c, "javan_println_float", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_ERROR_FLOAT:
                emitPrintCall(c, "javan_eprintln_float", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_DOUBLE:
                emitPrintCall(c, "javan_println_double", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_ERROR_DOUBLE:
                emitPrintCall(c, "javan_eprintln_double", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_BOOLEAN:
                emitPrintCall(c, "javan_println_bool", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_ERROR_BOOLEAN:
                emitPrintCall(c, "javan_eprintln_bool", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_OBJECT:
                emitPrintCall(c, "javan_println_object_value", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINTLN_ERROR_OBJECT:
                emitPrintCall(c, "javan_eprintln_object_value", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINT_OBJECT:
                emitPrintCall(c, "javan_print_object_value", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case PRINT_ERROR_OBJECT:
                emitPrintCall(c, "javan_eprint_object_value", "", instruction.expression().orElseThrow(), objectResultSymbols, nativeWrapperSymbols);
                break;
            case CALL_STATIC_VOID:
                if (instruction.expression().isPresent()) {
                    final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
                    final IrExpression expression = instruction.expression().orElseThrow();
                    final String call = plan.expression(expression);
                    final String indent = emitExpressionScopeStart(plan, c);
                    c.append(indent);
                    if (expression.type() != javan.ir.IrType.VOID) {
                        c.append("(void) ");
                    }
                    c.append(call).append(";").append(System.lineSeparator());
                    emitExpressionScopeEnd(plan, c);
                } else {
                    c.append("    ").append(nativeWrapperSymbols.resolve(instruction.value().orElseThrow())).append("();").append(System.lineSeparator());
                }
                break;
            case ASSIGN_INT:
            case ASSIGN_LONG:
            case ASSIGN_FLOAT:
            case ASSIGN_DOUBLE:
                emitAssignment(
                    c,
                    instruction.value().orElseThrow(),
                    instruction.expression().orElseThrow(),
                    false,
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            case ASSIGN_OBJECT:
                final EscapeAnalyzer.StackAllocationSite stackSite = stackAllocationsByInstruction.length == 0
                    ? null
                    : stackAllocationsByInstruction[index];
                if (stackSite == null) {
                    emitAssignment(
                        c,
                        instruction.value().orElseThrow(),
                        instruction.expression().orElseThrow(),
                        true,
                        objectResultSymbols,
                        nativeWrapperSymbols
                    );
                } else {
                    emitStackAssignment(c, instruction.value().orElseThrow(), stackSite);
                }
                break;
            case ASSIGN_FIELD_INT: {
                final String[] ownerField = ownerField(instruction.value().orElseThrow());
                final java.util.List<javan.ir.IrExpression> arguments = instruction.expression().orElseThrow().arguments();
                emitFieldAssignment(c, ownerField, arguments, false, objectResultSymbols, nativeWrapperSymbols);
                break;
            }
            case ASSIGN_FIELD_LONG: {
                final String[] ownerField = ownerField(instruction.value().orElseThrow());
                final java.util.List<javan.ir.IrExpression> arguments = instruction.expression().orElseThrow().arguments();
                emitFieldAssignment(c, ownerField, arguments, false, objectResultSymbols, nativeWrapperSymbols);
                break;
            }
            case ASSIGN_FIELD_FLOAT: {
                final String[] ownerField = ownerField(instruction.value().orElseThrow());
                final java.util.List<javan.ir.IrExpression> arguments = instruction.expression().orElseThrow().arguments();
                emitFieldAssignment(c, ownerField, arguments, false, objectResultSymbols, nativeWrapperSymbols);
                break;
            }
            case ASSIGN_FIELD_DOUBLE: {
                final String[] ownerField = ownerField(instruction.value().orElseThrow());
                final java.util.List<javan.ir.IrExpression> arguments = instruction.expression().orElseThrow().arguments();
                emitFieldAssignment(c, ownerField, arguments, false, objectResultSymbols, nativeWrapperSymbols);
                break;
            }
            case ASSIGN_FIELD_OBJECT: {
                final String[] ownerField = ownerField(instruction.value().orElseThrow());
                final java.util.List<javan.ir.IrExpression> arguments = instruction.expression().orElseThrow().arguments();
                emitFieldAssignment(c, ownerField, arguments, true, objectResultSymbols, nativeWrapperSymbols);
                break;
            }
            case ASSIGN_STATIC_FIELD_INT:
            case ASSIGN_STATIC_FIELD_LONG:
            case ASSIGN_STATIC_FIELD_FLOAT:
            case ASSIGN_STATIC_FIELD_DOUBLE: {
                final String[] ownerField = ownerField(instruction.value().orElseThrow());
                emitAssignment(
                    c,
                    staticFieldSymbol(ownerField[0], ownerField[1]),
                    instruction.expression().orElseThrow(),
                    false,
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_STATIC_FIELD_OBJECT: {
                final String[] ownerField = ownerField(instruction.value().orElseThrow());
                emitAssignment(
                    c,
                    staticFieldSymbol(ownerField[0], ownerField[1]),
                    instruction.expression().orElseThrow(),
                    true,
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_ARRAY_OBJECT: {
                final java.util.List<javan.ir.IrExpression> arguments = instruction.expression().orElseThrow().arguments();
                emitArraySet(c, "javan_object_array_set", arguments, objectResultSymbols, nativeWrapperSymbols);
                break;
            }
            case ASSIGN_ARRAY_INT: {
                final javan.ir.IrExpression store = instruction.expression().orElseThrow();
                emitArraySet(
                    c,
                    "pending".equals(store.value()) ? "javan_int_array_set_pending" : "javan_int_array_set",
                    store.arguments(),
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_ARRAY_BYTE: {
                final javan.ir.IrExpression store = instruction.expression().orElseThrow();
                emitArraySet(
                    c,
                    "pending".equals(store.value()) ? "javan_byte_array_set_pending" : "javan_byte_array_set",
                    store.arguments(),
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_ARRAY_SHORT: {
                final javan.ir.IrExpression store = instruction.expression().orElseThrow();
                emitArraySet(
                    c,
                    "pending".equals(store.value()) ? "javan_short_array_set_pending" : "javan_short_array_set",
                    store.arguments(),
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_ARRAY_CHAR: {
                final javan.ir.IrExpression store = instruction.expression().orElseThrow();
                emitArraySet(
                    c,
                    "pending".equals(store.value()) ? "javan_char_array_set_pending" : "javan_char_array_set",
                    store.arguments(),
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_ARRAY_LONG: {
                final javan.ir.IrExpression store = instruction.expression().orElseThrow();
                emitArraySet(
                    c,
                    "pending".equals(store.value()) ? "javan_long_array_set_pending" : "javan_long_array_set",
                    store.arguments(),
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_ARRAY_FLOAT: {
                final javan.ir.IrExpression store = instruction.expression().orElseThrow();
                emitArraySet(
                    c,
                    "pending".equals(store.value()) ? "javan_float_array_set_pending" : "javan_float_array_set",
                    store.arguments(),
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case ASSIGN_ARRAY_DOUBLE: {
                final javan.ir.IrExpression store = instruction.expression().orElseThrow();
                emitArraySet(
                    c,
                    "pending".equals(store.value()) ? "javan_double_array_set_pending" : "javan_double_array_set",
                    store.arguments(),
                    objectResultSymbols,
                    nativeWrapperSymbols
                );
                break;
            }
            case LABEL:
                c.append(instruction.value().orElseThrow()).append(":").append(System.lineSeparator());
                break;
            case JUMP:
                c.append("    goto ")
                    .append(instruction.value().orElseThrow())
                    .append(";")
                    .append(System.lineSeparator());
                break;
            case BRANCH_IF:
                emitBranchIf(c, instruction.value().orElseThrow(), instruction.expression().orElseThrow(), sourceContextSymbol, objectResultSymbols, nativeWrapperSymbols);
                break;
            case PANIC: {
                final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
                final String value = plan.expression(instruction.expression().orElseThrow());
                final String indent = emitExpressionScopeStart(plan, c);
                if (instruction.sourceLocation().isPresent()) {
                    emitPanicAt(c, indent, value, instruction.sourceLocation().orElseThrow());
                } else {
                    c.append(indent)
                        .append("javan_panic((const char*) ")
                        .append(value)
                        .append(");")
                        .append(System.lineSeparator());
                }
                emitExpressionScopeEnd(plan, c);
                break;
            }
            case SET_PENDING:
                emitSetPending(instruction, objectResultSymbols, nativeWrapperSymbols, c);
                break;
            case SET_PENDING_OBJECT:
                emitSetPendingObject(instruction, objectResultSymbols, nativeWrapperSymbols, c);
                break;
            case THROW_PENDING:
                emitThrowPending(
                    instruction,
                    entry,
                    functionReturnType,
                    rootFrameSymbol,
                    hasRootFrame,
                    sourceContextSymbol,
                    objectResultSymbols,
                    nativeWrapperSymbols,
                    c
                );
                break;
            case PROPAGATE_PENDING:
                emitPendingPropagation(
                    entry,
                    functionReturnType,
                    rootFrameSymbol,
                    hasRootFrame,
                    sourceContextSymbol,
                    c
                );
                break;
            case RETURN_VOID:
                if (sourceContext) {
                    emitSourceContextClear(c, "    ", sourceContextSymbol);
                }
                if (entry) {
                    c.append("    goto javan_entry_epilogue;").append(System.lineSeparator());
                } else {
                    emitRootFramePop(rootFrameSymbol, hasRootFrame, c);
                    c.append("    return;").append(System.lineSeparator());
                }
                break;
            case RETURN_INT:
            case RETURN_LONG:
            case RETURN_FLOAT:
            case RETURN_DOUBLE:
            case RETURN_OBJECT:
                emitReturnValue(instruction.expression().orElseThrow(), rootFrameSymbol, hasRootFrame, sourceContextSymbol, objectResultSymbols, nativeWrapperSymbols, c);
                break;
        }
        if (sourceContext && shouldClearSourceContextAfterInstruction(instruction)) {
            emitSourceContextClear(c, "    ", sourceContextSymbol);
        }
    }

    private static void emitThrowPending(
        final IrInstruction instruction,
        final boolean entry,
        final javan.ir.IrType functionReturnType,
        final String rootFrameSymbol,
        final boolean hasRootFrame,
        final String sourceContextSymbol,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        emitSetPending(instruction, objectResultSymbols, nativeWrapperSymbols, c);
        emitPendingPropagation(
            entry,
            functionReturnType,
            rootFrameSymbol,
            hasRootFrame,
            sourceContextSymbol,
            c
        );
    }

    private static void emitSetPending(
        final IrInstruction instruction,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String message = plan.expression(instruction.expression().orElseThrow());
        final String indent = emitExpressionScopeStart(plan, c);
        final IrSourceLocation location = instruction.sourceLocation().orElseThrow();
        c.append(indent)
            .append("javan_pending_throw(")
            .append(emitCStringLiteral(instruction.value().orElseThrow()))
            .append(", (void*) ")
            .append(message)
            .append(", ")
            .append(emitCStringLiteral(displayClassName(location.className())))
            .append(", ")
            .append(emitCStringLiteral(location.methodName() + location.descriptor()))
            .append(", ")
            .append(emitCStringLiteral(location.sourceFile().orElse("")))
            .append(", ")
            .append(sourceLineNumber(location))
            .append(", ")
            .append(location.bytecodeOffset())
            .append(", ")
            .append(emitCStringLiteral(location.sourceLine().orElse("")))
            .append(");")
            .append(System.lineSeparator());
        emitExpressionScopeEnd(plan, c);
    }

    private static void emitSetPendingObject(
        final IrInstruction instruction,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String throwable = plan.expression(instruction.expression().orElseThrow());
        final String indent = emitExpressionScopeStart(plan, c);
        final IrSourceLocation location = instruction.sourceLocation().orElseThrow();
        c.append(indent)
            .append("javan_pending_throw_object(")
            .append("(void*) ")
            .append(throwable)
            .append(", ")
            .append(emitCStringLiteral(displayClassName(location.className())))
            .append(", ")
            .append(emitCStringLiteral(location.methodName() + location.descriptor()))
            .append(", ")
            .append(emitCStringLiteral(location.sourceFile().orElse("")))
            .append(", ")
            .append(sourceLineNumber(location))
            .append(", ")
            .append(location.bytecodeOffset())
            .append(", ")
            .append(emitCStringLiteral(location.sourceLine().orElse("")))
            .append(");")
            .append(System.lineSeparator());
        emitExpressionScopeEnd(plan, c);
    }

    private static void emitPendingPropagation(
        final boolean entry,
        final javan.ir.IrType functionReturnType,
        final String rootFrameSymbol,
        final boolean hasRootFrame,
        final String sourceContextSymbol,
        final StringBuilder c
    ) {
        if (entry) {
            c.append("    javan_pending_panic();").append(System.lineSeparator());
            return;
        }
        if (sourceContextSymbol.length() > 0) {
            emitSourceContextClear(c, "    ", sourceContextSymbol);
        }
        emitRootFramePop(rootFrameSymbol, hasRootFrame, c);
        emitDefaultReturn(functionReturnType, c);
    }

    private static void emitStatementSafePoint(final IrInstruction instruction, final StringBuilder c) {
        if (!hasStatementSafePoint(instruction)) {
            return;
        }
        c.append("    javan_gc_safe_point();").append(System.lineSeparator());
    }

    private static boolean hasStatementSafePoint(final IrInstruction instruction) {
        switch (instruction.op()) {
            case JUMP:
            case PANIC:
            case THROW_PENDING:
            case PROPAGATE_PENDING:
            case RETURN_VOID:
            case RETURN_INT:
            case RETURN_LONG:
            case RETURN_FLOAT:
            case RETURN_DOUBLE:
            case RETURN_OBJECT:
                return false;
            default:
                return true;
        }
    }

    private static boolean shouldEmitSourceContext(final IrInstruction instruction) {
        if (instruction.sourceLocation().isEmpty()) {
            return false;
        }
        if (instruction.op() == IrInstruction.Op.BRANCH_IF && instruction.expression().isPresent()) {
            final IrExpression condition = instruction.expression().orElseThrow();
            if (condition.kind() == IrExpression.Kind.INT_COMPARE
                && "==".equals(condition.value())
                && condition.arguments().size() == 2
                && condition.arguments().get(0).kind() == IrExpression.Kind.CALL
                && "javan_pending_has".equals(condition.arguments().get(0).value())
                && condition.arguments().get(0).arguments().isEmpty()
                && condition.arguments().get(1).kind() == IrExpression.Kind.INT_LITERAL
                && "0".equals(condition.arguments().get(1).value())) {
                return false;
            }
        }
        switch (instruction.op()) {
            case LABEL:
            case JUMP:
            case PANIC:
                return false;
            default:
                return true;
        }
    }

    private static boolean shouldClearSourceContextAfterInstruction(final IrInstruction instruction) {
        switch (instruction.op()) {
            case BRANCH_IF:
            case THROW_PENDING:
            case PROPAGATE_PENDING:
            case RETURN_VOID:
            case RETURN_INT:
            case RETURN_LONG:
            case RETURN_FLOAT:
            case RETURN_DOUBLE:
            case RETURN_OBJECT:
                return false;
            default:
                return true;
        }
    }

    private static void emitSourceContextEnter(
        final StringBuilder c,
        final String indent,
        final String symbol,
        final IrSourceLocation location
    ) {
        c.append(indent)
            .append("JavanSourceContext ")
            .append(symbol)
            .append(";")
            .append(System.lineSeparator());
        c.append(indent)
            .append("javan_source_enter(&")
            .append(symbol)
            .append(", ")
            .append(emitCStringLiteral("JAVAN-RUNTIME-PANIC"))
            .append(", ")
            .append(emitCStringLiteral("runtime helper failure"))
            .append(", ")
            .append(emitCStringLiteral(displayClassName(location.className())))
            .append(", ")
            .append(emitCStringLiteral(location.methodName() + location.descriptor()))
            .append(", ")
            .append(emitCStringLiteral(location.sourceFile().orElse("")))
            .append(", ")
            .append(sourceLineNumber(location))
            .append(", ")
            .append(location.bytecodeOffset())
            .append(", ")
            .append(emitCStringLiteral(location.sourceLine().orElse("")))
            .append(", ")
            .append(emitCStringLiteral("Generated native code called a runtime helper that rejected the current value."))
            .append(", ")
            .append(emitCStringLiteral("Check the source expression and guard values before this operation."))
            .append(");")
            .append(System.lineSeparator());
    }

    private static void emitSourceContextClear(final StringBuilder c, final String indent, final String symbol) {
        c.append(indent).append("javan_source_clear(&").append(symbol).append(");").append(System.lineSeparator());
    }

    private static String sourceContextSymbol(final int index) {
        return "javan_source_context_" + index;
    }

    private static void emitReturnValue(
        final javan.ir.IrExpression expression,
        final String rootFrameSymbol,
        final boolean hasRootFrame,
        final String sourceContextSymbol,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        if (expression.type() == javan.ir.IrType.OBJECT) {
            emitObjectReturnValue(expression, rootFrameSymbol, hasRootFrame, sourceContextSymbol, objectResultSymbols, nativeWrapperSymbols, c);
            return;
        }
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String value = plan.expression(expression);
        if (!hasRootFrame && plan.isEmpty() && sourceContextSymbol.length() == 0) {
            c.append("    return ")
                .append(value)
                .append(";")
                .append(System.lineSeparator());
            return;
        }
        final String indent;
        if (plan.isEmpty()) {
            c.append("    {").append(System.lineSeparator());
            indent = "        ";
        } else {
            indent = emitExpressionScopeStart(plan, c);
        }
        c.append(indent)
            .append(expression.type().cName())
            .append(" javan_return_value = ")
            .append(value)
            .append(";")
            .append(System.lineSeparator());
        if (sourceContextSymbol.length() > 0) {
            emitSourceContextClear(c, indent, sourceContextSymbol);
        }
        c.append(indent).append("javan_gc_safe_point();").append(System.lineSeparator());
        if (plan.hasRootFrame()) {
            c.append(indent).append("javan_root_frame_pop(javan_expr_roots);").append(System.lineSeparator());
        }
        emitRootFramePop(rootFrameSymbol, hasRootFrame, c, indent);
        c.append(indent).append("return javan_return_value;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
    }

    private static void emitObjectReturnValue(
        final javan.ir.IrExpression expression,
        final String rootFrameSymbol,
        final boolean hasRootFrame,
        final String sourceContextSymbol,
        final List<String> objectResultSymbols,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        final ExpressionPlan plan = new ExpressionPlan(objectResultSymbols, nativeWrapperSymbols);
        final String value = plan.expression(expression);
        final String indent;
        if (plan.isEmpty()) {
            c.append("    {").append(System.lineSeparator());
            indent = "        ";
        } else {
            indent = emitExpressionScopeStart(plan, c);
        }
        c.append(indent)
            .append("void* javan_return_value = ")
            .append(value)
            .append(";")
            .append(System.lineSeparator());
        c.append(indent).append("javan_runtime_lock_enter();").append(System.lineSeparator());
        c.append(indent).append("*result = javan_return_value;").append(System.lineSeparator());
        c.append(indent).append("javan_runtime_lock_leave();").append(System.lineSeparator());
        if (sourceContextSymbol.length() > 0) {
            emitSourceContextClear(c, indent, sourceContextSymbol);
        }
        c.append(indent).append("javan_gc_safe_point();").append(System.lineSeparator());
        if (plan.hasRootFrame()) {
            c.append(indent).append("javan_root_frame_pop(javan_expr_roots);").append(System.lineSeparator());
        }
        emitRootFramePop(rootFrameSymbol, hasRootFrame, c, indent);
        c.append(indent).append("return;").append(System.lineSeparator());
        c.append("    }").append(System.lineSeparator());
    }

    private static void validateImportedNativeDescriptors(final NativeInteropConfig nativeInterop) {
        for (final NativeInteropConfig.ImportBinding binding : nativeInterop.imports()) {
            importedNativeSignature(binding);
        }
    }

    private static void validateNativeWrapperNamespace(
        final IrProgram program,
        final NativeInteropConfig nativeInterop
    ) {
        for (final NativeInteropConfig.ImportBinding binding : nativeInterop.imports()) {
            final String wrapper = CMethodSymbols.symbol(binding.entryPoint());
            for (final IrFunction function : program.functions()) {
                if (wrapper.equals(function.symbol())) {
                    throw nativeWrapperCollision(
                        wrapper,
                        binding.entryPoint(),
                        new EntryPoint(function.owner(), function.name(), function.descriptor())
                    );
                }
            }
            for (final IrDispatch dispatch : program.dispatches()) {
                if (wrapper.equals(dispatch.symbol())) {
                    throw new IllegalArgumentException(
                        "Native import wrapper symbol collision: " + wrapper + " for "
                            + binding.entryPoint().display() + " and generated dispatch " + dispatch.symbol()
                    );
                }
                for (final IrDispatchTarget target : dispatch.targets()) {
                    if (wrapper.equals(target.functionSymbol())) {
                        throw new IllegalArgumentException(
                            "Static native import cannot be a dispatch target: " + binding.entryPoint().display()
                                + " via generated dispatch " + dispatch.symbol()
                        );
                    }
                }
            }
        }
        for (int index = 0; index < nativeInterop.imports().size(); index++) {
            final NativeInteropConfig.ImportBinding binding = nativeInterop.imports().get(index);
            final String wrapper = nativeWrapperSymbol(index);
            for (final IrFunction function : program.functions()) {
                if (wrapper.equals(function.symbol())) {
                    throw new IllegalArgumentException(
                        "Native import private wrapper symbol collision: " + wrapper + " for "
                            + binding.entryPoint().display() + " and "
                            + new EntryPoint(function.owner(), function.name(), function.descriptor()).display()
                    );
                }
            }
            for (final IrDispatch dispatch : program.dispatches()) {
                if (wrapper.equals(dispatch.symbol())) {
                    throw new IllegalArgumentException(
                        "Native import private wrapper symbol collision: " + wrapper + " for "
                            + binding.entryPoint().display() + " and generated dispatch " + dispatch.symbol()
                    );
                }
            }
        }
    }

    private static String nativeWrapperSymbol(final int ordinal) {
        return "javan_native_import_wrapper_" + ordinal + "_fn";
    }

    private static IllegalArgumentException nativeWrapperCollision(
        final String symbol,
        final EntryPoint nativeMethod,
        final EntryPoint emittedMethod
    ) {
        return new IllegalArgumentException(
            "Native import wrapper symbol collision: " + symbol + " for "
                + nativeMethod.display() + " and " + emittedMethod.display()
        );
    }

    private static final class NativeWrapperSymbols {
        private final java.util.Map<String, String> wrappers;

        private NativeWrapperSymbols(final java.util.Map<String, String> wrappers) {
            this.wrappers = java.util.Map.copyOf(wrappers);
        }

        private static NativeWrapperSymbols create(final NativeInteropConfig nativeInterop) {
            final java.util.Map<String, String> wrappers = new java.util.LinkedHashMap<>();
            for (int index = 0; index < nativeInterop.imports().size(); index++) {
                final NativeInteropConfig.ImportBinding binding = nativeInterop.imports().get(index);
                wrappers.put(CMethodSymbols.symbol(binding.entryPoint()), nativeWrapperSymbol(index));
            }
            return new NativeWrapperSymbols(wrappers);
        }

        private String resolve(final String canonicalSymbol) {
            final String wrapper = wrappers.get(canonicalSymbol);
            return wrapper == null ? canonicalSymbol : wrapper;
        }

        private String wrapper(final NativeInteropConfig.ImportBinding binding) {
            return resolve(CMethodSymbols.symbol(binding.entryPoint()));
        }
    }

    private static void emitImportedNativeSignatures(
        final NativeInteropConfig nativeInterop,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        emitImportedNativeSignatures(nativeInterop, nativeWrapperSymbols, c, true);
    }

    private static void emitImportedNativeSignatures(
        final NativeInteropConfig nativeInterop,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c,
        final boolean wrappersStatic
    ) {
        for (final NativeInteropConfig.ImportBinding binding : nativeInterop.imports()) {
            final ImportedNativeSignature signature = importedNativeSignature(binding);
            emitImportedNativeExternalSignature(binding, signature, c);
            c.append(';').append(System.lineSeparator());
            emitImportedNativeWrapperSignature(binding, signature, nativeWrapperSymbols, c, wrappersStatic);
            c.append(';').append(System.lineSeparator());
        }
    }

    private static void emitImportedNativeWrappers(
        final NativeInteropConfig nativeInterop,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        if (nativeInterop.imports().isEmpty()) {
            return;
        }
        c.append(System.lineSeparator());
        for (final NativeInteropConfig.ImportBinding binding : nativeInterop.imports()) {
            emitImportedNativeWrapper(binding, importedNativeSignature(binding), nativeWrapperSymbols, c);
        }
    }

    private static void emitImportedNativeWrapper(
        final NativeInteropConfig.ImportBinding binding,
        final ImportedNativeSignature signature,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        emitImportedNativeWrapperSignature(binding, signature, nativeWrapperSymbols, c);
        c.append(" {").append(System.lineSeparator());
        for (int index = 0; index < signature.parameterTypes().size(); index++) {
            if (signature.parameterTypes().get(index) == ImportedNativeAbiType.BYTE_ARRAY) {
                c.append("    JavanNativeImportedByteArray arg")
                    .append(index)
                    .append("_native = javan_native_import_byte_array(arg")
                    .append(index)
                    .append(");")
                    .append(System.lineSeparator());
            }
        }
        final String call = binding.externalSymbol() + "(" + importedNativeCallArguments(signature.parameterTypes()) + ")";
        if (signature.returnType() == ImportedNativeAbiType.VOID) {
            c.append("    ").append(call).append(';').append(System.lineSeparator());
            c.append("    return;").append(System.lineSeparator());
        } else {
            c.append("    return ").append(call).append(';').append(System.lineSeparator());
        }
        c.append('}').append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitImportedNativeExternalSignature(
        final NativeInteropConfig.ImportBinding binding,
        final ImportedNativeSignature signature,
        final StringBuilder c
    ) {
        c.append(signature.returnType().externalCName())
            .append(' ')
            .append(binding.externalSymbol())
            .append('(');
        emitImportedNativeParameters(signature.parameterTypes(), c, true);
        c.append(')');
    }

    private static void emitImportedNativeWrapperSignature(
        final NativeInteropConfig.ImportBinding binding,
        final ImportedNativeSignature signature,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        emitImportedNativeWrapperSignature(binding, signature, nativeWrapperSymbols, c, true);
    }

    private static void emitImportedNativeWrapperSignature(
        final NativeInteropConfig.ImportBinding binding,
        final ImportedNativeSignature signature,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c,
        final boolean isStatic
    ) {
        if (isStatic) c.append("JAVAN_PROGRAM_LINKAGE ");
        c.append(signature.returnType().wrapperCName())
            .append(' ')
            .append(nativeWrapperSymbols.wrapper(binding))
            .append('(');
        emitImportedNativeParameters(signature.parameterTypes(), c, false);
        c.append(')');
    }

    private static void emitImportedNativeParameters(
        final List<ImportedNativeAbiType> parameterTypes,
        final StringBuilder c,
        final boolean external
    ) {
        if (parameterTypes.isEmpty()) {
            c.append("void");
            return;
        }
        for (int index = 0; index < parameterTypes.size(); index++) {
            if (index > 0) {
                c.append(", ");
            }
            final ImportedNativeAbiType type = parameterTypes.get(index);
            c.append(external ? type.externalCName() : type.wrapperCName())
                .append(" arg")
                .append(index);
        }
    }

    private static String importedNativeCallArguments(final List<ImportedNativeAbiType> parameterTypes) {
        final StringBuilder result = new StringBuilder();
        for (int index = 0; index < parameterTypes.size(); index++) {
            if (index > 0) {
                result.append(", ");
            }
            result.append("arg").append(index);
            if (parameterTypes.get(index) == ImportedNativeAbiType.BYTE_ARRAY) {
                result.append("_native");
            }
        }
        return result.toString();
    }

    private static ImportedNativeSignature importedNativeSignature(
        final NativeInteropConfig.ImportBinding binding
    ) {
        final String descriptor = binding.entryPoint().descriptor();
        if (descriptor.length() < 3 || descriptor.charAt(0) != '(') {
            throw unsupportedImportedNativeDescriptor(binding);
        }
        final List<ImportedNativeAbiType> parameterTypes = new java.util.ArrayList<>();
        int index = 1;
        while (index < descriptor.length() && descriptor.charAt(index) != ')') {
            final char value = descriptor.charAt(index);
            if (value == 'I') {
                parameterTypes.add(ImportedNativeAbiType.INT);
                index++;
            } else if (value == 'J') {
                parameterTypes.add(ImportedNativeAbiType.LONG);
                index++;
            } else if (value == 'F') {
                parameterTypes.add(ImportedNativeAbiType.FLOAT);
                index++;
            } else if (value == 'D') {
                parameterTypes.add(ImportedNativeAbiType.DOUBLE);
                index++;
            } else if (value == '['
                && index + 1 < descriptor.length()
                && descriptor.charAt(index + 1) == 'B') {
                parameterTypes.add(ImportedNativeAbiType.BYTE_ARRAY);
                index += 2;
            } else {
                throw unsupportedImportedNativeDescriptor(binding);
            }
        }
        if (index >= descriptor.length() || descriptor.charAt(index) != ')') {
            throw unsupportedImportedNativeDescriptor(binding);
        }
        index++;
        if (index != descriptor.length() - 1) {
            throw unsupportedImportedNativeDescriptor(binding);
        }
        final ImportedNativeAbiType returnType;
        final char result = descriptor.charAt(index);
        if (result == 'V') {
            returnType = ImportedNativeAbiType.VOID;
        } else if (result == 'I') {
            returnType = ImportedNativeAbiType.INT;
        } else if (result == 'J') {
            returnType = ImportedNativeAbiType.LONG;
        } else if (result == 'F') {
            returnType = ImportedNativeAbiType.FLOAT;
        } else if (result == 'D') {
            returnType = ImportedNativeAbiType.DOUBLE;
        } else {
            throw unsupportedImportedNativeDescriptor(binding);
        }
        return new ImportedNativeSignature(parameterTypes, returnType);
    }

    private static IllegalArgumentException unsupportedImportedNativeDescriptor(
        final NativeInteropConfig.ImportBinding binding
    ) {
        return new IllegalArgumentException("Unsupported native import descriptor: " + binding.entryPoint().display());
    }

    private enum ImportedNativeAbiType {
        VOID,
        INT,
        LONG,
        FLOAT,
        DOUBLE,
        BYTE_ARRAY;

        private String externalCName() {
            return switch (this) {
                case VOID -> "void";
                case INT -> "int";
                case LONG -> "long long";
                case FLOAT -> "float";
                case DOUBLE -> "double";
                case BYTE_ARRAY -> "JavanNativeImportedByteArray";
            };
        }

        private String wrapperCName() {
            return switch (this) {
                case VOID -> "void";
                case INT -> "int";
                case LONG -> "long long";
                case FLOAT -> "float";
                case DOUBLE -> "double";
                case BYTE_ARRAY -> "void*";
            };
        }
    }

    private record ImportedNativeSignature(
        List<ImportedNativeAbiType> parameterTypes,
        ImportedNativeAbiType returnType
    ) {
        private ImportedNativeSignature {
            parameterTypes = List.copyOf(parameterTypes);
        }
    }

    private static void emitSignature(final IrFunction function, final StringBuilder c, final boolean isStatic) {
        if (isStatic) {
            c.append("static ");
        }
        final boolean objectResult = function.returnType() == javan.ir.IrType.OBJECT;
        c.append(objectResult ? "void" : function.returnType().cName()).append(' ').append(function.symbol()).append('(');
        if (objectResult) {
            c.append("void** result");
        }
        if (function.parameters().isEmpty() && !objectResult) {
            c.append("void");
        } else {
            for (int index = 0; index < function.parameters().size(); index++) {
                if (index > 0 || objectResult) {
                    c.append(", ");
                }
                final javan.ir.IrParameter parameter = function.parameters().get(index);
                c.append(parameter.type().cName()).append(' ').append(parameter.name());
            }
        }
        c.append(')');
    }

    private static void emitDispatchSignature(final IrDispatch dispatch, final StringBuilder c) {
        emitDispatchSignature(dispatch, c, true);
    }

    private static void emitDispatchSignature(
        final IrDispatch dispatch,
        final StringBuilder c,
        final boolean isStatic
    ) {
        final boolean objectResult = dispatch.returnType() == javan.ir.IrType.OBJECT;
        if (isStatic) c.append("static ");
        c.append(objectResult ? "void" : dispatch.returnType().cName()).append(' ').append(dispatch.symbol()).append('(');
        if (objectResult) {
            c.append("void** result");
        }
        for (int index = 0; index < dispatch.parameters().size(); index++) {
            if (index > 0 || objectResult) {
                c.append(", ");
            }
            final javan.ir.IrParameter parameter = dispatch.parameters().get(index);
            c.append(parameter.type().cName()).append(' ').append(parameter.name());
        }
        c.append(')');
    }

    private static String dispatchArguments(final IrDispatch dispatch) {
        final StringBuilder result = new StringBuilder();
        for (int index = 0; index < dispatch.parameters().size(); index++) {
            if (index > 0) {
                result.append(", ");
            }
            result.append(dispatch.parameters().get(index).name());
        }
        return result.toString();
    }

    private static String dispatchResultArguments(final IrDispatch dispatch) {
        final String arguments = dispatchArguments(dispatch);
        return arguments.isEmpty() ? "result" : "result, " + arguments;
    }

    private static void emitDefaultReturn(final javan.ir.IrType type, final StringBuilder c) {
        switch (type) {
            case VOID:
                c.append("    return;").append(System.lineSeparator());
                break;
            case INT:
                c.append("    return 0;").append(System.lineSeparator());
                break;
            case LONG:
                c.append("    return 0LL;").append(System.lineSeparator());
                break;
            case FLOAT:
                c.append("    return 0.0f;").append(System.lineSeparator());
                break;
            case DOUBLE:
                c.append("    return 0.0;").append(System.lineSeparator());
                break;
            case OBJECT:
                c.append("    return;").append(System.lineSeparator());
                break;
        }
    }

    private static void emitClassInitializationPrototypes(final IrProgram program, final StringBuilder c) {
        emitClassInitializationPrototypes(program, c, true);
    }

    private static void emitClassInitializationPrototypes(
        final IrProgram program,
        final StringBuilder c,
        final boolean isStatic
    ) {
        for (final String owner : program.classInitializationDependencies().keySet()) {
            if (isStatic) c.append("static ");
            c.append("void ")
                .append(classInitializationSymbol(owner))
                .append("(void);")
                .append(System.lineSeparator());
        }
    }

    private static void emitClassInitializationWrappers(
        final IrProgram program,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c
    ) {
        emitClassInitializationWrappers(program, nativeWrapperSymbols, c, true);
    }

    private static void emitClassInitializationWrappers(
        final IrProgram program,
        final NativeWrapperSymbols nativeWrapperSymbols,
        final StringBuilder c,
        final boolean isStatic
    ) {
        for (final IrClass classInfo : program.classes()) {
            final List<String> dependencies = program.classInitializationDependencies().get(classInfo.jvmName());
            if (dependencies == null) {
                continue;
            }
            final String owner = classInfo.jvmName();
            final String symbol = classInitializationSymbol(owner);
            c.append("static int ").append(symbol).append("_state = 0;").append(System.lineSeparator());
            c.append("static void* ").append(symbol).append("_owner = NULL;").append(System.lineSeparator());
            if (isStatic) c.append("static ");
            c.append("void ").append(symbol).append("(void) {").append(System.lineSeparator());
            c.append("    if (!javan_class_initialization_enter(&")
                .append(symbol).append("_state, &").append(symbol).append("_owner, \"")
                .append(escapeCString(owner)).append("\")) {")
                .append(System.lineSeparator());
            c.append("        return;").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            c.append("    JavanPanicScope scope;").append(System.lineSeparator());
            c.append("    jmp_buf target;").append(System.lineSeparator());
            c.append("    javan_panic_scope_push(&scope, &target);").append(System.lineSeparator());
            c.append("    if (setjmp(target) != 0) {").append(System.lineSeparator());
            c.append("        javan_class_initialization_complete(&").append(symbol)
                .append("_state, &").append(symbol).append("_owner, 0);").append(System.lineSeparator());
            c.append("        if (javan_pending_has()) javan_pending_clear();").append(System.lineSeparator());
            c.append("        javan_panic_resume();").append(System.lineSeparator());
            c.append("        return;").append(System.lineSeparator());
            c.append("    }").append(System.lineSeparator());
            for (final String dependency : dependencies) {
                c.append("    ").append(classInitializationSymbol(dependency)).append("();").append(System.lineSeparator());
                c.append("    if (javan_pending_has()) goto complete;").append(System.lineSeparator());
            }
            emitEnumConstantInitializers(classInfo, c);
            final String initializer = classInitializerFunction(program, owner);
            if (!initializer.isEmpty()) {
                c.append("    ").append(nativeWrapperSymbols.resolve(initializer)).append("();").append(System.lineSeparator());
                c.append("    javan_pending_wrap_initializer();").append(System.lineSeparator());
            }
            if (!dependencies.isEmpty()) {
                c.append("complete:").append(System.lineSeparator());
            }
            c.append("    javan_panic_scope_pop(&scope);").append(System.lineSeparator());
            c.append("    javan_class_initialization_complete(&")
                .append(symbol).append("_state, &").append(symbol).append("_owner, !javan_pending_has());")
                .append(System.lineSeparator());
            c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
        }
    }

    private static String classInitializerFunction(final IrProgram program, final String owner) {
        for (final IrFunction function : program.functions()) {
            if (owner.equals(function.owner()) && "<clinit>".equals(function.name())) {
                return function.symbol();
            }
        }
        return "";
    }

    private static void emitClassInitialization(
        final IrProgram program,
        final String owner,
        final StringBuilder c
    ) {
        if (program.classInitializationDependencies().containsKey(owner)) {
            c.append("            ").append(classInitializationSymbol(owner)).append("();")
                .append(System.lineSeparator());
            c.append("            if (javan_pending_has()) return NULL;").append(System.lineSeparator());
        }
    }

    private static void emitEnumConstantInitializers(final IrClass classInfo, final StringBuilder c) {
        for (final String constant : classInfo.enumConstants()) {
            c.append("    javan_runtime_lock_enter();").append(System.lineSeparator());
            c.append("    ")
                .append(staticFieldSymbol(classInfo.jvmName(), constant))
                .append(" = javan_string_from(\"")
                .append(escapeCString(constant))
                .append("\");")
                .append(System.lineSeparator());
            c.append("    javan_runtime_lock_leave();").append(System.lineSeparator());
        }
    }

    private static String[] ownerField(final String value) {
        final int separator = value.indexOf('#');
        if (separator < 1 || separator == value.length() - 1) {
            throw new IllegalArgumentException("Invalid owner field value: " + value);
        }
        return new String[]{value.substring(0, separator), value.substring(separator + 1)};
    }

    private static String classSymbol(final String className) {
        return "javan_class_" + sanitize(className);
    }

    private static String fieldSymbol(final String fieldName) {
        return "field_" + sanitize(fieldName);
    }

    private static String staticFieldSymbol(final String owner, final String fieldName) {
        return "javan_static_" + sanitize(owner) + "_" + fieldSymbol(fieldName);
    }

    private static String typeFieldOffsetsSymbol(final String className) {
        return "javan_type_fields_" + sanitize(className);
    }

    private static String allocatorSymbol(final String className) {
        return "javan_new_" + sanitize(className);
    }

    private static String classInitializationSymbol(final String className) {
        return "javan_initialize_" + sanitize(className);
    }

    private static String cloneSymbol(final String className) {
        return "javan_clone_" + sanitize(className);
    }

    private static String rootFrameSymbol(final IrFunction function) {
        return "javan_roots_" + sanitize(function.symbol());
    }

    private static String enumOrdinalSymbol(final String className) {
        return "javan_enum_ordinal_" + sanitize(className);
    }

    private static void emitPanicAt(
        final StringBuilder c,
        final String indent,
        final String value,
        final IrSourceLocation location
    ) {
        c.append(indent)
            .append("javan_panic_at(")
            .append(emitCStringLiteral("JAVAN-RUNTIME-PANIC"))
            .append(", ")
            .append(emitCStringLiteral("uncaught Java exception"))
            .append(", ")
            .append(emitCStringLiteral(displayClassName(location.className())))
            .append(", ")
            .append(emitCStringLiteral(location.methodName() + location.descriptor()))
            .append(", ")
            .append(emitCStringLiteral(location.sourceFile().orElse("")))
            .append(", ")
            .append(sourceLineNumber(location))
            .append(", ")
            .append(location.bytecodeOffset())
            .append(", ")
            .append(emitCStringLiteral(location.sourceLine().orElse("")))
            .append(", ")
            .append(emitCStringLiteral("An exception reached the native boundary without a supported catch block."))
            .append(", ")
            .append(emitCStringLiteral("Catch it in Java or let the application terminate intentionally."))
            .append(", (const char*) ")
            .append(value)
            .append(");")
            .append(System.lineSeparator());
    }

    private static String displayClassName(final String className) {
        return Strings2.replaceChar(className, '/', '.');
    }

    private static int sourceLineNumber(final IrSourceLocation location) {
        if (location.lineNumber().isEmpty()) {
            return -1;
        }
        return location.lineNumber().orElseThrow().intValue();
    }

    private static java.util.Map<String, Integer> typeIds(final IrProgram program) {
        return program.classTypeIds();
    }

    private static String sanitize(final String value) {
        return value
            .replace('/', '_')
            .replace('<', '_')
            .replace('>', '_')
            .replace('(', '_')
            .replace(')', '_')
            .replace(';', '_')
            .replace('[', '_')
            .replace(']', '_')
            .replace('$', '_')
            .replace('.', '_');
    }

    private static String escapeCString(final String value) {
        return escapeCString(value, false);
    }

    private static String escapeCString(final String value, final boolean javaString) {
        final StringBuilder result = new StringBuilder();
        final int valueLength = value.length();
        for (int index = 0; index < valueLength; index++) {
            final char current = value.charAt(index);
            if (current == 0 && javaString) {
                appendEscapedCByte(result, 0xC0);
                appendEscapedCByte(result, 0x80);
            } else if (current <= 0x7F) {
                appendEscapedCByte(result, current);
            } else if (current <= 0x7FF) {
                appendEscapedCByte(result, 0xC0 | (current >> 6));
                appendEscapedCByte(result, 0x80 | (current & 0x3F));
            } else if (isHighSurrogate(current)
                && index + 1 < valueLength
                && isLowSurrogate(value.charAt(index + 1))) {
                final char low = value.charAt(++index);
                final int codePoint = 0x10000 + ((current - 0xD800) << 10) + (low - 0xDC00);
                appendEscapedCByte(result, 0xF0 | (codePoint >> 18));
                appendEscapedCByte(result, 0x80 | ((codePoint >> 12) & 0x3F));
                appendEscapedCByte(result, 0x80 | ((codePoint >> 6) & 0x3F));
                appendEscapedCByte(result, 0x80 | (codePoint & 0x3F));
            } else {
                appendEscapedCByte(result, 0xE0 | (current >> 12));
                appendEscapedCByte(result, 0x80 | ((current >> 6) & 0x3F));
                appendEscapedCByte(result, 0x80 | (current & 0x3F));
            }
        }
        return result.toString();
    }

    private static String emitCStringLiteral(final String value) {
        return emitCStringLiteral(value, false);
    }

    private static String emitJavaCStringLiteral(final String value) {
        return emitCStringLiteral(value, true);
    }

    private static String emitCStringLiteral(final String value, final boolean javaString) {
        final int maxChunkLength = 120;
        final String escaped = escapeCString(value, javaString);
        final int escapedLength = escaped.length();
        final StringBuilder result = new StringBuilder(escapedLength + 16);
        StringBuilder chunk = new StringBuilder(Math.min(escapedLength, maxChunkLength));
        for (int index = 0; index < escapedLength;) {
            final int tokenLength = escapedCStringTokenLength(escaped, escapedLength, index);
            if (!chunk.isEmpty() && chunk.length() + tokenLength > maxChunkLength) {
                appendCStringChunk(result, chunk);
                chunk = new StringBuilder(Math.min(escapedLength - index, maxChunkLength));
            }
            for (int offset = 0; offset < tokenLength; offset++) {
                chunk.append(escaped.charAt(index + offset));
            }
            index += tokenLength;
        }
        appendCStringChunk(result, chunk);
        return result.toString();
    }

    private static int escapedCStringTokenLength(final String escaped, final int escapedLength, final int index) {
        if (escaped.charAt(index) != '\\') {
            return 1;
        }
        if (index + 1 < escapedLength) {
            final char next = escaped.charAt(index + 1);
            if (next >= '0' && next <= '7') {
                return 4;
            }
        }
        return 2;
    }

    private static boolean isHighSurrogate(final char value) {
        return value >= 0xD800 && value <= 0xDBFF;
    }

    private static boolean isLowSurrogate(final char value) {
        return value >= 0xDC00 && value <= 0xDFFF;
    }

    private static void appendCStringChunk(final StringBuilder result, final StringBuilder chunk) {
        if (!result.isEmpty()) {
            result.append(System.lineSeparator()).append("        ");
        }
        result.append('"').append(chunk.toString()).append('"');
    }

    private static void appendEscapedCByte(final StringBuilder result, final int value) {
        switch (value) {
            case '\\':
                result.append('\\').append('\\');
                return;
            case '"':
                result.append('\\').append('"');
                return;
            case '\n':
                result.append('\\').append('n');
                return;
            case '\r':
                result.append('\\').append('r');
                return;
            case '\t':
                result.append('\\').append('t');
                return;
            default:
                if (value < 32 || value > 126) {
                    result.append('\\');
                    appendEscapedOctal(result, value);
                    return;
                }
                result.append((char) value);
        }
    }

    private static void appendEscapedOctal(final StringBuilder result, final int value) {
        result.append((char) ('0' + ((value >> 6) & 7)));
        result.append((char) ('0' + ((value >> 3) & 7)));
        result.append((char) ('0' + (value & 7)));
    }

    private static boolean usesRootedResultCall(final IrExpression expression) {
        if (expression.kind() != IrExpression.Kind.CALL || expression.type() != javan.ir.IrType.OBJECT) {
            return false;
        }
        return GENERATED_OBJECT_CLONE_SYMBOL.equals(expression.value())
            || "javan_plain_object_new".equals(expression.value())
            || "javan_character_to_chars".equals(expression.value())
            || "javan_string_to_char_array".equals(expression.value())
            || "javan_iterator_next".equals(expression.value())
            || "javan_map_entry_set_value".equals(expression.value())
            || "javan_files_read_all_bytes".equals(expression.value())
            || "javan_files_read_string".equals(expression.value())
            || isArrayCopyIntoCall(expression.value())
            || isStringResultIntoCall(expression.value())
            || isSocketStreamResultIntoCall(expression.value())
            || isThreadResultIntoCall(expression.value());
    }

    private static String rootedResultCallSymbol(final IrExpression expression) {
        if (GENERATED_OBJECT_CLONE_SYMBOL.equals(expression.value())) {
            return GENERATED_OBJECT_CLONE_SYMBOL;
        }
        return expression.value() + "_into";
    }

    private static boolean isArrayCopyIntoCall(final String symbol) {
        return switch (symbol) {
            case "javan_arrays_copy_of_object",
                "javan_arrays_copy_of_boolean",
                "javan_arrays_copy_of_int",
                "javan_arrays_copy_of_long",
                "javan_arrays_copy_of_float",
                "javan_arrays_copy_of_double",
                "javan_arrays_copy_of_byte",
                "javan_arrays_copy_of_short",
                "javan_arrays_copy_of_char" -> true;
            default -> false;
        };
    }

    private static boolean isStringResultIntoCall(final String symbol) {
        return switch (symbol) {
            case "javan_path_of",
                "javan_path_resolve_java",
                "javan_path_to_absolute",
                "javan_path_normalize",
                "javan_path_get_parent",
                "javan_path_get_file_name",
                "javan_path_get_name",
                "javan_path_relativize",
                "javan_string_from_chars",
                "javan_string_from_utf8_java",
                "javan_string_from_utf8_charset_java",
                "javan_character_code_point_to_string",
                "javan_string_substring_java",
                "javan_string_substring_range_java",
                "javan_string_substring",
                "javan_string_substring_range",
                "javan_string_trim",
                "javan_string_strip",
                "javan_string_strip_leading",
                "javan_string_strip_trailing",
                "javan_string_replace_char",
                "javan_string_replace_char_java",
                "javan_char_sequence_to_string_java",
                "javan_string_replace_sequence_java",
                "javan_string_concat_java",
                "javan_string_repeat",
                "javan_string_to_lower_case",
                "javan_string_to_lower_case_locale",
                "javan_string_to_upper_case",
                "javan_integer_to_radix",
                "javan_long_to_radix",
                "javan_string_value_of_int",
                "javan_string_value_of_long",
                "javan_string_value_of_float",
                "javan_string_value_of_double",
                "javan_string_value_of_bool",
                "javan_string_value_of_char" -> true;
            default -> false;
        };
    }

    private static boolean isSocketStreamResultIntoCall(final String symbol) {
        return switch (symbol) {
            case "javan_socket_input_stream", "javan_socket_output_stream" -> true;
            default -> false;
        };
    }

    private static boolean isThreadResultIntoCall(final String symbol) {
        return switch (symbol) {
            case "javan_thread_new",
                "javan_thread_new_virtual",
                "javan_virtual_thread_builder_start",
                "javan_virtual_thread_builder_unstarted",
                "javan_virtual_thread_factory_new_thread",
                "javan_virtual_thread_executor_submit",
                "javan_scheduled_thread_pool_executor_schedule",
                "javan_scheduled_thread_pool_executor_schedule_at_fixed_rate",
                "javan_scheduled_thread_pool_executor_schedule_with_fixed_delay" -> true;
            default -> false;
        };
    }

    private static void emitGeneratedObjectCloneHelpers(final IrProgram program, final StringBuilder c) {
        final java.util.Map<String, Integer> typeIds = typeIds(program);
        for (final IrClass classInfo : program.classes()) {
            if (!classInfo.cloneable()) {
                continue;
            }
            emitGeneratedObjectCloneHelper(classInfo, c);
        }

        emitGeneratedObjectCloneDispatch(program, typeIds, c);
    }

    private static void emitGeneratedObjectCloneHelper(final IrClass classInfo, final StringBuilder c) {
        final String classSymbol = classInfo.symbol();
        final String functionSymbol = cloneSymbol(classInfo.jvmName());

        c.append("static void ")
            .append(functionSymbol)
            .append("(void** result, void* value) {")
            .append(System.lineSeparator())
            .append("\tif (result == 0) {")
            .append(System.lineSeparator())
            .append("\t\tjavan_panic(\"invalid object clone result\");")
            .append(System.lineSeparator())
            .append("\t}")
            .append(System.lineSeparator())
            .append("\tstruct ")
            .append(classSymbol)
            .append("* source = (struct ")
            .append(classSymbol)
            .append("*) value;")
            .append(System.lineSeparator())
            .append("\tstruct ")
            .append(classSymbol)
            .append("* copy = (struct ")
            .append(classSymbol)
            .append("*) 0;")
            .append(System.lineSeparator())
            .append("\tvoid** javan_clone_roots[] = {")
            .append(System.lineSeparator())
            .append("\t\t(void**) &source,")
            .append(System.lineSeparator())
            .append("\t\tresult")
            .append(System.lineSeparator())
            .append("\t};")
            .append(System.lineSeparator())
            .append("\tjavan_root_frame_push(javan_clone_roots, 2);")
            .append(System.lineSeparator())
            .append("\tjavan_runtime_lock_enter();")
            .append(System.lineSeparator())
            .append("\t*result = ")
            .append(allocatorSymbol(classInfo.jvmName()))
            .append("();")
            .append(System.lineSeparator())
            .append("\tcopy = (struct ")
            .append(classSymbol)
            .append("*) *result;")
            .append(System.lineSeparator());
        for (final javan.ir.IrField field : classInfo.fields()) {
            emitCloneFieldCopy(field, c);
        }
        c.append("\tjavan_runtime_lock_leave();").append(System.lineSeparator());
        c.append("\tjavan_root_frame_pop(javan_clone_roots);").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitCloneFieldCopy(final javan.ir.IrField field, final StringBuilder c) {
        c.append("\tcopy->")
            .append(field.symbol())
            .append(" = source->")
            .append(field.symbol())
            .append(";")
            .append(System.lineSeparator());
    }

    private static void emitGeneratedObjectCloneDispatch(
        final IrProgram program,
        final java.util.Map<String, Integer> typeIds,
        final StringBuilder c
    ) {
        c.append("JAVAN_PROGRAM_LINKAGE void ")
            .append(GENERATED_OBJECT_CLONE_SYMBOL)
            .append("(void** result, void* value) {")
            .append(System.lineSeparator());
        c.append("\tif (result == 0) {").append(System.lineSeparator());
        c.append("\t\tjavan_panic(\"invalid object clone result\");").append(System.lineSeparator());
        c.append("\t}").append(System.lineSeparator());
        c.append("\tif (value == 0) {").append(System.lineSeparator());
        c.append("\t\tjavan_panic(\"null object clone\");").append(System.lineSeparator());
        c.append("\t}").append(System.lineSeparator());
        c.append("\tstruct javan_object_header* header = (struct javan_object_header*) value;").append(System.lineSeparator());
        c.append("\tif (header->_javan_runtime_state != 0 || header->_javan_runtime_kind != 0) {").append(System.lineSeparator());
        c.append("\t\tjavan_panic(\"runtime-attached object clone is not supported\");").append(System.lineSeparator());
        c.append("\t}").append(System.lineSeparator());
        c.append("\tswitch (header->_javan_type_id) {").append(System.lineSeparator());
        for (final IrClass classInfo : program.classes()) {
            if (!classInfo.cloneable()) {
                continue;
            }
            emitGeneratedObjectCloneDispatchCase(classInfo, typeIds, c);
        }
        c.append("\t\tdefault:").append(System.lineSeparator());
        c.append("\t\t\tjavan_panic(\"CloneNotSupportedException\");").append(System.lineSeparator());
        c.append("\t}").append(System.lineSeparator());
        c.append("}").append(System.lineSeparator()).append(System.lineSeparator());
    }

    private static void emitGeneratedObjectCloneDispatchCase(
        final IrClass classInfo,
        final java.util.Map<String, Integer> typeIds,
        final StringBuilder c
    ) {
        final int typeId = typeIds.get(classInfo.jvmName()).intValue();
        c.append("\t\tcase ").append(typeId).append(":").append(System.lineSeparator());
        c.append("\t\t\t")
            .append(cloneSymbol(classInfo.jvmName()))
            .append("(result, value);")
            .append(System.lineSeparator());
        c.append("\t\t\treturn;")
            .append(System.lineSeparator());
    }

    private static boolean isNonFiniteFloatingLiteral(final String value) {
        return "Infinity".equals(value) || "-Infinity".equals(value) || "NaN".equals(value);
    }

    private static String floatAndDoubleLiteral(final String value) {
        if ("Infinity".equals(value)) {
            return "INFINITY";
        }
        if ("-Infinity".equals(value)) {
            return "-INFINITY";
        }
        if ("NaN".equals(value)) {
            return "NAN";
        }
        return value;
    }

    private record CodegenFeatures(Set<String> calledSymbols, boolean nonFiniteFloatingLiteral) {
        private CodegenFeatures {
            calledSymbols = Set.copyOf(calledSymbols);
        }

        private boolean calls(final String symbol) {
            return calledSymbols.contains(symbol);
        }

        private boolean generatedObjectClone() {
            return calls(GENERATED_OBJECT_CLONE_SYMBOL);
        }

        private boolean classForName() {
            return calls("javan_generated_class_for_name");
        }

        private boolean fieldSetInt() {
            return calls("javan_generated_field_set_int");
        }

        private boolean fieldSetObject() {
            return calls("javan_generated_field_set");
        }

        private boolean fieldSetBoolean() {
            return calls("javan_generated_field_set_boolean");
        }

        private boolean fieldSetByte() {
            return calls("javan_generated_field_set_byte");
        }

        private boolean fieldSetShort() {
            return calls("javan_generated_field_set_short");
        }

        private boolean fieldSetChar() {
            return calls("javan_generated_field_set_char");
        }

        private boolean fieldSetLong() {
            return calls("javan_generated_field_set_long");
        }

        private boolean fieldSetDouble() {
            return calls("javan_generated_field_set_double");
        }

        private boolean fieldSetFloat() {
            return calls("javan_generated_field_set_float");
        }

        private boolean fieldGetInt() {
            return calls("javan_generated_field_get_int");
        }

        private boolean fieldGetObject() {
            return calls("javan_generated_field_get");
        }

        private boolean fieldGetBoolean() {
            return calls("javan_generated_field_get_boolean");
        }

        private boolean fieldGetByte() {
            return calls("javan_generated_field_get_byte");
        }

        private boolean fieldGetShort() {
            return calls("javan_generated_field_get_short");
        }

        private boolean fieldGetChar() {
            return calls("javan_generated_field_get_char");
        }

        private boolean fieldGetLong() {
            return calls("javan_generated_field_get_long");
        }

        private boolean fieldGetDouble() {
            return calls("javan_generated_field_get_double");
        }

        private boolean fieldGetFloat() {
            return calls("javan_generated_field_get_float");
        }

        private boolean declaredFieldMetadata() {
            return calls("javan_generated_class_get_declared_field");
        }

        private boolean declaredFieldsEnumeration() {
            return calls("javan_generated_class_get_declared_fields");
        }

        private boolean declaredMethodMetadata() {
            return calls("javan_generated_class_get_declared_method");
        }

        private boolean publicMethodMetadata() {
            return calls("javan_generated_class_get_method");
        }

        private boolean methodInvocation() {
            return calls(GENERATED_METHOD_INVOKE_SYMBOL);
        }

        private boolean constructorLookup() {
            return calls("javan_generated_class_get_declared_constructor");
        }

        private boolean constructorInvocation() {
            return calls("javan_generated_constructor_invoke");
        }

        private boolean methodMetadata() {
            return declaredMethodMetadata() || publicMethodMetadata() || constructorLookup() || constructorInvocation();
        }

        private boolean classAssignability() {
            return methodInvocation() || constructorInvocation() || fieldGetObject() || fieldGetInt() || fieldGetBoolean() || fieldGetByte() || fieldGetShort() || fieldGetChar() || fieldGetLong() || fieldGetDouble() || fieldGetFloat() || fieldSetObject() || fieldSetInt() || fieldSetBoolean() || fieldSetByte() || fieldSetShort() || fieldSetChar() || fieldSetLong() || fieldSetDouble() || fieldSetFloat() || calls("javan_class_is_instance") || calls("javan_class_is_assignable_from")
                || calls("javan_class_cast") || calls("javan_method_can_access") || calls("javan_record_shape_validate")
                || calls("javan_object_array_set") || calls("javan_system_arraycopy");
        }
    }
}
