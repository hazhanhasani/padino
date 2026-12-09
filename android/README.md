# Android App

اپلیکیشن بومی اندروید با Kotlin و Jetpack Compose.

## ماژول‌های پیشنهادی

- app
- core/network
- core/designsystem
- feature/auth
- feature/home
- feature/ads
- feature/wallet
- feature/withdrawals
- feature/profile

## قواعد یکپارچگی تبلیغات

- SDK رسمی Tapsell Mediation از منبع و نسخه تأییدشده دریافت شود.
- App ID و Zone ID محیط آزمایشی و تولیدی از هم جدا باشند.
- رویداد SDK از جمله Rewarded به Backend ارسال شود، اما به‌تنهایی مجوز افزایش موجودی نیست.
- پاداش و موجودی فقط از API سرور خوانده شوند.
- کلیدهای محرمانه یا secretهای امضای Backend در APK قرار نگیرند.
