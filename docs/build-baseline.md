# Build baseline

Proposed starter: Android minSdk 26, compile/target 35, JDK 17, AGP 8.7.3, Kotlin 2.0.21, Gradle 8.9. Pin and verify dependencies before release; API 35 meets AGP 8.6+ minimum. See https://developer.android.com/build/releases/about-agp.

## Required validation
- Commit Gradle wrapper scripts, properties and official wrapper JAR; pin distribution SHA-256 from Gradle.
- Run ./gradlew --version, ./gradlew testDebugUnitTest and ./gradlew assembleDebug on a clean environment with Android SDK 35.
- Add CI on this branch with JDK 17 and Android SDK; do not claim APK until successful build and artifact verification.
- Never store subscription credentials in source or logs. Test VPN lifecycle on real Android 8+ devices separately.

Status: documentation only; wrapper, app and build remain unverified. Keep main unchanged.
