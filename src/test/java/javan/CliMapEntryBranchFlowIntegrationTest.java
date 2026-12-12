package javan;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javan.testing.TestSuite.NativeTest;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

@NativeTest
final class CliMapEntryBranchFlowIntegrationTest extends CliIntegrationSupport {
    @Test
    void preservesSafeRecordKeysAcrossAConditionalLiteralOverwrite() throws Exception {
        final Path project = project("map-entry-array-safe-record-branch-overwrite");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Map;

            public final class Main {
                record Left(int id) { }
                record Right(String id) { }
                record Tail(long id) { }

                private Main() {
                }

                public static void main(final String[] args) {
                    final Map.Entry<Object, String>[] entries = new Map.Entry[] {
                        Map.entry(new Left(7), "before"), Map.entry(new Tail(13L), "tail")
                    };
                    final Map.Entry<Object, String>[] alias = entries;
                    if (args.length == 0) {
                        alias[0] = Map.entry(new Right("a"), "after");
                    }
                    final Map<Object, String> map = Map.ofEntries(entries);
                    System.out.println(map.size());
                    System.out.println(map.get(new Tail(13L)));
                }
            }
            """);

        final String changedJvm = runJvm(project, "com.acme.Main");
        final ProcessResult unchangedJvm = process(project, List.of(
            CliTestHarness.currentJavaCommand(),
            "-cp",
            project.resolve("jvm-classes").toString(),
            "com.acme.Main",
            "unchanged"
        ));
        assertThat(changedJvm).isEqualTo("2\ntail\n");
        assertThat(unchangedJvm.exitCode()).as(unchangedJvm.stderr()).isZero();
        assertThat(unchangedJvm.stdout()).isEqualTo(changedJvm);

        final Map<String, String> stress = Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        for (final String mode : List.of("default", "release")) {
            final CliRun build = "release".equals(mode)
                ? run(tempDir, "build", project.toString(), "--release")
                : run(tempDir, "build", project.toString());
            assertThat(build.exitCode()).as(build.stderr()).isZero();
            final Path binary = project.resolve(".javan/bin/map-entry-array-safe-record-branch-overwrite");
            final ProcessResult changedNative = process(
                project,
                List.of(binary.toString()),
                defaultProcessTimeout(),
                stress
            );
            assertThat(changedNative.exitCode()).as(changedNative.stderr()).isZero();
            assertThat(changedNative.stdout()).isEqualTo(changedJvm);
            final ProcessResult unchangedNative = process(
                project,
                List.of(binary.toString(), "unchanged"),
                defaultProcessTimeout(),
                stress
            );
            assertThat(unchangedNative.exitCode()).as(unchangedNative.stderr()).isZero();
            assertThat(unchangedNative.stdout()).isEqualTo(changedJvm);
        }
    }

    @Test
    void preservesAnUnchangedLiteralStringKeyAcrossAConditionalRecordOverwrite() throws Exception {
        final Path project = project("map-entry-array-record-branch-literal-tail");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Map;

            public final class Main {
                record Left(int id) { }
                record Right(String id) { }

                private Main() {
                }

                public static void main(final String[] args) {
                    final Map.Entry<Object, String>[] entries = new Map.Entry[] {
                        Map.entry(new Left(7), "before"), Map.entry("kept", "second")
                    };
                    if (args.length == 0) {
                        entries[0] = Map.entry(new Right("a"), "after");
                    }
                    System.out.println(Map.ofEntries(entries).size());
                }
            }
            """);

        final String changedJvm = runJvm(project, "com.acme.Main");
        final ProcessResult unchangedJvm = process(project, List.of(
            CliTestHarness.currentJavaCommand(),
            "-cp",
            project.resolve("jvm-classes").toString(),
            "com.acme.Main",
            "unchanged"
        ));
        assertThat(changedJvm).isEqualTo("2\n");
        assertThat(unchangedJvm.exitCode()).as(unchangedJvm.stderr()).isZero();
        assertThat(unchangedJvm.stdout()).isEqualTo(changedJvm);

        final Map<String, String> stress = Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        for (final String mode : List.of("default", "release")) {
            final CliRun build = "release".equals(mode)
                ? run(tempDir, "build", project.toString(), "--release")
                : run(tempDir, "build", project.toString());
            assertThat(build.exitCode()).as(build.stderr()).isZero();
            final Path binary = project.resolve(".javan/bin/map-entry-array-record-branch-literal-tail");
            final ProcessResult changedNative = process(
                project,
                List.of(binary.toString()),
                defaultProcessTimeout(),
                stress
            );
            assertThat(changedNative.exitCode()).as(changedNative.stderr()).isZero();
            assertThat(changedNative.stdout()).isEqualTo(changedJvm);
            final ProcessResult unchangedNative = process(
                project,
                List.of(binary.toString(), "unchanged"),
                defaultProcessTimeout(),
                stress
            );
            assertThat(unchangedNative.exitCode()).as(unchangedNative.stderr()).isZero();
            assertThat(unchangedNative.stdout()).isEqualTo(changedJvm);
        }
    }

    @Test
    void keepsRuntimeFallbackWhenAnUnchangedTailRecordIsUnsafe() throws Exception {
        final Path project = project("map-entry-array-unsafe-record-tail");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Map;

            public final class Main {
                record Left(int id) { }
                record Right(String id) { }
                record Unknown(int id) {
                    @Override
                    public int hashCode() {
                        System.setProperty("javan.local.map.callback.probe", "called");
                        return id;
                    }
                }

                private Main() {
                }

                public static void main(final String[] args) {
                    final Map.Entry<Object, String>[] entries = new Map.Entry[] {
                        Map.entry(new Left(7), "before"), Map.entry(new Unknown(13), "tail")
                    };
                    if (args.length == 0) {
                        entries[0] = Map.entry(new Right("a"), "after");
                    }
                    try {
                        Map.ofEntries(entries);
                    } catch (final UnsupportedOperationException expected) {
                        System.out.println("unsupported");
                        return;
                    }
                    System.out.println("unexpected");
                }
            }
            """);

        final Map<String, String> stress = Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        for (final String mode : List.of("default", "release")) {
            final CliRun build = "release".equals(mode)
                ? run(tempDir, "build", project.toString(), "--release")
                : run(tempDir, "build", project.toString());
            assertThat(build.exitCode()).as(build.stderr()).isZero();
            final Path binary = project.resolve(".javan/bin/map-entry-array-unsafe-record-tail");
            final ProcessResult changedNative = process(
                project,
                List.of(binary.toString()),
                defaultProcessTimeout(),
                stress
            );
            assertThat(changedNative.exitCode()).as(changedNative.stderr()).isZero();
            assertThat(changedNative.stdout()).isEqualTo("unsupported\n");
            final ProcessResult unchangedNative = process(
                project,
                List.of(binary.toString(), "unchanged"),
                defaultProcessTimeout(),
                stress
            );
            assertThat(unchangedNative.exitCode()).as(unchangedNative.stderr()).isZero();
            assertThat(unchangedNative.stdout()).isEqualTo("unsupported\n");
        }
    }

    @Test
    void keepsRuntimeFallbackWhenAChangedKeyIsANestedEntry() throws Exception {
        final Path project = project("map-entry-array-nested-unsafe-key");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Map;

            public final class Main {
                record Safe(int id) { }
                record Tail(long id) { }
                record Unknown(int id) {
                    @Override
                    public int hashCode() {
                        System.setProperty("javan.local.map.callback.probe", "called");
                        return id;
                    }
                }

                private Main() {
                }

                public static void main(final String[] args) {
                    final Map.Entry<Object, String>[] entries = new Map.Entry[] {
                        Map.entry(new Safe(7), "before"), Map.entry(new Tail(13L), "tail")
                    };
                    if (args.length == 0) {
                        entries[0] = Map.entry(Map.entry(new Unknown(3), "inside"), "after");
                    }
                    try {
                        Map.ofEntries(entries);
                    } catch (final UnsupportedOperationException expected) {
                        System.out.println("unsupported");
                        return;
                    }
                    System.out.println("unexpected");
                }
            }
            """);

        final Map<String, String> stress = Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        for (final String mode : List.of("default", "release")) {
            final CliRun build = "release".equals(mode)
                ? run(tempDir, "build", project.toString(), "--release")
                : run(tempDir, "build", project.toString());
            assertThat(build.exitCode()).as(build.stderr()).isZero();
            final Path binary = project.resolve(".javan/bin/map-entry-array-nested-unsafe-key");
            final ProcessResult changedNative = process(
                project,
                List.of(binary.toString()),
                defaultProcessTimeout(),
                stress
            );
            assertThat(changedNative.exitCode()).as(changedNative.stderr()).isZero();
            assertThat(changedNative.stdout()).isEqualTo("unsupported\n");
            final ProcessResult unchangedNative = process(
                project,
                List.of(binary.toString(), "unchanged"),
                defaultProcessTimeout(),
                stress
            );
            assertThat(unchangedNative.exitCode()).as(unchangedNative.stderr()).isZero();
            assertThat(unchangedNative.stdout()).isEqualTo("unsupported\n");
        }
    }

    @Test
    void keepsRuntimeFallbackWhenAChangedKeyWasPreviouslyMergedWithAPlatformValue() throws Exception {
        final Path project = project("map-entry-array-prejoined-platform-key");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            import java.util.Map;

            public final class Main {
                record Safe(int id) { }
                record Tail(long id) { }
                record Unknown(int id) {
                    @Override
                    public int hashCode() {
                        System.setProperty("javan.local.map.callback.probe", "called");
                        return id;
                    }
                }

                private Main() {
                }

                public static void main(final String[] args) {
                    final Map.Entry<Object, String>[] entries = new Map.Entry[] {
                        Map.entry(new Safe(7), "before"), Map.entry(new Tail(13L), "tail")
                    };
                    final Object replacement = args.length == 0
                        ? Map.entry(new Unknown(3), "inside")
                        : "scalar";
                    if (args.length != 1) {
                        entries[0] = Map.entry(replacement, "after");
                    }
                    try {
                        Map.ofEntries(entries);
                    } catch (final UnsupportedOperationException expected) {
                        System.out.println("unsupported");
                        return;
                    }
                    System.out.println("unexpected");
                }
            }
            """);

        final Map<String, String> stress = Map.of(
            "JAVAN_HEAP_LIMIT_BYTES", "2048",
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );
        for (final String mode : List.of("default", "release")) {
            final CliRun build = "release".equals(mode)
                ? run(tempDir, "build", project.toString(), "--release")
                : run(tempDir, "build", project.toString());
            assertThat(build.exitCode()).as(build.stderr()).isZero();
            final Path binary = project.resolve(".javan/bin/map-entry-array-prejoined-platform-key");
            for (final List<String> arguments : List.of(
                List.<String>of(),
                List.of("kept"),
                List.of("scalar", "changed")
            )) {
                final ArrayList<String> command = new ArrayList<>();
                command.add(binary.toString());
                command.addAll(arguments);
                final ProcessResult nativeRun = process(project, command, defaultProcessTimeout(), stress);
                assertThat(nativeRun.exitCode()).as(nativeRun.stderr()).isZero();
                assertThat(nativeRun.stdout()).isEqualTo("unsupported\n");
            }
        }
    }

    @Test
    void preservesUnchangedEntryArraysAcrossABranch() throws Exception {
        final Path project = project("map-entry-array-branch");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.util.Map;
            public final class Main {
                static int hashes;
                static final class Key {
                    final int value; Key(int value) { this.value = value; }
                    public int hashCode() { hashes++; return value; }
                    public boolean equals(Object x) { return x instanceof Key key && value == key.value; }
                }
                public static void main(String[] args) {
                    Map.Entry<Key, String>[] entries = new Map.Entry[] {
                        Map.entry(new Key(1), "one"), Map.entry(new Key(2), "two")
                    };
                    if (args.length == 0) System.out.println("empty");
                    else System.out.println("arguments");
                    var result = Map.ofEntries(entries);
                    System.out.println(result.size());
                    System.out.println(hashes);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/map-entry-array-branch").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("empty\n2\n2\n");
        final ProcessResult jvmWithArgument = process(project, List.of(CliTestHarness.currentJavaCommand(), "-cp",
            project.resolve("jvm-classes").toString(), "com.acme.Main", "argument"));
        assertThat(jvmWithArgument.exitCode()).as(jvmWithArgument.stderr()).isZero();
        final ProcessResult nativeWithArgument = process(project, List.of(
            project.resolve(".javan/bin/map-entry-array-branch").toString(), "argument"));
        assertThat(nativeWithArgument.exitCode()).as(nativeWithArgument.stderr()).isZero();
        assertThat(nativeWithArgument.stdout()).isEqualTo(jvmWithArgument.stdout()).isEqualTo("arguments\n2\n2\n");
    }

    @Test
    void preservesAnUnchangedEntryArrayAcrossALoop() throws Exception {
        final Path project = project("map-entry-array-loop");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.util.Map;
            public final class Main {
                static int hashes;
                static final class Key {
                    final int value; Key(int value) { this.value = value; }
                    public int hashCode() { hashes++; return value; }
                    public boolean equals(Object x) { return x instanceof Key key && value == key.value; }
                }
                public static void main(String[] args) {
                    Map.Entry<Key, String>[] entries = new Map.Entry[] {
                        Map.entry(new Key(1), "one"), Map.entry(new Key(2), "two")
                    };
                    int count = 0;
                    while (count < 2) count++;
                    var result = Map.ofEntries(entries);
                    System.out.println(count);
                    System.out.println(result.size());
                    System.out.println(hashes);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/map-entry-array-loop").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("2\n2\n2\n");
    }
}
