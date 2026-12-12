package javan;

import javan.testing.TestSuite.NativeTest;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.parallel.ExecutionMode.SAME_THREAD;

@Execution(SAME_THREAD)
@ResourceLock("native-cli-heavy")
@ResourceLock(value = Resources.SYSTEM_PROPERTIES, mode = ResourceAccessMode.READ)
@NativeTest
final class CliPlatformExceptionPropagationIntegrationTest extends CliIntegrationSupport {
    @Test
    void numberArrayInstanceofUsesModeledCovariance() throws Exception {
        final Path project = project("number-array-instanceof");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.concurrent.atomic.AtomicInteger;
            import java.util.concurrent.atomic.AtomicLong;

            public final class Main {
                private Main() {
                }

                private static Object freshIntegerArray() {
                    return new Integer[1];
                }

                private static boolean numericArray(final Object value) {
                    return value instanceof Number[];
                }

                public static void main(final String[] args) {
                    int accepted = 0;
                    if (numericArray(new Number[0])) accepted++;
                    if (numericArray(new Byte[0])) accepted++;
                    if (numericArray(new Short[0])) accepted++;
                    if (numericArray(freshIntegerArray())) accepted++;
                    if (numericArray(new Long[0])) accepted++;
                    if (numericArray(new Float[0])) accepted++;
                    if (numericArray(new Double[0])) accepted++;
                    if (numericArray(new AtomicInteger[0])) accepted++;
                    if (numericArray(new AtomicLong[0])) accepted++;
                    System.out.println(accepted);
                    System.out.println(numericArray(new Boolean[0]));
                    System.out.println(numericArray(new Character[0]));
                    System.out.println(numericArray(new String[0]));
                    System.out.println(numericArray(new Object[0]));
                    System.out.println(numericArray(new int[0]));
                    System.out.println(numericArray(new Integer[0][0]));
                    System.out.println(numericArray(new Number[0][0]));
                    System.out.println(numericArray(null));
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            9
            false
            false
            false
            false
            false
            false
            false
            false
            """);
    }

    @Test
    void numberArrayCheckcastPreservesIdentityAndTransportsFailures() throws Exception {
        final Path project = project("number-array-checkcast");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.concurrent.atomic.AtomicInteger;
            import java.util.concurrent.atomic.AtomicLong;

            public final class Main {
                private Main() {
                }

                private static Object freshIntegerArray() {
                    return new Integer[] { 7 };
                }

                private static Number[] cast(final Object value) {
                    return (Number[]) value;
                }

                private static Number[] caller(final Object value) {
                    return cast(value);
                }

                private static boolean identity(final Object value) {
                    return caller(value) == value;
                }

                private static boolean rejected(final Object value) {
                    try {
                        caller(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                public static void main(final String[] args) {
                    int identities = 0;
                    if (identity(new Number[0])) identities++;
                    if (identity(new Byte[0])) identities++;
                    if (identity(new Short[0])) identities++;
                    if (identity(freshIntegerArray())) identities++;
                    if (identity(new Long[0])) identities++;
                    if (identity(new Float[0])) identities++;
                    if (identity(new Double[0])) identities++;
                    if (identity(new AtomicInteger[0])) identities++;
                    if (identity(new AtomicLong[0])) identities++;
                    System.out.println(identities);
                    System.out.println(caller(null) == null);

                    int failures = 0;
                    if (rejected(new Boolean[0])) failures++;
                    if (rejected(new Character[0])) failures++;
                    if (rejected(new String[0])) failures++;
                    if (rejected(new Object[0])) failures++;
                    if (rejected(new int[0])) failures++;
                    if (rejected(new Integer[0][0])) failures++;
                    if (rejected(new Number[0][0])) failures++;
                    System.out.println(failures);

                    final Integer[] afterFailure = new Integer[] { 11 };
                    System.out.println(caller(afterFailure) == afterFailure);
                    System.out.println(caller(afterFailure)[0].intValue());
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput).isEqualTo("""
            9
            true
            7
            true
            11
            """);
    }

    @Test
    void numberCheckcastsRunFinallyBeforeReturningOrPropagating() throws Exception {
        final Path project = project("number-array-checkcast-finally");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.concurrent.atomic.AtomicInteger;

            public final class Main {
                private static int cleanups;

                private Main() {
                }

                private static Number[] castWithCleanup(final Object value) {
                    try {
                        return (Number[]) value;
                    } finally {
                        cleanups++;
                    }
                }

                private static Number castNumberWithCleanup(final Object value) {
                    try {
                        return (Number) value;
                    } finally {
                        cleanups++;
                    }
                }

                private static Number[] caller(final Object value) {
                    return castWithCleanup(value);
                }

                private static void scalar() {
                    final Integer scalar = Integer.valueOf(13);
                    System.out.println(castNumberWithCleanup(scalar) == scalar);
                    System.out.println(cleanups);
                    final Object invalid = Boolean.TRUE;
                    try {
                        castNumberWithCleanup(invalid);
                    } catch (final ClassCastException expected) {
                        System.out.println("number");
                    }
                    System.out.println(cleanups);
                }

                private static void array() {
                    final Integer[] first = new Integer[] { 17 };
                    System.out.println(caller(first) == first);
                    System.out.println(cleanups);
                    final Object invalid = new String[1];
                    try {
                        caller(invalid);
                    } catch (final ClassCastException expected) {
                        System.out.println("cast");
                    }
                    System.out.println(cleanups);
                    System.out.println(caller(null) == null);
                    final AtomicInteger[] after = new AtomicInteger[] { new AtomicInteger(23) };
                    System.out.println(caller(after) == after);
                    System.out.println(caller(after)[0].intValue());
                    System.out.println(cleanups);
                }

                public static void main(final String[] args) {
                    scalar();
                    array();
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            1
            number
            2
            true
            3
            cast
            4
            true
            true
            23
            7
            """);
    }

    @Test
    void objectArrayStoreRunsFinallyBeforeReturningOrPropagating() throws Exception {
        final Path project = project("object-array-store-finally");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int cleanups;

                private Main() {
                }

                private static void writeWithCleanup(
                    final Object[] target,
                    final int index,
                    final Object value
                ) {
                    try {
                        target[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final Object[] target = new Integer[1];
                    writeWithCleanup(target, 0, Integer.valueOf(25));
                    System.out.println(target[0]);
                    System.out.println(cleanups);
                    try {
                        writeWithCleanup(target, 0, "wrong");
                    } catch (final ArrayStoreException expected) {
                        System.out.println("type");
                    }
                    System.out.println(target[0]);
                    System.out.println(cleanups);
                    try {
                        writeWithCleanup(null, 0, Integer.valueOf(31));
                    } catch (final NullPointerException expected) {
                        System.out.println("null");
                    }
                    try {
                        writeWithCleanup(target, 1, Integer.valueOf(31));
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("bounds");
                    }
                    System.out.println(target[0]);
                    writeWithCleanup(target, 0, Integer.valueOf(31));
                    System.out.println(target[0]);
                    System.out.println(cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            25
            1
            type
            25
            2
            null
            bounds
            25
            31
            5
            """);
    }

    @Test
    void typedArrayReadsRunFinallyBeforeReturningOrPropagating() throws Exception {
        final Path project = project("typed-array-read-finally");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int cleanups;
                private static int completed;

                private Main() {
                }

                private static Object referenceRead(final Object[] values, final int index) {
                    try {
                        return values[index];
                    } finally {
                        cleanups++;
                    }
                }

                private static int intRead(final int[] values, final int index) {
                    try {
                        return values[index];
                    } finally {
                        cleanups++;
                    }
                }

                private static long longRead(final long[] values, final int index) {
                    try {
                        return values[index];
                    } finally {
                        cleanups++;
                    }
                }

                private static int arrayLength(final Object[] values) {
                    try {
                        return values.length;
                    } finally {
                        cleanups++;
                    }
                }

                private static Object referenceCaller(final Object[] values, final int index) {
                    final Object value = referenceRead(values, index);
                    completed++;
                    return value;
                }

                private static int intCaller(final int[] values, final int index) {
                    final int value = intRead(values, index);
                    completed++;
                    return value;
                }

                private static long longCaller(final long[] values, final int index) {
                    final long value = longRead(values, index);
                    completed++;
                    return value;
                }

                private static int lengthCaller(final Object[] values) {
                    final int value = arrayLength(values);
                    completed++;
                    return value;
                }

                public static void main(final String[] args) {
                    final String marker = "marker";
                    final Object[] references = new Object[] {marker, null};
                    final int[] integers = new int[] {37, 0};
                    final long[] longs = new long[] {Long.MIN_VALUE, Long.MAX_VALUE};
                    System.out.println(referenceCaller(references, 0) == marker);
                    System.out.println(referenceCaller(references, 1) == null);
                    System.out.println(cleanups + ":" + completed);
                    try {
                        referenceCaller(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("reference-null:" + cleanups + ":" + completed);
                    }
                    try {
                        referenceCaller(references, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("reference-bounds:" + cleanups + ":" + completed);
                    }

                    System.out.println(intCaller(integers, 0));
                    System.out.println(intCaller(integers, 1));
                    System.out.println(cleanups + ":" + completed);
                    try {
                        intCaller(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("int-null:" + cleanups + ":" + completed);
                    }
                    try {
                        intCaller(integers, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("int-bounds:" + cleanups + ":" + completed);
                    }

                    System.out.println(longCaller(longs, 0));
                    System.out.println(longCaller(longs, 1));
                    System.out.println(cleanups + ":" + completed);
                    try {
                        longCaller(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("long-null:" + cleanups + ":" + completed);
                    }
                    try {
                        longCaller(longs, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("long-bounds:" + cleanups + ":" + completed);
                    }

                    System.out.println(lengthCaller(references));
                    System.out.println(cleanups + ":" + completed);
                    try {
                        lengthCaller(null);
                    } catch (final NullPointerException expected) {
                        System.out.println("length-null:" + cleanups + ":" + completed);
                    }
                    System.out.println(referenceCaller(references, 0) == marker);
                    System.out.println(intCaller(integers, 0));
                    System.out.println(longCaller(longs, 0));
                    System.out.println(lengthCaller(references));
                    System.out.println(cleanups + ":" + completed);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> stress = Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, stress)).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            2:2
            reference-null:3:2
            reference-bounds:4:2
            37
            0
            6:4
            int-null:7:4
            int-bounds:8:4
            -9223372036854775808
            9223372036854775807
            10:6
            long-null:11:6
            long-bounds:12:6
            2
            13:7
            length-null:14:7
            true
            37
            -9223372036854775808
            2
            18:11
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.exitCode()).as(release.stderr()).isZero();
        assertThat(process(
            project,
            List.of(project.resolve(".javan/bin/typed-array-read-finally").toString()),
            defaultProcessTimeout(),
            stress
        ).stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void objectArrayLoadsPreserveEvaluationOrderAndTransportFailures() throws Exception {
        final Path project = project("object-array-load-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int completed;
                private static int laterEffects;
                private static int sequence;

                private Main() {
                }

                private static Object load(final Object[] values, final int index) {
                    return values[index];
                }

                private static Object caller(final Object[] values, final int index) {
                    final Object value = load(values, index);
                    completed++;
                    return value;
                }

                private static Object caughtNull(final Object[] values, final int index) {
                    try {
                        return caller(values, index);
                    } catch (final NullPointerException expected) {
                        return "null";
                    }
                }

                private static Object caughtBounds(final Object[] values, final int index) {
                    try {
                        return caller(values, index);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return "bounds";
                    }
                }

                private static Object[] orderedArray(final Object[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static Object orderedLoad(final Object[] values, final int index) {
                    return orderedArray(values)[orderedIndex(index)];
                }

                private static void discardedLoad(final Object[] values, final int index) {
                    final Object ignored = values[index];
                    completed++;
                }

                private static boolean laterEffect() {
                    laterEffects++;
                    return true;
                }

                private static boolean largerExpression(final Object[] values, final int index) {
                    return values[index] == null || laterEffect();
                }

                public static void main(final String[] args) {
                    final String marker = "marker";
                    final Object[] values = new Object[] { marker, null };
                    System.out.println(load(values, 0) == marker);
                    System.out.println(load(values, 1) == null);
                    System.out.println(caughtNull(null, -1));
                    System.out.println(completed);
                    System.out.println(caughtBounds(values, -1));
                    System.out.println(caughtBounds(values, 2));
                    System.out.println(completed);

                    sequence = 0;
                    try {
                        orderedLoad(null, 9);
                    } catch (final NullPointerException expected) {
                        System.out.println("null:" + sequence);
                    }
                    sequence = 0;
                    try {
                        orderedLoad(values, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("bounds:" + sequence);
                    }

                    try {
                        discardedLoad(values, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("discarded");
                    }
                    System.out.println(completed);
                    try {
                        largerExpression(values, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("larger");
                    }
                    System.out.println(laterEffects);
                    System.out.println(largerExpression(values, 0));
                    System.out.println(laterEffects);
                    System.out.println(largerExpression(values, 1));
                    System.out.println(laterEffects);

                    System.out.println(caughtBounds(values, 0));
                    System.out.println(caughtBounds(values, 1) == null);
                    System.out.println(completed);
                    System.out.println(caughtBounds(values, 0));
                    System.out.println(completed);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            null
            0
            bounds
            bounds
            0
            null:12
            bounds:12
            discarded
            0
            larger
            0
            true
            1
            true
            1
            marker
            true
            2
            marker
            3
            """);
    }

    @Test
    void uncaughtObjectArrayLoadStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("object-array-load-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static Object load(final Object[] values, final int index) {
                    return values[index];
                }

                private static Object caller(final Object[] values, final int index) {
                    final Object value = load(values, index);
                    effects++;
                    System.out.println("effect");
                    return value;
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    caller(new Object[1], 1);
                    System.out.println("after:" + effects);
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "return values[index];"
        );
    }

    @Test
    void intArrayLoadsPreserveEvaluationOrderAndTransportFailures() throws Exception {
        final Path project = project("int-array-load-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int completed;
                private static int laterEffects;
                private static int sequence;

                private Main() {
                }

                private static int load(final int[] values, final int index) {
                    return values[index];
                }

                private static int caller(final int[] values, final int index) {
                    final int value = load(values, index);
                    completed++;
                    return value;
                }

                private static int caughtNull(final int[] values, final int index) {
                    try {
                        return caller(values, index);
                    } catch (final NullPointerException expected) {
                        return -10;
                    }
                }

                private static int caughtBounds(final int[] values, final int index) {
                    try {
                        return caller(values, index);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -20;
                    }
                }

                private static int directCaughtNull(final int[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final NullPointerException expected) {
                        return -30;
                    }
                }

                private static int directCaughtBounds(final int[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -40;
                    }
                }

                private static int[] orderedArray(final int[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static int orderedLoad(final int[] values, final int index) {
                    return orderedArray(values)[orderedIndex(index)];
                }

                private static void discardedLoad(final int[] values, final int index) {
                    final int ignored = values[index];
                    completed++;
                }

                private static boolean laterEffect() {
                    laterEffects++;
                    return true;
                }

                private static boolean largerExpression(final int[] values, final int index) {
                    return values[index] == 0 || laterEffect();
                }

                private static int loadThenReplace(int[] values) {
                    return values[0] + (values = new int[] {99})[0];
                }

                public static void main(final String[] args) {
                    final int[] values = new int[] {7, 0};
                    System.out.println(load(values, 0));
                    System.out.println(load(values, 1));
                    System.out.println(caughtNull(null, -1));
                    System.out.println(completed);
                    System.out.println(caughtBounds(values, -1));
                    System.out.println(caughtBounds(values, 2));
                    System.out.println(completed);
                    System.out.println(directCaughtNull(null, -1));
                    System.out.println(directCaughtBounds(values, -1));
                    System.out.println(directCaughtBounds(values, 2));

                    sequence = 0;
                    try {
                        orderedLoad(null, 9);
                    } catch (final NullPointerException expected) {
                        System.out.println("null:" + sequence);
                    }
                    sequence = 0;
                    try {
                        orderedLoad(values, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("bounds:" + sequence);
                    }

                    try {
                        discardedLoad(values, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("discarded");
                    }
                    System.out.println(completed);
                    try {
                        largerExpression(values, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("larger");
                    }
                    System.out.println(laterEffects);
                    System.out.println(largerExpression(values, 0));
                    System.out.println(laterEffects);
                    System.out.println(largerExpression(values, 1));
                    System.out.println(laterEffects);
                    System.out.println(loadThenReplace(values));

                    System.out.println(caughtBounds(values, 0));
                    System.out.println(caughtBounds(values, 1));
                    System.out.println(completed);
                    System.out.println(caughtBounds(values, 0));
                    System.out.println(completed);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            7
            0
            -10
            0
            -20
            -20
            0
            -30
            -40
            -40
            null:12
            bounds:12
            discarded
            0
            larger
            0
            true
            1
            true
            1
            106
            7
            0
            2
            7
            3
            """);
    }

    @Test
    void uncaughtIntArrayLoadStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("int-array-load-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static int load(final int[] values, final int index) {
                    return values[index];
                }

                private static int caller(final int[] values, final int index) {
                    final int value = load(values, index);
                    effects++;
                    System.out.println("effect");
                    return value;
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    caller(args.length == 0 ? new int[1] : null, 1);
                    System.out.println("after:" + effects);
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "return values[index];"
        );
        final ProcessResult nullResult = process(
            project,
            List.of(project.resolve(".javan/bin/int-array-load-uncaught").toString(), "null")
        );
        assertThat(nullResult.exitCode()).isNotZero();
        assertThat(nullResult.stdout()).isEqualTo("before\n");
        assertThat(nullResult.stderr()).contains(
            "java/lang/NullPointerException",
            "return values[index];"
        );
    }

    @Test
    void longArrayLoadsPreserveEvaluationOrderAndTransportFailures() throws Exception {
        final Path project = project("long-array-load-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int completed;
                private static int sequence;

                private Main() {
                }

                private static long load(final long[] values, final int index) {
                    return values[index];
                }

                private static long caller(final long[] values, final int index) {
                    final long value = load(values, index);
                    completed++;
                    return value;
                }

                private static long caughtNull(final long[] values, final int index) {
                    try {
                        return caller(values, index);
                    } catch (final NullPointerException expected) {
                        return -10L;
                    }
                }

                private static long caughtBounds(final long[] values, final int index) {
                    try {
                        return caller(values, index);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -20L;
                    }
                }

                private static long directCaughtNull(final long[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final NullPointerException expected) {
                        return -30L;
                    }
                }

                private static long directCaughtBounds(final long[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -40L;
                    }
                }

                private static long[] orderedArray(final long[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static long orderedLoad(final long[] values, final int index) {
                    return orderedArray(values)[orderedIndex(index)];
                }

                private static long loadThenReplace(long[] values) {
                    return values[2] + (values = new long[] {9L})[0];
                }

                private static long mutateFirst(final long[] values) {
                    values[0] = 99L;
                    return 1L;
                }

                private static long loadThenMutate(final long[] values) {
                    return values[0] + mutateFirst(values);
                }

                public static void main(final String[] args) {
                    final long[] values = new long[] {Long.MAX_VALUE, 0L, -7L};
                    System.out.println(load(values, 0));
                    System.out.println(load(values, 1));
                    System.out.println(caughtNull(null, -1));
                    System.out.println(completed);
                    System.out.println(caughtBounds(values, -1));
                    System.out.println(caughtBounds(values, 3));
                    System.out.println(completed);
                    System.out.println(directCaughtNull(null, -1));
                    System.out.println(directCaughtBounds(values, 3));

                    sequence = 0;
                    try {
                        orderedLoad(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("null:" + sequence);
                    }
                    sequence = 0;
                    try {
                        orderedLoad(values, 3);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("bounds:" + sequence);
                    }

                    System.out.println(loadThenReplace(values));
                    final long[] mutable = new long[] {5L};
                    System.out.println(loadThenMutate(mutable) + ":" + mutable[0]);
                    System.out.println(caughtBounds(values, 0));
                    System.out.println(caughtBounds(values, 1));
                    System.out.println(completed);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            9223372036854775807
            0
            -10
            0
            -20
            -20
            0
            -30
            -40
            null:12
            bounds:12
            2
            6:99
            9223372036854775807
            0
            2
            """);
    }

    @Test
    void uncaughtLongArrayLoadStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("long-array-load-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static long load(final long[] values, final int index) {
                    return values[index];
                }

                private static long caller(final long[] values, final int index) {
                    final long value = load(values, index);
                    effects++;
                    System.out.println("effect");
                    return value;
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    caller(args.length == 0 ? new long[1] : null, 1);
                    System.out.println("after:" + effects);
                }
            }
            """);

        build(project);
        final ProcessResult bounds = nativeRun(project);
        assertThat(bounds.exitCode()).isNotZero();
        assertThat(bounds.stdout()).isEqualTo("before\n");
        assertThat(bounds.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "return values[index];"
        );

        final ProcessResult nullResult = process(
            project,
            List.of(project.resolve(".javan/bin/long-array-load-uncaught").toString(), "null")
        );
        assertThat(nullResult.exitCode()).isNotZero();
        assertThat(nullResult.stdout()).isEqualTo("before\n");
        assertThat(nullResult.stderr()).contains(
            "java/lang/NullPointerException",
            "return values[index];"
        );
    }

    @Test
    void floatingArrayLoadsPreserveBitsAndTransportFailures() throws Exception {
        final Path project = project("floating-array-load-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int completed;
                private static int sequence;
                private static int cleanups;

                private Main() {
                }

                private static float loadFloat(final float[] values, final int index) {
                    return values[index];
                }

                private static double loadDouble(final double[] values, final int index) {
                    return values[index];
                }

                private static float floatCaller(final float[] values, final int index) {
                    final float value = loadFloat(values, index);
                    completed++;
                    return value;
                }

                private static double doubleCaller(final double[] values, final int index) {
                    final double value = loadDouble(values, index);
                    completed++;
                    return value;
                }

                private static float caughtFloatNull(final float[] values, final int index) {
                    try {
                        return floatCaller(values, index);
                    } catch (final NullPointerException expected) {
                        return -10.0F;
                    }
                }

                private static double caughtDoubleBounds(final double[] values, final int index) {
                    try {
                        return doubleCaller(values, index);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -20.0D;
                    }
                }

                private static float directFloatBounds(final float[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -30.0F;
                    }
                }

                private static double directDoubleNull(final double[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final NullPointerException expected) {
                        return -40.0D;
                    }
                }

                private static float[] orderedFloatArray(final float[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static double[] orderedDoubleArray(final double[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static float orderedFloatLoad(final float[] values, final int index) {
                    return orderedFloatArray(values)[orderedIndex(index)];
                }

                private static double orderedDoubleLoad(final double[] values, final int index) {
                    return orderedDoubleArray(values)[orderedIndex(index)];
                }

                private static float loadThenReplace(float[] values) {
                    return values[0] + (values = new float[] {4.0F})[0];
                }

                private static double mutateDouble(final double[] values) {
                    values[0] = 99.0D;
                    return 1.0D;
                }

                private static double loadThenMutate(final double[] values) {
                    return values[0] + mutateDouble(values);
                }

                private static float floatFinally(final float[] values, final int index) {
                    try {
                        return values[index];
                    } finally {
                        cleanups++;
                    }
                }

                private static double doubleFinally(final double[] values, final int index) {
                    try {
                        return values[index];
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final float[] floats = new float[] {
                        0.0F,
                        -0.0F,
                        Float.intBitsToFloat(0x7fc12345),
                        Float.POSITIVE_INFINITY
                    };
                    final double[] doubles = new double[] {
                        0.0D,
                        -0.0D,
                        Double.longBitsToDouble(0x7ff8123456789abCL),
                        Double.NEGATIVE_INFINITY
                    };
                    for (int index = 0; index < floats.length; index++) {
                        System.out.println(Float.floatToRawIntBits(floatCaller(floats, index)));
                    }
                    for (int index = 0; index < doubles.length; index++) {
                        System.out.println(Double.doubleToRawLongBits(doubleCaller(doubles, index)));
                    }
                    System.out.println(caughtFloatNull(null, -1));
                    System.out.println(caughtDoubleBounds(doubles, 4));
                    System.out.println(directFloatBounds(floats, -1));
                    System.out.println(directDoubleNull(null, 4));
                    System.out.println(completed);

                    sequence = 0;
                    try {
                        orderedFloatLoad(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("float-null:" + sequence);
                    }
                    sequence = 0;
                    try {
                        orderedDoubleLoad(doubles, 4);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("double-bounds:" + sequence);
                    }

                    System.out.println(loadThenReplace(new float[] {2.0F}));
                    final double[] mutable = new double[] {5.0D};
                    System.out.println(loadThenMutate(mutable) + ":" + mutable[0]);

                    try {
                        floatFinally(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("float-cleanup");
                    }
                    try {
                        doubleFinally(doubles, 4);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("double-cleanup");
                    }
                    System.out.println(cleanups);
                    System.out.println(Float.floatToRawIntBits(floatFinally(floats, 2)));
                    System.out.println(Double.doubleToRawLongBits(doubleFinally(doubles, 2)));
                    System.out.println(cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, environment)).isEqualTo(jvmOutput).isEqualTo("""
            0
            -2147483648
            2143363909
            2139095040
            0
            -9223372036854775808
            9221140253039434428
            -4503599627370496
            -10.0
            -20.0
            -30.0
            -40.0
            8
            float-null:12
            double-bounds:12
            6.0
            6.0:99.0
            float-cleanup
            double-cleanup
            2
            2143363909
            9221140253039434428
            4
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.stderr()).isEmpty();
        assertThat(release.exitCode()).isZero();
        final ProcessResult releaseRun = process(
            project,
            List.of(project.resolve(".javan/bin/floating-array-load-transport").toString()),
            defaultProcessTimeout(),
            environment
        );
        assertThat(releaseRun.stderr()).isEmpty();
        assertThat(releaseRun.exitCode()).isZero();
        assertThat(releaseRun.stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtFloatingArrayLoadStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("floating-array-load-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static float floatLoad(final float[] values, final int index) {
                    return values[index];
                }

                private static double doubleLoad(final double[] values, final int index) {
                    return values[index];
                }

                private static void floatCaller() {
                    floatLoad(new float[1], 1);
                    System.out.println("effect");
                }

                private static void doubleCaller() {
                    doubleLoad(null, -1);
                    System.out.println("effect");
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    if (args.length == 0) {
                        floatCaller();
                    } else {
                        doubleCaller();
                    }
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult bounds = nativeRun(project);
        assertThat(bounds.exitCode()).isNotZero();
        assertThat(bounds.stdout()).isEqualTo("before\n");
        assertThat(bounds.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "return values[index];"
        );

        final ProcessResult nullResult = process(
            project,
            List.of(project.resolve(".javan/bin/floating-array-load-uncaught").toString(), "null")
        );
        assertThat(nullResult.exitCode()).isNotZero();
        assertThat(nullResult.stdout()).isEqualTo("before\n");
        assertThat(nullResult.stderr()).contains(
            "java/lang/NullPointerException",
            "return values[index];"
        );
    }

    @Test
    void narrowArrayLoadsPreserveValuesAndTransportFailures() throws Exception {
        final Path project = project("narrow-array-load-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int completed;
                private static int sequence;
                private static int cleanups;

                private Main() {
                }

                private static int loadByte(final byte[] values, final int index) {
                    return values[index];
                }

                private static int loadBoolean(final boolean[] values, final int index) {
                    return values[index] ? 1 : 0;
                }

                private static int loadChar(final char[] values, final int index) {
                    return values[index];
                }

                private static int loadShort(final short[] values, final int index) {
                    return values[index];
                }

                private static int byteCaller(final byte[] values, final int index) {
                    final int result = loadByte(values, index);
                    completed++;
                    return result;
                }

                private static int booleanCaller(final boolean[] values, final int index) {
                    final int result = loadBoolean(values, index);
                    completed++;
                    return result;
                }

                private static int charCaller(final char[] values, final int index) {
                    final int result = loadChar(values, index);
                    completed++;
                    return result;
                }

                private static int shortCaller(final short[] values, final int index) {
                    final int result = loadShort(values, index);
                    completed++;
                    return result;
                }

                private static int caughtByteNull(final byte[] values, final int index) {
                    try {
                        return byteCaller(values, index);
                    } catch (final NullPointerException expected) {
                        return -10;
                    }
                }

                private static int caughtBooleanBounds(final boolean[] values, final int index) {
                    try {
                        return booleanCaller(values, index);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -20;
                    }
                }

                private static int directCharBounds(final char[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -30;
                    }
                }

                private static int directShortNull(final short[] values, final int index) {
                    try {
                        return values[index];
                    } catch (final NullPointerException expected) {
                        return -40;
                    }
                }

                private static byte[] orderedArray(final byte[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static int orderedLoad(final byte[] values, final int index) {
                    return orderedArray(values)[orderedIndex(index)];
                }

                private static int loadThenReplace(byte[] values) {
                    return values[0] + (values = new byte[] {4})[0];
                }

                private static int mutateChar(final char[] values) {
                    values[0] = 99;
                    return 1;
                }

                private static int loadThenMutate(final char[] values) {
                    return values[0] + mutateChar(values);
                }

                private static int byteFinally(final byte[] values, final int index) {
                    try {
                        return values[index];
                    } finally {
                        cleanups++;
                    }
                }

                private static int shortFinally(final short[] values, final int index) {
                    try {
                        return values[index];
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final byte[] bytes = {Byte.MIN_VALUE, Byte.MAX_VALUE};
                    final boolean[] booleans = {false, true};
                    final char[] chars = {0, Character.MAX_VALUE};
                    final short[] shorts = {Short.MIN_VALUE, Short.MAX_VALUE};
                    System.out.println(byteCaller(bytes, 0));
                    System.out.println(byteCaller(bytes, 1));
                    System.out.println(booleanCaller(booleans, 0));
                    System.out.println(booleanCaller(booleans, 1));
                    System.out.println(charCaller(chars, 0));
                    System.out.println(charCaller(chars, 1));
                    System.out.println(shortCaller(shorts, 0));
                    System.out.println(shortCaller(shorts, 1));
                    System.out.println(caughtByteNull(null, -1));
                    System.out.println(caughtBooleanBounds(booleans, 2));
                    System.out.println(directCharBounds(chars, -1));
                    System.out.println(directShortNull(null, 2));
                    System.out.println(completed);

                    sequence = 0;
                    try {
                        orderedLoad(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("byte-null:" + sequence);
                    }
                    System.out.println(loadThenReplace(new byte[] {2}));
                    final char[] mutable = {5};
                    System.out.println(loadThenMutate(mutable) + ":" + (int) mutable[0]);

                    try {
                        byteFinally(null, -1);
                    } catch (final NullPointerException expected) {
                        System.out.println("byte-cleanup");
                    }
                    try {
                        shortFinally(shorts, 2);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("short-cleanup");
                    }
                    System.out.println(cleanups);
                    System.out.println(byteFinally(bytes, 0));
                    System.out.println(shortFinally(shorts, 1));
                    System.out.println(cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, environment)).isEqualTo(jvmOutput).isEqualTo("""
            -128
            127
            0
            1
            0
            65535
            -32768
            32767
            -10
            -20
            -30
            -40
            8
            byte-null:12
            6
            6:99
            byte-cleanup
            short-cleanup
            2
            -128
            32767
            4
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.stderr()).isEmpty();
        assertThat(release.exitCode()).isZero();
        final ProcessResult releaseRun = process(
            project,
            List.of(project.resolve(".javan/bin/narrow-array-load-transport").toString()),
            defaultProcessTimeout(),
            environment
        );
        assertThat(releaseRun.stderr()).isEmpty();
        assertThat(releaseRun.exitCode()).isZero();
        assertThat(releaseRun.stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtNarrowArrayLoadStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("narrow-array-load-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static int shortLoad(final short[] values, final int index) {
                    return values[index];
                }

                private static int booleanLoad(final boolean[] values, final int index) {
                    return values[index] ? 1 : 0;
                }

                private static void boundsCaller() {
                    shortLoad(new short[1], 1);
                    System.out.println("effect");
                }

                private static void nullCaller() {
                    booleanLoad(null, -1);
                    System.out.println("effect");
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    if (args.length == 0) {
                        boundsCaller();
                    } else {
                        nullCaller();
                    }
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult bounds = nativeRun(project);
        assertThat(bounds.exitCode()).isNotZero();
        assertThat(bounds.stdout()).isEqualTo("before\n");
        assertThat(bounds.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "return values[index];"
        );

        final ProcessResult nullResult = process(
            project,
            List.of(project.resolve(".javan/bin/narrow-array-load-uncaught").toString(), "null")
        );
        assertThat(nullResult.exitCode()).isNotZero();
        assertThat(nullResult.stdout()).isEqualTo("before\n");
        assertThat(nullResult.stderr()).contains(
            "java/lang/NullPointerException",
            "return values[index] ? 1 : 0;"
        );
    }

    @Test
    void intAndLongArrayStoresPreserveOrderAndTransportFailures() throws Exception {
        final Path project = project("int-long-array-store-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int sequence;
                private static int completed;
                private static int cleanups;
                private static int[] currentInts;
                private static long[] currentLongs;

                private Main() {
                }

                private static int[] orderedInts(final int[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static long[] orderedLongs(final long[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static int orderedIntValue(final int value) {
                    sequence = sequence * 10 + 3;
                    return value;
                }

                private static long orderedLongValue(final long value) {
                    sequence = sequence * 10 + 3;
                    return value;
                }

                private static int failingIntValue() {
                    sequence = sequence * 10 + 3;
                    throw new IllegalStateException("int-rhs");
                }

                private static long failingLongValue() {
                    sequence = sequence * 10 + 3;
                    throw new IllegalStateException("long-rhs");
                }

                private static int replaceIntsAndReturnIndex() {
                    currentInts = new int[] {90};
                    return 0;
                }

                private static long replaceLongsAndReturnValue() {
                    currentLongs = new long[] {91L};
                    return 43L;
                }

                private static int storeIntoEvaluatedIntReceiver() {
                    final int[] original = {1};
                    currentInts = original;
                    currentInts[replaceIntsAndReturnIndex()] = 42;
                    return original[0] * 100 + currentInts[0];
                }

                private static long storeIntoEvaluatedLongReceiver() {
                    final long[] original = {2L};
                    currentLongs = original;
                    currentLongs[0] = replaceLongsAndReturnValue();
                    return original[0] * 100 + currentLongs[0];
                }

                private static void orderedIntStore(final int[] values, final int index, final int value) {
                    orderedInts(values)[orderedIndex(index)] = orderedIntValue(value);
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void orderedLongStore(final long[] values, final int index, final long value) {
                    orderedLongs(values)[orderedIndex(index)] = orderedLongValue(value);
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void intRhsFailure(final int[] values, final int index) {
                    orderedInts(values)[orderedIndex(index)] = failingIntValue();
                }

                private static void longRhsFailure(final long[] values, final int index) {
                    orderedLongs(values)[orderedIndex(index)] = failingLongValue();
                }

                private static int directIntCatch(final int[] values, final int index, final int value) {
                    try {
                        values[index] = value;
                        return value;
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -1;
                    }
                }

                private static void intFinally(final int[] values, final int index, final int value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                private static void longFinally(final long[] values, final int index, final long value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final int[] ints = {7, 8};
                    final long[] longs = {11L, 12L};

                    sequence = 0;
                    orderedIntStore(ints, 1, Integer.MIN_VALUE);
                    System.out.println(sequence);
                    System.out.println(ints[1]);
                    System.out.println(completed);

                    sequence = 0;
                    try {
                        orderedIntStore(null, -1, 37);
                    } catch (final NullPointerException expected) {
                        System.out.println("int-null:" + sequence);
                    }
                    sequence = 0;
                    try {
                        orderedLongStore(longs, 2, Long.MAX_VALUE);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("long-bounds:" + sequence);
                    }

                    sequence = 0;
                    try {
                        intRhsFailure(null, -1);
                    } catch (final IllegalStateException expected) {
                        System.out.println(expected.getMessage() + ":" + sequence);
                    }
                    sequence = 0;
                    try {
                        longRhsFailure(longs, 2);
                    } catch (final IllegalStateException expected) {
                        System.out.println(expected.getMessage() + ":" + sequence);
                    }
                    System.out.println(ints[0] + ":" + ints[1]);
                    System.out.println(longs[0] + ":" + longs[1]);
                    System.out.println(directIntCatch(ints, 2, 99) + ":" + ints[0]);

                    try {
                        intFinally(null, -1, 41);
                    } catch (final NullPointerException expected) {
                        System.out.println("int-cleanup");
                    }
                    longFinally(longs, 0, Long.MIN_VALUE);
                    System.out.println(longs[0] + ":" + cleanups);

                    sequence = 0;
                    orderedLongStore(longs, 1, Long.MAX_VALUE);
                    System.out.println(sequence);
                    System.out.println(longs[1]);
                    System.out.println(completed);
                    intFinally(ints, 0, Integer.MAX_VALUE);
                    System.out.println(ints[0] + ":" + cleanups);
                    System.out.println(storeIntoEvaluatedIntReceiver());
                    System.out.println(storeIntoEvaluatedLongReceiver());
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, environment)).isEqualTo(jvmOutput).isEqualTo("""
            1234
            -2147483648
            1
            int-null:123
            long-bounds:123
            int-rhs:123
            long-rhs:123
            7:-2147483648
            11:12
            -1:7
            int-cleanup
            -9223372036854775808:2
            1234
            9223372036854775807
            2
            2147483647:3
            4290
            4391
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.stderr()).isEmpty();
        assertThat(release.exitCode()).isZero();
        final ProcessResult releaseRun = process(
            project,
            List.of(project.resolve(".javan/bin/int-long-array-store-transport").toString()),
            defaultProcessTimeout(),
            environment
        );
        assertThat(releaseRun.stderr()).isEmpty();
        assertThat(releaseRun.exitCode()).isZero();
        assertThat(releaseRun.stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtIntAndLongArrayStoreStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("int-long-array-store-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static void intStore(final int[] values, final int index, final int value) {
                    values[index] = value;
                }

                private static void longStore(final long[] values, final int index, final long value) {
                    values[index] = value;
                }

                private static void boundsCaller() {
                    intStore(new int[1], 1, 37);
                    System.out.println("effect");
                }

                private static void nullCaller() {
                    longStore(null, -1, 41L);
                    System.out.println("effect");
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    if (args.length == 0) {
                        boundsCaller();
                    } else {
                        nullCaller();
                    }
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult bounds = nativeRun(project);
        assertThat(bounds.exitCode()).isNotZero();
        assertThat(bounds.stdout()).isEqualTo("before\n");
        assertThat(bounds.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "values[index] = value;"
        );

        final ProcessResult nullResult = process(
            project,
            List.of(project.resolve(".javan/bin/int-long-array-store-uncaught").toString(), "null")
        );
        assertThat(nullResult.exitCode()).isNotZero();
        assertThat(nullResult.stdout()).isEqualTo("before\n");
        assertThat(nullResult.stderr()).contains(
            "java/lang/NullPointerException",
            "values[index] = value;"
        );
    }

    @Test
    void floatingArrayStoresPreserveOrderBitsAndTransportFailures() throws Exception {
        final Path project = project("floating-array-store-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int sequence;
                private static int completed;
                private static int cleanups;
                private static float[] currentFloats;
                private static double[] currentDoubles;

                private Main() {
                }

                private static float[] orderedFloats(final float[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static double[] orderedDoubles(final double[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static float orderedFloatValue(final int bits) {
                    sequence = sequence * 10 + 3;
                    return Float.intBitsToFloat(bits);
                }

                private static double orderedDoubleValue(final long bits) {
                    sequence = sequence * 10 + 3;
                    return Double.longBitsToDouble(bits);
                }

                private static float failingFloatValue() {
                    sequence = sequence * 10 + 3;
                    throw new IllegalStateException("float-rhs");
                }

                private static double failingDoubleValue() {
                    sequence = sequence * 10 + 3;
                    throw new IllegalStateException("double-rhs");
                }

                private static void orderedFloatStore(final float[] values, final int index, final int bits) {
                    orderedFloats(values)[orderedIndex(index)] = orderedFloatValue(bits);
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void orderedDoubleStore(final double[] values, final int index, final long bits) {
                    orderedDoubles(values)[orderedIndex(index)] = orderedDoubleValue(bits);
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void floatRhsFailure(final float[] values, final int index) {
                    orderedFloats(values)[orderedIndex(index)] = failingFloatValue();
                }

                private static void doubleRhsFailure(final double[] values, final int index) {
                    orderedDoubles(values)[orderedIndex(index)] = failingDoubleValue();
                }

                private static int directFloatCatch(final float[] values, final int index, final float value) {
                    try {
                        values[index] = value;
                        return 1;
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -1;
                    }
                }

                private static void floatFinally(final float[] values, final int index, final float value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                private static void doubleFinally(final double[] values, final int index, final double value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                private static int replaceFloatsAndReturnIndex() {
                    currentFloats = new float[] {Float.POSITIVE_INFINITY};
                    return 0;
                }

                private static double replaceDoublesAndReturnValue() {
                    currentDoubles = new double[] {Double.NEGATIVE_INFINITY};
                    return Double.longBitsToDouble(0x7ff8000012345678L);
                }

                private static void storeIntoEvaluatedReceivers() {
                    final float[] originalFloats = {1.0F};
                    currentFloats = originalFloats;
                    currentFloats[replaceFloatsAndReturnIndex()] = Float.intBitsToFloat(0x7fc01234);
                    System.out.println(Float.floatToRawIntBits(originalFloats[0]));
                    System.out.println(Float.floatToRawIntBits(currentFloats[0]));

                    final double[] originalDoubles = {1.0};
                    currentDoubles = originalDoubles;
                    currentDoubles[0] = replaceDoublesAndReturnValue();
                    System.out.println(Double.doubleToRawLongBits(originalDoubles[0]));
                    System.out.println(Double.doubleToRawLongBits(currentDoubles[0]));
                }

                public static void main(final String[] args) {
                    final float[] floats = {Float.MAX_VALUE};
                    final double[] doubles = {Double.MAX_VALUE};
                    System.out.println(Float.floatToRawIntBits(floats[0]));
                    System.out.println(Double.doubleToRawLongBits(doubles[0]));

                    sequence = 0;
                    orderedFloatStore(floats, 0, 0x80000000);
                    System.out.println(sequence);
                    System.out.println(Float.floatToRawIntBits(floats[0]));
                    System.out.println(completed);

                    sequence = 0;
                    orderedDoubleStore(doubles, 0, 0xfff0000000000000L);
                    System.out.println(sequence);
                    System.out.println(Double.doubleToRawLongBits(doubles[0]));
                    System.out.println(completed);

                    sequence = 0;
                    try {
                        orderedFloatStore(null, -1, 0x7f800000);
                    } catch (final NullPointerException expected) {
                        System.out.println("float-null:" + sequence);
                    }
                    sequence = 0;
                    try {
                        orderedDoubleStore(doubles, 1, 0x7ff8000012345678L);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("double-bounds:" + sequence);
                    }

                    sequence = 0;
                    try {
                        floatRhsFailure(null, -1);
                    } catch (final IllegalStateException expected) {
                        System.out.println(expected.getMessage() + ":" + sequence);
                    }
                    sequence = 0;
                    try {
                        doubleRhsFailure(doubles, 1);
                    } catch (final IllegalStateException expected) {
                        System.out.println(expected.getMessage() + ":" + sequence);
                    }
                    System.out.println(Float.floatToRawIntBits(floats[0]));
                    System.out.println(Double.doubleToRawLongBits(doubles[0]));
                    System.out.println(directFloatCatch(floats, 1, Float.NaN));

                    try {
                        floatFinally(null, -1, Float.NEGATIVE_INFINITY);
                    } catch (final NullPointerException expected) {
                        System.out.println("float-cleanup");
                    }
                    doubleFinally(doubles, 0, Double.longBitsToDouble(0x7ff8000012345678L));
                    System.out.println(Double.doubleToRawLongBits(doubles[0]) + ":" + cleanups);

                    orderedFloatStore(floats, 0, 0x7f800000);
                    System.out.println(Float.floatToRawIntBits(floats[0]) + ":" + completed);
                    storeIntoEvaluatedReceivers();
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, environment)).isEqualTo(jvmOutput).isEqualTo("""
            2139095039
            9218868437227405311
            1234
            -2147483648
            1
            1234
            -4503599627370496
            2
            float-null:123
            double-bounds:123
            float-rhs:123
            double-rhs:123
            -2147483648
            -4503599627370496
            -1
            float-cleanup
            9221120237346510456:2
            2139095040:3
            2143294004
            2139095040
            9221120237346510456
            -4503599627370496
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.stderr()).isEmpty();
        assertThat(release.exitCode()).isZero();
        final ProcessResult releaseRun = process(
            project,
            List.of(project.resolve(".javan/bin/floating-array-store-transport").toString()),
            defaultProcessTimeout(),
            environment
        );
        assertThat(releaseRun.stderr()).isEmpty();
        assertThat(releaseRun.exitCode()).isZero();
        assertThat(releaseRun.stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtFloatingArrayStoreStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("floating-array-store-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static void floatStore(final float[] values, final int index, final float value) {
                    values[index] = value;
                }

                private static void doubleStore(final double[] values, final int index, final double value) {
                    values[index] = value;
                }

                private static void boundsCaller() {
                    floatStore(new float[1], 1, Float.NaN);
                    System.out.println("effect");
                }

                private static void nullCaller() {
                    doubleStore(null, -1, Double.NaN);
                    System.out.println("effect");
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    if (args.length == 0) {
                        boundsCaller();
                    } else {
                        nullCaller();
                    }
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult bounds = nativeRun(project);
        assertThat(bounds.exitCode()).isNotZero();
        assertThat(bounds.stdout()).isEqualTo("before\n");
        assertThat(bounds.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "values[index] = value;"
        );

        final ProcessResult nullResult = process(
            project,
            List.of(project.resolve(".javan/bin/floating-array-store-uncaught").toString(), "null")
        );
        assertThat(nullResult.exitCode()).isNotZero();
        assertThat(nullResult.stdout()).isEqualTo("before\n");
        assertThat(nullResult.stderr()).contains(
            "java/lang/NullPointerException",
            "values[index] = value;"
        );
    }

    @Test
    void narrowArrayStoresPreserveOrderRangesAndTransportFailures() throws Exception {
        final Path project = project("narrow-array-store-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int sequence;
                private static int completed;
                private static int cleanups;
                private static byte[] currentBytes;
                private static short[] currentShorts;

                private Main() {
                }

                private static byte[] orderedBytes(final byte[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static boolean[] orderedBooleans(final boolean[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static char[] orderedChars(final char[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static short[] orderedShorts(final short[] values) {
                    sequence = sequence * 10 + 1;
                    return values;
                }

                private static int orderedIndex(final int index) {
                    sequence = sequence * 10 + 2;
                    return index;
                }

                private static int orderedValue(final int value) {
                    sequence = sequence * 10 + 3;
                    return value;
                }

                private static int failingValue() {
                    sequence = sequence * 10 + 3;
                    throw new IllegalStateException("narrow-rhs");
                }

                private static void orderedByteStore(final byte[] values, final int index, final int value) {
                    orderedBytes(values)[orderedIndex(index)] = (byte) orderedValue(value);
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void orderedBooleanStore(final boolean[] values, final int index, final int value) {
                    orderedBooleans(values)[orderedIndex(index)] = (orderedValue(value) & 1) != 0;
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void orderedCharStore(final char[] values, final int index, final int value) {
                    orderedChars(values)[orderedIndex(index)] = (char) orderedValue(value);
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void orderedShortStore(final short[] values, final int index, final int value) {
                    orderedShorts(values)[orderedIndex(index)] = (short) orderedValue(value);
                    sequence = sequence * 10 + 4;
                    completed++;
                }

                private static void charRhsFailure(final char[] values, final int index) {
                    orderedChars(values)[orderedIndex(index)] = (char) failingValue();
                }

                private static void shortRhsFailure(final short[] values, final int index) {
                    orderedShorts(values)[orderedIndex(index)] = (short) failingValue();
                }

                private static int directByteCatch(final byte[] values, final int index, final byte value) {
                    try {
                        values[index] = value;
                        return 1;
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        return -1;
                    }
                }

                private static void byteFinally(final byte[] values, final int index, final byte value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                private static void booleanFinally(final boolean[] values, final int index, final boolean value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                private static void charFinally(final char[] values, final int index, final char value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                private static void shortFinally(final short[] values, final int index, final short value) {
                    try {
                        values[index] = value;
                    } finally {
                        cleanups++;
                    }
                }

                private static int replaceBytesAndReturnIndex() {
                    currentBytes = new byte[] {17};
                    return 0;
                }

                private static int replaceShortsAndReturnValue() {
                    currentShorts = new short[] {19};
                    return 0x1ffff;
                }

                private static void storeIntoEvaluatedReceivers() {
                    final byte[] originalBytes = {11};
                    currentBytes = originalBytes;
                    currentBytes[replaceBytesAndReturnIndex()] = (byte) 37;
                    System.out.println(originalBytes[0] + ":" + currentBytes[0]);

                    final short[] originalShorts = {13};
                    currentShorts = originalShorts;
                    currentShorts[0] = (short) replaceShortsAndReturnValue();
                    System.out.println(originalShorts[0] + ":" + currentShorts[0]);
                }

                public static void main(final String[] args) {
                    final byte[] bytes = {-1};
                    final boolean[] booleans = {true};
                    final char[] chars = {'X'};
                    final short[] shorts = {-1};

                    sequence = 0;
                    orderedByteStore(bytes, 0, 0x180);
                    System.out.println(sequence + ":" + bytes[0]);
                    sequence = 0;
                    orderedBooleanStore(booleans, 0, 0x18000);
                    System.out.println(sequence + ":" + booleans[0]);
                    sequence = 0;
                    orderedCharStore(chars, 0, 0x1ffff);
                    System.out.println(sequence + ":" + (int) chars[0]);
                    sequence = 0;
                    orderedShortStore(shorts, 0, 0x18000);
                    System.out.println(sequence + ":" + shorts[0]);
                    System.out.println(completed);

                    sequence = 0;
                    try {
                        orderedByteStore(null, -1, 0x1ffff);
                    } catch (final NullPointerException expected) {
                        System.out.println("byte-null:" + sequence);
                    }
                    sequence = 0;
                    try {
                        orderedBooleanStore(booleans, 1, 0x1ffff);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("boolean-bounds:" + sequence);
                    }
                    sequence = 0;
                    try {
                        charRhsFailure(null, -1);
                    } catch (final IllegalStateException expected) {
                        System.out.println(expected.getMessage() + ":" + sequence);
                    }
                    sequence = 0;
                    try {
                        shortRhsFailure(shorts, 1);
                    } catch (final IllegalStateException expected) {
                        System.out.println(expected.getMessage() + ":" + sequence);
                    }
                    System.out.println(bytes[0] + ":" + booleans[0] + ":" + (int) chars[0] + ":" + shorts[0]);
                    System.out.println(directByteCatch(bytes, 1, (byte) 99));

                    try {
                        byteFinally(null, -1, (byte) 1);
                    } catch (final NullPointerException expected) {
                        System.out.println("byte-cleanup");
                    }
                    try {
                        booleanFinally(booleans, 1, true);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("boolean-cleanup");
                    }
                    try {
                        charFinally(null, -1, 'A');
                    } catch (final NullPointerException expected) {
                        System.out.println("char-cleanup");
                    }
                    try {
                        shortFinally(shorts, 1, (short) 1);
                    } catch (final ArrayIndexOutOfBoundsException expected) {
                        System.out.println("short-cleanup");
                    }
                    System.out.println(cleanups);

                    orderedBooleanStore(booleans, 0, 0x1ffff);
                    orderedCharStore(chars, 0, 0x18000);
                    orderedShortStore(shorts, 0, 0x1ffff);
                    System.out.println(booleans[0] + ":" + (int) chars[0] + ":" + shorts[0] + ":" + completed);
                    storeIntoEvaluatedReceivers();
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, environment)).isEqualTo(jvmOutput).isEqualTo("""
            1234:-128
            1234:false
            1234:65535
            1234:-32768
            4
            byte-null:123
            boolean-bounds:123
            narrow-rhs:123
            narrow-rhs:123
            -128:false:65535:-32768
            -1
            byte-cleanup
            boolean-cleanup
            char-cleanup
            short-cleanup
            4
            true:32768:-1:7
            37:17
            -1:19
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.stderr()).isEmpty();
        assertThat(release.exitCode()).isZero();
        final ProcessResult releaseRun = process(
            project,
            List.of(project.resolve(".javan/bin/narrow-array-store-transport").toString()),
            defaultProcessTimeout(),
            environment
        );
        assertThat(releaseRun.stderr()).isEmpty();
        assertThat(releaseRun.exitCode()).isZero();
        assertThat(releaseRun.stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtNarrowArrayStoreStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("narrow-array-store-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static void byteStore(final byte[] values, final int index, final byte value) {
                    values[index] = value;
                }

                private static void shortStore(final short[] values, final int index, final short value) {
                    values[index] = value;
                }

                private static void boundsCaller() {
                    byteStore(new byte[1], 1, (byte) 37);
                    System.out.println("effect");
                }

                private static void nullCaller() {
                    shortStore(null, -1, (short) 41);
                    System.out.println("effect");
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    if (args.length == 0) {
                        boundsCaller();
                    } else {
                        nullCaller();
                    }
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult bounds = nativeRun(project);
        assertThat(bounds.exitCode()).isNotZero();
        assertThat(bounds.stdout()).isEqualTo("before\n");
        assertThat(bounds.stderr()).contains(
            "java/lang/ArrayIndexOutOfBoundsException",
            "values[index] = value;"
        );

        final ProcessResult nullResult = process(
            project,
            List.of(project.resolve(".javan/bin/narrow-array-store-uncaught").toString(), "null")
        );
        assertThat(nullResult.exitCode()).isNotZero();
        assertThat(nullResult.stdout()).isEqualTo("before\n");
        assertThat(nullResult.stderr()).contains(
            "java/lang/NullPointerException",
            "values[index] = value;"
        );
    }

    @Test
    void arrayLengthPreservesValuesAndTransportsNullFailures() throws Exception {
        final Path project = project("array-length-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int completed;
                private static int observations;

                private Main() {
                }

                private static int referenceLength(final Object[] values) {
                    return values.length;
                }

                private static int primitiveLength(final long[] values) {
                    return values.length;
                }

                private static int referenceCaller(final Object[] values) {
                    final int length = referenceLength(values);
                    completed++;
                    return length;
                }

                private static int primitiveCaller(final long[] values) {
                    final int length = primitiveLength(values);
                    completed++;
                    return length;
                }

                private static int caughtReference(final Object[] values) {
                    try {
                        return referenceCaller(values);
                    } catch (final NullPointerException expected) {
                        return -1;
                    }
                }

                private static int caughtPrimitive(final long[] values) {
                    try {
                        return primitiveCaller(values);
                    } catch (final NullPointerException expected) {
                        return -1;
                    }
                }

                private static int directCaughtReference(final Object[] values) {
                    try {
                        return values.length;
                    } catch (final NullPointerException expected) {
                        return -2;
                    }
                }

                private static int directCaughtPrimitive(final long[] values) {
                    try {
                        return values.length;
                    } catch (final NullPointerException expected) {
                        return -2;
                    }
                }

                private static Object[] observed(final Object[] values) {
                    observations++;
                    return values;
                }

                private static void discardedLength(final Object[] values) {
                    final int ignored = observed(values).length;
                    completed++;
                }

                public static void main(final String[] args) {
                    System.out.println(referenceCaller(new String[3]));
                    System.out.println(referenceCaller(new Object[0]));
                    System.out.println(primitiveCaller(new long[2]));
                    System.out.println(primitiveCaller(new long[0]));
                    System.out.println(completed);
                    System.out.println(caughtReference(null));
                    System.out.println(caughtPrimitive(null));
                    System.out.println(directCaughtReference(null));
                    System.out.println(directCaughtPrimitive(null));
                    System.out.println(completed);
                    try {
                        discardedLength(null);
                    } catch (final NullPointerException expected) {
                        System.out.println("discarded:" + observations);
                    }
                    System.out.println(completed);
                    System.out.println(caughtReference(new String[1]));
                    System.out.println(caughtPrimitive(new long[4]));
                    System.out.println(completed);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            3
            0
            2
            0
            4
            -1
            -1
            -2
            -2
            4
            discarded:1
            4
            1
            4
            6
            """);
    }

    @Test
    void arrayLengthSnapshotsValueBeforeLocalReassignment() throws Exception {
        final Path project = project("array-length-local-snapshot");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static int referenceSnapshot(final int size) {
                    Object[] values = new String[size];
                    return values.length + (values = new String[7]).length;
                }

                private static int primitiveNestedSnapshot(final int size) {
                    int[] values = new int[size];
                    return (values.length + 2) + (values = new int[7]).length;
                }

                private static int unrelatedLocal(final int size) {
                    final int[] values = new int[size];
                    int[] other = new int[4];
                    return (values.length + 2) + (other = new int[7]).length;
                }

                public static void main(final String[] args) {
                    System.out.println(referenceSnapshot(2));
                    System.out.println(primitiveNestedSnapshot(2));
                    System.out.println(unrelatedLocal(2));
                    System.out.println(referenceSnapshot(0));
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> stress = Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, stress)).isEqualTo(jvmOutput).isEqualTo("""
            9
            11
            11
            7
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.exitCode()).as(release.stderr()).isZero();
        assertThat(process(
            project,
            List.of(project.resolve(".javan/bin/array-length-local-snapshot").toString()),
            defaultProcessTimeout(),
            stress
        ).stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtArrayLengthStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("array-length-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static int length(final int[] values) {
                    return values.length;
                }

                private static int caller(final int[] values) {
                    final int length = length(values);
                    System.out.println("effect");
                    return length;
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    caller(null);
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains(
            "java/lang/NullPointerException",
            "return values.length;"
        );
    }

    @Test
    void stringAndBoxedCheckcastsRunFinallyBeforeReturningOrPropagating() throws Exception {
        final Path project = project("string-boxed-checkcast-finally");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int cleanups;

                private Main() {
                }

                private static String stringWithCleanup(final Object value) {
                    try {
                        return (String) value;
                    } finally {
                        cleanups++;
                    }
                }

                private static Integer integerWithCleanup(final Object value) {
                    try {
                        return (Integer) value;
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final Object text = "sample";
                    final Object integer = Integer.valueOf(900);
                    System.out.println(stringWithCleanup(text) == text);
                    System.out.println(integerWithCleanup(integer) == integer);
                    System.out.println(stringWithCleanup(null) == null);
                    System.out.println(integerWithCleanup(null) == null);
                    System.out.println(cleanups);
                    try {
                        stringWithCleanup(integer);
                    } catch (final ClassCastException expected) {
                        System.out.println(cleanups);
                    }
                    try {
                        integerWithCleanup(text);
                    } catch (final ClassCastException expected) {
                        System.out.println(cleanups);
                    }
                    System.out.println(stringWithCleanup(text) == text);
                    System.out.println(integerWithCleanup(integer) == integer);
                    System.out.println(cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            true
            true
            4
            5
            6
            true
            true
            8
            """);
    }

    @Test
    void stringCheckcastPreservesIdentityAndTransportsFailuresAcrossCaller() throws Exception {
        final Path project = project("string-checkcast-caller");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static String cast(final Object value) {
                    return (String) value;
                }

                private static String caller(final Object value) {
                    final String result = cast(value);
                    effects++;
                    return result;
                }

                public static void main(final String[] args) {
                    final String valid = "valid";
                    System.out.println(caller(valid) == valid);
                    System.out.println(caller(null) == null);
                    System.out.println(effects);
                    final Object invalid = Integer.valueOf(25);
                    try {
                        caller(invalid);
                    } catch (final ClassCastException expected) {
                        System.out.println("cast");
                    }
                    System.out.println(effects);
                    System.out.println("after");
                    System.out.println(caller("reuse"));
                    System.out.println(effects);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            2
            cast
            2
            after
            reuse
            3
            """);
    }

    @Test
    void finalApplicationCheckcastPreservesIdentityAndTransportsFailuresAcrossCaller() throws Exception {
        final Path project = project("final-application-checkcast-caller");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;
                private static int cleanups;

                private Main() {
                }

                private static final class Expected {
                }

                private static final class Other {
                }

                private static Expected cast(final Object value) {
                    return (Expected) value;
                }

                private static Expected caller(final Object value) {
                    final Expected result = cast(value);
                    effects++;
                    return result;
                }

                private static boolean directFailure(final Object value) {
                    try {
                        cast(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean callerFailure(final Object value) {
                    try {
                        caller(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static Expected castWithCleanup(final Object value) {
                    try {
                        return (Expected) value;
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final Expected expected = new Expected();
                    final Other other = new Other();
                    System.out.println(caller(expected) == expected);
                    System.out.println(caller(null) == null);
                    System.out.println(effects);
                    System.out.println(directFailure(other));
                    System.out.println(callerFailure(other));
                    System.out.println(effects);
                    System.out.println(caller(expected) == expected);
                    System.out.println(effects);
                    System.out.println(castWithCleanup(expected) == expected);
                    System.out.println(castWithCleanup(null) == null);
                    try {
                        castWithCleanup(other);
                    } catch (final ClassCastException expectedFailure) {
                        System.out.println("cleanup-failure");
                    }
                    System.out.println(cleanups);
                    System.out.println(castWithCleanup(expected) == expected);
                    System.out.println(cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, environment)).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            2
            true
            true
            2
            true
            3
            true
            true
            cleanup-failure
            3
            true
            4
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.stderr()).isEmpty();
        assertThat(release.exitCode()).isZero();
        final ProcessResult releaseRun = process(
            project,
            List.of(project.resolve(".javan/bin/final-application-checkcast-caller").toString()),
            defaultProcessTimeout(),
            environment
        );
        assertThat(releaseRun.stderr()).isEmpty();
        assertThat(releaseRun.exitCode()).isZero();
        assertThat(releaseRun.stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtFinalApplicationCheckcastStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("final-application-checkcast-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static final class Expected {
                }

                private static final class Other {
                }

                private static Expected cast(final Object value) {
                    return (Expected) value;
                }

                private static Expected caller(final Object value) {
                    final Expected result = cast(value);
                    System.out.println("effect");
                    return result;
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    caller(new Other());
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains(
            "java/lang/ClassCastException",
            "return (Expected) value;"
        );
    }

    @Test
    void uncaughtStringCheckcastStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("string-checkcast-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static String cast(final Object value) {
                    return (String) value;
                }

                private static String caller(final Object value) {
                    final String result = cast(value);
                    effects++;
                    System.out.println("effect");
                    return result;
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    caller(Integer.valueOf(25));
                    System.out.println("after:" + effects);
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains("java/lang/ClassCastException");
    }

    @Test
    void stringTypeOperationsUseCanonicalClassRelation() throws Exception {
        final Path project = project("string-type-operations");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static boolean stringValue(final Object value) {
                    return value instanceof String;
                }

                private static boolean stringArray(final Object value) {
                    return value instanceof String[];
                }

                private static int stringLength(final Object value) {
                    if (value instanceof String text) {
                        return text.length();
                    }
                    return -1;
                }

                private static int stringArrayLength(final Object value) {
                    if (value instanceof String[] strings) {
                        return strings.length;
                    }
                    return -1;
                }

                private static String[] cast(final Object value) {
                    return (String[]) value;
                }

                private static String[] caller(final Object value) {
                    final String[] result = cast(value);
                    effects++;
                    return result;
                }

                private static boolean rejected(final Object value) {
                    try {
                        caller(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                public static void main(final String[] args) {
                    final Object literal = "value";
                    final Object managed = String.valueOf(args.length);
                    System.out.println(stringValue(literal));
                    System.out.println(stringValue(managed));
                    System.out.println(stringValue(new char[1]));
                    System.out.println(stringValue(new Object()));
                    System.out.println(stringValue(null));
                    System.out.println(stringLength(literal));
                    System.out.println(stringLength(new Object()));

                    final Object allocated = new String[] { "value" };
                    final Object objectArray = new Object[] { "value" };
                    final Object nested = new String[1][];
                    System.out.println(stringArray(args));
                    System.out.println(stringArray(allocated));
                    System.out.println(stringArray(objectArray));
                    System.out.println(stringArray(nested));
                    System.out.println(stringArray(null));
                    System.out.println(stringArrayLength(allocated));
                    System.out.println(stringArrayLength(objectArray));

                    System.out.println(cast(args) == args);
                    System.out.println(cast(allocated) == allocated);
                    System.out.println(cast(null) == null);
                    int failures = 0;
                    if (rejected(objectArray)) failures++;
                    if (rejected(nested)) failures++;
                    System.out.println(failures);
                    System.out.println(effects);
                    System.out.println(caller(allocated) == allocated);
                    System.out.println(effects);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            false
            false
            false
            5
            -1
            true
            true
            false
            false
            false
            1
            -1
            true
            true
            true
            2
            0
            true
            1
            """);
    }

    @Test
    void uncaughtStringArrayCheckcastStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("string-array-checkcast-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static String[] cast(final Object value) {
                    return (String[]) value;
                }

                private static String[] caller(final Object value) {
                    final String[] result = cast(value);
                    System.out.println("effect");
                    return result;
                }

                public static void main(final String[] args) {
                    final Object invalid = new Object[] { "value" };
                    System.out.println("before");
                    caller(invalid);
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains("java/lang/ClassCastException");
    }

    @Test
    void stringTypeOperationsDoNotBroadenInterfaceArrayTargets() throws Exception {
        final Path project = project("string-type-operations-interface-array-bounded");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static boolean interfaceArray(final Object value) {
                    return value instanceof CharSequence[];
                }

                public static void main(final String[] args) {
                    System.out.println(interfaceArray(args));
                }
            }
            """);

        final CliRun check = run(tempDir, "check", project.toString());
        assertThat(check.exitCode()).isEqualTo(2);
        assertThat(check.stderr()).contains(
            "JAVAN045",
            "[Ljava/lang/CharSequence;"
        );
    }

    @Test
    void stringTypeOperationsDoNotBroadenNestedArrayTargets() throws Exception {
        final Path project = project("string-type-operations-nested-array-bounded");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static boolean nestedStringArray(final Object value) {
                    return value instanceof String[][];
                }

                public static void main(final String[] args) {
                    System.out.println(nestedStringArray(new String[1][]));
                }
            }
            """);

        final CliRun check = run(tempDir, "check", project.toString());
        assertThat(check.exitCode()).isEqualTo(2);
        assertThat(check.stderr()).contains(
            "JAVAN045",
            "[[Ljava/lang/String;"
        );
    }

    @Test
    void boxedPrimitiveCheckcastsPreserveIdentityAndTransportFailures() throws Exception {
        final Path project = project("boxed-primitive-checkcast");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static Byte asByte(final Object value) {
                    return (Byte) value;
                }

                private static Short asShort(final Object value) {
                    return (Short) value;
                }

                private static Integer asInteger(final Object value) {
                    return (Integer) value;
                }

                private static Long asLong(final Object value) {
                    return (Long) value;
                }

                private static Float asFloat(final Object value) {
                    return (Float) value;
                }

                private static Double asDouble(final Object value) {
                    return (Double) value;
                }

                private static Boolean asBoolean(final Object value) {
                    return (Boolean) value;
                }

                private static Character asCharacter(final Object value) {
                    return (Character) value;
                }

                private static Integer integerCaller(final Object value) {
                    final Integer result = asInteger(value);
                    effects++;
                    return result;
                }

                private static boolean rejectsByte(final Object value) {
                    try {
                        asByte(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsShort(final Object value) {
                    try {
                        asShort(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsInteger(final Object value) {
                    try {
                        integerCaller(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsLong(final Object value) {
                    try {
                        asLong(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsFloat(final Object value) {
                    try {
                        asFloat(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsDouble(final Object value) {
                    try {
                        asDouble(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsBoolean(final Object value) {
                    try {
                        asBoolean(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsCharacter(final Object value) {
                    try {
                        asCharacter(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                public static void main(final String[] args) {
                    final Object byteValue = Byte.valueOf((byte) -7);
                    final Object shortValue = Short.valueOf((short) -300);
                    final Object integerValue = Integer.valueOf(25);
                    final Object longValue = Long.valueOf(4294967297L);
                    final Object floatValue = Float.valueOf(-0.0f);
                    final Object doubleValue = Double.valueOf(Double.NaN);
                    final Object booleanValue = Boolean.TRUE;
                    final Object characterValue = Character.valueOf((char) 65535);

                    int identities = 0;
                    if (asByte(byteValue) == byteValue) identities++;
                    if (asShort(shortValue) == shortValue) identities++;
                    if (asInteger(integerValue) == integerValue) identities++;
                    if (asLong(longValue) == longValue) identities++;
                    if (asFloat(floatValue) == floatValue) identities++;
                    if (asDouble(doubleValue) == doubleValue) identities++;
                    if (asBoolean(booleanValue) == booleanValue) identities++;
                    if (asCharacter(characterValue) == characterValue) identities++;
                    System.out.println(identities);

                    int nulls = 0;
                    if (asByte(null) == null) nulls++;
                    if (asShort(null) == null) nulls++;
                    if (asInteger(null) == null) nulls++;
                    if (asLong(null) == null) nulls++;
                    if (asFloat(null) == null) nulls++;
                    if (asDouble(null) == null) nulls++;
                    if (asBoolean(null) == null) nulls++;
                    if (asCharacter(null) == null) nulls++;
                    System.out.println(nulls);

                    int failures = 0;
                    if (rejectsByte(shortValue)) failures++;
                    if (rejectsShort(integerValue)) failures++;
                    if (rejectsInteger(longValue)) failures++;
                    if (rejectsLong(floatValue)) failures++;
                    if (rejectsFloat(doubleValue)) failures++;
                    if (rejectsDouble(booleanValue)) failures++;
                    if (rejectsBoolean(characterValue)) failures++;
                    if (rejectsCharacter(byteValue)) failures++;
                    System.out.println(failures);
                    System.out.println(effects);
                    System.out.println(integerCaller(integerValue) == integerValue);
                    System.out.println(effects);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            8
            8
            8
            0
            true
            1
            """);
    }

    @Test
    void uncaughtBoxedPrimitiveCheckcastStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("boxed-primitive-checkcast-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static Integer cast(final Object value) {
                    return (Integer) value;
                }

                private static Integer caller(final Object value) {
                    final Integer result = cast(value);
                    System.out.println("effect");
                    return result;
                }

                public static void main(final String[] args) {
                    final Object invalid = Long.valueOf(25L);
                    System.out.println("before");
                    caller(invalid);
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains("java/lang/ClassCastException");
    }

    @Test
    void builtInArrayCheckcastsPreserveIdentityAndTransportFailures() throws Exception {
        final Path project = project("built-in-array-checkcast");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static Object[] asObjectArray(final Object value) {
                    return (Object[]) value;
                }

                private static boolean[] asBooleanArray(final Object value) {
                    return (boolean[]) value;
                }

                private static byte[] asByteArray(final Object value) {
                    return (byte[]) value;
                }

                private static short[] asShortArray(final Object value) {
                    return (short[]) value;
                }

                private static char[] asCharArray(final Object value) {
                    return (char[]) value;
                }

                private static int[] asIntArray(final Object value) {
                    return (int[]) value;
                }

                private static float[] asFloatArray(final Object value) {
                    return (float[]) value;
                }

                private static long[] asLongArray(final Object value) {
                    return (long[]) value;
                }

                private static double[] asDoubleArray(final Object value) {
                    return (double[]) value;
                }

                private static Object[] objectArrayCaller(final Object value) {
                    final Object[] result = asObjectArray(value);
                    effects++;
                    return result;
                }

                private static byte[] byteArrayCaller(final Object value) {
                    final byte[] result = asByteArray(value);
                    effects++;
                    return result;
                }

                private static boolean rejectsObjectArray(final Object value) {
                    try {
                        objectArrayCaller(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsBooleanArray(final Object value) {
                    try {
                        asBooleanArray(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsByteArray(final Object value) {
                    try {
                        byteArrayCaller(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsShortArray(final Object value) {
                    try {
                        asShortArray(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsCharArray(final Object value) {
                    try {
                        asCharArray(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsIntArray(final Object value) {
                    try {
                        asIntArray(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsFloatArray(final Object value) {
                    try {
                        asFloatArray(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsLongArray(final Object value) {
                    try {
                        asLongArray(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                private static boolean rejectsDoubleArray(final Object value) {
                    try {
                        asDoubleArray(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                public static void main(final String[] args) {
                    final Object objectArray = new Integer[1];
                    final Object nestedPrimitiveArray = new int[1][];
                    final Object booleanArray = new boolean[1];
                    final Object byteArray = new byte[1];
                    final Object shortArray = new short[1];
                    final Object charArray = new char[1];
                    final Object intArray = new int[1];
                    final Object floatArray = new float[1];
                    final Object longArray = new long[1];
                    final Object doubleArray = new double[1];

                    int identities = 0;
                    if (asObjectArray(objectArray) == objectArray) identities++;
                    if (asObjectArray(nestedPrimitiveArray) == nestedPrimitiveArray) identities++;
                    if (asBooleanArray(booleanArray) == booleanArray) identities++;
                    if (asByteArray(byteArray) == byteArray) identities++;
                    if (asShortArray(shortArray) == shortArray) identities++;
                    if (asCharArray(charArray) == charArray) identities++;
                    if (asIntArray(intArray) == intArray) identities++;
                    if (asFloatArray(floatArray) == floatArray) identities++;
                    if (asLongArray(longArray) == longArray) identities++;
                    if (asDoubleArray(doubleArray) == doubleArray) identities++;
                    System.out.println(identities);

                    int nulls = 0;
                    if (asObjectArray(null) == null) nulls++;
                    if (asBooleanArray(null) == null) nulls++;
                    if (asByteArray(null) == null) nulls++;
                    if (asShortArray(null) == null) nulls++;
                    if (asCharArray(null) == null) nulls++;
                    if (asIntArray(null) == null) nulls++;
                    if (asFloatArray(null) == null) nulls++;
                    if (asLongArray(null) == null) nulls++;
                    if (asDoubleArray(null) == null) nulls++;
                    System.out.println(nulls);

                    int failures = 0;
                    if (rejectsObjectArray(intArray)) failures++;
                    if (rejectsBooleanArray(byteArray)) failures++;
                    if (rejectsByteArray(booleanArray)) failures++;
                    if (rejectsShortArray(charArray)) failures++;
                    if (rejectsCharArray(shortArray)) failures++;
                    if (rejectsIntArray(floatArray)) failures++;
                    if (rejectsFloatArray(intArray)) failures++;
                    if (rejectsLongArray(doubleArray)) failures++;
                    if (rejectsDoubleArray(longArray)) failures++;
                    System.out.println(failures);
                    System.out.println(effects);
                    System.out.println(byteArrayCaller(byteArray) == byteArray);
                    System.out.println(effects);
                    System.out.println(asObjectArray(nestedPrimitiveArray) == nestedPrimitiveArray);
                    System.out.println(asByteArray(null) == null);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            10
            9
            9
            0
            true
            1
            true
            true
            """);
    }

    @Test
    void uncaughtBuiltInArrayCheckcastStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("built-in-array-checkcast-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static Object[] cast(final Object value) {
                    return (Object[]) value;
                }

                private static Object[] caller(final Object value) {
                    final Object[] result = cast(value);
                    System.out.println("effect");
                    return result;
                }

                public static void main(final String[] args) {
                    final Object invalid = new int[1];
                    System.out.println("before");
                    caller(invalid);
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains("java/lang/ClassCastException");
    }

    @Test
    void modeledArrayCheckcastWithReferenceComparisonUsesBoundedTypedCatch() throws Exception {
        final Path project = project("modeled-array-checkcast-bounded-catch");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static boolean accepts(final Object value) {
                    try {
                        final Object[] actual = (Object[]) value;
                        return actual == value;
                    } catch (final ClassCastException expected) {
                        return false;
                    }
                }

                public static void main(final String[] args) {
                    System.out.println(accepts(args));
                    System.out.println(accepts(new String[1]));
                    System.out.println(accepts(new int[1][]));
                    System.out.println(accepts(null));
                    System.out.println(accepts(new int[1]));
                    System.out.println(accepts(new byte[1]));
                    System.out.println(accepts(args));
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            true
            true
            false
            false
            true
            """);
    }

    @Test
    void boundedTypedCatchRejectsMixedModeledAndUnmodeledCheckcasts() throws Exception {
        final Path project = project("modeled-array-checkcast-mixed-bounded-catch");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static class Expected {
                }

                private static boolean accepts(final Object array, final Object value) {
                    try {
                        final Object[] checkedArray = (Object[]) array;
                        final Expected checkedValue = (Expected) value;
                        return checkedValue == value;
                    } catch (final ClassCastException expected) {
                        return false;
                    }
                }

                public static void main(final String[] args) {
                    System.out.println(accepts(args, "wrong"));
                    System.out.println(accepts(args, new Expected()));
                }
            }
            """);

        final CliRun check = run(tempDir, "check", project.toString());
        assertThat(check.exitCode()).isEqualTo(2);
        assertThat(check.stderr()).contains(
            "JAVAN014",
            "accepts(Ljava/lang/Object;Ljava/lang/Object;)Z"
        );
    }

    @Test
    void builtInArrayCheckcastsRunFinallyBeforeReturningOrPropagating() throws Exception {
        final Path project = project("built-in-array-checkcast-finally");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int cleanups;

                private Main() {
                }

                private static Object[] objectArrayWithCleanup(final Object value) {
                    try {
                        return (Object[]) value;
                    } finally {
                        cleanups++;
                    }
                }

                private static byte[] byteArrayWithCleanup(final Object value) {
                    try {
                        return (byte[]) value;
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final Object references = new Integer[1];
                    final Object nestedPrimitive = new int[1][];
                    final Object bytes = new byte[1];
                    System.out.println(objectArrayWithCleanup(references) == references);
                    System.out.println(objectArrayWithCleanup(nestedPrimitive) == nestedPrimitive);
                    System.out.println(byteArrayWithCleanup(bytes) == bytes);
                    System.out.println(objectArrayWithCleanup(null) == null);
                    System.out.println(byteArrayWithCleanup(null) == null);
                    System.out.println(cleanups);
                    final Object wrongReference = new int[1];
                    try {
                        objectArrayWithCleanup(wrongReference);
                    } catch (final ClassCastException expected) {
                        System.out.println(cleanups);
                    }
                    final Object wrongPrimitive = new boolean[1];
                    try {
                        byteArrayWithCleanup(wrongPrimitive);
                    } catch (final ClassCastException expected) {
                        System.out.println(cleanups);
                    }
                    System.out.println(objectArrayWithCleanup(nestedPrimitive) == nestedPrimitive);
                    System.out.println(byteArrayWithCleanup(bytes) == bytes);
                    System.out.println(cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            true
            true
            true
            5
            6
            7
            true
            true
            9
            """);
    }

    @Test
    void stringArrayCheckcastRunsFinallyBeforeReturningOrPropagating() throws Exception {
        final Path project = project("string-array-checkcast-finally");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int cleanups;

                private Main() {
                }

                private static String[] castWithCleanup(final Object value) {
                    try {
                        return (String[]) value;
                    } finally {
                        cleanups++;
                    }
                }

                public static void main(final String[] args) {
                    final Object allocated = new String[] { "value" };
                    System.out.println(castWithCleanup(args) == args);
                    System.out.println(castWithCleanup(allocated) == allocated);
                    System.out.println(castWithCleanup(null) == null);
                    System.out.println(cleanups);
                    final Object objectArray = new Object[] { "value" };
                    try {
                        castWithCleanup(objectArray);
                    } catch (final ClassCastException expected) {
                        System.out.println(cleanups);
                    }
                    final Object nested = new String[1][];
                    try {
                        castWithCleanup(nested);
                    } catch (final ClassCastException expected) {
                        System.out.println(cleanups);
                    }
                    System.out.println(castWithCleanup(allocated) == allocated);
                    System.out.println(cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput).isEqualTo("""
            true
            true
            true
            3
            4
            5
            true
            6
            """);
    }

    @Test
    void finallyDoesNotBroadenUnmodeledReferenceArrayCheckcastTargets() throws Exception {
        final Path project = project("reference-array-checkcast-finally-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static CharSequence[] castWithCleanup(final Object value) {
                    try {
                        return (CharSequence[]) value;
                    } finally {
                        System.out.println("cleanup");
                    }
                }

                public static void main(final String[] args) {
                    System.out.println(castWithCleanup(args));
                }
            }
            """);

        final CliRun check = run(tempDir, "check", project.toString());
        assertThat(check.exitCode()).isEqualTo(2);
        assertThat(check.stderr()).contains(
            "JAVAN014",
            "castWithCleanup(Ljava/lang/Object;)[Ljava/lang/CharSequence;"
        );
    }

    @Test
    void uncaughtNumberArrayCheckcastFailsAtNativeBoundary() throws Exception {
        final Path project = project("number-array-checkcast-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static Number[] cast(final Object value) {
                    return (Number[]) value;
                }

                public static void main(final String[] args) {
                    System.out.println(cast(new String[0]).length);
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEmpty();
        assertThat(result.stderr()).contains("java/lang/ClassCastException");
    }

    @Test
    void numberCheckcastPreservesIdentityAndTransportsFailures() throws Exception {
        final Path project = project("number-checkcast");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.concurrent.atomic.AtomicInteger;
            import java.util.concurrent.atomic.AtomicLong;

            public final class Main {
                private Main() {
                }

                private static Number cast(final Object value) {
                    return (Number) value;
                }

                private static Number caller(final Object value) {
                    return cast(value);
                }

                private static void printDirectIdentity(final Object value) {
                    final Object candidate = value;
                    try {
                        final Number cast = (Number) candidate;
                        System.out.println(cast == candidate);
                    } catch (final ClassCastException expected) {
                        System.out.println("boolean");
                    }
                }

                private static boolean rejectCaller(final Object value) {
                    try {
                        caller(value);
                        return false;
                    } catch (final ClassCastException expected) {
                        return true;
                    }
                }

                public static void main(final String[] args) {
                    final Object byteValue = Byte.valueOf((byte) 1);
                    final Object shortValue = Short.valueOf((short) 2);
                    final Object intValue = Integer.valueOf(3);
                    final Object longValue = Long.valueOf(4L);
                    final Object floatValue = Float.valueOf(5.0f);
                    final Object doubleValue = Double.valueOf(6.0d);
                    final AtomicInteger atomicInteger = new AtomicInteger(7);
                    final AtomicLong atomicLong = new AtomicLong(9L);
                    int identities = 0;
                    if (cast(byteValue) == byteValue) identities++;
                    if (cast(shortValue) == shortValue) identities++;
                    if (cast(intValue) == intValue) identities++;
                    if (cast(longValue) == longValue) identities++;
                    if (cast(floatValue) == floatValue) identities++;
                    if (cast(doubleValue) == doubleValue) identities++;
                    if (cast(atomicInteger) == atomicInteger) identities++;
                    if (cast(atomicLong) == atomicLong) identities++;
                    System.out.println(identities);
                    System.out.println(cast(null) == null);
                    printDirectIdentity(intValue);
                    printDirectIdentity(Boolean.TRUE);
                    if (!rejectCaller(Character.valueOf('7'))) throw new AssertionError();
                    System.out.println("character");
                    if (!rejectCaller(new Object())) throw new AssertionError();
                    System.out.println("object");
                    System.out.println(caller(intValue) == intValue);
                    System.out.println(atomicInteger.incrementAndGet() + ":" + atomicLong.incrementAndGet());
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");

        assertThat(nativeOutput(project)).isEqualTo(jvmOutput).isEqualTo("""
            8
            true
            true
            boolean
            character
            object
            true
            8:10
            """);
    }

    @Test
    void uncaughtNumberCheckcastFailsAtNativeBoundary() throws Exception {
        final Path project = project("number-checkcast-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static Number cast(final Object value) {
                    return (Number) value;
                }

                public static void main(final String[] args) {
                    System.out.println(cast(Boolean.TRUE));
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEmpty();
        assertThat(result.stderr()).contains("java/lang/ClassCastException");
    }

    @Test
    void checkcastFailureIsCaughtOutsideEntryAnchoredRange() throws Exception {
        final Path project = project("platform-catch-checkcast");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(cast(7));
                }

                private static String cast(final Object value) {
                    if (value == null) {
                        return null;
                    }
                    try {
                        return (String) value;
                    } catch (final RuntimeException exception) {
                        return "cast";
                    }
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void generatedConstructorFailureIsCaughtAndWrapped() throws Exception {
        final Path project = project("platform-catch-generated-constructor");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(state(-1, 0, 0L));
                    } catch (final IllegalArgumentException exception) {
                        System.out.println(exception.getMessage());
                    }
                }

                private static State state(final int start, final int length, final long revision) {
                    try {
                        return new State("value", new Range(start, length), revision);
                    } catch (final IllegalArgumentException exception) {
                        throw new IllegalArgumentException("invalid state", exception);
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Range", """
            package com.acme;

            public record Range(int start, int length) {
                public Range {
                    if (start < 0 || length < 0) {
                        throw new IllegalArgumentException("invalid range");
                    }
                }
            }
            """);
        writeJava(project, "com.acme.State", """
            package com.acme;

            public record State(String value, Range range, long revision) {
                public State {
                    if (revision < 0L) {
                        throw new IllegalArgumentException("invalid revision");
                    }
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void calledIllegalArgumentExceptionIsCaughtByCaller() throws Exception {
        final Path project = project("platform-catch-cross-call-message");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(readMessage());
                }

                private static String readMessage() {
                    try {
                        return Helper.throwIllegalArgumentException();
                    } catch (final IllegalArgumentException exception) {
                        return exception.getMessage();
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static String throwIllegalArgumentException() {
                    throw new IllegalArgumentException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveCalledNullPointerExceptionIsCaughtByCaller() throws Exception {
        final Path project = project("platform-catch-transitive-call-message");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    return Leaf.fail();
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveCaughtRethrowPreservesConcreteTypeForCaller() throws Exception {
        final Path project = project("platform-catch-transitive-caught-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    try {
                        return Leaf.fail();
                    } catch (final RuntimeException exception) {
                        throw exception;
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveCaughtAliasRethrowPreservesConcreteTypeForCaller() throws Exception {
        final Path project = project("platform-catch-transitive-caught-alias-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    try {
                        return Leaf.fail();
                    } catch (final RuntimeException exception) {
                        final RuntimeException alias = exception;
                        throw alias;
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveCaughtCheckcastRethrowPreservesConcreteTypeForCaller() throws Exception {
        final Path project = project("platform-catch-transitive-caught-checkcast-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    try {
                        return Leaf.fail();
                    } catch (final RuntimeException exception) {
                        throw (NullPointerException) exception;
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveCaughtAssignmentRethrowPreservesConcreteTypeForCaller() throws Exception {
        final Path project = project("platform-catch-transitive-caught-assignment-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    RuntimeException alias;
                    try {
                        return Leaf.fail();
                    } catch (final RuntimeException exception) {
                        throw (alias = exception);
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveCaughtAliasRethrowCannotDisappearAtNativeBoundary() throws Exception {
        final Path project = project("platform-catch-transitive-caught-alias-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(Middle.read());
                    System.out.println("after");
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    try {
                        return Leaf.fail();
                    } catch (final RuntimeException exception) {
                        final RuntimeException alias = exception;
                        throw alias;
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        build(project);
        assertThat(nativeRun(project).exitCode()).isEqualTo(1);
    }

    @Test
    void materializedSupplierExceptionCannotDisappearAtNativeBoundary() throws Exception {
        final Path project = project("platform-catch-materialized-supplier-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.function.Supplier;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final Supplier<String> supplier = () -> fail();
                    System.out.println(supplier.get());
                    System.out.println("after");
                }

                private static String fail() {
                    throw new NullPointerException("supplier");
                }
            }
            """);

        build(project);
        assertThat(nativeRun(project).exitCode()).isEqualTo(1);
    }

    @Test
    void nestedMaterializedLambdaExceptionCannotDisappearAtNativeBoundary() throws Exception {
        final Path project = project("platform-catch-nested-materialized-lambda-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.function.Function;
            import java.util.function.Supplier;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final Supplier<Object> supplier = () -> fail();
                    final Function<Object, Object> function = ignored -> supplier.get();
                    System.out.println(function.apply("value"));
                    System.out.println("after");
                }

                private static Object fail() {
                    throw new NullPointerException("nested");
                }
            }
            """);

        build(project);
        assertThat(nativeRun(project).exitCode()).isEqualTo(1);
    }

    @Test
    void nestedMaterializedLambdaExceptionCanBeCaughtByConcreteType() throws Exception {
        final Path project = project("platform-catch-nested-materialized-lambda-caught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.function.Function;
            import java.util.function.Supplier;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final Supplier<Object> supplier = () -> fail();
                    final Function<Object, Object> function = ignored -> supplier.get();
                    try {
                        System.out.println(function.apply("value"));
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }

                private static Object fail() {
                    throw new NullPointerException("nested");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void materializedSupplierExceptionCanBeCaughtByConcreteType() throws Exception {
        final Path project = project("platform-catch-materialized-supplier-caught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.function.Supplier;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final Supplier<Object> supplier = () -> fail();
                    try {
                        System.out.println(supplier.get());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }

                private static Object fail() {
                    throw new NullPointerException("supplier");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveFallbackPlatformThrowableTypeCanBeCaught() throws Exception {
        final Path project = project("platform-catch-transitive-fallback-type");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    Thread.currentThread().interrupt();
                    try {
                        Helper.pause();
                        System.out.println("after");
                    } catch (final InterruptedException exception) {
                        System.out.println(exception.getMessage() == null);
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void pause() throws InterruptedException {
                    Thread.sleep(1L);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void stringIndexOutOfBoundsExceptionMatchesIndexOutOfBoundsCatch() throws Exception {
        final Path project = project("platform-catch-string-index-supertype");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        Helper.fail();
                    } catch (final IndexOutOfBoundsException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new StringIndexOutOfBoundsException("outside");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveMathToIntExactOverflowCanBeCaught() throws Exception {
        final Path project = project("platform-catch-transitive-to-int-exact");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Helper.narrow());
                    } catch (final ArithmeticException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static int narrow() {
                    return Math.toIntExact(2147483648L);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void stringToLowerCaseNullLocaleCanBeCaught() throws Exception {
        final Path project = project("platform-catch-string-lower-null-locale");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Locale;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final Locale locale = null;
                    try {
                        System.out.println("JAVAN".toLowerCase(locale));
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage() == null);
                    }
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void stringToLowerCaseNullReceiverCanBeCaught() throws Exception {
        final Path project = project("platform-catch-string-lower-null-receiver");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Locale;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final String value = null;
                    try {
                        System.out.println(value.toLowerCase(Locale.ROOT));
                    } catch (final NullPointerException exception) {
                        System.out.println("caught");
                    }
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveStringToLowerCaseNullLocaleCanBeCaught() throws Exception {
        final Path project = project("platform-catch-transitive-string-lower-null-locale");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Helper.lower());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage() == null);
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            import java.util.Locale;

            public final class Helper {
                private Helper() {
                }

                public static String lower() {
                    final Locale locale = null;
                    return "JAVAN".toLowerCase(locale);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void transitiveStringToLowerCaseNullReceiverCannotDisappearAtNativeBoundary() throws Exception {
        final Path project = project("platform-uncaught-transitive-string-lower-null-receiver");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    Helper.lower();
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            import java.util.Locale;

            public final class Helper {
                private Helper() {
                }

                public static String lower() {
                    final String value = null;
                    return value.toLowerCase(Locale.ROOT);
                }
            }
            """);

        build(project);
        assertThat(nativeRun(project).stderr()).contains("value.toLowerCase(Locale.ROOT)");
    }

    @Test
    void locallyCaughtMathOverflowRethrowKeepsOriginalSource() throws Exception {
        final Path project = project("platform-catch-local-math-rethrow-source");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    narrow();
                }

                private static int narrow() {
                    try {
                        return Math.toIntExact(2147483648L);
                    } catch (final ArithmeticException exception) {
                        throw exception;
                    }
                }
            }
            """);

        build(project);
        assertThat(nativeRun(project).stderr()).contains("Math.toIntExact(2147483648L);");
    }

    @Test
    void transitiveFinallyRethrowPreservesConcreteTypeForCaller() throws Exception {
        final Path project = project("platform-catch-transitive-finally-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read());
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    try {
                        return Leaf.fail();
                    } finally {
                        System.out.println("cleanup");
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void conditionalFinallyTakenPreservesConcreteTypeForCaller() throws Exception {
        final Path project = conditionalFinallyProject("platform-catch-conditional-finally-taken", true);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void conditionalFinallyFallthroughPreservesConcreteTypeForCaller() throws Exception {
        final Path project = conditionalFinallyProject("platform-catch-conditional-finally-fallthrough", false);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void tableSwitchFinallyPreservesConcreteTypeForCaller() throws Exception {
        final Path project = switchFinallyProject(
            "platform-catch-table-switch-finally",
            1,
            """
                case 0:
                    System.out.println("zero");
                    break;
                case 1:
                    System.out.println("one");
                    break;
                default:
                    System.out.println("other");
            """
        );

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void lookupSwitchFinallyPreservesConcreteTypeForCaller() throws Exception {
        final Path project = switchFinallyProject(
            "platform-catch-lookup-switch-finally",
            1_000,
            """
                case 1:
                    System.out.println("one");
                    break;
                case 1000:
                    System.out.println("thousand");
                    break;
                default:
                    System.out.println("other");
            """
        );

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void tableSwitchProtectedByFinallyRunsCleanupExactlyOnce() throws Exception {
        final Path project = protectedSwitchFinallyProject(
            "platform-catch-protected-table-switch-finally",
            2,
            """
                case 0: return 10;
                case 1: throw new IllegalStateException("table-body");
                case 2: return 12;
                default: return 19;
            """
        );

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(jvmOutput).isEqualTo("""
            cleanup:1
            value:10
            cleanup:2
            failure:table-body
            cleanup:3
            value:12
            cleanup:4
            value:19
            total:4
            """);
        assertDefaultAndReleaseNativeOutput(project, jvmOutput);
    }

    @Test
    void lookupSwitchProtectedByFinallyRunsCleanupExactlyOnce() throws Exception {
        final Path project = protectedSwitchFinallyProject(
            "platform-catch-protected-lookup-switch-finally",
            100,
            """
                case 0: return 10;
                case 1: throw new IllegalStateException("lookup-body");
                case 100: return 12;
                default: return 19;
            """
        );

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(jvmOutput).isEqualTo("""
            cleanup:1
            value:10
            cleanup:2
            failure:lookup-body
            cleanup:3
            value:12
            cleanup:4
            value:19
            total:4
            """);
        assertDefaultAndReleaseNativeOutput(project, jvmOutput);
    }

    @Test
    void transitiveFinallyRethrowCannotDisappearAtNativeBoundary() throws Exception {
        final Path project = project("platform-catch-transitive-finally-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(Middle.read());
                    System.out.println("after");
                }
            }
            """);
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read() {
                    try {
                        return Leaf.fail();
                    } finally {
                        System.out.println("cleanup");
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);

        build(project);
        assertThat(nativeRun(project).exitCode()).isEqualTo(1);
    }

    private Path conditionalFinallyProject(final String name, final boolean cleanupEnabled) throws Exception {
        final Path project = project(name);
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read(%s));
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """.formatted(cleanupEnabled));
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read(final boolean cleanupEnabled) {
                    try {
                        return Leaf.fail();
                    } finally {
                        if (cleanupEnabled) {
                            System.out.println("cleanup");
                        }
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);
        return project;
    }

    private Path switchFinallyProject(
        final String name,
        final int cleanupMode,
        final String switchCases
    ) throws Exception {
        final Path project = project(name);
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Middle.read(%d));
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """.formatted(cleanupMode));
        writeJava(project, "com.acme.Middle", """
            package com.acme;

            public final class Middle {
                private Middle() {
                }

                public static String read(final int cleanupMode) {
                    try {
                        return Leaf.fail();
                    } finally {
                        switch (cleanupMode) {
            %s
                        }
                    }
                }
            }
            """.formatted(switchCases.indent(12)));
        writeJava(project, "com.acme.Leaf", """
            package com.acme;

            public final class Leaf {
                private Leaf() {
                }

                public static String fail() {
                    throw new NullPointerException("leaf");
                }
            }
            """);
        return project;
    }

    private Path protectedSwitchFinallyProject(
        final String name,
        final int alternateMode,
        final String switchCases
    ) throws Exception {
        final Path project = project(name);
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int cleanups;

                private Main() {
                }

                private static int work(final int mode) {
                    try {
                        switch (mode) {
            %s
                        }
                    } finally {
                        cleanups++;
                        System.out.println("cleanup:" + cleanups);
                    }
                }

                private static void run(final int mode) {
                    try {
                        System.out.println("value:" + work(mode));
                    } catch (final IllegalStateException exception) {
                        System.out.println("failure:" + exception.getMessage());
                    }
                }

                public static void main(final String[] args) {
                    run(0);
                    run(1);
                    run(%d);
                    run(-1);
                    System.out.println("total:" + cleanups);
                }
            }
            """.formatted(switchCases.indent(12), alternateMode));
        return project;
    }

    private void assertDefaultAndReleaseNativeOutput(final Path project, final String expected) {
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, environment)).isEqualTo(expected);
        final CliRun releaseBuild = run(tempDir, "build", project.toString(), "--release");
        assertThat(releaseBuild.exitCode()).isZero();
        final ProcessResult releaseRun = process(
            project,
            List.of(project.resolve(".javan/bin").resolve(project.getFileName()).toString()),
            defaultProcessTimeout(),
            environment
        );
        assertThat(releaseRun.exitCode()).isZero();
        assertThat(releaseRun.stderr()).isEmpty();
        assertThat(releaseRun.stdout()).isEqualTo(expected);
    }

    @Test
    void caughtIllegalArgumentExceptionCanBeRethrownWithCause() throws Exception {
        final Path project = project("platform-catch-cross-call-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(readMessage());
                    } catch (final IllegalArgumentException exception) {
                        System.out.println(exception.getMessage());
                    }
                }

                private static String readMessage() {
                    try {
                        return Helper.throwIllegalArgumentException();
                    } catch (final IllegalArgumentException cause) {
                        throw new IllegalArgumentException("outer: " + cause.getMessage(), cause);
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static String throwIllegalArgumentException() {
                    throw new IllegalArgumentException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void nonMatchingCatchFallsThroughToOuterThrowableCatch() throws Exception {
        final Path project = project("platform-catch-cross-call-nonmatching");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(readMessage());
                }

                private static String readMessage() {
                    try {
                        return Helper.throwNullPointerException();
                    } catch (final IllegalArgumentException ignored) {
                        return "wrong";
                    } catch (final Throwable throwable) {
                        return throwable.getMessage();
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static String throwNullPointerException() {
                    throw new NullPointerException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void normalCallThroughProtectedRangeMatchesJvmOutput() throws Exception {
        final Path project = project("platform-catch-cross-call-normal");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(readValue());
                }

                private static String readValue() {
                    try {
                        return Helper.returnValue();
                    } catch (final IllegalArgumentException exception) {
                        return exception.getMessage();
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static String returnValue() {
                    return "normal";
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void dynamicExceptionMessageSurvivesGcStressUntilTheCatchHandlerRuns() throws Exception {
        final Path project = project("platform-catch-cross-call-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        Helper.fail(42);
                    } catch (final IllegalArgumentException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail(final int value) {
                    throw new IllegalArgumentException("inner-" + value);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput);
    }

    @Test
    void callerCatchesArithmeticExceptionFromExactMathInCalledMethod() throws Exception {
        final Path project = project("platform-catch-cross-call-math-exact");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        System.out.println(Helper.overflow());
                    } catch (final ArithmeticException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static int overflow() {
                    return Math.addExact(Integer.MAX_VALUE, 1);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void integerDivisionAndRemainderUseJavaSemanticsAndTransportFailures() throws Exception {
        final Path project = project("integer-division-remainder-transport");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int sequence;
                private static int cleanups;
                private static int completed;

                private Main() {
                }

                private static int leftInt(final int value) {
                    sequence = sequence * 10 + 1;
                    return value;
                }

                private static int rightInt(final int value) {
                    sequence = sequence * 10 + 2;
                    return value;
                }

                private static long leftLong(final long value) {
                    sequence = sequence * 10 + 1;
                    return value;
                }

                private static long rightLong(final long value) {
                    sequence = sequence * 10 + 2;
                    return value;
                }

                private static int divideInt(final int left, final int right) {
                    return left / right;
                }

                private static int remainderInt(final int left, final int right) {
                    return left % right;
                }

                private static long divideLong(final long left, final long right) {
                    return left / right;
                }

                private static long remainderLong(final long left, final long right) {
                    return left % right;
                }

                private static int divideIntWithCleanup(final int left, final int right) {
                    try {
                        return left / right;
                    } finally {
                        cleanups++;
                    }
                }

                private static long remainderLongWithCleanup(final long left, final long right) {
                    try {
                        return left % right;
                    } finally {
                        cleanups++;
                    }
                }

                private static int caller(final int left, final int right) {
                    final int result = divideInt(left, right);
                    completed++;
                    return result;
                }

                public static void main(final String[] args) {
                    System.out.println(divideInt(-7, 3) + ":" + remainderInt(-7, 3));
                    System.out.println(divideInt(7, -3) + ":" + remainderInt(7, -3));
                    System.out.println(divideLong(-7L, 3L) + ":" + remainderLong(-7L, 3L));
                    System.out.println(divideLong(7L, -3L) + ":" + remainderLong(7L, -3L));
                    System.out.println(divideInt(Integer.MIN_VALUE, -1) + ":"
                        + remainderInt(Integer.MIN_VALUE, -1));
                    System.out.println(divideLong(Long.MIN_VALUE, -1L) + ":"
                        + remainderLong(Long.MIN_VALUE, -1L));

                    sequence = 0;
                    try {
                        System.out.println(leftInt(17) / rightInt(0));
                    } catch (final ArithmeticException exception) {
                        System.out.println("idiv:" + exception.getMessage() + ":" + sequence);
                    }
                    sequence = 0;
                    try {
                        final long ignored = leftLong(19L) % rightLong(0L);
                        System.out.println(ignored);
                    } catch (final ArithmeticException exception) {
                        System.out.println("lrem:" + exception.getMessage() + ":" + sequence);
                    }
                    try {
                        System.out.println(remainderInt(23, 0));
                    } catch (final ArithmeticException exception) {
                        System.out.println("irem:" + exception.getMessage());
                    }
                    try {
                        System.out.println(divideLong(29L, 0L));
                    } catch (final ArithmeticException exception) {
                        System.out.println("ldiv:" + exception.getMessage());
                    }
                    try {
                        System.out.println(caller(31, 0));
                    } catch (final ArithmeticException exception) {
                        System.out.println("caller:" + exception.getMessage() + ":" + completed);
                    }
                    System.out.println(caller(35, 5) + ":" + completed);

                    System.out.println(divideIntWithCleanup(37, 1) + ":" + cleanups);
                    try {
                        System.out.println(divideIntWithCleanup(41, 0));
                    } catch (final ArithmeticException exception) {
                        System.out.println("finally-idiv:" + exception.getMessage() + ":" + cleanups);
                    }
                    try {
                        System.out.println(remainderLongWithCleanup(43L, 0L));
                    } catch (final ArithmeticException exception) {
                        System.out.println("finally-lrem:" + exception.getMessage() + ":" + cleanups);
                    }
                    System.out.println(remainderLongWithCleanup(47L, 5L) + ":" + cleanups);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> stress = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, stress)).isEqualTo(jvmOutput).isEqualTo("""
            -2:-1
            -2:1
            -2:-1
            -2:1
            -2147483648:0
            -9223372036854775808:0
            idiv:/ by zero:12
            lrem:/ by zero:12
            irem:/ by zero
            ldiv:/ by zero
            caller:/ by zero:0
            7:1
            37:1
            finally-idiv:/ by zero:2
            finally-lrem:/ by zero:3
            2:4
            """);

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.exitCode()).as(release.stderr()).isZero();
        assertThat(process(
            project,
            List.of(project.resolve(".javan/bin/integer-division-remainder-transport").toString()),
            defaultProcessTimeout(),
            stress
        ).stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void safeLiteralIntegerDivisorsUseDirectArithmetic() throws Exception {
        final Path project = project("safe-literal-integer-divisors");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private static int effects;

                private Main() {
                }

                private static int leftInt(final int value) {
                    effects++;
                    return value;
                }

                private static long leftLong(final long value) {
                    effects++;
                    return value;
                }

                public static void main(final String[] args) {
                    final int intDivision = leftInt(-37) / 7;
                    final int intRemainder = leftInt(-37) % 9;
                    final long longDivision = leftLong(-37L) / 11L;
                    final long longRemainder = leftLong(-37L) % 13L;
                    System.out.println(intDivision + ":" + intRemainder + ":"
                        + longDivision + ":" + longRemainder + ":" + effects);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        final Map<String, String> stress = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        assertThat(nativeOutput(project, stress)).isEqualTo(jvmOutput).isEqualTo("-5:-1:-3:-11:4\n");
        assertThat(generatedProgramSource(project)).doesNotContain(
            "javan_int_divide_pending(",
            "javan_int_remainder_pending(",
            "javan_long_divide_pending(",
            "javan_long_remainder_pending("
        );

        final CliRun release = run(tempDir, "build", project.toString(), "--release");
        assertThat(release.exitCode()).as(release.stderr()).isZero();
        final ProcessResult releaseResult = process(
            project,
            List.of(project.resolve(".javan/bin/safe-literal-integer-divisors").toString()),
            defaultProcessTimeout(),
            stress
        );
        assertThat(releaseResult.exitCode()).isZero();
        assertThat(releaseResult.stderr()).isEmpty();
        assertThat(releaseResult.stdout()).isEqualTo(jvmOutput);
    }

    @Test
    void safeLiteralIntegerDivisionPreservesLeftOperandFailure() throws Exception {
        final Path project = project("safe-literal-integer-divisor-left-failure");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static int left() {
                    throw new IllegalStateException("left");
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    final int ignored = left() / 7;
                    System.out.println(ignored);
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains(
            "java/lang/IllegalStateException",
            "left"
        );
        assertThat(generatedProgramSource(project)).doesNotContain("javan_int_divide_pending(");
    }

    @Test
    void uncaughtIntegerDivisionStopsCallerBeforeSideEffects() throws Exception {
        final Path project = project("integer-division-uncaught");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                private static int divide(final int left, final int right) {
                    return left / right;
                }

                private static int caller(final int left, final int right) {
                    final int result = divide(left, right);
                    System.out.println("effect");
                    return result;
                }

                public static void main(final String[] args) {
                    System.out.println("before");
                    caller(17, 0);
                    System.out.println("after");
                }
            }
            """);

        build(project);
        final ProcessResult result = nativeRun(project);

        assertThat(result.exitCode()).isNotZero();
        assertThat(result.stdout()).isEqualTo("before\n");
        assertThat(result.stderr()).contains(
            "java/lang/ArithmeticException",
            "/ by zero",
            "return left / right;"
        );
    }

    @Test
    void outerCatchHandlesCauseWrappingInsideItsProtectedRange() throws Exception {
        final Path project = project("platform-catch-cross-call-nested-cause");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        try {
                            Helper.fail();
                        } catch (final IllegalArgumentException cause) {
                            throw new IllegalArgumentException("outer: " + cause.getMessage(), cause);
                        }
                    } catch (final IllegalArgumentException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new IllegalArgumentException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void rethrowFromThrowableCatchPreservesConcreteTypeForOuterCatch() throws Exception {
        final Path project = project("platform-catch-cross-call-typed-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        try {
                            Helper.fail();
                        } catch (final Throwable throwable) {
                            throw throwable;
                        }
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new NullPointerException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void rethrowFromRuntimeExceptionCatchPreservesConcreteTypeForOuterCatch() throws Exception {
        final Path project = project("platform-catch-cross-call-runtime-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        try {
                            Helper.fail();
                        } catch (final RuntimeException exception) {
                            throw exception;
                        }
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new NullPointerException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void rethrowFromExceptionCatchPreservesConcreteTypeForOuterCatch() throws Exception {
        final Path project = project("platform-catch-cross-call-exception-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        try {
                            Helper.fail();
                        } catch (final Exception exception) {
                            throw exception;
                        }
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new NullPointerException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void multiCatchRethrowPreservesConcreteTypeForOuterCatch() throws Exception {
        final Path project = project("platform-catch-cross-call-multi-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        try {
                            Helper.fail();
                        } catch (final IllegalArgumentException | NullPointerException exception) {
                            throw exception;
                        }
                    } catch (final NullPointerException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new NullPointerException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void sameMessageCaughtAliasesKeepIndependentConcreteTypes() throws Exception {
        final Path project = project("platform-catch-cross-call-independent-aliases");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final String shared = "shared";
                    try {
                        Helper.failIllegalArgument(shared);
                    } catch (final RuntimeException first) {
                        try {
                            Helper.failNullPointer(shared);
                        } catch (final RuntimeException second) {
                            try {
                                throw first;
                            } catch (final IllegalArgumentException firstExpected) {
                                try {
                                    throw second;
                                } catch (final NullPointerException secondExpected) {
                                    System.out.println(firstExpected.getMessage() + ":" + secondExpected.getMessage());
                                }
                            }
                        }
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void failIllegalArgument(final String message) {
                    throw new IllegalArgumentException(message);
                }

                public static void failNullPointer(final String message) {
                    throw new NullPointerException(message);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void caughtAliasKeepsDynamicMessageDuringGcStress() throws Exception {
        final Path project = project("platform-catch-cross-call-alias-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        Helper.fail(42);
                    } catch (final RuntimeException exception) {
                        final RuntimeException alias = exception;
                        System.out.println(alias.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail(final int value) {
                    throw new IllegalArgumentException("inner-" + value);
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project, Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        ))).isEqualTo(jvmOutput);
    }

    @Test
    void caughtThrowableReturnEscapeIsRejected() throws Exception {
        final Path project = project("platform-catch-return-escape");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(caught().getMessage());
                }

                private static Throwable caught() {
                    try {
                        Helper.fail();
                        return new IllegalStateException("unreachable");
                    } catch (final RuntimeException exception) {
                        return exception;
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new IllegalArgumentException("inner");
                }
            }
            """);

        assertThat(run(tempDir, "build", project.toString()).stderr())
            .contains("A managed caught throwable cannot escape its catch method");
    }

    @Test
    void caughtThrowableArgumentEscapeIsRejected() throws Exception {
        final Path project = project("platform-catch-argument-escape");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        Helper.fail();
                    } catch (final RuntimeException exception) {
                        System.out.println(Helper.message(exception));
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new IllegalArgumentException("inner");
                }

                public static String message(final Throwable throwable) {
                    return throwable.getMessage();
                }
            }
            """);

        assertThat(run(tempDir, "build", project.toString()).stderr())
            .contains("A managed caught throwable cannot escape its catch method");
    }

    @Test
    void rethrowSkipsNonMatchingCatchBeforeMatchingSuperclassCatch() throws Exception {
        final Path project = project("platform-catch-cross-call-supertype-rethrow");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    try {
                        try {
                            Helper.fail();
                        } catch (final Throwable throwable) {
                            throw throwable;
                        }
                    } catch (final IllegalArgumentException ignored) {
                        System.out.println("wrong");
                    } catch (final RuntimeException exception) {
                        System.out.println(exception.getMessage());
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new NullPointerException("inner");
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void uncaughtWorkerExceptionCannotDisappearAtTheThreadBoundary() throws Exception {
        final Path project = project("platform-catch-cross-call-worker");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) throws Exception {
                    final Thread worker = new Thread(new Worker());
                    worker.start();
                    worker.join();
                    System.out.println("joined");
                }
            }
            """);
        writeJava(project, "com.acme.Worker", """
            package com.acme;

            public final class Worker implements Runnable {
                @Override
                public void run() {
                    Helper.fail();
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static void fail() {
                    throw new IllegalStateException("worker failed");
                }
            }
            """);

        build(project);
        assertThat(nativeRun(project).exitCode()).isEqualTo(1);
    }

    @Test
    void branchedMixedLocalAndTransportedHandlerIsRejected() throws Exception {
        final Path project = project("platform-catch-mixed-handler");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(read(true));
                    System.out.println(read(false));
                }

                private static String read(final boolean local) {
                    try {
                        if (local) {
                            throw new IllegalArgumentException("local");
                        }
                        return Helper.fail();
                    } catch (final IllegalArgumentException exception) {
                        return exception.getMessage();
                    }
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static String fail() {
                    throw new IllegalArgumentException("transported");
                }
            }
            """);

        assertThat(run(tempDir, "check", project.toString()).exitCode()).isEqualTo(2);
    }

    @Test
    void fourDisjointTypedCatchRangesMatchJvm() throws Exception {
        final Path project = project("platform-catch-four-disjoint-ranges");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Optional;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    System.out.println(
                        flow("bad") + "|" + flow("-1") + "|" + flow("boom") + "|" + flow("13") + "|" + flow("4")
                    );
                }

                private static String flow(final String input) {
                    final int decoded;
                    try {
                        decoded = decode(input);
                    } catch (final IllegalArgumentException exception) {
                        return "decode:" + exception.getMessage();
                    }

                    final Optional<Box> box = Optional.of(new Box(decoded));
                    final int incremented;
                    try {
                        incremented = box.orElseThrow().incremented();
                    } catch (final IllegalArgumentException exception) {
                        return "increment:" + exception.getMessage();
                    }

                    final Result dispatched;
                    try {
                        dispatched = box.map(value -> dispatch(input, value)).orElseGet(Result::zero);
                    } catch (final RuntimeException exception) {
                        return "dispatch:" + exception.getMessage();
                    }

                    final State state;
                    try {
                        state = new State(dispatched.value()).withValue(incremented);
                    } catch (final IllegalStateException exception) {
                        return "state:" + exception.getMessage();
                    }
                    return "ok:" + state.value();
                }

                private static int decode(final String input) {
                    if ("bad".equals(input)) {
                        throw new IllegalArgumentException("bad");
                    }
                    if ("boom".equals(input)) {
                        return 2;
                    }
                    return Integer.parseInt(input);
                }

                private static Result dispatch(final String input, final Box box) {
                    if ("boom".equals(input)) {
                        throw new IllegalStateException("boom");
                    }
                    return new Result(box.value());
                }

                private record Box(int value) {
                    private int incremented() {
                        if (value < 0) {
                            throw new IllegalArgumentException("negative");
                        }
                        return value + 1;
                    }
                }

                private record Result(int value) {
                    private static Result zero() {
                        return new Result(0);
                    }
                }

                private record State(int value) {
                    private State withValue(final int next) {
                        if (next == 14) {
                            throw new IllegalStateException("blocked");
                        }
                        return new State(next);
                    }
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
    }

    @Test
    void fiveDisjointTypedCatchRangesMatchJvm() throws Exception {
        final Path project = project("platform-catch-five-disjoint-ranges");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Optional;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final Optional<Value> value = Optional.of(new Value(-1));
                    int result = 0;
                    try {
                        result += Helper.increment(value.orElseThrow().number());
                    } catch (final IllegalArgumentException exception) {
                        result++;
                    }
                    try {
                        result += Helper.increment(value.orElseThrow().number());
                    } catch (final IllegalArgumentException exception) {
                        result++;
                    }
                    try {
                        result += Helper.increment(value.orElseThrow().number());
                    } catch (final IllegalArgumentException exception) {
                        result++;
                    }
                    try {
                        result += Helper.increment(value.orElseThrow().number());
                    } catch (final IllegalArgumentException exception) {
                        result++;
                    }
                    try {
                        result += Helper.increment(value.orElseThrow().number());
                    } catch (final IllegalArgumentException exception) {
                        result++;
                    }
                    System.out.println(result);
                }

                private record Value(int number) {
                }
            }
            """);
        writeJava(project, "com.acme.Helper", """
            package com.acme;

            public final class Helper {
                private Helper() {
                }

                public static int increment(final int value) {
                    if (value < 0) {
                        throw new IllegalArgumentException("negative");
                    }
                    return value + 1;
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
        assertThat(jvmOutput).isEqualTo("5\n");
    }

    @Test
    void finallyExceptionReplacesPendingIOException() throws Exception {
        final Path project = project("finally-replaces-pending-exception");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.io.IOException;
            import java.nio.file.CopyOption;
            import java.nio.file.Files;
            import java.nio.file.LinkOption;
            import java.nio.file.OpenOption;
            import java.nio.file.Path;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) throws IOException {
                    final Path source = Path.of("source");
                    final Path target = Path.of("copy");
                    Files.deleteIfExists(target);
                    Files.writeString(source, "value", new OpenOption[0]);
                    System.out.println(result(source, target, new CopyOption[0]));
                    System.out.println(Files.exists(target, new LinkOption[0]));
                    System.out.println(result(
                        Path.of("missing"),
                        Path.of("missing-copy"),
                        new CopyOption[0]
                    ));
                }

                private static String result(
                    final Path source,
                    final Path target,
                    final CopyOption[] options
                ) throws IOException {
                    try {
                        copy(source, target, options);
                        return "wrong";
                    } catch (final IllegalStateException exception) {
                        return exception.getMessage();
                    }
                }

                private static void copy(
                    final Path source,
                    final Path target,
                    final CopyOption[] options
                ) throws IOException {
                    try {
                        Files.copy(source, target, options);
                    } finally {
                        System.out.println("cleanup");
                        throw new IllegalStateException("replacement");
                    }
                }
            }
            """);

        final String jvmOutput = runJvm(project, "com.acme.Main");
        assertThat(nativeOutput(project)).isEqualTo(jvmOutput);
        assertThat(jvmOutput).isEqualTo("""
            cleanup
            replacement
            true
            cleanup
            replacement
            """);
    }

    private String nativeOutput(final Path project) {
        return nativeOutput(project, Map.of());
    }

    private String nativeOutput(final Path project, final Map<String, String> environment) {
        build(project);
        final ProcessResult nativeRun = process(
            project,
            List.of(project.resolve(".javan/bin").resolve(project.getFileName()).toString()),
            defaultProcessTimeout(),
            environment
        );
        if (nativeRun.exitCode() != 0) {
            throw new AssertionError(nativeRun.stderr());
        }
        return nativeRun.stdout();
    }

    private void build(final Path project) {
        final CliRun build = run(tempDir, "build", project.toString());
        if (build.exitCode() != 0) {
            throw new AssertionError(build.stderr());
        }
    }

    private ProcessResult nativeRun(final Path project) {
        return process(
            project,
            List.of(project.resolve(".javan/bin").resolve(project.getFileName()).toString())
        );
    }
}
