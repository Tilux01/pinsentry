# PinSentry — Technical & Academic Defense Documentation

**Title:** *Development of a Context-Aware Certificate Pinning and Tamper-Detection SDK for Android Financial Applications*

---

## 1. Executive Summary

Standard HTTPS on Android trusts every Certificate Authority (CA) in the device trust store. If an attacker installs a user CA (e.g., Burp Suite or mitmproxy), compromises the device with root or Frida, or repackages the APK, normal TLS connections can be intercepted or manipulated.

**PinSentry** pairs a reusable Kotlin Android SDK (`:lib` → `lib-release.aar`) with a 5-screen banking demo (`:demo` → `demo-debug.apk`) backed by Firebase Authentication and Cloud Firestore. Instead of static all-or-nothing blocking, PinSentry evaluates 11 runtime environment probes into a `0–100` risk score, maps that score to a `SecurityPolicy`, and enforces **SubjectPublicKeyInfo (SPKI)** certificate pinning on outbound HTTPS traffic.

---

## 2. System Architecture

```mermaid
flowchart TB
    App["Demo Banking App (:demo APK)"] --> SDK["PinSentry Kotlin SDK (:lib AAR)"]
    App --> FB["Firebase Auth & Cloud Firestore"]
    SDK --> Inspector["EnvironmentInspector (11 Probes)"]
    Inspector --> Engine["RiskEngine (0-100 Score)"]
    Engine --> Policy["SecurityPolicy (4 Risk Bands)"]
    Policy --> Net["SecureNetwork (HttpsURLConnection)"]
    Net --> TLS["PinnedTls & PinCheckingTrustManager"]
    TLS --> PinStore["PinStore (pinsentry.json + Overrides)"]
    SDK --> Log["EventLog (250-Event Ring Buffer)"]
```

### Modules & Key Artifacts

| Component | Location | Responsibility |
| --- | --- | --- |
| **SDK Module (`:lib`)** | `lib/src/main/kotlin/com/pinsentry/sdk/` | Kotlin SDK packaged as `lib/build/outputs/aar/lib-release.aar`. |
| **Pin & Baseline Config** | `lib/src/main/assets/pinsentry.json` | Expected APK signing SHA-256, trusted installers, and host SPKI pins (`api.github.com`). |
| **SDK Unit Tests** | `lib/src/test/kotlin/com/pinsentry/sdk/PinSentrySdkTest.kt` | JUnit tests verifying score bands, policies, wildcard pins, SPKI checks, and `EventLog`. |
| **Demo App (`:demo`)** | `demo/src/main/java/com/pinsentry/demo/` | Login, Signup, Dashboard, Send Money, Security Console, and Benchmark (`demo-debug.apk`). |
| **Firebase Backend** | `pinsentry-bank-261210` (`demo/google-services.json`, `firestore.rules`) | Email/Password auth and owner-scoped per-user Firestore balance & transaction ledger. |

---

## 3. Core Security Pillars

### 3.1 Runtime Tamper & Environment Detection

`EnvironmentInspector.collect()` evaluates 11 weighted indicators (OR-ed with active simulation flags from `PinSentry.simulate(flag)`), and `RiskEngine.evaluate()` sums triggered weights up to a cap of `100`:

| Signal Key | Weight | Detection Mechanism |
| --- | --- | --- |
| `signature` | `50` | SHA-256 of running APK signing certificate (`GET_SIGNING_CERTIFICATES` / `GET_SIGNATURES`) vs `expectedSignatures` in `pinsentry.json`. |
| `hook` | `35` | Scans `/proc/self/maps` for `frida`, `xposed`, `substrate`, or `magisk`. |
| `emulator` | `30` | Inspects `Build.FINGERPRINT`, `MODEL`, `HARDWARE`, `PRODUCT` and `/dev/qemu_pipe` / `/dev/socket/qemud`. |
| `root` | `25` | Checks common `su` / `Superuser.apk` / `daemonsu` paths and `Build.TAGS` (`test-keys`). |
| `proxy` | `25` | Checks `http.proxyHost` and `https.proxyHost` system properties. |
| `debugger` | `20` | Checks `Debug.isDebuggerConnected()`, `Debug.waitingForDebugger()`, and `TracerPid` in `/proc/self/status`. |
| `vpn` | `20` | Inspects `ConnectivityManager` active network capabilities for `TRANSPORT_VPN`. |
| `installer` | `10` | Compares `getInstallSourceInfo()` / `getInstallerPackageName()` against `trustedInstallers`. |
| `lock` | `10` | Checks `KeyguardManager.isDeviceSecure()`. |
| `devoptions` | `8` | Checks `Settings.Global.DEVELOPMENT_SETTINGS_ENABLED`. |
| `adb` | `6` | Checks `Settings.Global.ADB_ENABLED`. |

### 3.2 Context-Aware Policy Engine

`RiskLevel.fromScore(score)` classifies the total into four bands, mapped by `SecurityPolicy.forLevel(level)`:

| Level | Score Band | Pinning Mode | Backup Pins | Network (Login / Balance) | Sensitive Ops (Transfers) | Step-Up |
| --- | --- | --- | --- | --- | --- | --- |
| **TRUSTED** | `0–19` | `ENFORCE` | Allowed | Allowed | Allowed | No |
| **GUARDED** | `20–44` | `ENFORCE` | Allowed | Allowed | Allowed | No |
| **ELEVATED** | `45–69` | `ENFORCE` | Denied | **Allowed** | **Blocked** | Yes |
| **COMPROMISED** | `>= 70` | `ENFORCE` | Denied | **Blocked** | **Blocked** | Yes |

- **Risky network example (`ELEVATED`):** Enabling `proxy` (`+25`) + `vpn` (`+20`) produces `45`. Users can still sign in and **check their balance** on the Dashboard, while **Send Money is blocked** and backup pins are disabled.
- **Tampered device example (`COMPROMISED`):** Combining `root` (`+25`), `hook` (`+35`), and `debugger` (`+20`) produces `80`. Outbound traffic, login, signup, and transfers all fail closed.

### 3.3 SPKI Certificate Pinning Flow

```mermaid
sequenceDiagram
    participant App as TransferActivity
    participant Net as SecureNetwork
    participant TLS as PinCheckingTrustManager
    participant Host as api.github.com

    App->>Net: GET /zen
    Net->>Net: Check policy.isNetworkAllowed
    Net->>TLS: Open HttpsURLConnection with PinnedTls
    Host-->>TLS: Server X.509 Certificate Chain
    TLS->>TLS: 1. System X509TrustManager chain check
    TLS->>TLS: 2. SHA-256 SPKI hash of chain[0] and chain[1]
    alt Matches primary or allowed backup pin
        TLS-->>Net: Record PIN_MATCH / BACKUP_PIN
        Net-->>App: NetworkResult.ok (HTTP 200)
    else Mismatch in ENFORCE mode
        TLS-->>Net: Record PIN_MISMATCH & throw PinMismatchException
        Net-->>App: NetworkResult.pinRejected (Handshake aborted)
    end
```

- **Why SPKI hashing:** `PinCheckingTrustManager` hashes `certificate.publicKey.encoded` (SubjectPublicKeyInfo) with SHA-256 (supporting both hex and Base64 formats, with optional `sha256/` prefix). Certificates can be rotated without changing the pin if the underlying keypair is retained.
- **MITM simulation:** `ConsoleActivity` uses `PinStore.pinOverride("api.github.com", ...)` with an all-zero hash to simulate an untrusted proxy certificate and verify `PinMismatchException` aborts the connection.

---

## 4. Demo Application & Firebase Data Model

### Demo Screens

1. **`LoginActivity`** — Email/Password sign-in via `FirebaseRepo`; gates login on `policy.isNetworkAllowed()`.
2. **`SignupActivity`** — Creates a Firebase Auth user, generates a `4471xxxxxx` settlement number, and initializes `users/{uid}` in Cloud Firestore (`balanceKobo = 148260000`, i.e., `NGN 1,482,600.00`).
3. **`DashboardActivity`** — Syncs balance and recent transactions from Firestore; displays live session posture (`Synchronized`, `Read-only · Transfers blocked`, or `Restricted · Blocked`).
4. **`TransferActivity`** — Gates transfers on `policy.isSensitiveOpsAllowed()`; performs a pinned TLS `GET https://api.github.com/zen` check via `PinSentry.get().network()` before committing an atomic Firestore `WriteBatch` (balance debit + transaction record).
5. **`ConsoleActivity`** — Displays the `0–100` risk score, all 11 probes (tap any probe row to toggle simulation), pinned hosts, newest 10 `EventLog` entries, and `Hostile` / `Reset` / `MITM Test` actions.

### Firestore Security Rules (`firestore.rules`)

- **`users/{userId}`**: Owner-only `get`, `create`, and `update` (`request.auth.uid == userId`). `list` and `delete` are denied. `uid`, `email`, `customerNumber`, and `createdAt` are immutable; `balanceKobo` must be an integer in `0..1000000000`.
- **`users/{userId}/transactions/{txnId}`**: Owner-only `get`, `list`, and `create` with strict field validation (`amountKobo > 0`, 10-digit `account`). `update` and `delete` are denied (append-only ledger).

---

## 5. Verification, Performance & Honest Scope

### Automated Unit Tests & Builds

- **Unit tests (`:lib:testDebugUnitTest`):** `6/6` tests passed in `PinSentrySdkTest.kt` (`0` skipped, `0` failures).
- **Build outputs:**
  - `lib/build/outputs/aar/lib-release.aar` (`60K`)
  - `demo/build/outputs/apk/debug/demo-debug.apk` (`8.1M`)

### Measured Device Benchmarks (`evidence/pinsentry_bench.txt`)

Micro-benchmark latencies measured on an 8-core Android 16 (API 36, 256 MB heap) physical device:

| Operation | Samples (`n`) | Mean | p50 | p95 |
| --- | --- | --- | --- | --- |
| Pin store load (`pinsentry.json`) | `200` | `445 µs` | `214 µs` | `1,445 µs` |
| Environment signal collection | `300` | `90,582 µs` | `89,374 µs` | `94,167 µs` |
| Full `refresh()` | `300` | `90,238 µs` | `89,407 µs` | `93,927 µs` |
| Pin lookup for host | `5,000` | `2 µs` | `2 µs` | `3 µs` |
| Host wildcard match | `5,000` | `2 µs` | `2 µs` | `2 µs` |
| Event log record | `5,000` | `3 µs` | `3 µs` | `3 µs` |

- **Key architectural takeaway:** The TLS handshake hot path adds only `2 µs` (p50) for pin lookup, whereas full environment collection costs `~90 ms` and is therefore triggered on lifecycle/UI events rather than per packet. *(Note: `proxy` and `vpn` weights were tuned to `25` and `20` after the initial benchmark run so `proxy + vpn` reaches `ELEVATED` `45`.)*

### Defense Scope & Limitations

1. **Heuristic client hardening:** Client checks raise attacker cost but cannot stop kernel-level instrumentation on a fully compromised OS; production systems pair client SDKs with server-side attestation (e.g., Play Integrity).
2. **Pinning scope:** `SecureNetwork` pins app API calls routed through `PinSentry.get().network()`; the Firebase Android SDK manages its own internal transport.
3. **Baseline score sensitivity:** Development-configured devices with developer options, ADB debugging, or sideloaded installations report a non-zero resting baseline, whereas clean store-distributed builds start at `0` (`Trusted`).
