# قرارداد معماری

یک ماژول برنامه اندروید برای MVP، با Kotlin، Compose، MVVM، Room، DataStore و Coroutines/Flow. در ابتدا چارچوب DI لازم نیست؛ گراف وابستگی صریح برنامه استفاده شود. نسخه‌ها پس از بررسی سازگاری در Version Catalog تثبیت شوند.

## لایه‌ها
مسیر پایه: `app/src/main/java/<namespace>/`

- `data/local`: Entity، DAO و پایگاه داده Room
- `data/repository`: پیاده‌سازی‌ها و Mapperها
- `data/security`: رمزنگاری Keystore و اثرانگشت کلیددار
- `domain/model`: Server، Subscription، ConnectionState، Measurement
- `domain/repository`: رابط‌ها
- `domain/usecase`: CRUD، ورود، تازه‌سازی، اتصال، قطع اتصال، Probe و رتبه‌بندی
- `parser`: Parserهای خالص Kotlin و نرمال‌سازی
- `engine`: رابط VpnEngine و Adapter
- `service`: چرخه حیات VpnService، اعلان و مالکیت وضعیت
- `presentation/home, servers, subscription, settings`: ViewModel و Compose
- `di`: گراف برنامه

وابستگی‌ها به سمت داخل باشند. UI اطلاعات خام محرمانه دریافت نکند. Repository مالک تراکنش‌هاست. فقط Adapter موتور مجاز است پیکربندی نرمال را به JSON موتور تبدیل کند.

## وضعیت
ConnectionState شامل Idle، Preparing، Connecting(serverId)، Connected(serverId, since)، Disconnecting و Error(code) است. فقط یک نشست فعال؛ Mutex یا صف دستورات سریالی؛ Callback قدیمی با Session Token نادیده گرفته شود. انتخاب سرور ذخیره شود، نه ادعای اتصال. هنگام زنده بودن Service، آن منبع اصلی وضعیت است.

## خطاها
کدهای پایدار: InvalidInput، UnsupportedFeature، NetworkUnavailable، Timeout، PermissionDenied، EngineUnavailable، EngineFailure، StorageFailure، KeyInvalidated، Cancelled. متن فارسی در UI نگاشت شود؛ استثنای خام یا URI حاوی رمز نمایش داده نشود.

## تست
تست واحد خالص برای Parser، رتبه‌بندی و Reducer؛ تست Repository برای تراکنش؛ Instrumentation برای Room و چرخه حیات Service؛ تست دستگاه برای تونل. Fake جای تست واقعی VPN نیست.
