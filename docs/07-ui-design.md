# UI and navigation

Persian RTL UI, AMOLED black, green primary action, gold recommended indicator; accessible contrast and 48dp touch targets. Compose navigation: Home, Servers, Subscription, Settings. Home: selected server, status, connect/disconnect, error retry. Servers: list, favorite, add/edit/delete confirmation, latency and ranking. Subscription: URL entry, refresh, result counts, error. Settings: theme fixed dark for MVP, clear data confirmation and version.

State: loading, empty, content, error. No fake connected status. Permission denial shown in Persian with retry. Delete active server requires disconnect first. Never show full credentials; reveal/copy explicit and masked by default. Accessibility labels and dynamic text support.

Acceptance: rotation, process recreation, RTL, TalkBack, offline, empty list, permission denial. UI screenshots are design references, not proof of implementation.
