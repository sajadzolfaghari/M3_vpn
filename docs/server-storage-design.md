# Local server storage and UI acceptance criteria

Scope: Android MVP, no backend, accounts or advertising. This is a design document; implementation and build remain pending.

## Data model

Server: stable local UUID, display name, protocol enum (VLESS, VMess, Trojan, Shadowsocks), canonical endpoint fingerprint, encrypted configuration payload, optional subscription ID, user favorite flag, timestamps. Do not log or export raw credentials. Use Android Keystore-backed encryption; test restore and key invalidation behavior.

## Operations

- Add, edit, delete, select and favorite servers; validate required fields before saving.
- Persist selection across restarts; clear selection if deleted.
- Import transactionally: preserve manually added entries, deduplicate canonical endpoint and authentication identity without logging secrets; document conflict resolution before implementation.
- Empty, invalid and duplicate states must be visible in Persian. Never automatically connect.

## UI acceptance

AMOLED black background, green primary actions, gold recommended indicator; accessible contrast and touch targets. Display empty state, list, add/edit form and delete confirmation. VPN status remains explicitly disconnected until a real engine exists.

## Verification

Unit tests for validation, deduplication and selection; instrumentation tests for persistence and CRUD; test app restart and deletion. Build gate: assembleDebug and unit tests, then emulator/device smoke test. No APK claim without successful build.
