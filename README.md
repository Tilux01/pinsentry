# PinSentry

Context-aware certificate pinning and tamper detection for Android financial apps. The Kotlin SDK scores the runtime environment, maps that score to a network and operations policy, and enforces SPKI pinning on outbound HTTPS requests routed through it.

The project contains two modules:

| Module | Type | Purpose |
| --- | --- | --- |
| `lib` | Kotlin Android library (`com.pinsentry.sdk`) | The SDK. Produces `lib-release.aar`. |
| `demo` | Android app (`com.pinsentry.demo`) | Banking demo (Login, Signup, Dashboard, Transfer, Security Console) backed by Firebase Auth & Cloud Firestore. |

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

Unit tests:

```
~/Android/gradle-8.9/bin/gradle :lib:testDebugUnitTest
```

## Integration

### 1. Initialise once, in `Application.onCreate`

```kotlin
val config = PinSentryConfig()
    .assetName("pinsentry.json")
    .logCapacity(300)
    .verbose(true)

PinSentry.init(this, config)
```

`PinSentry.init(Context)` uses the defaults: asset `pinsentry.json`, log capacity `250`, verbose `true`.

### 2. Gate actions on the current policy

```kotlin
val report = PinSentry.get().refresh()
val policy = PinSentry.get().policy()

if (!policy.isNetworkAllowed) {
    // hard block on Compromised devices
}
if (!policy.isSensitiveOpsAllowed) {
    // allow balance viewing (Elevated), but block money transfers
}
```

`isBackupPinsAllowed` and `pinningMode` are also exposed so the host app can render its own reasoning.

### 3. Route traffic through the pinning network layer

```kotlin
val result = PinSentry.get().network()
    .get("https://api.example.com/v1/accounts", headers)

val transfer = PinSentry.get().network()
    .post("https://api.example.com/v1/transfer", json, "application/json", headers)

if (result.isPinFailure) { /* chain did not match pin: treat as MITM */ }
if (result.isBlocked)    { /* policy refused the request before it left the app */ }
```

### 4. Or wire pinning straight into any OkHttp or HttpsURLConnection client

```kotlin
val factory = PinnedTls.factoryFor(host, pin, PinningMode.ENFORCE, true, log)
```

`PinnedTls.flush()` clears the per-connection socket factory cache.

## Pin configuration

`lib/src/main/assets/pinsentry.json` is merged into the host APK. Replace it with your production baseline:

```json
{
  "appId": "com.example.bank",
  "expectedSignatures": ["<sha256 of your signing certificate>"],
  "trustedInstallers": ["com.android.vending", "com.google.android.packageinstaller"],
  "pins": [
    {
      "host": "api.example.com",
      "includeSubdomains": true,
      "primary": ["<sha256 hex or base64 SPKI>"],
      "backup": ["<sha256 hex or base64 SPKI>"]
    }
  ]
}
```

Rules applied by the store:

- Host match is exact, or suffix match when `includeSubdomains` is true.
- `primary` must contain at least one hash (hex SHA-256 or Base64 SHA-256, with optional `sha256/` prefix). `backup` is only consulted when the active policy allows backup pins (`Trusted` and `Guarded` only).
- `expectedSignatures` is compared against the running APK signature. A mismatch raises the score by 50 on its own.
- `trustedInstallers` is checked against `getInstallSourceInfo`. Sideload installs add 10.

## Risk signals

| Flag | Weight | Meaning |
| --- | --- | --- |
| `signature` | 50 | APK signing certificate differs from the baseline |
| `hook` | 35 | Frida, Xposed, Substrate, or Magisk artefacts present |
| `emulator` | 30 | Emulator or virtual device fingerprints |
| `root` | 25 | `su` binary or `test-keys` build |
| `proxy` | 25 | Global HTTP proxy configured |
| `debugger` | 20 | Debugger attached to the process |
| `vpn` | 20 | VPN transport active |
| `installer` | 10 | Installed by an untrusted source |
| `lock` | 10 | No secure lock screen set |
| `devoptions` | 8 | Developer options enabled |
| `adb` | 6 | ADB debugging enabled |

Levels: `TRUSTED` below 20, `GUARDED` from 20, `ELEVATED` from 45, `COMPROMISED` from 70.

Policy per level:

| Level | Pinning | Backup pins | Network | Sensitive ops | Step-up |
| --- | --- | --- | --- | --- | --- |
| Trusted | Enforce | Allowed | Allowed | Allowed | No |
| Guarded | Enforce | Allowed | Allowed | Allowed | No |
| Elevated | Enforce | Denied | Allowed | Denied | Yes |
| Compromised | Enforce | Denied | Denied | Denied | Yes |

## Firebase setup (Demo App)

The demo app includes placeholder config at `demo/google-services.json`, `firebase.json`, and `firestore.rules`. Before running live Firebase Auth & Firestore in production/demo:

1. Replace `demo/google-services.json` with your Firebase Android app config (`com.pinsentry.demo`).
2. Enable **Email/Password** authentication in Firebase Auth and deploy `firestore.rules`.

## Demo app

- **Login & Signup**: Email/password authentication via Firebase Auth, gated on device integrity (`Network` allowed).
- **Dashboard**: Displays balance and transaction history synced from Cloud Firestore (`users/{uid}` and `users/{uid}/transactions`), remaining readable in `Elevated` read-only mode.
- **Send Money**: Blocks transfers on `Elevated` or `Compromised` devices; when permitted, verifies `api.github.com` over pinned TLS before recording the transfer in Firestore.
- **Security Console**: Shows all 11 probes (tap any probe to toggle simulation), pinned hosts, live event log, `Hostile` / `Reset` / `MITM Test` actions.
