package javan.compat;

import javan.util.Files2;
import javan.util.Json;
import javan.util.Strings2;
import javan.verify.Diagnostic;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes deterministic compatibility reports.
 */
public final class CompatibilityReports {
    static final List<Path> MATRIX_STATUS_FILES = List.of(
        Path.of("doc/status/support-matrix.md"),
        Path.of("doc/status/support-matrix.json")
    );
    static final Path JDK_STATUS_FILE = Path.of("doc/status/jdk-compatibility.md");
    static final List<Path> STATUS_FILES = List.of(
        MATRIX_STATUS_FILES.get(0),
        MATRIX_STATUS_FILES.get(1),
        JDK_STATUS_FILE
    );

    /**
     * Writes all compatibility reports.
     *
     * @param root project root
     * @param outputDirectory javan output directory
     * @param projectClasses project/dependency metadata
     * @param jdkClasses current JDK metadata
     * @param diagnostics static profile diagnostics
     * @return generated result
     * @throws IOException when writing fails
     */
    public CompatibilityResult write(
        final Path root,
        final Path outputDirectory,
        final List<ClassMetadata> projectClasses,
        final List<ClassMetadata> jdkClasses,
        final List<Diagnostic> diagnostics
    ) throws IOException {
        final String javaVersion = System.getProperty("java.version");
        final int feature = javaFeature(javaVersion);
        final String jdkName = jdkName(feature);
        final List<Path> files = new ArrayList<>();
        final Path reports = outputDirectory.resolve("reports");
        final Path jdkInventory = outputDirectory.resolve("jdk-inventory").resolve(suffixedJsonName(jdkName));
        final Path bytecodePatterns = outputDirectory.resolve("bytecode-patterns").resolve(suffixedJsonName(jdkName));

        files.add(Files2.writeString(reports.resolve(inventoryReportName(jdkName)), jdkInventoryJson(javaVersion, feature, jdkClasses)));
        files.add(Files2.writeString(jdkInventory, jdkInventoryJson(javaVersion, feature, jdkClasses)));
        files.add(Files2.writeString(reports.resolve(bytecodePatternReportName(jdkName)), bytecodePatternsJson(javaVersion, feature, root, projectClasses)));
        files.add(Files2.writeString(bytecodePatterns, bytecodePatternsJson(javaVersion, feature, root, projectClasses)));
        files.add(Files2.writeString(reports.resolve("compatibility-summary.json"), summaryJson(javaVersion, feature, projectClasses, jdkClasses, diagnostics)));
        files.add(Files2.writeString(reports.resolve("compatibility-summary.md"), summaryMarkdown(javaVersion, feature, projectClasses, jdkClasses, diagnostics)));
        files.add(Files2.writeString(root.resolve(MATRIX_STATUS_FILES.get(1)), supportMatrixJson(feature)));
        files.add(Files2.writeString(root.resolve(MATRIX_STATUS_FILES.get(0)), supportMatrixMarkdown(feature)));
        files.add(Files2.writeString(root.resolve(JDK_STATUS_FILE), jdkCompatibilityMarkdown(javaVersion, feature, projectClasses, jdkClasses, diagnostics)));
        return new CompatibilityResult(
            outputDirectory,
            javaVersion,
            feature,
            List.copyOf(projectClasses),
            List.copyOf(jdkClasses),
            List.copyOf(diagnostics),
            List.copyOf(files)
        );
    }

    static int javaFeature(final String version) {
        if (Strings2.isBlank(version)) {
            return 0;
        }
        int start = 0;
        if (version.length() > 2 && version.charAt(0) == '1' && version.charAt(1) == '.') {
            start = 2;
        }
        int result = 0;
        for (int index = start; index < version.length(); index++) {
            final char ch = version.charAt(index);
            if (ch < '0' || ch > '9') {
                break;
            }
            final int digit = ch - '0';
            if (result > (Integer.MAX_VALUE - digit) / 10) {
                return 0;
            }
            result = (result * 10) + digit;
        }
        return result;
    }

    private static String summaryJson(
        final String javaVersion,
        final int feature,
        final List<ClassMetadata> projectClasses,
        final List<ClassMetadata> jdkClasses,
        final List<Diagnostic> diagnostics
    ) {
        final List<InstructionMetadata> instructions = projectInstructions(projectClasses);
        final long unknown = countInstructionsWithStatus(instructions, BytecodeSupport.Status.UNKNOWN_FATAL);
        final long rejected = countInstructionsWithStatus(instructions, BytecodeSupport.Status.RECOGNIZED_REJECTED);
        final long errors = countDiagnosticErrors(diagnostics);
        final boolean pass = unknown == 0 && errors == 0;
        final InventoryTotals jdkTotals = inventoryTotals(jdkClasses);
        final JdkCallableSupportTotals callableSupport = jdkCallableSupportTotals(jdkClasses);
        final List<SupportRow> rows = supportRows();
        final FlowQualifiedRejectedTotals flowQualifiedRejected = flowQualifiedRejectedTotals(diagnostics);
        final int passRows = countSupportRows(rows, "pass");
        final int scopedRows = countSupportRows(rows, "scoped");
        final int targetRows = countSupportRows(rows, "target");
        final int rejectedRows = countSupportRows(rows, "rejected");
        final int accountedRows = passRows + rejectedRows;
        final int unaccountedRows = rows.size() - accountedRows;
        final StringBuilder json = new StringBuilder();
        json.append("{\n")
            .append("  \"status\": ").append(Json.string(pass ? "pass" : "fail")).append(",\n")
            .append("  \"javaVersion\": ").append(Json.string(javaVersion)).append(",\n")
            .append("  \"javaFeatureVersion\": ").append(feature).append(",\n")
            .append("  \"projectClasses\": ").append(projectClasses.size()).append(",\n")
            .append("  \"jdkClasses\": ").append(jdkClasses.size()).append(",\n")
            .append("  \"jdkInventory\": {\"classes\": ").append(jdkTotals.classes())
            .append(", \"fields\": ").append(jdkTotals.fields())
            .append(", \"constructors\": ").append(jdkTotals.constructors())
            .append(", \"methods\": ").append(jdkTotals.methods()).append("},\n")
            .append("  \"exactSupportedJdkCallables\": {\"classes\": ").append(callableSupport.classesWithSupportedCallables())
            .append(", \"constructors\": ").append(callableSupport.supportedConstructors())
            .append(", \"methods\": ").append(callableSupport.supportedMethods())
            .append(", \"callables\": ").append(callableSupport.supportedCallables())
            .append(", \"totalCallables\": ").append(callableSupport.totalCallables())
            .append(", \"leftCallables\": ").append(callableSupport.leftCallables())
            .append(", \"coveragePercent\": ").append(Json.string(coveragePercentText(callableSupport.supportedCallables(), callableSupport.totalCallables())))
            .append("},\n")
            .append("  \"exactJdkCallableAccounting\": {\"supportedCallables\": ").append(callableSupport.supportedCallables())
            .append(", \"explicitRejectedCallables\": ").append(callableSupport.explicitRejectedCallables())
            .append(", \"doneCallables\": ").append(callableSupport.doneCallables())
            .append(", \"unknownCallables\": ").append(callableSupport.unknownCallables())
            .append(", \"totalCallables\": ").append(callableSupport.totalCallables())
            .append(", \"donePercent\": ").append(Json.string(coveragePercentText(callableSupport.doneCallables(), callableSupport.totalCallables())))
            .append("},\n")
            .append("  \"flowQualifiedRejectedJdkCalls\": {\"reachableCurrentThreadLifecycle\": ").append(flowQualifiedRejected.reachableCurrentThreadLifecycle())
            .append(", \"unreachableCurrentThreadLifecycle\": ").append(flowQualifiedRejected.unreachableCurrentThreadLifecycle())
            .append(", \"reachableThreadBuilderReceiverShape\": ").append(flowQualifiedRejected.reachableThreadBuilderReceiverShape())
            .append(", \"unreachableThreadBuilderReceiverShape\": ").append(flowQualifiedRejected.unreachableThreadBuilderReceiverShape())
            .append(", \"reachableVirtualThreadFactoryShape\": ").append(flowQualifiedRejected.reachableVirtualThreadFactoryShape())
            .append(", \"unreachableVirtualThreadFactoryShape\": ").append(flowQualifiedRejected.unreachableVirtualThreadFactoryShape())
            .append(", \"reachableExecutorReceiverShape\": ").append(flowQualifiedRejected.reachableExecutorReceiverShape())
            .append(", \"unreachableExecutorReceiverShape\": ").append(flowQualifiedRejected.unreachableExecutorReceiverShape())
            .append(", \"total\": ").append(flowQualifiedRejected.total())
            .append("},\n")
            .append("  \"jdkCoverageAccounting\": {\"implemented\": true, \"complete\": false, \"scope\": ")
            .append(Json.string("exact-member-baseline-plus-flow-qualified-diagnostics"))
            .append(", \"note\": ")
            .append(Json.string("inventory is generated; exact supported callable-member accounting is implemented; explicit rejected callable-member accounting is still incomplete; flow-qualified rejected JDK call shapes are tracked separately from the exact member denominator; unknown callables currently include every callable that is not yet counted as supported or explicitly rejected")).append("},\n")
            .append("  \"supportRows\": ").append(rows.size()).append(",\n")
            .append("  \"passRows\": ").append(passRows).append(",\n")
            .append("  \"scopedRows\": ").append(scopedRows).append(",\n")
            .append("  \"targetRows\": ").append(targetRows).append(",\n")
            .append("  \"rejectedRows\": ").append(rejectedRows).append(",\n")
            .append("  \"accountedRows\": ").append(accountedRows).append(",\n")
            .append("  \"unaccountedRows\": ").append(unaccountedRows).append(",\n")
            .append("  \"diagnosticErrors\": ").append(errors).append(",\n")
            .append("  \"recognizedRejectedOpcodeUses\": ").append(rejected).append(",\n")
            .append("  \"unknownFatalOpcodeUses\": ").append(unknown).append(",\n")
            .append("  \"classFileMajorVersions\": ").append(Json.intList(majorVersions(projectClasses))).append(",\n")
            .append("  \"constantPoolTags\": ").append(Json.intList(constantPoolTags(projectClasses))).append(",\n")
            .append("  \"attributes\": ").append(Json.stringList(attributes(projectClasses))).append("\n")
            .append("}\n");
        return json.toString();
    }

    private static String summaryMarkdown(
        final String javaVersion,
        final int feature,
        final List<ClassMetadata> projectClasses,
        final List<ClassMetadata> jdkClasses,
        final List<Diagnostic> diagnostics
    ) {
        final List<InstructionMetadata> instructions = projectInstructions(projectClasses);
        final long errors = countDiagnosticErrors(diagnostics);
        final long unknown = countInstructionsWithStatus(instructions, BytecodeSupport.Status.UNKNOWN_FATAL);
        final long rejected = countInstructionsWithStatus(instructions, BytecodeSupport.Status.RECOGNIZED_REJECTED);
        final String status = errors == 0 && unknown == 0 ? "pass" : "fail";
        final InventoryTotals jdkTotals = inventoryTotals(jdkClasses);
        final JdkCallableSupportTotals callableSupport = jdkCallableSupportTotals(jdkClasses);
        final List<SupportRow> rows = supportRows();
        final FlowQualifiedRejectedTotals flowQualifiedRejected = flowQualifiedRejectedTotals(diagnostics);
        final int passRows = countSupportRows(rows, "pass");
        final int scopedRows = countSupportRows(rows, "scoped");
        final int targetRows = countSupportRows(rows, "target");
        final int rejectedRows = countSupportRows(rows, "rejected");
        final int accountedRows = passRows + rejectedRows;
        final int unaccountedRows = rows.size() - accountedRows;
        final StringBuilder markdown = new StringBuilder();
        markdown.append("# Compatibility Summary\n\n")
            .append("- status: `").append(status).append("`\n")
            .append("- java: `").append(javaVersion).append("`\n")
            .append("- jdk: `JDK").append(feature).append("`\n")
            .append("- project classes: `").append(projectClasses.size()).append("`\n")
            .append("- JDK inventory classes: `").append(jdkClasses.size()).append("`\n")
            .append("- JDK inventory fields: `").append(jdkTotals.fields()).append("`\n")
            .append("- JDK inventory constructors: `").append(jdkTotals.constructors()).append("`\n")
            .append("- JDK inventory methods: `").append(jdkTotals.methods()).append("`\n")
            .append("- exact supported JDK callable classes: `").append(callableSupport.classesWithSupportedCallables()).append("`\n")
            .append("- exact supported JDK constructors: `").append(callableSupport.supportedConstructors()).append("`\n")
            .append("- exact supported JDK methods: `").append(callableSupport.supportedMethods()).append("`\n")
            .append("- exact supported JDK callables: `").append(callableSupport.supportedCallables())
            .append(" / ").append(callableSupport.totalCallables()).append("` (`")
            .append(coveragePercentDisplay(callableSupport.supportedCallables(), callableSupport.totalCallables())).append("`)\n")
            .append("- exact explicit rejected JDK callables: `").append(callableSupport.explicitRejectedCallables()).append("`\n")
            .append("- exact done JDK callables: `").append(callableSupport.doneCallables())
            .append(" / ").append(callableSupport.totalCallables()).append("` (`")
            .append(coveragePercentDisplay(callableSupport.doneCallables(), callableSupport.totalCallables())).append("`)\n")
            .append("- exact unknown JDK callables: `").append(callableSupport.unknownCallables()).append("`\n")
            .append("- exact supported JDK callables left: `").append(callableSupport.leftCallables()).append("`\n")
            .append("- flow-qualified reachable current-thread lifecycle rejects: `").append(flowQualifiedRejected.reachableCurrentThreadLifecycle()).append("`\n")
            .append("- flow-qualified unreachable current-thread lifecycle rejects: `").append(flowQualifiedRejected.unreachableCurrentThreadLifecycle()).append("`\n")
            .append("- flow-qualified reachable thread-builder receiver-shape rejects: `").append(flowQualifiedRejected.reachableThreadBuilderReceiverShape()).append("`\n")
            .append("- flow-qualified unreachable thread-builder receiver-shape rejects: `").append(flowQualifiedRejected.unreachableThreadBuilderReceiverShape()).append("`\n")
            .append("- flow-qualified reachable virtual-thread factory-shape rejects: `").append(flowQualifiedRejected.reachableVirtualThreadFactoryShape()).append("`\n")
            .append("- flow-qualified unreachable virtual-thread factory-shape rejects: `").append(flowQualifiedRejected.unreachableVirtualThreadFactoryShape()).append("`\n")
            .append("- flow-qualified reachable executor receiver-shape rejects: `").append(flowQualifiedRejected.reachableExecutorReceiverShape()).append("`\n")
            .append("- flow-qualified unreachable executor receiver-shape rejects: `").append(flowQualifiedRejected.unreachableExecutorReceiverShape()).append("`\n")
            .append("- flow-qualified rejected JDK call shapes total: `").append(flowQualifiedRejected.total()).append("`\n")
            .append("- JDK coverage accounting: `partial (exact member baseline + flow-qualified diagnostics)`\n")
            .append("- support rows: `").append(rows.size()).append("`\n")
            .append("- pass rows: `").append(passRows).append("`\n")
            .append("- scoped rows: `").append(scopedRows).append("`\n")
            .append("- target rows: `").append(targetRows).append("`\n")
            .append("- rejected rows: `").append(rejectedRows).append("`\n")
            .append("- accounted rows: `").append(accountedRows).append("`\n")
            .append("- unaccounted rows: `").append(unaccountedRows).append("`\n")
            .append("- diagnostic errors: `").append(errors).append("`\n")
            .append("- recognized rejected opcode uses: `").append(rejected).append("`\n")
            .append("- unknown fatal opcode uses: `").append(unknown).append("`\n\n")
            .append("Inventory counts say what exists in the scanned JDK. They do not claim native support.\n")
            .append("Unknown bytecode is fatal. Recognized rejected bytecode must be added to the native profile or remain explicitly unsupported.\n");
        return markdown.toString();
    }

    private static String bytecodePatternsJson(
        final String javaVersion,
        final int feature,
        final Path root,
        final List<ClassMetadata> classes
    ) {
        final List<InstructionMetadata> instructions = projectInstructions(classes);
        final List<OpcodeCount> opcodeCounts = opcodeCounts(instructions);
        final StringBuilder json = new StringBuilder();
        json.append("{\n")
            .append("  \"javaVersion\": ").append(Json.string(javaVersion)).append(",\n")
            .append("  \"javaFeatureVersion\": ").append(feature).append(",\n")
            .append("  \"root\": ").append(Json.string(root.toString())).append(",\n")
            .append("  \"classFileMajorVersions\": ").append(Json.intList(majorVersions(classes))).append(",\n")
            .append("  \"opcodes\": ").append(opcodeCountsJson(opcodeCounts)).append(",\n")
            .append("  \"constantPoolTags\": ").append(Json.intList(constantPoolTags(classes))).append(",\n")
            .append("  \"attributes\": ").append(Json.stringList(attributes(classes))).append(",\n")
            .append("  \"bootstrapMethodPatterns\": ").append(Json.stringList(bootstrapMethodPatterns(classes))).append(",\n")
            .append("  \"syntheticMethods\": ").append(Json.stringList(syntheticMethods(classes))).append(",\n")
            .append("  \"previewClasses\": ").append(Json.stringList(previewClasses(classes))).append("\n")
            .append("}\n");
        return json.toString();
    }

    private static String opcodeCountsJson(final List<OpcodeCount> opcodeCounts) {
        final StringBuilder json = new StringBuilder("[");
        for (int index = 0; index < opcodeCounts.size(); index++) {
            if (index > 0) {
                json.append(", ");
            }
            final OpcodeCount entry = opcodeCounts.get(index);
            final int opcode = entry.opcode();
            json.append("{\"opcode\": ").append(opcode)
                .append(", \"mnemonic\": ").append(Json.string(BytecodeSupport.mnemonic(opcode)))
                .append(", \"support\": ").append(Json.string(BytecodeSupport.classify(opcode).name()))
                .append(", \"count\": ").append(entry.count())
                .append("}");
        }
        json.append(']');
        return json.toString();
    }

    private static String jdkInventoryJson(final String javaVersion, final int feature, final List<ClassMetadata> classes) {
        final List<ModuleGroup> byModule = moduleGroups(classes);
        final InventoryTotals totals = inventoryTotals(classes);
        final StringBuilder json = new StringBuilder();
        json.append("{\n")
            .append("  \"javaVersion\": ").append(Json.string(javaVersion)).append(",\n")
            .append("  \"javaFeatureVersion\": ").append(feature).append(",\n")
            .append("  \"classFileMajorVersions\": ").append(Json.intList(majorVersions(classes))).append(",\n")
            .append("  \"totals\": {\"modules\": ").append(byModule.size())
            .append(", \"classes\": ").append(totals.classes())
            .append(", \"fields\": ").append(totals.fields())
            .append(", \"constructors\": ").append(totals.constructors())
            .append(", \"methods\": ").append(totals.methods()).append("},\n")
            .append("  \"modules\": [\n");
        for (int index = 0; index < byModule.size(); index++) {
            if (index > 0) {
                json.append(",\n");
            }
            final ModuleGroup entry = byModule.get(index);
            json.append(moduleJson(entry.moduleName(), entry.classes()));
        }
        json.append("\n  ]\n}\n");
        return json.toString();
    }

    private static String moduleJson(final String moduleName, final List<ClassMetadata> classes) {
        final List<ClassMetadata> sortedClasses = sortedClasses(classes);
        final List<String> packages = packages(sortedClasses);
        final StringBuilder json = new StringBuilder();
        json.append("    {\n")
            .append("      \"name\": ").append(Json.string(moduleName)).append(",\n")
            .append("      \"packages\": ").append(Json.stringList(packages)).append(",\n")
            .append("      \"classes\": [\n");
        for (int index = 0; index < sortedClasses.size(); index++) {
            if (index > 0) {
                json.append(",\n");
            }
            json.append(classJson(sortedClasses.get(index)));
        }
        json.append("\n      ]\n")
            .append("    }");
        return json.toString();
    }

    private static String classJson(final ClassMetadata metadata) {
        return new StringBuilder()
            .append("        {\"name\": ").append(Json.string(metadata.name()))
            .append(", \"major\": ").append(metadata.majorVersion())
            .append(", \"flags\": ").append(metadata.accessFlags())
            .append(", \"preview\": ").append(metadata.preview())
            .append(", \"deprecated\": ").append(metadata.deprecated())
            .append(", \"fields\": ").append(membersJson(metadata.fields()))
            .append(", \"constructors\": ").append(membersJson(metadata.constructors()))
            .append(", \"methods\": ").append(membersJson(metadata.methods()))
            .append("}")
            .toString();
    }

    private static String membersJson(final List<MemberMetadata> members) {
        final List<MemberMetadata> sortedMembers = sortedMembers(members);
        final StringBuilder json = new StringBuilder("[");
        for (int index = 0; index < sortedMembers.size(); index++) {
            if (index > 0) {
                json.append(", ");
            }
            final MemberMetadata member = sortedMembers.get(index);
            json.append("{\"name\": ").append(Json.string(member.name()))
                .append(", \"descriptor\": ").append(Json.string(member.descriptor()))
                .append(", \"flags\": ").append(member.accessFlags())
                .append(", \"deprecated\": ").append(member.deprecated())
                .append(", \"synthetic\": ").append(member.synthetic())
                .append("}");
        }
        json.append(']');
        return json.toString();
    }

    private static String supportMatrixJson(final int feature) {
        final List<SupportRow> rows = supportRows();
        final StringBuilder json = new StringBuilder();
        json.append("{\n")
            .append("  \"generatedForJdk\": ").append(feature).append(",\n")
            .append("  \"statusLegend\": {\n")
            .append("    \"pass\": \"implemented and tested for the named scenario\",\n")
            .append("    \"scoped\": \"supported subset with explicit rejection for unsupported shapes\",\n")
            .append("    \"target\": \"planned and not claimed as supported\",\n")
            .append("    \"rejected\": \"rejected by design for native output\"\n")
            .append("  },\n")
            .append("  \"jdkCoverageAccounting\": {\n")
            .append("    \"implemented\": false,\n")
            .append("    \"rule\": ")
            .append(Json.string("a broad JDK-compatibility release requires zero unknown leftovers; the first native release is scenario-bounded and requires declared reachable behavior to be supported or rejected"))
            .append("\n")
            .append("  },\n")
            .append("  \"counts\": {\n")
            .append("    \"rows\": ").append(rows.size()).append(",\n")
            .append("    \"pass\": ").append(countSupportRows(rows, "pass")).append(",\n")
            .append("    \"scoped\": ").append(countSupportRows(rows, "scoped")).append(",\n")
            .append("    \"target\": ").append(countSupportRows(rows, "target")).append(",\n")
            .append("    \"rejected\": ").append(countSupportRows(rows, "rejected")).append("\n")
            .append("  },\n")
            .append("  \"features\": [\n");
        for (int index = 0; index < rows.size(); index++) {
            if (index > 0) {
                json.append(",\n");
            }
            final SupportRow row = rows.get(index);
            json.append("    {\"feature\": ").append(Json.string(row.feature()))
                .append(", \"jdk").append(feature).append("\": ").append(Json.string(row.status()))
                .append("}");
        }
        json.append("\n  ]\n}\n");
        return json.toString();
    }

    private static String supportMatrixMarkdown(final int feature) {
        final StringBuilder markdown = new StringBuilder("# javan Support Matrix\n\n");
        markdown.append("This matrix tracks named javan/JDK behavior scenarios. It is not a claim that every class or method in the scanned JDK is native-supported.\n\n");
        markdown.append("Real external project probes are tracked separately in `doc/status/real-project-readiness.md`.\n");
        markdown.append("External project names do not belong in this matrix; this ledger stays compiler-owned and deterministic.\n\n");
        final List<SupportRow> rows = supportRows();
        markdown.append("## Current Counts\n\n");
        markdown.append("| Measure | Count |\n");
        markdown.append("| --- | ---: |\n");
        markdown.append("| rows | ").append(rows.size()).append(" |\n");
        markdown.append("| pass | ").append(countSupportRows(rows, "pass")).append(" |\n");
        markdown.append("| scoped | ").append(countSupportRows(rows, "scoped")).append(" |\n");
        markdown.append("| target | ").append(countSupportRows(rows, "target")).append(" |\n");
        markdown.append("| rejected | ").append(countSupportRows(rows, "rejected")).append(" |\n\n");
        markdown.append("Status mapping:\n\n");
        markdown.append("| Matrix status | Roadmap status | Meaning |\n");
        markdown.append("| --- | --- | --- |\n");
        markdown.append("| `pass` | Done | Implemented and tested for the named scenario. |\n");
        markdown.append("| `scoped` | Partial | Supported subset exists; unsupported shapes must reject clearly. |\n");
        markdown.append("| `target` | Planned | Tracked as a goal, not claimed as supported yet. |\n");
        markdown.append("| `rejected` | Dismissed | Rejected by design for native output. |\n\n");
        markdown.append("| feature | JDK").append(feature).append(" |\n");
        markdown.append("| --- | --- |\n");
        for (int index = 0; index < rows.size(); index++) {
            final SupportRow row = rows.get(index);
            markdown.append("| `").append(row.feature()).append("` | ").append(row.status()).append(" |\n");
        }
        markdown.append("\n`pass` means covered by the current deterministic verification suite for the active JDK.\n");
        markdown.append("`scoped` means a supported subset exists and unsupported shapes must be rejected clearly.\n");
        markdown.append("`target` means tracked for the milestone but not claimed as native-supported by this matrix.\n");
        markdown.append("A broad JDK-compatibility release requires `done = supported variants + rejected variants` with zero unknown leftovers. The first native release is scenario-bounded: its declared reachable behavior must be supported or rejected clearly.\n");
        return markdown.toString();
    }

    private static List<SupportRow> supportRows() {
        return List.of(
            pass("println-string"),
            pass("printstream-bounded-object"),
            pass("printstream-null-receiver"),
            pass("println-int"),
            pass("println-boolean"),
            pass("println-long"),
            pass("println-float"),
            pass("println-double"),
            pass("int-arithmetic"),
            pass("int-bitwise-and"),
            pass("long-basic"),
            pass("float-double"),
            pass("long-to-float-conversion"),
            pass("floating-bit-conversions"),
            pass("floating-point-remainder"),
            pass("floating-point-classification"),
            pass("boxed-floating-point-classification"),
            pass("boxed-primitive-gc"),
            pass("boxed-primitive-null-unboxing"),
            pass("boxed-number-instanceof"),
            pass("boxed-wrapper-checkcast"),
            pass("built-in-array-checkcast"),
            pass("final-application-checkcast"),
            pass("string-type-operations"),
            pass("atomic-number-type-identity"),
            pass("number-checkcast"),
            pass("number-array-type-operations"),
            pass("number-byte-short-value"),
            pass("number-int-value"),
            pass("number-long-value"),
            pass("number-float-value"),
            pass("number-double-value"),
            pass("boolean-basic"),
            pass("static-fields"),
            pass("static-long-constant-fields"),
            pass("static-small-integral-constant-fields"),
            pass("classfile-modified-utf8-validation"),
            pass("static-floating-constant-fields"),
            pass("string-concat"),
            pass("exception-panic"),
            pass("try-catch"),
            pass("application-runtime-exception-transport"),
            scoped("try-finally"),
            pass("path-inline-varargs-typed-handler"),
            pass("print-inline-char-array-typed-handler"),
            pass("enum-basic"),
            pass("enum-ordinal"),
            pass("enum-values"),
            pass("enum-switch"),
            pass("enum-value-of"),
            pass("interface-dispatch"),
            pass("polymorphic-virtual"),
            pass("interface-polymorphic"),
            pass("closed-world-application-method-invocation"),
            pass("closed-world-reflective-method-literal-signature"),
            pass("closed-world-field-get-int-static"),
            pass("closed-world-field-get-int-static-final"),
            pass("closed-world-field-get-boxed-and-reference"),
            pass("closed-world-field-set-boxed-and-reference"),
            pass("closed-world-field-set-int-static"),
            pass("closed-world-setint-widening"),
            pass("closed-world-setlong-widening"),
            pass("closed-world-setdouble"),
            pass("closed-world-setfloat-widening"),
            pass("closed-world-declared-field-enumeration"),
            pass("closed-world-field-enumeration-static-helper-flow"),
            pass("closed-world-field-enumeration-trailing-class-flow"),
            pass("closed-world-declared-field-metadata"),
            pass("closed-world-instance-int-field-read"),
            pass("closed-world-getint-widening"),
            pass("closed-world-getlong-widening"),
            pass("closed-world-getdouble-widening"),
            pass("closed-world-getfloat-widening"),
            pass("closed-world-getboolean"),
            pass("closed-world-setboolean"),
            pass("closed-world-setbyte-widening"),
            pass("closed-world-setshort-widening"),
            pass("closed-world-setchar-widening"),
            pass("closed-world-get-small-integral"),
            pass("closed-world-instance-int-field-write"),
            pass("closed-world-declared-constructor-invocation"),
            pass("closed-world-public-constructor-lookup"),
            pass("closed-world-constructor-metadata-accessors"),
            pass("closed-world-class-for-name-loader"),
            pass("closed-world-class-cast"),
            pass("string-intrinsics"),
            pass("string-region-matches"),
            pass("string-region-matches-ignore-case"),
            pass("non-ascii-string-semantic-rejection"),
            pass("operand-object-compare-temporary-root"),
            pass("operand-field-load-temporary-root"),
            pass("operand-chained-field-load-temporary-root"),
            pass("operand-chained-call-receiver-temporary-root"),
            pass("jdk-intrinsics-math-abs-min-max"),
            pass("jdk-intrinsics-math-round"),
            pass("jdk-intrinsics-math-floor-div"),
            pass("jdk-intrinsics-math-floor-mod"),
            pass("jdk-intrinsics-math-atan2"),
            pass("jdk-intrinsics-math-exact"),
            pass("jdk-intrinsics-objects-require-non-null"),
            pass("jdk-intrinsics-system-time"),
            pass("jdk-intrinsics-system-arraycopy"),
            pass("jdk-intrinsics-arrays-copy-of"),
            pass("jdk-intrinsics-number-to-string"),
            pass("jdk-intrinsics-boolean-parse"),
            pass("if-else"),
            pass("nested-conditional-values"),
            pass("nested-switch-conditional-values"),
            pass("while-loop"),
            pass("records-basic"),
            pass("object-fields"),
            pass("object-array"),
            pass("object-array-store-covariance"),
            pass("multi-dimensional-array"),
            pass("int-array"),
            pass("long-array"),
            pass("primitive-array-variants"),
            pass("object-array-clone"),
            pass("primitive-array-clone"),
            pass("generated-object-clone-single-threaded"),
            pass("generated-object-clone-concurrent-return-handoff"),
            pass("eclipse-compiler-enum-switch-self-host"),
            pass("main-args"),
            pass("jar-output"),
            pass("jar-main-manifest"),
            pass("resource-file-copy"),
            pass("resource-stale-removal"),
            pass("native-resource-distribution"),
            pass("resource-dependency-jar"),
            pass("resource-sha256-evidence"),
            pass("resource-library-stream"),
            pass("resource-url-rejection"),
            pass("native-import-configured-static-abi"),
            pass("resource-system-loader-stream"),
            pass("resource-loader-instance-stream"),
            pass("resource-runtime-name-and-null-check"),
            pass("secure-random-integers"),
            pass("service-loader-closed-world"),
            pass("library-static-int-export"),
            pass("library-string-export"),
            pass("library-byte-array-export"),
            pass("library-without-main"),
            pass("library-c-bindings"),
            pass("library-rust-binding-smoke"),
            pass("library-go-binding-smoke"),
            pass("library-python-ctypes-smoke"),
            pass("library-binding-ownership-smoke"),
            pass("library-retained-input-ownership"),
            pass("library-last-error-abi"),
            pass("library-c-result-wrapper-success"),
            pass("library-c-result-wrapper-error"),
            pass("library-c-result-wrapper-null-out"),
            pass("library-c-result-wrapper-free"),
            pass("library-rust-result-wrapper"),
            pass("library-go-result-wrapper"),
            pass("library-python-result-wrapper"),
            pass("library-null-string-input"),
            pass("library-empty-byte-array-input"),
            pass("library-negative-byte-array-rejection"),
            pass("library-structured-last-error-fields"),
            pass("deduplication-plan"),
            pass("hashmap-realloc-gc"),
            pass("hashmap-primitive-string-record-keys"),
            pass("hashmap-direct-application-key-callbacks"),
            pass("concurrent-hashmap-direct-application-key-callbacks"),
            pass("collections-empty-set"),
            pass("collections-unmodifiable-collection"),
            pass("collections-unmodifiable-set"),
            pass("collections-unmodifiable-list"),
            pass("collection-add"),
            pass("collection-add-all"),
            pass("collection-remove-all"),
            pass("collection-retain-all"),
            pass("collection-remove-if"),
            pass("collection-contains-all"),
            pass("collection-remove"),
            pass("collection-clear"),
            pass("abstractlist-direct-owner-add"),
            pass("abstractlist-direct-owner-clear"),
            pass("abstractlist-direct-owner-indexed-surface"),
            pass("abstractlist-direct-owner-index-of"),
            pass("abstractlist-direct-owner-iterator"),
            pass("abstractlist-direct-owner-list-iterator"),
            pass("abstractlist-direct-owner-last-index-of"),
            pass("list-add-all-at"),
            pass("list-index-of"),
            pass("list-last-index-of"),
            pass("list-list-iterator-at"),
            pass("list-remove-object"),
            pass("list-remove-at"),
            pass("list-remove-all"),
            pass("list-retain-all"),
            pass("list-contains-all"),
            pass("listiterator-previous"),
            pass("listiterator-indexes"),
            pass("listiterator-set"),
            pass("listiterator-add"),
            pass("listiterator-remove"),
            pass("set-add-all"),
            pass("set-remove-all"),
            pass("set-retain-all"),
            pass("set-contains-all"),
            pass("set-remove"),
            pass("set-clear"),
            pass("hashset-capacity-constructor"),
            pass("linkedhashset-capacity-constructor"),
            pass("hashset-load-factor-constructor"),
            pass("linkedhashset-load-factor-constructor"),
            pass("hashset-collection-constructor"),
            pass("linkedhashset-collection-constructor"),
            pass("hashset-static-factory"),
            pass("linkedhashset-static-factory"),
            pass("arraylist-direct-owner-read-surface"),
            pass("arraylist-direct-owner-get-first"),
            pass("arraylist-direct-owner-get-last"),
            pass("arraylist-direct-owner-add-all-at"),
            pass("arraylist-direct-owner-index-of"),
            pass("arraylist-direct-owner-last-index-of"),
            pass("arraylist-direct-owner-remove-object"),
            pass("arraylist-direct-owner-set"),
            pass("arraylist-direct-owner-remove-at"),
            pass("arraylist-direct-owner-remove-last"),
            pass("arraylist-direct-owner-add-first"),
            pass("arraylist-direct-owner-add-last"),
            pass("arraylist-direct-owner-remove-first"),
            pass("arraylist-direct-owner-remove-all"),
            pass("arraylist-direct-owner-retain-all"),
            pass("iterator-remove"),
            pass("iterator-foreach-remaining"),
            pass("iterable-foreach"),
            pass("bifunction-apply"),
            pass("map-compute-if-absent"),
            pass("map-compute-if-present"),
            pass("predicate-test"),
            pass("optional-if-present"),
            pass("hashset-direct-owner-read-surface"),
            pass("hashset-direct-owner-add-all"),
            pass("hashset-direct-owner-remove-all"),
            pass("hashset-direct-owner-retain-all"),
            pass("hashset-direct-owner-remove"),
            pass("hashset-direct-owner-clear"),
            pass("linkedhashset-direct-owner-read-surface"),
            pass("linkedhashset-direct-owner-add-all"),
            pass("linkedhashset-direct-owner-remove-all"),
            pass("linkedhashset-direct-owner-retain-all"),
            pass("linkedhashset-direct-owner-remove"),
            pass("linkedhashset-direct-owner-clear"),
            pass("hashmap-capacity-constructor"),
            pass("linkedhashmap-capacity-constructor"),
            pass("hashmap-load-factor-constructor"),
            pass("linkedhashmap-load-factor-constructor"),
            pass("hashmap-map-constructor"),
            pass("linkedhashmap-map-constructor"),
            pass("hashmap-static-factory"),
            pass("linkedhashmap-static-factory"),
            pass("concurrenthashmap-capacity-constructor"),
            pass("concurrenthashmap-map-constructor"),
            pass("concurrenthashmap-load-factor-constructor"),
            pass("concurrenthashmap-concurrency-level-constructor"),
            pass("collection-to-array"),
            pass("list-to-array"),
            pass("set-to-array"),
            pass("collections-singleton-set"),
            pass("collections-singleton-list"),
            pass("collections-empty-list"),
            pass("collections-singleton-map"),
            pass("collections-unmodifiable-map"),
            pass("map-entry"),
            pass("map-foreach"),
            pass("map-clear"),
            pass("map-put-all"),
            pass("map-compute"),
            pass("map-merge"),
            pass("map-replace"),
            pass("map-replace-key-value"),
            pass("map-is-empty"),
            pass("map-size"),
            pass("map-values"),
            pass("map-values-backed-view"),
            pass("map-keyset-custom-contains"),
            pass("map-uninitialized-custom-key-lookups"),
            pass("map-constructor-concurrent-gc"),
            pass("map-capacity-constructor-concurrent-gc"),
            pass("map-expected-size-factory-concurrent-gc"),
            pass("map-expected-size-factory-negative-exception"),
            pass("map-expected-size-factory-lazy-allocation"),
            pass("map-capacity-constructor-lazy-allocation"),
            pass("map-capacity-constructor-negative-exception"),
            pass("map-constructor-invalid-load-and-concurrency"),
            pass("map-view-and-iterator-creation-concurrent-gc"),
            pass("map-values-custom-contains"),
            pass("map-values-custom-remove"),
            pass("concurrent-map-values-iterator-gc"),
            pass("concurrent-map-keyset-concrete-view"),
            pass("map-remove"),
            pass("map-remove-key-value"),
            pass("map-contains-value"),
            pass("map-concrete-key-set"),
            pass("map-concrete-entry-set"),
            pass("map-entry-set-backed-view"),
            pass("map-iterated-entry-set-value"),
            pass("map-of-singleton"),
            pass("map-of-pair"),
            pass("map-of-triple"),
            pass("map-of-quadruple"),
            pass("map-of-quintuple"),
            pass("map-of-sextuple"),
            pass("map-of-septuple"),
            pass("map-of-octuple"),
            pass("map-of-nonuple"),
            pass("map-of-decuple"),
            pass("map-of-fixed-custom-key-callbacks"),
            pass("map-copyof-custom-key-callbacks"),
            pass("map-of-entries"),
            pass("map-of-entries-inline-typed-handler"),
            pass("map-of-entries-inline-distinct-key-types"),
            pass("map-of-entries-local-array-key-flow"),
            pass("map-of-entries-local-array-static-read"),
            pass("map-of-entries-local-array-instance-field-read"),
            pass("map-of-entries-local-array-length-read"),
            pass("map-of-entries-local-array-discarded-results"),
            pass("map-of-entries-local-array-unchanged-branches"),
            pass("map-of-entries-proven-index-overwrite"),
            scoped("map-of-entries-custom-key-callbacks"),
            pass("set-copy-of"),
            pass("set-of-empty"),
            pass("set-of-singleton"),
            pass("set-of-pair"),
            pass("set-of-triple"),
            pass("set-of-quadruple"),
            pass("set-of-quintuple"),
            pass("set-of-sextuple"),
            pass("set-of-septuple"),
            pass("set-of-octuple"),
            pass("set-of-nonuple"),
            pass("set-of-decuple"),
            pass("set-of-varargs-array"),
            pass("list-of-varargs-gc"),
            pass("owned-buffer-realloc-validation"),
            pass("stringbuilder-setlength-overflow-panic"),
            pass("network-address-runtime"),
            pass("network-inetaddress-get-by-name-literal-host"),
            pass("network-inetaddress-get-all-by-name-literal-host"),
            pass("network-inetaddress-byte-address"),
            pass("network-inetaddress-named-byte-address"),
            pass("network-tcp-client-socket"),
            pass("network-tcp-client-socket-ipv6-loopback"),
            pass("network-tcp-client-socket-address"),
            pass("network-tcp-client-socket-local-bind"),
            pass("network-tcp-server-socket"),
            pass("network-tcp-server-socket-backlog"),
            pass("network-tcp-server-socket-bind-address"),
            pass("network-tcp-server-socket-local-address"),
            pass("network-tcp-server-socket-reuse-address"),
            pass("network-tcp-socket-local-address"),
            pass("network-tcp-socket-socket-address"),
            pass("network-tcp-socket-tcp-nodelay"),
            pass("network-tcp-socket-keepalive"),
            pass("network-tcp-socket-reuse-address"),
            pass("network-tcp-socket-receive-buffer"),
            pass("network-tcp-socket-send-buffer"),
            pass("network-tcp-socket-so-linger"),
            pass("network-tcp-socket-oob-inline"),
            pass("network-tcp-socket-traffic-class"),
            pass("network-tcp-socket-bound-state"),
            pass("network-tcp-socket-input-shutdown-state"),
            pass("network-tcp-socket-output-shutdown-state"),
            pass("network-tcp-socket-timeout-round-trip"),
            pass("network-tcp-socket-read-timeout-boundary"),
            pass("network-tcp-server-socket-bound-state"),
            pass("network-tcp-server-socket-local-socket-address"),
            pass("network-tcp-server-socket-receive-buffer"),
            pass("network-tcp-server-socket-timeout-round-trip"),
            pass("network-tcp-server-socket-accept-timeout-boundary"),
            pass("network-tcp-socket-stream-io"),
            pass("network-tcp-socket-channel-null"),
            pass("network-tcp-server-socket-channel-null"),
            pass("network-tcp-socket-explicit-connect-lifecycle"),
            pass("network-tcp-server-socket-explicit-bind-lifecycle"),
            pass("network-http-client-get-string"),
            pass("network-http-client-post-string-byte-array"),
            pass("network-http-client-put-byte-array"),
            pass("platform-thread-construction"),
            pass("platform-thread-empty-start-join"),
            pass("platform-thread-runnable-start-join-single-threaded"),
            pass("platform-thread-current-interrupt-state"),
            pass("platform-thread-current-thread-root-gc-pressure"),
            pass("platform-thread-runnable-target-root-gc-pressure"),
            pass("platform-thread-current-thread-inventory"),
            pass("platform-thread-live-root-registry"),
            pass("platform-thread-finished-thread-reclaim"),
            pass("platform-thread-yield"),
            pass("platform-thread-on-spin-wait"),
            pass("platform-thread-priority-default"),
            pass("platform-thread-priority-set-get"),
            pass("platform-thread-priority-inherited-construction"),
            pass("platform-thread-sleep-uninterrupted"),
            pass("platform-thread-sleep-millis-nanos-uninterrupted"),
            pass("platform-thread-sleep-entry-interrupted-same-method-catch"),
            pass("platform-thread-sleep-millis-nanos-entry-interrupted-same-method-catch"),
            pass("platform-thread-inheritable-threadlocal"),
            pass("virtual-thread-start-inheritable-threadlocal"),
            pass("virtual-thread-builder-start-inheritable-threadlocal"),
            pass("virtual-thread-factory-new-thread-inheritable-threadlocal"),
            pass("virtual-thread-executor-submit-inheritable-threadlocal"),
            pass("platform-thread-join-entry-interrupted-same-method-catch"),
            pass("platform-thread-join-timeout"),
            pass("platform-thread-join-millis-nanos-timeout"),
            pass("platform-thread-join-duration-timeout"),
            pass("scheduled-executor-fixed-delay"),
            pass("platform-thread-current-thread-start-build-reject"),
            pass("platform-thread-current-thread-join-build-reject"),
            pass("platform-thread-duplicate-start-build-reject"),
            pass("network-socket-rejection"),
            pass("network-http-rejection"),
            pass("network-runtime-feature-reporting")
        );
    }

    private static int countSupportRows(final List<SupportRow> rows, final String status) {
        int count = 0;
        for (int index = 0; index < rows.size(); index++) {
            if (rows.get(index).status().equals(status)) {
                count++;
            }
        }
        return count;
    }

    private static SupportRow pass(final String feature) {
        return new SupportRow(feature, "pass");
    }

    private static SupportRow scoped(final String feature) {
        return new SupportRow(feature, "scoped");
    }

    private static SupportRow target(final String feature) {
        return new SupportRow(feature, "target");
    }

    private record SupportRow(String feature, String status) {
    }

    private static String jdkCompatibilityMarkdown(
        final String javaVersion,
        final int feature,
        final List<ClassMetadata> projectClasses,
        final List<ClassMetadata> jdkClasses,
        final List<Diagnostic> diagnostics
    ) {
        final InventoryTotals totals = inventoryTotals(jdkClasses);
        final JdkCallableSupportTotals callableSupport = jdkCallableSupportTotals(jdkClasses);
        final FlowQualifiedRejectedTotals flowQualifiedRejected = flowQualifiedRejectedTotals(diagnostics);
        final List<SupportRow> rows = supportRows();
        final StringBuilder markdown = new StringBuilder();
        markdown.append("# JDK Compatibility\n\n")
            .append("`javan` reads classfile versions directly from `.class` files. Users should not need\n")
            .append("to pass a Java version for supported classfiles; the compiler either understands the\n")
            .append("bytecode pattern or rejects it before native code generation.\n\n")
            .append("| JDK | Class file major | Release-gate status |\n")
            .append("| --- | ---: | --- |\n")
            .append("| 21 | 65 | planned matrix target |\n")
            .append("| 22 | 66 | planned matrix target |\n")
            .append("| 23 | 67 | planned matrix target |\n")
            .append("| 24 | 68 | planned matrix target |\n")
            .append("| 25 | 69 | integrated local gate |\n\n")
            .append("## Active Scan\n\n")
            .append("- scanned JDK: `JDK").append(feature).append("`\n")
            .append("- project classfile majors: `").append(intListText(majorVersions(projectClasses))).append("`\n")
            .append("- JDK classfile majors: `").append(intListText(majorVersions(jdkClasses))).append("`\n")
            .append("- JDK modules: `").append(jdkModuleCount(jdkClasses)).append("`\n\n")
            .append("## Inventory Totals\n\n")
            .append("| item | count |\n")
            .append("| --- | ---: |\n")
            .append("| classes | ").append(totals.classes()).append(" |\n")
            .append("| fields | ").append(totals.fields()).append(" |\n")
            .append("| constructors | ").append(totals.constructors()).append(" |\n")
            .append("| methods | ").append(totals.methods()).append(" |\n\n")
            .append("## Inventory Is Not Support\n\n")
            .append("Inventory means `javan` can see the JDK surface: modules, packages, classes,\n")
            .append("methods, fields, constructors, descriptors, flags, attributes, constant-pool\n")
            .append("tags, bootstrap methods, synthetic members, deprecated markers, and preview\n")
            .append("markers.\n\n")
            .append("Native support means a reachable API or bytecode variant is either implemented\n")
            .append("or deliberately rejected with a clear diagnostic. A broad JDK-compatibility release\n")
            .append("must have no unknown leftovers; the first native release is scenario-bounded.\n\n")
            .append("## Support Accounting\n\n")
            .append("Inventory is implemented. Exact supported callable-member accounting is implemented as a\n")
            .append("lower-bound progress signal. Exact explicit rejected and unknown callable counts are now\n")
            .append("reported as a baseline, but full member-by-member rejection accounting is still planned.\n\n")
            .append("Current support ledger for the active JDK ").append(feature).append(" evidence set:\n\n")
            .append("| Measure | Count |\n")
            .append("| --- | ---: |\n")
            .append("| support rows | ").append(rows.size()).append(" |\n")
            .append("| pass rows | ").append(countSupportRows(rows, "pass")).append(" |\n")
            .append("| scoped rows | ").append(countSupportRows(rows, "scoped")).append(" |\n")
            .append("| target rows | ").append(countSupportRows(rows, "target")).append(" |\n")
            .append("| rejected rows | ").append(countSupportRows(rows, "rejected")).append(" |\n")
            .append("| accounted rows | ").append(countSupportRows(rows, "pass") + countSupportRows(rows, "rejected")).append(" |\n")
            .append("| unaccounted rows | ").append(rows.size() - countSupportRows(rows, "pass") - countSupportRows(rows, "rejected")).append(" |\n")
            .append("| exact supported JDK callable classes | ").append(callableSupport.classesWithSupportedCallables()).append(" |\n")
            .append("| exact supported JDK constructors | ").append(callableSupport.supportedConstructors()).append(" |\n")
            .append("| exact supported JDK methods | ").append(callableSupport.supportedMethods()).append(" |\n")
            .append("| exact supported JDK callables | ").append(callableSupport.supportedCallables()).append(" / ")
            .append(callableSupport.totalCallables()).append(" (").append(coveragePercentDisplay(callableSupport.supportedCallables(), callableSupport.totalCallables())).append(") |\n")
            .append("| exact explicit rejected JDK callables | ").append(callableSupport.explicitRejectedCallables()).append(" |\n")
            .append("| exact done JDK callables | ").append(callableSupport.doneCallables()).append(" / ")
            .append(callableSupport.totalCallables()).append(" (").append(coveragePercentDisplay(callableSupport.doneCallables(), callableSupport.totalCallables())).append(") |\n")
            .append("| exact unknown JDK callables | ").append(callableSupport.unknownCallables()).append(" |\n")
            .append("| exact supported JDK callables left | ").append(callableSupport.leftCallables()).append(" |\n")
            .append("| flow-qualified reachable current-thread lifecycle rejects | ").append(flowQualifiedRejected.reachableCurrentThreadLifecycle()).append(" |\n")
            .append("| flow-qualified unreachable current-thread lifecycle rejects | ").append(flowQualifiedRejected.unreachableCurrentThreadLifecycle()).append(" |\n")
            .append("| flow-qualified reachable thread-builder receiver-shape rejects | ").append(flowQualifiedRejected.reachableThreadBuilderReceiverShape()).append(" |\n")
            .append("| flow-qualified unreachable thread-builder receiver-shape rejects | ").append(flowQualifiedRejected.unreachableThreadBuilderReceiverShape()).append(" |\n")
            .append("| flow-qualified reachable virtual-thread factory-shape rejects | ").append(flowQualifiedRejected.reachableVirtualThreadFactoryShape()).append(" |\n")
            .append("| flow-qualified unreachable virtual-thread factory-shape rejects | ").append(flowQualifiedRejected.unreachableVirtualThreadFactoryShape()).append(" |\n")
            .append("| flow-qualified reachable executor receiver-shape rejects | ").append(flowQualifiedRejected.reachableExecutorReceiverShape()).append(" |\n")
            .append("| flow-qualified unreachable executor receiver-shape rejects | ").append(flowQualifiedRejected.unreachableExecutorReceiverShape()).append(" |\n")
            .append("| flow-qualified rejected JDK call shapes total | ").append(flowQualifiedRejected.total()).append(" |\n\n")
            .append("This ledger excludes external example or library probes. Those stay in `doc/status/real-project-readiness.md`\n")
            .append("and never define a supported JDK member count.\n\n")
            .append("A broad JDK-compatibility release must report:\n\n")
            .append("```text\n")
            .append("done = supported variants + rejected variants\n")
            .append("leftovers = unknown variants\n")
            .append("leftovers must be 0\n")
            .append("```\n\n")
            .append("The first native release is scenario-bounded. Its package, self-host, ABI, acceptance,\n")
            .append("and declared external-probe flows must have no unknown reachable behavior: each shape is\n")
            .append("supported with evidence or rejected with a deterministic diagnostic. Global JDK inventory\n")
            .append("unknowns remain a compatibility-expansion metric, not a release-completion percentage.\n\n")
            .append("The exact supported and done JDK callable counts above are lower-bound progress signals.\n")
            .append("Flow-qualified rejected JDK call shapes above are diagnostic-shape accounting only.\n")
            .append("They are tracked separately because they depend on receiver or call-flow facts rather than raw member inventory.\n")
            .append("Unknown callables still include everything not yet counted as supported or explicitly rejected,\n")
            .append("so this is not a full JDK completion claim.\n\n")
            .append("Compatibility reports are generated under `.javan/reports`, `.javan/jdk-inventory`, and `.javan/bytecode-patterns`.\n")
            .append("New opcodes, constant-pool tags, attributes, and bootstrap patterns must be classified before native code generation accepts them.\n");
        return markdown.toString();
    }

    private static String intListText(final List<Integer> values) {
        final StringBuilder result = new StringBuilder("[");
        for (int index = 0; index < values.size(); index++) {
            if (index > 0) {
                result.append(", ");
            }
            result.append(values.get(index).intValue());
        }
        result.append(']');
        return result.toString();
    }

    private static InventoryTotals inventoryTotals(final List<ClassMetadata> classes) {
        long fields = 0;
        long constructors = 0;
        long methods = 0;
        for (int index = 0; index < classes.size(); index++) {
            final ClassMetadata metadata = classes.get(index);
            fields += metadata.fields().size();
            constructors += metadata.constructors().size();
            methods += metadata.methods().size();
        }
        return new InventoryTotals(classes.size(), fields, constructors, methods);
    }

    private record InventoryTotals(long classes, long fields, long constructors, long methods) {
    }

    private static JdkCallableSupportTotals jdkCallableSupportTotals(final List<ClassMetadata> classes) {
        long supportedConstructors = 0;
        long supportedMethods = 0;
        long explicitRejectedConstructors = 0;
        long explicitRejectedMethods = 0;
        long totalConstructors = 0;
        long totalMethods = 0;
        long classesWithSupportedCallables = 0;
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            final ClassMetadata metadata = classes.get(classIndex);
            final MemberAccountingTotals constructorTotals = countMembers(metadata.name(), metadata.constructors());
            final MemberAccountingTotals methodTotals = countMembers(metadata.name(), metadata.methods());
            final long classSupportedConstructors = constructorTotals.supported();
            final long classSupportedMethods = methodTotals.supported();
            final long classExplicitRejectedConstructors = constructorTotals.explicitRejected();
            final long classExplicitRejectedMethods = methodTotals.explicitRejected();
            supportedConstructors += classSupportedConstructors;
            supportedMethods += classSupportedMethods;
            explicitRejectedConstructors += classExplicitRejectedConstructors;
            explicitRejectedMethods += classExplicitRejectedMethods;
            totalConstructors += metadata.constructors().size();
            totalMethods += metadata.methods().size();
            if ((classSupportedConstructors + classSupportedMethods) > 0) {
                classesWithSupportedCallables++;
            }
        }
        return new JdkCallableSupportTotals(
            classesWithSupportedCallables,
            supportedConstructors,
            supportedMethods,
            explicitRejectedConstructors,
            explicitRejectedMethods,
            totalConstructors + totalMethods
        );
    }

    private static MemberAccountingTotals countMembers(final String owner, final List<MemberMetadata> members) {
        long supported = 0;
        long rejected = 0;
        for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
            final MemberMetadata member = members.get(memberIndex);
            final JdkCallableAccounting.Status status =
                JdkCallableAccounting.status(new javan.classfile.MethodRef(owner, member.name(), member.descriptor()));
            if (status == JdkCallableAccounting.Status.SUPPORTED) {
                supported++;
            } else if (status == JdkCallableAccounting.Status.EXPLICIT_REJECTED) {
                rejected++;
            }
        }
        return new MemberAccountingTotals(supported, rejected);
    }

    private record MemberAccountingTotals(long supported, long explicitRejected) {
    }

    private static FlowQualifiedRejectedTotals flowQualifiedRejectedTotals(final List<Diagnostic> diagnostics) {
        return new FlowQualifiedRejectedTotals(
            countMatchingDiagnostics(diagnostics, "JAVAN075", "Thread.currentThread().", "Thread.currentThread() alias on local ", "duplicate Thread.start() on local "),
            countMatchingDiagnostics(diagnostics, "JAVAN175", "Thread.currentThread().", "Thread.currentThread() alias on local ", "duplicate Thread.start() on local "),
            countMatchingDiagnostics(diagnostics, "JAVAN077", "Thread.Builder.start(Runnable)", "Thread.Builder.unstarted(Runnable)", "Thread.Builder.name(...)", "Thread.Builder.factory()"),
            countMatchingDiagnostics(diagnostics, "JAVAN177", "Thread.Builder.start(Runnable)", "Thread.Builder.unstarted(Runnable)", "Thread.Builder.name(...)", "Thread.Builder.factory()"),
            countMatchingDiagnostics(diagnostics, "JAVAN077", "Thread.ofVirtual()", "Thread.Builder.OfVirtual.", "Executors.newVirtualThreadPerTaskExecutor()"),
            countMatchingDiagnostics(diagnostics, "JAVAN177", "Thread.ofVirtual()", "Thread.Builder.OfVirtual.", "Executors.newVirtualThreadPerTaskExecutor()"),
            countMatchingDiagnostics(diagnostics, "JAVAN077", "Executor.execute(Runnable)", "ExecutorService.submit(Runnable)", "ExecutorService.close()", "Future.cancel(boolean)", "Future.isDone()", "Future.isCancelled()", "Executors.newThreadPerTaskExecutor(ThreadFactory)"),
            countMatchingDiagnostics(diagnostics, "JAVAN177", "Executor.execute(Runnable)", "ExecutorService.submit(Runnable)", "ExecutorService.close()", "Future.cancel(boolean)", "Future.isDone()", "Future.isCancelled()", "Executors.newThreadPerTaskExecutor(ThreadFactory)")
        );
    }

    private static long countMatchingDiagnostics(final List<Diagnostic> diagnostics, final String code, final String... subjectPrefixesOrValues) {
        long count = 0;
        for (int index = 0; index < diagnostics.size(); index++) {
            final Diagnostic diagnostic = diagnostics.get(index);
            if (code.equals(diagnostic.code()) && matchesAnySubject(diagnostic.subject(), subjectPrefixesOrValues)) {
                count++;
            }
        }
        return count;
    }

    private static boolean matchesAnySubject(final String subject, final String... subjectPrefixesOrValues) {
        for (int index = 0; index < subjectPrefixesOrValues.length; index++) {
            final String candidate = subjectPrefixesOrValues[index];
            if (subject.startsWith(candidate)) {
                return true;
            }
        }
        return false;
    }

    private record FlowQualifiedRejectedTotals(
        long reachableCurrentThreadLifecycle,
        long unreachableCurrentThreadLifecycle,
        long reachableThreadBuilderReceiverShape,
        long unreachableThreadBuilderReceiverShape,
        long reachableVirtualThreadFactoryShape,
        long unreachableVirtualThreadFactoryShape,
        long reachableExecutorReceiverShape,
        long unreachableExecutorReceiverShape
    ) {
        private long total() {
            return reachableCurrentThreadLifecycle
                + unreachableCurrentThreadLifecycle
                + reachableThreadBuilderReceiverShape
                + unreachableThreadBuilderReceiverShape
                + reachableVirtualThreadFactoryShape
                + unreachableVirtualThreadFactoryShape
                + reachableExecutorReceiverShape
                + unreachableExecutorReceiverShape;
        }
    }

    private record JdkCallableSupportTotals(
        long classesWithSupportedCallables,
        long supportedConstructors,
        long supportedMethods,
        long explicitRejectedConstructors,
        long explicitRejectedMethods,
        long totalCallables
    ) {
        private long supportedCallables() {
            return supportedConstructors + supportedMethods;
        }

        private long explicitRejectedCallables() {
            return explicitRejectedConstructors + explicitRejectedMethods;
        }

        private long doneCallables() {
            return supportedCallables() + explicitRejectedCallables();
        }

        private long unknownCallables() {
            return totalCallables - doneCallables();
        }

        private long leftCallables() {
            return totalCallables - supportedCallables();
        }
    }

    private static String coveragePercentText(final long supported, final long total) {
        if (total == 0) {
            return "0.0";
        }
        return new StringBuilder()
            .append((supported * 1000L) / total / 10L)
            .append('.')
            .append((supported * 1000L) / total % 10L)
            .toString();
    }

    private static String coveragePercentDisplay(final long supported, final long total) {
        return new StringBuilder().append(coveragePercentText(supported, total)).append('%').toString();
    }

    private static List<Integer> majorVersions(final List<ClassMetadata> classes) {
        final List<Integer> result = new ArrayList<>();
        for (int index = 0; index < classes.size(); index++) {
            addIntSortedUnique(result, classes.get(index).majorVersion());
        }
        return List.copyOf(result);
    }

    private static List<Integer> constantPoolTags(final List<ClassMetadata> classes) {
        final List<Integer> result = new ArrayList<>();
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            final List<Integer> tags = classes.get(classIndex).constantPoolTags();
            for (int tagIndex = 0; tagIndex < tags.size(); tagIndex++) {
                addIntSortedUnique(result, tags.get(tagIndex).intValue());
            }
        }
        return List.copyOf(result);
    }

    private static List<String> attributes(final List<ClassMetadata> classes) {
        final List<String> result = new ArrayList<>();
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            final ClassMetadata metadata = classes.get(classIndex);
            addStringsSortedUnique(result, metadata.attributes());
            addMemberAttributes(result, metadata.fields());
            addMemberAttributes(result, metadata.constructors());
            addMemberAttributes(result, metadata.methods());
        }
        return List.copyOf(result);
    }

    private static void addMemberAttributes(final List<String> result, final List<MemberMetadata> members) {
        for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
            addStringsSortedUnique(result, members.get(memberIndex).attributes());
        }
    }

    private static List<String> bootstrapMethodPatterns(final List<ClassMetadata> classes) {
        final List<String> result = new ArrayList<>();
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            addStringsSortedUnique(result, classes.get(classIndex).bootstrapMethods());
        }
        return List.copyOf(result);
    }

    private static List<String> previewClasses(final List<ClassMetadata> classes) {
        final List<String> result = new ArrayList<>();
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            final ClassMetadata metadata = classes.get(classIndex);
            if (metadata.preview()) {
                addStringSorted(result, metadata.name());
            }
        }
        return List.copyOf(result);
    }

    private static List<String> syntheticMethods(final List<ClassMetadata> classes) {
        final List<String> result = new ArrayList<>();
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            final ClassMetadata metadata = classes.get(classIndex);
            addSyntheticMethods(result, metadata.name(), metadata.constructors());
            addSyntheticMethods(result, metadata.name(), metadata.methods());
        }
        return List.copyOf(result);
    }

    private static void addSyntheticMethods(
        final List<String> result,
        final String className,
        final List<MemberMetadata> members
    ) {
        for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
            final MemberMetadata member = members.get(memberIndex);
            if (member.synthetic()) {
                addStringSorted(
                    result,
                    new StringBuilder()
                        .append(className)
                        .append('.')
                        .append(member.name())
                        .append(member.descriptor())
                        .toString()
                );
            }
        }
    }

    private static String jdkName(final int feature) {
        return new StringBuilder().append("jdk-").append(feature).toString();
    }

    private static String suffixedJsonName(final String value) {
        return new StringBuilder().append(value).append(".json").toString();
    }

    private static String inventoryReportName(final String jdkName) {
        return new StringBuilder().append(jdkName).append("-inventory.json").toString();
    }

    private static String bytecodePatternReportName(final String jdkName) {
        return new StringBuilder().append("bytecode-patterns-").append(jdkName).append(".json").toString();
    }

    private static List<InstructionMetadata> projectInstructions(final List<ClassMetadata> classes) {
        final List<InstructionMetadata> result = new ArrayList<>();
        for (int classIndex = 0; classIndex < classes.size(); classIndex++) {
            final ClassMetadata metadata = classes.get(classIndex);
            addInstructions(result, metadata.constructors());
            addInstructions(result, metadata.methods());
        }
        return List.copyOf(result);
    }

    private static void addInstructions(final List<InstructionMetadata> result, final List<MemberMetadata> members) {
        for (int memberIndex = 0; memberIndex < members.size(); memberIndex++) {
            final List<InstructionMetadata> instructions = members.get(memberIndex).instructions();
            for (int instructionIndex = 0; instructionIndex < instructions.size(); instructionIndex++) {
                result.add(instructions.get(instructionIndex));
            }
        }
    }

    private static long countInstructionsWithStatus(
        final List<InstructionMetadata> instructions,
        final BytecodeSupport.Status status
    ) {
        long count = 0;
        for (int index = 0; index < instructions.size(); index++) {
            if (instructions.get(index).support() == status) {
                count++;
            }
        }
        return count;
    }

    private static long countDiagnosticErrors(final List<Diagnostic> diagnostics) {
        long count = 0;
        for (int index = 0; index < diagnostics.size(); index++) {
            if (diagnostics.get(index).error()) {
                count++;
            }
        }
        return count;
    }

    private static List<OpcodeCount> opcodeCounts(final List<InstructionMetadata> instructions) {
        final List<OpcodeCount> result = new ArrayList<>();
        for (int index = 0; index < instructions.size(); index++) {
            addOpcodeCount(result, instructions.get(index).opcode());
        }
        return List.copyOf(result);
    }

    private static void addOpcodeCount(final List<OpcodeCount> result, final int opcode) {
        int index = 0;
        while (index < result.size() && result.get(index).opcode() < opcode) {
            index++;
        }
        if (index < result.size() && result.get(index).opcode() == opcode) {
            final OpcodeCount current = result.get(index);
            result.set(index, new OpcodeCount(opcode, current.count() + 1));
        } else {
            result.add(index, new OpcodeCount(opcode, 1));
        }
    }

    private record OpcodeCount(int opcode, long count) {
    }

    private static List<ModuleGroup> moduleGroups(final List<ClassMetadata> classes) {
        final List<ModuleGroup> result = new ArrayList<>();
        for (int index = 0; index < classes.size(); index++) {
            final ClassMetadata metadata = classes.get(index);
            final String moduleName = Strings2.isBlank(metadata.moduleName()) ? "unnamed" : metadata.moduleName();
            addClassToModule(result, moduleName, metadata);
        }
        return List.copyOf(result);
    }

    private static void addClassToModule(
        final List<ModuleGroup> result,
        final String moduleName,
        final ClassMetadata metadata
    ) {
        int index = 0;
        while (index < result.size() && Strings2.compareAscii(result.get(index).moduleName(), moduleName) < 0) {
            index++;
        }
        if (index < result.size() && result.get(index).moduleName().equals(moduleName)) {
            result.get(index).classes().add(metadata);
        } else {
            final List<ClassMetadata> classes = new ArrayList<>();
            classes.add(metadata);
            result.add(index, new ModuleGroup(moduleName, classes));
        }
    }

    private record ModuleGroup(String moduleName, List<ClassMetadata> classes) {
    }

    private static List<ClassMetadata> sortedClasses(final List<ClassMetadata> classes) {
        final List<ClassMetadata> result = new ArrayList<>(classes);
        sortClasses(result, 0, result.size());
        return List.copyOf(result);
    }

    private static void sortClasses(final List<ClassMetadata> values, final int from, final int to) {
        if (to - from <= 1) {
            return;
        }
        final int middle = from + ((to - from) / 2);
        sortClasses(values, from, middle);
        sortClasses(values, middle, to);
        mergeClasses(values, from, middle, to);
    }

    private static void mergeClasses(final List<ClassMetadata> values, final int from, final int middle, final int to) {
        final List<ClassMetadata> left = new ArrayList<>();
        for (int index = from; index < middle; index++) {
            left.add(values.get(index));
        }
        int leftIndex = 0;
        int rightIndex = middle;
        int target = from;
        while (leftIndex < left.size() && rightIndex < to) {
            final ClassMetadata leftValue = left.get(leftIndex);
            final ClassMetadata rightValue = values.get(rightIndex);
            if (Strings2.compareAscii(leftValue.name(), rightValue.name()) <= 0) {
                values.set(target, leftValue);
                leftIndex++;
            } else {
                values.set(target, rightValue);
                rightIndex++;
            }
            target++;
        }
        while (leftIndex < left.size()) {
            values.set(target, left.get(leftIndex));
            leftIndex++;
            target++;
        }
    }

    private static List<String> packages(final List<ClassMetadata> classes) {
        final List<String> result = new ArrayList<>();
        for (int index = 0; index < classes.size(); index++) {
            addStringSortedUnique(result, classes.get(index).packageName());
        }
        return List.copyOf(result);
    }

    private static List<MemberMetadata> sortedMembers(final List<MemberMetadata> members) {
        final List<MemberMetadata> result = new ArrayList<>();
        for (int index = 0; index < members.size(); index++) {
            final MemberMetadata member = members.get(index);
            int target = 0;
            while (target < result.size() && compareMembers(result.get(target), member) <= 0) {
                target++;
            }
            result.add(target, member);
        }
        return List.copyOf(result);
    }

    private static int compareMembers(final MemberMetadata left, final MemberMetadata right) {
        final int nameComparison = Strings2.compareAscii(left.name(), right.name());
        if (nameComparison != 0) {
            return nameComparison;
        }
        return Strings2.compareAscii(left.descriptor(), right.descriptor());
    }

    private static void addStringsSortedUnique(final List<String> result, final List<String> values) {
        for (int index = 0; index < values.size(); index++) {
            addStringSortedUnique(result, values.get(index));
        }
    }

    private static void addStringSortedUnique(final List<String> result, final String value) {
        int index = 0;
        while (index < result.size() && Strings2.compareAscii(result.get(index), value) < 0) {
            index++;
        }
        if (index >= result.size() || !result.get(index).equals(value)) {
            result.add(index, value);
        }
    }

    private static void addStringSorted(final List<String> result, final String value) {
        int index = 0;
        while (index < result.size() && Strings2.compareAscii(result.get(index), value) <= 0) {
            index++;
        }
        result.add(index, value);
    }

    private static void addIntSortedUnique(final List<Integer> result, final int value) {
        int index = 0;
        while (index < result.size() && result.get(index).intValue() < value) {
            index++;
        }
        if (index >= result.size() || result.get(index).intValue() != value) {
            result.add(index, Integer.valueOf(value));
        }
    }

    private static long jdkModuleCount(final List<ClassMetadata> classes) {
        final List<String> modules = new ArrayList<>();
        for (int index = 0; index < classes.size(); index++) {
            final String moduleName = classes.get(index).moduleName();
            if (!Strings2.isBlank(moduleName)) {
                addStringSortedUnique(modules, moduleName);
            }
        }
        return modules.size();
    }
}
