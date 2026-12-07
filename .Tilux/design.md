# UI Design & Implementation Specification: Neobank Mobile App

## 1. Global Layout & Structure

- **Viewport:** Full-screen edge-to-edge mobile application.
  - `width: 100vw; min-height: 100vh; margin: 0; padding: 0; border-radius: 0; border: none;`
- **Layout System:** Vertical flow with generous spacing, utilizing a bento grid for metric tiles.
  - **Gutters:** `20px` to `24px` between major sections and elements.
  - **Vertical Rhythm:** Based on an `8px` scale.
- **Background:** Deepest navy-black base.
  - `background-color: #070E1A;`
- **Card System:** Elevated surfaces with subtle depth.
  - **Card Background:** `#0E1A2B`
  - **Secondary Card Background:** `#132133`
  - **Border Radius:** `22px` to `24px` for cards and primary containers.
  - **Stroke:** `1px` hairline stroke on card surfaces: `#22374F`.
  - **Shadow:** Soft layered shadow: `0 8px 24px rgba(0,0,0,0.35)`.
  - **Inner Highlight:** Subtle top highlight on card surfaces for depth.

---

## 2. Typography System & Fallbacks

- **Primary Font Family:** `Inter`, fallback to `-apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Helvetica, Arial, sans-serif`.
- **Numerals Font:** Tabular humanist sans-serif (e.g., `Inter` with tabular figures enabled, or a dedicated font like `DM Sans`).

### Font Scale & Hierarchy:
- **Balance Figures (Hero):**
  - Size: `34px` to `40px`
  - Weight: Semi-bold (`600`)
  - Letter Spacing: `-0.02em`
  - Color: Mint accent (`#2FE0B0`)
- **Labels (Compact):**
  - Size: `11px` to `12px`
  - Weight: Medium (`500`)
  - Case: Uppercase
  - Tracking: `0.08em`
  - Color: Light gray (`#A0AEC0`)
- **Body Text:**
  - Size: `14px` to `15px`
  - Weight: Regular (`400`)
  - Color: Off-white (`#E2E8F0`)
- **Monospace (Security Telemetry):**
  - Size: `12px` to `13px`
  - Font Family: `SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", "Courier New", monospace`
  - Color: Muted gray (`#718096`)

---

## 3. Component-by-Component Breakdown

### A. Top App Bar
- **Style:** Compact, fixed to the top edge.
- **Background:** Inherits root background (`#070E1A`).
- **Elements:**
  - **Brand Mark:** Circular logo on the left.
  - **Action Buttons:** Circular icon buttons on the right (e.g., notifications, profile) with `1px` stroke (`#22374F`) and subtle press scale/fade motion.

### B. Account Overview Dashboard
- **Hero Balance Card:**
  - **Background:** `#0E1A2B` with `24px` radius, `1px` stroke (`#22374F`), layered shadow.
  - **Visuals:** Subtle diagonal gradient mesh overlay.
  - **Balance Display:** Large, mint-accented numerals (`#2FE0B0`).
  - **Status Pill:** Small pill-shaped status indicator in the corner (e.g., "Active", "Good").
    - Background: Darker navy (`#132133`)
    - Text: Light gray (`#A0AEC0`)
    - Dot Indicator: Mint (`#2FE0B0`) for healthy, Amber (`#FFB86B`) for caution, Coral (`#FF5C7A`) for critical.
- **Quick Action Grid:**
  - **Layout:** Two-column bento grid.
  - **Tiles:** Square or rectangular cards with `22px` radius, `1px` stroke, layered shadow.
  - **Icons:** Leading rounded-square icon tiles (`40px` size) with mint accent (`#2FE0B0`) backgrounds.
  - **Labels:** Compact uppercase labels with wide tracking.
  - **Actions:** Send Money, Pay Bills, Deposit Check, View Statements.

### C. Risk Posture Tiles
- **Layout:** Two-column bento grid, similar to Quick Actions.
- **Tiles:**
  - **Risk Score:** Large numeral with a descriptive label. Color-coded based on risk level (Mint for low, Amber for medium, Coral for high).
  - **Security Alerts:** Count of active alerts with a status indicator.
  - **Fraud Watchlist:** Status indicator.
- **Color Accent:** Amber (`#FFB86B`) for elevated risk, Coral (`#FF5C7A`) for critical risk.

### D. Recent Activity Ledger
- **Layout:** Vertical list.
- **List Rows:**
  - **Leading Icon:** Rounded-square icon tile (`40px`) representing transaction type (e.g., shopping cart, transfer arrows).
  - **Details:** Transaction description, merchant name, date/time.
  - **Amount:** Right-aligned, color-coded (Mint for credits, default body text for debits).
  - **Separators:** Subtle `1px` hairline strokes (`#22374F`) between rows.

### E. Security Console
- **Layout:** Tabbed interface.
- **Tabs:** Segmented control with a sliding indicator.
  - Active Tab: Mint accent (`#2FE0B0`) indicator.
  - Inactive Tabs: Light gray text (`#A0AEC0`).
- **Live Telemetry Log:**
  - **Content:** Monospace font for log entries, timestamps, IP addresses, security events.
  - **Background:** Darker card surface (`#132133`).
- **Attack Simulation Controls:**
  - **Buttons:** Full-width `54px` primary buttons (`#2FE0B0` background, `16px` radius) for "Start Simulation", Ghost secondary buttons for "Stop".
  - **Status Indicators:** Pill-shaped status chips with dot indicators.

### F. Send Money Form
- **States:** Input, Review, Receipt.
- **Input Fields:**
  - Labeled input fields with `1px` stroke (`#22374F`) and `22px` radius.
  - Placeholder text in light gray.
  - Active field highlighted with mint accent border.
- **Review State:**
  - Summary of transaction details.
  - Primary button (`#2FE0B0`) for confirmation.
  - Ghost secondary button for cancellation.
- **Receipt State:**
  - Confirmation message.
  - Transaction ID (monospace).
  - Mint accent success icon.
  - Option to "Send Another" or "Done".

### G. Transaction History List
- **Layout:** Similar to Recent Activity Ledger, but with more detail.
- **List Rows:** Tappable rows to reveal detail view.
  - **Leading Icon:** Rounded-square icon tile (`40px`).
  - **Primary Info:** Merchant, Date.
  - **Secondary Info:** Category, Status.
  - **Amount:** Right-aligned.
- **Detail View:** Modal or slide-up panel displaying full transaction details, including merchant location, category, notes, and raw data if applicable.

### H. Bottom Action Bar
- **Style:** Fixed to the bottom edge.
- **Background:** Inherits root background (`#070E1A`).
- **Content:** Primary action buttons (e.g., "Send Money", "Pay Bills") or navigation icons.
  - **Primary Buttons:** Full width `54px` with `16px` radius, mint accent (`#2FE0B0`) background.
  - **Secondary Buttons:** Ghost style with `1px` stroke (`#22374F`).

### I. Login Screen
- **Layout:** Centered content.
- **Brand Mark:** Prominent at the top.
- **Input Fields:** Standard input fields with `22px` radius and `1px` stroke.
- **Login Button:** Full width `54px` primary button (`#2FE0B0` background, `16px` radius).
- **Secure Session Footer:** Text indicating secure connection, possibly with a small lock icon.

---

## 4. Color Palette Specifications

| Color Role | Hex Code | Usage |
| :--- | :--- | :--- |
| **Base Background** | `#070E1A` | Overall app background |
| **Elevated Card Surface** | `#0E1A2B` | Primary cards, modals, panels |
| **Secondary Card Surface** | `#132133` | Deeper cards, secondary elements |
| **Hairline Stroke / Borders** | `#22374F` | Borders for cards, inputs, icons |
| **Primary Text / Body** | `#E2E8F0` | General text, labels |
| **Mint Accent (Success, Primary Action)** | `#2FE0B0` | Primary buttons, active states, success indicators, balance figures |
| **Amber (Elevated Risk, Warning)** | `#FFB86B` | Warning indicators, medium risk alerts |
| **Coral (Critical Risk, Error)** | `#FF5C7A` | Critical alerts, error states |
| **Label Text / Secondary** | `#A0AEC0` | Compact labels, inactive states |
| **Monospace Text** | `#718096` | Security telemetry, hashes |

---

## 5. Iconography & Imagery Notes
- **Icons:** Clean, modern, line-based icons with a consistent stroke weight (e.g., 1.5px - 2px).
- **Imagery:**
  - **Account Overview Hero:** Abstract, subtle diagonal gradient mesh.
  - **Transaction Icons:** Simple, recognizable icons representing transaction types (e.g., shopping bag, transfer arrows, house for rent).
  - **Security Icons:** Lock, shield, server icons.