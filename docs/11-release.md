# Release checklist

Branch نسخه1.0 only. No main mutation. Freeze scope at deadline; unresolved blockers listed explicitly.

1 Verify branch head and commit.
2 Clean CI build with pinned wrapper and SDK.
3 Inspect APK package, version, minSdk/targetSdk and SHA-256.
4 Install debug APK on real device; record OS, device, permission, CRUD, import, engine connection and disconnect results.
5 Scan logs and APK for credentials; verify backup disabled.
6 Publish artifact link only after successful build and checksum. Label debug, not production signed.
7 Update README with features actually verified, limitations and known bugs.
8 If build fails, publish logs and blockers; no placeholder APK.

Version proposal 1.0.0-debug; applicationId/namespace must be chosen once and documented before code. No signing key committed. Release signing and store distribution are post-MVP.
