# پادینو | PADINO

پادینو یک اپلیکیشن اندرویدی پاداش نقدی در ازای تکمیل تبلیغات مجاز است. بازار هدف نسخه اول ایران است.

> **وضعیت فعلی:** اسکلت مخزن و Edge Worker اولیه. اتصال تجاری Rewarded Ads، اعتبارسنجی سمت سرور، دفتر کل مالی، احراز هویت و پرداخت بانکی هنوز پیاده‌سازی نشده‌اند. تا پیش از تأیید کتبی شبکه تبلیغاتی و تأیید مستقل تکمیل تبلیغ، پاداش نقدی قابل برداشت فعال نمی‌شود.

## ساختار مخزن

- `android/`: اپلیکیشن Android با Kotlin و Jetpack Compose
- `backend/`: API و منطق اصلی کسب‌وکار با Django REST Framework
- `admin-panel/`: پنل مدیریت با React و TypeScript
- `cloudflare/worker/`: Edge API Gateway روی Cloudflare Workers
- `docs/`: معماری، تصمیم‌ها و راهنمای عملیات

## اصل‌های معماری

1. Backend و پایگاه داده مرجع نهایی کاربران، تبلیغات و پول هستند.
2. اپلیکیشن موبایل هرگز مجاز به تعیین یا تغییر موجودی نیست.
3. هر پاداش باید شناسه یکتا و مسیر اعتبارسنجی سمت سرور داشته باشد.
4. دفتر کل مالی append-only و مبتنی بر تراکنش دیتابیس خواهد بود.
5. برداشت نقدی فقط پس از احراز هویت، تطبیق درآمد و کنترل ریسک مجاز است.
6. هیچ کلید، توکن، رمز یا اطلاعات بانکی محرمانه‌ای نباید در Git ثبت شود.

## سرویس Edge

Worker اولیه با نام `padino-api` در مسیر `cloudflare/worker/src/index.js` قرار دارد. در وضعیت اولیه فقط endpoint سلامت را ارائه می‌کند. مسیرهای `/api/v1/*` تا زمان تنظیم API origin و secret مشترک، پاسخ 503 می‌دهند.

جزئیات: [راهنمای Cloudflare Worker](cloudflare/worker/README.md)

## مستندات

- [معماری کلان](docs/architecture.md)
- [Backend](backend/README.md)
- [Android](android/README.md)
- [پنل مدیریت](admin-panel/README.md)
- [Cloudflare Worker](cloudflare/worker/README.md)

## مراحل بعدی

1. تأیید کتبی تپسل برای مدل پاداش نقدی و روش معتبر server-side verification
2. نمونه آزمایشی Android برای Rewarded Video
3. پیاده‌سازی Backend، احراز هویت و دفتر کل
4. تطبیق درآمد واقعی ناشر با پاداش‌ها
5. پرداخت آزمایشی و پایلوت محدود


## Cloudflare deployment

- Worker: `padino-api`
- Public health endpoint: https://padino-api.hazhanhasani4268.workers.dev/health
- Deployment status: deployed; health route available.
- API proxy routes remain intentionally disabled until the Backend HTTPS origin and shared HMAC secret are configured.
