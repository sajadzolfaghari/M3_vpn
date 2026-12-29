# بیلد اندروید

نیازمندی‌ها: JDK 17، Android SDK platform 35، Gradle Wrapper 8.9. در محیط گزارش‌شده ویندوز، build-tools 35.0.0 نصب بود و Gradle هنگام بیلد 34.0.0 را نیز نصب کرد. قرارداد اصلی: [03-build.md](03-build.md).

Wrapper رسمی در مخزن موجود است؛ دیگر در CI یا سیستم کاربر تولید نشود. راه‌اندازی محلی:

```powershell
.\gradlew.bat --version
.\gradlew.bat clean assembleDebug
```

خروجی: `app/build/outputs/apk/debug/app-debug.apk`. کاربر در 2026-12-29 بیلد موفق و فایل 9,445,788 بایتی را گزارش کرد؛ نصب دستگاه و checksum مستقل تأیید نشده‌اند. CI فقط Debug APK می‌سازد، نه نسخه امضاشده تولید. لاگ Actions و Artifact پیش از ادعای موفقیت بررسی شوند. موتور VPN و تست دستگاه در این مرحله نیستند.
