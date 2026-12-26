# Android build

Requirements: JDK 17, Android SDK platform 35, build tools 35.0.0, Gradle 8.7.

CI generates the Gradle wrapper at build time because wrapper binaries are not yet checked in. Local setup:

```bash
gradle wrapper --gradle-version 8.7
./gradlew assembleDebug
```

On Windows use `gradlew.bat assembleDebug`. Output: `app/build/outputs/apk/debug/app-debug.apk`.

CI builds a debug APK only; it is not a signed release. Check Actions logs and artifact before claiming success. No VPN engine or device testing is included in this stage.
