# UI and navigation

Persian RTL UI, AMOLED black, green primary action, gold recommended indicator; accessible contrast and 48dp touch targets. Compose navigation: Home, Servers, Subscription, Settings. Home: selected server, status, connect/disconnect, error retry. Servers: list, favorite, add/edit/delete confirmation, latency and ranking. Subscription: URL entry, refresh, result counts, error. Settings: theme fixed dark for MVP, clear data confirmation and version.

State: loading, empty, content, error. No fake connected status. Permission denial shown in Persian with retry. Delete active server requires disconnect first. Never show full credentials; reveal/copy explicit and masked by default. Accessibility labels and dynamic text support.

Acceptance: rotation, process recreation, RTL, TalkBack, offline, empty list, permission denial. UI screenshots are design references, not proof of implementation.

## Selection profiles
Server list exposes Gemini (default), Developer and Speed. Persist user selection locally. Gemini prioritizes Web/App, API and AI Studio; Developer prioritizes API and AI Studio; Speed prioritizes measured network quality. Show per-service status: reachable, failed, unknown, not checked; timestamp and evidence level. Recommended means relative to verified evidence, not guaranteed compatibility. No automatic connection or background probing. Persian labels: جمنای، توسعه‌دهنده، سرعت.

## Extended design reference
See [12-ui-design-system.md](12-ui-design-system.md) for semantic design tokens, reusable components, Android navigation, future tools and Windows principles. This is a design reference, not an implementation or feature commitment.
