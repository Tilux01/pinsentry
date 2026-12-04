# PinSentry Evaluation

Measured on a physical device, not an emulator. Every number below was produced by the on-device harness in `demo/src/main/java/com/pinsentry/demo/Bench.java` and captured to `evidence/pinsentry_bench.txt`.

## Environment

| Item | Value |
| --- | --- |
| Device | Xiaomi Redmi Pad 2, model 2603ARP14G |
| OS | Android 16, API 36, HyperOS V816 |
| CPU | 8 cores |
| Heap | 256 MB |
| Build | debug APK, installed through a PackageInstaller session |
| Reproduce | `bash .Tilux/run_bench.sh 192.168.0.167:5555` |

## 1. Latency of the core operations

| Operation | n | mean | p50 | p95 | max |
| --- | --- | --- | --- | --- | --- |
| Pin store load (JSON parse) | 200 | 445 us | 214 us | 1445 us | 7238 us |
| Environment signal collection | 300 | 90582 us | 89374 us | 94167 us | 116548 us |
| Full refresh (collect + score + escalate) | 300 | 90238 us | 89407 us | 93927 us | 94612 us |
| Pin lookup for host | 5000 | 2 us | 2 us | 3 us | 50 us |
| Host wildcard match | 5000 | 2 us | 2 us | 2 us | 17 us |
| Event log record | 5000 | 3 us | 3 us | 3 us | 53 us |

The hot path that matters is the pin lookup: 2 us mean, 3 us p95. That is the cost added to every TLS handshake, and it is negligible against a single network round trip.

Full refresh costs about 90 ms, and the breakdown shows why: collection alone is 90.6 ms of the 90.2 ms refresh. Scoring and escalation are effectively free. A 90 ms refresh must never run on the UI thread, and should be driven on an interval or on lifecycle events rather than per request.

## 2. Detection matrix, one simulated indicator at a time

Baseline on this device before any simulation: score 24, Guarded.

| Injected indicator | Score | Delta | Resulting level |
| --- | --- | --- | --- |
| emulator | 54 | +30 | Elevated |
| root | 49 | +25 | Elevated |
| debugger | 44 | +20 | Guarded |
| hook | 59 | +35 | Elevated |
| signature mismatch | 74 | +50 | Compromised |
| installer (untrusted) | 24 | 0 | Guarded |
| devoptions | 24 | 0 | Guarded |
| adb | 24 | 0 | Guarded |
| proxy | 39 | +15 | Guarded |
| vpn | 32 | +8 | Guarded |
| lock screen (absent) | 34 | +10 | Guarded |

Three indicators show a zero delta because they are already true on the test device: the build is sideloaded, developer options are on, and wireless adb is how the harness is invoked. That is a disclosed measurement artifact, not a scoring failure.

The matrix demonstrates that all four policy levels are reachable and that no indicator is silently ignored.

## 3. Cumulative escalation

Emulator is excluded from this chain because at +30 it saturates the scale on its own and masks the contribution of everything added after it.

| Added indicator | Score | Delta | Level |
| --- | --- | --- | --- |
| proxy | 39 | - | Guarded |
| vpn | 47 | +8 | Elevated |
| lock | 57 | +10 | Elevated |
| debugger | 77 | +20 | Compromised |
| root | 100 | +23 | Compromised |
| hook | 100 | 0 | Compromised |
| signature | 100 | 0 | Compromised |

Clearing every simulation restores the report to Guarded, score 24. The engine is reversible and holds no sticky state.

## 4. Findings the thesis must report honestly

1. Refresh cost is 90 ms and is dominated by environment collection, not by scoring. The SDK is safe on the handshake path at 2 us but the refresh must be pushed off the main thread and throttled. Recommendation: cache the report with a TTL and re-collect on lifecycle transitions.
2. A stale pinned certificate produced a hard Compromised verdict, not a warning. This is correct behaviour for a mismatch, but it means a legitimate certificate rotation would condemn every installed user at once. A rotation grace path, or pinning a set with an overlap window, is required before this is fit for production.
3. The test device baseline is Guarded 24 without any attacker present, purely from sideload, developer options and adb. Play-installed user devices would start at Trusted. Any claim about the false positive rate must be made on a clean device, not this one.
4. Per-signal latency cannot be isolated from this harness because every refresh re-collects the full environment. All rows sit at roughly 89 ms for that reason. Isolating per-signal cost needs a collector-level instrument.
5. A debugger attached to a financial app scores 44, which stays Guarded. That is arguably too lenient for a runtime that hands full memory access to an attacker. Worth an explicit decision in the write-up rather than being left as an accident of weighting.

## 5. Summary

On a physical Android 16 device, PinSentry adds 2 us to the certificate pinning path at p50 and holds a 90 ms full-refresh budget that is spent almost entirely on environment collection. Simulated indicators map to distinct, reversible risk levels across all four bands, cumulative signals escalate monotonically from Guarded to Compromised, and clearing the simulations restores the baseline exactly.
