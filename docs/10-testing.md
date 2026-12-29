# Test and release gates

Unit: parser, canonicalization, ranking, state reducer, validation. Repository: transaction rollback, membership, favorites, selection. Instrumentation: Room, DataStore, service start/stop, permission denial. Device: real engine, authorized servers, VPN traffic, DNS, revoke, process death, reconnect policy, latency and speed consent.

CI commands: ./gradlew testDebugUnitTest and ./gradlew assembleDebug after wrapper committed. Record exact JDK/SDK/AGP/Gradle/Kotlin, commit, workflow URL, result, artifact SHA-256. Failed or skipped test is not pass.

Release gate: clean checkout, wrapper verification, dependency review, unit pass, debug APK artifact inspection, install on real Android 8+ and newer target, smoke test CRUD/import/connect/disconnect. Document device model/OS, engine version, test server ownership and date. No real-device access means APK may be buildable but VPN remains unverified. Debug APK only for MVP; release signing and distribution separate.
