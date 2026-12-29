# قرارداد بیلد و CI

## خط پایه
نسخه‌های پروژه: JDK 17، AGP 8.7.3، Gradle 8.9، Kotlin 2.0.21، compileSdk/targetSdk 35 و minSdk 26. بیلد مرحله ۰۱ با JDK 17، Gradle 8.9 و SDK 35 توسط کاربر در ویندوز موفق گزارش شده است. سازگاری Room/KSP، DataStore و موتور هنوز بررسی نشده است.

## Gradle Wrapper
فایل‌های `gradlew`، `gradlew.bat`، `gradle/wrapper/gradle-wrapper.properties` و JAR رسمی در مخزن موجودند. توزیع Gradle 8.9 با SHA-256 در properties تثبیت شده است. در CI Wrapper تولید نشود؛ اعتبارسنجی Wrapper و checksum وابستگی‌ها بررسی شود.

## بیلد محلی
Windows PowerShell:
```powershell
.\gradlew.bat --version
.\gradlew.bat testDebugUnitTest
.\gradlew.bat clean assembleDebug
```

Linux/macOS:
```bash
./gradlew --version
./gradlew testDebugUnitTest
./gradlew clean assembleDebug
```

SDK platform 35 لازم است. در بیلد گزارش‌شده کاربر، build-tools 35.0.0 نصب بود و Gradle نسخه 34.0.0 را نیز نصب کرد. مسیر APK:
`app/build/outputs/apk/debug/app-debug.apk`

## نتیجه مرحله ۰۱
در 2026-12-29، کاربر خروجی Windows PowerShell را ارائه کرد: Temurin JDK 17.0.21.1، Gradle 8.9، BUILD SUCCESSFUL در 10m 5s؛ 36 کار (35 اجرا و 1 به‌روز). فایل APK با حجم 9,445,788 بایت و output-metadata.json با حجم 397 بایت گزارش شد. این شواهد از خروجی کاربر ثبت شده‌اند؛ APK و checksum مستقلاً بررسی نشده‌اند. تست واحد، نصب دستگاه و موتور VPN تأیید نشده‌اند. هشدارهای SDK XML v4 و libandroidx.graphics.path.so بدون strip برای بررسی بعدی باقی مانده‌اند.

## CI
فقط Push/PR شاخه نسخه1.0؛ checkout، JDK 17، SDK 35، اعتبارسنجی Wrapper، تست واحد، assembleDebug و بارگذاری APK و گزارش در صورت موفقیت. پیش از تولید، Actions با SHA بازبینی‌شده تثبیت شوند. URL گردش‌کار، Commit، SHA-256 فایل، محیط و نتیجه ثبت شوند. امضای Release به بعد موکول شده؛ Keystore یا رمز هرگز Commit نشود. شکست بیلد مانع انتشار است. تست دستگاه دروازه جداگانه است.
