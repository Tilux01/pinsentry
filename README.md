# PinSentry

Context-aware certificate pinning and tamper detection for Android financial apps. The library scores the runtime environment, maps that score to a network policy, and applies SPKI pinning to every outbound HTTPS request the host app makes through it.

The project contains two modules:

| Module | Type | Purpose |
| --- | --- | --- |
| `lib` | Android library (`com.pinsentry.sdk`) | The SDK. Produces `lib-debug.aar`. |
| `demo` | Android app (`com.pinsentry.demo`) | Banking demo, console, attack simulation panel, evidence capture. |

## Build

```
export JAVA_HOME=~/Android/jdk17
~/Android/gradle-8.9/bin/gradle :lib:assembleRelease :demo:assembleDebug
```

Artifacts:

```
lib/build/outputs/aar/lib-release.aar
demo/build/outputs/apk/debug/demo-debug.apk
```

## Integration

### 1. Initialise once, in `Application.onCreate`

```java
PinSentryConfig config = new PinSentryConfig()
        .assetName("pinsentry.json")
        .logCapacity(300)
        .verbose(true);

PinSentry.init(this, config);
```

`PinSentry.init(Context)` uses the defaults: asset `pinsentry.json`, log capacity 200, verbose off.

### 2. Gate sensitive actions on the current policy

```java
RiskReport report = PinSentry.get().refresh();
SecurityPolicy policy = report.getLevel() == null ? null : PinSentry.get().policy();

if (!policy.isSensitiveOpsAllowed()) {
    // offer step-up auth, read-only mode or a hard block
}
if (policy.isStepUpRequired()) {
    // require re-authentication before transfer
}
```

`isNetworkAllowed()`, `isBackupPinsAllowed()` and `getPinningMode()` are also exposed so the host app can render its own reasoning.

### 3. Route traffic through the pinning network layer

```java
NetworkResult result = PinSentry.get().network()
        .get("https://api.example.com/v1/accounts", headers);

NetworkResult transfer = PinSentry.get().network()
        .post("https://api.example.com/v1/transfer", json, "application/json", headers);

if (result.isPinFailure()) { /* chain did not match pin: treat as MITM */ }
if (result.isBlocked())    { /* policy refused the request before it left the app */ }
```

### 4. Or wire pinning straight into any OkHttp or HttpsURLConnection client

```java
SSLSocketFactory factory = PinnedTls.factoryFor(host, pin, PinningMode.NORMAL, true, log);
```

`PinnedTls.flush()` clears the per connection socket factory cache.

## Pin configuration

`lib/src/main/assets/pinsentry.json` is merged into the host APK. Replace it with the production baseline:

```json
{
  "appId": "com.example.bank",
  "expectedSignatures": ["<sha256 of your signing certificate>"],
  "trustedInstallers": ["com.android.vending", "com.google.android.packageinstaller"],
  "pins": [
    {
      "host": "api.example.com",
      "includeSubdomains": true,
      "primary": ["<base64 sha256 SPKI>"],
      "backup": ["<base64 sha256 SPKI>"]
    }
  ]
}
```

Rules applied by the store:

- Host match is exact, or suffix match when `includeSubdomains` is true.
- `primary` must contain at least one hash. `backup` is only consulted when the active policy allows backup pins (Trusted and Guarded only).
- `expectedSignatures` is compared against the running APK signature. A mismatch raises the score by 50 on its own, which is enough to reach Compromised.
- `trustedInstallers` is checked against `getInstallSourceInfo`. Sideload installs add 10.

## Risk signals

| Flag | Weight | Meaning |
| --- | --- | --- |
| `signature` | 50 | APK signing certificate differs from the baseline |
| `hook` | 35 | Frida, Xposed or Substrate artefacts present |
| `emulator` | 30 | Emulator or virtual device fingerprints |
| `root` | 25 | su binary, test-keys build or writable system paths |
| `debugger` | 20 | Debugger attached to the process |
| `proxy` | 15 | Global HTTP proxy configured |
| `installer` | 10 | Installed by an untrusted source |
| `lock` | 10 | No secure lock screen set |
| `devoptions` | 8 | Developer options enabled |
| `vpn` | 8 | VPN transport active |
| `adb` | 6 | ADB debugging enabled |

Levels: `TRUSTED` below 20, `GUARDED` from 20, `ELEVATED` from 45, `COMPROMISED` from 70.

Policy per level:

| Level | Pinning | Backup pins | Network | Sensitive ops | Step-up |
| --- | --- | --- | --- | --- | --- |
| Trusted | Strict | Allowed | Allowed | Allowed | No |
| Guarded | Strict | Allowed | Allowed | Allowed | No |
| Elevated | Strict | Denied | Allowed | Denied | Yes |
| Compromised | Strict | Denied | Denied | Denied | Yes |

## Public API

`PinSentry`

```
init(Context, PinSentryConfig) / init(Context) / get() / isInitialised()
config() / pins() / events() / policy() / currentPolicy() / network()
report() / refresh() / pinFor(host)
simulate(flag) / clearSimulations() / simulations()
clearOverrides() / log(category, outcome, detail) / eventsSnapshot()
```

`PinStore`

```
load(Context, assetName) / empty() / all() / forHost(host)
pinOverride(host, hashes) / clearOverrides() / hasOverrides()
expectedSignatures() / isTrustedInstaller(installer)
```

`RiskReport`

```
getScore() / getLevel() / getSignals() / getComputedAt() / summary()
```

`SecurityPolicy`

```
forLevel(level) / getLevel() / getPinningMode() / isBackupPinsAllowed()
isNetworkAllowed() / isSensitiveOpsAllowed() / isStepUpRequired() / describe()
```

`NetworkResult`

```
ok(status, body) / error(msg) / pinRejected(msg) / blocked(msg)
isSuccess() / getStatus() / getBody() / getError() / isPinFailure() / isBlocked()
```

`EventLog`

```
addListener(listener) / removeListener(listener)
record(category, outcome, detail) / snapshot() / clear()
```

`SecureNetwork`

```
get(url, headers) / post(url, body, contentType, headers)
```

`PinnedTls`

```
factoryFor(host, pin, mode, allowBackup, log) / flush()
```

## Demo app

- Login, dashboard and transfer screens. The transfer screen is blocked or gated by the live policy.
- Console screen with the signal breakdown, score, event log and `pinsentry.json` baseline.
- Attack simulation panel toggles every signal so the level transition can be demonstrated live.
- `--ez bench true` on the launcher activity runs the micro-benchmark suite and writes `pinsentry_bench.txt` to the app external files directory.

## Scope

PinSentry hardens the client. It does not replace server side controls, TLS 1.3 enforcement, or attestation. Checks are heuristic: they raise cost, they do not make a determined attacker impossible. See `.Tilux/THREAT_MODEL.md` for the assumptions.
