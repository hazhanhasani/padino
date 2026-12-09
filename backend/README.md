# Backend

هدف: Django REST Framework به‌عنوان مرجع قطعی حساب‌ها، پاداش‌ها و موجودی مالی.

## اپلیکیشن‌های پیشنهادی

- accounts
- devices
- ads
- reward_engine
- wallet_ledger
- withdrawals
- payouts
- fraud_engine
- reconciliation
- audit

## الزامات مالی

- PostgreSQL ترجیح داده می‌شود؛ در صورت استفاده از MySQL فقط InnoDB.
- تمام مبالغ به‌صورت integer در کوچک‌ترین واحد پولی تعریف‌شده نگهداری شوند؛ واحد و تبدیل ریال/تومان باید در قرارداد API شفاف باشد.
- تراکنش دفتر کل append-only باشد.
- هر رویداد تبلیغ، Ad Session و پاداش شناسه یکتا داشته باشند.
- قید یکتا و تراکنش دیتابیس از پرداخت تکراری جلوگیری کند.
- برداشت با قفل سطری و رزرو اتمیک موجودی انجام شود.
- عملیات مدیران audit شود.

## Worker-to-origin authentication

Cloudflare Worker درخواست‌های API را با این headerها امضا می‌کند:

- `X-Padino-Edge-Timestamp`
- `X-Padino-Edge-Request-Id`
- `X-Padino-Edge-Body-SHA256`
- `X-Padino-Edge-Signature`

رشته canonical:

```text
METHOD
PATH_AND_QUERY
TIMESTAMP
REQUEST_ID
BODY_SHA256
```

امضا HMAC-SHA256 با secret مشترک است و به صورت base64url ارسال می‌شود. Backend باید زمان را با پنجره کوتاه (مثلاً 5 دقیقه)، hash بدنه و امضا را با مقایسه constant-time بررسی کند. Request ID نیز برای جلوگیری از replay در cache یا storage کوتاه‌مدت ثبت شود.

این secret فقط در Cloudflare Worker Secret و secret manager سمت Backend تنظیم می‌شود؛ نه در Git و نه در Android.
