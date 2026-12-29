# Build and CI contract

Proposed baseline: JDK 17, AGP 8.7.3, Gradle 8.9, Kotlin 2.0.21, compileSdk/targetSdk 35, minSdk 26. These are proposed pins, not proof of a successful build. Validate Compose plugin, Room/KSP, DataStore and engine against this baseline before pinning.

## Wrapper
Commit gradlew, gradlew.bat, gradle/wrapper/gradle-wrapper.properties and official gradle-wrapper.jar generated from trusted Gradle distribution. Set distributionUrl to Gradle 8.9 and distributionSha256Sum to verified official SHA-256. Do not generate wrapper in CI. Review wrapper validation action and dependency checksums.

## Local build
Linux/macOS: ./gradlew --version; ./gradlew testDebugUnitTest; ./gradlew assembleDebug
Windows PowerShell: .\gradlew.bat --version; .\gradlew.bat testDebugUnitTest; .\gradlew.bat assembleDebug
Android SDK platform 35 and matching build tools installed. Debug output: app/build/outputs/apk/debug/app-debug.apk. Release signing deferred; never commit keystore or passwords.

## CI
Push/PR for نسخه1.0 only, checkout, setup JDK 17, Android SDK 35, validate wrapper, run unit tests and assembleDebug, upload debug APK and reports only on success. Pin actions by reviewed commit SHA before production. No main edits. Record workflow URL, commit, APK SHA-256, build environment and result.
Failure blocks release; no APK claim until artifact is inspected. Device test is a separate gate.
