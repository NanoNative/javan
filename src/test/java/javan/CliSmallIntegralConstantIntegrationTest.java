package javan;

import javan.testing.TestSuite.NativeTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ResourceAccessMode;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;

import java.io.OutputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.attribute.ConstantValueAttribute;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.nio.file.Files;
import java.nio.file.Path;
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
final class CliSmallIntegralConstantIntegrationTest extends CliIntegrationSupport {
    @Test
    void narrowsDirectSmallIntegralFieldWritesToTheirDeclaredTypes() throws Exception {
        final ClassDesc type = ClassDesc.of("dep.NarrowFields");
        final ClassDesc object = ClassDesc.of("java.lang.Object");
        final ClassDesc voidType = ClassDesc.ofDescriptor("V");
        final ClassDesc[] shapes = {
            ClassDesc.ofDescriptor("Z"),
            ClassDesc.ofDescriptor("B"),
            ClassDesc.ofDescriptor("C"),
            ClassDesc.ofDescriptor("S")
        };
        final int[] inputs = {2, 130, -1, 98_304};
        final byte[] bytes = ClassFile.of().build(type, builder -> {
            builder.withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER);
            for (int index = 0; index < shapes.length; index++) {
                builder.withField("shared" + index, shapes[index], ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC);
                builder.withField("member" + index, shapes[index], ClassFile.ACC_PUBLIC);
            }
            builder.withMethodBody(
                "<init>",
                MethodTypeDesc.of(voidType),
                ClassFile.ACC_PUBLIC,
                code -> code.aload(0).invokespecial(object, "<init>", MethodTypeDesc.of(voidType)).return_()
            );
            builder.withMethodBody(
                "write",
                MethodTypeDesc.of(voidType, type),
                ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                code -> {
                    for (int index = 0; index < shapes.length; index++) {
                        code.ldc(inputs[index]).putstatic(type, "shared" + index, shapes[index]);
                        code.aload(0).ldc(inputs[index]).putfield(type, "member" + index, shapes[index]);
                    }
                    code.return_();
                }
            );
        });
        final Path dependency = tempDir.resolve("narrow-field-writes.jar");
        try (OutputStream stream = Files.newOutputStream(dependency); JarOutputStream archive = new JarOutputStream(stream)) {
            archive.putNextEntry(new JarEntry("dep/NarrowFields.class"));
            archive.write(bytes);
            archive.closeEntry();
        }
        final Path project = project("narrow-field-writes");
        writeJava(project, "com.acme.Main", """
            package com.acme;

            public final class Main {
                private Main() {
                }

                public static void main(final String[] args) {
                    final dep.NarrowFields fields = new dep.NarrowFields();
                    dep.NarrowFields.write(fields);
                    System.out.println(dep.NarrowFields.shared0);
                    System.out.println(fields.member0);
                    System.out.println(dep.NarrowFields.shared1);
                    System.out.println(fields.member1);
                    System.out.println((int) dep.NarrowFields.shared2);
                    System.out.println((int) fields.member2);
                    System.out.println(dep.NarrowFields.shared3);
                    System.out.println(fields.member3);
                }
            }
            """);

        final String expected = runJvm(project, "com.acme.Main", List.of(dependency));
        assertThat(expected).isEqualTo("""
            false
            false
            -126
            -126
            65535
            65535
            -32768
            -32768
            """);
        final CliRun build = run(tempDir, "build", project.toString(), "--classpath", dependency.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(
            project,
            List.of(project.resolve(".javan/bin/narrow-field-writes").toString()),
            defaultProcessTimeout(),
            Map.of("JAVAN_GC_STRESS", "1", "JAVAN_GC_SAFEPOINT_INTERVAL", "1")
        );
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stderr()).isEmpty();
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
            List.of(project.resolve(".javan/bin/narrow-field-writes").toString()),
            defaultProcessTimeout(),
            Map.of("JAVAN_GC_STRESS", "1", "JAVAN_GC_SAFEPOINT_INTERVAL", "1")
        );
        assertThat(releaseResult.exitCode()).as(releaseResult.stderr()).isZero();
        assertThat(releaseResult.stderr()).isEmpty();
        assertThat(releaseResult.stdout()).isEqualTo(expected);
    }

    @Test
    void narrowsIntegerConstantValuesToTheirDeclaredFieldTypes() throws Exception {
        final ClassDesc type = ClassDesc.of("dep.Constants");
        final ClassDesc reader = ClassDesc.of("dep.Reader");
        final ClassDesc integer = ClassDesc.ofDescriptor("I");
        final ClassDesc b = ClassDesc.ofDescriptor("B"), s = ClassDesc.ofDescriptor("S");
        final ClassDesc c = ClassDesc.ofDescriptor("C"), z = ClassDesc.ofDescriptor("Z");
        final int fieldFlags = ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC | ClassFile.ACC_FINAL;
        final int methodFlags = ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC;
        final byte[] bytes = ClassFile.of().build(type, builder -> builder
            .withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER)
            .withField("B", b, f -> f.withFlags(fieldFlags).with(ConstantValueAttribute.of(384)))
            .withField("S", s, f -> f.withFlags(fieldFlags).with(ConstantValueAttribute.of(98304)))
            .withField("C", c, f -> f.withFlags(fieldFlags).with(ConstantValueAttribute.of(-1)))
            .withField("Z", z, f -> f.withFlags(fieldFlags).with(ConstantValueAttribute.of(2)))
            .withField("Z1", z, f -> f.withFlags(fieldFlags).with(ConstantValueAttribute.of(3))));
        final byte[] readerBytes = ClassFile.of().build(reader, builder -> builder
            .withFlags(ClassFile.ACC_PUBLIC | ClassFile.ACC_FINAL | ClassFile.ACC_SUPER)
            .withMethodBody("b", MethodTypeDesc.of(integer), methodFlags, code -> code.getstatic(type, "B", b).ireturn())
            .withMethodBody("s", MethodTypeDesc.of(integer), methodFlags, code -> code.getstatic(type, "S", s).ireturn())
            .withMethodBody("c", MethodTypeDesc.of(integer), methodFlags, code -> code.getstatic(type, "C", c).ireturn())
            .withMethodBody("z", MethodTypeDesc.of(integer), methodFlags, code -> code.getstatic(type, "Z", z).ireturn())
            .withMethodBody("z1", MethodTypeDesc.of(integer), methodFlags, code -> code.getstatic(type, "Z1", z).ireturn()));
        final Path dependency = tempDir.resolve("small-constants.jar");
        try (OutputStream stream = Files.newOutputStream(dependency); JarOutputStream archive = new JarOutputStream(stream)) {
            archive.putNextEntry(new JarEntry("dep/Constants.class"));
            archive.write(bytes);
            archive.closeEntry();
            archive.putNextEntry(new JarEntry("dep/Reader.class"));
            archive.write(readerBytes);
            archive.closeEntry();
        }
        final Path project = project("small-integral-constants");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static void main(String[] args) {
                    System.out.println(dep.Reader.b()); System.out.println(dep.Reader.s());
                    System.out.println(dep.Reader.c()); System.out.println(dep.Reader.z()); System.out.println(dep.Reader.z1());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main", List.of(dependency));
        final CliRun build = run(tempDir, "build", project.toString(), "--classpath", dependency.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/small-integral-constants").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-128\n-32768\n65535\n0\n1\n");
    }
}
