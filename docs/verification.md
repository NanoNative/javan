# Verification History

This file records earlier evidence with its scope and source. It is not current CI status,
a release approval, or a claim that every Java program works. The
[roadmap](roadmap.md) owns progress; [testing](specs/testing.md) owns current commands.

## Release Foundation

Reviewed on 2026-09-20 against main `0bd68804` and the linked GitHub issues.

| Scope | Recorded evidence | Limit |
| --- | --- | --- |
| REL-SCOPE-01 | [Issue #103](https://github.com/NanoNative/javan/issues/103) closed; [release contract](specs/release.md#first-native-release-scope) names three targets. | Scope agreement does not itself certify an artifact. |
| REL-ARTIFACT-01 | [Issue #116](https://github.com/NanoNative/javan/issues/116) closed; [rehearsal implementation](../.github/scripts/rehearse-release-artifact.sh), [sidecar packaging](../.github/scripts/package-release-rehearsal.sh), [public script tests](../src/test/java/javan/ReleasePackagingSurfaceTest.java). | No linked completion comment on the issue; rerun for the chosen release candidate. |
| ABI-IMPORT-01 | [Maintainer completion record](https://github.com/NanoNative/javan/issues/117#issuecomment-5459205489), [PR #256](https://github.com/NanoNative/javan/pull/256), commit `28580d5`: extracted-package import proof on Linux x64, Linux ARM64 and macOS ARM64. | Primitive and borrowed-byte-array imports; not arbitrary JNI or object ABI support. |

The earlier release specification attributed platform-contract proof on Linux/macOS x64 and
ARM64 plus Windows x64, and package proof on the required release hosts, to Snapshot run
32689384718. It recorded Windows ARM64 platform proof as unavailable with its hosted JDK.
These are historical claims; current enabled rows and proof depths live in the workflow,
not this record.

## Self-Host Memory Proof (M13R)

The earlier memory contract marked M13R Done for Linux x64, Linux ARM64 and macOS ARM64;
the release contract linked [Snapshot run 32689384718](https://github.com/NanoNative/javan/actions/runs/32689384718).
It recorded package-backed self-host sanitizer proof with nonzero tracked allocations and GC
collections, zero final live heap/root residue, and no sanitizer failure signatures.

The reduced `platform-smoke` path reused the generated self-host C and repeated `--version`
plus a tiny build/check loop while retaining counter/residue assertions. macOS x64 and Windows
package rows were disabled and not covered by the release claim. This is historical evidence,
not general concurrent-memory certification or a pass for a new candidate. Current acceptance
belongs to the [memory specification](specs/memory-runtime-correctness.md#self-host-memory-proof).

## Static-Library Linkage

The earlier cross-platform document recorded a local macOS C consumer linking a generated
library with `Math.floor(double)` using `cc caller.c lib<name>.a -o caller`, without `-lm`.
It did not identify a commit/run and explicitly left Linux and Windows unverified for that
change. Keep it as limited historical context; [ABI linkage](specs/native-abi.md#host-math-linkage)
owns the current consumer contract.

## Build Baselines

PERF-BASELINE-01 was accepted on 2026-08-29 for commit
`3cf0058c4ded2b55748fcc3bc0a439bab514c4ce` in the
[maintainer's record](https://github.com/NanoNative/javan/issues/130#issuecomment-5461076136).
[Run 33237834288](https://github.com/NanoNative/javan/actions/runs/33237834288) passed all three targets.
Each target recorded three cold builds, three warm builds and one controlled source change
through packaged `bin/javan build` using the versioned example.

| Target | Reported elapsed range | Artifact bytes |
| --- | --- | ---: |
| Linux x64 | 10–12 s | 481,792 |
| Linux ARM64 | 20–22 s | 549,128 |
| macOS ARM64 | 15–18 s | 477,120–477,128 |

Cold runs rebuilt seven objects; warm runs reused seven; the source change rebuilt one and
reused six. Reports include toolchains, wall/CPU time, peak RSS and cache decisions.
These figures are fixture-specific measurements, not a future performance budget or proof
that current main compiles C in parallel. The current execution boundary is owned by
[CONC-003](specs/concurrency-runtime.md#requirements-and-acceptance).

The earlier testing document also recorded `CliPackagingIntegrationTest` moving from
116.49 s to 80.18 s for the same 21 tests, and the separated CLI compatibility suite taking
about 31 s versus 88 s. Those notes did not identify a commit or run; retain them only as
historical context, not reproducible acceptance evidence.

## Native JSON Escaping

On 2026-10-29, a native comparison against main `13132ec8` measured hoisting the
immutable input length out of [Json.string](../src/main/java/javan/util/Json.java)'s
escaping loop. Native String.length scans the encoded string. Sequential charAt
already uses the runtime cursor cache, so repeating length caused quadratic work.

Both variants compiled the real Json.java and the same small Main through the
same Javan CLI, including the GC fixes below, using Apple Clang 21.0.0 on macOS ARM64
(Apple M1 Max, 64 GiB RAM). Main constructs an ASCII string, calls Json.string
eight times and prints the sum of the rendered lengths. Every run checked that
sum against `(inputLength + 2) * 8`. The managed heap limit was 1 GiB with GC
stress unset. Three runs per variant and size were interleaved, without another
owned verification workload. Values below are medians from `/usr/bin/time -lp`.

| Input characters | Before wall / CPU | After wall / CPU | Before / after peak RSS |
| ---: | ---: | ---: | ---: |
| 8,000 | 0.69s / 0.68s | 0.05s / 0.04s | 2.16 / 2.16 MiB |
| 16,000 | 2.67s / 2.65s | 0.09s / 0.09s | 2.34 / 2.33 MiB |
| 32,000 | 10.56s / 10.50s | 0.18s / 0.18s | 2.81 / 2.81 MiB |

For 100,000 renders of short inputs, three paired runs measured median wall
0.35/0.93/5.44s before and 0.35/0.93/5.07s after for 0/8/64 characters.

These are serialization-workload measurements, not a whole-compiler speedup or
a memory-reduction claim. The [native CLI regressions](../src/test/java/javan/CliRuntimeTranslationIntegrationTest.java)
independently check exact JSON output for empty, ASCII, quoting, control,
Unicode and long strings, including repeated calls under GC stress. No timing
threshold is imposed on ordinary tests.

## Whole-Compiler Scanning

On 2026-10-29 and 2026-10-30, main `f028bf40` was compared with `a96dc965` through
native `javan check` and `javan build`, not a helper microbenchmark. Profiling found
boxed instruction-boundary sets, alternating UTF-16 character cursors and repeated
throwable-hierarchy scans. The changes use a method-local boolean boundary table,
two local string cursors and exact-key searching in the existing hierarchy text.
They add no persistent index, dependency or parallel compiler execution.

Both native compilers used the same JDK 25.0.4 seed, Apple Clang 21.0.0 and default
non-release C flags on macOS ARM64 (Apple M1 Max, 64 GiB RAM). Inputs were the same
frozen 473-class compiler snapshot, with 468 reachable classes and 5,407 reachable
methods. Its sorted SHA-256 file manifest
hash was `65ad39e350e9a8b5180edfec87c89bada611bceb77a9dc8490a7b7fdf8ec2b3b`.
Each command used a 1 GiB managed heap, no GC stress and `/usr/bin/time -lp`:

```sh
JAVAN_HEAP_LIMIT_BYTES=1073741824 javan check input/classes --main javan.Main
JAVAN_HEAP_LIMIT_BYTES=1073741824 javan build input/classes --main javan.Main --output compiler-proof
```

| Workload | Before wall / CPU | After wall / CPU | Before / after peak RSS |
| --- | ---: | ---: | ---: |
| Full self-check, median of three | 366.24s / 363.80s | 276.96s / 276.74s | 5.05 / 5.03 GiB |
| Cold native self-build, one run each | 1095.82s / 1094.77s | 891.44s / 890.49s | 7.54 / 7.57 GiB |

Self-check wall time fell 24.4% and CPU time 23.9%. Cold build wall/CPU time fell
18.7%, saving 204 seconds in this workload. Memory was essentially unchanged.
Baseline self-check wall range was 361.63-424.29s; final candidate range was
276.55-278.54s. Final candidate measurements followed the retained baseline runs,
not an interleaved final comparison. The host was shared, with no other owned
verification workload during measurements. One cold pair is not a universal speed
guarantee or a regression threshold.

All compared diagnostic, control-flow and class-initialization JSON reports were
byte-identical. Both cold builds rebuilt all 66 objects and produced runnable
compilers. Generated application C was byte-identical except the deliberately
changed runtime helper. The [UTF-16 CLI tests](../src/test/java/javan/CliUtf16StringIntegrationTest.java)
cover 21 independently executed comparison scenarios across modified/standard
UTF-8 representations under GC stress. Sharing their fixture compilation reduced
the 22-test suite from 30.26s to approximately 4s. The
[reader tests](../src/test/java/javan/classfile/ClassFileReaderTest.java) preserve
invalid-offset errors, and [support tests](../src/test/java/javan/compat/JdkCallSupportTest.java)
check all 59 declared throwable parent edges and nine partial/malformed names.
These performance measurements do not certify another host or expand JDK support.

The clean full Maven verification succeeded with 7,212 tests, no failures/errors
and three Windows-specific skips on macOS. The focused reader, throwable and UTF-16
repeat passed all 649 tests. Scoped JaCoCo coverage was 94.5% line / 83.6% branch
overall, 96.5% / 92.1% for `ClassFileReader` and 99.7% / 94.5% for `JdkCallSupport`.
The overall advisory targets remain unmet. Java coverage of runtime source-string
emission does not measure execution of the generated C.

The 22 UTF-16 CLI tests also passed with the generated binaries compiled by LLVM
Clang with AddressSanitizer, UndefinedBehaviorSanitizer and leak detection enabled.
The native generation-2/3 package build passed with byte-identical generated C.
Archive validation, extracted `doctor`/help/version and five native malformed-class
boundary probes passed for `2026.10.30-SNAPSHOT` on macOS ARM64.
The full five-probe self-host sanitizer run passed with leak detection enabled,
41,541,932 allocations and six GC collections. Its final live allocation/byte and
root-frame counters were all zero. Component verification and CI evidence are
tracked in [PR #326](https://github.com/NanoNative/javan/pull/326).

## Stable Reachability Traversal

On 2026-12-24, main `71258328` was compared with `1a7f0fbe` through native
`javan check` and `javan build`. Reachability previously traversed the same method
graph again after receiver-type discovery reached a fixed point. It now retains
that final traversal and performs callback-flow analysis and diagnostic resolution
once, without repeating graph discovery. Earlier passes still discard their
provisional diagnostics. There is no new persistent cache or parallel execution.

Both compilers were built with JDK 25.0.4 and Apple Clang 21.0.0 on macOS ARM64
(Apple M1 Max, 64 GiB RAM), using default non-release C flags. They processed the
same frozen main snapshot: 473 classes, 468 reachable classes and 5,406 reachable
methods. Its sorted SHA-256 class-file manifest hash was
`1a1174d15d16fffc58aafda28f897c225a2566deb0b74e083fdcc874d1ae53a8`.
Commands used a 1 GiB managed heap and `/usr/bin/time -lp`:

```sh
JAVAN_HEAP_LIMIT_BYTES=1073741824 javan check input/classes --main javan.Main
JAVAN_HEAP_LIMIT_BYTES=1073741824 javan build input/classes --main javan.Main --output compiler-proof
```

| Workload | Before wall / CPU | After wall / CPU | Before / after peak RSS |
| --- | ---: | ---: | ---: |
| Full self-check, median of three | 288.25s / 287.99s | 272.75s / 272.50s | 5.03 / 5.01 GiB |
| Cold native self-build, one run each | 946.01s / 944.73s | 909.25s / 908.22s | 7.67 / 7.53 GiB |

Self-check wall and CPU time fell 5.4%. Cold build wall and CPU time fell 3.9%,
saving 37 seconds in this workload. Check pairs were interleaved, with candidate
first in the second pair. Baseline wall times were 283.17, 291.62 and 288.25 seconds;
candidate times were 269.73, 273.52 and 272.75 seconds. No owned heavy verification
ran during measurements, but the host was shared. One cold pair is not a universal
performance guarantee. Memory differences are small and not a separate guarantee.

All three pairs produced byte-identical call-graph, instantiated-types, diagnostics,
receiver-provenance, class-initialization, control-flow and reachability reports.
Both cold builds rebuilt all 66 objects, produced runnable compilers and emitted
byte-identical C sources. The
[CLI regression](../src/test/java/javan/CliCoreSemanticsIntegrationTest.java)
checks that dispatch refinement resolves provisional missing-target diagnostics.
[Repeated missing-dependency checks](../src/test/java/javan/CliIntegrationTest.java)
preserve real failures, and the
[public analyzer test](../src/test/java/javan/CoreBehaviorTest.java)
checks exact root, method and edge order, including repeat use with reversed roots.
Package and CI evidence is tracked in [PR #342](https://github.com/NanoNative/javan/pull/342).

## HTTP Request Root Handoff

On 2026-10-29, the existing `http-server-loopback` sanitizer fixture reproduced
`unknown array allocation` with main `13132ec8` on native Linux ARM64. With Clang
21.1.8, ASan/UBSan, a 65,536-byte managed heap and GC stress/safepoint interval 1,
the baseline failed on repetition 10. The JSON-only candidate emitted identical
C for this fixture, so the race predates that optimization.

The runtime now holds its recursive lock from request/exchange construction until
publication into registered roots. Socket reads and handler callbacks remain
outside that lock. Newly generated C passed 200 repetitions under the same Linux
settings, without emulation. The [CLI regression](../src/test/java/javan/CliNetworkIntegrationTest.java)
also checks 64 real POST requests with both client and server in the generated
program. This is stress evidence, not a deterministic scheduling guarantee.

The POST regression also exposed allocation-to-root handoff gaps in nonblocking
StringBuilder, request-body, URI and header helpers. Code generation now keeps
their results protected until assignment to a registered root. Blocking socket
operations retain their existing unlocked behavior.

The [StringBuilder concurrency regression](../src/test/java/javan/CliStringBuilderIntegrationTest.java)
mutates separate builders on two threads, including growth, insert, delete,
reverse, replacement, char arrays, length changes and trimming. With the prior
runtime, its generated program failed on the first Linux ASan/UBSan repetition.
Protecting buffer/length/terminator updates with the existing runtime lock passed
all 200 repetitions under the same small-heap GC stress settings.
The final combined runtime/codegen also passed 200 repetitions of the 64-request
POST program, totaling 12,800 requests, with ASan/UBSan and leak detection enabled.

## Test Worker Balance

CI-SHARD-01 was accepted on 2026-08-29 in the
[maintainer's record](https://github.com/NanoNative/javan/issues/250#issuecomment-5462791345).
[PR #260](https://github.com/NanoNative/javan/pull/260), commit `645bc6b`, retained six workers.

- [Before, run 33209516104](https://github.com/NanoNative/javan/actions/runs/33209516104): 6:53–10:19, a 3:26 spread.
- [After, run 33253247197](https://github.com/NanoNative/javan/actions/runs/33253247197): 7:14–9:07, a 1:53 spread.

The assignment uses 56 recorded class durations. Selectors remain deterministic, disjoint
and complete; worker count, concurrency and memory limits were unchanged.

## Release Asset Selection

On 2026-09-20, local changes based on main `0bd68804` corrected REL-ASSETS-01. The executable
workflow fixture first reproduced 19 failures: the wildcard included internal/stale files and
accepted missing, empty or wrong-version assets. After correction, all 21 cases passed, including
creation/upload failure propagation, existing releases and repeated uploads:

```sh
./mvnw -q -Dtest='javan.ReleasePackagingSurfaceTest#releaseUpload*' test
```

The test executes the workflow's publication body with a recording `gh` command, not GitHub.
This is local proof of [asset selection](specs/release.md#public-release-assets),
not package-content validation, remote CI evidence or release approval.

The initial full `./mvnw clean verify` run completed 7,087 tests in 28:41: one failure,
no errors and three skips. All 72 release surface tests passed. The failure was the existing
[socket linger expectation](#socket-linger-portability), corrected separately below.

The subsequent `./mvnw -Pquick verify` passed in 2:28: 4,595 tests, no failures or errors,
and three skips. Automatic compatibility refresh also passed without changing tracked reports.

## Socket Linger Portability

On the same 2026-09-20 working tree, macOS ARM64 with GraalVM CE 25.0.1 rejected
`Socket.setSoLinger(true, 65_536)` before JavaN ran. A standalone JVM program and native
socket-option probe reproduced the rejection. Java defines the maximum timeout as
[platform-specific](https://docs.oracle.com/en/java/javase/25/docs/api/java.base/java/net/Socket.html#setSoLinger(boolean,int)).

The test-only correction in [CliNetworkIntegrationTest](../src/test/java/javan/CliNetworkIntegrationTest.java)
requires either the exact clamped value on both runtimes or the specific setter failure on both;
it does not skip a platform or accept an unrelated error. A separate native pre-connection test
checks clamp boundaries and option reuse even where the OS rejects a large connected timeout.
Runtime behavior, dependencies and suite selection are unchanged.

The original focused test failed first. After correction, all three tests passed with no skips:

```sh
./mvnw -q -Dtest='javan.CliNetworkIntegrationTest#socketSoLinger*' test
```

The subsequent `./mvnw clean verify` passed in 25:49: 7,088 tests, no failures or errors,
and the same three skips. This includes all 101 network tests and 72 release surface tests.
Automatic compatibility refresh passed without changing tracked status reports. This is local
macOS evidence; Linux/Windows execution and remote candidate proof were not part of this run.

## Evidence Still Needed

An open issue can lag existing implementation: container digest-proof code exists while
issues [#115](https://github.com/NanoNative/javan/issues/115) and
[#263](https://github.com/NanoNative/javan/issues/263) remain open. No new container acceptance
is inferred here. Reconcile the exact artifact/run evidence before changing their status.

For new measurements, record the commit, public command, fixture, OS/architecture, toolchains,
resource conditions, result and remaining scope. Link the result from the owning requirement;
do not copy a passing count into several specs or treat it as current CI status.
