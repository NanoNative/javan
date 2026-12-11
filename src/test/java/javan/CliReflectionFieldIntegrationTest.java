package javan;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.List;
import javan.testing.TestSuite.NativeTest;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

@NativeTest
final class CliReflectionFieldIntegrationTest extends CliIntegrationSupport {
    @Test
    void resolvesDeclaredFieldMetadataFromALiteralLookup() throws Exception {
        final Path project = project("reflection-field-literal");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                static final class Model { private int count; }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("count");
                    System.out.println(field.getName());
                    System.out.println(field.getDeclaringClass().getName());
                    System.out.println(field.getType().getName());
                    System.out.println(field.getModifiers());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-literal").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("count\ncom.acme.Main$Model\nint\n2\n");
    }

    @Test
    void supportsAProjectDeclaredFieldForRuntimeNameLookup() throws Exception {
        final Path project = project("reflection-field-declared");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.AnnotatedElement;
            public final class Main {
                public static final class Model { public String value; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    System.out.println(Model.class.getDeclaredField(args[0]).getName());
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-declared").toString(), "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("value\n");
    }
    @Test
    void exposesThePublicProjectDeclarationToApplicationTests() throws Exception {
        final Path project = project("reflection-field-declaration-call");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    AnnotatedElement[] declared = javanReflectionTargets();
                    Field field = (Field) declared[0];
                    System.out.println(declared.length); System.out.println(field.getName());
                    System.out.println(field.getType().getName());
                    System.out.println(field.getClass().getName());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-declaration-call").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("1\nvalue\nint\njava.lang.reflect.Field\n");
    }

    @Test
    void doesNotExposeAnUndeclaredFieldThroughAnExternalName() throws Exception {
        final Path project = project("reflection-field-not-retained");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value; public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    Class<?> target = Model.class;
                    String name = args[0];
                    Field field;
                    try { field = target.getDeclaredField(name); }
                    catch (NoSuchFieldException expected) { System.out.println("not retained"); return; }
                    System.out.println(field.getName());
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult retained = process(project, List.of(project.resolve(".javan/bin/reflection-field-not-retained").toString(), "value"));
        assertThat(retained.exitCode()).as(retained.stderr()).isZero();
        assertThat(retained.stdout()).isEqualTo("value\n");
        final ProcessResult hidden = process(project, List.of(project.resolve(".javan/bin/reflection-field-not-retained").toString(), "hidden"));
        assertThat(hidden.exitCode()).as(hidden.stderr()).isZero();
        assertThat(hidden.stdout()).isEqualTo("not retained\n");
    }

    @Test
    void transportsMissingFieldsAndNullLookupArguments() throws Exception {
        final Path project = project("reflection-field-lookup-failures");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                static final class Model { int count; }
                public static void main(String[] args) throws Exception {
                    Class<?> model = Model.class; Class<?> none = null; String missing = "missing"; String nullName = null;
                    Field absent = null;
                    try { model.getDeclaredField(missing); } catch (NoSuchFieldException expected) { System.out.println("missing"); }
                    try { model.getDeclaredField(nullName); } catch (NullPointerException expected) { System.out.println("null-name"); }
                    try { none.getDeclaredField(missing); } catch (NullPointerException expected) { System.out.println("null-class"); }
                    try { absent.getName(); } catch (NullPointerException expected) { System.out.println("null-field"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-lookup-failures").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("missing\nnull-name\nnull-class\nnull-field\n");
    }

    @Test
    void retainsASelectedFieldTypeWithoutInitializingIt() throws Exception {
        final Path project = project("reflection-field-type-retention");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Target { public Payload field; }
                public static final class Payload { static { System.out.println("initialized"); } }
                public static void main(String[] args) throws Exception {
                    Class<?> type = Target.class.getDeclaredField("field").getType();
                    System.out.println(type.getName());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-type-retention").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("com.acme.Main$Payload\n");
    }

    @Test
    void preservesTheEnumNatureOfASelectedFieldType() throws Exception {
        final Path project = project("reflection-field-enum-type");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                enum Kind { FIRST }
                static final class Model { Kind field; }
                public static void main(String[] args) throws Exception {
                    Class<?> type = Model.class.getDeclaredField("field").getType();
                    System.out.println(type.getName()); System.out.println(type.isEnum());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-enum-type").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("com.acme.Main$Kind\ntrue\n");
    }

    @Test
    void followsLiteralClassAndFieldNamesThroughLocalsAndClassForName() throws Exception {
        final Path project = project("reflection-field-local-flow");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int alpha; public int beta; }
                public static void main(String[] args) throws Exception {
                    Class<?> type = Class.forName("com.acme.Main$Model");
                    String name;
                    if (args.length == 0) name = "alpha"; else name = "beta";
                    System.out.println(type.getDeclaredField(name).getName());
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult first = process(project, List.of(project.resolve(".javan/bin/reflection-field-local-flow").toString()));
        final ProcessResult second = process(project, List.of(project.resolve(".javan/bin/reflection-field-local-flow").toString(), "x"));
        assertThat(first.exitCode()).as(first.stderr()).isZero(); assertThat(second.exitCode()).as(second.stderr()).isZero();
        assertThat(first.stdout()).isEqualTo("alpha\n"); assertThat(second.stdout()).isEqualTo("beta\n");
    }

    @Test
    void reportsArrayFieldTypeAndItsComponentType() throws Exception {
        final Path project = project("reflection-field-array-type");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                static final class Model { private static final String[] names = {}; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("names");
                    Class<?> type = field.getType();
                    System.out.println(type.getName()); System.out.println(type.isArray());
                    System.out.println(type.getComponentType().getName()); System.out.println(field.getModifiers());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-array-type").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("[Ljava.lang.String;\ntrue\njava.lang.String\n26\n");
    }

    @Test
    void reportsTheCorrectRuntimeClassForFieldObjects() throws Exception {
        final Path project = project("reflection-field-runtime-class");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                static final class Model { int value; }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    System.out.println(field.getClass() == Field.class);
                    System.out.println(Member.class.isInstance(field));
                    System.out.println(AnnotatedElement.class.isInstance(field));
                    System.out.println(AccessibleObject.class.isInstance(field));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-runtime-class").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("true\ntrue\ntrue\ntrue\n");
    }

    @Test
    void lookupDoesNotInitializeTheDeclaringClass() throws Exception {
        final Path project = project("reflection-field-no-initialize");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                static final class Model { static { System.out.println("initialized"); } static int value; }
                public static void main(String[] args) throws Exception {
                    System.out.println(Model.class.getDeclaredField("value").getName());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-no-initialize").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("value\n");
    }

    @Test
    void retainsDeclaredFieldObjectsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-concurrent-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                static final class Model { int value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) field.getName();
                    worker.join(); System.out.println(field.getName()); System.out.println(field.getType().getName());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-concurrent-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("value\nint\n");
    }

    @Test
    void retainsTheEnumTypeOfAnExplicitlyDeclaredField() throws Exception {
        final Path project = project("reflection-field-declared-enum-type");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                enum Kind { FIRST }
                public static final class Model { public Kind field; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("field") };
                }
                public static void main(String[] args) throws Exception {
                    Class<?> type = Model.class.getDeclaredField(args[0]).getType();
                    System.out.println(type.getName()); System.out.println(type.isEnum());
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-declared-enum-type").toString(), "field"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("com.acme.Main$Kind\ntrue\n");
    }

    @Test
    void rejectsADeclaredFieldThatDoesNotExist() throws Exception {
        final Path project = project("reflection-field-declaration-missing");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("missing") };
                }
                public static void main(String[] args) { }
            }
            """);
        final CliRun check = run(tempDir, "check", project.toString());
        assertThat(check.exitCode()).isEqualTo(2);
        assertThat(check.stderr()).contains("JAVAN096", "missing");
    }

    @Test
    void rejectsComputedFieldNamesInTheDeclaration() throws Exception {
        final Path project = project("reflection-field-declaration-computed");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField(System.getProperty("name")) };
                }
                public static void main(String[] args) { }
            }
            """);
        final CliRun check = run(tempDir, "check", project.toString());
        assertThat(check.exitCode()).isEqualTo(2);
        assertThat(check.stderr()).contains("JAVAN096");
    }

    @Test
    void returnsAStableFieldNameAcrossRepeatedAccess() throws Exception {
        final Path project = project("reflection-field-name-identity");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                static final class Model { int größe; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("größe");
                    String first = field.getName(); String second = field.getName();
                    System.out.println(first); System.out.println(first == second);
                    System.out.println(first.length());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-name-identity").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("größe\ntrue\n5\n");
    }

    @Test
    void retainsTheSelectedFieldTypeHierarchyForAssignability() throws Exception {
        final Path project = project("reflection-field-type-hierarchy");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                interface Marker { }
                static final class Payload implements Marker { }
                static final class Model { Payload field; }
                public static void main(String[] args) throws Exception {
                    Class<?> type = Model.class.getDeclaredField("field").getType();
                    System.out.println(Marker.class.isAssignableFrom(type));
                    System.out.println(type.isAssignableFrom(Marker.class));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-type-hierarchy").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("true\nfalse\n");
    }

    @Test
    void rejectsPlatformFieldsRatherThanExposingJvmFilteredMembers() throws Exception {
        final Path project = project("reflection-field-platform-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Class<?> string = String.class; Class<?> type = Class.class;
                    String value = "value"; String hidden = "classLoader";
                    try { string.getDeclaredField(value); }
                    catch (UnsupportedOperationException expected) { System.out.println("platform"); }
                    try { type.getDeclaredField(hidden); }
                    catch (UnsupportedOperationException expected) { System.out.println("filtered"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-platform-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("platform\nfiltered\n");
    }

    @Test
    void primitiveAndArrayClassesHaveNoDeclaredLengthField() throws Exception {
        final Path project = project("reflection-field-primitive-array");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static void main(String[] args) {
                    Class<?> primitive = int.class; Class<?> array = String[].class; String name = "length";
                    try { primitive.getDeclaredField(name); } catch (NoSuchFieldException expected) { System.out.println("primitive"); }
                    try { array.getDeclaredField(name); } catch (NoSuchFieldException expected) { System.out.println("array"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-primitive-array").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("primitive\narray\n");
    }

    @Test
    void rejectsUnmodeledPlatformFieldTypesWithoutReturningFalseMetadata() throws Exception {
        final Path project = project("reflection-field-platform-type-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                static final class Model { java.time.DayOfWeek field; java.time.DayOfWeek[] fields; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("field");
                    var array = Model.class.getDeclaredField("fields");
                    System.out.println(field.getName());
                    try { field.getType(); } catch (UnsupportedOperationException expected) { System.out.println("type"); }
                    try { array.getType(); } catch (UnsupportedOperationException expected) { System.out.println("array"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-platform-type-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("field\ntype\narray\n");
    }

    @Test
    void resolvesADeclaredFieldOnAClassNamedByExternalInput() throws Exception {
        final Path project = project("reflection-field-dynamic-class");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    Class<?> type = Class.forName(args[0]);
                    System.out.println(type.getDeclaredField(args[1]).getName());
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-dynamic-class").toString(),
            "com.acme.Main$Model", "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("value\n");
    }

    @Test
    void getsBoxedPrimitiveValuesAndReferencesLikeJvm() throws Exception {
        final Path project = project("reflection-field-get-object");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model {
                    public boolean bool = true;
                    public byte small = -128;
                    public short medium = -32768;
                    public char letter = 65535;
                    public final int number = -123456789;
                    public long wide = 5000000001L;
                    public float decimal = 1.25F;
                    public double precise = -2.5D;
                    public Object reference;
                    public Object missing;
                    public int[] array;
                    public int[] missingArray;
                }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); Object marker = new Object(); int[] numbers = new int[] { 1, 2 };
                    model.reference = marker; model.array = numbers;
                    Object bool = Model.class.getDeclaredField("bool").get(model);
                    Object small = Model.class.getDeclaredField("small").get(model);
                    Object medium = Model.class.getDeclaredField("medium").get(model);
                    Object letter = Model.class.getDeclaredField("letter").get(model);
                    Object number = Model.class.getDeclaredField("number").get(model);
                    Object wide = Model.class.getDeclaredField("wide").get(model);
                    Object decimal = Model.class.getDeclaredField("decimal").get(model);
                    Object precise = Model.class.getDeclaredField("precise").get(model);
                    System.out.println(bool.getClass().getName()); System.out.println(((Boolean) bool).booleanValue());
                    System.out.println(small.getClass().getName()); System.out.println(((Byte) small).byteValue());
                    System.out.println(medium.getClass().getName()); System.out.println(((Short) medium).shortValue());
                    System.out.println(letter.getClass().getName()); System.out.println((int) ((Character) letter).charValue());
                    System.out.println(number.getClass().getName()); System.out.println(((Integer) number).intValue());
                    System.out.println(wide.getClass().getName()); System.out.println(((Long) wide).longValue());
                    System.out.println(decimal.getClass().getName()); System.out.println(((Float) decimal).floatValue());
                    System.out.println(precise.getClass().getName()); System.out.println(((Double) precise).doubleValue());
                    System.out.println(Model.class.getDeclaredField("reference").get(model) == marker);
                    System.out.println(Model.class.getDeclaredField("missing").get(model) == null);
                    System.out.println(Model.class.getDeclaredField("array").get(model) == numbers);
                    System.out.println(Model.class.getDeclaredField("missingArray").get(model) == null);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-object").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("""
            java.lang.Boolean
            true
            java.lang.Byte
            -128
            java.lang.Short
            -32768
            java.lang.Character
            65535
            java.lang.Integer
            -123456789
            java.lang.Long
            5000000001
            java.lang.Float
            1.25
            java.lang.Double
            -2.5
            true
            true
            true
            true
            """);
    }

    @Test
    void preservesObjectFieldGetFailuresAndVolatileBoundary() throws Exception {
        final Path project = project("reflection-field-get-object-failures");
        writeJava(project, "other.Model", """
            package other;
            public final class Model { public Object value = new Object(); private int secret = 9; public volatile int changing = 3; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import other.Model;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); Object wrong = new Object(); Field absent = null;
                    if (args.length != 0) {
                        try { Model.class.getDeclaredField("changing").get(model); }
                        catch (UnsupportedOperationException expected) { System.out.println("volatile"); }
                        return;
                    }
                    Field value = Model.class.getDeclaredField("value");
                    Field secret = Model.class.getDeclaredField("secret");
                    try { value.get(null); } catch (NullPointerException e) { System.out.println("null target"); }
                    try { value.get(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong target"); }
                    try { secret.get(model); } catch (IllegalAccessException e) { System.out.println("inaccessible"); }
                    try { secret.get(wrong); }
                    catch (IllegalAccessException e) { System.out.println("access before wrong target"); }
                    catch (IllegalArgumentException e) { System.out.println("wrong target before access"); }
                    try { secret.get(null); } catch (NullPointerException e) { System.out.println("private null target"); }
                    try { absent.get(model); } catch (NullPointerException e) { System.out.println("null field"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final Path executable = project.resolve(".javan/bin/reflection-field-get-object-failures");
        final ProcessResult result = process(project, List.of(executable.toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);
        final ProcessResult excluded = process(project, List.of(executable.toString(), "volatile"));
        assertThat(excluded.exitCode()).as(excluded.stderr()).isZero();
        assertThat(excluded.stdout()).isEqualTo("volatile\n");
    }

    @Test
    void initializesAndGetsFinalStaticPrimitiveAndReferenceFields() throws Exception {
        final Path project = project("reflection-field-get-object-static");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static final Object reference = new Object();
                    public static final int value = 42;
                }
                public static final class Failing {
                    public static Object value = fail();
                    static Object fail() { throw new IllegalStateException(); }
                }
                public static void main(String[] args) throws Exception {
                    Field reference = Model.class.getDeclaredField("reference");
                    Field value = Model.class.getDeclaredField("value");
                    System.out.println("before");
                    Object first = reference.get(new Object());
                    System.out.println(first.getClass().getName());
                    System.out.println(first == reference.get(null));
                    Object boxed = value.get(null);
                    System.out.println(boxed.getClass().getName());
                    System.out.println(((Integer) boxed).intValue());
                    Field failing = Failing.class.getDeclaredField("value");
                    try { failing.get(null); } catch (ExceptionInInitializerError e) { System.out.println("first"); }
                    try { failing.get(null); } catch (NoClassDefFoundError e) { System.out.println("second"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-object-static").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected)
            .isEqualTo("before\ninitialized\njava.lang.Object\ntrue\njava.lang.Integer\n42\nfirst\nsecond\n");
    }

    @Test
    void keepsObjectFieldGetResultsAliveDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-get-object-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger();
                public static final class Model { public Object reference = new Object(); public int value = 42; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                    }
                }
                public static void main(String[] args) throws Exception {
                    Model target = new Model();
                    Field reference = Model.class.getDeclaredField("reference");
                    Field value = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    for (int i = 0; i < 1000; i++) {
                        Object returnedReference = reference.get(target);
                        Object boxed = value.get(target);
                        byte[] garbage = new byte[64]; garbage[0] = 1;
                        if (returnedReference != target.reference || ((Integer) boxed).intValue() != 42) throw new AssertionError();
                    }
                    worker.join(); System.out.println("ok");
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-object-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("ok\n");
    }

    @Test
    void setsPrimitiveAndReferenceFieldsFromObjectsLikeJvm() throws Exception {
        final Path project = project("reflection-field-set-object");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static class Base { }
                public static final class Derived extends Base { }
                public interface Carrier { }
                public static final class Carried implements Carrier { }
                public static final class Model {
                    public byte small;
                    public short medium;
                    public char letter;
                    public int number;
                    public long wide;
                    public float decimal;
                    public double precise;
                    public boolean bool;
                    public Object reference;
                    public Base assignable;
                    public Carrier interfaceValue;
                    public int[] array;
                }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); Object marker = new Object(); Base derived = new Derived();
                    Carrier carried = new Carried(); int[] numbers = new int[] { 1, 2 };
                    Model.class.getDeclaredField("small").set(model, Byte.valueOf((byte) -128));
                    Model.class.getDeclaredField("medium").set(model, Byte.valueOf((byte) -7));
                    Model.class.getDeclaredField("letter").set(model, Character.valueOf((char) 65535));
                    Model.class.getDeclaredField("number").set(model, Character.valueOf((char) 65535));
                    Model.class.getDeclaredField("wide").set(model, Integer.valueOf(-17));
                    Model.class.getDeclaredField("decimal").set(model, Long.valueOf(5000000001L));
                    Model.class.getDeclaredField("precise").set(model, Float.valueOf(1.25F));
                    Model.class.getDeclaredField("bool").set(model, Boolean.TRUE);
                    Model.class.getDeclaredField("reference").set(model, marker);
                    Model.class.getDeclaredField("assignable").set(model, derived);
                    Model.class.getDeclaredField("interfaceValue").set(model, carried);
                    Model.class.getDeclaredField("array").set(model, numbers);
                    System.out.println(model.small); System.out.println(model.medium);
                    System.out.println((int) model.letter); System.out.println(model.number);
                    System.out.println(model.wide); System.out.println(model.decimal);
                    System.out.println(model.precise); System.out.println(model.bool);
                    System.out.println(model.reference == marker);
                    System.out.println(model.assignable == derived);
                    System.out.println(model.interfaceValue == carried);
                    System.out.println(model.array == numbers);
                    Model.class.getDeclaredField("reference").set(model, null);
                    System.out.println(model.reference == null);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-object").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("""
            -128
            -7
            65535
            65535
            -17
            5.0E9
            1.25
            true
            true
            true
            true
            true
            true
            """);
    }

    @Test
    void assignsNumericWrappersToNumberFieldsAndMatchesClassSemantics() throws Exception {
        final Path project = project("reflection-field-set-number");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model { public Number value; public Integer exact; }
                static void reject(Field field, Model model, Object value, String name) throws Exception {
                    try { field.set(model, value); }
                    catch (IllegalArgumentException expected) { System.out.println(name); }
                }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); Field field = Model.class.getDeclaredField("value");
                    Object[] values = {
                        Byte.valueOf((byte) -1), Short.valueOf((short) -2), Integer.valueOf(-3),
                        Long.valueOf(-4L), Float.valueOf(-5.0F), Double.valueOf(-6.0D)
                    };
                    Field integerField = Model.class.getDeclaredField("exact"); Integer exact = Integer.valueOf(9);
                    integerField.set(model, exact);
                    if (model.exact != exact
                        || integerField.getType() != Integer.class
                        || Class.forName("java.lang.Integer") != Integer.class) throw new AssertionError();
                    Class<?>[] types = {
                        Byte.class, Short.class, Integer.class, Long.class, Float.class, Double.class
                    };
                    for (int index = 0; index < values.length; index++) {
                        field.set(model, values[index]);
                        if (model.value != values[index]) throw new AssertionError();
                        if (!Number.class.isInstance(values[index])) throw new AssertionError();
                        if (!Number.class.isAssignableFrom(types[index])) throw new AssertionError();
                    }
                    reject(field, model, Boolean.TRUE, "boolean");
                    reject(field, model, Character.valueOf('x'), "character");
                    if (Number.class.isInstance(Boolean.TRUE)
                        || Number.class.isAssignableFrom(Boolean.class)
                        || Number.class.isInstance(Character.valueOf('x'))
                        || Number.class.isAssignableFrom(Character.class)
                        || Integer.class.isAssignableFrom(Number.class)
                        || Number.class.isInstance(null)) throw new AssertionError();
                    field.set(model, null);
                    if (model.value != null
                        || field.getType() != Number.class
                        || Class.forName("java.lang.Number") != Number.class) throw new AssertionError();
                    System.out.println("ok");
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-number").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("boolean\ncharacter\nok\n");
    }

    @Test
    void assignsAtomicNumbersThroughCanonicalNumberTypeIdentity() throws Exception {
        final Path project = project("reflection-field-set-atomic-number");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicBoolean;
            import java.util.concurrent.atomic.AtomicInteger;
            import java.util.concurrent.atomic.AtomicLong;
            public final class Main {
                public static final class Model { public Number value; public int primitive; }
                static void rejectPrimitive(Field field, Model model, Object value) throws Exception {
                    try { field.set(model, value); }
                    catch (IllegalArgumentException expected) { System.out.println("primitive"); }
                }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); Field field = Model.class.getDeclaredField("value");
                    Field primitive = Model.class.getDeclaredField("primitive");
                    AtomicInteger integer = new AtomicInteger(3); AtomicLong wide = new AtomicLong(4L);
                    Object integerObject = integer; Object wideObject = wide; Object flag = new AtomicBoolean(true);
                    if (!(integerObject instanceof Number) || !(wideObject instanceof Number)
                        || !Number.class.isInstance(integerObject) || !Number.class.isInstance(wideObject)
                        || !Number.class.isAssignableFrom(AtomicInteger.class)
                        || !Number.class.isAssignableFrom(AtomicLong.class)
                        || integer.getClass() != AtomicInteger.class || wide.getClass() != AtomicLong.class
                        || Number.class.isInstance(flag)
                        || Number.class.isAssignableFrom(AtomicBoolean.class)) throw new AssertionError();
                    field.set(model, integer);
                    if (model.value != integer || field.get(model) != integer || integer.incrementAndGet() != 4)
                        throw new AssertionError();
                    field.set(model, wide);
                    if (model.value != wide || field.get(model) != wide || wide.incrementAndGet() != 5L)
                        throw new AssertionError();
                    rejectPrimitive(primitive, model, integer);
                    if (model.primitive != 0 || integer.get() != 4 || wide.get() != 5L) throw new AssertionError();
                    System.out.println("ok");
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project,
            List.of(project.resolve(".javan/bin/reflection-field-set-atomic-number").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("primitive\nok\n");
    }

    @Test
    void assignsNumericWrapperArraysToNumberArrayFieldsAndMatchesClassSemantics() throws Exception {
        final Path project = project("reflection-field-set-number-array");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model { public Number[] value; }
                static void reject(Field field, Model model, Object value, String name) throws Exception {
                    try { field.set(model, value); }
                    catch (IllegalArgumentException expected) { System.out.println(name); }
                }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); Field field = Model.class.getDeclaredField("value");
                    Integer[] integerValues = new Integer[] { Integer.valueOf(7) }; Object integers = integerValues;
                    if (!Number[].class.isInstance(integers)
                        || !Number[].class.isAssignableFrom(integers.getClass())) throw new AssertionError();
                    field.set(model, integers);
                    if (model.value != integers
                        || model.value[0] != integerValues[0]
                        || field.getType() != Number[].class
                        || Number[].class.getComponentType() != Number.class
                        || Integer[].class.getComponentType() != Integer.class
                        || Number[].class.isAssignableFrom(int[].class)
                        || !int[].class.isInstance(new int[] { 1 })) throw new AssertionError();
                    reject(field, model, new Boolean[] { Boolean.TRUE }, "boolean array");
                    reject(field, model, new Character[] { Character.valueOf('x') }, "character array");
                    if (Number[].class.isInstance(new Boolean[1])
                        || Number[].class.isAssignableFrom(Boolean[].class)
                        || Number[].class.isInstance(new Character[1])
                        || Number[].class.isAssignableFrom(Character[].class)) throw new AssertionError();
                    System.out.println("ok");
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project,
            List.of(project.resolve(".javan/bin/reflection-field-set-number-array").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("boolean array\ncharacter array\nok\n");
    }

    @Test
    void preservesObjectFieldSetFailuresAndExcludedFields() throws Exception {
        final Path project = project("reflection-field-set-object-failures");
        writeJava(project, "other.Model", """
            package other;
            public final class Model {
                public byte small; public char letter; public int number; public boolean flag;
                public String text; public volatile int changing;
                public final int fixed = 1; private int secret;
            }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import other.Model;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); Object wrong = new Object(); Field absent = null;
                    Field small = Model.class.getDeclaredField("small");
                    Field letter = Model.class.getDeclaredField("letter");
                    Field number = Model.class.getDeclaredField("number");
                    Field flag = Model.class.getDeclaredField("flag");
                    Field text = Model.class.getDeclaredField("text");
                    Field changing = Model.class.getDeclaredField("changing");
                    Field fixed = Model.class.getDeclaredField("fixed");
                    Field secret = Model.class.getDeclaredField("secret");
                    Object shortOne = Short.valueOf((short) 1); Object longOne = Long.valueOf(1);
                    Object intOne = Integer.valueOf(1); Object plain = new Object();
                    if (args.length != 0) {
                        try { changing.set(model, intOne); }
                        catch (UnsupportedOperationException e) { System.out.println("volatile"); }
                        try { fixed.set(model, intOne); }
                        catch (UnsupportedOperationException e) { System.out.println("final"); }
                        return;
                    }
                    try { small.set(model, shortOne); }
                    catch (IllegalArgumentException e) { System.out.println("narrow byte"); }
                    try { letter.set(model, shortOne); }
                    catch (IllegalArgumentException e) { System.out.println("char distinction"); }
                    try { number.set(model, longOne); }
                    catch (IllegalArgumentException e) { System.out.println("narrow int"); }
                    try { flag.set(model, intOne); }
                    catch (IllegalArgumentException e) { System.out.println("boolean distinction"); }
                    try { number.set(model, null); }
                    catch (IllegalArgumentException e) { System.out.println("primitive null"); }
                    try { text.set(model, plain); }
                    catch (IllegalArgumentException e) { System.out.println("reference mismatch"); }
                    try { number.set(null, intOne); }
                    catch (NullPointerException e) { System.out.println("null target"); }
                    try { number.set(wrong, intOne); }
                    catch (IllegalArgumentException e) { System.out.println("wrong target"); }
                    try { secret.set(model, intOne); }
                    catch (IllegalAccessException e) { System.out.println("inaccessible"); }
                    try { secret.set(wrong, intOne); }
                    catch (IllegalAccessException e) { System.out.println("access before wrong target"); }
                    catch (IllegalArgumentException e) { System.out.println("wrong target before access"); }
                    try { absent.set(model, intOne); }
                    catch (NullPointerException e) { System.out.println("null field"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final Path executable = project.resolve(".javan/bin/reflection-field-set-object-failures");
        final ProcessResult result = process(project, List.of(executable.toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);
        final ProcessResult excluded = process(project, List.of(executable.toString(), "excluded"));
        assertThat(excluded.exitCode()).as(excluded.stderr()).isZero();
        assertThat(excluded.stdout()).isEqualTo("volatile\nfinal\n");
    }

    @Test
    void initializesStaticFieldsBeforeObjectSetConversion() throws Exception {
        final Path project = project("reflection-field-set-object-static");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static int value; public static Object reference;
                }
                public static final class Incompatible {
                    static { System.out.println("incompatible initialized"); }
                    public static int value;
                }
                public static final class Failing {
                    public static int value = fail();
                    static int fail() { throw new IllegalStateException(); }
                }
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"); Object marker = new Object();
                    Field incompatible = Incompatible.class.getDeclaredField("value");
                    Field failing = Failing.class.getDeclaredField("value");
                    Object intOne = Integer.valueOf(1); Object longOne = Long.valueOf(1);
                    System.out.println("before"); value.set(new Object(), Integer.valueOf(42));
                    Model.class.getDeclaredField("reference").set(null, marker);
                    System.out.println(Model.value); System.out.println(Model.reference == marker);
                    try { incompatible.set(null, longOne); }
                    catch (IllegalArgumentException e) { System.out.println("incompatible value"); }
                    try { failing.set(null, intOne); }
                    catch (ExceptionInInitializerError e) { System.out.println("first failure"); }
                    try { failing.set(null, intOne); }
                    catch (NoClassDefFoundError e) { System.out.println("second failure"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-object-static").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("""
            before
            initialized
            42
            true
            incompatible initialized
            incompatible value
            first failure
            second failure
            """);
    }

    @Test
    void setsObjectFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-set-object-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger();
                public static final class Model { public Object reference; public int value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                    }
                }
                public static void main(String[] args) throws Exception {
                    Model target = new Model(); Field reference = Model.class.getDeclaredField("reference");
                    Field value = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    for (int i = 0; i < 1000; i++) {
                        Object next = new Object(); Integer boxed = Integer.valueOf(i);
                        reference.set(target, next); value.set(target, boxed);
                        byte[] garbage = new byte[64]; garbage[0] = 1;
                        if (target.reference != next || target.value != i) throw new AssertionError();
                    }
                    worker.join(); System.out.println(target.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-object-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("999\n");
    }

    @Test
    void readsADeclaredPublicIntFieldFromAnInstance() throws Exception {
        final Path project = project("reflection-field-read-int");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value = 42; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField(args[0]);
                    System.out.println(field.getInt(new Model()));
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-read-int").toString(), "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("42\n");
    }

    @Test
    void preservesIntFieldReadFailuresAndAccessChecks() throws Exception {
        final Path project = project("reflection-field-read-failures");
        writeJava(project, "other.Model", """
            package other;
            public final class Model { public int value = 42; private int secret = 9; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            import other.Model;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value");
                    Field secret = Model.class.getDeclaredField("secret");
                    Model model = new Model(); Object wrong = new Object(); Field absent = null;
                    try { value.getInt(null); } catch (NullPointerException e) { System.out.println("null target"); }
                    try { value.getInt(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong target"); }
                    try { secret.getInt(model); } catch (IllegalAccessException e) { System.out.println("inaccessible"); }
                    try { secret.getInt(wrong); }
                    catch (IllegalAccessException e) { System.out.println("access before wrong target"); }
                    catch (IllegalArgumentException e) { System.out.println("wrong target before access"); }
                    try { secret.getInt(null); } catch (NullPointerException e) { System.out.println("private null target"); }
                    try { absent.getInt(model); } catch (NullPointerException e) { System.out.println("null field"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-read-failures").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);
    }

    @Test
    void readsTheDeclaringFieldWhenASubclassHidesItsName() throws Exception {
        final Path project = project("reflection-field-read-hidden");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static class Base { public int value = 11; }
                public static final class Derived extends Base { public int value = 22; }
                public static void main(String[] args) throws Exception {
                    Derived target = new Derived();
                    System.out.println(Base.class.getDeclaredField("value").getInt(target));
                    System.out.println(Derived.class.getDeclaredField("value").getInt(target));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-read-hidden").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("11\n22\n");
    }

    @Test
    void rejectsUnsupportedVolatileAndWrongTypeIntReads() throws Exception {
        final Path project = project("reflection-field-read-bounds");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public static volatile int shared = 1; public volatile int value = 2; public long wide = 3; }
                public static void main(String[] args) throws Exception {
                    Field shared = Model.class.getDeclaredField("shared");
                    Field value = Model.class.getDeclaredField("value");
                    Field wide = Model.class.getDeclaredField("wide");
                    Model model = new Model();
                    try { shared.getInt(null); } catch (UnsupportedOperationException e) { System.out.println("static volatile"); }
                    try { value.getInt(model); } catch (UnsupportedOperationException e) { System.out.println("volatile"); }
                    try { wide.getInt(model); } catch (UnsupportedOperationException e) { System.out.println("type"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-read-bounds").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("static volatile\nvolatile\ntype\n");
    }

    @Test
    void readsIntFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-read-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public int value = 42; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model target = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { if (field.getInt(target) != 42) throw new AssertionError(); }
                    worker.join(); System.out.println(field.getInt(target));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-read-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("42\n");
    }

    @Test
    void checksProtectedFieldAccessAgainstTheActualTarget() throws Exception {
        final Path project = project("reflection-field-read-protected");
        writeJava(project, "other.Base", """
            package other;
            public class Base { protected int value = 13; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import other.Base;
            public final class Main {
                public static final class Derived extends Base {
                    static void check() throws Exception {
                        Field field = Base.class.getDeclaredField("value");
                        Object allowed = new Derived(); Object denied = new Base(); Object wrong = new Object();
                        System.out.println(field.getInt(allowed));
                        try { field.getInt(denied); } catch (IllegalAccessException e) { System.out.println("base denied"); }
                        try { field.getInt(wrong); } catch (IllegalAccessException e) { System.out.println("wrong denied"); }
                    }
                }
                public static void main(String[] args) throws Exception { Derived.check(); }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-read-protected").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("13\nbase denied\nwrong denied\n");
    }

    @Test
    void readsPrivateIntFieldsFromTheSameNest() throws Exception {
        final Path project = project("reflection-field-read-nest");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { private int value = 23; }
                public static void main(String[] args) throws Exception {
                    System.out.println(Model.class.getDeclaredField("value").getInt(new Model()));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-read-nest").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("23\n");
    }

    @Test
    void widensByteShortAndCharFieldsForGetInt() throws Exception {
        final Path project = project("reflection-field-get-int-widen");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model {
                    public byte small = -127; public short middle = -32000; public char letter = 65535;
                }
                public static void main(String[] args) throws Exception {
                    Model model = new Model();
                    Field small = Model.class.getDeclaredField("small");
                    Field middle = Model.class.getDeclaredField("middle");
                    Field letter = Model.class.getDeclaredField("letter");
                    System.out.println(small.getInt(model));
                    System.out.println(middle.getInt(model));
                    System.out.println(letter.getInt(model));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-int-widen").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-127\n-32000\n65535\n");
    }

    @Test
    void widensFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-get-int-widen-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public byte small = -127; public short middle = -32000; public char letter = 65535; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Model target = new Model();
                    Field small = Model.class.getDeclaredField("small");
                    Field middle = Model.class.getDeclaredField("middle");
                    Field letter = Model.class.getDeclaredField("letter");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) {
                        if (small.getInt(target) != -127 || middle.getInt(target) != -32000 || letter.getInt(target) != 65535) throw new AssertionError();
                    }
                    worker.join(); System.out.println(small.getInt(target)); System.out.println(middle.getInt(target)); System.out.println(letter.getInt(target));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-int-widen-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-127\n-32000\n65535\n");
    }

    @Test
    void widensDeclaredFieldsSelectedByExternalNames() throws Exception {
        final Path project = project("reflection-field-get-int-widen-external");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public byte small = -127; public short middle = -32000; public char letter = 65535; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("small"), Model.class.getDeclaredField("middle"), Model.class.getDeclaredField("letter") };
                }
                public static void main(String[] args) throws Exception {
                    System.out.println(Class.forName(args[0]).getDeclaredField(args[1]).getInt(new Model()));
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final Path binary = project.resolve(".javan/bin/reflection-field-get-int-widen-external");
        for (final List<String> example : List.of(List.of("small", "-127"), List.of("middle", "-32000"), List.of("letter", "65535"))) {
            final ProcessResult result = process(project, List.of(binary.toString(), "com.acme.Main$Model", example.getFirst()));
            assertThat(result.exitCode()).as(result.stderr()).isZero();
            assertThat(result.stdout()).isEqualTo(example.getLast() + "\n");
        }
    }

    @Test
    void writesADeclaredPublicIntFieldOnAnInstance() throws Exception {
        final Path project = project("reflection-field-write-int");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value = 42; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    Model target = new Model(); Field field = Model.class.getDeclaredField(args[0]);
                    field.setInt(target, -17); System.out.println(target.value); System.out.println(field.getInt(target));
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-int").toString(), "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("-17\n-17\n");
    }

    @Test
    void evaluatesFieldWriteArgumentsInJavaOrder() throws Exception {
        final Path project = project("reflection-field-write-order");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model { public int value; }
                static final Model model = new Model();
                static Field field() throws Exception { System.out.println("field"); return Model.class.getDeclaredField("value"); }
                static Object target() { System.out.println("target"); return model; }
                static int value() { System.out.println("value"); return 99; }
                public static void main(String[] args) throws Exception {
                    field().setInt(target(), value()); System.out.println(model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-order").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("field\ntarget\nvalue\n99\n");
    }

    @Test
    void preservesIntFieldWriteFailuresAndAccessChecks() throws Exception {
        final Path project = project("reflection-field-write-failures");
        writeJava(project, "other.Model", """
            package other;
            public final class Model { public int value = 42; private int secret = 9; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import other.Model;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"); Field secret = Model.class.getDeclaredField("secret");
                    Model model = new Model(); Object wrong = new Object(); Field absent = null;
                    try { value.setInt(null, 1); } catch (NullPointerException e) { System.out.println("null target"); }
                    try { value.setInt(wrong, 1); } catch (IllegalArgumentException e) { System.out.println("wrong target"); }
                    try { secret.setInt(model, 1); } catch (IllegalAccessException e) { System.out.println("inaccessible"); }
                    try { secret.setInt(wrong, 1); } catch (IllegalAccessException e) { System.out.println("access before target"); }
                    try { absent.setInt(model, 1); } catch (NullPointerException e) { System.out.println("null field"); }
                    System.out.println(model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-failures").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);
    }

    @Test
    void writesTheDeclaringIntFieldWhenASubclassHidesItsName() throws Exception {
        final Path project = project("reflection-field-write-hidden");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static class Base { public int value = 11; }
                public static final class Derived extends Base { public int value = 22; }
                public static void main(String[] args) throws Exception {
                    Derived target = new Derived();
                    Base.class.getDeclaredField("value").setInt(target, 33);
                    Derived.class.getDeclaredField("value").setInt(target, 44);
                    System.out.println(((Base) target).value); System.out.println(target.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-hidden").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("33\n44\n");
    }

    @Test
    void rejectsUnsupportedVolatileAndFinalIntWrites() throws Exception {
        final Path project = project("reflection-field-write-bounds");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model { public static volatile int shared; public volatile int value; public final int fixed = 1; }
                public static void main(String[] args) throws Exception {
                    Field shared = Model.class.getDeclaredField("shared"); Field value = Model.class.getDeclaredField("value");
                    Field fixed = Model.class.getDeclaredField("fixed"); Model target = new Model();
                    try { shared.setInt(null, 7); } catch (UnsupportedOperationException e) { System.out.println("static volatile"); }
                    try { value.setInt(target, 7); } catch (UnsupportedOperationException e) { System.out.println("volatile"); }
                    try { fixed.setInt(target, 7); } catch (UnsupportedOperationException e) { System.out.println("final"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-bounds").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("static volatile\nvolatile\nfinal\n");
    }

    @Test
    void writesIntFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-write-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public int value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Model target = new Model(); Field field = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { field.setInt(target, 42); if (target.value != 42) throw new AssertionError(); }
                    worker.join(); field.setInt(target, 73); System.out.println(target.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("73\n");
    }

    @Test
    void checksProtectedFieldWritesAgainstTheActualTarget() throws Exception {
        final Path project = project("reflection-field-write-protected");
        writeJava(project, "other.Base", """
            package other;
            public class Base { protected int value = 13; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import other.Base;
            public final class Main {
                public static final class Derived extends Base {
                    static void check() throws Exception {
                        Field field = Base.class.getDeclaredField("value");
                        Derived allowed = new Derived(); Object denied = new Base(); Object wrong = new Object();
                        field.setInt(allowed, 17); System.out.println(allowed.value);
                        try { field.setInt(denied, 19); } catch (IllegalAccessException e) { System.out.println("base denied"); }
                        try { field.setInt(wrong, 19); } catch (IllegalAccessException e) { System.out.println("wrong denied"); }
                    }
                }
                public static void main(String[] args) throws Exception { Derived.check(); }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-protected").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("17\nbase denied\nwrong denied\n");
    }

    @Test
    void writesDeclaredFieldsSelectedByExternalNames() throws Exception {
        final Path project = project("reflection-field-write-external");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value = 42; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    Model model = new Model();
                    Class.forName(args[0]).getDeclaredField(args[1]).setInt(model, 73);
                    System.out.println(model.value);
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-write-external").toString(),
            "com.acme.Main$Model", "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("73\n");
    }

    @Test
    void initializesAndReadsADeclaredStaticIntField() throws Exception {
        final Path project = project("reflection-static-int-read");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static int value = 42;
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    System.out.println("before"); System.out.println(field.getInt(null));
                    System.out.println(field.getInt(new Object()));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-read").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n42\n42\n");
    }


    @Test
    void initializesSuperclassBeforeReadingAStaticFieldWithoutAnInitializer() throws Exception {
        final Path project = project("reflection-static-int-super");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static class Base { static { System.out.println("base"); } }
                public static class Model extends Base { public static int value; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value");
                    System.out.println("before"); System.out.println(field.getInt(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-super").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\nbase\n0\n");
    }

    @Test
    void rejectsInaccessibleStaticFieldBeforeInitializingItsClass() throws Exception {
        final Path project = project("reflection-static-int-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { static { System.out.println("initialized"); } private static int value = 7; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value");
                    Object target = new Object();
                    try { field.getInt(target); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("denied\n");
    }

    @Test
    void retainsDeclaredStaticFieldsSelectedByExternalNames() throws Exception {
        final Path project = project("reflection-static-int-external");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static int value = 42; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    System.out.println("before"); System.out.println(Model.class.getDeclaredField(args[0]).getInt(null));
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-external").toString(), "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("before\ninitialized\n42\n");
    }


    @Test
    void transportsFailedStaticFieldInitializationAndRepeatAccess() throws Exception {
        final Path project = project("reflection-static-int-initializer-failure");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    public static int value = fail();
                    static int fail() { throw new IllegalStateException(); }
                }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value");
                    try { field.getInt(null); } catch (ExceptionInInitializerError e) { System.out.println("first"); }
                    try { field.getInt(null); } catch (NoClassDefFoundError e) { System.out.println("second"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-initializer-failure").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("first\nsecond\n");
    }

    @Test
    void widensDeclaredStaticIntegralFields() throws Exception {
        final Path project = project("reflection-static-int-widen");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public static byte b = -127; public static short s = -32000; public static char c = 65535; }
                public static void main(String[] args) throws Exception {
                    System.out.println(Model.class.getDeclaredField("b").getInt(null));
                    System.out.println(Model.class.getDeclaredField("s").getInt(null));
                    System.out.println(Model.class.getDeclaredField("c").getInt(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-widen").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-127\n-32000\n65535\n");
    }

    @Test
    void readsStaticIntFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-static-field-read-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public static int value = 42; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { if (field.getInt(null) != 42) throw new AssertionError(); }
                    worker.join(); System.out.println(field.getInt(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-field-read-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("42\n");
    }

    @Test
    void readsStaticFinalIntegerConstant() throws Exception {
        final Path project = project("reflection-static-final-int");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public static final int value = 123; }
                public static void main(String[] args) throws Exception {
                    System.out.println(Model.class.getDeclaredField("value").getInt(null));
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-final-int").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("123\n");
    }

    @Test
    void readsFinalStaticWidenedAndInitializedFields() throws Exception {
        final Path project = project("reflection-static-final-widen");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static final byte b = -127;
                    public static final short s = -32000;
                    public static final char c = 65535;
                    public static final int min = Integer.MIN_VALUE;
                    public static final int computed = compute();
                    private static int compute() { return 77; }
                }
                public static void main(String[] args) throws Exception {
                    var b = Model.class.getDeclaredField("b");
                    var s = Model.class.getDeclaredField("s");
                    var c = Model.class.getDeclaredField("c");
                    var min = Model.class.getDeclaredField("min");
                    var computed = Model.class.getDeclaredField("computed");
                    System.out.println("before");
                    System.out.println(b.getInt(null)); System.out.println(s.getInt(null));
                    System.out.println(c.getInt(null)); System.out.println(min.getInt(null));
                    System.out.println(computed.getInt(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-final-widen").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n-127\n-32000\n65535\n-2147483648\n77\n");
    }

    @Test
    void readsStaticFinalIntFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-static-final-field-read-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public static final int value = 42; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { if (field.getInt(null) != 42) throw new AssertionError(); }
                    worker.join(); System.out.println(field.getInt(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-final-field-read-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("42\n");
    }

    @Test
    void initializesAndWritesADeclaredStaticIntField() throws Exception {
        final Path project = project("reflection-static-int-write");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static int value = 3;
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    System.out.println("before"); field.setInt(null, 42);
                    System.out.println(field.getInt(new Object()));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-write").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n42\n");
    }

    @Test
    void initializesAStaticIntFieldWhenOnlyAReflectiveWriteIsReachable() throws Exception {
        final Path project = project("reflection-static-int-write-only");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.AnnotatedElement;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static int value = 3;
                }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField(args[0]);
                    System.out.println("before"); field.setInt(null, 42); System.out.println("done");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-write-only").toString(), "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("before\ninitialized\ndone\n");
    }

    @Test
    void transportsFailedStaticFieldWriteInitializationAndRepeatAccess() throws Exception {
        final Path project = project("reflection-static-int-write-initializer-failure");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    public static int value = fail();
                    static int fail() { throw new IllegalStateException(); }
                }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value");
                    try { field.setInt(null, 42); } catch (ExceptionInInitializerError e) { System.out.println("first"); }
                    try { field.setInt(null, 42); } catch (NoClassDefFoundError e) { System.out.println("second"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-write-initializer-failure").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("first\nsecond\n");
    }

    @Test
    void rejectsInaccessibleStaticFieldWriteBeforeInitializingItsClass() throws Exception {
        final Path project = project("reflection-static-int-write-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { static { System.out.println("initialized"); } private static int value = 7; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value"); Object target = new Object();
                    try { field.setInt(target, 42); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-int-write-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("denied\n");
    }

    @Test
    void writesStaticIntFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-static-field-write-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public static int value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { field.setInt(null, 42); if (Model.value != 42) throw new AssertionError(); }
                    worker.join(); field.setInt(null, 73); System.out.println(Model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-field-write-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("73\n");
    }


    @Test
    void widensIntWritesToLongFloatAndDoubleFields() throws Exception {
        final Path project = project("reflection-field-set-int-widen");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    public long wide; public float decimal; public double precise;
                    public static long staticWide; public static float staticDecimal; public static double staticPrecise;
                }
                public static void main(String[] args) throws Exception {
                    Model target = new Model();
                    Model.class.getDeclaredField("wide").setInt(target, Integer.MIN_VALUE);
                    Model.class.getDeclaredField("decimal").setInt(target, Integer.MAX_VALUE);
                    Model.class.getDeclaredField("precise").setInt(target, Integer.MAX_VALUE);
                    Model.class.getDeclaredField("staticWide").setInt(null, Integer.MIN_VALUE);
                    Model.class.getDeclaredField("staticDecimal").setInt(null, Integer.MAX_VALUE);
                    Model.class.getDeclaredField("staticPrecise").setInt(null, Integer.MAX_VALUE);
                    System.out.println(target.wide == -2147483648L);
                    System.out.println(target.decimal == 2147483648.0f);
                    System.out.println(target.precise == 2147483647.0d);
                    System.out.println(Model.staticWide == -2147483648L);
                    System.out.println(Model.staticDecimal == 2147483648.0f);
                    System.out.println(Model.staticPrecise == 2147483647.0d);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-int-widen").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("true\ntrue\ntrue\ntrue\ntrue\ntrue\n");
    }

    @Test
    void initializesStaticWideFieldsWhenOnlyReflectiveWritesAreReachable() throws Exception {
        final Path project = project("reflection-field-set-int-widen-static-only");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.AnnotatedElement;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static long wide = 1; public static float decimal = 2; public static double precise = 3;
                }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("wide"), Model.class.getDeclaredField("decimal"), Model.class.getDeclaredField("precise") };
                }
                public static void main(String[] args) throws Exception {
                    var wide = Model.class.getDeclaredField(args[0]);
                    var decimal = Model.class.getDeclaredField(args[1]);
                    var precise = Model.class.getDeclaredField(args[2]);
                    System.out.println("before"); wide.setInt(null, 1); decimal.setInt(null, 2); precise.setInt(null, 3);
                    System.out.println("done");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-int-widen-static-only").toString(), "wide", "decimal", "precise"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("before\ninitialized\ndone\n");
    }

    @Test
    void widensIntFieldWritesDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-set-int-widen-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public long wide; public float decimal; public double precise; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Model target = new Model();
                    Field wide = Model.class.getDeclaredField("wide");
                    Field decimal = Model.class.getDeclaredField("decimal");
                    Field precise = Model.class.getDeclaredField("precise");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { wide.setInt(target, -42); decimal.setInt(target, -42); precise.setInt(target, -42); }
                    worker.join(); wide.setInt(target, 73); decimal.setInt(target, 73); precise.setInt(target, 73);
                    System.out.println(target.wide == 73 && target.decimal == 73.0f && target.precise == 73.0d);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-int-widen-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("true\n");
    }

    @Test
    void enumeratesFieldsOfAStaticallyKnownClass() throws Exception {
        final Path project = project("reflection-declared-fields-literal");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model { public int value; private long hidden; }
                public static final class Empty { }
                public static void main(String[] args) throws Exception {
                    Field[] fields = Model.class.getDeclaredFields();
                    boolean value = false, hidden = false;
                    for (Field field : fields) { value |= field.getName().equals("value"); hidden |= field.getName().equals("hidden"); }
                    System.out.println(fields.length); System.out.println(value); System.out.println(hidden);
                    System.out.println(Empty.class.getDeclaredFields().length);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-literal").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("2\ntrue\ntrue\n0\n");
    }

    @Test
    void enumeratesDeclaredClassSelectedByExternalName() throws Exception {
        final Path project = project("reflection-declared-fields-external");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public int value; private long hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Model.class }; }
                public static void main(String[] args) throws Exception {
                    Field[] fields = Class.forName(args[0]).getDeclaredFields();
                    boolean value = false, hidden = false;
                    for (Field field : fields) { value |= field.getName().equals("value"); hidden |= field.getName().equals("hidden"); }
                    System.out.println(fields.length); System.out.println(value); System.out.println(hidden);
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-external").toString(), "com.acme.Main$Model"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("2\ntrue\ntrue\n");
    }

    @Test
    void returnsFreshFieldArraysWithoutInitializingTheClass() throws Exception {
        final Path project = project("reflection-declared-fields-fresh");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public int value; }
                public static void main(String[] args) throws Exception {
                    Field[] first = Model.class.getDeclaredFields(); Field[] second = Model.class.getDeclaredFields();
                    System.out.println(first != second); System.out.println(first[0] != second[0]);
                    first[0] = null; System.out.println(second[0].getName()); System.out.println("done");
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-fresh").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("true\ntrue\nvalue\ndone\n");
    }

    @Test
    void retainsEnumeratedFieldTypesWithoutInitializingThem() throws Exception {
        final Path project = project("reflection-declared-fields-types");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Helper { static { System.out.println("helper initialized"); } }
                public static final class Model { static { System.out.println("model initialized"); } public Helper value; }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredFields()[0];
                    System.out.println(field.getType().getName()); System.out.println("done");
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-types").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("com.acme.Main$Helper\ndone\n");
    }

    @Test
    void initializesAnEnumeratedStaticFieldOnReflectiveRead() throws Exception {
        final Path project = project("reflection-declared-fields-static-read");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static int value = 42; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredFields()[0];
                    System.out.println("before"); System.out.println(field.getInt(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-static-read").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n42\n");
    }

    @Test
    void tracesKnownHelperTargetsAndRejectsPlatformFieldEnumeration() throws Exception {
        final Path project = project("reflection-declared-fields-bounds");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Selected { public int value; }
                public static final class Unselected { public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Selected.class }; }
                static void enumerate(Class<?> type) {
                    Field[] fields;
                    try { fields = type.getDeclaredFields(); }
                    catch (UnsupportedOperationException e) { System.out.println("unsupported"); return; }
                    System.out.println(fields.length);
                }
                public static void main(String[] args) {
                    enumerate(Selected.class); enumerate(Unselected.class); enumerate(String.class);
                    enumerate(int[].class);
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-bounds").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("1\n1\nunsupported\n0\n");
    }

    @Test
    void enumeratedFieldsAndArraysSurviveConcurrentGc() throws Exception {
        final Path project = project("reflection-declared-fields-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public int first; private long second; public double third; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) {
                        Field[] fields = Model.class.getDeclaredFields();
                        if (fields.length != 3) throw new AssertionError();
                        for (Field field : fields) if (field.getName().length() == 0) throw new AssertionError();
                    }
                    worker.join(); System.out.println(Model.class.getDeclaredFields().length);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("3\n");
    }

    @Test
    void literalEnumerationDoesNotRetainFieldsOfUnrelatedDeclaredClasses() throws Exception {
        final Path project = project("reflection-declared-fields-unrelated");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Selected { public int value; }
                public static final class Other { public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Other.class }; }
                public static void main(String[] args) throws Exception {
                    System.out.println(Selected.class.getDeclaredFields().length);
                    System.out.println(int.class.getDeclaredFields().length);
                    String name = args[0]; Field field;
                    try { field = Other.class.getDeclaredField(name); }
                    catch (NoSuchFieldException e) { System.out.println("not retained"); return; }
                    System.out.println("retained");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-unrelated").toString(), "hidden"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("1\n0\nnot retained\n");
    }

    @Test
    void enumeratedFieldsHaveJavaRuntimeTypes() throws Exception {
        final Path project = project("reflection-declared-fields-runtime-types");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Model { public int value; }
                public static void main(String[] args) {
                    Field[] fields = Model.class.getDeclaredFields();
                    System.out.println(fields.getClass().getName());
                    System.out.println(fields[0].getClass().getName());
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-runtime-types").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("[Ljava.lang.reflect.Field;\njava.lang.reflect.Field\n");
    }

    @Test
    void nullClassFieldEnumerationThrowsCatchableNullPointerException() throws Exception {
        final Path project = project("reflection-declared-fields-null");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) {
                    Class<?> missing = null;
                    try { Field[] fields = missing.getDeclaredFields(); }
                    catch (NullPointerException e) { System.out.println("null class"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-null").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null class\n");
    }

    @Test
    void tracesFieldEnumerationTargetsThroughAStaticHelperArgument() throws Exception {
        final Path project = project("reflection-declared-fields-static-helper");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int value; private long hidden; }
                static void inspect(Class<?> type) { System.out.println(type.getDeclaredFields().length); }
                public static void main(String[] args) { inspect(Model.class); }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-static-helper").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("2\n");
    }

    @Test
    void reassignedHelperParameterDoesNotRetainThePassedClassFields() throws Exception {
        final Path project = project("reflection-declared-fields-reassigned-helper");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class Passed { public int hidden; }
                public static final class Actual { public int visible; }
                static int inspect(Class<?> type) { type = Actual.class; return type.getDeclaredFields().length; }
                public static void main(String[] args) throws Exception {
                    System.out.println(inspect(Passed.class)); String name = args[0]; Field field;
                    try { field = Passed.class.getDeclaredField(name); }
                    catch (NoSuchFieldException e) { System.out.println("not retained"); return; }
                    System.out.println("retained");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-reassigned-helper").toString(), "hidden"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("1\nnot retained\n");
    }

    @Test
    void tracesFieldEnumerationAcrossForwardingHelpers() throws Exception {
        final Path project = project("reflection-declared-fields-forwarding");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int first; public long second; }
                static int inspect(Class<?> type) { return type.getDeclaredFields().length; }
                static int forward(Class<?> type) { return inspect(type); }
                public static void main(String[] args) { System.out.println(forward(Model.class)); }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-forwarding").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("2\n");
    }

    @Test
    void helperFlowDoesNotRetainFieldsFromUnrelatedCalls() throws Exception {
        final Path project = project("reflection-declared-fields-helper-unrelated");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            public final class Main {
                public static final class First { public int value; }
                public static final class Second { public int a; public long b; }
                public static final class Unrelated { public int hidden; }
                static int inspect(Class<?> type) { return type.getDeclaredFields().length; }
                static void ignore(Class<?> type) { }
                public static void main(String[] args) throws Exception {
                    System.out.println(inspect(First.class)); System.out.println(inspect(Second.class));
                    ignore(Unrelated.class); String name = args[0]; Field field;
                    try { field = Unrelated.class.getDeclaredField(name); }
                    catch (NoSuchFieldException e) { System.out.println("not retained"); return; }
                    System.out.println("retained");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-helper-unrelated").toString(), "hidden"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("1\n2\nnot retained\n");
    }

    @Test
    void rejectsUndeclaredRuntimeSelectedEnumerationTargets() throws Exception {
        final Path project = project("reflection-declared-fields-runtime-undeclared");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Selected { public int value; }
                public static final class Unselected { public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Selected.class }; }
                static void inspect(Class<?> type) {
                    try { Field[] fields = type.getDeclaredFields(); }
                    catch (UnsupportedOperationException e) { System.out.println("unsupported"); }
                }
                public static void main(String[] args) throws Exception {
                    System.out.println(Unselected.class.getName());
                    Class<?> target = Class.forName(args[0]); inspect(target);
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-runtime-undeclared").toString(), "com.acme.Main$Unselected"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("com.acme.Main$Unselected\nunsupported\n");
    }

    @Test
    void initializesAStaticFieldReachedOnlyThroughHelperEnumerationAndWrite() throws Exception {
        final Path project = project("reflection-declared-fields-helper-static-write");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static int value = 3; }
                static void write(Class<?> type) throws Exception { type.getDeclaredFields()[0].setInt(null, 42); }
                public static void main(String[] args) throws Exception {
                    System.out.println("before"); write(Model.class); System.out.println("done");
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-declared-fields-helper-static-write").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\ndone\n");
    }

    @Test
    void knownHelperTargetsDoNotEnumerateUnrelatedProjectDeclarations() throws Exception {
        final Path project = project("reflection-enumeration-helper-unrelated-declaration");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Selected { public int value; }
                public static final class Other { public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Other.class }; }
                static int inspect(Class<?> type) { return type.getDeclaredFields().length; }
                public static void main(String[] args) throws Exception {
                    System.out.println(inspect(Selected.class)); String name = args[0]; Field field;
                    try { field = Other.class.getDeclaredField(name); }
                    catch (NoSuchFieldException e) { System.out.println("not retained"); return; }
                    System.out.println("retained");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-enumeration-helper-unrelated-declaration").toString(), "hidden"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("1\nnot retained\n");
    }

    @Test
    void declaredTargetsRemainAvailableThroughAHelperMethodReference() throws Exception {
        final Path project = project("reflection-enumeration-method-reference");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.AnnotatedElement;
            import java.util.function.Consumer;
            public final class Main {
                public static final class Model { public int value; private long hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Model.class }; }
                static void inspect(Class<?> type) { System.out.println(type.getDeclaredFields().length); }
                public static void main(String[] args) throws Exception {
                    Consumer<Class<?>> ref = Main::inspect;
                    ref.accept(Class.forName(args[0]));
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-enumeration-method-reference").toString(), "com.acme.Main$Model"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("2\n");
    }

    @Test
    void unrelatedMethodReferenceDoesNotBroadenHelperTargets() throws Exception {
        final Path project = project("reflection-enumeration-unrelated-method-reference");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            import java.util.function.Consumer;
            public final class Main {
                public static final class Selected { public int value; }
                public static final class Other { public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Other.class }; }
                static int inspect(Class<?> type) { return type.getDeclaredFields().length; }
                static void unrelated(Class<?> type) { }
                public static void main(String[] args) throws Exception {
                    Consumer<Class<?>> run = Main::unrelated; run.accept(Selected.class);
                    System.out.println(inspect(Selected.class)); String name = args[0]; Field field;
                    try { field = Other.class.getDeclaredField(name); }
                    catch (NoSuchFieldException e) { System.out.println("not retained"); return; }
                    System.out.println("retained");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-enumeration-unrelated-method-reference").toString(), "hidden"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("1\nnot retained\n");
    }

    @Test
    void tracesTrailingClassArgumentsAfterWideParameters() throws Exception {
        final Path project = project("reflection-enumeration-trailing-class");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int first; private long second; }
                static int inspect(int tag, long wide, double decimal, Class<?> type) { return type.getDeclaredFields().length; }
                static int forward(double value, Class<?> type) { return inspect(1, 2L, value, type); }
                public static void main(String[] args) { System.out.println(forward(3.0, Model.class)); }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-enumeration-trailing-class").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("2\n");
    }

    @Test
    void trailingClassFlowIgnoresWritesToOtherParametersAndUnrelatedDeclarations() throws Exception {
        final Path project = project("reflection-enumeration-trailing-unchanged");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Selected { public int value; }
                public static final class Other { public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Other.class }; }
                static int inspect(int count, Class<?> type) { count = 4; return count + type.getDeclaredFields().length; }
                public static void main(String[] args) throws Exception {
                    System.out.println(inspect(0, Selected.class)); String name = args[0]; Field field;
                    try { field = Other.class.getDeclaredField(name); }
                    catch (NoSuchFieldException e) { System.out.println("not retained"); return; }
                    System.out.println("retained");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-enumeration-trailing-unchanged").toString(), "hidden"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("5\nnot retained\n");
    }

    @Test
    void trailingClassFlowUsesDeclarationsForRuntimeTargets() throws Exception {
        final Path project = project("reflection-enumeration-trailing-dynamic");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.AnnotatedElement;
            public final class Main {
                public static final class Model { public int value; private long hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Model.class }; }
                static int inspect(long prefix, Class<?> type) { return type.getDeclaredFields().length; }
                public static void main(String[] args) throws Exception { System.out.println(inspect(7L, Class.forName(args[0]))); }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-enumeration-trailing-dynamic").toString(), "com.acme.Main$Model"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("2\n");
    }

    @Test
    void reassignedTrailingClassParameterDoesNotRetainCallerTarget() throws Exception {
        final Path project = project("reflection-enumeration-trailing-reassigned");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Actual { public int value; }
                public static final class Passed { public int hidden; }
                public static AnnotatedElement[] javanReflectionTargets() { return new AnnotatedElement[] { Actual.class }; }
                static int inspect(long prefix, Class<?> type) { type = Actual.class; return type.getDeclaredFields().length; }
                public static void main(String[] args) throws Exception {
                    System.out.println(inspect(7L, Passed.class)); String name = args[0]; Field field;
                    try { field = Passed.class.getDeclaredField(name); }
                    catch (NoSuchFieldException e) { System.out.println("not retained"); return; }
                    System.out.println("retained");
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-enumeration-trailing-reassigned").toString(), "hidden"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("1\nnot retained\n");
    }

    @Test
    void readsLongFieldsAndWidensSmallerIntegralFields() throws Exception {
        final Path project = project("reflection-field-get-long");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    public byte small = -4; public short medium = -300; public char letter = 65535;
                    public int number = -70000; public long large = 5000000000L;
                }
                public static void main(String[] args) throws Exception {
                    Model value = new Model();
                    System.out.println(Model.class.getDeclaredField("small").getLong(value));
                    System.out.println(Model.class.getDeclaredField("medium").getLong(value));
                    System.out.println(Model.class.getDeclaredField("letter").getLong(value));
                    System.out.println(Model.class.getDeclaredField("number").getLong(value));
                    System.out.println(Model.class.getDeclaredField("large").getLong(value));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-long").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-4\n-300\n65535\n-70000\n5000000000\n");
    }

    @Test
    void initializesStaticLongFieldsBeforeReflectiveReads() throws Exception {
        final Path project = project("reflection-static-long-read");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static long value = 5000000000L;
                }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value");
                    System.out.println("before"); System.out.println(field.getLong(null));
                    System.out.println(field.getLong(new Object()));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-long-read").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n5000000000\n5000000000\n");
    }

    @Test
    void rejectsUnsupportedLongFieldTypesExplicitly() throws Exception {
        final Path project = project("reflection-field-get-long-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public volatile long changing; public double decimal; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model();
                    try { Model.class.getDeclaredField("changing").getLong(model); }
                    catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                    try { Model.class.getDeclaredField("decimal").getLong(model); }
                    catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-long-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("volatile unsupported\ntype unsupported\n");
    }

    @Test
    void readsStaticLongFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-static-long-read-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public static long value = 5000000000L; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value");
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { if (field.getLong(null) != 5000000000L) throw new AssertionError(); }
                    worker.join(); System.out.println(field.getLong(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-long-read-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("5000000000\n");
    }

    @Test
    void checksLongFieldReceiverAndAccessBeforeReading() throws Exception {
        final Path project = project("reflection-field-get-long-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public long value = 9; private long secret = 5; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value");
                    Field secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.getLong(null); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.getLong(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.getLong(model); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-long-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void readsDeclaredLongFieldsSelectedByExternalNames() throws Exception {
        final Path project = project("reflection-field-get-long-external");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.*;
            public final class Main {
                public static final class Model { public long value = 5000000000L; }
                public static AnnotatedElement[] javanReflectionTargets() throws ReflectiveOperationException {
                    return new AnnotatedElement[] { Model.class.getDeclaredField("value") };
                }
                public static void main(String[] args) throws Exception {
                    System.out.println(Class.forName(args[0]).getDeclaredField(args[1]).getLong(new Model()));
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-long-external").toString(),
            "com.acme.Main$Model", "value"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("5000000000\n");
    }

    @Test
    void readsStaticFinalLongConstantsAndInitializesTheirClass() throws Exception {
        final Path project = project("reflection-static-final-long");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static final long MIN = Long.MIN_VALUE;
                    public static final long BIG = 5000000000L;
                }
                public static void main(String[] args) throws Exception {
                    var minimum = Model.class.getDeclaredField("MIN");
                    var large = Model.class.getDeclaredField("BIG");
                    System.out.println("before"); System.out.println(minimum.getLong(null));
                    System.out.println(large.getLong(null));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-final-long").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n-9223372036854775808\n5000000000\n");
    }

    @Test
    void writesLongFieldsAndWidensToFloatAndDouble() throws Exception {
        final Path project = project("reflection-field-set-long-widen");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public long wide; public float decimal; public double precise; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model();
                    Model.class.getDeclaredField("wide").setLong(model, Long.MIN_VALUE);
                    Model.class.getDeclaredField("decimal").setLong(model, 42L);
                    Model.class.getDeclaredField("precise").setLong(model, 5000000000L);
                    System.out.println(model.wide); System.out.println(model.decimal == 42.0f);
                    System.out.println(model.precise == 5000000000.0);
                    Model.class.getDeclaredField("decimal").setLong(model, Long.MAX_VALUE);
                    Model.class.getDeclaredField("precise").setLong(model, Long.MIN_VALUE);
                    System.out.println(model.decimal == (float) Long.MAX_VALUE);
                    System.out.println(model.precise == (double) Long.MIN_VALUE);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-long-widen").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-9223372036854775808\ntrue\ntrue\ntrue\ntrue\n");
    }

    @Test
    void initializesStaticFieldsBeforeWritingLongValues() throws Exception {
        final Path project = project("reflection-static-long-write");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static long wide; public static float decimal; public static double precise;
                }
                public static void main(String[] args) throws Exception {
                    var wide = Model.class.getDeclaredField("wide"); var decimal = Model.class.getDeclaredField("decimal");
                    var precise = Model.class.getDeclaredField("precise"); System.out.println("before");
                    wide.setLong(null, 5000000000L); decimal.setLong(null, 42L); precise.setLong(null, -7L);
                    System.out.println(Model.wide); System.out.println(Model.decimal == 42.0f); System.out.println(Model.precise == -7.0);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-long-write").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n5000000000\ntrue\ntrue\n");
    }

    @Test
    void checksLongFieldWriteReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-set-long-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public long value; private long secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.setLong(null, 1L); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.setLong(wrong, 1L); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.setLong(model, 1L); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-long-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void rejectsUnsupportedLongFieldWritesExplicitly() throws Exception {
        final Path project = project("reflection-field-set-long-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int narrow; public volatile long changing; public final long fixed = 3; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var narrow = Model.class.getDeclaredField("narrow");
                    var changing = Model.class.getDeclaredField("changing"); var fixed = Model.class.getDeclaredField("fixed");
                    try { narrow.setLong(model, 4L); } catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                    try { changing.setLong(model, 4L); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                    try { fixed.setLong(model, 4L); } catch (UnsupportedOperationException e) { System.out.println("final unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-long-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("type unsupported\nvolatile unsupported\nfinal unsupported\n");
    }

    @Test
    void writesLongFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-set-long-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public long value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model model = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) field.setLong(model, 5000000000L);
                    worker.join(); field.setLong(model, 5000000000L); System.out.println(model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-long-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("5000000000\n");
    }

    @Test
    void writesDoubleFieldsWithTheirExactBits() throws Exception {
        final Path project = project("reflection-field-set-double");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public double value; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var field = Model.class.getDeclaredField("value");
                    field.setDouble(model, 3.25); System.out.println(model.value);
                    field.setDouble(model, -0.0); System.out.println(Double.doubleToRawLongBits(model.value));
                    field.setDouble(model, Double.longBitsToDouble(0x7ff8000000000001L));
                    System.out.println(Double.doubleToRawLongBits(model.value));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-double").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("3.25\n-9223372036854775808\n9221120237041090561\n");
    }

    @Test
    void initializesStaticDoubleFieldBeforeReflectiveWrite() throws Exception {
        final Path project = project("reflection-static-double-write");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static double value = 2.5; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value"); System.out.println("before");
                    field.setDouble(null, 7.25); System.out.println(Model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-double-write").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n7.25\n");
    }

    @Test
    void checksDoubleFieldWriteReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-set-double-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public double value; private double secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.setDouble(null, 1.0); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.setDouble(wrong, 1.0); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.setDouble(model, 1.0); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-double-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void rejectsUnsupportedDoubleFieldWritesExplicitly() throws Exception {
        final Path project = project("reflection-field-set-double-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public float narrow; public volatile double changing; public final double fixed = 3.0; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var narrow = Model.class.getDeclaredField("narrow");
                    var changing = Model.class.getDeclaredField("changing"); var fixed = Model.class.getDeclaredField("fixed");
                    try { narrow.setDouble(model, 4.0); } catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                    try { changing.setDouble(model, 4.0); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                    try { fixed.setDouble(model, 4.0); } catch (UnsupportedOperationException e) { System.out.println("final unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-double-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("type unsupported\nvolatile unsupported\nfinal unsupported\n");
    }

    @Test
    void writesDoubleFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-set-double-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public double value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model model = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) field.setDouble(model, 7.25);
                    worker.join(); field.setDouble(model, 7.25); System.out.println(model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-double-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("7.25\n");
    }

    @Test
    void readsDoubleFieldsAndWidensNumericFields() throws Exception {
        final Path project = project("reflection-field-get-double");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    public byte small = -4; public short medium = -300; public char letter = 65535;
                    public int number = -70000; public long large = 5000000000L;
                    public float decimal = 1.5f; public double precise = -0.0;
                }
                public static void main(String[] args) throws Exception {
                    Model value = new Model();
                    System.out.println(Model.class.getDeclaredField("small").getDouble(value));
                    System.out.println(Model.class.getDeclaredField("medium").getDouble(value));
                    System.out.println(Model.class.getDeclaredField("letter").getDouble(value));
                    System.out.println(Model.class.getDeclaredField("number").getDouble(value));
                    System.out.println(Model.class.getDeclaredField("large").getDouble(value));
                    System.out.println(Model.class.getDeclaredField("decimal").getDouble(value));
                    System.out.println(Double.doubleToRawLongBits(Model.class.getDeclaredField("precise").getDouble(value)));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-double").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);
    }

    @Test
    void initializesStaticDoubleFieldBeforeReflectiveRead() throws Exception {
        final Path project = project("reflection-static-double-read");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static double value = 2.5; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value"); System.out.println("before");
                    System.out.println(field.getDouble(null)); System.out.println(field.getDouble(new Object()));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-double-read").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n2.5\n2.5\n");
    }

    @Test
    void checksDoubleFieldReadReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-get-double-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public double value; private double secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.getDouble(null); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.getDouble(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.getDouble(model); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-double-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void rejectsUnsupportedDoubleFieldReadsExplicitly() throws Exception {
        final Path project = project("reflection-field-get-double-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public boolean flag; public volatile double changing; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var flag = Model.class.getDeclaredField("flag");
                    var changing = Model.class.getDeclaredField("changing");
                    try { flag.getDouble(model); } catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                    try { changing.getDouble(model); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-double-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("type unsupported\nvolatile unsupported\n");
    }

    @Test
    void readsDoubleFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-get-double-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public double value = 7.25; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model model = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { if (field.getDouble(model) != 7.25) throw new AssertionError(); }
                    worker.join(); System.out.println(field.getDouble(model));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-double-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("7.25\n");
    }

    @Test
    void roundsWideLongValuesWhenReadingAsDouble() throws Exception {
        final Path project = project("reflection-field-get-double-rounding");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public long value = 9007199254740993L; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var field = Model.class.getDeclaredField("value");
                    System.out.println(Double.doubleToRawLongBits(field.getDouble(model)));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-double-rounding").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);
    }

    @Test
    void writesFloatFieldsAndWidensToDouble() throws Exception {
        final Path project = project("reflection-field-set-float");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public float value; public double wide; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var value = Model.class.getDeclaredField("value");
                    var wide = Model.class.getDeclaredField("wide");
                    value.setFloat(model, -0.0f); wide.setFloat(model, 1.5f);
                    System.out.println(Float.floatToRawIntBits(model.value)); System.out.println(model.wide);
                    value.setFloat(model, Float.intBitsToFloat(0x7fc00001));
                    System.out.println(Float.floatToRawIntBits(model.value));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-float").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-2147483648\n1.5\n2143289345\n");
    }


    @Test
    void checksFloatFieldWriteReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-set-float-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public float value; private float secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.setFloat(null, 1.0f); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.setFloat(wrong, 1.0f); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.setFloat(model, 1.0f); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-float-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void rejectsUnsupportedFloatFieldWritesExplicitly() throws Exception {
        final Path project = project("reflection-field-set-float-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int narrow; public volatile float changing; public final float fixed = 3.0f; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var narrow = Model.class.getDeclaredField("narrow");
                    var changing = Model.class.getDeclaredField("changing"); var fixed = Model.class.getDeclaredField("fixed");
                    try { narrow.setFloat(model, 4.0f); } catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                    try { changing.setFloat(model, 4.0f); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                    try { fixed.setFloat(model, 4.0f); } catch (UnsupportedOperationException e) { System.out.println("final unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-float-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("type unsupported\nvolatile unsupported\nfinal unsupported\n");
    }

    @Test
    void writesFloatFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-set-float-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public float value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model model = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) field.setFloat(model, 7.25f);
                    worker.join(); field.setFloat(model, 7.25f); System.out.println(model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-float-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("7.25\n");
    }

    @Test
    void initializesStaticFieldsBeforeWritingFloatValues() throws Exception {
        final Path project = project("reflection-static-float-write");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static float value; public static double wide; }
                public static void main(String[] args) throws Exception {
                    var value = Model.class.getDeclaredField("value"); var wide = Model.class.getDeclaredField("wide");
                    System.out.println("before"); value.setFloat(null, 2.5f); wide.setFloat(null, 3.25f);
                    System.out.println(Model.value); System.out.println(Model.wide);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-float-write").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n2.5\n3.25\n");
    }


    @Test
    void readsStaticFinalFloatingConstantsAndInitializesTheirClass() throws Exception {
        final Path project = project("reflection-static-final-floating");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public static final float FLOAT_VALUE = 3.25f;
                    public static final double DOUBLE_VALUE = -0.0;
                }
                public static void main(String[] args) throws Exception {
                    var first = Model.class.getDeclaredField("FLOAT_VALUE");
                    var second = Model.class.getDeclaredField("DOUBLE_VALUE");
                    System.out.println("before"); System.out.println(first.getDouble(null));
                    System.out.println(Double.doubleToRawLongBits(second.getDouble(null)));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-final-floating").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n3.25\n-9223372036854775808\n");
    }

    @Test
    void readsFloatFieldsAndWidensNumericFields() throws Exception {
        final Path project = project("reflection-field-get-float");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    public byte small = -4; public short medium = -300; public char letter = 65535;
                    public int number = 16777217; public long large = 5000000001L; public float value = -0.0f;
                }
                public static void main(String[] args) throws Exception {
                    Model value = new Model();
                    System.out.println(Float.floatToRawIntBits(Model.class.getDeclaredField("small").getFloat(value)));
                    System.out.println(Float.floatToRawIntBits(Model.class.getDeclaredField("medium").getFloat(value)));
                    System.out.println(Float.floatToRawIntBits(Model.class.getDeclaredField("letter").getFloat(value)));
                    System.out.println(Float.floatToRawIntBits(Model.class.getDeclaredField("number").getFloat(value)));
                    System.out.println(Float.floatToRawIntBits(Model.class.getDeclaredField("large").getFloat(value)));
                    System.out.println(Float.floatToRawIntBits(Model.class.getDeclaredField("value").getFloat(value)));
                    value.value = Float.intBitsToFloat(0x7fc00001);
                    System.out.println(Float.floatToRawIntBits(Model.class.getDeclaredField("value").getFloat(value)));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-float").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected);
    }


    @Test
    void initializesStaticFloatFieldBeforeReflectiveRead() throws Exception {
        final Path project = project("reflection-static-float-read");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static float value = 2.5f; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("value"); System.out.println("before");
                    System.out.println(field.getFloat(null)); System.out.println(field.getFloat(new Object()));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-float-read").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n2.5\n2.5\n");
    }

    @Test
    void checksFloatFieldReadReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-get-float-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public float value; private float secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.getFloat(null); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.getFloat(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.getFloat(model); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-float-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void rejectsUnsupportedFloatFieldReadsExplicitly() throws Exception {
        final Path project = project("reflection-field-get-float-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public boolean flag; public volatile float changing; public double narrow; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var flag = Model.class.getDeclaredField("flag");
                    var changing = Model.class.getDeclaredField("changing"); var narrow = Model.class.getDeclaredField("narrow");
                    try { flag.getFloat(model); } catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                    try { changing.getFloat(model); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                    try { narrow.getFloat(model); } catch (UnsupportedOperationException e) { System.out.println("narrow unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-float-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("type unsupported\nvolatile unsupported\nnarrow unsupported\n");
    }

    @Test
    void readsFloatFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-get-float-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public float value = 7.25f; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model model = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { if (field.getFloat(model) != 7.25f) throw new AssertionError(); }
                    worker.join(); System.out.println(field.getFloat(model));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-float-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("7.25\n");
    }

    @Test
    void readsStaticFinalFloatConstantAndInitializesItsClass() throws Exception {
        final Path project = project("reflection-static-final-float");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { static { System.out.println("initialized"); } public static final float VALUE = -0.0f; }
                public static void main(String[] args) throws Exception {
                    var field = Model.class.getDeclaredField("VALUE"); System.out.println("before");
                    System.out.println(Float.floatToRawIntBits(field.getFloat(null)));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-static-final-float").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n-2147483648\n");
    }


    @Test
    void readsBooleanFieldsWithoutInitializingTheirClassDuringLookup() throws Exception {
        final Path project = project("reflection-field-get-boolean");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public boolean value = true; public static boolean shared = false;
                    public static final boolean CONSTANT = true;
                }
                public static void main(String[] args) throws Exception {
                    var shared = Model.class.getDeclaredField("shared"); var constant = Model.class.getDeclaredField("CONSTANT");
                    System.out.println("before"); System.out.println(shared.getBoolean(null));
                    System.out.println(constant.getBoolean(null));
                    System.out.println(Model.class.getDeclaredField("value").getBoolean(new Model()));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-boolean").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\nfalse\ntrue\ntrue\n");
    }


    @Test
    void checksBooleanFieldReadReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-get-boolean-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public boolean value; private boolean secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.getBoolean(null); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.getBoolean(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.getBoolean(model); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-boolean-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void readsBooleanFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-get-boolean-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public boolean value = true; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model model = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) { if (field.getBoolean(model) != true) throw new AssertionError(); }
                    worker.join(); System.out.println(field.getBoolean(model));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-boolean-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("true\n");
    }

    @Test
    void rejectsUnsupportedBooleanFieldReadsExplicitly() throws Exception {
        final Path project = project("reflection-field-get-boolean-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int number; public volatile boolean changing; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var number = Model.class.getDeclaredField("number");
                    var changing = Model.class.getDeclaredField("changing");
                    try { number.getBoolean(model); } catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                    try { changing.getBoolean(model); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-boolean-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("type unsupported\nvolatile unsupported\n");
    }


    @Test
    void readsByteShortAndCharFieldsWithJavaWidening() throws Exception {
        final Path project = project("reflection-field-get-small");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public byte b = -128; public short s = -32768; public char c = 65535;
                    public static final byte STATIC_BYTE = -3; public static final short STATIC_SHORT = -4;
                    public static final char STATIC_CHAR = 65535;
                }
                public static void main(String[] args) throws Exception {
                    var b = Model.class.getDeclaredField("b"); var s = Model.class.getDeclaredField("s");
                    var c = Model.class.getDeclaredField("c"); System.out.println("before");
                    System.out.println(Model.class.getDeclaredField("STATIC_BYTE").getByte(null));
                    System.out.println(Model.class.getDeclaredField("STATIC_SHORT").getShort(null));
                    System.out.println((int) Model.class.getDeclaredField("STATIC_CHAR").getChar(null));
                    Model model = new Model(); System.out.println(b.getByte(model)); System.out.println(b.getShort(model));
                    System.out.println(s.getShort(model)); System.out.println((int) c.getChar(model));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-small").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\n-3\n-4\n65535\n-128\n-128\n-32768\n65535\n");
    }

    @Test
    void checksSmallFieldReadReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-get-small-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public byte b; public short s; public char c; private byte secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    var b = Model.class.getDeclaredField("b"); var s = Model.class.getDeclaredField("s");
                    var c = Model.class.getDeclaredField("c"); var secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { b.getByte(null); } catch (NullPointerException e) { System.out.println("null"); }
                    try { s.getShort(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong short"); }
                    try { c.getChar(wrong); } catch (IllegalArgumentException e) { System.out.println("wrong char"); }
                    try { secret.getByte(model); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-small-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong short\nwrong char\ndenied\n");
    }

    @Test
    void rejectsUnsupportedSmallFieldReadsExplicitly() throws Exception {
        final Path project = project("reflection-field-get-small-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public byte b; public short s; public int value; public volatile char changing; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var b = Model.class.getDeclaredField("b");
                    var s = Model.class.getDeclaredField("s"); var value = Model.class.getDeclaredField("value");
                    var changing = Model.class.getDeclaredField("changing");
                    try { s.getByte(model); } catch (UnsupportedOperationException e) { System.out.println("byte unsupported"); }
                    try { value.getShort(model); } catch (UnsupportedOperationException e) { System.out.println("short unsupported"); }
                    try { b.getChar(model); } catch (UnsupportedOperationException e) { System.out.println("char unsupported"); }
                    try { changing.getChar(model); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-small-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("byte unsupported\nshort unsupported\nchar unsupported\nvolatile unsupported\n");
    }

    @Test
    void readsSmallFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-get-small-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public byte b = -7; public short s = -300; public char c = 65535; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field b = Model.class.getDeclaredField("b"), s = Model.class.getDeclaredField("s"), c = Model.class.getDeclaredField("c");
                    Model model = new Model(); Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) {
                        if (b.getByte(model) != -7 || s.getShort(model) != -300 || c.getChar(model) != 65535) throw new AssertionError();
                    }
                    worker.join(); System.out.println(b.getByte(model)); System.out.println(s.getShort(model)); System.out.println((int) c.getChar(model));
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-get-small-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("-7\n-300\n65535\n");
    }

    @Test
    void writesBooleanFieldsAndInitializesStaticOwners() throws Exception {
        final Path project = project("reflection-field-set-boolean");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model {
                    static { System.out.println("initialized"); }
                    public boolean value = true; public static boolean shared = false;
                }
                public static void main(String[] args) throws Exception {
                    var shared = Model.class.getDeclaredField("shared"); System.out.println("before");
                    shared.setBoolean(null, true); System.out.println(Model.shared);
                    Model model = new Model(); var value = Model.class.getDeclaredField("value");
                    value.setBoolean(model, false); System.out.println(model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-boolean").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("before\ninitialized\ntrue\nfalse\n");
    }


    @Test
    void checksBooleanFieldWriteReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-set-boolean-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public boolean value; private boolean secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.setBoolean(null, true); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.setBoolean(wrong, true); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.setBoolean(model, true); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-boolean-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void writesBooleanFieldsDuringConcurrentGc() throws Exception {
        final Path project = project("reflection-field-set-boolean-gc");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import java.lang.reflect.Field;
            import java.util.concurrent.atomic.AtomicInteger;
            public final class Main {
                static final AtomicInteger signal = new AtomicInteger(), finished = new AtomicInteger();
                public static final class Model { public boolean value; }
                static final class Worker implements Runnable {
                    public void run() {
                        while (signal.get() == 0) Thread.yield();
                        for (int i = 0; i < 1000; i++) { byte[] value = new byte[64]; value[0] = 1; }
                        finished.set(1);
                    }
                }
                public static void main(String[] args) throws Exception {
                    Field field = Model.class.getDeclaredField("value"); Model model = new Model();
                    Thread worker = new Thread(new Worker()); worker.start(); signal.set(1);
                    while (finished.get() == 0) field.setBoolean(model, true);
                    worker.join(); field.setBoolean(model, true); System.out.println(model.value);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString(), "--release");
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-boolean-gc").toString()),
            Duration.ofSeconds(60), Map.of("JAVAN_GC_SAFEPOINT_INTERVAL", "1", "JAVAN_GC_STRESS", "1"));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("true\n");
    }

    @Test
    void rejectsUnsupportedBooleanFieldWritesExplicitly() throws Exception {
        final Path project = project("reflection-field-set-boolean-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public int number; public volatile boolean changing; public final boolean fixed = true; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var number = Model.class.getDeclaredField("number");
                    var changing = Model.class.getDeclaredField("changing"); var fixed = Model.class.getDeclaredField("fixed");
                    try { number.setBoolean(model, true); } catch (UnsupportedOperationException e) { System.out.println("type unsupported"); }
                    try { changing.setBoolean(model, true); } catch (UnsupportedOperationException e) { System.out.println("volatile unsupported"); }
                    try { fixed.setBoolean(model, false); } catch (UnsupportedOperationException e) { System.out.println("final unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-boolean-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("type unsupported\nvolatile unsupported\nfinal unsupported\n");
    }

    @Test
    void writesByteFieldsWithWideningAndInitializesStaticOwners() throws Exception {
        final Path project = project("reflection-field-set-byte");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class StaticModel {
                    static { System.out.println("initialized"); }
                    public static byte value = 7;
                }
                public static final class Model {
                    public byte small; public short medium; public int number;
                    public long large; public float single; public double wide;
                }
                public static void main(String[] args) throws Exception {
                    var shared = StaticModel.class.getDeclaredField("value");
                    System.out.println("before"); shared.setByte(null, (byte) -128);
                    System.out.println(StaticModel.value);
                    Model model = new Model();
                    Model.class.getDeclaredField("small").setByte(model, (byte) -128);
                    Model.class.getDeclaredField("medium").setByte(model, (byte) -128);
                    Model.class.getDeclaredField("number").setByte(model, (byte) -128);
                    Model.class.getDeclaredField("large").setByte(model, (byte) -128);
                    Model.class.getDeclaredField("single").setByte(model, (byte) -128);
                    Model.class.getDeclaredField("wide").setByte(model, (byte) -128);
                    System.out.println(model.small); System.out.println(model.medium);
                    System.out.println(model.number); System.out.println(model.large);
                    System.out.println(model.single); System.out.println(model.wide);
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-byte").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected)
            .isEqualTo("before\ninitialized\n-128\n-128\n-128\n-128\n-128\n-128.0\n-128.0\n");
    }

    @Test
    void checksByteFieldWriteReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-set-byte-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public byte value; private byte secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.setByte(null, (byte) 1); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.setByte(wrong, (byte) 1); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.setByte(model, (byte) 1); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-byte-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void rejectsIncompatibleByteFieldTypesLikeJvm() throws Exception {
        final Path project = project("reflection-field-set-byte-incompatible");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public char letter; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var letter = Model.class.getDeclaredField("letter");
                    try { letter.setByte(model, (byte) 65); }
                    catch (IllegalArgumentException expected) { System.out.println("incompatible"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-byte-incompatible").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("incompatible\n");
    }

    @Test
    void initializesIncompatibleStaticSmallIntegralTargetsBeforeTypeFailure() throws Exception {
        for (final String accessor : List.of("Byte", "Short", "Char")) {
            final String primitive;
            if (accessor.equals("Byte")) primitive = "byte";
            else if (accessor.equals("Short")) primitive = "short";
            else primitive = "char";
            final Path project = project("reflection-static-set-" + primitive + "-incompatible-initializer-failure");
            writeJava(project, "com.acme.Main", """
                package com.acme;
                public final class Main {
                    public static final class Model {
                        public static String value = fail();
                        static String fail() { throw new IllegalStateException(); }
                    }
                    public static void main(String[] args) throws Exception {
                        var value = Model.class.getDeclaredField("value");
                        try { value.set$ACCESSOR$(null, ($PRIMITIVE$) 1); }
                        catch (ExceptionInInitializerError expected) { System.out.println("first"); }
                        try { value.set$ACCESSOR$(null, ($PRIMITIVE$) 1); }
                        catch (NoClassDefFoundError expected) { System.out.println("second"); }
                    }
                }
                """.replace("$ACCESSOR$", accessor).replace("$PRIMITIVE$", primitive));
            final String expected = runJvm(project, "com.acme.Main");
            final CliRun build = run(tempDir, "build", project.toString());
            assertThat(build.exitCode()).as(build.stderr()).isZero();
            final ProcessResult result = process(project,
                List.of(project.resolve(".javan/bin/reflection-static-set-" + primitive
                    + "-incompatible-initializer-failure").toString()));
            assertThat(result.exitCode()).as(result.stderr()).isZero();
            assertThat(result.stdout()).isEqualTo(expected).isEqualTo("first\nsecond\n");
        }
    }

    @Test
    void rejectsUnsupportedByteFieldWritesExplicitly() throws Exception {
        final Path project = project("reflection-field-set-byte-unsupported");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class Model { public volatile byte changing; public final byte fixed = 1; }
                public static void main(String[] args) throws Exception {
                    Model model = new Model(); var changing = Model.class.getDeclaredField("changing");
                    var fixed = Model.class.getDeclaredField("fixed");
                    try { changing.setByte(model, (byte) 2); }
                    catch (UnsupportedOperationException expected) { System.out.println("volatile unsupported"); }
                    try { fixed.setByte(model, (byte) 2); }
                    catch (UnsupportedOperationException expected) { System.out.println("final unsupported"); }
                }
            }
            """);
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-byte-unsupported").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo("volatile unsupported\nfinal unsupported\n");
    }

    @Test
    void writesShortFieldsWithWideningAndRejectsNarrowingLikeJvm() throws Exception {
        final Path project = project("reflection-field-set-short");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class StaticModel {
                    static { System.out.println("initialized"); }
                    public static short value = 7;
                }
                public static final class Model {
                    public short small; public int number; public long large;
                    public float single; public double wide; public byte narrow; public char letter;
                }
                public static void main(String[] args) throws Exception {
                    var shared = StaticModel.class.getDeclaredField("value");
                    System.out.println("before"); shared.setShort(null, (short) -32768);
                    System.out.println(StaticModel.value);
                    Model model = new Model();
                    Model.class.getDeclaredField("small").setShort(model, (short) -32768);
                    Model.class.getDeclaredField("number").setShort(model, (short) -32768);
                    Model.class.getDeclaredField("large").setShort(model, (short) -32768);
                    Model.class.getDeclaredField("single").setShort(model, (short) -32768);
                    Model.class.getDeclaredField("wide").setShort(model, (short) -32768);
                    System.out.println(model.small); System.out.println(model.number);
                    System.out.println(model.large); System.out.println(model.single); System.out.println(model.wide);
                    try { Model.class.getDeclaredField("narrow").setShort(model, (short) 1); }
                    catch (IllegalArgumentException expected) { System.out.println("byte rejected"); }
                    try { Model.class.getDeclaredField("letter").setShort(model, (short) 1); }
                    catch (IllegalArgumentException expected) { System.out.println("char rejected"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-short").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo(
            "before\ninitialized\n-32768\n-32768\n-32768\n-32768\n-32768.0\n-32768.0\nbyte rejected\nchar rejected\n");
    }

    @Test
    void checksShortFieldWriteReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-set-short-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public short value; private short secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.setShort(null, (short) 1); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.setShort(wrong, (short) 1); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.setShort(model, (short) 1); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-short-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }

    @Test
    void writesCharFieldsUnsignedAndRejectsIncompatibleTypesLikeJvm() throws Exception {
        final Path project = project("reflection-field-set-char");
        writeJava(project, "com.acme.Main", """
            package com.acme;
            public final class Main {
                public static final class StaticModel {
                    static { System.out.println("initialized"); }
                    public static char value = 7;
                }
                public static final class Model {
                    public char character; public int number; public long large;
                    public float single; public double wide; public byte narrowByte;
                    public short narrowShort; public boolean flag; public String reference;
                }
                public static void main(String[] args) throws Exception {
                    var shared = StaticModel.class.getDeclaredField("value");
                    System.out.println("before"); shared.setChar(null, (char) 65535);
                    System.out.println((int) StaticModel.value);
                    Model model = new Model();
                    Model.class.getDeclaredField("character").setChar(model, (char) 65535);
                    Model.class.getDeclaredField("number").setChar(model, (char) 65535);
                    Model.class.getDeclaredField("large").setChar(model, (char) 65535);
                    Model.class.getDeclaredField("single").setChar(model, (char) 65535);
                    Model.class.getDeclaredField("wide").setChar(model, (char) 65535);
                    System.out.println((int) model.character); System.out.println(model.number);
                    System.out.println(model.large); System.out.println(model.single); System.out.println(model.wide);
                    try { Model.class.getDeclaredField("narrowByte").setChar(model, (char) 1); }
                    catch (IllegalArgumentException expected) { System.out.println("byte rejected"); }
                    try { Model.class.getDeclaredField("narrowShort").setChar(model, (char) 1); }
                    catch (IllegalArgumentException expected) { System.out.println("short rejected"); }
                    try { Model.class.getDeclaredField("flag").setChar(model, (char) 1); }
                    catch (IllegalArgumentException expected) { System.out.println("boolean rejected"); }
                    try { Model.class.getDeclaredField("reference").setChar(model, (char) 1); }
                    catch (IllegalArgumentException expected) { System.out.println("reference rejected"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-char").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo(
            "before\ninitialized\n65535\n65535\n65535\n65535\n65535.0\n65535.0\n"
                + "byte rejected\nshort rejected\nboolean rejected\nreference rejected\n");
    }

    @Test
    void checksCharFieldWriteReceiverAndAccess() throws Exception {
        final Path project = project("reflection-field-set-char-access");
        writeJava(project, "com.other.Model", """
            package com.other;
            public class Model { public char value; private char secret; }
            """);
        writeJava(project, "com.acme.Main", """
            package com.acme;
            import com.other.Model;
            import java.lang.reflect.Field;
            public final class Main {
                public static void main(String[] args) throws Exception {
                    Field value = Model.class.getDeclaredField("value"), secret = Model.class.getDeclaredField("secret");
                    Object wrong = new Object(); Model model = new Model();
                    try { value.setChar(null, (char) 1); } catch (NullPointerException e) { System.out.println("null"); }
                    try { value.setChar(wrong, (char) 1); } catch (IllegalArgumentException e) { System.out.println("wrong"); }
                    try { secret.setChar(model, (char) 1); } catch (IllegalAccessException e) { System.out.println("denied"); }
                }
            }
            """);
        final String expected = runJvm(project, "com.acme.Main");
        final CliRun build = run(tempDir, "build", project.toString());
        assertThat(build.exitCode()).as(build.stderr()).isZero();
        final ProcessResult result = process(project, List.of(project.resolve(".javan/bin/reflection-field-set-char-access").toString()));
        assertThat(result.exitCode()).as(result.stderr()).isZero();
        assertThat(result.stdout()).isEqualTo(expected).isEqualTo("null\nwrong\ndenied\n");
    }


}
