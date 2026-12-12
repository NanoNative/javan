package javan;

import javan.testing.TestSuite.NativeTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.io.OutputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.TypeKind;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.parallel.ExecutionMode.SAME_THREAD;

@Execution(SAME_THREAD)
@ResourceLock("native-cli-heavy")
@ResourceLock(value = Resources.SYSTEM_PROPERTIES, mode = ResourceAccessMode.READ)
@NativeTest
final class CliBooleanArrayStoreIntegrationTest extends CliIntegrationSupport {
    @Test
    void bastoreUsesTheLowBitForBooleanArrays() throws Exception {
        final ClassDesc type = ClassDesc.of("dep.RawBooleanStores");
        final ClassDesc booleans = ClassDesc.ofDescriptor("[Z");
        final byte[] bytes = ClassFile.of().build(type, builder -> builder
            .withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER)
            .withMethodBody(
                "values",
                MethodTypeDesc.of(booleans),
                ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                code -> code
                    .iconst_2().newarray(TypeKind.BOOLEAN).astore(0)
                    .aload(0).iconst_0().iconst_2().bastore()
                    .aload(0).iconst_1().iconst_3().bastore()
                    .aload(0).areturn()
            ));
        final Path dependency = tempDir.resolve("raw-boolean-stores.jar");
        try (OutputStream stream = Files.newOutputStream(dependency);
             JarOutputStream archive = new JarOutputStream(stream)) {
            archive.putNextEntry(new JarEntry("dep/RawBooleanStores.class"));
            archive.write(bytes);
            archive.closeEntry();
        }

        final Path project = project("boolean-bastore-low-bit");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final boolean[] values = dep.RawBooleanStores.values();
                    System.out.println(values[0]);
                    System.out.println(values[1]);
                }
            }
            """);

        final String expected = runJvm(project, "com.acme.Main", List.of(dependency));
        assertThat(expected).isEqualTo("false\ntrue\n");
        final Map<String, String> environment = Map.of(
            "JAVAN_GC_STRESS", "1",
            "JAVAN_GC_SAFEPOINT_INTERVAL", "1"
        );

        final CliRun build = run(tempDir, "build", project.toString(), "--classpath", dependency.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(
            project,
            List.of(project.resolve(".javan/bin/boolean-bastore-low-bit").toString()),
            Duration.ofSeconds(60),
            environment
        );
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);

        final CliRun release = run(
            tempDir,
            "build",
            project.toString(),
            "--classpath",
            dependency.toString(),
            "--release"
        );
        assertThat(release.exitCode()).as(release.stderr()).isZero();
        final ProcessResult releaseResult = process(
            project,
            List.of(project.resolve(".javan/bin/boolean-bastore-low-bit").toString()),
            Duration.ofSeconds(60),
            environment
        );
        assertThat(releaseResult.exitCode()).as(releaseResult.stderr()).isZero();
        assertThat(releaseResult.stdout()).isEqualTo(expected);
    }
}
