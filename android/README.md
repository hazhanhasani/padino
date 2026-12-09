# Padino Android

اپلیکیشن بومی Android با Kotlin و Jetpack Compose در مرحله پیاده‌سازی بعدی قرار دارد.

## ماژول‌های پیشنهادی

- app
- core/network
- core/designsystem
- feature/auth
- feature/home
- feature/ads
- feature/missions
- feature/wallet
- feature/withdrawals
- feature/profile

## API

قرارداد API در ../docs/api-contract.md قرار دارد. Backend فعلی مسیرهای OTP، پروفایل، مأموریت، Ad Session، کیف پول و برداشت را فراهم می‌کند.

## قواعد امنیتی

- SDK رسمی Tapsell Mediation استفاده شود.
- App ID و Zone ID آزمایشی و Production جدا باشند.
- Callbackهای SDK فقط telemetry هستند؛ هرگز از سمت Android موجودی افزایش داده نشود.
- موجودی و وضعیت پاداش فقط از Backend خوانده شوند.
- درخواست برداشت با Idempotency-Key یکتا ارسال شود.
- هیچ secret یا کلید رمزنگاری در APK قرار نگیرد.
- محدودیت سنی و وضعیت سرپرست از Backend دریافت شود.
