# M3 VPN design system and future UI roadmap

Status: proposed design reference, not implemented UI or release commitment. Android MVP first; Windows and future features are deferred. Branch: نسخه1.0.

## 1. Product identity
Premium, minimal, Persian-first RTL, AMOLED dark, accessible and fast. Gemini is the default server ranking profile; Developer and Speed are user-selectable. Do not equate profile selection with automatic connection. Never show fake connection, server measurements, or service compatibility.

## 2. Design tokens
Use semantic tokens, not hardcoded screen colors:
- Background #000000; surface #101114; elevated surface #191C20.
- Primary emerald #00D68F; recommended gold #D4AF37.
- Gemini blue #4285F4; Developer purple #8B5CF6; error #EF4444.
- Foreground #F5F5F5; muted foreground #B8BDC5; outline #424750.
- Verify contrast in rendered components; do not rely on color alone. Provide text/icons for all statuses. Avoid gold on black for small text unless contrast passes.
- Spacing scale 4, 8, 12, 16, 24, 32 dp; touch targets >=48dp.
- Suggested radii 8/12/16/24dp for controls/cards/panels/sheets; adjust after device review.
- Typography: select a licensed Persian font with Latin fallback after verifying distribution rights and readability; use Material text roles, dynamic font scaling, no fixed text clipping.
- Motion: subtle 150–250ms transitions, reduced-motion alternative, no continuous animation required for basic operation.

## 3. Shared components
App scaffold, top bar, bottom navigation, primary button, connection button, status chip, server card, profile selector, subscription card, confirmation dialog, loading/empty/error states, masked credential field, snackbar and accessibility semantics. Define states and callbacks separately from visual components. Preview RTL, large text, narrow screens and long translations.

## 4. Android navigation
MVP tabs: Home, Servers, Subscription, Settings. Tools is a future destination, not a required MVP tab. Use stable routes and feature-owned screens. Persist profile selection locally; preserve navigation and state across recreation where appropriate. Deep links and Windows navigation are future decisions.

## 5. Home
Header/logo, connection state and explicit connect/disconnect, selected server card, latency only if measured, profile selector with Gemini default, error/retry and permission states. Optional traffic/session information only if implemented and accurately measured. No decorative demo data in production. Provide offline, no server, unsupported config and VPN permission denied states.

## 6. Servers
Search/filter, favorites, add/edit/delete, country/name, measured latency, evidence status and ranking. Profiles:
- Gemini: Web/App, API, AI Studio evidence.
- Developer: API and AI Studio prioritized.
- Speed: measured stability/latency.
Show reachable/failed/unknown/not checked and timestamp. Recommended is relative to verified evidence, not guaranteed compatibility. Manual selection remains possible. Delete active server requires disconnect.

## 7. Subscription
URL entry, explicit refresh, source name, last update, counts and errors. Mask sensitive URL parts; do not log credentials. Future: multiple sources, QR and file import only after parser/security review.

## 8. Settings
MVP: fixed dark theme, profile preferences, clear local data confirmation, app version. DNS controls only after engine validation. Future: language, light theme, split tunneling, advanced privacy controls and diagnostics. Do not expose unsupported toggles.

## 9. Future Tools
Potential modules: advanced speed test, AI compatibility evidence, DNS diagnostics, connection statistics. Each tool must define consent, endpoint, privacy and verification requirements before implementation. No automatic external probes. Future features are not MVP promises.

## 10. Accessibility and localization
Persian RTL and English LTR architecture; Android resource strings and bidi-safe dynamic values. TalkBack labels, 48dp targets, dynamic text, keyboard navigation where applicable, contrast verification and reduced motion. Do not encode semantic meaning in color only.

## 11. Windows design principles
Deferred: adaptive desktop navigation rail/sidebar, resizable panels, keyboard shortcuts, mouse and focus states, shared semantic tokens where practical. Native desktop layout, not stretched mobile UI. Shared business rules must remain independent of UI toolkit.

## 12. Implementation boundaries and acceptance
Compose Material 3 with centralized theme and reusable components. Feature screens consume state and emit events; VPN engine, parser and ranking stay outside UI. MVP acceptance: Home/Servers/Subscription/Settings previews, RTL, font scaling, offline/empty/error states, profile persistence, permission denial, rotation and process recreation. Screenshot references are not implementation evidence. Validate on real device when available. Future features must update this reference before or alongside implementation.
