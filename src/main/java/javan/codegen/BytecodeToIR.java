package javan.codegen;

import javan.analysis.CallGraph;
import javan.analysis.ClassInitializationGraph;
import javan.analysis.CaughtThrowableRethrowAnalysis;
import javan.analysis.CMethodSymbols;
import javan.analysis.EntryPoint;
import javan.analysis.FunctionValueFlow;
import javan.analysis.InstantiatedTypeAnalysis;
import javan.analysis.RecordMapKeySupport;
import javan.analysis.ThrowableReturnAnalysis;
import javan.build.NativeInteropConfig;
import javan.classfile.ClassFile;
import javan.classfile.DynamicRef;
import javan.classfile.CodeAttribute;
import javan.classfile.FieldRef;
import javan.classfile.FieldInfo;
import javan.classfile.Instruction;
import javan.classfile.MethodInfo;
import javan.classfile.MethodRef;
import javan.classfile.RecordObjectMethodsCall;
import javan.classfile.ServiceProvider;
import javan.compat.BytecodeSupport;
import javan.compat.ExactMethodSupport;
import javan.compat.JdkCallSupport;
import javan.ir.IrDispatch;
import javan.ir.IrDispatchTarget;
import javan.ir.IrFunction;
import javan.ir.IrMaterializedLambdaTarget;
import javan.ir.IrExpression;
import javan.ir.IrInstruction;
import javan.ir.IrLocal;
import javan.ir.IrMethodMetadata;
import javan.ir.IrParameter;
import javan.ir.IrProgram;
import javan.ir.IrReflectedClass;
import javan.ir.IrSourceLocation;
import javan.ir.IrType;
import javan.util.Strings2;
import javan.verify.Diagnostic;
import javan.verify.DiagnosticException;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Lowers the initial supported bytecode subset to javan IR.
 */
public final class BytecodeToIR {
    static final String OBJECT_STRING_DISPATCH = "javan_dispatch_string_value_of_object";
    static final String DEFAULT_OBJECT_STRING = "javan_default_object_string";
    static final String DEFAULT_OBJECT_HASH_DISPATCH = "javan_dispatch_default_object_hash";
    static final String COLLECTION_EQUALS_DISPATCH = "javan_dispatch_collection_equals";
    static final String UNAVAILABLE_COLLECTION_EQUALS = "javan_unavailable_collection_equals";
    static final String UNAVAILABLE_MAP_EQUALS = "javan_unavailable_map_equals";
    static final String UNAVAILABLE_MAP_HASH = "javan_unavailable_map_hash";
    static final String MAP_CUSTOM_EQUALS_DISPATCH = "javan_dispatch_map_custom_equals";
    static final String MAP_CUSTOM_HASH_DISPATCH = "javan_dispatch_map_custom_hash";
    static final String MAP_RECORD_EQUALS_DISPATCH = "javan_dispatch_map_record_equals";
    static final String MAP_RECORD_HASH_DISPATCH = "javan_dispatch_map_record_hash";
    static final int TYPE_JAVA_LANG_INTEGER = -1001;
    static final int TYPE_JAVA_LANG_LONG = -1002;
    static final int TYPE_JAVA_LANG_FLOAT = -1003;
    static final int TYPE_JAVA_LANG_DOUBLE = -1004;
    static final int TYPE_JAVA_LANG_BOOLEAN = -1005;
    static final int TYPE_JAVA_LANG_BYTE = -1015;
    static final int TYPE_JAVA_LANG_SHORT = -1016;
    static final int TYPE_JAVA_LANG_CHARACTER = -1014;
    static final int TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_INTEGER = -1019;
    static final int TYPE_JAVA_UTIL_CONCURRENT_ATOMIC_LONG = -1020;
    static final int CLASS_EXACT_STRING = -2001;
    static final int CLASS_EXACT_OBJECT = -2002;
    static final int CLASS_EXACT_CLASS = -2003;
    static final int CLASS_EXACT_CLASS_LOADER = -2004;
    static final int CLASS_EXACT_ARRAY_LIST = -2005;
    static final int CLASS_EXACT_HASH_MAP = -2006;
    static final int CLASS_EXACT_PRIMITIVE_BOOLEAN = -2007;
    static final int CLASS_EXACT_PRIMITIVE_BYTE = -2008;
    static final int CLASS_EXACT_PRIMITIVE_SHORT = -2009;
    static final int CLASS_EXACT_PRIMITIVE_CHAR = -2010;
    static final int CLASS_EXACT_PRIMITIVE_INT = -2011;
    static final int CLASS_EXACT_PRIMITIVE_LONG = -2012;
    static final int CLASS_EXACT_PRIMITIVE_FLOAT = -2013;
    static final int CLASS_EXACT_PRIMITIVE_DOUBLE = -2014;
    static final int CLASS_EXACT_PRIMITIVE_VOID = -2015;
    static final int CLASS_EXACT_NUMBER = -2016;

    /**
     * Lowers reachable methods to IR.
     *
     * @param classes parsed classes
     * @param callGraph reachable call graph
     * @return lowered IR program
     */
    public IrProgram lower(final Map<String, ClassFile> classes, final CallGraph callGraph) {
        return lower(classes, callGraph, SourceLineIndex.empty(), NativeInteropConfig.empty());
    }

    /**
     * Lowers reachable methods to IR with source-line lookup for diagnostics.
     *
     * @param classes parsed classes
     * @param callGraph reachable call graph
     * @param sourceLines source-line index
     * @return lowered IR program
     */
    public IrProgram lower(
        final Map<String, ClassFile> classes,
        final CallGraph callGraph,
        final SourceLineIndex sourceLines
    ) {
        return lower(classes, callGraph, sourceLines, NativeInteropConfig.empty());
    }

    /**
     * Lowers reachable methods to IR with source-line lookup and declared native imports.
     *
     * @param classes parsed classes
     * @param callGraph reachable call graph
     * @param sourceLines source-line index
     * @param nativeInterop declared native imports
     * @return lowered IR program
     */
    public IrProgram lower(
        final Map<String, ClassFile> classes,
        final CallGraph callGraph,
        final SourceLineIndex sourceLines,
        final NativeInteropConfig nativeInterop
    ) {
        final List<EntryPoint> reachableMethods = BytecodeToIRMetadataSupport.sortedEntryPoints(callGraph.reachableMethods());
        return lower(
            classes,
            callGraph,
            sourceLines,
            nativeInterop,
            ClassInitializationGraph.analyze(classes, reachableMethods)
        );
    }

    /**
     * Lowers reachable methods using the class-initialization model produced by {@code check}.
     *
     * @param classes parsed classes
     * @param callGraph reachable call graph
     * @param sourceLines source-line index
     * @param nativeInterop declared native imports
     * @param classInitialization checked runtime initialization model
     * @return lowered IR program
     */
    public IrProgram lower(
        final Map<String, ClassFile> classes,
        final CallGraph callGraph,
        final SourceLineIndex sourceLines,
        final NativeInteropConfig nativeInterop,
        final ClassInitializationGraph.Result classInitialization
    ) {
        final List<EntryPoint> reachableMethods = BytecodeToIRMetadataSupport.sortedEntryPoints(
            callGraph.reachableMethods()
        );
        final BytecodeToIRMetadataSupport.ReflectionClasses reflection =
            BytecodeToIRMetadataSupport.reflectionClasses(classes, reachableMethods);
        return lower(
            classes, callGraph, sourceLines, nativeInterop, classInitialization, reflection, Map.of(), Map.of()
        );
    }

    /**
     * Lowers a build and reads finite platform class metadata needed by reachable reflection calls.
     *
     * @param classes parsed project classes
     * @param callGraph reachable call graph
     * @param sourceLines source-line index
     * @param nativeInterop declared native imports
     * @param classInitialization checked runtime initialization model
     * @param outputDirectory build output used for finite platform metadata
     * @return lowered IR program
     * @throws IOException when referenced platform class metadata cannot be read
     * @throws InterruptedException when platform metadata extraction is interrupted
     */
    public IrProgram lower(
        final Map<String, ClassFile> classes,
        final CallGraph callGraph,
        final SourceLineIndex sourceLines,
        final NativeInteropConfig nativeInterop,
        final ClassInitializationGraph.Result classInitialization,
        final Path outputDirectory
    ) throws IOException, InterruptedException {
        final List<EntryPoint> reachableMethods = BytecodeToIRMetadataSupport.sortedEntryPoints(
            callGraph.reachableMethods()
        );
        final BytecodeToIRMetadataSupport.ReflectionClasses reflection =
            BytecodeToIRMetadataSupport.reflectionClasses(classes, reachableMethods);
        return lower(
            classes,
            callGraph,
            sourceLines,
            nativeInterop,
            classInitialization,
            reflection,
            BytecodeToIRMetadataSupport.loadExternalReflectionClasses(classes, reflection, outputDirectory),
            Map.of()
        );
    }

    /** Lowers a build with validated closed-world service providers. */
    public IrProgram lower(
        final Map<String, ClassFile> classes,
        final CallGraph callGraph,
        final SourceLineIndex sourceLines,
        final NativeInteropConfig nativeInterop,
        final ClassInitializationGraph.Result classInitialization,
        final Path outputDirectory,
        final Map<String, List<ServiceProvider>> serviceProviders
    ) throws IOException, InterruptedException {
        final List<EntryPoint> reachableMethods = BytecodeToIRMetadataSupport.sortedEntryPoints(callGraph.reachableMethods());
        final BytecodeToIRMetadataSupport.ReflectionClasses reflection =
            BytecodeToIRMetadataSupport.reflectionClasses(classes, reachableMethods);
        return lower(classes, callGraph, sourceLines, nativeInterop, classInitialization, reflection,
            BytecodeToIRMetadataSupport.loadExternalReflectionClasses(classes, reflection, outputDirectory),
            serviceProviders);
    }

    private IrProgram lower(
        final Map<String, ClassFile> classes,
        final CallGraph callGraph,
        final SourceLineIndex sourceLines,
        final NativeInteropConfig nativeInterop,
        final ClassInitializationGraph.Result classInitialization,
        final BytecodeToIRMetadataSupport.ReflectionClasses reflection,
        final Map<String, ClassFile> externalReflectionClasses,
        final Map<String, List<ServiceProvider>> serviceProviders
    ) {
        final List<IrFunction> functions = new ArrayList<>();
        final Map<String, IrDispatch> dispatches = new LinkedHashMap<>();
        final List<EntryPoint> reachableMethods = BytecodeToIRMetadataSupport.sortedEntryPoints(callGraph.reachableMethods());
        final List<IrMaterializedLambdaTarget> materializedLambdaTargets =
            BytecodeToIRDynamicSupport.functionOrNullTargets(classes, reachableMethods);
        final Map<String, Integer> functionOrNullTargetIds =
            BytecodeToIRDynamicSupport.functionOrNullTargetIds(classes, reachableMethods);
        final Map<String, BytecodeToIRInvokeSupport.MaterializedLambdaDispatchKind> materializedLambdaMethods =
            BytecodeToIRDynamicSupport.materializedLambdaMethods(classes, reachableMethods);
        final FunctionValueFlow.Result functionValueFlow = callGraph.functionValueFlow().complete()
            ? callGraph.functionValueFlow()
            : FunctionValueFlow.analyze(classes, reachableMethods, nativeInterop.nativeEntryPoints());
        final List<EntryPoint> runnableThreadTargets = BytecodeToIRThreadSupport.runnableThreadTargets(classes, reachableMethods);
        final List<EntryPoint> httpServerHandlerTargets = BytecodeToIRThreadSupport.httpServerHandlerTargets(classes, reachableMethods);
        final Map<String, List<String>> transportedThrowableTypes =
            transportedThrowableTypes(classes, callGraph, reachableMethods, materializedLambdaTargets);
        if (!runnableThreadTargets.isEmpty()) {
            final MethodRef runnableRun = BytecodeToIRThreadSupport.runnableRunMethodRef();
            final String dispatchSymbol = dispatchSymbol(runnableRun);
            dispatches.putIfAbsent(
                dispatchSymbol,
                BytecodeToIRDynamicSupport.dispatch(
                    dispatchSymbol,
                    MethodDescriptor.parse(runnableRun.descriptor()),
                    runnableThreadTargets
                )
            );
        }
        if (!httpServerHandlerTargets.isEmpty()) {
            final MethodRef httpHandlerHandle = BytecodeToIRThreadSupport.httpHandlerHandleMethodRef();
            final String dispatchSymbol = dispatchSymbol(httpHandlerHandle);
            dispatches.putIfAbsent(
                dispatchSymbol,
                BytecodeToIRDynamicSupport.dispatch(
                    dispatchSymbol,
                    MethodDescriptor.parse(httpHandlerHandle.descriptor()),
                    httpServerHandlerTargets
                )
            );
        }
        if (usesStringValueOfObject(classes, reachableMethods)) {
            final MethodRef toString = new MethodRef("java/lang/Object", "toString", "()Ljava/lang/String;");
            final Set<String> reachable = new LinkedHashSet<>();
            for (final EntryPoint reachableMethod : reachableMethods) reachable.add(reachableMethod.display());
            final List<EntryPoint> targets = new ArrayList<>();
            for (final EntryPoint receiver : virtualTargets(classes, toString, callGraph.instantiatedTypes())) {
                final Optional<EntryPoint> implementation = lowerableResolvedVirtualTarget(classes, receiver.className(), toString);
                if (implementation.isPresent() && reachable.contains(implementation.orElseThrow().display())) targets.add(receiver);
            }
            final IrDispatch objectString = BytecodeToIRDynamicSupport.dispatch(
                classes, OBJECT_STRING_DISPATCH, MethodDescriptor.parse(toString.descriptor()), targets);
            final List<IrDispatchTarget> objectTargets = new ArrayList<>(objectString.targets());
            final MethodRef hashCode = new MethodRef("java/lang/Object", "hashCode", "()I");
            final List<EntryPoint> hashTargets = new ArrayList<>();
            for (final EntryPoint receiver : virtualTargets(classes, hashCode, callGraph.instantiatedTypes())) {
                final Optional<EntryPoint> implementation = lowerableResolvedVirtualTarget(classes, receiver.className(), hashCode);
                if (implementation.isPresent() && reachable.contains(implementation.orElseThrow().display())) hashTargets.add(receiver);
            }
            for (final ClassFile candidate : dispatchCandidates(classes, callGraph.instantiatedTypes())) {
                if (candidate.isInterface() || !javan.analysis.ReachabilityAnalyzer.inheritsObjectDefaultToString(classes, candidate.name())) continue;
                final Optional<EntryPoint> hash = resolvedVirtualTarget(classes, candidate.name(), hashCode);
                if (hash.isEmpty() || reachable.contains(hash.orElseThrow().display())) {
                    objectTargets.add(new IrDispatchTarget(candidate.name(), DEFAULT_OBJECT_STRING));
                }
            }
            dispatches.putIfAbsent(OBJECT_STRING_DISPATCH,
                new IrDispatch(objectString.symbol(), objectString.returnType(), objectString.parameters(), List.copyOf(objectTargets)));
            dispatches.putIfAbsent(DEFAULT_OBJECT_HASH_DISPATCH, BytecodeToIRDynamicSupport.dispatch(
                classes, DEFAULT_OBJECT_HASH_DISPATCH, MethodDescriptor.parse(hashCode.descriptor()), hashTargets));
        }
        if (usesCollectionEqualitySearch(classes, reachableMethods)) {
            final MethodRef equals = new MethodRef("java/lang/Object", "equals", "(Ljava/lang/Object;)Z");
            final Set<String> reachable = new LinkedHashSet<>();
            for (final EntryPoint method : reachableMethods) {
                reachable.add(method.display());
            }
            final List<EntryPoint> targets = new ArrayList<>();
            final List<IrDispatchTarget> unavailable = new ArrayList<>();
            final boolean setAddition = usesSetEqualityAddition(classes, reachableMethods);
            for (final EntryPoint receiver : virtualTargets(classes, equals, callGraph.instantiatedTypes())) {
                final Optional<EntryPoint> implementation = lowerableResolvedVirtualTarget(classes, receiver.className(), equals);
                if (implementation.isPresent() && reachable.contains(implementation.orElseThrow().display())) {
                    targets.add(receiver);
                } else if (setAddition && implementation.isPresent()) {
                    unavailable.add(new IrDispatchTarget(receiver.className(), UNAVAILABLE_COLLECTION_EQUALS));
                }
            }
            if (!targets.isEmpty() || !unavailable.isEmpty()) {
                final IrDispatch dispatch = BytecodeToIRDynamicSupport.dispatch(
                    classes, COLLECTION_EQUALS_DISPATCH, MethodDescriptor.parse(equals.descriptor()), targets);
                final List<IrDispatchTarget> allTargets = new ArrayList<>(dispatch.targets());
                allTargets.addAll(unavailable);
                dispatches.putIfAbsent(COLLECTION_EQUALS_DISPATCH,
                    new IrDispatch(dispatch.symbol(), dispatch.returnType(), dispatch.parameters(), List.copyOf(allTargets)));
            }
        }
        if (usesMapRecordKeys(classes, reachableMethods)) {
            final Set<String> reachable = new LinkedHashSet<>();
            for (final EntryPoint method : reachableMethods) reachable.add(method.display());
            final List<EntryPoint> equalsTargets = new ArrayList<>();
            final List<EntryPoint> hashTargets = new ArrayList<>();
            for (final InstantiatedTypeAnalysis.Fact fact : callGraph.instantiatedTypes().facts()) {
                final ClassFile owner = classes.get(fact.type());
                if (owner == null || !RecordMapKeySupport.isSafe(owner)) continue;
                final EntryPoint equality = new EntryPoint(owner.name(), "equals", "(Ljava/lang/Object;)Z");
                final EntryPoint hash = new EntryPoint(owner.name(), "hashCode", "()I");
                if (reachable.contains(equality.display()) && reachable.contains(hash.display())) {
                    equalsTargets.add(equality);
                    hashTargets.add(hash);
                }
            }
            final Set<String> safeOwners = new LinkedHashSet<>();
            for (final EntryPoint target : equalsTargets) safeOwners.add(target.className());
            final MethodRef customEquals = new MethodRef("java/lang/Object", "equals", "(Ljava/lang/Object;)Z");
            final MethodRef customHash = new MethodRef("java/lang/Object", "hashCode", "()I");
            final List<EntryPoint> customEqualsTargets = new ArrayList<>();
            final List<EntryPoint> customHashTargets = new ArrayList<>();
            final List<IrDispatchTarget> unavailableEquals = new ArrayList<>();
            final List<IrDispatchTarget> unavailableHash = new ArrayList<>();
            for (final EntryPoint receiver : virtualTargets(classes, customEquals, callGraph.instantiatedTypes())) {
                if (safeOwners.contains(receiver.className())) continue;
                final Optional<EntryPoint> implementation = lowerableResolvedVirtualTarget(classes, receiver.className(), customEquals);
                if (implementation.isPresent() && reachable.contains(implementation.orElseThrow().display())) {
                    customEqualsTargets.add(receiver);
                } else if (implementation.isPresent()) {
                    unavailableEquals.add(new IrDispatchTarget(receiver.className(), UNAVAILABLE_MAP_EQUALS));
                }
            }
            for (final EntryPoint receiver : virtualTargets(classes, customHash, callGraph.instantiatedTypes())) {
                if (safeOwners.contains(receiver.className())) continue;
                final Optional<EntryPoint> implementation = lowerableResolvedVirtualTarget(classes, receiver.className(), customHash);
                if (implementation.isPresent() && reachable.contains(implementation.orElseThrow().display())) {
                    customHashTargets.add(receiver);
                } else if (implementation.isPresent()) {
                    unavailableHash.add(new IrDispatchTarget(receiver.className(), UNAVAILABLE_MAP_HASH));
                }
            }
            for (final ClassFile candidate : dispatchCandidates(classes, callGraph.instantiatedTypes())) {
                if (candidate.isInterface() || safeOwners.contains(candidate.name())) continue;
                if (resolvedVirtualTarget(classes, candidate.name(), customEquals).isPresent()
                    && lowerableResolvedVirtualTarget(classes, candidate.name(), customEquals).isEmpty()) {
                    unavailableEquals.add(new IrDispatchTarget(candidate.name(), UNAVAILABLE_MAP_EQUALS));
                }
                if (resolvedVirtualTarget(classes, candidate.name(), customHash).isPresent()
                    && lowerableResolvedVirtualTarget(classes, candidate.name(), customHash).isEmpty()) {
                    unavailableHash.add(new IrDispatchTarget(candidate.name(), UNAVAILABLE_MAP_HASH));
                }
            }
            if (!customEqualsTargets.isEmpty() || !unavailableEquals.isEmpty()) {
                final IrDispatch dispatch = BytecodeToIRDynamicSupport.dispatch(
                    classes, MAP_CUSTOM_EQUALS_DISPATCH, MethodDescriptor.parse(customEquals.descriptor()), customEqualsTargets);
                final List<IrDispatchTarget> targets = new ArrayList<>(dispatch.targets());
                targets.addAll(unavailableEquals);
                dispatches.putIfAbsent(MAP_CUSTOM_EQUALS_DISPATCH,
                    new IrDispatch(dispatch.symbol(), dispatch.returnType(), dispatch.parameters(), List.copyOf(targets)));
            }
            if (!customHashTargets.isEmpty() || !unavailableHash.isEmpty()) {
                final IrDispatch dispatch = BytecodeToIRDynamicSupport.dispatch(
                    classes, MAP_CUSTOM_HASH_DISPATCH, MethodDescriptor.parse(customHash.descriptor()), customHashTargets);
                final List<IrDispatchTarget> targets = new ArrayList<>(dispatch.targets());
                targets.addAll(unavailableHash);
                dispatches.putIfAbsent(MAP_CUSTOM_HASH_DISPATCH,
                    new IrDispatch(dispatch.symbol(), dispatch.returnType(), dispatch.parameters(), List.copyOf(targets)));
            }
            if (!equalsTargets.isEmpty()) {
                dispatches.putIfAbsent(MAP_RECORD_EQUALS_DISPATCH, BytecodeToIRDynamicSupport.dispatch(
                    classes, MAP_RECORD_EQUALS_DISPATCH, MethodDescriptor.parse("(Ljava/lang/Object;)Z"), equalsTargets));
                dispatches.putIfAbsent(MAP_RECORD_HASH_DISPATCH, BytecodeToIRDynamicSupport.dispatch(
                    classes, MAP_RECORD_HASH_DISPATCH, MethodDescriptor.parse("()I"), hashTargets));
            }
        }
        for (final EntryPoint reachable : reachableMethods) {
            if (configuredNativeLeaf(classes, reachable, nativeInterop)) {
                continue;
            }
            functions.add(lowerFunction(
                classes,
                reachable,
                dispatches,
                functionOrNullTargetIds,
                materializedLambdaMethods,
                functionValueFlow,
                transportedThrowableTypes,
                callGraph.instantiatedTypes(),
                classInitialization,
                sourceLines
            ));
        }
        final List<javan.ir.IrClass> loweredClasses = BytecodeToIRMetadataSupport.lowerReachableClasses(
            classes,
            callGraph,
            classInitialization
        );
        final List<IrReflectedClass> reflectedClasses =
            BytecodeToIRMetadataSupport.reflectedClasses(
                classes, loweredClasses, reflection, externalReflectionClasses, reachableMethods
            );
        if (usesMethodInvocation(classes, reachableMethods)) {
            addReflectiveInvocationDispatches(classes, reflectedClasses, callGraph.instantiatedTypes(), dispatches);
        }
        final IrDispatch collectionEquals = dispatches.remove(COLLECTION_EQUALS_DISPATCH);
        if (collectionEquals != null) {
            dispatches.put(COLLECTION_EQUALS_DISPATCH, collectionEquals);
        }
        return new IrProgram(
            loweredClasses,
            List.copyOf(functions),
            List.copyOf(dispatches.values()),
            symbol(callGraph.entryPoint()),
            List.copyOf(materializedLambdaTargets),
            classInitialization.dependencies(),
            enumDispatchConstants(classes),
            BytecodeToIRMetadataSupport.retainedTypeIds(classes, loweredClasses),
            reflectedClasses,
            applicationServiceUses(classes),
            serviceProviders
        );
    }

    private static List<String> applicationServiceUses(final Map<String, ClassFile> classes) {
        final ClassFile module = classes.get("module-info");
        return module == null || !module.application() ? List.of() : module.serviceUses();
    }

    private static void addReflectiveInvocationDispatches(
        final Map<String, ClassFile> classes,
        final List<IrReflectedClass> reflectedClasses,
        final InstantiatedTypeAnalysis.Result instantiatedTypes,
        final Map<String, IrDispatch> dispatches
    ) {
        final Set<IrMethodMetadata> methods = new LinkedHashSet<>();
        for (final IrReflectedClass reflectedClass : reflectedClasses) {
            methods.addAll(reflectedClass.declaredMethods());
            methods.addAll(reflectedClass.publicMethods());
        }
        for (final IrMethodMetadata method : methods) {
            final ClassFile owner = classes.get(method.declaringJvmName());
            if (owner == null || (method.modifiers() & 0x0008) != 0) {
                continue;
            }
            final String descriptor = methodDescriptor(method);
            final MethodRef reference = new MethodRef(method.declaringJvmName(), method.name(), descriptor);
            final List<EntryPoint> targets = owner.isInterface()
                ? interfaceTargets(classes, reference, instantiatedTypes)
                : virtualTargets(classes, reference, instantiatedTypes);
            if (!targets.isEmpty()) {
                final String symbol = dispatchSymbol(reference);
                dispatches.putIfAbsent(
                    symbol,
                    BytecodeToIRDynamicSupport.dispatch(
                        classes, symbol, MethodDescriptor.parse(descriptor), targets
                    )
                );
            }
        }
    }

    private static boolean usesStringValueOfObject(final Map<String, ClassFile> classes, final List<EntryPoint> reachableMethods) {
        for (final EntryPoint entry : reachableMethods) {
            final ClassFile owner = classes.get(entry.className());
            final Optional<MethodInfo> method = owner == null ? Optional.empty() : owner.method(entry.methodName(), entry.descriptor());
            if (method.isEmpty() || method.orElseThrow().code().isEmpty()) continue;
            for (final Instruction instruction : method.orElseThrow().code().orElseThrow().instructions()) {
                if (instruction.methodRef().isPresent() && JdkCallSupport.isObjectStringConversion(instruction.methodRef().orElseThrow())) return true;
                if (instruction.dynamicRef().isPresent()) {
                    final Optional<RecordObjectMethodsCall> record =
                        RecordObjectMethodsCall.resolveToString(owner, method.orElseThrow(), instruction.dynamicRef().orElseThrow());
                    if (record.isPresent()) {
                        for (final RecordObjectMethodsCall.Component component : record.orElseThrow().components()) {
                            if (RecordObjectMethodsCall.stringReferencePlan(classes, component.shape()).isPresent()) return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean usesCollectionEqualitySearch(
        final Map<String, ClassFile> classes,
        final List<EntryPoint> reachableMethods
    ) {
        for (final EntryPoint entry : reachableMethods) {
            final ClassFile owner = classes.get(entry.className());
            final Optional<MethodInfo> method = owner == null
                ? Optional.empty() : owner.method(entry.methodName(), entry.descriptor());
            if (method.isEmpty() || method.orElseThrow().code().isEmpty()) {
                continue;
            }
            for (final Instruction instruction : method.orElseThrow().code().orElseThrow().instructions()) {
                if (instruction.methodRef().isPresent()
                    && (JdkCallSupport.isCollectionEqualitySearch(instruction.methodRef().orElseThrow())
                        || JdkCallSupport.isCollectionContainsAll(instruction.methodRef().orElseThrow())
                        || JdkCallSupport.isCollectionFilterAll(instruction.methodRef().orElseThrow()))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean usesSetEqualityAddition(final Map<String, ClassFile> classes, final List<EntryPoint> reachableMethods) {
        for (final EntryPoint entry : reachableMethods) {
            final ClassFile owner = classes.get(entry.className());
            final Optional<MethodInfo> method = owner == null ? Optional.empty() : owner.method(entry.methodName(), entry.descriptor());
            if (method.isEmpty() || method.orElseThrow().code().isEmpty()) continue;
            for (final Instruction instruction : method.orElseThrow().code().orElseThrow().instructions()) {
                if (instruction.methodRef().isPresent()) {
                    final MethodRef target = instruction.methodRef().orElseThrow();
                    if (JdkCallSupport.isCollectionObjectAddition(target) && JdkCallSupport.isCollectionEqualitySearch(target)) return true;
                }
            }
        }
        return false;
    }

    private static boolean usesMapRecordKeys(final Map<String, ClassFile> classes, final List<EntryPoint> reachableMethods) {
        for (final EntryPoint entry : reachableMethods) {
            final ClassFile owner = classes.get(entry.className());
            final Optional<MethodInfo> method = owner == null ? Optional.empty() : owner.method(entry.methodName(), entry.descriptor());
            if (method.isEmpty() || method.orElseThrow().code().isEmpty()) continue;
            for (final Instruction instruction : method.orElseThrow().code().orElseThrow().instructions()) {
                if (instruction.methodRef().isPresent()) {
                    final MethodRef target = instruction.methodRef().orElseThrow();
                    if (JdkCallSupport.isMapKeyOperation(target) || JdkCallSupport.isPotentialMapKeyViewSearch(target)
                        || JdkCallSupport.isMapMultiEntryFactory(target) || JdkCallSupport.isMapEntryArrayFactory(target)
                        || JdkCallSupport.isMapCopyOf(target)) return true;
                }
            }
        }
        return false;
    }

    private static boolean usesMethodInvocation(
        final Map<String, ClassFile> classes,
        final List<EntryPoint> reachableMethods
    ) {
        for (final EntryPoint entryPoint : reachableMethods) {
            final ClassFile owner = classes.get(entryPoint.className());
            final Optional<MethodInfo> method = owner == null
                ? Optional.empty()
                : owner.method(entryPoint.methodName(), entryPoint.descriptor());
            if (method.isEmpty() || method.orElseThrow().code().isEmpty()) {
                continue;
            }
            for (final Instruction instruction : method.orElseThrow().code().orElseThrow().instructions()) {
                if (instruction.methodRef().isEmpty()) {
                    continue;
                }
                final MethodRef target = instruction.methodRef().orElseThrow();
                if ("java/lang/reflect/Method".equals(target.owner())
                    && "invoke".equals(target.name())
                    && "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;".equals(target.descriptor())) {
                    return true;
                }
            }
        }
        return false;
    }

    static String methodDescriptor(final IrMethodMetadata method) {
        final StringBuilder descriptor = new StringBuilder("(");
        for (final String parameter : method.parameterDescriptors()) {
            descriptor.append(parameter);
        }
        return descriptor.append(')').append(method.returnDescriptor()).toString();
    }

    private static boolean configuredNativeLeaf(
        final Map<String, ClassFile> classes,
        final EntryPoint entryPoint,
        final NativeInteropConfig nativeInterop
    ) {
        if (nativeInterop.importBinding(entryPoint).isEmpty()) {
            return false;
        }
        final ClassFile classFile = classes.get(entryPoint.className());
        if (classFile == null) {
            return false;
        }
        final Optional<MethodInfo> resolved = classFile.method(entryPoint.methodName(), entryPoint.descriptor());
        if (resolved.isEmpty()) {
            return false;
        }
        final MethodInfo method = resolved.orElseThrow();
        return method.isNative() && method.isStatic() && method.code().isEmpty();
    }

    private static Map<String, List<String>> transportedThrowableTypes(
        final Map<String, ClassFile> classes,
        final CallGraph callGraph,
        final List<EntryPoint> reachableMethods,
        final List<IrMaterializedLambdaTarget> materializedLambdaTargets
    ) {
        final Map<EntryPoint, Set<String>> typesByMethod = new LinkedHashMap<>();
        for (final EntryPoint entryPoint : reachableMethods) {
            final ClassFile classFile = classes.get(entryPoint.className());
            final MethodInfo method = classFile.method(entryPoint.methodName(), entryPoint.descriptor()).orElseThrow();
            typesByMethod.put(entryPoint, directEscapingThrowableTypes(classes, method));
        }
        final Map<String, EntryPoint> entryPointsBySymbol = new HashMap<>();
        for (final EntryPoint entryPoint : reachableMethods) {
            entryPointsBySymbol.put(symbol(entryPoint), entryPoint);
        }
        final Map<EntryPoint, List<EntryPoint>> calleesByCaller = callCalleesByCaller(callGraph);
        boolean changed;
        do {
            changed = false;
            for (final EntryPoint caller : reachableMethods) {
                final ClassFile classFile = classes.get(caller.className());
                final MethodInfo method = classFile.method(caller.methodName(), caller.descriptor()).orElseThrow();
                if (method.code().isEmpty()) {
                    continue;
                }
                final Set<String> callerTypes = typesByMethod.get(caller);
                for (final Instruction instruction : method.code().orElseThrow().instructions()) {
                    if (instruction.methodRef().isEmpty()) {
                        if (instruction.dynamicRef().isPresent()
                            && RecordObjectMethodsCall.resolveToString(classFile, method, instruction.dynamicRef().orElseThrow()).isPresent()) {
                            for (final EntryPoint callee : calleesByCaller.getOrDefault(caller, List.of())) {
                                for (final String throwableType : typesByMethod.getOrDefault(callee, Set.of())) {
                                    if (!caughtBy(classes, method, instruction.offset(), throwableType) && callerTypes.add(throwableType)) {
                                        changed = true;
                                    }
                                }
                            }
                        }
                        continue;
                    }
                    final MethodRef calledMethod = instruction.methodRef().orElseThrow();
                    for (final EntryPoint callee : calleesByCaller.getOrDefault(caller, List.of())) {
                        final boolean directCall = calledMethod.name().equals(callee.methodName())
                            && calledMethod.descriptor().equals(callee.descriptor());
                        final boolean charSequenceConversion = "java/lang/String".equals(calledMethod.owner())
                            && (("contains".equals(calledMethod.name()) && "(Ljava/lang/CharSequence;)Z".equals(calledMethod.descriptor()))
                                || ("replace".equals(calledMethod.name())
                                    && "(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Ljava/lang/String;".equals(calledMethod.descriptor())))
                            && "toString".equals(callee.methodName())
                            && "()Ljava/lang/String;".equals(callee.descriptor());
                        final boolean objectStringConversion = JdkCallSupport.isObjectStringConversion(calledMethod)
                            && ("toString".equals(callee.methodName()) && "()Ljava/lang/String;".equals(callee.descriptor())
                                || "hashCode".equals(callee.methodName()) && "()I".equals(callee.descriptor()));
                        final boolean collectionEquality = (JdkCallSupport.isCollectionEqualitySearch(calledMethod)
                            || JdkCallSupport.isCollectionContainsAll(calledMethod)
                            || JdkCallSupport.isCollectionFilterAll(calledMethod)
                            || JdkCallSupport.isMapKeyOperation(calledMethod) || JdkCallSupport.isMapMultiEntryFactory(calledMethod)
                            || JdkCallSupport.isMapPutAll(calledMethod) || JdkCallSupport.isMapCopyOf(calledMethod)
                            || JdkCallSupport.isMapEntryArrayFactory(calledMethod))
                            && "equals".equals(callee.methodName())
                            && "(Ljava/lang/Object;)Z".equals(callee.descriptor())
                            || (JdkCallSupport.isMapKeyOperation(calledMethod) || JdkCallSupport.isPotentialMapKeyViewSearch(calledMethod)
                                || JdkCallSupport.isMapMultiEntryFactory(calledMethod)
                                || JdkCallSupport.isMapPutAll(calledMethod) || JdkCallSupport.isMapCopyOf(calledMethod)
                                || JdkCallSupport.isMapEntryArrayFactory(calledMethod))
                            && "hashCode".equals(callee.methodName())
                            && "()I".equals(callee.descriptor());
                        if (!directCall && !charSequenceConversion && !objectStringConversion && !collectionEquality) {
                            continue;
                        }
                        for (final String throwableType : typesByMethod.getOrDefault(callee, Set.of())) {
                            if (!caughtBy(classes, method, instruction.offset(), throwableType) && callerTypes.add(throwableType)) {
                                changed = true;
                            }
                        }
                    }
                    for (final IrMaterializedLambdaTarget target : materializedLambdaTargets) {
                        if (!matchesMaterializedLambdaCall(calledMethod, target)) {
                            continue;
                        }
                        final EntryPoint implementation = entryPointsBySymbol.get(target.functionSymbol());
                        if (implementation == null) {
                            continue;
                        }
                        for (final String throwableType : typesByMethod.getOrDefault(implementation, Set.of())) {
                            if (!caughtBy(classes, method, instruction.offset(), throwableType)
                                && callerTypes.add(throwableType)) {
                                changed = true;
                            }
                        }
                    }
                }
            }
        } while (changed);
        final Map<String, List<String>> result = new LinkedHashMap<>();
        result.put(UNAVAILABLE_COLLECTION_EQUALS, List.of("java/lang/UnsupportedOperationException"));
        result.put(UNAVAILABLE_MAP_EQUALS, List.of("java/lang/UnsupportedOperationException"));
        result.put(UNAVAILABLE_MAP_HASH, List.of("java/lang/UnsupportedOperationException"));
        for (final EntryPoint entryPoint : reachableMethods) {
            result.put(symbol(entryPoint), orderedThrowableTypes(typesByMethod.get(entryPoint)));
        }
        final Map<String, Set<String>> materializedTypes = new LinkedHashMap<>();
        for (final IrMaterializedLambdaTarget target : materializedLambdaTargets) {
            final String applySymbol = materializedLambdaApplySymbol(target);
            if (applySymbol.isEmpty()) {
                continue;
            }
            Set<String> applyTypes = materializedTypes.get(applySymbol);
            if (applyTypes == null) {
                applyTypes = new LinkedHashSet<>();
                materializedTypes.put(applySymbol, applyTypes);
            }
            applyTypes.addAll(result.getOrDefault(target.functionSymbol(), List.of()));
        }
        for (final Map.Entry<String, Set<String>> entry : materializedTypes.entrySet()) {
            result.put(entry.getKey(), orderedThrowableTypes(entry.getValue()));
        }
        result.put("javan_map_initialize_capacity_java", List.of("java/lang/IllegalArgumentException"));
        result.put("javan_map_initialize_capacity_with_load_factor", List.of("java/lang/IllegalArgumentException"));
        result.put("javan_map_initialize_capacity_with_load_factor_and_concurrency", List.of("java/lang/IllegalArgumentException"));
        result.put("javan_int_divide_pending", BytecodeSupport.signedIntegerDivisionThrowableTypes());
        result.put("javan_int_remainder_pending", BytecodeSupport.signedIntegerDivisionThrowableTypes());
        result.put("javan_long_divide_pending", BytecodeSupport.signedIntegerDivisionThrowableTypes());
        result.put("javan_long_remainder_pending", BytecodeSupport.signedIntegerDivisionThrowableTypes());
        result.put("javan_list_contains_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/Collection", "contains", "(Ljava/lang/Object;)Z"
        )));
        result.put("javan_list_contains_all_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/Collection", "containsAll", "(Ljava/util/Collection;)Z"
        )));
        result.put("javan_set_equals", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/Set", "equals", "(Ljava/lang/Object;)Z"
        )));
        result.put("javan_iterator_next", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/Iterator", "next", "()Ljava/lang/Object;"
        )));
        result.put("javan_map_entry_set_value", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/Map$Entry", "setValue", "(Ljava/lang/Object;)Ljava/lang/Object;"
        )));
        result.put("javan_list_iterator_remove", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/Iterator", "remove", "()V"
        )));
        result.put("javan_atomic_integer_add_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/concurrent/atomic/AtomicInteger", "addAndGet", "(I)I"
        )));
        result.put("javan_atomic_long_add_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/concurrent/atomic/AtomicLong", "addAndGet", "(J)J"
        )));
        result.put("javan_exact_enum_lookup", List.of("java/lang/Error"));
        result.put(
            "javan_generated_method_invoke",
            JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
                "java/lang/reflect/Method",
                "invoke",
                "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;"
            ))
        );
        result.put(
            "javan_generated_constructor_invoke",
            JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
                "java/lang/reflect/Constructor", "newInstance", "([Ljava/lang/Object;)Ljava/lang/Object;"
            ))
        );
        result.put(
            "javan_generated_class_get_declared_constructor",
            JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
                "java/lang/Class", "getDeclaredConstructor", "([Ljava/lang/Class;)Ljava/lang/reflect/Constructor;"
            ))
        );
        result.put(
            "javan_optional_or_else_throw",
            JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
                "java/util/Optional",
                "orElseThrow",
                "()Ljava/lang/Object;"
            ))
        );
        result.put("javan_character_code_point_to_string", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "toString", "(I)Ljava/lang/String;"
        )));
        result.put("javan_character_array_code_point_at", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "codePointAt", "([CI)I"
        )));
        result.put("javan_character_array_code_point_before", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "codePointBefore", "([CI)I"
        )));
        result.put("javan_character_array_code_point_at_limit", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "codePointAt", "([CII)I"
        )));
        result.put("javan_character_array_code_point_before_start", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "codePointBefore", "([CII)I"
        )));
        result.put("javan_character_array_code_point_count", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "codePointCount", "([CII)I"
        )));
        result.put("javan_character_array_offset_by_code_points", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "offsetByCodePoints", "([CIIII)I"
        )));
        result.put("javan_character_to_chars", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "toChars", "(I)[C"
        )));
        result.put("javan_character_write_chars", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/Character", "toChars", "(I[CI)I"
        )));
        result.put("javan_string_char_at_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "charAt", "(I)C"
        )));
        result.put("javan_string_length_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "length", "()I"
        )));
        result.put("javan_string_get_chars", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "getChars", "(II[CI)V"
        )));
        result.put("javan_string_hash_code_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "hashCode", "()I"
        )));
        result.put("javan_string_is_empty", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "isEmpty", "()Z"
        )));
        result.put("javan_string_is_blank_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "isBlank", "()Z"
        )));
        result.put("javan_string_search_code_point_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "indexOf", "(I)I"
        )));
        result.put("javan_string_search_string_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "indexOf", "(Ljava/lang/String;)I"
        )));
        result.put("javan_string_index_of_code_point_range", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "indexOf", "(III)I"
        )));
        result.put("javan_string_index_of_string_range", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "indexOf", "(Ljava/lang/String;II)I"
        )));
        result.put("javan_string_substring_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "substring", "(I)Ljava/lang/String;"
        )));
        result.put("javan_string_substring_range_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "substring", "(II)Ljava/lang/String;"
        )));
        result.put("javan_string_starts_with_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "startsWith", "(Ljava/lang/String;)Z"
        )));
        result.put("javan_string_ends_with_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "endsWith", "(Ljava/lang/String;)Z"
        )));
        result.put("javan_string_region_matches_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "regionMatches", "(ILjava/lang/String;II)Z"
        )));
        result.put("javan_string_equals_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "equals", "(Ljava/lang/Object;)Z"
        )));
        result.put("javan_string_contains_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "contains", "(Ljava/lang/CharSequence;)Z"
        )));
        result.put("javan_string_replace_sequence_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "replace", "(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Ljava/lang/String;"
        )));
        result.put("javan_secure_random_next_int_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/random/RandomGenerator", "nextInt", "()I"
        )));
        result.put("javan_secure_random_next_int_bound_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/random/RandomGenerator", "nextInt", "(I)I"
        )));
        result.put("javan_secure_random_next_bytes_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/random/RandomGenerator", "nextBytes", "([B)V"
        )));
        result.put("javan_secure_random_next_long_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/util/random/RandomGenerator", "nextLong", "()J"
        )));
        result.put("javan_charset_name_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/nio/charset/Charset", "name", "()Ljava/lang/String;"
        )));
        result.put("javan_string_from_utf8_charset_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "<init>", "([BIILjava/nio/charset/Charset;)V"
        )));
        result.put("javan_string_from_utf8_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "<init>", "([BII)V"
        )));
        result.put("javan_string_replace_char_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "replace", "(CC)Ljava/lang/String;"
        )));
        result.put("javan_string_concat_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "concat", "(Ljava/lang/String;)Ljava/lang/String;"
        )));
        result.put("javan_string_to_char_array", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "toCharArray", "()[C"
        )));
        result.put("javan_string_repeat", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "repeat", "(I)Ljava/lang/String;"
        )));
        result.put("javan_string_code_point_at", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "codePointAt", "(I)I"
        )));
        result.put("javan_string_code_point_before", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "codePointBefore", "(I)I"
        )));
        result.put("javan_string_code_point_count", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "codePointCount", "(II)I"
        )));
        result.put("javan_string_offset_by_code_points", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/lang/String", "offsetByCodePoints", "(II)I"
        )));
        result.put("javan_path_of", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/nio/file/Path", "of", "(Ljava/lang/String;[Ljava/lang/String;)Ljava/nio/file/Path;"
        )));
        result.put("javan_path_resolve_java", JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
            "java/nio/file/Path", "resolve", "(Ljava/lang/String;)Ljava/nio/file/Path;"
        )));
        addTransportedFilesCall(result, "javan_files_create_directories", "createDirectories",
            "(Ljava/nio/file/Path;[Ljava/nio/file/attribute/FileAttribute;)Ljava/nio/file/Path;");
        addTransportedFilesCall(result, "javan_files_copy", "copy",
            "(Ljava/nio/file/Path;Ljava/nio/file/Path;[Ljava/nio/file/CopyOption;)Ljava/nio/file/Path;");
        addTransportedFilesCall(result, "javan_files_read_string", "readString",
            "(Ljava/nio/file/Path;)Ljava/lang/String;");
        addTransportedFilesCall(result, "javan_files_write_string", "writeString",
            "(Ljava/nio/file/Path;Ljava/lang/CharSequence;[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;");
        addTransportedFilesCall(result, "javan_files_write_bytes", "write",
            "(Ljava/nio/file/Path;[B[Ljava/nio/file/OpenOption;)Ljava/nio/file/Path;");
        addTransportedFilesCall(result, "javan_files_read_all_bytes", "readAllBytes",
            "(Ljava/nio/file/Path;)[B");
        addTransportedFilesCall(result, "javan_files_delete_if_exists", "deleteIfExists",
            "(Ljava/nio/file/Path;)Z");
        addTransportedFilesCall(result, "javan_files_size", "size", "(Ljava/nio/file/Path;)J");
        addTransportedFilesCall(result, "javan_files_get_last_modified_time", "getLastModifiedTime",
            "(Ljava/nio/file/Path;[Ljava/nio/file/LinkOption;)Ljava/nio/file/attribute/FileTime;");
        addTransportedFilesCall(result, "javan_files_new_directory_stream", "newDirectoryStream",
            "(Ljava/nio/file/Path;)Ljava/nio/file/DirectoryStream;");
        return Map.copyOf(result);
    }

    private static void addTransportedFilesCall(
        final Map<String, List<String>> result,
        final String symbol,
        final String name,
        final String descriptor
    ) {
        result.put(
            symbol,
            JdkCallSupport.transportedPlatformThrowableTypes(new MethodRef(
                "java/nio/file/Files",
                name,
                descriptor
            ))
        );
    }

    private static Map<EntryPoint, List<EntryPoint>> callCalleesByCaller(final CallGraph callGraph) {
        final Map<EntryPoint, List<EntryPoint>> result = new HashMap<>();
        for (final javan.analysis.CallEdge edge : callGraph.callEdges()) {
            if (edge.kind() != javan.analysis.CallEdge.Kind.CALL) {
                continue;
            }
            List<EntryPoint> callees = result.get(edge.caller());
            if (callees == null) {
                callees = new ArrayList<>();
                result.put(edge.caller(), callees);
            }
            callees.add(edge.callee());
        }
        return result;
    }

    private static boolean matchesMaterializedLambdaCall(
        final MethodRef calledMethod,
        final IrMaterializedLambdaTarget target
    ) {
        return calledMethod.owner().equals(target.interfaceOwner())
            && calledMethod.name().equals(target.interfaceMethodName())
            && calledMethod.descriptor().equals(target.interfaceMethodDescriptor());
    }

    private static String materializedLambdaApplySymbol(final IrMaterializedLambdaTarget target) {
        final List<IrType> parameters =
            MethodDescriptor.parse(target.interfaceMethodDescriptor()).parameterTypes();
        if (target.voidResult()) {
            if (parameters.size() == 1) {
                return BytecodeToIRInvokeSupport.MATERIALIZED_LAMBDA_VOID_APPLY_SYMBOL;
            }
            if (parameters.size() == 2) {
                return BytecodeToIRInvokeSupport.MATERIALIZED_LAMBDA_VOID2_APPLY_SYMBOL;
            }
            return "";
        }
        if (target.booleanResult()) {
            if (parameters.size() == 1) {
                return BytecodeToIRInvokeSupport.MATERIALIZED_LAMBDA_BOOLEAN_APPLY_SYMBOL;
            }
            return "";
        }
        if ("java/util/function/Supplier".equals(target.interfaceOwner())
            && "get".equals(target.interfaceMethodName())
            && "()Ljava/lang/Object;".equals(target.interfaceMethodDescriptor())) {
            return BytecodeToIRInvokeSupport.MATERIALIZED_LAMBDA_SUPPLIER_APPLY_SYMBOL;
        }
        if (parameters.size() == 1 && parameters.getFirst() == IrType.OBJECT) {
            return BytecodeToIRInvokeSupport.MATERIALIZED_LAMBDA_OBJECT_APPLY_SYMBOL;
        }
        if (parameters.size() == 1 && parameters.getFirst() == IrType.LONG) {
            return BytecodeToIRInvokeSupport.MATERIALIZED_LAMBDA_LONG_OBJECT_APPLY_SYMBOL;
        }
        if (parameters.size() == 2) {
            return BytecodeToIRInvokeSupport.MATERIALIZED_LAMBDA_OBJECT2_APPLY_SYMBOL;
        }
        return "";
    }

    private static List<String> orderedThrowableTypes(final Set<String> throwableTypes) {
        final List<String> result = new ArrayList<>();
        if (throwableTypes.contains("java/lang/Throwable")) {
            result.add("java/lang/Throwable");
        }
        for (final JdkCallSupport.PlatformThrowableParent parent : JdkCallSupport.platformThrowableParents()) {
            if (throwableTypes.contains(parent.type())) {
                result.add(parent.type());
            }
        }
        for (final String throwableType : throwableTypes) {
            if (!result.contains(throwableType)) {
                result.add(throwableType);
            }
        }
        return List.copyOf(result);
    }

    private static Set<String> directEscapingThrowableTypes(
        final Map<String, ClassFile> classes,
        final MethodInfo method
    ) {
        if (method.code().isEmpty()) {
            return new LinkedHashSet<>();
        }
        final CodeAttribute code = method.code().orElseThrow();
        final Set<String> allocatedTypes = new LinkedHashSet<>();
        final Set<String> result = new LinkedHashSet<>();
        result.addAll(finallyReplacementThrowableTypes(classes, code));
        final Set<String> throwableParameters = applicationThrowableParameters(classes, method);
        for (final Instruction instruction : code.instructions()) {
            final Optional<String> initializationTarget = ClassInitializationGraph.triggerTarget(classes, instruction);
            if (initializationTarget.isPresent() && classes.containsKey(initializationTarget.orElseThrow())) {
                for (final String type : List.of("java/lang/Error", "java/lang/ExceptionInInitializerError",
                    "java/lang/NoClassDefFoundError")) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (BytecodeSupport.isArrayAllocation(instruction.opcode())
                && !caughtBy(classes, method, instruction.offset(), "java/lang/NegativeArraySizeException")) {
                result.add("java/lang/NegativeArraySizeException");
            }
            if (instruction.opcode() == 192
                && instruction.className().isPresent()
                && JdkCallSupport.isThrowingRuntimeCheckcastTarget(
                    classes,
                    instruction.className().orElseThrow()
                )
                && !caughtBy(classes, method, instruction.offset(), "java/lang/ClassCastException")) {
                result.add("java/lang/ClassCastException");
            }
            if (instruction.opcode() == 50) {
                for (final String type : BytecodeSupport.objectArrayLoadThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (instruction.opcode() == 46) {
                for (final String type : BytecodeSupport.intArrayLoadThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (instruction.opcode() == 47) {
                for (final String type : BytecodeSupport.longArrayLoadThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (instruction.opcode() == 48 || instruction.opcode() == 49) {
                for (final String type : BytecodeSupport.floatingArrayLoadThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (instruction.opcode() >= 51 && instruction.opcode() <= 53) {
                for (final String type : BytecodeSupport.narrowArrayLoadThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (instruction.opcode() == 190) {
                for (final String type : BytecodeSupport.arrayLengthThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (instruction.opcode() == 83) {
                for (final String type : BytecodeSupport.objectArrayStoreThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (BytecodeSupport.isTypedPrimitiveArrayStore(instruction.opcode())) {
                for (final String type : BytecodeSupport.primitiveArrayStoreThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (BytecodeSupport.isSignedIntegerDivisionOrRemainder(instruction.opcode())) {
                for (final String type : BytecodeSupport.signedIntegerDivisionThrowableTypes()) {
                    if (!caughtBy(classes, method, instruction.offset(), type)) {
                        result.add(type);
                    }
                }
            }
            if (instruction.methodRef().isPresent()) {
                for (final String throwableType : JdkCallSupport.transportedPlatformThrowableTypes(
                    instruction.methodRef().orElseThrow()
                )) {
                    if (!caughtBy(classes, method, instruction.offset(), throwableType)) {
                        result.add(throwableType);
                    }
                }
            }
            if (instruction.opcode() == 187
                && instruction.className().isPresent()
                && isThrowable(classes, instruction.className().orElseThrow())) {
                allocatedTypes.add(instruction.className().orElseThrow());
                continue;
            }
            if (instruction.opcode() != 191) {
                continue;
            }
            allocatedTypes.addAll(throwableParameters);
            if (!allocatedTypes.isEmpty()) {
                if (!caughtBy(classes, method, instruction.offset(), "java/lang/NullPointerException")) {
                    result.add("java/lang/NullPointerException");
                }
                for (final String throwableType : allocatedTypes) {
                    if (!caughtBy(classes, method, instruction.offset(), throwableType)) {
                        result.add(throwableType);
                    }
                }
                allocatedTypes.clear();
            }
        }
        return result;
    }

    private static Set<String> finallyReplacementThrowableTypes(
        final Map<String, ClassFile> classes,
        final CodeAttribute code
    ) {
        final Set<String> result = new LinkedHashSet<>();
        final List<Instruction> instructions = code.instructions();
        for (final javan.classfile.CodeException handler : code.exceptionTable()) {
            if (handler.catchType().isPresent()) {
                continue;
            }
            final Optional<CaughtThrowableRethrowAnalysis.FinallyFlow> flow =
                CaughtThrowableRethrowAnalysis.analyzeFinally(code, handler);
            if (flow.isEmpty()) {
                continue;
            }
            for (final CaughtThrowableRethrowAnalysis.ReplacementThrow replacement : flow.orElseThrow().replacements()) {
                result.add(replacement.throwableType());
            }
            for (final int local : flow.orElseThrow().replacementLocals()) {
                final Optional<String> type = code.objectLocalTypeAt(handler.handlerPc(), local);
                if (type.isPresent() && isThrowable(classes, type.orElseThrow())) {
                    result.add(type.orElseThrow());
                }
            }
            if (!flow.orElseThrow().replacementLocals().isEmpty()) {
                result.addAll(throwableValueTypesBefore(classes, instructions, handler.handlerPc()));
            }
            for (final int throwOffset : flow.orElseThrow().replacementValueOffsets()) {
                final Optional<String> type = directThrowableValueType(classes, instructions, throwOffset);
                if (type.isPresent()) {
                    result.add(type.orElseThrow());
                }
            }
        }
        return result;
    }

    private static Set<String> throwableValueTypesBefore(
        final Map<String, ClassFile> classes,
        final List<Instruction> instructions,
        final int endOffset
    ) {
        final Set<String> result = new LinkedHashSet<>();
        for (final Instruction instruction : instructions) {
            if (instruction.offset() >= endOffset) {
                break;
            }
            if (instruction.className().isPresent()
                && isThrowable(classes, instruction.className().orElseThrow())) {
                result.add(instruction.className().orElseThrow());
            }
            if (instruction.fieldRef().isPresent()) {
                final Optional<String> fieldType = throwableTypeFromDescriptor(
                    classes,
                    instruction.fieldRef().orElseThrow().descriptor()
                );
                if (fieldType.isPresent()) {
                    result.add(fieldType.orElseThrow());
                }
            }
            if (instruction.methodRef().isPresent()) {
                final Optional<ThrowableReturnAnalysis.Result> returned = ThrowableReturnAnalysis.analyze(
                    classes,
                    instruction.methodRef().orElseThrow(),
                    instruction.opcode() == 183 || instruction.opcode() == 184
                );
                if (returned.isPresent()) {
                    result.addAll(returned.orElseThrow().possibleTypes());
                }
            }
        }
        return Collections.unmodifiableSet(result);
    }

    private static Optional<String> directThrowableValueType(
        final Map<String, ClassFile> classes,
        final List<Instruction> instructions,
        final int throwOffset
    ) {
        for (int index = 1; index < instructions.size(); index++) {
            if (instructions.get(index).offset() != throwOffset) {
                continue;
            }
            final Instruction source = instructions.get(index - 1);
            if (source.fieldRef().isPresent()) {
                return throwableTypeFromDescriptor(classes, source.fieldRef().orElseThrow().descriptor());
            }
            if (source.methodRef().isPresent()) {
                final String descriptor = source.methodRef().orElseThrow().descriptor();
                return throwableTypeFromDescriptor(classes, descriptor.substring(descriptor.indexOf(')') + 1));
            }
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static Set<String> applicationThrowableParameters(
        final Map<String, ClassFile> classes,
        final MethodInfo method
    ) {
        final Set<String> result = new LinkedHashSet<>();
        for (final String candidate : method.referencedParameterTypes()) {
            if (isThrowable(classes, candidate)) {
                result.add(candidate);
            }
        }
        return result;
    }

    private static boolean caughtBy(
        final Map<String, ClassFile> classes,
        final MethodInfo method,
        final int offset,
        final String throwableType
    ) {
        if (method.code().isEmpty()) {
            return false;
        }
        for (final javan.classfile.CodeException handler : method.code().orElseThrow().exceptionTable()) {
            if (offset < handler.startPc() || offset >= handler.endPc()) {
                continue;
            }
            if (handler.catchType().isEmpty()
                || isAssignableThrowable(classes, throwableType, handler.catchType().orElseThrow())) {
                return !BytecodeToIRControlFlowSupport.handlerMayThrow(
                    method.code().orElseThrow(),
                    handler
                );
            }
        }
        return false;
    }

    static boolean isThrowable(final Map<String, ClassFile> classes, final String candidate) {
        return JdkCallSupport.isPlatformThrowable(candidate)
            || (classes.containsKey(candidate)
                && isAssignableThrowable(classes, candidate, "java/lang/Throwable"));
    }

    static Optional<String> throwableTypeFromDescriptor(
        final Map<String, ClassFile> classes,
        final String descriptor
    ) {
        if (descriptor.length() < 3 || descriptor.charAt(0) != 'L' || descriptor.charAt(descriptor.length() - 1) != ';') {
            return Optional.empty();
        }
        final String candidate = descriptor.substring(1, descriptor.length() - 1);
        return isThrowable(classes, candidate) ? Optional.of(candidate) : Optional.empty();
    }

    static Optional<ThrowableValue> throwableValueFromDescriptor(
        final Map<String, ClassFile> classes,
        final String descriptor
    ) {
        final Optional<String> type = throwableTypeFromDescriptor(classes, descriptor);
        return type.isEmpty()
            ? Optional.empty()
            : Optional.of(ThrowableValue.exact(type.orElseThrow(), classes.containsKey(type.orElseThrow())));
    }

    static Optional<ThrowableValue> throwableValueFromMethod(
        final Map<String, ClassFile> classes,
        final MethodRef methodRef,
        final boolean staticallyBound
    ) {
        final Optional<ThrowableReturnAnalysis.Result> result =
            ThrowableReturnAnalysis.analyze(classes, methodRef, staticallyBound);
        return result.isEmpty()
            ? Optional.empty()
            : Optional.of(new ThrowableValue(
                result.orElseThrow().upperBound(),
                result.orElseThrow().possibleTypes(),
                result.orElseThrow().generatedObject(),
                0
            ));
    }

    private static void bindThrowableParameters(
        final Map<String, ClassFile> classes,
        final ClassFile classFile,
        final MethodInfo method,
        final MethodDescriptor descriptor,
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes
    ) {
        int slot = 0;
        if (!method.isStatic()) {
            if (isThrowable(classes, classFile.name())) {
                objectLocalThrowableTypes.put(slot, ThrowableValue.exact(classFile.name(), true));
            }
            slot++;
        }
        final List<String> parameterDescriptors = BytecodeToIRDynamicSupport.parameterDescriptors(method.descriptor())
            .orElseThrow();
        for (int index = 0; index < descriptor.parameterTypes().size(); index++) {
            final String parameterDescriptor = parameterDescriptors.get(index);
            final Optional<String> throwableType = throwableTypeFromDescriptor(classes, parameterDescriptor);
            if (throwableType.isPresent()) {
                final String type = throwableType.orElseThrow();
                objectLocalThrowableTypes.put(slot, ThrowableValue.exact(type, classes.containsKey(type)));
            } else {
                final Optional<ThrowableValue> elementType = throwableArrayElementFromDescriptor(
                    classes, parameterDescriptor
                );
                if (elementType.isPresent()) {
                    objectLocalThrowableTypes.put(slot, elementType.orElseThrow());
                }
            }
            slot += descriptor.parameterTypes().get(index).slotWidth();
        }
    }

    private static Optional<ThrowableValue> throwableArrayElementFromDescriptor(
        final Map<String, ClassFile> classes,
        final String descriptor
    ) {
        int index = 0;
        while (index < descriptor.length() && descriptor.charAt(index) == '[') index++;
        if (index >= descriptor.length() || descriptor.charAt(index) != 'L'
            || descriptor.charAt(descriptor.length() - 1) != ';') {
            return Optional.empty();
        }
        final String candidate = descriptor.substring(index + 1, descriptor.length() - 1);
        return isThrowable(classes, candidate)
            ? Optional.of(ThrowableValue.arrayElements(candidate, classes.containsKey(candidate), index))
            : Optional.empty();
    }

    static boolean isAssignableThrowable(
        final Map<String, ClassFile> classes,
        final String candidate,
        final String expected
    ) {
        String current = candidate;
        final Set<String> visited = new LinkedHashSet<>();
        while (current != null && !current.isEmpty() && visited.add(current)) {
            if (JdkCallSupport.isPlatformThrowableAssignable(current, expected)
                || current.equals(expected)) {
                return true;
            }
            final ClassFile classFile = classes.get(current);
            if (classFile == null) {
                return false;
            }
            current = classFile.superName();
        }
        return false;
    }

    private static Map<String, String> enumDispatchConstants(final Map<String, ClassFile> classes) {
        final Map<String, String> result = new LinkedHashMap<>();
        for (final ClassFile enumClass : classes.values()) {
            if (!enumClass.isEnum()) {
                continue;
            }
            final Optional<MethodInfo> initializer = enumClass.method("<clinit>", "()V");
            if (initializer.isEmpty() || initializer.orElseThrow().code().isEmpty()) {
                continue;
            }
            String allocatedClass = "";
            for (final Instruction instruction : initializer.orElseThrow().code().orElseThrow().instructions()) {
                if (instruction.opcode() == 187 && instruction.className().isPresent()) {
                    allocatedClass = instruction.className().orElseThrow();
                }
                if (instruction.opcode() == 179 && instruction.fieldRef().isPresent()) {
                    final FieldRef field = instruction.fieldRef().orElseThrow();
                    if (enumClass.name().equals(field.owner()) && !allocatedClass.isEmpty()) {
                        result.put(allocatedClass, field.name());
                    }
                    allocatedClass = "";
                }
            }
        }
        return Map.copyOf(result);
    }

    static IrFunction lowerFunction(
        final Map<String, ClassFile> classes,
        final EntryPoint entryPoint,
        final Map<String, IrDispatch> dispatches,
        final Map<String, Integer> functionOrNullTargetIds,
        final Map<String, BytecodeToIRInvokeSupport.MaterializedLambdaDispatchKind> materializedLambdaMethods,
        final FunctionValueFlow.Result functionValueFlow,
        final Map<String, List<String>> transportedThrowableTypes,
        final InstantiatedTypeAnalysis.Result instantiatedTypes,
        final ClassInitializationGraph.Result classInitialization,
        final SourceLineIndex sourceLines
    ) {
        final ClassFile classFile = classes.get(entryPoint.className());
        final MethodInfo method = classFile.method(entryPoint.methodName(), entryPoint.descriptor()).orElseThrow();
        final MethodDescriptor descriptor = MethodDescriptor.parse(method.descriptor());
        final List<IrParameter> parameters = BytecodeToIRMetadataSupport.parameters(method, descriptor);
        if (ExactMethodSupport.isExactCatchNullEnumLookupMethod(classFile, method)) {
            return lowerExactCatchNullEnumLookupFunction(entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactCatchNullFunctionOrNullApplyMethod(classFile, method)) {
            return lowerExactCatchNullFunctionOrNullApplyFunction(entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactTemporalOfLoopFallbackMethod(classFile, method)) {
            return lowerExactTemporalOfFunction(entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactTemporalStringBridgeMethod(classFile, method)) {
            return lowerExactTemporalStringBridgeFunction(classFile, method, entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactCalendarOfEpochMillisMethod(classFile, method)) {
            return lowerExactCalendarOfEpochMillisFunction(entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactCalendarOfDateMethod(classFile, method)) {
            return lowerExactCalendarOfDateFunction(entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactCalendarOfLocalTimeMethod(classFile, method)) {
            return lowerExactCalendarOfLocalTimeFunction(entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactThrowableStringOfMethod(classFile, method)) {
            return lowerExactThrowableStringOfFunction(entryPoint, descriptor, parameters);
        }
        if (ExactMethodSupport.isExactUnsupportedTemporalConversionLambdaMethod(classFile, method)) {
            return lowerExactUnsupportedTemporalConversionLambdaFunction(entryPoint, descriptor, parameters);
        }
        final List<IrInstruction> instructions = new ArrayList<>();
        final List<StackValue> stack = new ArrayList<>();
        final Map<Integer, IrExpression> locals = new HashMap<>();
        final Map<Integer, StackKind> objectLocalKinds = new HashMap<>();
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes = new HashMap<>();
        final Map<Integer, DynamicLambda> objectLocalLambdas = new HashMap<>();
        final Map<Integer, IrLocal> localDeclarations = new LinkedHashMap<>();
        final Map<Integer, StackValue> pendingExceptionHandlerStacks = new HashMap<>();
        final CodeAttribute code = method.code().orElseThrow();
        final List<Instruction> bytecode = code.instructions();
        final int enumBootstrapEndOffset = enumBootstrapEndOffset(classFile, method, bytecode);
        final int lastMaterializingDuplicateOffset = lastMaterializingDuplicateOffset(bytecode);
        final List<Integer> ignoredHandlerOffsets = ignoredEnumSwitchMapHandlerOffsets(classes, classFile, method, code);
        final List<Integer> handlerOffsets = exceptionHandlerOffsets(code);
        final List<Integer> branchTargets = branchTargets(code);
        final List<Integer> skippedOffsets = new ArrayList<>();
        final List<Integer> replacementLabelOffsets = new ArrayList<>();
        BytecodeToIRMetadataSupport.bindParameters(method, descriptor, parameters, locals);
        bindThrowableParameters(classes, classFile, method, descriptor, objectLocalThrowableTypes);
        for (int index = 0; index < bytecode.size(); index++) {
            final Instruction instruction = bytecode.get(index);
            if (instruction.offset() <= enumBootstrapEndOffset) {
                continue;
            }
            final StackValue pendingException = containsInt(handlerOffsets, instruction.offset())
                ? pendingExceptionHandlerStacks.get(instruction.offset())
                : null;
            if (containsInt(branchTargets, instruction.offset())
                && !containsInt(replacementLabelOffsets, instruction.offset())) {
                instructions.add(IrInstruction.label(label(instruction.offset())));
            }
            if (containsInt(handlerOffsets, instruction.offset())) {
                if (containsInt(ignoredHandlerOffsets, instruction.offset())) {
                    if (pendingException != null) {
                        BytecodeToIRControlFlowSupport.clearStack(stack);
                        instructions.add(IrInstruction.callStaticVoid("javan_pending_clear"));
                    }
                } else if (pendingException != null) {
                    BytecodeToIRControlFlowSupport.clearStack(stack);
                    stack.add(materializePendingHandlerException(pendingException, instructions, localDeclarations));
                } else if (stack.isEmpty()) {
                    stack.add(StackValue.caughtThrowable(IrExpression.objectNull()));
                }
            }
            if (shouldSkipOffset(ignoredHandlerOffsets, skippedOffsets, instruction.offset())) {
                continue;
            }
            final int instructionStart = instructions.size();
            final Optional<IrSourceLocation> sourceLocation = BytecodeToIRControlFlowSupport.generatedStatementSourceLocation(
                classFile,
                method,
                instruction,
                sourceLines
            );
            final int branchOperands = instruction.opcode() >= 159 && instruction.opcode() <= 166 ? 2
                : BytecodeToIRControlFlowSupport.isConditionalBranch(instruction.opcode())
                    || instruction.opcode() == 170 || instruction.opcode() == 171 ? 1 : 0;
            if (branchOperands > 0 && stack.size() > branchOperands
                && containsNontrivialDeferredValue(stack, stack.size() - branchOperands)) {
                snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
            }
            if (BytecodeToIRControlFlowSupport.lowerBooleanBranchMerge(
                bytecode, index, instructions, stack, localDeclarations, skippedOffsets, replacementLabelOffsets
            )) {
                BytecodeToIRControlFlowSupport.annotateNewInstructions(instructions, instructionStart, sourceLocation);
                continue;
            }
            if (BytecodeToIRControlFlowSupport.lowerBranchValueSelection(
                classes,
                classFile,
                method,
                bytecode,
                index,
                instructions,
                stack,
                locals,
                objectLocalKinds,
                objectLocalThrowableTypes,
                objectLocalLambdas,
                localDeclarations,
                dispatches,
                transportedThrowableTypes,
                functionOrNullTargetIds,
                materializedLambdaMethods,
                functionValueFlow,
                pendingExceptionHandlerStacks,
                sourceLines,
                skippedOffsets,
                replacementLabelOffsets
            )) {
                appendPendingExceptionTransport(
                    classes,
                    method,
                    instruction,
                    instructions,
                    instructionStart,
                    dispatches,
                    transportedThrowableTypes,
                    pendingExceptionHandlerStacks
                );
                BytecodeToIRControlFlowSupport.annotateNewInstructions(instructions, instructionStart, sourceLocation);
                continue;
            }
            if (BytecodeToIRControlFlowSupport.lowerSwitchValueSelection(
                classes,
                classFile,
                method,
                bytecode,
                index,
                instructions,
                stack,
                locals,
                objectLocalKinds,
                objectLocalThrowableTypes,
                objectLocalLambdas,
                localDeclarations,
                dispatches,
                transportedThrowableTypes,
                functionOrNullTargetIds,
                materializedLambdaMethods,
                functionValueFlow,
                pendingExceptionHandlerStacks,
                sourceLines,
                skippedOffsets,
                replacementLabelOffsets
            )) {
                appendPendingExceptionTransport(
                    classes,
                    method,
                    instruction,
                    instructions,
                    instructionStart,
                    dispatches,
                    transportedThrowableTypes,
                    pendingExceptionHandlerStacks
                );
                BytecodeToIRControlFlowSupport.annotateNewInstructions(instructions, instructionStart, sourceLocation);
                continue;
            }
            lowerInstruction(
                classes,
                classFile,
                method,
                instruction,
                instructions,
                stack,
                pendingExceptionHandlerStacks,
                locals,
                objectLocalKinds,
                objectLocalThrowableTypes,
                objectLocalLambdas,
                localDeclarations,
                dispatches,
                functionOrNullTargetIds,
                materializedLambdaMethods,
                functionValueFlow,
                instantiatedTypes,
                classInitialization,
                sourceLines,
                lastMaterializingDuplicateOffset
            );
            if (instruction.methodRef().isPresent()) {
                final MethodRef reference = instruction.methodRef().orElseThrow();
                if ((JdkCallSupport.isAtomicIntegerAdd(reference) || JdkCallSupport.isAtomicLongAdd(reference)
                    || "java/lang/String".equals(reference.owner())
                        && ("(I)C".equals(reference.descriptor()) || "(I)I".equals(reference.descriptor())
                            || "(II)I".equals(reference.descriptor())
                            || ("indexOf".equals(reference.name()) && ("(III)I".equals(reference.descriptor())
                                || "(Ljava/lang/String;II)I".equals(reference.descriptor())))
                            || ("contains".equals(reference.name()) && "(Ljava/lang/CharSequence;)Z".equals(reference.descriptor()))
                            || ("replace".equals(reference.name())
                                && "(Ljava/lang/CharSequence;Ljava/lang/CharSequence;)Ljava/lang/String;".equals(reference.descriptor()))
                            || ("equals".equals(reference.name()) && "(Ljava/lang/Object;)Z".equals(reference.descriptor()))
                            || (("startsWith".equals(reference.name()) || "endsWith".equals(reference.name()))
                                && ("(Ljava/lang/String;)Z".equals(reference.descriptor())
                                    || "(Ljava/lang/String;I)Z".equals(reference.descriptor())))
                            || (("indexOf".equals(reference.name()) || "lastIndexOf".equals(reference.name()))
                                && ("(Ljava/lang/String;)I".equals(reference.descriptor())
                                    || "(Ljava/lang/String;I)I".equals(reference.descriptor())))
                            || "toCharArray".equals(reference.name()) && "()[C".equals(reference.descriptor())
                            || "repeat".equals(reference.name()) && "(I)Ljava/lang/String;".equals(reference.descriptor())
                            || ("length".equals(reference.name()) || "hashCode".equals(reference.name()))
                                && "()I".equals(reference.descriptor())
                            || ("isEmpty".equals(reference.name()) || "isBlank".equals(reference.name()))
                                && "()Z".equals(reference.descriptor())
                            || "getChars".equals(reference.name()) && "(II[CI)V".equals(reference.descriptor()))
                    || "java/lang/Character".equals(reference.owner())
                        && ("toChars".equals(reference.name())
                                && ("(I)[C".equals(reference.descriptor()) || "(I[CI)I".equals(reference.descriptor()))
                            || "toString".equals(reference.name())
                                && "(I)Ljava/lang/String;".equals(reference.descriptor())
                            || ("codePointAt".equals(reference.name()) || "codePointBefore".equals(reference.name()))
                                && ("([CI)I".equals(reference.descriptor()) || "([CII)I".equals(reference.descriptor()))
                            || "codePointCount".equals(reference.name()) && "([CII)I".equals(reference.descriptor())
                            || "offsetByCodePoints".equals(reference.name()) && "([CIIII)I".equals(reference.descriptor())))
                    && !JdkCallSupport.transportedPlatformThrowableTypes(reference).isEmpty()) {
                    snapshotOperandStack(instructions, stack, locals, localDeclarations, true);
                }
            }
            appendPendingExceptionTransport(
                classes,
                method,
                instruction,
                instructions,
                instructionStart,
                dispatches,
                transportedThrowableTypes,
                pendingExceptionHandlerStacks
            );
            BytecodeToIRControlFlowSupport.annotateNewInstructions(instructions, instructionStart, sourceLocation);
        }
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.copyOf(localDeclarations.values()),
            List.copyOf(instructions)
        );
    }

    private static int enumBootstrapEndOffset(
        final ClassFile classFile,
        final MethodInfo method,
        final List<Instruction> bytecode
    ) {
        if (!classFile.isEnum() || !"<clinit>".equals(method.name()) || !"()V".equals(method.descriptor())) {
            return -1;
        }
        final String valuesDescriptor = "[L" + classFile.name() + ";";
        for (final Instruction instruction : bytecode) {
            if (instruction.opcode() != 179 || instruction.fieldRef().isEmpty()) {
                continue;
            }
            final FieldRef field = instruction.fieldRef().orElseThrow();
            if (classFile.name().equals(field.owner())
                && "$VALUES".equals(field.name())
                && valuesDescriptor.equals(field.descriptor())) {
                return instruction.offset();
            }
        }
        return -1;
    }

    private static void initializeClass(
        final Map<String, ClassFile> classes,
        final String currentOwner,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final ClassInitializationGraph.Result classInitialization,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks
    ) {
        final String owner = ClassInitializationGraph.triggerTarget(classes, instruction).orElseThrow();
        if (!owner.equals(currentOwner) && classInitialization.initializes(owner)) {
            instructions.add(IrInstruction.initializeClass(owner));
            BytecodeToIRControlFlowSupport.appendPendingExceptionDispatch(
                classes, method, instruction, instructions, List.of("java/lang/Error"),
                pendingExceptionHandlerStacks, "label_initialization_continue_" + instruction.offset());
        }
    }

    private static boolean initializesClass(
        final Map<String, ClassFile> classes,
        final String currentOwner,
        final Instruction instruction,
        final ClassInitializationGraph.Result classInitialization
    ) {
        final String owner = ClassInitializationGraph.triggerTarget(classes, instruction).orElseThrow();
        return !owner.equals(currentOwner) && classInitialization.initializes(owner);
    }

    private static StackValue materializePendingHandlerException(
        final StackValue pendingException,
        final List<IrInstruction> instructions,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        if (pendingException.kind() != StackKind.CAUGHT_THROWABLE
            || pendingException.expression().isEmpty()
            || pendingException.expression().orElseThrow().kind() != IrExpression.Kind.CALL
            || !"javan_pending_catch".equals(pendingException.expression().orElseThrow().value())) {
            return pendingException;
        }
        final String localName = "pendingException" + localDeclarations.size();
        localDeclarations.put(
            Integer.MIN_VALUE + localDeclarations.size(),
            new IrLocal(IrType.OBJECT, localName)
        );
        instructions.add(IrInstruction.callStaticVoid(
            "javan_pending_catch_into",
            List.of(IrExpression.objectLocalAddress(localName))
        ));
        return pendingException.throwableType().isPresent()
            ? StackValue.caughtThrowable(
                IrExpression.objectLocal(localName),
                pendingException.throwableType().orElseThrow()
            )
            : StackValue.caughtThrowable(IrExpression.objectLocal(localName));
    }

    static void appendPendingExceptionTransport(
        final Map<String, ClassFile> classes,
        final MethodInfo method,
        final Instruction bytecodeInstruction,
        final List<IrInstruction> instructions,
        final int instructionStart,
        final Map<String, IrDispatch> dispatches,
        final Map<String, List<String>> transportedThrowableTypes,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks
    ) {
        final Set<String> possibleTypes = new LinkedHashSet<>();
        if (bytecodeInstruction.opcode() == 50) {
            possibleTypes.addAll(BytecodeSupport.objectArrayLoadThrowableTypes());
        }
        if (bytecodeInstruction.opcode() == 46) {
            possibleTypes.addAll(BytecodeSupport.intArrayLoadThrowableTypes());
        }
        if (bytecodeInstruction.opcode() == 47) {
            possibleTypes.addAll(BytecodeSupport.longArrayLoadThrowableTypes());
        }
        if (bytecodeInstruction.opcode() == 48 || bytecodeInstruction.opcode() == 49) {
            possibleTypes.addAll(BytecodeSupport.floatingArrayLoadThrowableTypes());
        }
        if (bytecodeInstruction.opcode() >= 51 && bytecodeInstruction.opcode() <= 53) {
            possibleTypes.addAll(BytecodeSupport.narrowArrayLoadThrowableTypes());
        }
        if (bytecodeInstruction.opcode() == 83) {
            possibleTypes.addAll(BytecodeSupport.objectArrayStoreThrowableTypes());
        }
        if (BytecodeSupport.isTypedPrimitiveArrayStore(bytecodeInstruction.opcode())) {
            possibleTypes.addAll(BytecodeSupport.primitiveArrayStoreThrowableTypes());
        }
        if (bytecodeInstruction.methodRef().isPresent()) {
            final MethodRef reference = bytecodeInstruction.methodRef().orElseThrow();
            if (JdkCallSupport.isSystemArraycopy(reference)) {
                possibleTypes.addAll(JdkCallSupport.transportedPlatformThrowableTypes(reference));
            }
            if (JdkCallSupport.isCollectionObjectAddition(reference) || JdkCallSupport.isCollectionClear(reference)
                || JdkCallSupport.isMapClear(reference) || JdkCallSupport.isMapObjectGetOrPut(reference)
                || JdkCallSupport.isMapMembershipOrDefaultQuery(reference) || JdkCallSupport.isMapPutIfAbsent(reference)
                || JdkCallSupport.isMapRemove(reference) || JdkCallSupport.isMapReplace(reference) || JdkCallSupport.isMapPutAll(reference)
                || JdkCallSupport.isMapCopyConstructor(reference) || JdkCallSupport.isMapCopyOf(reference)
                || JdkCallSupport.isMapSingleEntryFactory(reference) || JdkCallSupport.isMapMultiEntryFactory(reference)
                || JdkCallSupport.isMapEntryArrayFactory(reference) || JdkCallSupport.isSetFactory(reference)
                || JdkCallSupport.isSetCopyOf(reference) || JdkCallSupport.isListCopyOf(reference)
                || JdkCallSupport.isListFactory(reference) || JdkCallSupport.isListEndpoint(reference)
                || JdkCallSupport.isListIndexedGet(reference) || JdkCallSupport.isListIndexedSet(reference)
                || JdkCallSupport.isListIndexedRemove(reference) || JdkCallSupport.isListIndexedAdd(reference)
                || JdkCallSupport.isListIndexedAddAll(reference) || JdkCallSupport.isListAddAll(reference)
                || JdkCallSupport.isCollectionAddAll(reference) || JdkCallSupport.isCollectionContainsAll(reference)
                || JdkCallSupport.isCollectionFilterAll(reference)
                || JdkCallSupport.isCollectionObjectRemoval(reference)
                || JdkCallSupport.isListEndpointRemove(reference)
                || JdkCallSupport.isListEndpointAdd(reference)) {
                possibleTypes.addAll(JdkCallSupport.transportedPlatformThrowableTypes(reference));
            }
            if (JdkCallSupport.isMapExpectedSizeFactory(reference)) {
                possibleTypes.addAll(JdkCallSupport.transportedPlatformThrowableTypes(reference));
            }
            if (JdkCallSupport.isObjectStringConversion(reference)) {
                addTransportedThrowableTypes(DEFAULT_OBJECT_HASH_DISPATCH, dispatches, transportedThrowableTypes, possibleTypes);
            }
            if (JdkCallSupport.isPrintStreamPrint(reference)) {
                for (int index = instructionStart; index < instructions.size(); index++) {
                    final IrInstruction generated = instructions.get(index);
                    if (generated.op() == IrInstruction.Op.SET_PENDING
                        && "java/lang/NullPointerException".equals(generated.value().orElse(""))) {
                        possibleTypes.add("java/lang/NullPointerException");
                    }
                }
            }
            if (JdkCallSupport.isMapKeyOperation(reference) || JdkCallSupport.isPotentialMapKeyViewSearch(reference)
                || JdkCallSupport.isMapMultiEntryFactory(reference)
                || JdkCallSupport.isMapCopyOf(reference) || JdkCallSupport.isMapEntryArrayFactory(reference)
                || JdkCallSupport.isMapPutAll(reference)) {
                possibleTypes.add("java/util/ConcurrentModificationException");
                addTransportedThrowableTypes(MAP_CUSTOM_EQUALS_DISPATCH, dispatches, transportedThrowableTypes, possibleTypes);
                addTransportedThrowableTypes(MAP_CUSTOM_HASH_DISPATCH, dispatches, transportedThrowableTypes, possibleTypes);
            }
            if (JdkCallSupport.isCollectionEqualitySearch(reference) || JdkCallSupport.isCollectionContainsAll(reference)
                || JdkCallSupport.isCollectionFilterAll(reference)) {
                possibleTypes.add("java/lang/NullPointerException");
                addTransportedThrowableTypes(COLLECTION_EQUALS_DISPATCH, dispatches,
                    transportedThrowableTypes, possibleTypes);
            }
            if (("java/util/Iterator".equals(reference.owner()) || "java/util/ListIterator".equals(reference.owner()))
                && "next".equals(reference.name()) && "()Ljava/lang/Object;".equals(reference.descriptor())) {
                possibleTypes.addAll(JdkCallSupport.transportedPlatformThrowableTypes(reference));
            }
            if ("java/util/ServiceLoader".equals(reference.owner())
                && ("load".equals(reference.name()) || "loadInstalled".equals(reference.name())
                    || "findFirst".equals(reference.name()))) {
                possibleTypes.addAll(JdkCallSupport.transportedPlatformThrowableTypes(reference));
            }
        }
        if (bytecodeInstruction.dynamicRef().isPresent()) {
            final DynamicRef dynamic = bytecodeInstruction.dynamicRef().orElseThrow();
            if ("java/lang/runtime/ObjectMethods".equals(dynamic.bootstrapOwner()) && "toString".equals(dynamic.name())) {
                addTransportedThrowableTypes(DEFAULT_OBJECT_HASH_DISPATCH, dispatches, transportedThrowableTypes, possibleTypes);
            }
        }
        for (int index = instructionStart; index < instructions.size(); index++) {
            collectTransportedThrowableTypes(
                instructions.get(index),
                dispatches,
                transportedThrowableTypes,
                possibleTypes
            );
        }
        if (possibleTypes.isEmpty()) {
            return;
        }
        BytecodeToIRControlFlowSupport.appendPendingExceptionDispatch(
            classes,
            method,
            bytecodeInstruction,
            instructions,
            List.copyOf(possibleTypes),
            pendingExceptionHandlerStacks
        );
    }

    private static void collectTransportedThrowableTypes(
        final IrInstruction instruction,
        final Map<String, IrDispatch> dispatches,
        final Map<String, List<String>> transportedThrowableTypes,
        final Set<String> result
    ) {
        if (instruction.op() == IrInstruction.Op.CALL_STATIC_VOID && instruction.expression().isEmpty()) {
            addTransportedThrowableTypes(instruction.value().orElseThrow(), dispatches, transportedThrowableTypes, result);
        }
        if (instruction.expression().isPresent()) {
            collectTransportedThrowableTypes(
                instruction.expression().orElseThrow(),
                dispatches,
                transportedThrowableTypes,
                result
            );
        }
    }

    private static void collectTransportedThrowableTypes(
        final IrExpression expression,
        final Map<String, IrDispatch> dispatches,
        final Map<String, List<String>> transportedThrowableTypes,
        final Set<String> result
    ) {
        if (expression.kind() == IrExpression.Kind.CALL) {
            addTransportedThrowableTypes(expression.value(), dispatches, transportedThrowableTypes, result);
        }
        for (final IrExpression argument : expression.arguments()) {
            collectTransportedThrowableTypes(argument, dispatches, transportedThrowableTypes, result);
        }
    }

    private static void addTransportedThrowableTypes(
        final String symbol,
        final Map<String, IrDispatch> dispatches,
        final Map<String, List<String>> transportedThrowableTypes,
        final Set<String> result
    ) {
        result.addAll(transportedThrowableTypes.getOrDefault(symbol, List.of()));
        final IrDispatch dispatch = dispatches.get(symbol);
        if (dispatch == null) {
            return;
        }
        for (final IrDispatchTarget target : dispatch.targets()) {
            result.addAll(transportedThrowableTypes.getOrDefault(target.functionSymbol(), List.of()));
        }
    }

    private static IrFunction lowerExactCatchNullEnumLookupFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_enum_lookup",
                List.of(
                    IrExpression.objectLocal(parameters.get(0).name()),
                    IrExpression.objectLocal(parameters.get(1).name())
                )
            )))
        );
    }

    private static IrFunction lowerExactCatchNullFunctionOrNullApplyFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_catch_null_apply",
                List.of(
                    IrExpression.objectLocal(parameters.get(0).name()),
                    IrExpression.objectLocal(parameters.get(1).name())
                )
            )))
        );
    }

    private static IrFunction lowerExactTemporalOfFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_temporal_of_unsupported",
                List.of(
                    IrExpression.objectLocal(parameters.get(0).name()),
                    IrExpression.objectLocal(parameters.get(1).name()),
                    IrExpression.objectLocal(parameters.get(2).name())
                )
            )))
        );
    }

    private static IrFunction lowerExactTemporalStringBridgeFunction(
        final ClassFile classFile,
        final MethodInfo method,
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        final Optional<String> targetOwner = ExactMethodSupport.exactTemporalStringBridgeTargetInternalName(classFile, method);
        if (targetOwner.isEmpty()) {
            throw new IllegalArgumentException("exact temporal string bridge target is missing");
        }
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_temporal_string_bridge_unsupported",
                List.of(
                    IrExpression.objectLocal(parameters.getFirst().name()),
                    IrExpression.stringLiteral(targetOwner.orElseThrow().replace('/', '.'))
                )
            )))
        );
    }

    private static IrFunction lowerExactCalendarOfEpochMillisFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_calendar_of_millis_unsupported",
                List.of(IrExpression.longLocal(parameters.getFirst().name()))
            )))
        );
    }

    private static IrFunction lowerExactCalendarOfDateFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_calendar_of_date_unsupported",
                List.of(IrExpression.objectLocal(parameters.getFirst().name()))
            )))
        );
    }

    private static IrFunction lowerExactCalendarOfLocalTimeFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_calendar_of_local_time_unsupported",
                List.of(IrExpression.objectLocal(parameters.getFirst().name()))
            )))
        );
    }

    private static IrFunction lowerExactThrowableStringOfFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_exact_throwable_string_of_unsupported",
                List.of(IrExpression.objectLocal(parameters.getFirst().name()))
            )))
        );
    }

    private static IrFunction lowerExactUnsupportedTemporalConversionLambdaFunction(
        final EntryPoint entryPoint,
        final MethodDescriptor descriptor,
        final List<IrParameter> parameters
    ) {
        return new IrFunction(
            entryPoint.className(),
            entryPoint.methodName(),
            entryPoint.descriptor(),
            symbol(entryPoint),
            descriptor.returnType(),
            parameters,
            List.of(),
            List.of(IrInstruction.returnObject(IrExpression.objectCall(
                "javan_temporal_conversion_lambda_unsupported",
                List.of(IrExpression.stringLiteral(entryPoint.display()))
            )))
        );
    }

    static void lowerInstruction(
        final Map<String, ClassFile> classes,
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, StackKind> objectLocalKinds,
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes,
        final Map<Integer, DynamicLambda> objectLocalLambdas,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<String, IrDispatch> dispatches,
        final Map<String, Integer> functionOrNullTargetIds,
        final Map<String, BytecodeToIRInvokeSupport.MaterializedLambdaDispatchKind> materializedLambdaMethods,
        final FunctionValueFlow.Result functionValueFlow,
        final SourceLineIndex sourceLines,
        final int lastMaterializingDuplicateOffset
    ) {
        lowerInstruction(
            classes,
            classFile,
            method,
            instruction,
            instructions,
            stack,
            pendingExceptionHandlerStacks,
            locals,
            objectLocalKinds,
            objectLocalThrowableTypes,
            objectLocalLambdas,
            localDeclarations,
            dispatches,
            functionOrNullTargetIds,
            materializedLambdaMethods,
            functionValueFlow,
            InstantiatedTypeAnalysis.Result.unavailable(),
            ClassInitializationGraph.analyze(
                classes,
                List.of(new EntryPoint(classFile.name(), method.name(), method.descriptor()))
            ),
            sourceLines,
            lastMaterializingDuplicateOffset
        );
    }

    static void lowerInstruction(
        final Map<String, ClassFile> classes,
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, StackKind> objectLocalKinds,
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes,
        final Map<Integer, DynamicLambda> objectLocalLambdas,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<String, IrDispatch> dispatches,
        final Map<String, Integer> functionOrNullTargetIds,
        final Map<String, BytecodeToIRInvokeSupport.MaterializedLambdaDispatchKind> materializedLambdaMethods,
        final FunctionValueFlow.Result functionValueFlow,
        final InstantiatedTypeAnalysis.Result instantiatedTypes,
        final ClassInitializationGraph.Result classInitialization,
        final SourceLineIndex sourceLines,
        final int lastMaterializingDuplicateOffset
    ) {
        final int opcode = instruction.opcode();
        if ((opcode >= 79 && opcode <= 86 || opcode == 179 || opcode == 181
            || opcode >= 182 && opcode <= 187 || opcode == 194 || opcode == 195)
            && containsDeferredStaticField(stack, stack.size())
            && !isNonThrowingMathIntrinsic(instruction)) {
            int consumed = 0;
            if (opcode >= 79 && opcode <= 86) {
                consumed = 3;
            } else if (opcode == 179) {
                consumed = 1;
            } else if (opcode == 181) {
                consumed = 2;
            } else if (opcode >= 182 && opcode <= 185 && instruction.methodRef().isPresent()) {
                consumed = MethodDescriptor.parse(instruction.methodRef().orElseThrow().descriptor()).parameterTypes().size();
                if (opcode != 184) {
                    consumed++;
                }
            }
            final int prefixEnd = opcode == 186 || consumed > stack.size() ? stack.size() : stack.size() - consumed;
            if (containsDeferredStaticField(stack, prefixEnd)) {
                snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
            }
        }
        BytecodeToIRInvokeSupport.guardTypedReceiver(
            classes,
            classFile,
            method,
            instruction,
            instructions,
            stack,
            localDeclarations,
            pendingExceptionHandlerStacks,
            sourceLines
        );
        switch (instruction.opcode()) {
            case 1:
                stack.add(StackValue.objectExpression(IrExpression.objectNull()));
                break;
            case 177:
                instructions.add(IrInstruction.returnVoid());
                break;
            case 172:
                instructions.add(IrInstruction.returnInt(popInt(classFile, method, instruction, stack)));
                break;
            case 173:
                instructions.add(IrInstruction.returnLong(popLong(classFile, method, instruction, stack)));
                break;
            case 174:
                instructions.add(IrInstruction.returnFloat(popFloat(classFile, method, instruction, stack)));
                break;
            case 175:
                instructions.add(IrInstruction.returnDouble(popDouble(classFile, method, instruction, stack)));
                break;
            case 176:
                if (stack.isEmpty()) {
                    throw invalidStack(classFile, method, instruction, "An object return did not have a value on the bytecode stack.");
                }
                instructions.add(IrInstruction.returnObject(popObject(classFile, method, instruction, stack)));
                break;
            case 2:
            case 3:
            case 4:
            case 5:
            case 6:
            case 7:
            case 8:
                BytecodeToIRDynamicSupport.pushConstant(classes, classFile, method, instruction, stack);
                break;
            case 9:
            case 10:
            case 11:
            case 12:
            case 13:
            case 14:
            case 15:
                BytecodeToIRDynamicSupport.pushConstant(classes, classFile, method, instruction, stack);
                break;
            case 16:
            case 17:
                BytecodeToIRDynamicSupport.pushConstant(classes, classFile, method, instruction, stack);
                break;
            case 21:
                stack.add(StackValue.intExpression(local(classFile, method, locals, unsigned(instruction.operands()[0]), IrType.INT)));
                break;
            case 22:
                stack.add(StackValue.longExpression(local(classFile, method, locals, unsigned(instruction.operands()[0]), IrType.LONG)));
                break;
            case 23:
                stack.add(StackValue.floatExpression(local(classFile, method, locals, unsigned(instruction.operands()[0]), IrType.FLOAT)));
                break;
            case 24:
                stack.add(StackValue.doubleExpression(local(classFile, method, locals, unsigned(instruction.operands()[0]), IrType.DOUBLE)));
                break;
            case 26:
            case 27:
            case 28:
            case 29:
                stack.add(StackValue.intExpression(local(classFile, method, locals, instruction.opcode() - 26, IrType.INT)));
                break;
            case 30:
            case 31:
            case 32:
            case 33:
                stack.add(StackValue.longExpression(local(classFile, method, locals, instruction.opcode() - 30, IrType.LONG)));
                break;
            case 34:
            case 35:
            case 36:
            case 37:
                stack.add(StackValue.floatExpression(local(classFile, method, locals, instruction.opcode() - 34, IrType.FLOAT)));
                break;
            case 38:
            case 39:
            case 40:
            case 41:
                stack.add(StackValue.doubleExpression(local(classFile, method, locals, instruction.opcode() - 38, IrType.DOUBLE)));
                break;
            case 25:
                stack.add(localObjectValue(classFile, method, locals, objectLocalKinds, objectLocalThrowableTypes, objectLocalLambdas, unsigned(instruction.operands()[0])));
                break;
            case 42:
            case 43:
            case 44:
            case 45:
                stack.add(localObjectValue(classFile, method, locals, objectLocalKinds, objectLocalThrowableTypes, objectLocalLambdas, instruction.opcode() - 42));
                break;
            case 46:
                loadIntArray(
                    classFile,
                    method,
                    instructions,
                    stack,
                    localDeclarations
                );
                break;
            case 47:
                loadLongArray(
                    classFile,
                    method,
                    instructions,
                    stack,
                    localDeclarations
                );
                break;
            case 48:
                loadFloatArray(
                    classFile,
                    method,
                    instructions,
                    stack,
                    localDeclarations
                );
                break;
            case 49:
                loadDoubleArray(
                    classFile,
                    method,
                    instructions,
                    stack,
                    localDeclarations
                );
                break;
            case 51:
            case 52:
            case 53:
                loadNarrowArray(
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations
                );
                break;
            case 50:
                loadObjectArray(classFile, method, instruction, instructions, stack, localDeclarations);
                break;
            case 54:
                storeInt(classFile, method, instructions, stack, locals, localDeclarations, unsigned(instruction.operands()[0]));
                break;
            case 55:
                storeLong(classFile, method, instructions, stack, locals, localDeclarations, unsigned(instruction.operands()[0]));
                break;
            case 56:
                storeFloat(classFile, method, instructions, stack, locals, localDeclarations, unsigned(instruction.operands()[0]));
                break;
            case 57:
                storeDouble(classFile, method, instructions, stack, locals, localDeclarations, unsigned(instruction.operands()[0]));
                break;
            case 59:
            case 60:
            case 61:
            case 62:
                storeInt(classFile, method, instructions, stack, locals, localDeclarations, instruction.opcode() - 59);
                break;
            case 63:
            case 64:
            case 65:
            case 66:
                storeLong(classFile, method, instructions, stack, locals, localDeclarations, instruction.opcode() - 63);
                break;
            case 67:
            case 68:
            case 69:
            case 70:
                storeFloat(classFile, method, instructions, stack, locals, localDeclarations, instruction.opcode() - 67);
                break;
            case 71:
            case 72:
            case 73:
            case 74:
                storeDouble(classFile, method, instructions, stack, locals, localDeclarations, instruction.opcode() - 71);
                break;
            case 58:
                storeObject(classFile, method, instruction, instructions, stack, locals, objectLocalKinds, objectLocalThrowableTypes, objectLocalLambdas, localDeclarations, unsigned(instruction.operands()[0]));
                break;
            case 75:
            case 76:
            case 77:
            case 78:
                storeObject(classFile, method, instruction, instructions, stack, locals, objectLocalKinds, objectLocalThrowableTypes, objectLocalLambdas, localDeclarations, instruction.opcode() - 75);
                break;
            case 79:
                storeIntArray(classFile, method, instructions, stack);
                break;
            case 80:
                storeLongArray(classFile, method, instructions, stack);
                break;
            case 81:
                storeFloatArray(classFile, method, instructions, stack);
                break;
            case 82:
                storeDoubleArray(classFile, method, instructions, stack);
                break;
            case 84:
                storeByteArray(classFile, method, instructions, stack);
                break;
            case 85:
                storeCharArray(classFile, method, instructions, stack);
                break;
            case 86:
                storeShortArray(classFile, method, instructions, stack);
                break;
            case 83:
                storeObjectArray(classFile, method, instructions, stack);
                break;
            case 89:
                stack.add(stack.getLast());
                break;
            case 90:
                duplicateTopSlotUnderOneSlot(
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    locals,
                    localDeclarations
                );
                break;
            case 91:
                duplicateTopSlotUnderTwoSlots(
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    locals,
                    localDeclarations
                );
                break;
            case 92:
                duplicateTopTwoSlots(
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    locals,
                    localDeclarations
                );
                break;
            case 87:
                if (!stack.isEmpty()) {
                    discardTop(instructions, stack);
                }
                break;
            case 88:
                discardTopTwoSlots(classFile, method, instruction, instructions, stack);
                break;
            case 96:
                binaryInt(classFile, method, stack, "+");
                break;
            case 97:
                binaryLong(classFile, method, stack, "+");
                break;
            case 98:
                binaryFloat(classFile, method, stack, "+");
                break;
            case 99:
                binaryDouble(classFile, method, stack, "+");
                break;
            case 100:
                binaryInt(classFile, method, stack, "-");
                break;
            case 101:
                binaryLong(classFile, method, stack, "-");
                break;
            case 102:
                binaryFloat(classFile, method, stack, "-");
                break;
            case 103:
                binaryDouble(classFile, method, stack, "-");
                break;
            case 104:
                binaryInt(classFile, method, stack, "*");
                break;
            case 105:
                binaryLong(classFile, method, stack, "*");
                break;
            case 106:
                binaryFloat(classFile, method, stack, "*");
                break;
            case 107:
                binaryDouble(classFile, method, stack, "*");
                break;
            case 108:
                signedIntegerDivisionOrRemainder(
                    classFile, method, instruction, instructions, stack, localDeclarations, false, false
                );
                break;
            case 109:
                signedIntegerDivisionOrRemainder(
                    classFile, method, instruction, instructions, stack, localDeclarations, true, false
                );
                break;
            case 110:
                binaryFloat(classFile, method, stack, "/");
                break;
            case 111:
                binaryDouble(classFile, method, stack, "/");
                break;
            case 112:
                signedIntegerDivisionOrRemainder(
                    classFile, method, instruction, instructions, stack, localDeclarations, false, true
                );
                break;
            case 113:
                signedIntegerDivisionOrRemainder(
                    classFile, method, instruction, instructions, stack, localDeclarations, true, true
                );
                break;
            case 114: {
                final IrExpression right = popFloat(classFile, method, stack);
                final IrExpression left = popFloat(classFile, method, stack);
                stack.add(StackValue.floatExpression(IrExpression.floatCall("fmodf", List.of(left, right))));
                break;
            }
            case 115: {
                final IrExpression right = popDouble(classFile, method, stack);
                final IrExpression left = popDouble(classFile, method, stack);
                stack.add(StackValue.doubleExpression(IrExpression.doubleCall("fmod", List.of(left, right))));
                break;
            }
            case 116:
                unaryIntNeg(classFile, method, stack);
                break;
            case 117:
                unaryLongNeg(classFile, method, stack);
                break;
            case 120:
                shiftInt(classFile, method, stack, "javan_int_shl");
                break;
            case 121:
                shiftLong(classFile, method, stack, "javan_long_shl");
                break;
            case 122:
                shiftInt(classFile, method, stack, "javan_int_shr");
                break;
            case 123:
                shiftLong(classFile, method, stack, "javan_long_shr");
                break;
            case 124:
                shiftInt(classFile, method, stack, "javan_int_ushr");
                break;
            case 125:
                shiftLong(classFile, method, stack, "javan_long_ushr");
                break;
            case 126:
                binaryInt(classFile, method, stack, "&");
                break;
            case 127:
                binaryLong(classFile, method, stack, "&");
                break;
            case 128:
                binaryInt(classFile, method, stack, "|");
                break;
            case 129:
                binaryLong(classFile, method, stack, "|");
                break;
            case 130:
                binaryInt(classFile, method, stack, "^");
                break;
            case 131:
                binaryLong(classFile, method, stack, "^");
                break;
            case 118:
                unaryFloatNeg(classFile, method, stack);
                break;
            case 119:
                unaryDoubleNeg(classFile, method, stack);
                break;
            case 132:
                snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
                incrementInt(classFile, method, instructions, locals, localDeclarations, instruction);
                break;
            case 133:
                stack.add(StackValue.longExpression(IrExpression.longCall("javan_i2l", List.of(popInt(classFile, method, stack)))));
                break;
            case 134:
                stack.add(StackValue.floatExpression(IrExpression.floatCall("javan_i2f", List.of(popInt(classFile, method, stack)))));
                break;
            case 135:
                stack.add(StackValue.doubleExpression(IrExpression.doubleCall("javan_i2d", List.of(popInt(classFile, method, stack)))));
                break;
            case 136:
                stack.add(StackValue.intExpression(IrExpression.intCall("javan_l2i", List.of(popLong(classFile, method, stack)))));
                break;
            case 137:
                stack.add(StackValue.floatExpression(IrExpression.floatCall("javan_l2f", List.of(popLong(classFile, method, stack)))));
                break;
            case 141:
                stack.add(StackValue.doubleExpression(IrExpression.doubleCall("javan_f2d", List.of(popFloat(classFile, method, stack)))));
                break;
            case 138:
                stack.add(StackValue.doubleExpression(IrExpression.doubleCall("javan_l2d", List.of(popLong(classFile, method, stack)))));
                break;
            case 142:
                stack.add(StackValue.intExpression(IrExpression.intCall("javan_double_to_int", List.of(popDouble(classFile, method, stack)))));
                break;
            case 143:
                stack.add(StackValue.longExpression(IrExpression.longCall("javan_double_to_long", List.of(popDouble(classFile, method, stack)))));
                break;
            case 144:
                stack.add(StackValue.floatExpression(IrExpression.floatCall("javan_d2f", List.of(popDouble(classFile, method, stack)))));
                break;
            case 145:
                intToByte(classFile, method, stack);
                break;
            case 146:
                intToChar(classFile, method, stack);
                break;
            case 147:
                intToShort(classFile, method, stack);
                break;
            case 148:
                compareLong(classFile, method, stack);
                break;
            case 149:
                compareFloat(classFile, method, stack, -1);
                break;
            case 150:
                compareFloat(classFile, method, stack, 1);
                break;
            case 151:
                compareDouble(classFile, method, stack, -1);
                break;
            case 152:
                compareDouble(classFile, method, stack, 1);
                break;
            case 153:
            case 154:
            case 155:
            case 156:
            case 157:
            case 158:
                BytecodeToIRControlFlowSupport.branchZero(classFile, method, instruction, instructions, stack);
                break;
            case 159:
            case 160:
            case 161:
            case 162:
            case 163:
            case 164:
                BytecodeToIRControlFlowSupport.branchIntCompare(classFile, method, instruction, instructions, stack);
                break;
            case 165:
            case 166:
                BytecodeToIRControlFlowSupport.branchObjectCompare(classFile, method, instruction, instructions, stack);
                break;
            case 167:
                instructions.add(IrInstruction.jump(label(branchTarget(instruction))));
                break;
            case 200:
                instructions.add(IrInstruction.jump(label(wideBranchTarget(instruction))));
                break;
            case 170:
                BytecodeToIRControlFlowSupport.tableSwitch(classFile, method, instruction, instructions, stack, localDeclarations);
                break;
            case 171:
                BytecodeToIRControlFlowSupport.lookupSwitch(classFile, method, instruction, instructions, stack, localDeclarations);
                break;
            case 198:
            case 199:
                BytecodeToIRControlFlowSupport.branchObjectNull(classFile, method, instruction, instructions, stack);
                break;
            case 178:
                if (containsNontrivialDeferredValue(stack, stack.size())) {
                    snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
                }
                initializeClass(classes, classFile.name(), method, instruction, instructions, classInitialization, pendingExceptionHandlerStacks);
                BytecodeToIRInvokeSupport.pushField(classes, classFile, method, instruction, stack);
                break;
            case 179:
                if (initializesClass(classes, classFile.name(), instruction, classInitialization)) {
                    snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
                    initializeClass(classes, classFile.name(), method, instruction, instructions, classInitialization, pendingExceptionHandlerStacks);
                }
                BytecodeToIRInvokeSupport.assignStaticField(classes, classFile, method, instruction, instructions, stack);
                break;
            case 18:
            case 19:
            case 20:
                BytecodeToIRDynamicSupport.pushConstant(classes, classFile, method, instruction, stack);
                break;
            case 180:
                BytecodeToIRInvokeSupport.pushInstanceField(classes, classFile, method, instruction, stack);
                break;
            case 181:
                BytecodeToIRInvokeSupport.assignInstanceField(classFile, method, instruction, instructions, stack);
                break;
            case 182:
                BytecodeToIRInvokeSupport.lowerVirtualCall(
                    classes,
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations,
                    pendingExceptionHandlerStacks,
                    dispatches,
                    materializedLambdaMethods,
                    functionValueFlow,
                    instantiatedTypes,
                    sourceLines
                );
                break;
            case 183:
                BytecodeToIRInvokeSupport.lowerInstanceCall(
                    classes,
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations
                );
                break;
            case 184:
                if (initializesClass(classes, classFile.name(), instruction, classInitialization)) {
                    snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
                    initializeClass(classes, classFile.name(), method, instruction, instructions, classInitialization, pendingExceptionHandlerStacks);
                }
                BytecodeToIRInvokeSupport.lowerStaticCall(
                    classes,
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations,
                    dispatches,
                    materializedLambdaMethods,
                    instantiatedTypes,
                    pendingExceptionHandlerStacks,
                    sourceLines
                );
                break;
            case 185:
                if (instruction.methodRef().filter(target -> JdkCallSupport.isSecureRandomSupertypeCall(target)
                    || "java/lang/reflect/Member".equals(target.owner()) && JdkCallSupport.isSupported(target)).isPresent()) {
                    BytecodeToIRInvokeSupport.lowerVirtualCall(
                        classes, classFile, method, instruction, instructions, stack, localDeclarations,
                        pendingExceptionHandlerStacks, dispatches, materializedLambdaMethods, functionValueFlow,
                        instantiatedTypes, sourceLines
                    );
                } else {
                    BytecodeToIRThreadSupport.lowerInterfaceCall(
                        classes, classFile, method, instruction, instructions, stack, localDeclarations,
                        dispatches, materializedLambdaMethods, functionValueFlow, instantiatedTypes
                    );
                }
                break;
            case 186:
                BytecodeToIRDynamicSupport.lowerDynamicCall(
                    classes,
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations,
                    dispatches,
                    functionOrNullTargetIds
                );
                break;
            case 187:
                initializeClass(classes, classFile.name(), method, instruction, instructions, classInitialization, pendingExceptionHandlerStacks);
                BytecodeToIRDynamicSupport.newObject(classes, classFile, method, instruction, instructions, stack, localDeclarations);
                break;
            case 188:
                newPrimitiveArray(
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations,
                    pendingExceptionHandlerStacks,
                    sourceLines
                );
                break;
            case 189:
                newObjectArray(
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations,
                    pendingExceptionHandlerStacks,
                    sourceLines
                );
                break;
            case 197:
                newMultiArray(classFile, method, instruction, instructions, stack, localDeclarations,
                    pendingExceptionHandlerStacks, sourceLines);
                break;
            case 190:
                arrayLength(
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations,
                    pendingExceptionHandlerStacks,
                    sourceLines
                );
                break;
            case 191:
                BytecodeToIRControlFlowSupport.lowerThrow(classes, classFile, method, instruction, instructions, stack,
                    pendingExceptionHandlerStacks, sourceLines);
                break;
            case 192:
                if (BytecodeToIRInvokeSupport.lowerSupportedCheckcast(
                    classes,
                    classFile,
                    method,
                    instruction,
                    instructions,
                    stack,
                    localDeclarations,
                    pendingExceptionHandlerStacks,
                    sourceLines
                )) {
                    break;
                }
                if (instruction.className().isPresent()
                    && ("java/util/Locale".equals(instruction.className().orElseThrow())
                    || "java/nio/charset/Charset".equals(instruction.className().orElseThrow()))) {
                    throw unsupportedCheckcastTarget(
                        classFile,
                        method,
                        instruction,
                        instruction.className().orElseThrow()
                    );
                }
                // checkcast is a verifier/runtime type check; exact supported code keeps the reference unchanged.
                break;
            case 193:
                BytecodeToIRInvokeSupport.lowerInstanceOf(classes, classFile, method, instruction, stack);
                break;
            default:
                if (instruction.opcode() != 0) {
                    throw unsupported(classFile, method, instruction);
                }
                break;
        }
        if (instruction.offset() < lastMaterializingDuplicateOffset) {
            snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
        }
    }





























































































    static void binaryInt(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final String operator
    ) {
        final IrExpression right = popInt(classFile, method, stack);
        final IrExpression left = popInt(classFile, method, stack);
        stack.add(StackValue.intExpression(IrExpression.intBinary(operator, left, right)));
    }

    static void binaryLong(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final String operator
    ) {
        final IrExpression right = popLong(classFile, method, stack);
        final IrExpression left = popLong(classFile, method, stack);
        stack.add(StackValue.longExpression(IrExpression.longBinary(operator, left, right)));
    }

    static void signedIntegerDivisionOrRemainder(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations,
        final boolean wide,
        final boolean remainder
    ) {
        final IrExpression right = wide
            ? popLong(classFile, method, instruction, stack)
            : popInt(classFile, method, instruction, stack);
        final IrExpression left = wide
            ? popLong(classFile, method, instruction, stack)
            : popInt(classFile, method, instruction, stack);
        final int resultIndex = localDeclarations.size();
        final String resultName = (wide ? "long" : "int") + resultIndex;
        localDeclarations.put(
            Integer.MIN_VALUE + resultIndex,
            new IrLocal(wide ? IrType.LONG : IrType.INT, resultName)
        );
        final String symbol = "javan_" + (wide ? "long" : "int")
            + (remainder ? "_remainder_pending" : "_divide_pending");
        final boolean safeLiteral;
        if (wide && right.kind() == IrExpression.Kind.LONG_LITERAL) {
            final long divisor = Long.parseLong(right.value());
            safeLiteral = divisor != 0L && divisor != -1L;
        } else if (!wide && right.kind() == IrExpression.Kind.INT_LITERAL) {
            final int divisor = Integer.parseInt(right.value());
            safeLiteral = divisor != 0 && divisor != -1;
        } else {
            safeLiteral = false;
        }
        if (wide) {
            instructions.add(IrInstruction.assignLong(
                resultName,
                safeLiteral
                    ? IrExpression.longBinary(remainder ? "%" : "/", left, right)
                    : IrExpression.longCall(symbol, List.of(left, right))
            ));
            stack.add(StackValue.longExpression(IrExpression.longLocal(resultName)));
        } else {
            instructions.add(IrInstruction.assignInt(
                resultName,
                safeLiteral
                    ? IrExpression.intBinary(remainder ? "%" : "/", left, right)
                    : IrExpression.intCall(symbol, List.of(left, right))
            ));
            stack.add(StackValue.intExpression(IrExpression.intLocal(resultName)));
        }
    }

    static void shiftInt(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final String symbol
    ) {
        final IrExpression shift = popInt(classFile, method, stack);
        final IrExpression value = popInt(classFile, method, stack);
        stack.add(StackValue.intExpression(IrExpression.intCall(symbol, List.of(value, shift))));
    }

    static void shiftLong(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final String symbol
    ) {
        final IrExpression shift = popInt(classFile, method, stack);
        final IrExpression value = popLong(classFile, method, stack);
        stack.add(StackValue.longExpression(IrExpression.longCall(symbol, List.of(value, shift))));
    }

    static void binaryFloat(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final String operator
    ) {
        final IrExpression right = popFloat(classFile, method, stack);
        final IrExpression left = popFloat(classFile, method, stack);
        stack.add(StackValue.floatExpression(IrExpression.floatBinary(operator, left, right)));
    }

    static void binaryDouble(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final String operator
    ) {
        final IrExpression right = popDouble(classFile, method, stack);
        final IrExpression left = popDouble(classFile, method, stack);
        stack.add(StackValue.doubleExpression(IrExpression.doubleBinary(operator, left, right)));
    }

    static void unaryIntNeg(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        stack.add(StackValue.intExpression(IrExpression.intCall(
            "javan_int_neg",
            List.of(popInt(classFile, method, stack))
        )));
    }

    static void unaryLongNeg(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        stack.add(StackValue.longExpression(IrExpression.longCall(
            "javan_long_neg",
            List.of(popLong(classFile, method, stack))
        )));
    }

    static void unaryFloatNeg(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        stack.add(StackValue.floatExpression(IrExpression.floatBinary(
            "-",
            IrExpression.floatLiteral(0.0f),
            popFloat(classFile, method, stack)
        )));
    }

    static void unaryDoubleNeg(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        stack.add(StackValue.doubleExpression(IrExpression.doubleBinary(
            "-",
            IrExpression.doubleLiteral(0.0),
            popDouble(classFile, method, stack)
        )));
    }

    static void intToChar(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        stack.add(StackValue.intExpression(IrExpression.intBinary(
            "&",
            popInt(classFile, method, stack),
            IrExpression.intLiteral(65_535)
        )));
    }

    static void intToByte(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        stack.add(StackValue.intExpression(IrExpression.intCall("javan_i2b", List.of(popInt(classFile, method, stack)))));
    }

    static void intToShort(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        stack.add(StackValue.intExpression(IrExpression.intCall("javan_i2s", List.of(popInt(classFile, method, stack)))));
    }

    static void compareFloat(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final int nanValue
    ) {
        final IrExpression right = popFloat(classFile, method, stack);
        final IrExpression left = popFloat(classFile, method, stack);
        stack.add(StackValue.intExpression(IrExpression.intCall(
            "javan_float_compare",
            List.of(left, right, IrExpression.intLiteral(nanValue))
        )));
    }

    static void compareLong(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack
    ) {
        final IrExpression right = popLong(classFile, method, stack);
        final IrExpression left = popLong(classFile, method, stack);
        stack.add(StackValue.intExpression(IrExpression.intCall("javan_lcmp", List.of(left, right))));
    }

    static void compareDouble(
        final ClassFile classFile,
        final MethodInfo method,
        final List<StackValue> stack,
        final int nanValue
    ) {
        final IrExpression right = popDouble(classFile, method, stack);
        final IrExpression left = popDouble(classFile, method, stack);
        stack.add(StackValue.intExpression(IrExpression.intCall(
            "javan_double_compare",
            List.of(left, right, IrExpression.intLiteral(nanValue))
        )));
    }

    static void storeInt(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final int slot
    ) {
        final IrExpression value = popInt(classFile, method, stack);
        final IrExpression target = localOrCreate(locals, localDeclarations, slot, IrType.INT);
        instructions.add(IrInstruction.assignInt(target.value(), value));
    }

    static void storeLong(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final int slot
    ) {
        final IrExpression value = popLong(classFile, method, stack);
        final IrExpression target = localOrCreate(locals, localDeclarations, slot, IrType.LONG);
        instructions.add(IrInstruction.assignLong(target.value(), value));
    }

    static void storeFloat(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final int slot
    ) {
        final IrExpression value = popFloat(classFile, method, stack);
        final IrExpression target = localOrCreate(locals, localDeclarations, slot, IrType.FLOAT);
        instructions.add(IrInstruction.assignFloat(target.value(), value));
    }

    static void storeDouble(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final int slot
    ) {
        final IrExpression value = popDouble(classFile, method, stack);
        final IrExpression target = localOrCreate(locals, localDeclarations, slot, IrType.DOUBLE);
        instructions.add(IrInstruction.assignDouble(target.value(), value));
    }

    static void storeObject(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, StackKind> objectLocalKinds,
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes,
        final Map<Integer, IrLocal> localDeclarations,
        final int slot
    ) {
        storeObject(
            classFile,
            method,
            instruction,
            instructions,
            stack,
            locals,
            objectLocalKinds,
            objectLocalThrowableTypes,
            new HashMap<>(),
            localDeclarations,
            slot
        );
    }

    static void storeObject(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, StackKind> objectLocalKinds,
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes,
        final Map<Integer, DynamicLambda> objectLocalLambdas,
        final Map<Integer, IrLocal> localDeclarations,
        final int slot
    ) {
        if (stack.isEmpty()) {
            if (isSyntheticSwitchMapInitializer(classFile, method) && isEnumSwitchMapHandlerInstruction(instruction.opcode())) {
                return;
            }
            throw invalidStack(classFile, method, instruction, "object store requires a value on the bytecode stack");
        }
        final StackValue top = stack.getLast();
        if (top.dynamicLambda().isPresent()) {
            stack.removeLast();
            objectLocalLambdas.put(slot, top.dynamicLambda().orElseThrow());
            objectLocalKinds.put(slot, top.kind());
            objectLocalThrowableTypes.remove(slot);
            locals.remove(slot);
            return;
        }
        final StackValue value = popObjectValue(classFile, method, instruction, stack);
        objectLocalLambdas.remove(slot);
        final IrExpression target = localOrCreate(locals, localDeclarations, slot, IrType.OBJECT);
        for (final StackValue pending : stack) {
            if (pending.expression().isPresent()
                && readsArrayLengthOfLocal(pending.expression().orElseThrow(), target)) {
                snapshotOperandStack(instructions, stack, locals, localDeclarations, false);
                break;
            }
        }
        instructions.add(IrInstruction.assignObject(target.value(), stackValueExpression(value)));
        updateObjectLocalKind(objectLocalKinds, slot, value.kind());
        if (value.throwable().isPresent()) {
            objectLocalThrowableTypes.put(slot, value.throwable().orElseThrow());
        } else {
            objectLocalThrowableTypes.put(slot, null);
        }
    }

    static boolean readsArrayLengthOfLocal(final IrExpression expression, final IrExpression local) {
        if (expression.kind() == IrExpression.Kind.ARRAY_LENGTH && expression.arguments().getFirst().equals(local)) {
            return true;
        }
        for (final IrExpression argument : expression.arguments()) {
            if (readsArrayLengthOfLocal(argument, local)) {
                return true;
            }
        }
        return false;
    }

    static void newMultiArray(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks,
        final SourceLineIndex sourceLines
    ) {
        final byte[] operands = instruction.operands();
        final String descriptor = instruction.className().orElse("");
        final int dimensions = operands.length == 3 ? unsigned(operands[2]) : 0;
        if (!BytecodeSupport.isValidMultiArrayDescriptor(descriptor, dimensions)) {
            throw unsupported(classFile, method, instruction);
        }
        final List<IrExpression> values = new ArrayList<>();
        for (int dimension = 0; dimension < dimensions; dimension++) values.addFirst(popInt(classFile, method, stack));
        final List<IrExpression> lengths = new ArrayList<>();
        for (final IrExpression value : values) {
            final String local = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
            instructions.add(IrInstruction.assignInt(local, value));
            lengths.add(IrExpression.intLocal(local));
        }
        for (int dimension = 0; dimension < dimensions; dimension++) {
            final IrExpression length = lengths.get(dimension);
            final String success = "label_multi_array_non_negative_" + instruction.offset() + "_" + dimension;
            instructions.add(IrInstruction.branchIf(success, IrExpression.intComparison(">=", length, IrExpression.intLiteral(0))));
            final List<StackValue> successStack = List.copyOf(stack);
            BytecodeToIRInvokeSupport.routePendingPlatformException(classFile, method, instruction, instructions, stack,
                pendingExceptionHandlerStacks, sourceLines, "java/lang/NegativeArraySizeException",
                IrExpression.objectCall("javan_string_value_of_int", List.of(length)));
            instructions.add(IrInstruction.label(success));
            stack.addAll(successStack);
        }
        final List<String> arrays = new ArrayList<>();
        final List<String> indices = new ArrayList<>();
        for (int dimension = 0; dimension < dimensions; dimension++) {
            final String array = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            arrays.add(array);
            final String arrayType = descriptor.substring(dimension);
            final IrExpression length = lengths.get(dimension);
            final IrExpression allocation;
            if (arrayType.length() == 2) {
                allocation = switch (arrayType.charAt(1)) {
                    case 'Z' -> IrExpression.booleanArrayAllocation(length);
                    case 'B' -> IrExpression.byteArrayAllocation(length);
                    case 'C' -> IrExpression.charArrayAllocation(length);
                    case 'S' -> IrExpression.shortArrayAllocation(length);
                    case 'I' -> IrExpression.intArrayAllocation(length);
                    case 'J' -> IrExpression.longArrayAllocation(length);
                    case 'F' -> IrExpression.floatArrayAllocation(length);
                    case 'D' -> IrExpression.doubleArrayAllocation(length);
                    default -> throw unsupported(classFile, method, instruction);
                };
            } else {
                allocation = IrExpression.objectArrayAllocation(length, arrayType.replace('/', '.'));
            }
            instructions.add(IrInstruction.assignObject(array, allocation));
            if (dimension > 0) {
                instructions.add(IrInstruction.assignArrayObject(IrExpression.objectLocal(arrays.get(dimension - 1)),
                    IrExpression.intLocal(indices.get(dimension - 1)), IrExpression.objectLocal(array)));
            }
            if (dimension + 1 < dimensions) {
                final String index = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
                indices.add(index);
                instructions.add(IrInstruction.assignInt(index, IrExpression.intLiteral(0)));
                instructions.add(IrInstruction.label("label_multi_array_start_" + instruction.offset() + "_" + dimension));
                instructions.add(IrInstruction.branchIf("label_multi_array_end_" + instruction.offset() + "_" + dimension,
                    IrExpression.intComparison(">=", IrExpression.intLocal(index), length)));
            }
        }
        for (int dimension = dimensions - 2; dimension >= 0; dimension--) {
            final String index = indices.get(dimension);
            instructions.add(IrInstruction.assignInt(index,
                IrExpression.intBinary("+", IrExpression.intLocal(index), IrExpression.intLiteral(1))));
            instructions.add(IrInstruction.jump("label_multi_array_start_" + instruction.offset() + "_" + dimension));
            instructions.add(IrInstruction.label("label_multi_array_end_" + instruction.offset() + "_" + dimension));
        }
        stack.add(StackValue.objectExpression(IrExpression.objectLocal(arrays.getFirst())));
    }

    static void newObjectArray(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks,
        final SourceLineIndex sourceLines
    ) {
        final IrExpression length = checkedArrayLength(
            classFile,
            method,
            instruction,
            instructions,
            stack,
            localDeclarations,
            pendingExceptionHandlerStacks,
            sourceLines
        );
        final String componentJvmName = instruction.className().orElseThrow();
        final String localName = "object" + localDeclarations.size();
        localDeclarations.put(Integer.MIN_VALUE + localDeclarations.size(), new IrLocal(IrType.OBJECT, localName));
        final IrExpression local = IrExpression.objectLocal(localName);
        instructions.add(IrInstruction.assignObject(
            localName,
            IrExpression.objectArrayAllocation(length, objectArrayBinaryName(componentJvmName))
        ));
        stack.add(StackValue.objectExpression(local));
    }

    private static String objectArrayBinaryName(final String componentJvmName) {
        final String componentBinaryName = BytecodeToIRDynamicSupport.binaryClassName(componentJvmName);
        if (componentJvmName.startsWith("[")) {
            return "[" + componentBinaryName;
        }
        return "[L" + componentBinaryName + ";";
    }

    static void newPrimitiveArray(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks,
        final SourceLineIndex sourceLines
    ) {
        if (instruction.operands().length == 0) {
            throw unsupported(classFile, method, instruction);
        }
        final IrExpression length = checkedArrayLength(
            classFile,
            method,
            instruction,
            instructions,
            stack,
            localDeclarations,
            pendingExceptionHandlerStacks,
            sourceLines
        );
        final String localName = "object" + localDeclarations.size();
        localDeclarations.put(Integer.MIN_VALUE + localDeclarations.size(), new IrLocal(IrType.OBJECT, localName));
        final IrExpression local = IrExpression.objectLocal(localName);
        instructions.add(IrInstruction.assignObject(localName, primitiveArrayAllocation(classFile, method, instruction, length)));
        stack.add(StackValue.objectExpression(local));
    }

    private static IrExpression checkedArrayLength(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks,
        final SourceLineIndex sourceLines
    ) {
        final IrExpression length = popInt(classFile, method, stack);
        if (length.kind() == IrExpression.Kind.INT_LITERAL && Integer.parseInt(length.value()) >= 0) {
            return length;
        }
        final int lengthLocalIndex = localDeclarations.size();
        final String lengthLocalName = "int" + lengthLocalIndex;
        localDeclarations.put(
            Integer.MIN_VALUE + lengthLocalIndex,
            new IrLocal(IrType.INT, lengthLocalName)
        );
        instructions.add(IrInstruction.assignInt(lengthLocalName, length));
        final IrExpression checkedLength = IrExpression.intLocal(lengthLocalName);
        final String successLabel = "label_array_length_non_negative_" + instruction.offset() + "_" + lengthLocalIndex;
        instructions.add(IrInstruction.branchIf(
            successLabel,
            IrExpression.intComparison(">=", checkedLength, IrExpression.intLiteral(0))
        ));
        final List<StackValue> successStack = List.copyOf(stack);
        BytecodeToIRInvokeSupport.routePendingPlatformException(
            classFile,
            method,
            instruction,
            instructions,
            stack,
            pendingExceptionHandlerStacks,
            sourceLines,
            "java/lang/NegativeArraySizeException",
            IrExpression.objectCall("javan_string_value_of_int", List.of(checkedLength))
        );
        instructions.add(IrInstruction.label(successLabel));
        stack.addAll(successStack);
        return checkedLength;
    }

    static IrExpression primitiveArrayAllocation(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final IrExpression length
    ) {
        final int type = unsigned(instruction.operands()[0]);
        if (type == 4) {
            return IrExpression.booleanArrayAllocation(length);
        }
        if (type == 8) {
            return IrExpression.byteArrayAllocation(length);
        }
        if (type == 5) {
            return IrExpression.charArrayAllocation(length);
        }
        if (type == 6) {
            return IrExpression.floatArrayAllocation(length);
        }
        if (type == 7) {
            return IrExpression.doubleArrayAllocation(length);
        }
        if (type == 9) {
            return IrExpression.shortArrayAllocation(length);
        }
        if (type == 10) {
            return IrExpression.intArrayAllocation(length);
        }
        if (type == 11) {
            return IrExpression.longArrayAllocation(length);
        }
        throw unsupported(classFile, method, instruction);
    }

    static void loadObjectArray(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        final IrExpression index = popInt(classFile, method, stack);
        final StackValue array = popObjectValue(classFile, method, instruction, stack);
        IrExpression arrayExpression = stackValueExpression(array);
        if (!isRepeatableDuplicateExpression(arrayExpression, Map.of())) {
            final String arrayLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            instructions.add(IrInstruction.assignObject(arrayLocal, arrayExpression));
            arrayExpression = IrExpression.objectLocal(arrayLocal);
        }
        IrExpression indexExpression = index;
        if (!isRepeatableDuplicateExpression(indexExpression, Map.of())) {
            final String indexLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
            instructions.add(IrInstruction.assignInt(indexLocal, indexExpression));
            indexExpression = IrExpression.intLocal(indexLocal);
        }
        final String resultLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
        instructions.add(IrInstruction.assignObject(
            resultLocal,
            IrExpression.objectCall(
                "javan_object_array_get_pending",
                List.of(arrayExpression, indexExpression)
            )
        ));
        final IrExpression loaded = IrExpression.objectLocal(resultLocal);
        if (array.throwable().isPresent() && array.throwable().orElseThrow().arrayDepth() > 0) {
            final ThrowableValue element = array.throwable().orElseThrow();
            if (element.arrayDepth() == 1) {
                stack.add(StackValue.throwable(
                    element.upperBound(), element.possibleTypes(), element.generatedObject(), loaded
                ));
            } else {
                stack.add(new StackValue(
                    StackKind.OBJECT,
                    Optional.of(new ThrowableValue(
                        element.upperBound(),
                        element.possibleTypes(),
                        element.generatedObject(),
                        element.arrayDepth() - 1
                    )),
                    Optional.of(loaded),
                    Optional.empty()
                ));
            }
        } else {
            stack.add(StackValue.objectExpression(loaded));
        }
    }

    static void loadIntArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        IrExpression index = popInt(classFile, method, stack);
        IrExpression array = popObject(classFile, method, stack);
        if (!isRepeatableDuplicateExpression(array, Map.of())) {
            final String arrayLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            instructions.add(IrInstruction.assignObject(arrayLocal, array));
            array = IrExpression.objectLocal(arrayLocal);
        }
        if (!stableArrayIndex(index)) {
            final String indexLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
            instructions.add(IrInstruction.assignInt(indexLocal, index));
            index = IrExpression.intLocal(indexLocal);
        }
        final String resultLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
        instructions.add(IrInstruction.assignInt(resultLocal, IrExpression.pendingIntArrayLoad(array, index)));
        stack.add(StackValue.intExpression(IrExpression.intLocal(resultLocal)));
    }

    static void loadLongArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        IrExpression index = popInt(classFile, method, stack);
        IrExpression array = popObject(classFile, method, stack);
        if (!isRepeatableDuplicateExpression(array, Map.of())) {
            final String arrayLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            instructions.add(IrInstruction.assignObject(arrayLocal, array));
            array = IrExpression.objectLocal(arrayLocal);
        }
        if (!stableArrayIndex(index)) {
            final String indexLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
            instructions.add(IrInstruction.assignInt(indexLocal, index));
            index = IrExpression.intLocal(indexLocal);
        }
        final int resultLocalIndex = localDeclarations.size();
        final String resultLocal = "long" + resultLocalIndex;
        localDeclarations.put(
            Integer.MIN_VALUE + resultLocalIndex,
            new IrLocal(IrType.LONG, resultLocal)
        );
        instructions.add(IrInstruction.assignLong(resultLocal, IrExpression.pendingLongArrayLoad(array, index)));
        stack.add(StackValue.longExpression(IrExpression.longLocal(resultLocal)));
    }

    static boolean stableArrayIndex(final IrExpression index) {
        final boolean stableBinaryIndex = index.kind() == IrExpression.Kind.INT_BINARY
            && switch (index.value()) {
                case "+", "-", "*", "&", "|", "^" -> true;
                default -> false;
            }
                && isRepeatableDuplicateExpression(index.arguments().get(0), Map.of())
                && isRepeatableDuplicateExpression(index.arguments().get(1), Map.of());
        return isRepeatableDuplicateExpression(index, Map.of()) || stableBinaryIndex;
    }

    static void loadFloatArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        IrExpression index = popInt(classFile, method, stack);
        IrExpression array = popObject(classFile, method, stack);
        if (!isRepeatableDuplicateExpression(array, Map.of())) {
            final String arrayLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            instructions.add(IrInstruction.assignObject(arrayLocal, array));
            array = IrExpression.objectLocal(arrayLocal);
        }
        if (!stableArrayIndex(index)) {
            final String indexLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
            instructions.add(IrInstruction.assignInt(indexLocal, index));
            index = IrExpression.intLocal(indexLocal);
        }
        final int resultLocalIndex = localDeclarations.size();
        final String resultLocal = "float" + resultLocalIndex;
        localDeclarations.put(
            Integer.MIN_VALUE + resultLocalIndex,
            new IrLocal(IrType.FLOAT, resultLocal)
        );
        instructions.add(IrInstruction.assignFloat(resultLocal, IrExpression.pendingFloatArrayLoad(array, index)));
        stack.add(StackValue.floatExpression(IrExpression.floatLocal(resultLocal)));
    }

    static void loadDoubleArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        IrExpression index = popInt(classFile, method, stack);
        IrExpression array = popObject(classFile, method, stack);
        if (!isRepeatableDuplicateExpression(array, Map.of())) {
            final String arrayLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            instructions.add(IrInstruction.assignObject(arrayLocal, array));
            array = IrExpression.objectLocal(arrayLocal);
        }
        if (!stableArrayIndex(index)) {
            final String indexLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
            instructions.add(IrInstruction.assignInt(indexLocal, index));
            index = IrExpression.intLocal(indexLocal);
        }
        final int resultLocalIndex = localDeclarations.size();
        final String resultLocal = "double" + resultLocalIndex;
        localDeclarations.put(
            Integer.MIN_VALUE + resultLocalIndex,
            new IrLocal(IrType.DOUBLE, resultLocal)
        );
        instructions.add(IrInstruction.assignDouble(resultLocal, IrExpression.pendingDoubleArrayLoad(array, index)));
        stack.add(StackValue.doubleExpression(IrExpression.doubleLocal(resultLocal)));
    }

    static void loadNarrowArray(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        IrExpression index = popInt(classFile, method, stack);
        IrExpression array = popObject(classFile, method, stack);
        if (!isRepeatableDuplicateExpression(array, Map.of())) {
            final String arrayLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            instructions.add(IrInstruction.assignObject(arrayLocal, array));
            array = IrExpression.objectLocal(arrayLocal);
        }
        if (!stableArrayIndex(index)) {
            final String indexLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
            instructions.add(IrInstruction.assignInt(indexLocal, index));
            index = IrExpression.intLocal(indexLocal);
        }
        final String resultLocal = BytecodeToIRDynamicSupport.newIntLocal(localDeclarations);
        final IrExpression load;
        if (instruction.opcode() == 51) {
            load = IrExpression.pendingByteArrayLoad(array, index);
        } else if (instruction.opcode() == 52) {
            load = IrExpression.pendingCharArrayLoad(array, index);
        } else {
            load = IrExpression.pendingShortArrayLoad(array, index);
        }
        instructions.add(IrInstruction.assignInt(resultLocal, load));
        stack.add(StackValue.intExpression(IrExpression.intLocal(resultLocal)));
    }

    static void storeObjectArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popObject(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignArrayObject(array, index, value));
    }

    static void storeIntArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popInt(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignPendingArrayInt(array, index, value));
    }

    static void storeLongArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popLong(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignPendingArrayLong(array, index, value));
    }

    static void storeFloatArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popFloat(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignPendingArrayFloat(array, index, value));
    }

    static void storeDoubleArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popDouble(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignPendingArrayDouble(array, index, value));
    }

    static void storeByteArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popInt(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignPendingArrayByte(array, index, value));
    }

    static void storeShortArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popInt(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignPendingArrayShort(array, index, value));
    }

    static void storeCharArray(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        final IrExpression value = popInt(classFile, method, stack);
        final IrExpression index = popInt(classFile, method, stack);
        final IrExpression array = popObject(classFile, method, stack);
        instructions.add(IrInstruction.assignPendingArrayChar(array, index, value));
    }

    static void arrayLength(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<Integer, StackValue> pendingExceptionHandlerStacks,
        final SourceLineIndex sourceLines
    ) {
        final StackValue array = popObjectValue(classFile, method, instruction, stack);
        IrExpression arrayExpression = stackValueExpression(array);
        if (!isRepeatableDuplicateExpression(arrayExpression, Map.of())) {
            final String arrayLocal = BytecodeToIRDynamicSupport.newObjectLocal(localDeclarations);
            instructions.add(IrInstruction.assignObject(arrayLocal, arrayExpression));
            arrayExpression = IrExpression.objectLocal(arrayLocal);
        }
        final String successLabel = "label_array_length_non_null_" + instruction.offset();
        instructions.add(IrInstruction.branchIf(
            successLabel,
            IrExpression.objectComparison("!=", arrayExpression, IrExpression.objectNull())
        ));
        final List<StackValue> successStack = List.copyOf(stack);
        BytecodeToIRInvokeSupport.routePendingPlatformException(
            classFile,
            method,
            instruction,
            instructions,
            stack,
            pendingExceptionHandlerStacks,
            sourceLines,
            "java/lang/NullPointerException",
            IrExpression.objectNull()
        );
        instructions.add(IrInstruction.label(successLabel));
        stack.addAll(successStack);
        stack.add(StackValue.intExpression(IrExpression.arrayLength(arrayExpression)));
    }











    static void incrementInt(
        final ClassFile classFile,
        final MethodInfo method,
        final List<IrInstruction> instructions,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final Instruction instruction
    ) {
        final int slot = unsigned(instruction.operands()[0]);
        final int amount = signedByte(instruction.operands()[1]);
        final IrExpression target = localOrCreate(locals, localDeclarations, slot, IrType.INT);
        instructions.add(IrInstruction.assignInt(
            target.value(),
            IrExpression.intBinary("+", target, IrExpression.intLiteral(amount))
        ));
    }
































    static IrExpression popInt(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        return popInt(classFile, method, firstInstruction(method), stack);
    }

    static IrExpression popInt(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<StackValue> stack
    ) {
        final StackValue value = popTyped(classFile, method, instruction, stack, StackKind.INT, "int");
        return value.expression().orElseThrow();
    }

    static IrExpression popObject(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        return popObject(classFile, method, firstInstruction(method), stack);
    }

    static IrExpression popObject(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<StackValue> stack
    ) {
        final StackValue value = popObjectValue(classFile, method, instruction, stack);
        if (value.kind() == StackKind.CAUGHT_THROWABLE && value.throwableType().isEmpty()) {
            throw unsupportedCaughtThrowableEscape(classFile, method, instruction);
        }
        return stackValueExpression(value);
    }

    static StackValue popObjectValue(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<StackValue> stack
    ) {
        if (stack.isEmpty()) {
            throw invalidStack(classFile, method, instruction, "An object value was expected on the bytecode stack.");
        }
        final StackValue value = pop(stack);
        if (BytecodeToIRControlFlowSupport.isObjectLike(value.kind())) {
            if (value.kind() == StackKind.PRINT_STREAM) {
                return StackValue.objectExpression(IrExpression.objectCall("javan_system_out", List.of()));
            }
            if (value.kind() == StackKind.ERROR_PRINT_STREAM) {
                return StackValue.objectExpression(IrExpression.objectCall("javan_system_err", List.of()));
            }
            return value;
        }
        throw invalidStack(classFile, method, instruction, wrongStackTypeReason("object", value.kind()));
    }

    static IrExpression popLong(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        return popLong(classFile, method, firstInstruction(method), stack);
    }

    static IrExpression popLong(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<StackValue> stack
    ) {
        final StackValue value = popTyped(classFile, method, instruction, stack, StackKind.LONG, "long");
        return value.expression().orElseThrow();
    }

    static IrExpression popFloat(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        return popFloat(classFile, method, firstInstruction(method), stack);
    }

    static IrExpression popFloat(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<StackValue> stack
    ) {
        final StackValue value = popTyped(classFile, method, instruction, stack, StackKind.FLOAT, "float");
        return value.expression().orElseThrow();
    }

    static IrExpression popDouble(final ClassFile classFile, final MethodInfo method, final List<StackValue> stack) {
        return popDouble(classFile, method, firstInstruction(method), stack);
    }

    static IrExpression popDouble(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<StackValue> stack
    ) {
        final StackValue value = popTyped(classFile, method, instruction, stack, StackKind.DOUBLE, "double");
        return value.expression().orElseThrow();
    }

    static StackValue popTyped(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<StackValue> stack,
        final StackKind expected,
        final String expectedName
    ) {
        if (stack.isEmpty()) {
            throw invalidStack(classFile, method, instruction, "Expected " + expectedName + " value on the bytecode stack, but stack was empty.");
        }
        final StackValue value = pop(stack);
        if (value.kind() == expected) {
            return value;
        }
        throw invalidStack(classFile, method, instruction, wrongStackTypeReason(expectedName, value.kind()));
    }

    static String wrongStackTypeReason(final String expectedName, final StackKind actual) {
        return "Expected " + expectedName + " value on the bytecode stack, but found " + stackKindName(actual) + ".";
    }

    static String stackKindName(final StackKind kind) {
        return Strings2.toAsciiLowerCase(kind.name()).replace('_', ' ');
    }

    static IrExpression stackValueExpression(final StackValue value) {
        if (value.kind() == StackKind.PRINT_STREAM) {
            return IrExpression.objectCall("javan_system_out", List.of());
        }
        if (value.kind() == StackKind.ERROR_PRINT_STREAM) {
            return IrExpression.objectCall("javan_system_err", List.of());
        }
        return value.expression().orElseThrow();
    }

    static Instruction firstInstruction(final MethodInfo method) {
        return method.code().orElseThrow().instructions().getFirst();
    }

    static void discardTop(final List<IrInstruction> instructions, final List<StackValue> stack) {
        discardValue(instructions, pop(stack));
    }

    private static void discardTopTwoSlots(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack
    ) {
        if (stack.isEmpty()) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "pop2 requires either one category-2 value or two category-1 values."
            );
        }
        final StackValue top = stack.getLast();
        if (isCategoryTwo(top.kind())) {
            pop(stack);
            discardValue(instructions, top);
            return;
        }
        if (stack.size() < 2) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "pop2 requires two category-1 values, but only one is available."
            );
        }
        final StackValue lower = stack.get(stack.size() - 2);
        if (isCategoryTwo(lower.kind())) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "pop2 cannot pair a category-1 top value with a category-2 value beneath it."
            );
        }
        pop(stack);
        pop(stack);
        discardValue(instructions, lower);
        if (top != lower) {
            discardValue(instructions, top);
        }
    }

    private static void discardValue(final List<IrInstruction> instructions, final StackValue value) {
        if (value.expression().isPresent()) {
            final IrExpression expression = value.expression().orElseThrow();
            if (expression.kind() == IrExpression.Kind.CALL) {
                if (expression.type() == IrType.OBJECT) {
                    instructions.add(IrInstruction.discardCall(expression));
                } else {
                    instructions.add(IrInstruction.callStaticVoid(expression.value(), expression.arguments()));
                }
            }
        }
    }

    private static void duplicateTopSlotUnderOneSlot(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        if (stack.size() < 2) {
            throw invalidStack(classFile, method, instruction, "dup_x1 requires two category-1 values.");
        }
        final int topIndex = stack.size() - 1;
        final int lowerIndex = topIndex - 1;
        final StackValue top = stack.get(topIndex);
        final StackValue lower = stack.get(lowerIndex);
        if (isCategoryTwo(top.kind()) || isCategoryTwo(lower.kind())) {
            throw invalidStack(classFile, method, instruction, "dup_x1 requires two category-1 values.");
        }
        requireMaterializableDuplicateValue(classFile, method, instruction, lower);
        requireMaterializableDuplicateValue(classFile, method, instruction, top);
        final StackValue materializedLower =
            materializeDuplicateValueIfNeeded(lower, instructions, locals, localDeclarations);
        final StackValue materializedTop = top == lower
            ? materializedLower
            : materializeDuplicateValueIfNeeded(top, instructions, locals, localDeclarations);
        stack.set(lowerIndex, materializedTop);
        stack.set(topIndex, materializedLower);
        stack.add(materializedTop);
    }

    private static void duplicateTopSlotUnderTwoSlots(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        if (stack.size() < 2) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "dup_x2 requires a category-1 top value above either one category-2 value or two category-1 values."
            );
        }
        final int topIndex = stack.size() - 1;
        final int lowerIndex = topIndex - 1;
        final StackValue top = stack.get(topIndex);
        final StackValue lower = stack.get(lowerIndex);
        if (isCategoryTwo(top.kind())) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "dup_x2 requires a category-1 top value, but found " + stackKindName(top.kind()) + "."
            );
        }
        if (isCategoryTwo(lower.kind())) {
            requireMaterializableDuplicateValue(classFile, method, instruction, lower);
            requireMaterializableDuplicateValue(classFile, method, instruction, top);
            final StackValue materializedLower =
                materializeDuplicateValueIfNeeded(lower, instructions, locals, localDeclarations);
            final StackValue materializedTop = top == lower
                ? materializedLower
                : materializeDuplicateValueIfNeeded(top, instructions, locals, localDeclarations);
            stack.set(lowerIndex, materializedTop);
            stack.set(topIndex, materializedLower);
            stack.add(materializedTop);
            return;
        }
        if (stack.size() < 3) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "dup_x2 requires two category-1 values beneath its category-1 top value, but only one is available."
            );
        }
        final int bottomIndex = lowerIndex - 1;
        final StackValue bottom = stack.get(bottomIndex);
        if (isCategoryTwo(bottom.kind())) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "dup_x2 cannot use a category-2 value beneath a category-1 intermediate value."
            );
        }
        requireMaterializableDuplicateValue(classFile, method, instruction, bottom);
        requireMaterializableDuplicateValue(classFile, method, instruction, lower);
        requireMaterializableDuplicateValue(classFile, method, instruction, top);
        final StackValue materializedBottom =
            materializeDuplicateValueIfNeeded(bottom, instructions, locals, localDeclarations);
        final StackValue materializedLower = lower == bottom
            ? materializedBottom
            : materializeDuplicateValueIfNeeded(lower, instructions, locals, localDeclarations);
        final StackValue materializedTop = top == bottom
            ? materializedBottom
            : top == lower
                ? materializedLower
                : materializeDuplicateValueIfNeeded(top, instructions, locals, localDeclarations);
        stack.set(bottomIndex, materializedTop);
        stack.set(lowerIndex, materializedBottom);
        stack.set(topIndex, materializedLower);
        stack.add(materializedTop);
    }

    private static void duplicateTopTwoSlots(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        if (stack.isEmpty()) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "dup2 requires either one category-2 value or two category-1 values."
            );
        }
        final int topIndex = stack.size() - 1;
        final StackValue top = stack.get(topIndex);
        requireMaterializableDuplicateValue(classFile, method, instruction, top);
        if (isCategoryTwo(top.kind())) {
            final StackValue materializedTop =
                materializeDuplicateValueIfNeeded(top, instructions, locals, localDeclarations);
            stack.set(topIndex, materializedTop);
            stack.add(materializedTop);
            return;
        }
        if (stack.size() < 2) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "dup2 requires two category-1 values, but only one is available."
            );
        }
        final int lowerIndex = topIndex - 1;
        final StackValue lower = stack.get(lowerIndex);
        if (isCategoryTwo(lower.kind())) {
            throw invalidStack(
                classFile,
                method,
                instruction,
                "dup2 cannot pair a category-1 top value with a category-2 value beneath it."
            );
        }
        requireMaterializableDuplicateValue(classFile, method, instruction, lower);
        final StackValue materializedLower =
            materializeDuplicateValueIfNeeded(lower, instructions, locals, localDeclarations);
        final StackValue materializedTop = top == lower
            ? materializedLower
            : materializeDuplicateValueIfNeeded(top, instructions, locals, localDeclarations);
        stack.set(lowerIndex, materializedLower);
        stack.set(topIndex, materializedTop);
        stack.add(materializedLower);
        stack.add(materializedTop);
    }

    private static void requireMaterializableDuplicateValue(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final StackValue value
    ) {
        if (isMaterializableDuplicateStackKind(value.kind()) && hasMaterializableDuplicateExpression(value)) {
            return;
        }
        throw invalidStack(
            classFile,
            method,
            instruction,
            instruction.mnemonic() + " cannot duplicate deferred compiler value " + stackKindName(value.kind()) + "."
        );
    }

    private static boolean hasMaterializableDuplicateExpression(final StackValue value) {
        return value.expression().isPresent()
            || value.dynamicLambda().isPresent()
            || value.kind() == StackKind.PRINT_STREAM
            || value.kind() == StackKind.ERROR_PRINT_STREAM;
    }

    private static StackValue materializeDuplicateValueIfNeeded(
        final StackValue value,
        final List<IrInstruction> instructions,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations
    ) {
        if (value.dynamicLambda().isPresent()) {
            return value;
        }
        final IrExpression expression = stackValueExpression(value);
        if (isRepeatableDuplicateExpression(expression, locals)) {
            return value;
        }
        final IrType type = BytecodeToIRControlFlowSupport.stackKindType(value.kind());
        final String localName = "stackDup" + localDeclarations.size();
        final IrLocal local = new IrLocal(type, localName);
        localDeclarations.put(Integer.MIN_VALUE + localDeclarations.size(), local);
        instructions.add(BytecodeToIRControlFlowSupport.assignLocal(value.kind(), localName, expression));
        final IrExpression materializedExpression = localExpression(type, local);
        if (value.kind() == StackKind.PRINT_STREAM || value.kind() == StackKind.ERROR_PRINT_STREAM) {
            return StackValue.objectExpression(materializedExpression);
        }
        return new StackValue(value.kind(), value.throwable(), Optional.of(materializedExpression), value.dynamicLambda());
    }

    private static boolean isNonThrowingMathIntrinsic(final Instruction instruction) {
        if (instruction.opcode() != 184 || instruction.methodRef().isEmpty()) {
            return false;
        }
        final MethodRef method = instruction.methodRef().orElseThrow();
        if (!"java/lang/Math".equals(method.owner()) || !JdkCallSupport.isSupported(method)) {
            return false;
        }
        final String name = method.name();
        return "abs".equals(name) || "round".equals(name) || "floor".equals(name) || "ceil".equals(name)
            || "atan2".equals(name) || "min".equals(name) || "max".equals(name);
    }

    private static boolean containsNontrivialDeferredValue(final List<StackValue> stack, final int endIndex) {
        for (int index = 0; index < endIndex; index++) {
            final StackValue value = stack.get(index);
            if (value.expression().isEmpty()) {
                continue;
            }
            final IrExpression.Kind kind = value.expression().orElseThrow().kind();
            if (kind != IrExpression.Kind.LOCAL && kind != IrExpression.Kind.INT_LITERAL
                && kind != IrExpression.Kind.LONG_LITERAL && kind != IrExpression.Kind.FLOAT_LITERAL
                && kind != IrExpression.Kind.DOUBLE_LITERAL && kind != IrExpression.Kind.OBJECT_NULL
                && kind != IrExpression.Kind.STRING_LITERAL) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsDeferredStaticField(final List<StackValue> stack, final int endIndex) {
        for (int index = 0; index < endIndex; index++) {
            final StackValue value = stack.get(index);
            if (value.expression().isPresent() && containsStaticField(value.expression().orElseThrow())) {
                return true;
            }
        }
        return false;
    }

    private static boolean containsStaticField(final IrExpression expression) {
        final IrExpression.Kind kind = expression.kind();
        if (kind == IrExpression.Kind.STATIC_FIELD_INT || kind == IrExpression.Kind.STATIC_FIELD_LONG
            || kind == IrExpression.Kind.STATIC_FIELD_FLOAT || kind == IrExpression.Kind.STATIC_FIELD_DOUBLE
            || kind == IrExpression.Kind.STATIC_FIELD_OBJECT) {
            return true;
        }
        for (final IrExpression argument : expression.arguments()) {
            if (containsStaticField(argument)) {
                return true;
            }
        }
        return false;
    }

    static void snapshotTopOperand(
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final Map<String, IrDispatch> dispatches,
        final Map<String, List<String>> transportedThrowableTypes
    ) {
        if (stack.isEmpty()) {
            return;
        }
        final int index = stack.size() - 1;
        final StackValue value = stack.get(index);
        if (!isMaterializableDuplicateStackKind(value.kind()) || !hasMaterializableDuplicateExpression(value)) {
            return;
        }
        final Set<String> possibleTypes = new LinkedHashSet<>();
        collectTransportedThrowableTypes(stackValueExpression(value), dispatches, transportedThrowableTypes, possibleTypes);
        if (!possibleTypes.isEmpty()) {
            stack.set(index, materializeDuplicateValueIfNeeded(value, instructions, locals, localDeclarations));
        }
    }

    private static void snapshotOperandStack(
        final List<IrInstruction> instructions,
        final List<StackValue> stack,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final boolean preserveReadOnlyValues
    ) {
        final List<StackValue> originalStack = new ArrayList<>(stack);
        for (int index = 0; index < stack.size(); index++) {
            final StackValue value = originalStack.get(index);
            final int aliasIndex = earlierIdentityIndex(originalStack, index, value);
            if (aliasIndex >= 0) {
                stack.set(index, stack.get(aliasIndex));
                continue;
            }
            if (!isMaterializableDuplicateStackKind(value.kind()) || !hasMaterializableDuplicateExpression(value)) {
                continue;
            }
            if (preserveReadOnlyValues && index + 1 < originalStack.size()
                && value.dynamicLambda().isEmpty()
                && isRepeatableDuplicateExpression(stackValueExpression(value), Map.of())) {
                continue;
            }
            stack.set(
                index,
                materializeDuplicateValueIfNeeded(value, instructions, locals, localDeclarations)
            );
        }
    }

    private static int earlierIdentityIndex(
        final List<StackValue> values,
        final int endIndex,
        final StackValue target
    ) {
        for (int index = 0; index < endIndex; index++) {
            if (values.get(index) == target) {
                return index;
            }
        }
        return -1;
    }

    static int lastMaterializingDuplicateOffset(final List<Instruction> instructions) {
        for (int index = instructions.size() - 1; index >= 0; index--) {
            if (instructions.get(index).opcode() == 90 || instructions.get(index).opcode() == 91
                || instructions.get(index).opcode() == 92) {
                return instructions.get(index).offset();
            }
        }
        return -1;
    }

    private static boolean isRepeatableDuplicateExpression(
        final IrExpression expression,
        final Map<Integer, IrExpression> locals
    ) {
        return switch (expression.kind()) {
            case INT_LITERAL, LONG_LITERAL, FLOAT_LITERAL, DOUBLE_LITERAL, OBJECT_NULL, STRING_LITERAL -> true;
            case LOCAL -> !locals.containsValue(expression);
            default -> false;
        };
    }

    private static boolean isMaterializableDuplicateStackKind(final StackKind kind) {
        return kind == StackKind.INT
            || kind == StackKind.LONG
            || kind == StackKind.FLOAT
            || kind == StackKind.DOUBLE
            || kind == StackKind.LAMBDA_FUNCTION
            || kind == StackKind.LAMBDA_PREDICATE
            || kind == StackKind.LAMBDA_SUPPLIER
            || BytecodeToIRControlFlowSupport.isObjectLike(kind);
    }

    private static boolean isCategoryTwo(final StackKind kind) {
        return kind == StackKind.LONG || kind == StackKind.DOUBLE;
    }

    static IrExpression local(
        final ClassFile classFile,
        final MethodInfo method,
        final Map<Integer, IrExpression> locals,
        final int slot,
        final IrType type
    ) {
        final IrExpression value = locals.get(slot);
        if (value != null && value.type() == type) {
            return value;
        }
        throw new DiagnosticException(Diagnostic.error(
            "JAVAN042",
            "unsupported or uninitialized local variable",
            classFile.name(),
                method.name() + method.descriptor(),
                "slot " + slot,
                "The current backend only tracks initialized profile locals in supported reachable code.",
                "Keep local variables to supported primitive values and exact object references for this version."
        ));
    }

    static StackValue localObjectValue(
        final ClassFile classFile,
        final MethodInfo method,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, StackKind> objectLocalKinds,
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes,
        final int slot
    ) {
        return localObjectValue(
            classFile,
            method,
            locals,
            objectLocalKinds,
            objectLocalThrowableTypes,
            new HashMap<>(),
            slot
        );
    }

    static StackValue localObjectValue(
        final ClassFile classFile,
        final MethodInfo method,
        final Map<Integer, IrExpression> locals,
        final Map<Integer, StackKind> objectLocalKinds,
        final Map<Integer, ThrowableValue> objectLocalThrowableTypes,
        final Map<Integer, DynamicLambda> objectLocalLambdas,
        final int slot
    ) {
        final DynamicLambda lambda = objectLocalLambdas.get(slot);
        if (lambda != null) {
            final StackKind kind = objectLocalKinds.getOrDefault(slot, StackKind.OBJECT);
            if (kind == StackKind.LAMBDA_FUNCTION) {
                return StackValue.lambdaFunction(lambda);
            }
            if (kind == StackKind.LAMBDA_PREDICATE) {
                return StackValue.lambdaPredicate(lambda);
            }
            if (kind == StackKind.LAMBDA_SUPPLIER) {
                return StackValue.lambdaSupplier(lambda);
            }
            throw new IllegalStateException("Unsupported lambda local kind: " + kind);
        }
        final IrExpression expression = local(classFile, method, locals, slot, IrType.OBJECT);
        final StackKind kind = objectLocalKinds.getOrDefault(slot, StackKind.OBJECT);
        if (kind == StackKind.CAUGHT_THROWABLE) {
            final ThrowableValue throwable = objectLocalThrowableTypes.get(slot);
            return throwable == null
                ? StackValue.caughtThrowable(expression)
                : new StackValue(
                    StackKind.CAUGHT_THROWABLE,
                    Optional.of(throwable),
                    Optional.of(expression),
                    Optional.empty()
                );
        }
        if (kind == StackKind.OBJECT) {
            final ThrowableValue throwable = objectLocalThrowableTypes.get(slot);
            if (throwable != null) {
                return new StackValue(
                    StackKind.OBJECT,
                    Optional.of(throwable),
                    Optional.of(expression),
                    Optional.empty()
                );
            }
        }
        return BytecodeToIRControlFlowSupport.stackValue(kind, expression);
    }

    static IrExpression localOrCreate(
        final Map<Integer, IrExpression> locals,
        final Map<Integer, IrLocal> localDeclarations,
        final int slot,
        final IrType type
    ) {
        final IrExpression existing = locals.get(slot);
        if (existing != null) {
            if (existing.type() == type) {
                return existing;
            }
        }
        final IrLocal local = new IrLocal(type, localName(slot, type, localDeclarations.size()));
        localDeclarations.put(Integer.MIN_VALUE + localDeclarations.size(), local);
        final IrExpression expression = localExpression(type, local);
        locals.put(slot, expression);
        return expression;
    }

    static void updateObjectLocalKind(
        final Map<Integer, StackKind> objectLocalKinds,
        final int slot,
        final StackKind kind
    ) {
        if (kind == StackKind.CAUGHT_THROWABLE
            || kind == StackKind.SOCKET_INPUT_STREAM
            || kind == StackKind.RESOURCE_INPUT_STREAM
            || kind == StackKind.HTTP_EXCHANGE_INPUT_STREAM
            || kind == StackKind.SOCKET_OUTPUT_STREAM
            || kind == StackKind.HTTP_EXCHANGE_OUTPUT_STREAM
            || kind == StackKind.VIRTUAL_THREAD_BUILDER
            || kind == StackKind.VIRTUAL_THREAD_FACTORY
            || kind == StackKind.VIRTUAL_THREAD_EXECUTOR
            || kind == StackKind.THREAD_FUTURE
            || kind == StackKind.SCHEDULED_THREAD_POOL_EXECUTOR) {
            objectLocalKinds.put(slot, kind);
            return;
        }
        objectLocalKinds.put(slot, StackKind.OBJECT);
    }

    static String localName(final int slot, final IrType type, final int ordinal) {
        if (ordinal == 0) {
            return "local" + slot;
        }
        return "local" + slot + "_" + Strings2.toAsciiLowerCase(type.name()) + "_" + ordinal;
    }

    static IrExpression localExpression(final IrType type, final IrLocal local) {
        if (type == IrType.INT) {
            return IrExpression.intLocal(local.name());
        }
        if (type == IrType.LONG) {
            return IrExpression.longLocal(local.name());
        }
        if (type == IrType.FLOAT) {
            return IrExpression.floatLocal(local.name());
        }
        if (type == IrType.DOUBLE) {
            return IrExpression.doubleLocal(local.name());
        }
        if (type == IrType.OBJECT) {
            return IrExpression.objectLocal(local.name());
        }
        if (type == IrType.VOID) {
            throw new IllegalArgumentException("void local is invalid");
        }
        throw new IllegalStateException("Unsupported IR type");
    }

    static StackValue pop(final List<StackValue> stack) {
        if (stack.isEmpty()) {
            throw new IllegalStateException("Invalid bytecode stack");
        }
        return stack.removeLast();
    }

    static List<Integer> branchTargets(final CodeAttribute code) {
        final List<Integer> result = new ArrayList<>();
        for (final Instruction instruction : code.instructions()) {
            if (isBranchTargetOpcode(instruction.opcode())) {
                addInt(result, branchTarget(instruction));
            } else if (instruction.opcode() == 170) {
                addTableSwitchTargets(result, instruction);
            } else if (instruction.opcode() == 171) {
                addLookupSwitchTargets(result, instruction);
            }
        }
        for (final javan.classfile.CodeException handler : code.exceptionTable()) {
            addInt(result, handler.handlerPc());
        }
        return List.copyOf(result);
    }

    static boolean isBranchTargetOpcode(final int opcode) {
        if (opcode >= 153) {
            if (opcode <= 167) {
                return true;
            }
        }
        if (opcode == 198) {
            return true;
        }
        if (opcode == 199) {
            return true;
        }
        if (opcode == 200) {
            return true;
        }
        return false;
    }

    static List<Integer> exceptionHandlerOffsets(final CodeAttribute code) {
        final List<Integer> result = new ArrayList<>();
        for (final javan.classfile.CodeException handler : code.exceptionTable()) {
            addInt(result, handler.handlerPc());
        }
        return List.copyOf(result);
    }

    static List<Integer> ignoredEnumSwitchMapHandlerOffsets(
        final Map<String, ClassFile> classes,
        final ClassFile classFile,
        final MethodInfo method,
        final CodeAttribute code
    ) {
        final List<Integer> result = new ArrayList<>();
        for (final javan.classfile.CodeException handler : code.exceptionTable()) {
            if (supportedEnumSwitchMapHandler(classes, classFile, method, code, handler)) {
                addInt(result, handler.handlerPc());
            }
        }
        return List.copyOf(result);
    }

    static void addInt(final List<Integer> values, final int value) {
        if (!containsInt(values, value)) {
            values.add(value);
        }
    }

    static boolean containsInt(final List<Integer> values, final int target) {
        for (final int value : values) {
            if (value == target) {
                return true;
            }
        }
        return false;
    }

    static boolean shouldSkipOffset(final List<Integer> ignoredHandlerOffsets, final List<Integer> skippedOffsets, final int offset) {
        if (containsInt(ignoredHandlerOffsets, offset)) {
            return true;
        }
        return containsInt(skippedOffsets, offset);
    }

    static boolean supportedEnumSwitchMapHandler(
        final Map<String, ClassFile> classes,
        final ClassFile classFile,
        final MethodInfo method,
        final CodeAttribute code,
        final javan.classfile.CodeException handler
    ) {
        if (!isSyntheticSwitchMapInitializer(classFile, method)) {
            return false;
        }
        final Optional<String> catchType = handler.catchType();
        if (catchType.isEmpty()) {
            return false;
        }
        if (!"java/lang/NoSuchFieldError".equals(catchType.orElseThrow())) {
            return false;
        }
        final Optional<Instruction> handlerInstruction = instructionAtOffset(code, handler.handlerPc());
        if (handlerInstruction.isEmpty()) {
            return false;
        }
        if (!isEnumSwitchMapHandlerInstruction(handlerInstruction.orElseThrow().opcode())) {
            return false;
        }
        return true;
    }

    static boolean isSwitchMapInitializer(final ClassFile classFile, final MethodInfo method) {
        if (!"<clinit>".equals(method.name())) {
            return false;
        }
        if (!"()V".equals(method.descriptor())) {
            return false;
        }
        for (final FieldInfo field : classFile.fields()) {
            if (isSwitchMapField(field)) {
                return true;
            }
        }
        return false;
    }

    static boolean isSyntheticSwitchMapInitializer(final ClassFile classFile, final MethodInfo method) {
        if (isSwitchMapInitializer(classFile, method)) {
            return true;
        }
        if (!"<clinit>".equals(method.name())) {
            return false;
        }
        if (!"()V".equals(method.descriptor())) {
            return false;
        }
        return endsWithDollarOne(classFile.name());
    }

    static boolean endsWithDollarOne(final String value) {
        if (value.length() < 2) {
            return false;
        }
        if (value.charAt(value.length() - 2) != '$') {
            return false;
        }
        if (value.charAt(value.length() - 1) == '1') {
            return true;
        }
        return false;
    }

    static boolean isSwitchMapField(final FieldInfo field) {
        if (!"[I".equals(field.descriptor())) {
            return false;
        }
        return startsWithSwitchMapPrefix(field.name());
    }

    static boolean startsWithSwitchMapPrefix(final String value) {
        final String prefix = "$SwitchMap$";
        if (value.length() < prefix.length()) {
            return false;
        }
        for (int index = 0; index < prefix.length(); index++) {
            if (value.charAt(index) != prefix.charAt(index)) {
                return false;
            }
        }
        return true;
    }

    static Optional<Instruction> instructionAtOffset(final CodeAttribute code, final int offset) {
        for (final Instruction instruction : code.instructions()) {
            if (instruction.offset() == offset) {
                return Optional.of(instruction);
            }
        }
        return Optional.empty();
    }

    static boolean isAstore(final int opcode) {
        if (opcode == 58) {
            return true;
        }
        if (opcode == 75) {
            return true;
        }
        if (opcode == 76) {
            return true;
        }
        if (opcode == 77) {
            return true;
        }
        if (opcode == 78) {
            return true;
        }
        return false;
    }

    static boolean isEnumSwitchMapHandlerInstruction(final int opcode) {
        if (opcode == 87) {
            return true;
        }
        return isAstore(opcode);
    }

    static void addTableSwitchTargets(final List<Integer> result, final Instruction instruction) {
        final int padding = switchPadding(instruction.offset());
        addInt(result, instruction.offset() + int32(instruction.operands(), padding));
        final int low = int32(instruction.operands(), padding + 4);
        final int high = int32(instruction.operands(), padding + 8);
        int operandOffset = padding + 12;
        for (int value = low; value <= high; value++) {
            addInt(result, instruction.offset() + int32(instruction.operands(), operandOffset));
            operandOffset += 4;
        }
    }

    static void addLookupSwitchTargets(final List<Integer> result, final Instruction instruction) {
        final int padding = switchPadding(instruction.offset());
        addInt(result, instruction.offset() + int32(instruction.operands(), padding));
        final int pairs = int32(instruction.operands(), padding + 4);
        int operandOffset = padding + 8;
        for (int index = 0; index < pairs; index++) {
            addInt(result, instruction.offset() + int32(instruction.operands(), operandOffset + 4));
            operandOffset += 8;
        }
    }

    static int branchTarget(final Instruction instruction) {
        if (instruction.opcode() == 200) {
            return wideBranchTarget(instruction);
        }
        return instruction.offset() + signedShort(instruction.operands());
    }

    static int wideBranchTarget(final Instruction instruction) {
        return instruction.offset() + int32(instruction.operands(), 0);
    }

    static String label(final int offset) {
        return "label_" + offset;
    }

    static String zeroOperator(final int opcode) {
        if (opcode == 153) {
            return "==";
        }
        if (opcode == 154) {
            return "!=";
        }
        if (opcode == 155) {
            return "<";
        }
        if (opcode == 156) {
            return ">=";
        }
        if (opcode == 157) {
            return ">";
        }
        if (opcode == 158) {
            return "<=";
        }
        throw new IllegalArgumentException("Unsupported zero branch opcode " + opcode);
    }

    static String intCompareOperator(final int opcode) {
        if (opcode == 159) {
            return "==";
        }
        if (opcode == 160) {
            return "!=";
        }
        if (opcode == 161) {
            return "<";
        }
        if (opcode == 162) {
            return ">=";
        }
        if (opcode == 163) {
            return ">";
        }
        if (opcode == 164) {
            return "<=";
        }
        throw new IllegalArgumentException("Unsupported int compare opcode " + opcode);
    }

    static String objectCompareOperator(final int opcode) {
        if (opcode == 165) {
            return "==";
        }
        if (opcode == 166) {
            return "!=";
        }
        throw new IllegalArgumentException("Unsupported object compare opcode " + opcode);
    }

    static String nullOperator(final int opcode) {
        if (opcode == 198) {
            return "==";
        }
        if (opcode == 199) {
            return "!=";
        }
        throw new IllegalArgumentException("Unsupported null branch opcode " + opcode);
    }

    static int switchPadding(final int offset) {
        int cursor = offset + 1;
        while (cursor % 4 != 0) {
            cursor++;
        }
        return cursor - offset - 1;
    }

    static int int32(final byte[] operands, final int offset) {
        return (unsigned(operands[offset]) << 24)
            | (unsigned(operands[offset + 1]) << 16)
            | (unsigned(operands[offset + 2]) << 8)
            | unsigned(operands[offset + 3]);
    }

    static int signedByte(final byte value) {
        return value;
    }

    static int signedShort(final byte[] operands) {
        return (short) ((unsigned(operands[0]) << 8) | unsigned(operands[1]));
    }

    static int unsigned(final byte value) {
        return value & 0xFF;
    }

    static DiagnosticException unsupported(final ClassFile classFile, final MethodInfo method, final Instruction instruction) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN040",
            "bytecode is not implemented by native code generation",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            "The verifier allowed the program shape, but this backend slice cannot emit C for this instruction yet.",
            "Keep reachable code to supported ints, exact object fields, constructors, and static/final-class calls for this version."
        ));
    }

    static DiagnosticException unsupportedCaughtThrowableEscape(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN040",
            "caught throwable escape is not supported",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            "A managed caught throwable cannot escape its catch method through a return, argument, field, array, or unrelated object operation.",
            "Read its message, rethrow it, pass it as a supported platform constructor cause, or keep this path on the JVM."
        ));
    }

    static DiagnosticException unsupportedStringConstant(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN046",
            "non-ASCII string constants require the UTF-16 string model",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            "The current native runtime stores strings as UTF-8 C strings for the supported ASCII subset. Accepting this constant would make Java String length, indexing, substring, and ABI ownership semantics unsafe.",
            "Use ASCII string constants for now, or keep this code on the JVM until Javan's full UTF-16 String object model is implemented."
        ));
    }

    static DiagnosticException unsupportedLiteralConstant(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN040",
            "literal bytecode is missing decoded constant metadata",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            "This instruction should already carry a decoded constant value before native lowering starts. The classfile is malformed or the decoder does not understand this literal shape yet.",
            "Use a valid classfile for this target JDK version, or keep this code on the JVM until Javan decodes this literal form."
        ));
    }

    static DiagnosticException unsupportedDynamicConstant(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN040",
            "constant dynamic literal is not implemented by native code generation",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            "This literal comes from a CONSTANT_Dynamic constant-pool entry. Javan does not yet evaluate or substitute dynamic constants safely during native lowering.",
            "Keep this code on the JVM for now, or rewrite the reachable constant to a plain string/class/int/float/long/double literal."
        ));
    }

    static DiagnosticException unsupportedMethodTypeLiteral(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN040",
            "method type literals are not implemented by native code generation",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            "This literal comes from a CONSTANT_MethodType constant-pool entry. Javan does not yet model java.lang.invoke.MethodType objects in the native runtime.",
            "Keep this code on the JVM for now, or remove the reachable MethodType literal from the native closed world."
        ));
    }

    static DiagnosticException unsupportedMethodHandleLiteral(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN040",
            "method handle literals are not implemented by native code generation",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            "This literal comes from a CONSTANT_MethodHandle constant-pool entry. Javan does not yet model java.lang.invoke.MethodHandle objects in the native runtime.",
            "Keep this code on the JVM for now, or remove the reachable MethodHandle literal from the native closed world."
        ));
    }

    static DiagnosticException invalidStack(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final String reason
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN049",
            "bytecode stack shape is not supported",
            classFile.name(),
            method.name() + method.descriptor(),
            instructionSubject(instruction),
            reason,
            "Add lowering for the preceding bytecode pattern or keep this method outside the native closed world."
        ));
    }

    static String instructionSubject(final Instruction instruction) {
        if (instruction.methodRef().isPresent()) {
            final MethodRef ref = instruction.methodRef().orElseThrow();
            return instruction.mnemonic() + " " + ref.owner() + "." + ref.name() + ref.descriptor();
        }
        if (instruction.fieldRef().isPresent()) {
            final FieldRef ref = instruction.fieldRef().orElseThrow();
            return instruction.mnemonic() + " " + ref.owner() + "." + ref.name() + ":" + ref.descriptor();
        }
        if (instruction.className().isPresent()) {
            return instruction.mnemonic() + " " + instruction.className().orElseThrow();
        }
        return instruction.mnemonic();
    }

    static boolean isConcreteExactCallTarget(final Map<String, ClassFile> classes, final String owner) {
        final ClassFile target = classes.get(owner);
        if (target == null) {
            return false;
        }
        if (target.isInterface()) {
            return false;
        }
        if (target.isFinal()) {
            return true;
        }
        for (final ClassFile candidate : classes.values()) {
            if (owner.equals(candidate.superName())) {
                return false;
            }
        }
        return true;
    }

    static boolean isEnumConstant(final Map<String, ClassFile> classes, final FieldRef fieldRef) {
        final ClassFile owner = classes.get(fieldRef.owner());
        if (owner == null) {
            return false;
        }
        if (!owner.isEnum()) {
            return false;
        }
        for (final FieldInfo field : owner.fields()) {
            if (matchingEnumConstant(field, fieldRef)) {
                return true;
            }
        }
        return false;
    }

    static boolean matchingEnumConstant(final FieldInfo field, final FieldRef fieldRef) {
        if (!field.isEnumConstant()) {
            return false;
        }
        if (!field.name().equals(fieldRef.name())) {
            return false;
        }
        return field.descriptor().equals(fieldRef.descriptor());
    }

    static boolean isSupportedJdkEnumConstant(final FieldRef fieldRef) {
        if (isStandardCopyReplaceExisting(fieldRef)) {
            return true;
        }
        if (isLinkOptionNoFollowLinks(fieldRef)) {
            return true;
        }
        return isTimeUnitConstant(fieldRef);
    }

    static boolean isStandardCopyReplaceExisting(final FieldRef fieldRef) {
        if (!"java/nio/file/StandardCopyOption".equals(fieldRef.owner())) {
            return false;
        }
        if (!"REPLACE_EXISTING".equals(fieldRef.name())) {
            return false;
        }
        return "Ljava/nio/file/StandardCopyOption;".equals(fieldRef.descriptor());
    }

    static boolean isLinkOptionNoFollowLinks(final FieldRef fieldRef) {
        if (!"java/nio/file/LinkOption".equals(fieldRef.owner())) {
            return false;
        }
        if (!"NOFOLLOW_LINKS".equals(fieldRef.name())) {
            return false;
        }
        return "Ljava/nio/file/LinkOption;".equals(fieldRef.descriptor());
    }

    static boolean isTimeUnitConstant(final FieldRef fieldRef) {
        if (!"java/util/concurrent/TimeUnit".equals(fieldRef.owner())) {
            return false;
        }
        return "Ljava/util/concurrent/TimeUnit;".equals(fieldRef.descriptor());
    }

    static boolean isEnumIntrinsic(final Map<String, ClassFile> classes, final MethodRef methodRef) {
        final ClassFile owner = classes.get(methodRef.owner());
        if (!isEnumOwner(owner, methodRef.owner())) {
            return false;
        }
        if (!isEnumStringMethod(methodRef.name())) {
            return false;
        }
        return "()Ljava/lang/String;".equals(methodRef.descriptor());
    }

    static boolean isEnumOrdinal(final Map<String, ClassFile> classes, final MethodRef methodRef) {
        final ClassFile owner = classes.get(methodRef.owner());
        if (owner == null) {
            return false;
        }
        if (!owner.isEnum()) {
            return false;
        }
        if (!"ordinal".equals(methodRef.name())) {
            return false;
        }
        return "()I".equals(methodRef.descriptor());
    }

    static boolean isEnumOwner(final ClassFile owner, final String methodOwner) {
        if ("java/lang/Enum".equals(methodOwner)) {
            return true;
        }
        if (owner == null) {
            return false;
        }
        return owner.isEnum();
    }

    static boolean isEnumStringMethod(final String methodName) {
        if ("name".equals(methodName)) {
            return true;
        }
        return "toString".equals(methodName);
    }

    static Optional<Integer> enumOrdinal(final ClassFile enumClass, final String constant) {
        if (enumClass == null || !enumClass.isEnum()) {
            return Optional.empty();
        }
        final List<String> constants = BytecodeToIRMetadataSupport.enumConstants(enumClass);
        for (int index = 0; index < constants.size(); index++) {
            if (constants.get(index).equals(constant)) {
                return Optional.of(index);
            }
        }
        return Optional.empty();
    }

    static DiagnosticException unsupportedEnumConstant(
        final ClassFile classFile,
        final MethodInfo method,
        final MethodRef methodRef,
        final String constant
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN043",
            "enum constant cannot be lowered",
            classFile.name(),
            method.name() + method.descriptor(),
            methodRef.owner() + "." + constant,
            "The enum ordinal helper could not match the constant against the parsed enum fields.",
            "Recompile the enum and ensure its constants are present in the classpath."
        ));
    }

    static String enumOrdinalSymbol(final String owner) {
        return "javan_enum_ordinal_" + sanitize(owner);
    }

    static Optional<IrType> staticFieldType(final Map<String, ClassFile> classes, final FieldRef fieldRef) {
        final Optional<String> resolvedOwner = ClassInitializationGraph.staticFieldOwner(classes, fieldRef);
        if (resolvedOwner.isEmpty()) {
            return Optional.empty();
        }
        final ClassFile owner = classes.get(resolvedOwner.orElseThrow());
        if (owner == null) {
            return Optional.empty();
        }
        for (final FieldInfo field : owner.fields()) {
            if (field.isStatic()
                && field.name().equals(fieldRef.name())
                && field.descriptor().equals(fieldRef.descriptor())) {
                return BytecodeToIRMetadataSupport.fieldType(field.descriptor());
            }
        }
        return Optional.empty();
    }

    static List<EntryPoint> interfaceTargets(final Map<String, ClassFile> classes, final MethodRef methodRef) {
        return interfaceTargets(classes, methodRef, InstantiatedTypeAnalysis.Result.unavailable());
    }

    static List<EntryPoint> interfaceTargets(
        final Map<String, ClassFile> classes,
        final MethodRef methodRef,
        final InstantiatedTypeAnalysis.Result instantiatedTypes
    ) {
        return interfaceTargets(
            classes,
            methodRef,
            instantiatedTypes,
            FunctionValueFlow.Provenance.unavailable()
        );
    }

    static List<EntryPoint> interfaceTargets(
        final Map<String, ClassFile> classes,
        final MethodRef methodRef,
        final InstantiatedTypeAnalysis.Result instantiatedTypes,
        final FunctionValueFlow.Provenance provenance
    ) {
        final List<EntryPoint> result = new ArrayList<>();
        final List<ClassFile> candidates = dispatchCandidates(classes, instantiatedTypes, provenance);
        for (final ClassFile candidate : candidates) {
            if (!candidate.isInterface()
                && isAssignableTo(classes, candidate.name(), methodRef.owner())
                && resolvedVirtualTarget(classes, candidate.name(), methodRef).isPresent()) {
                result.add(new EntryPoint(candidate.name(), methodRef.name(), methodRef.descriptor()));
            }
        }
        return List.copyOf(result);
    }

    static List<EntryPoint> virtualTargets(final Map<String, ClassFile> classes, final MethodRef methodRef) {
        return virtualTargets(classes, methodRef, InstantiatedTypeAnalysis.Result.unavailable());
    }

    static List<EntryPoint> virtualTargets(
        final Map<String, ClassFile> classes,
        final MethodRef methodRef,
        final InstantiatedTypeAnalysis.Result instantiatedTypes
    ) {
        final List<EntryPoint> result = new ArrayList<>();
        final List<ClassFile> candidates = dispatchCandidates(classes, instantiatedTypes);
        for (final ClassFile candidate : candidates) {
            if (!candidate.isInterface()
                && isSubtypeOf(classes, candidate.name(), methodRef.owner())) {
                final Optional<EntryPoint> resolved = lowerableResolvedVirtualTarget(classes, candidate.name(), methodRef);
                if (resolved.isPresent()) {
                    final EntryPoint entryPoint = new EntryPoint(
                        candidate.name(),
                        methodRef.name(),
                        methodRef.descriptor()
                    );
                    if (!result.contains(entryPoint)) {
                        result.add(entryPoint);
                    }
                }
            }
        }
        return List.copyOf(result);
    }

    private static List<ClassFile> dispatchCandidates(
        final Map<String, ClassFile> classes,
        final InstantiatedTypeAnalysis.Result instantiatedTypes
    ) {
        return dispatchCandidates(
            classes,
            instantiatedTypes,
            FunctionValueFlow.Provenance.unavailable()
        );
    }

    private static List<ClassFile> dispatchCandidates(
        final Map<String, ClassFile> classes,
        final InstantiatedTypeAnalysis.Result instantiatedTypes,
        final FunctionValueFlow.Provenance provenance
    ) {
        if (!provenance.unknown() && !provenance.types().isEmpty()) {
            final List<ClassFile> exact = new ArrayList<>(provenance.types().size());
            for (final String type : provenance.types()) {
                final ClassFile candidate = classes.get(type);
                if (candidate != null) {
                    exact.add(candidate);
                }
            }
            return List.copyOf(exact);
        }
        if (!instantiatedTypes.complete()) {
            return List.copyOf(classes.values());
        }
        final List<ClassFile> result = new ArrayList<>(instantiatedTypes.facts().size());
        for (final InstantiatedTypeAnalysis.Fact fact : instantiatedTypes.facts()) {
            final ClassFile candidate = classes.get(fact.type());
            if (candidate != null) {
                result.add(candidate);
            }
        }
        return List.copyOf(result);
    }

    static Optional<EntryPoint> resolvedVirtualTarget(
        final Map<String, ClassFile> classes,
        final String receiver,
        final MethodRef methodRef
    ) {
        String current = receiver;
        while (classes.containsKey(current)) {
            final ClassFile classFile = classes.get(current);
            if (classFile.method(methodRef.name(), methodRef.descriptor()).isPresent()) {
                return Optional.of(new EntryPoint(current, methodRef.name(), methodRef.descriptor()));
            }
            current = classFile.superName();
        }
        return Optional.empty();
    }

    private static Optional<EntryPoint> lowerableResolvedVirtualTarget(
        final Map<String, ClassFile> classes,
        final String receiver,
        final MethodRef methodRef
    ) {
        final Optional<EntryPoint> resolved = resolvedVirtualTarget(classes, receiver, methodRef);
        if (resolved.isEmpty()) {
            return Optional.empty();
        }
        final EntryPoint entryPoint = resolved.orElseThrow();
        final ClassFile owner = classes.get(entryPoint.className());
        if (owner == null) {
            return Optional.empty();
        }
        final Optional<MethodInfo> method = owner.method(entryPoint.methodName(), entryPoint.descriptor());
        if (method.isEmpty() || method.orElseThrow().code().isEmpty()) {
            return Optional.empty();
        }
        return resolved;
    }

    static List<Integer> assignableTypeIds(final Map<String, ClassFile> classes, final String target) {
        final List<Integer> result = new ArrayList<>();
        final List<ClassFile> sorted = BytecodeToIRMetadataSupport.sortedClasses(classes);
        for (int index = 0; index < sorted.size(); index++) {
            final ClassFile candidate = sorted.get(index);
            if (!candidate.isInterface() && isAssignableTo(classes, candidate.name(), target)) {
                result.add(index + 1);
            }
        }
        return List.copyOf(result);
    }

    static boolean isAssignableTo(final Map<String, ClassFile> classes, final String candidate, final String expected) {
        if ("java/lang/Object".equals(expected)) {
            return classes.containsKey(candidate);
        }
        String current = candidate;
        final List<String> visitedClasses = new ArrayList<>();
        while (current != null && !current.isEmpty()) {
            if (current.equals(expected)) {
                return true;
            }
            if (visitedClasses.contains(current)) {
                return false;
            }
            visitedClasses.add(current);
            final ClassFile classFile = classes.get(current);
            if (classFile == null) {
                return current.equals(expected);
            }
            if (hasInterface(classes, classFile, expected, new ArrayList<>())) {
                return true;
            }
            current = classFile.superName();
        }
        return false;
    }

    static boolean hasInterface(
        final Map<String, ClassFile> classes,
        final ClassFile classFile,
        final String expected,
        final List<String> visited
    ) {
        for (final String interfaceName : classFile.interfaces()) {
            if (interfaceName.equals(expected)) {
                return true;
            }
            if (visited.contains(interfaceName)) {
                continue;
            }
            visited.add(interfaceName);
            final ClassFile interfaceClass = classes.get(interfaceName);
            if (interfaceClass != null && hasInterface(classes, interfaceClass, expected, visited)) {
                return true;
            }
        }
        return false;
    }

    static Optional<Integer> platformWrapperTypeId(final String target) {
        if ("java/lang/Integer".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_INTEGER);
        }
        if ("java/lang/Long".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_LONG);
        }
        if ("java/lang/Float".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_FLOAT);
        }
        if ("java/lang/Double".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_DOUBLE);
        }
        if ("java/lang/Boolean".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_BOOLEAN);
        }
        if ("java/lang/Byte".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_BYTE);
        }
        if ("java/lang/Short".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_SHORT);
        }
        if ("java/lang/Character".equals(target)) {
            return Optional.of(TYPE_JAVA_LANG_CHARACTER);
        }
        return Optional.empty();
    }

    static int exactTypeId(final Map<String, ClassFile> classes, final String target) {
        final List<ClassFile> sorted = BytecodeToIRMetadataSupport.sortedClasses(classes);
        for (int index = 0; index < sorted.size(); index++) {
            if (sorted.get(index).name().equals(target)) {
                return index + 1;
            }
        }
        throw new IllegalArgumentException("Unknown class type id: " + target);
    }

    static boolean isSubtypeOf(final Map<String, ClassFile> classes, final String candidate, final String expectedSuper) {
        if ("java/lang/Object".equals(expectedSuper) && classes.containsKey(candidate)) {
            return true;
        }
        String current = candidate;
        while (classes.containsKey(current)) {
            if (current.equals(expectedSuper)) {
                return true;
            }
            current = classes.get(current).superName();
        }
        return current.equals(expectedSuper);
    }

    static DiagnosticException unsupportedInstanceOfTarget(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final String target
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN045",
            "instanceof target is not supported",
            classFile.name(),
            method.name() + method.descriptor(),
            instruction.mnemonic() + " " + target,
            "The native runtime only has deterministic instanceof support for application classes, supported boxed primitive wrappers, String, one-dimensional String[], Number, one-dimensional Number[], primitive arrays, Object[], and the built-in Collection/Map runtime objects.",
            "Keep instanceof targets to application classes/interfaces, Object, String, one-dimensional String[], Number, one-dimensional Number[], supported wrappers, primitive arrays, Object[], or the currently admitted Collection/Map runtime targets."
        ));
    }

    private static DiagnosticException unsupportedCheckcastTarget(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction,
        final String target
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN045",
            "checkcast target is not supported",
            classFile.name(),
            method.name() + method.descriptor(),
            instruction.mnemonic() + " " + target,
            "The native runtime cannot perform a deterministic checkcast to this built-in singleton type or transport the required ClassCastException.",
            "Keep built-in singleton values statically typed and pass the supported constants directly."
        ));
    }

    static boolean isNoopPlatformConstructor(final MethodRef methodRef) {
        if (!"<init>".equals(methodRef.name())) {
            return false;
        }
        if ("java/lang/Object".equals(methodRef.owner())) {
            return "()V".equals(methodRef.descriptor());
        }
        if ("java/lang/Record".equals(methodRef.owner())) {
            return "()V".equals(methodRef.descriptor());
        }
        if ("java/lang/Enum".equals(methodRef.owner())) {
            return "(Ljava/lang/String;I)V".equals(methodRef.descriptor());
        }
        return false;
    }

    static boolean isPlatformThrowableStringConstructor(final MethodRef methodRef) {
        if (!"<init>".equals(methodRef.name())) {
            return false;
        }
        if (!"(Ljava/lang/String;)V".equals(methodRef.descriptor())) {
            return false;
        }
        return isKnownPlatformThrowable(methodRef.owner());
    }

    static boolean isPlatformThrowableDefaultConstructor(final MethodRef methodRef) {
        if (!"<init>".equals(methodRef.name())) {
            return false;
        }
        if (!"()V".equals(methodRef.descriptor())) {
            return false;
        }
        return isKnownPlatformThrowable(methodRef.owner());
    }

    static boolean isPlatformThrowableGetMessage(final MethodRef methodRef) {
        if (!"getMessage".equals(methodRef.name())) {
            return false;
        }
        if (!"()Ljava/lang/String;".equals(methodRef.descriptor())) {
            return false;
        }
        return isKnownPlatformThrowable(methodRef.owner());
    }

    static boolean isPlatformThrowableGetCause(final MethodRef methodRef) {
        return "getCause".equals(methodRef.name())
            && "()Ljava/lang/Throwable;".equals(methodRef.descriptor())
            && isKnownPlatformThrowable(methodRef.owner());
    }

    static boolean isKnownPlatformThrowable(final String owner) {
        return JdkCallSupport.isPlatformThrowable(owner);
    }

    static void updatePendingThrowableMessage(final List<StackValue> stack, final IrExpression message) {
        if (!stack.isEmpty()) {
            final StackValue current = stack.getLast();
            if (current.throwableType().isPresent()) {
                stack.set(stack.size() - 1, new StackValue(
                    current.kind(),
                    current.throwable(),
                    Optional.of(message),
                    current.dynamicLambda()
                ));
                return;
            }
            stack.set(stack.size() - 1, StackValue.objectExpression(message));
        }
    }

    static DiagnosticException unsupportedTypedExceptionHandler(
        final ClassFile classFile,
        final MethodInfo method,
        final Instruction instruction
    ) {
        return new DiagnosticException(Diagnostic.error(
            "JAVAN014",
            "exception handler needs a known thrown type",
            classFile.name(),
            method.name() + method.descriptor(),
            instruction.mnemonic(),
            "The native backend only routes catch blocks when the thrown platform exception type is known during bytecode lowering.",
            "Throw a directly constructed platform exception inside the try block, or keep this path on the JVM until full exception objects are supported."
        ));
    }

    static String classSymbol(final String className) {
        return "javan_class_" + sanitize(className);
    }

    static String fieldSymbol(final String fieldName) {
        return "field_" + sanitize(fieldName);
    }

    /**
     * Returns a stable C symbol for a reachable method.
     *
     * @param entryPoint method identity
     * @return C symbol
     */
    public static String symbol(final EntryPoint entryPoint) {
        return CMethodSymbols.symbol(entryPoint);
    }

    static String dispatchSymbol(final MethodRef methodRef) {
        return "javan_dispatch_" + (methodRef.owner() + "_" + methodRef.name() + "_" + methodRef.descriptor())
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

    static String sanitize(final String value) {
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

    enum StackKind {
        VIRTUAL_THREAD_BUILDER,
        VIRTUAL_THREAD_FACTORY,
        VIRTUAL_THREAD_EXECUTOR,
        THREAD_FUTURE,
        SCHEDULED_THREAD_POOL_EXECUTOR,
        LAMBDA_FUNCTION,
        LAMBDA_PREDICATE,
        LAMBDA_SUPPLIER,
        PRINT_STREAM,
        ERROR_PRINT_STREAM,
        SOCKET_INPUT_STREAM,
        RESOURCE_INPUT_STREAM,
        HTTP_EXCHANGE_INPUT_STREAM,
        SOCKET_OUTPUT_STREAM,
        HTTP_EXCHANGE_OUTPUT_STREAM,
        INT,
        LONG,
        FLOAT,
        DOUBLE,
        CAUGHT_THROWABLE,
        OBJECT
    }

    record BlockResult(List<IrInstruction> instructions, List<StackValue> stack) {
    }

    record DynamicLambda(
        String interfaceOwner,
        String interfaceMethodName,
        String implementationOwner,
        String implementationName,
        String implementationDescriptor,
        int implementationReferenceKind,
        String instantiatedMethodDescriptor,
        List<IrExpression> captures
    ) {
        MethodRef implementationMethodRef() {
            return new MethodRef(implementationOwner, implementationName, implementationDescriptor);
        }
    }

    record ThrowableValue(
        String upperBound,
        List<String> possibleTypes,
        boolean generatedObject,
        int arrayDepth
    ) {
        ThrowableValue {
            possibleTypes = List.copyOf(possibleTypes);
            if (possibleTypes.isEmpty()) {
                throw new IllegalArgumentException("Throwable value needs at least one possible type");
            }
            if (arrayDepth < 0) {
                throw new IllegalArgumentException("Throwable array depth cannot be negative");
            }
        }

        static ThrowableValue exact(final String type, final boolean generatedObject) {
            return new ThrowableValue(type, List.of(type), generatedObject, 0);
        }

        static ThrowableValue arrayElements(final String type, final boolean generatedObject, final int arrayDepth) {
            if (arrayDepth < 1) {
                throw new IllegalArgumentException("Throwable array needs at least one dimension");
            }
            return new ThrowableValue(type, List.of(type), generatedObject, arrayDepth);
        }
    }

    record StackValue(
        StackKind kind,
        Optional<ThrowableValue> throwable,
        Optional<IrExpression> expression,
        Optional<DynamicLambda> dynamicLambda
    ) {
        Optional<String> throwableType() {
            return throwable.isEmpty() || throwable.orElseThrow().arrayDepth() > 0
                ? Optional.empty()
                : Optional.of(throwable.orElseThrow().upperBound());
        }

        List<String> possibleThrowableTypes() {
            return throwable.isEmpty() || throwable.orElseThrow().arrayDepth() > 0
                ? List.of()
                : throwable.orElseThrow().possibleTypes();
        }

        boolean generatedThrowableObject() {
            return throwable.isPresent()
                && throwable.orElseThrow().arrayDepth() == 0
                && throwable.orElseThrow().generatedObject();
        }

        static StackValue virtualThreadBuilder() {
            return new StackValue(StackKind.VIRTUAL_THREAD_BUILDER, Optional.empty(), Optional.of(IrExpression.objectNull()), Optional.empty());
        }

        static StackValue virtualThreadBuilder(final IrExpression expression) {
            return new StackValue(StackKind.VIRTUAL_THREAD_BUILDER, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue virtualThreadFactory(final IrExpression expression) {
            return new StackValue(StackKind.VIRTUAL_THREAD_FACTORY, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue virtualThreadExecutor(final IrExpression expression) {
            return new StackValue(StackKind.VIRTUAL_THREAD_EXECUTOR, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue threadFuture(final IrExpression expression) {
            return new StackValue(StackKind.THREAD_FUTURE, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue scheduledThreadPoolExecutor(final IrExpression expression) {
            return new StackValue(StackKind.SCHEDULED_THREAD_POOL_EXECUTOR, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue lambdaFunction(final DynamicLambda dynamicLambda) {
            return new StackValue(StackKind.LAMBDA_FUNCTION, Optional.empty(), Optional.empty(), Optional.of(dynamicLambda));
        }

        static StackValue lambdaPredicate(final DynamicLambda dynamicLambda) {
            return new StackValue(StackKind.LAMBDA_PREDICATE, Optional.empty(), Optional.empty(), Optional.of(dynamicLambda));
        }

        static StackValue lambdaSupplier(final DynamicLambda dynamicLambda) {
            return new StackValue(StackKind.LAMBDA_SUPPLIER, Optional.empty(), Optional.empty(), Optional.of(dynamicLambda));
        }

        static StackValue printStream() {
            return new StackValue(StackKind.PRINT_STREAM, Optional.empty(), Optional.empty(), Optional.empty());
        }

        static StackValue errorPrintStream() {
            return new StackValue(StackKind.ERROR_PRINT_STREAM, Optional.empty(), Optional.empty(), Optional.empty());
        }

        static StackValue socketInputStream(final IrExpression expression) {
            return new StackValue(StackKind.SOCKET_INPUT_STREAM, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue resourceInputStream(final IrExpression expression) {
            return new StackValue(StackKind.RESOURCE_INPUT_STREAM, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue httpExchangeInputStream(final IrExpression expression) {
            return new StackValue(StackKind.HTTP_EXCHANGE_INPUT_STREAM, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue socketOutputStream(final IrExpression expression) {
            return new StackValue(StackKind.SOCKET_OUTPUT_STREAM, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue httpExchangeOutputStream(final IrExpression expression) {
            return new StackValue(StackKind.HTTP_EXCHANGE_OUTPUT_STREAM, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue intExpression(final IrExpression expression) {
            return new StackValue(StackKind.INT, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue longExpression(final IrExpression expression) {
            return new StackValue(StackKind.LONG, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue floatExpression(final IrExpression expression) {
            return new StackValue(StackKind.FLOAT, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue doubleExpression(final IrExpression expression) {
            return new StackValue(StackKind.DOUBLE, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue objectExpression(final IrExpression expression) {
            return new StackValue(StackKind.OBJECT, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue caughtThrowable(final IrExpression expression) {
            return new StackValue(StackKind.CAUGHT_THROWABLE, Optional.empty(), Optional.of(expression), Optional.empty());
        }

        static StackValue caughtThrowable(final IrExpression expression, final String throwableType) {
            return new StackValue(
                StackKind.CAUGHT_THROWABLE,
                Optional.of(ThrowableValue.exact(throwableType, false)),
                Optional.of(expression),
                Optional.empty()
            );
        }

        static StackValue platformThrowable(final String throwableType, final IrExpression message) {
            return throwable(throwableType, List.of(throwableType), false, message);
        }

        static StackValue applicationThrowable(final String throwableType, final IrExpression value) {
            return throwable(throwableType, List.of(throwableType), true, value);
        }

        static StackValue throwable(
            final String upperBound,
            final List<String> possibleTypes,
            final boolean generatedObject,
            final IrExpression expression
        ) {
            return new StackValue(
                StackKind.OBJECT,
                Optional.of(new ThrowableValue(upperBound, possibleTypes, generatedObject, 0)),
                Optional.of(expression),
                Optional.empty()
            );
        }
    }
}
