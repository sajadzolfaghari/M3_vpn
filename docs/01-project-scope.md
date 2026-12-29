# M3 VPN — Android MVP scope

Status: implementation contract, not a build or release. Branch: نسخه1.0; main remains untouched. MVP deadline: 2027-01-01. Android first; Windows is deferred.

## Goals
Local-only client, Persian UI, manual server CRUD, subscription import/refresh, explicit VPN connect/disconnect, latency measurement, limited speed measurement, ranking and debug APK. No backend, account, ads, analytics or remote control. No automatic connection or subscription refresh in MVP.

## Scope and priorities
P0: buildable app, local storage, parser for VLESS/VMess/Trojan/Shadowsocks, one verified engine path, lifecycle and permission handling. P1: latency and ranking. P2: limited speed test only if P0 passes. Unsupported features must be visible and never silently downgraded.
MVP does not promise every protocol transport combination; support matrix must be derived from pinned engine and integration tests before release. Windows, release signing and automatic refresh are post-MVP.

## Acceptance
Clean JDK 17 build, unit tests pass, debug APK exists and checksum recorded. On real Android 8+ device: permission prompt, connect, disconnect, revoke, process death, restart, server CRUD and import persistence. Test at least one authorized server per claimed protocol/transport. No credentials in logs or source. If device or server unavailable, mark unverified and do not claim functional VPN.

## Order
1 Build + wrapper; 2 storage/UI; 3 parser; 4 engine lifecycle; 5 latency; 6 speed/ranking; 7 build/test/docs. Build gate after every step. Scope cut: speed first, then advanced transport support; never cut security or truthful status.

## Gemini-first product decision
Default server-selection profile: Gemini. User may switch to Developer or Speed. Gemini Web/App, Gemini API and Google AI Studio are separate targets; network reachability does not establish account, region, quota or model access. No automatic connection or external probes without explicit user action/consent. Developer prioritizes API and AI Studio; Speed prioritizes measured network performance. Feature priority: P1 ranking and profiles after P0 engine validation; live service probes are conditional on approved endpoints and real-device validation.
