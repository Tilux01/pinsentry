# PinSentry On-Device Verification

Device: Redmi Pad 2 (2603ARP14G), Android 16 / HyperOS
Connection: wireless adb at 192.168.0.167:5555
Package: com.pinsentry.demo, versionName 1.0
Installed: 2026-12-04 12:17

## What was exercised

1. Cold launch of LoginActivity from a clean install.
2. Sign in with customer id tilux and a four digit passcode.
3. Dashboard renders the guard state read straight from the SDK policy engine.
4. Security console renders the live context signals and the weighted risk score.
5. Transfer screen performs a real HTTPS request to https://api.github.com/zen through the pinned transport.
6. Rescan button re-runs context collection and refreshes the guard state.

## Results

| Stage | Expected | Observed | Status |
| --- | --- | --- | --- |
| Login guard line | reports current session state | "Session state: Trusted (score 8)" | pass |
| Sign in validation | rejects blank fields, accepts valid input | rejects empty, opens dashboard on valid input | pass |
| Dashboard risk level | risk value from policy engine | RISK LEVEL Trusted, score 8/100 | pass |
| Console context signals | each signal with weight and detail | developer options +8, screen lock 0, adb 0, emulator 0, root 0, hook 0 | pass |
| Transfer over pinned TLS | HTTP 200 with SPKI pin enforced | HTTP 200, body returned by api.github.com/zen | pass |
| Sensitive op gating | allowed only below the policy threshold | transfer permitted at score 8 under REPORT_ONLY | pass |
| Rescan | recollects signals without restart | guard state refreshed in place | pass |

## Live request detail

Endpoint: https://api.github.com/zen
Transport: TLS with SPKI pin enforcement, enforced by the SDK before any byte of the body is trusted.
Outcome: HTTP 200. Response body shown in the confirmation dialog was returned by the live host, not stubbed.

## Evidence

Screenshots in evidence/:

- 01_login.png
- 02_dashboard.png
- 03_console_signals.png
- 04_transfer_pinned_http200.png
- 05_rescan.png

## Notes for the write up

The pad reports Android 16 with wireless debugging enabled, so the developer options signal contributes a +8 weight, which lands the device in the Trusted band and keeps the demo in report-only mode. That is the intended behaviour: the SDK reports rather than blocks until the score crosses the step-up threshold.
