# معماری کلان پادینو

## تصمیم‌های محصول

- Android: Kotlin + Jetpack Compose.
- API و منطق کسب‌وکار: Django REST Framework.
- دیتابیس مالی: PostgreSQL.
- پنل مدیریت: React + TypeScript در مرحله بعد؛ Django Admin برای عملیات اولیه.
- Edge: Cloudflare Worker با نام padino-api.
- تبلیغات: Tapsell Rewarded، مشروط به تأیید کتبی پاداش نقدی و مسیر معتبر server-side verification یا reconciliation.

## مرزبندی مسئولیت‌ها

### Android
- ورود با OTP، پروفایل، نمایش تبلیغ از SDK رسمی، مأموریت‌ها، کیف پول و درخواست برداشت.
- رویداد SDK را صرفاً به‌عنوان telemetry به Backend ارسال می‌کند.
- منبع حقیقت موجودی و استحقاق پاداش نیست.

### Cloudflare Worker
- نقطه ورودی عمومی API.
- CORS، شناسه درخواست، محدودیت اندازه body و امضای HMAC به Backend.
- Worker دفتر کل یا منطق اصلی پاداش را اجرا نمی‌کند.
- اعتبارسنجی HMAC، پنجره زمانی و replay protection در Backend پیاده‌سازی شده‌اند؛ اما API_ORIGIN و EDGE_SHARED_SECRET فقط پس از Deploy کردن Backend، اجرای Migrationها و فعال‌کردن PADINO_REQUIRE_EDGE_SIGNATURE=true تنظیم شوند.

### Backend
- احراز هویت OTP و پروفایل.
- احراز هویت/KYC و رضایت سرپرست.
- جلسات تبلیغ، مأموریت‌ها و موتور پاداش.
- دفتر کل دوطرفه و idempotent.
- برداشت با رزرو موجودی و بررسی دستی.
- Audit Log و تطبیق درآمد.

### Database
- تمام مبالغ به‌صورت integer Rial ذخیره می‌شوند.
- موجودی‌های Pending، Available، Reserved و Paid جدا هستند.
- دفتر کل append-only است؛ اصلاح مالی با تراکنش معکوس انجام می‌شود.
- تراکنش‌های مالی با قفل سطری و atomic transaction اجرا می‌شوند.

## جریان تبلیغ و پاداش

1. Backend یک Ad Session یکتا صادر می‌کند.
2. Android تبلیغ را از SDK رسمی نمایش می‌دهد.
3. Callback کلاینت فقط یک رویداد اولیه است و هیچ موجودی ایجاد نمی‌کند.
4. تأییدکننده مجاز یا تطبیق مستند شبکه، شواهد قابل حسابرسی ارائه می‌کند.
5. کارشناس مجاز جلسه را Verified می‌کند؛ پاداش وارد Pending می‌شود.
6. پس از تطبیق درآمد، کارشناس آن را Release می‌کند و پاداش Available می‌شود.
7. بدون شواهد مستقل، پرداخت نقدی فعال نمی‌شود.

## مأموریت‌ها

- هر مأموریت دارای بودجه مشخص است.
- Claim کاربر در وضعیت Pending Review ثبت می‌شود.
- تأیید مدیر، بودجه را رزرو و پاداش را Pending می‌کند.
- آزادسازی جداگانه پس از بررسی بودجه، پاداش را Available می‌کند.
- Claim روزانه برای هر کاربر و مأموریت یکتا است.

## سن و سرپرست

- ثبت‌نام برای همه سنین مجاز است.
- زیر ۱۳ سال: تبلیغ و مأموریت نقدی غیرفعال.
- ۱۳ تا ۱۷ سال: کسب پاداش فقط با تأیید سرپرست؛ برداشت فقط به حساب بانکی تأییدشده سرپرست.
- ۱۸ سال به بالا: KYC و حساب بانکی تأییدشده متعلق به کاربر.
- این کنترل‌ها جایگزین بازبینی حقوقی ایران و مقررات شبکه تبلیغاتی نیستند.

## برداشت

- درخواست برداشت، موجودی Available را به‌صورت اتمیک Reserved می‌کند.
- مدیر مالی می‌تواند درخواست را تأیید یا رد کند.
- رد درخواست، مبلغ را به Available برمی‌گرداند.
- وضعیت Paid فقط پس از انتقال واقعی وجه و ثبت شماره پیگیری بانکی مجاز است.
- در نسخه اول هیچ API بانکی به‌صورت خودکار فراخوانی نمی‌شود.

## امنیت

- secret در Git یا APK قرار نمی‌گیرد.
- داده ملی و شبا با Fernet رمزنگاری و برای جست‌وجو با HMAC digest می‌شوند.
- Callback کلاینت سند پرداخت نیست.
- عملیات مالی idempotent و audit می‌شوند.
- Production به SMS واقعی، کلیدهای رمزنگاری، HTTPS، MFA و بررسی حقوقی نیاز دارد.


## Android application

- Native client: Kotlin + Jetpack Compose.
- UI state: ViewModel + StateFlow.
- API: Retrofit + OkHttp; token injection is centralized.
- Local credential: Android Keystore AES-GCM encrypted token store.
- Tapsell Mediation SDK is isolated behind Backend-controlled ad-zone configuration.
- SDK initialization is deferred until the signed-in user is age-eligible (13+; verified guardian for minors) and has saved an explicit privacy choice; under-13 profiles never initialize the ad SDK.
- UI callback telemetry cannot create wallet credit.
- The client uses integer Rial for requests and Toman only for presentation.
