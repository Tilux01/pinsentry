# Sentry Bank demo app: UI redesign spec

> **For the AI assistant reading this file.** You are a senior Android UI engineer working inside the existing PinSentry project. Your job is to restyle the **demo app** (`com.pinsentry.demo`) so it matches the approved mockups in this pack **exactly**: layout, spacing, colors, type sizes and wording. The mockups are final and approved. Do not redesign, "improve" or add features beyond this document. When this document and the mockups disagree, the mockups win on looks and this document wins on behavior. When the existing code can't supply something a screen needs, stop and ask instead of inventing it.

---

## 0. What's in this pack

| Path | What it is | How to use it |
|---|---|---|
| `UI-REDESIGN-SPEC.md` | This file. Rules, tokens, components, every screen. | Read fully before writing code. |
| `mockups/*.png` | Approved screens at 2× (780×1688 px = a 390×844 dp phone). | The visual target. Compare against each screen when done. |
| `mockup-html/*.html` | The same screens as plain HTML with inline styles. | **Exact values**: open the file to read the precise sizes, colors, radii and copy. 1 CSS px = 1 dp; font px = sp. |

Screens, in order:

| # | File | Screen | Existing code |
|---|---|---|---|
| 01 | `01-sign-in` | Sign in | `LoginActivity`, `activity_login.xml` |
| 02 | `02-create-account` | Create account | `SignupActivity`, `activity_signup.xml` |
| 03 | `03-home-safe` | Home, phone safe | `DashboardActivity`, `activity_dashboard.xml` |
| 04 | `04-home-limited` | Home, limited mode | same, different state |
| 05 | `05-send-money` | Send money | `TransferActivity`, `activity_transfer.xml` |
| 06 | `06-send-money-paused` | Send money, paused | same, different state |
| 07 | `07-safety-check` | Safety check | `ConsoleActivity`, `activity_console.xml` |
| 08 | `08-test-hacked-phone` | Test: hacked phone | same, "Hostile" simulation on |
| 09 | `09-test-fake-server` | Test: fake bank server | result of the existing MITM test |
| 10 | `10-account` | Account | **new screen** (simple, see §6.10) |

---

## 1. Hard rules (never break these)

1. **Do not touch the SDK.** Nothing in `com.pinsentry.sdk` changes: not `EnvironmentInspector`, `RiskEngine`, `SecurityPolicy`, `PinCheckingTrustManager`, `SecureNetwork`, `PinStore`, the scores or the policies. This is a UI job only. If a screen seems to need SDK changes, stop and ask.
2. **Keep the architecture.** Same activities, same Firebase login (`FirebaseRepo`), same ledger (`DemoLedger`), same benchmark (`Bench`). Restyle the XML layouts, strings, colors, drawables and small bits of view code. Keep XML views; don't migrate to Compose.
3. **No new features** except what this document lists: the Account screen (§6.10), the result screen for the fake-server test (§6.9), the show/hide balance toggle and the show/hide password toggle. **No "forgot password".**
4. **Light theme only.** Force the light theme (`Theme.Material3.Light.NoActionBar` or the project's existing Material 3 light parent). The current dark hero header goes away everywhere.
5. **All copy goes in `res/values/strings.xml`.** Use the exact wording from §5 and the mockups. No jargon anywhere a normal user can see (see the banned-words list in §5).
6. **Touch targets are at least 48 dp** (the mockups draw 44 px; round up to 48 dp on Android).
7. **Status is never color only.** Every safety state shows an icon plus words.
8. **Don't break what works:** every existing flow (sign in, sign up, rescan, Hostile simulation, MITM test, clearing simulations, transfers, benchmark, sign out) must still work after the restyle.

---

## 2. Design tokens

Put these in `res/values/colors.xml`, `dimens.xml` and `themes.xml`, and use them by name. Don't hard-code hex values in layouts.

### Colors
| Token | Hex | Use |
|---|---|---|
| `bg` | `#F5F6F8` | Screen background (all signed-in screens) |
| `surface` | `#FFFFFF` | Cards, inputs, bottom bar, sign-in/sign-up background |
| `border` | `#E4E7EC` | Card borders, bottom-bar top line |
| `border_input` | `#D0D5DD` | Input borders, secondary button border, disabled button fill |
| `divider` | `#F2F4F7` | Lines between list rows |
| `ink` | `#101828` | Main text |
| `ink_2` | `#344054` | Field labels, secondary strong text |
| `muted` | `#475467` | Secondary text, inactive tab icons/labels |
| `placeholder` | `#667085` | Input hints |
| `brand` | `#0B1F4D` | Primary buttons, balance card, active tab, logo tile |
| `brand_soft` | `#DCE3F5` | Avatar circle |
| `link` | `#1D3FA8` | Text links, focused input border, icon tint in tiles |
| `link_soft` | `#E8EDFB` | Icon tile background |
| `on_brand_muted` | `#C7D2EE` | Secondary text on the navy balance card |
| `safe` | `#067647` | Safe icon circle, score ring, "Low risk" |
| `safe_bg` / `safe_border` / `safe_text` | `#ECFDF3` / `#ABEFC6` / `#054F31` | Safe status card |
| `warn` | `#B54708` | Limited icon circle, warning icons |
| `warn_bg` / `warn_border` / `warn_text` | `#FFFAEB` / `#FEDF89` / `#7A2E0E` | Limited status card |
| `warn_points` | `#93370D` | "+10" points text on warnings |
| `warn_button_border` | `#F7B27A` | Outline button inside the amber card |
| `danger` | `#B42318` | Locked ring, "Locked", sign-out text |
| `danger_bg` / `danger_border` | `#FEF3F2` / `#FDA29B` | Danger icon circles, sign-out border |
| `test_banner` | `#101828` | "TEST" banner background (white text) |

### Type (font: **Inter**, via `res/font` downloadable fonts or bundled TTF; fallback `sans-serif`)
| Style | Size / line height | Weight | Use |
|---|---|---|---|
| `display` | 30 / 36 sp | Bold (700) | "Welcome back", "Create your account" |
| `money` | 32 / 38 sp | Bold | Balance on the home card |
| `title` | 20-24 sp | Bold | Screen titles ("Send money", "Account") |
| `card_title` | 16-17 sp | Bold | Status card headline |
| `body` | 15-16 / 22-24 sp | Regular | Paragraphs, inputs |
| `label` | 14 sp | SemiBold (600) | Field labels |
| `row_title` | 15 sp | SemiBold | List row titles |
| `small` | 13 sp / 18 sp | Regular | Row subtitles, helper text |
| `tab` | 12 sp | Medium (500); active: Bold | Bottom-bar labels |

**Nothing smaller than 12 sp anywhere.** The old 11 sp pills are gone.

### Spacing and shape
- Screen side padding: **20 dp** on signed-in screens, **24 dp** on sign in / sign up.
- Gaps: 8 / 12 / 16 / 20 / 24 dp (read exact gaps from the HTML).
- Radius: inputs and buttons **12 dp**; cards **16 dp**; balance card **20 dp**; pills fully round.
- Inputs: 52 dp tall, 1 dp `border_input` border, 16 dp inner padding; focused: 2 dp `link` border.
- No shadows or elevation on cards; a 1 dp `border` line instead. Flat and clean.

---

## 3. Shared components

Build each once and reuse it.

1. **Primary button.** 52 dp tall, full width, `brand` fill, white 16 sp SemiBold text, 12 dp radius. Disabled: `border_input` fill, `ink_2` text.
2. **Secondary button.** Same size, `surface` fill, 1 dp `border_input` border, `ink` text.
3. **Text field.** Label above (14 sp SemiBold `ink_2`, 8 dp gap), 52 dp input. The password field has a trailing 48 dp eye button that toggles visibility (content description "Show password" / "Hide password").
4. **Status card.** Three variants, driven by the policy result (see §4):
   - **Safe:** `safe_bg`, `safe_border`, 40 dp `safe` circle with a white check, title "Your phone is safe", text "All features are on.", chevron, whole card tappable → Safety check.
   - **Limited:** `warn_bg`, `warn_border`, 40 dp `warn` circle with a white "!", title "Limited mode", text "You can check your balance. Sending money is paused.", then a **Why:** line naming the top active finding in plain words (§5), then two 48 dp buttons: **Check again** (filled `warn_text`) runs the existing rescan; **How to fix** (outline) opens Safety check.
   - **Locked:** same layout as Limited in `danger` colors, title "Phone locked for safety", text "Sign-in, balance and transfers are locked.", buttons "Check again" and "How to fix".
5. **List row.** 32 dp round icon tile + title (15 sp SemiBold) + subtitle (13 sp `muted`) + optional right text or chevron. Rows sit in one white card with 1 dp `divider` lines between them.
6. **Bottom navigation.** Replace the floating dock (`include_bottom_dock.xml` / `DockHelper`) with a standard **`BottomNavigationView`**: 80 dp tall, white, 1 dp top border, 4 items **with labels always shown**: **Home · Send · Safety · Account**. Active item: `brand` icon + bold label. It sits **below** the content; content must never scroll under it or be covered by it.
7. **Score ring.** 92 dp circle, 9 dp stroke, `#EAECF0` track, progress colored by state (safe/warn/danger), number (26 sp Bold) + "of 100" (12 sp) centered. `CircularProgressIndicator` with `trackThickness` is fine.
8. **TEST banner.** 40 dp tall, `test_banner` fill, white text, a small white "TEST" pill on the left. Shown while any simulation is active.

---

## 4. Mapping the SDK's result to what the user sees

Drive every status from the **policy decision the app already gets from the SDK**, not from the raw number:

| What the policy allows | UI state | Ring color / verdict | Status card |
|---|---|---|---|
| Everything allowed | **Safe** | `safe`, "Low risk" | Safe |
| Balance yes, transfers no (e.g. Elevated) | **Limited** | `warn`, "Medium risk" | Limited |
| Everything blocked (Compromised) | **Locked** | `danger`, "Locked" | Locked |

- The score number still shows (it's the SDK's real score).
- **Sign in when Locked:** the Sign in button is disabled and the bottom card turns into the red Locked card. That's the design doc's rule ("clearly tampered → logging in blocked").
- **Send money when not Safe:** show screen 06 (the paused card) **instead of** the form. Re-check the policy when the user taps **Send money** too, not only when the screen opens.

---

## 5. Words

### Copy changes (old → new)
| Where | Old | New |
|---|---|---|
| Login header | "PinSentry Vault", "Zero-trust mobile settlement" | *(removed)* "Sentry Bank" logo row + "Welcome back" + "Sign in to see your balance and send money." |
| Login | "Sign in" section title, "Create account" link top-right | "New to Sentry Bank? **Create account**" under the button |
| Login footer | "Certificate pinning, tamper detection and root blocking run on every session." | Status card: "**This phone is safe to use.** We check it every time you open the app." |
| Everywhere | "Console" | "Safety check" |
| Everywhere | "+" / "Run Benchmark" | "Speed test" (Account screen only) |
| Status pills | "Guarded · Synchronized", "Checking device context", "Synchronized" | *(removed)*, replaced by the status card |
| Home | "Settlement 1" | "Account 4471 0093 2048" (the real account number) |
| Home | "Good day · Risk 0/100" | "Good morning / afternoon / evening" + first name |
| Home | "Security posture", "TLS Pinning · Report only · Permitted", "On-device benchmark" | *(removed from Home)* |
| Home | "Recent activity · Empty", "No transfers yet. Authorising a transfer writes the first entry here." | "Recent activity" + "No transfers yet" + "Money you send will show up here." |
| Send | "Available to send", "api.github.com · Pinned TLS", "Channel verified", "SPKI verified" | "Available ₦…" row + footer "Secure connection to Sentry Bank confirmed" |
| Send | "Beneficiary name" | "Recipient name" |
| Send | "Narration" / "What is this payment for?" | "What's it for? (optional)" / "e.g. Rent for May" |
| Send | "Authorise transfer" | "Send money" |
| Send blocked | "Channel policy" + red monospace "Risk level is Elevated (69/100)…" | Screen 06 card: "Sending is paused on this phone" + plain reason |
| Console | "Security console", "Context signals · 11 probes · tap to toggle" | "Safety check", "N things to look at", "N checks passed" |
| Console | "Hostile" | "Pretend this phone is hacked" |
| Console | "MITM Test" | "Pretend a fake bank server" |
| Console | "Clear simulated flags" icon | "End test and unlock" button (on the test screen) |
| Console | "Pinned hosts", "Event log" on the main screen | Moved behind **Technical details** |
| Signup | "New Settlement Vault", "Your details", "Have an account?" | "Create your account", "It takes about a minute.", "Already have an account? **Sign in**" |
| Signup | Confirm password field | *(removed)*; use the eye toggle instead |
| Signup helper | "Minimum 6 characters" (as hint) | Helper text under the field: "At least 6 characters." |

**Banned on any normal screen:** TLS, SPKI, pin/pinning, MITM, probe, signal, context, posture, settlement, vault, zero-trust, hostile, instrumentation, baseline, channel, narration, authorise, report only, permitted, enforce. (These may appear on the **Technical details** screen only.)

### The 11 checks in plain words
Use these titles and subtitles in the Safety check lists. "Problem" is shown when the check fails, "OK" when it passes (the passed list is behind "N checks passed").

| SDK check | Problem title / subtitle | OK title |
|---|---|---|
| Emulator environment | "Not a real phone" / "Running on an emulator" | "Real phone" |
| Root access | "Phone is rooted" / "Its built-in protections are removed" | "Not rooted" |
| Debugger attached | "Debugger attached" / "Someone could watch the app running" | "No debugger" |
| Instrumentation framework | "Hacking tool found" / "A tool that can change how apps behave" | "No hacking tools" |
| APK signature baseline | "App has been modified" / "It isn't the original Sentry Bank app" | "Genuine app" |
| Installer source | "Installed from a file" / "Not from the Play Store" | "Installed from a trusted store" |
| Developer options | "Developer options are on" / "Settings › System › Developer options" | "Developer options off" |
| ADB debugging | "USB debugging is on" / "Turn off when not plugged in to a computer" | "USB debugging off" |
| HTTP proxy configured | "Traffic goes through a proxy" / "Someone could read your connection" | "No proxy" |
| VPN transport active | "VPN is on" / "Your connection goes through another server" | "No VPN" |
| Device lock screen | "No screen lock" / "Set a PIN, pattern or fingerprint" | "Screen lock set" |

Simulated checks keep these words and add nothing else; the TEST banner already says it's a test. The points ("+10") stay at the right of each problem row in `warn_points` (or `danger` on the test screen).

The **Why:** line on Home and the **Found:** line on the paused screen use the problem title of the highest-scoring active check, lower-cased after the colon (e.g. "Found: developer options are on.").

---

## 6. Screens

Read each screen's HTML for exact values. Below is the structure, top to bottom, plus behavior.

### 6.1 Sign in (`01-sign-in`)
White background, 24 dp sides, 56 dp top.
1. Logo row: 40 dp `brand` rounded tile with a white shield-check icon + "Sentry Bank" (18 sp Bold).
2. 48 dp gap → "Welcome back" (`display`) → "Sign in to see your balance and send money." (16 sp `muted`).
3. Email field, Password field (with eye toggle), **Sign in** primary button.
4. "New to Sentry Bank? **Create account**" (centered, link → Sign up).
5. Pushed to the bottom: status card in compact form (safe / limited / locked from §4), tappable → Safety check.
- **Removed:** dark hero, Console/benchmark/Sign up pill row, status pill, top-right console icon, the old footer.
- Errors: show Firebase errors as red helper text under the relevant field, in plain words ("Wrong email or password.", "No internet connection. Try again.").
- **Also fix sign-in itself** (it fails in the current demo); see the developer brief.

### 6.2 Create account (`02-create-account`)
White, back arrow (48 dp, → Sign in), "Create your account", "It takes about a minute.", Full name, Email, Password (+ eye, + helper "At least 6 characters."), **Create account** button, "Already have an account? **Sign in**". No bottom bar.

### 6.3 Home, safe (`03-home-safe`)
`bg` background, 20 dp sides, bottom bar (Home active).
1. "Good morning" (14 sp `muted`) + first name (20 sp Bold); 44 dp initials avatar on the right (decorative).
2. Status card (Safe variant).
3. Balance card: `brand` fill, 20 dp radius, "Available balance" + eye toggle (hides the amount as "₦ ••••••", remembered in SharedPreferences), amount in `money`, "Account 4471 0093 2048".
4. Two action tiles in a 2-column grid: **Send money** → Send; **Safety check** → Safety check.
5. "Recent activity" + list from `DemoLedger` (row: recipient name, date, "-₦25,000.00"), or the empty card shown in the mockup.

### 6.4 Home, limited (`04-home-limited`)
Same screen with the **Limited** status card. The Send money tile shows a small "🔒 Paused" pill (use a lock icon, not an emoji) and its icon goes grey; tapping it opens screen 06. A Locked state uses the red card, and the balance card shows "Balance hidden while the phone is locked."

### 6.5 Send money (`05-send-money`)
Back arrow + "Send money" title, bottom bar (Send active).
1. White row: "Available" ↔ "₦1,482,600.00".
2. Recipient name, Account number (numeric, max 10), Amount (60 dp tall, 2 dp `link` border when focused, "₦" prefix, 22 sp Bold), What's it for? (optional).
3. **Send money** primary button.
4. Footer: lock icon + "Secure connection to Sentry Bank confirmed" (13 sp `muted`), shown only when the pinned connection check passed. If it failed: "Couldn't confirm a secure connection" in `danger`, and the button stays disabled.
- Validation errors go under each field ("Enter the recipient's name", "Enter a 10-digit account number", "Enter an amount", "That's more than your balance").
- **On success:** show a simple success state: a green check circle, "Money sent", "₦25,000.00 to Adaeze Okonkwo", and a **Done** button back to Home; the entry appears in Recent activity.

### 6.6 Send money, paused (`06-send-money-paused`)
Same header. **No form.** Only:
1. The paused card: lock icon circle, "Sending is paused on this phone", "To keep your money safe, we pause transfers when something on the phone looks risky. Your balance is still visible.", "**Found:** …", buttons **Check again** (rescan; if now Safe, swap to the form) and **How to fix** (→ Safety check).
2. **Back to home** secondary button.

### 6.7 Safety check (`07-safety-check`)
Back arrow + "Safety check" + a 48 dp outlined refresh button on the right (rescan). Bottom bar (Safety active).
1. Score card: ring + "Risk score" + verdict (§4) + one line ("All features are on." / "Sending money is paused." / "Sign-in, balance and transfers are locked.").
2. "N things to look at": rows for each failing check (§5 words) with points on the right. Hide this section if N = 0.
3. "N checks passed" row → expands in place (or opens a sheet) listing the OK titles with green checks.
4. "Try a test attack": two rows → **Pretend this phone is hacked** (runs the existing Hostile simulation → screen 08) and **Pretend a fake bank server** (runs the existing MITM test → screen 09).
5. "Technical details" link → a plain screen holding the old Pinned hosts block, the event log and the per-signal toggles. Technical words are allowed **only** there.

### 6.8 Test: hacked phone (`08-test-hacked-phone`)
Same screen while the Hostile simulation is on: TEST banner ("Pretending this phone is hacked"), red ring at the real score, "Locked", "What the test switched on" listing the simulated checks with red icons and points, the line "Plus the N real findings from this phone (+X).", and the **End test and unlock** primary button (runs the existing "clear simulated flags", returns to 07). While a test is active, Home and Sign in show the TEST banner too, so nobody mistakes it for a real problem.

### 6.9 Test: fake bank server (`09-test-fake-server`)
Shown after the MITM test finishes: TEST banner ("Pretending a fake bank server"), a white card with a 56 dp green shield-check, "Fake server blocked", "The app refused to connect, so nothing was sent to the fake server.", then "What happened" as 3 numbered steps (A fake server answered / The app checked its ID / Connection refused, with the subtitles from the mockup), then **Done** (→ 07).
- **Be honest:** if the test result is ever *not* blocked, show the same layout in red with "Warning: the fake server was NOT blocked" and step 3 "Connection allowed". Never hard-code the success.

### 6.10 Account (`10-account`), new and simple
Title "Account"; profile card (initials, name and email from Firebase, account number); **Safety** list: "This phone" (Safe/Limited/Locked pill, "Checked N minutes ago") → 07, **Speed test** → runs the existing `Bench` and shows its results in a simple list, **Technical details** → the technical screen from 6.7; **About**: "App version · Sentry Bank demo 1.0 · PinSentry SDK 1.0" (read real versions from BuildConfig); **Sign out** (outlined, `danger` text) → existing sign-out → Sign in.

---

## 7. Accessibility
- Every icon-only button has a `contentDescription`; decorative icons have `importantForAccessibility="no"`.
- Text contrast is at least 4.5:1 (the tokens above already pass; don't lighten them).
- Font scaling: layouts must still work at 1.3× font size (scroll views, no fixed heights on text).
- Status changes (paused, locked, test result) are announced: use `accessibilityLiveRegion="polite"` on the status card.

## 8. How to work (for the AI)
1. Start with tokens (§2), theme and fonts, then the shared components (§3), then the bottom bar.
2. Do one screen at a time in the order of §6. After each screen, compare it with its PNG and fix differences in spacing, size, color and wording before moving on.
3. Keep every existing click handler and SDK call; only move or rename them.
4. Run the app on a **normal portrait phone** (e.g. Pixel 7 emulator, 1080×2400) and also check a small phone (360 dp wide).
5. Finish with the checklist below.

## 9. Done checklist
- [ ] No dark hero header anywhere; light theme only.
- [ ] Bottom bar is a standard labeled `BottomNavigationView` and never covers content.
- [ ] No text smaller than 12 sp; all tap targets ≥ 48 dp.
- [ ] None of the banned words appear outside Technical details.
- [ ] Safe / Limited / Locked are driven by the SDK's policy result and show the right card on Sign in, Home, Send and Safety check.
- [ ] Send money shows the paused screen instead of the form when transfers aren't allowed, and re-checks on tap.
- [ ] A successful transfer shows "Money sent" and appears in Recent activity.
- [ ] Hacked-phone test shows the TEST banner, red Locked state and "End test and unlock" works.
- [ ] Fake-server test shows the real result (blocked → green; not blocked → red).
- [ ] Account screen: profile, This phone, Speed test, Technical details, version, Sign out all work.
- [ ] Each screen matches its PNG side by side.
- [ ] The SDK package is unchanged (`git diff` shows no changes under `com/pinsentry/sdk`).
