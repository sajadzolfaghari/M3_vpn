# M3 VPN — Android MVP implementation roadmap

Source of truth for Android version 1.0. Design contracts: docs/01–12.

## Progress

Completed: **1 / 20 (5%)** · In progress: **0** · Needs test: **0** · Blocked: **0** · Pending: **19**

Progress = completed / 20 × 100. Update this summary, stage index and README together.

| Phase | Stages | Completed | Status |
|---|---|---:|---|
| Foundation | 1–8 | 1 / 8 | In Progress |
| Persistence | 9–11 | 0 / 3 | Pending |
| Subscriptions | 12–13 | 0 / 2 | Pending |
| VPN core | 14–16 | 0 / 3 | Pending |
| Intelligent selection | 17–19 | 0 / 3 | Pending |
| Release | 20–20 | 0 / 1 | Pending |

## Status rules

- Pending: not started.
- In Progress: work underway.
- Blocked: record blocker and next action.
- Needs Test: implementation exists but verification is incomplete.
- Completed: all acceptance criteria verified with evidence.

Do not count untested work as complete. Record exact commands, files and results; device tests require device evidence. Never record secrets or subscription URLs.

## Stage index

| # | Stage | Dependencies | Status |
|---|---|---|---|
| 1 | Android project | None | Completed |
| 2 | Architecture | 01 | Pending |
| 3 | Design system | 02 | Pending |
| 4 | Navigation | 02 | Pending |
| 5 | Home screen | 03–04 | Pending |
| 6 | Servers screen | 03–04 | Pending |
| 7 | Subscription screen | 03–04 | Pending |
| 8 | Settings screen | 03–04 | Pending |
| 9 | Room database | 02 | Pending |
| 10 | DataStore | 02 | Pending |
| 11 | Repositories | 09–10 | Pending |
| 12 | Subscription parser | 11 | Pending |
| 13 | Subscription fetcher | 12 | Pending |
| 14 | Engine integration | 12–13 | Pending |
| 15 | Android VpnService | 14 | Pending |
| 16 | Connection manager | 14–15 | Pending |
| 17 | Server measurement | 16 | Pending |
| 18 | Smart ranking | 17 | Pending |
| 19 | Gemini compatibility | 17–18 | Pending |
| 20 | Testing, security and release | 01–19 | Pending |

## Stage checklists

### Foundation

#### 01. Android project

- Status: Completed
- Dependencies: None
- [x] Implement: Gradle wrapper, Kotlin, Compose, SDK, clean build
- [x] Acceptance: Clean debug build succeeds
- [x] Record files, commands and evidence.
- Tests: User-reported Windows PowerShell execution on 2026-12-29: ` .\gradlew.bat clean assembleDebug ` (without surrounding spaces: `.\gradlew.bat clean assembleDebug`) — BUILD SUCCESSFUL in 10m 5s; 36 actionable tasks (35 executed, 1 up-to-date). Verified from supplied output, not rerun by documentation editor.
- Commit: Foundation source e5796e9f50be3fdafb8b13912bf3d4db67b5d2eb; wrapper c5380b6154d214cab0daced49d9db923b4cb7e77.
- Blocker / next action: None for Stage 01 acceptance. Stage 02 architecture is next. Device install/launch not tested and not claimed.
- Implemented: root and app Gradle Kotlin DSL, Android manifest, resources, MainActivity, Compose bootstrap and .gitignore; official Gradle 8.9 wrapper with pinned distribution checksum.
- Package/application ID configured: com.m3vpn.app; min/compile SDK 26/35; Java 17.
- Evidence: User reported Temurin JDK 17.0.21.1, Gradle 8.9, SDK platform android-35 and build-tools 35.0.0 installed; Gradle also installed build-tools 34.0.0 during build. PowerShell listed app/build/outputs/apk/debug/app-debug.apk (9,445,788 bytes) and output-metadata.json (397 bytes), dated 2026-12-29 14:14 local time. APK bytes/checksum not independently verified by editor.
- Non-blocking build messages: SDK XML v4 compatibility warning; libandroidx.graphics.path.so packaged unstripped. Track for later toolchain/release review.

#### 02. Architecture

- Status: Pending
- Dependencies: 01
- [ ] Implement: MVVM, package structure, DI and state models
- [ ] Acceptance: Architecture compiles and state tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 03. Design system

- Status: Pending
- Dependencies: 02
- [ ] Implement: AMOLED tokens, Persian RTL, accessible components
- [ ] Acceptance: RTL previews and contrast/touch targets verified
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 04. Navigation

- Status: Pending
- Dependencies: 02
- [ ] Implement: Four tabs, back stack and state restoration
- [ ] Acceptance: Navigation tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 05. Home screen

- Status: Pending
- Dependencies: 03–04
- [ ] Implement: Connection button, server and state/error UI
- [ ] Acceptance: State and error UI tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 06. Servers screen

- Status: Pending
- Dependencies: 03–04
- [ ] Implement: List, search, favorites, CRUD and empty states
- [ ] Acceptance: CRUD UI tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 07. Subscription screen

- Status: Pending
- Dependencies: 03–04
- [ ] Implement: Add URL, refresh, remove and error UI
- [ ] Acceptance: Validation and UI tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 08. Settings screen

- Status: Pending
- Dependencies: 03–04
- [ ] Implement: Preferences, modes and app information
- [ ] Acceptance: Preferences and RTL tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

### Persistence

#### 09. Room database

- Status: Pending
- Dependencies: 02
- [ ] Implement: Entities, DAOs and migrations
- [ ] Acceptance: DAO and migration tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 10. DataStore

- Status: Pending
- Dependencies: 02
- [ ] Implement: Mode and server preferences
- [ ] Acceptance: Persistence tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 11. Repositories

- Status: Pending
- Dependencies: 09–10
- [ ] Implement: Repository interfaces, flows and errors
- [ ] Acceptance: Repository tests with fakes pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

### Subscriptions

#### 12. Subscription parser

- Status: Pending
- Dependencies: 11
- [ ] Implement: VLESS, VMess, Trojan, Shadowsocks validation and deduplication
- [ ] Acceptance: Valid and malformed fixture tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 13. Subscription fetcher

- Status: Pending
- Dependencies: 12
- [ ] Implement: HTTPS, timeouts, size limits and atomic refresh
- [ ] Acceptance: Mock HTTP tests pass; no credentials logged
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

### VPN core

#### 14. Engine integration

- Status: Pending
- Dependencies: 12–13
- [ ] Implement: Engine selection, license, adapter and config mapping
- [ ] Acceptance: Pinned engine builds and compatibility/license verified
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 15. Android VpnService

- Status: Pending
- Dependencies: 14
- [ ] Implement: Permission, foreground service, notification and lifecycle
- [ ] Acceptance: Device permission, notification and lifecycle verified
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 16. Connection manager

- Status: Pending
- Dependencies: 14–15
- [ ] Implement: State machine, serialized operations and cleanup
- [ ] Acceptance: Race and disconnect tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

### Intelligent selection

#### 17. Server measurement

- Status: Pending
- Dependencies: 16
- [ ] Implement: Latency, reliability and bounded opt-in throughput
- [ ] Acceptance: Repeatable measurement tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 18. Smart ranking

- Status: Pending
- Dependencies: 17
- [ ] Implement: Gemini/Developer/Speed weights, eligibility and missing data
- [ ] Acceptance: Deterministic ranking and mode tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

#### 19. Gemini compatibility

- Status: Pending
- Dependencies: 17–18
- [ ] Implement: Separate Web/App and API/AI Studio evidence and caveats
- [ ] Acceptance: Positive and negative compatibility tests pass
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

### Release

#### 20. Testing, security and release

- Status: Pending
- Dependencies: 01–19
- [ ] Implement: Unit, integration and device tests; security review; APK checksum and provenance
- [ ] Acceptance: Required tests pass; APK checksum and limitations recorded
- [ ] Record files, commands and evidence.
- Tests: Not run
- Commit: —
- Blocker / next action: —

## Update procedure

1. Mark the active stage In Progress.
2. Implement and record changed files.
3. Run applicable tests and record exact results.
4. Check acceptance items only with evidence.
5. Mark Needs Test or Blocked when verification is incomplete.
6. Mark Completed only after all applicable criteria pass.
7. Update counts, phase status and README dashboard.
8. Link implementation commit and evidence; roadmap status commit may follow.

## Evidence log

| Date | Stage | Result | Evidence | Next action |
|---|---|---|---|---|
| 2026-12-29 | 01 | Completed — user-reported clean debug build | Windows PowerShell: Gradle 8.9, JDK 17.0.21.1; BUILD SUCCESSFUL (10m 5s); 36 tasks; app-debug.apk 9,445,788 bytes | Begin Stage 02 architecture |
