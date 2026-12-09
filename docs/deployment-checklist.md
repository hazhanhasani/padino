# Padino v1 Deployment Checklist

This checklist separates a successful source build from a production-ready earning and payout service.

## 1. Backend environment

Set these values in the production secret manager or hosting environment, never in Git:

- `DJANGO_SECRET_KEY`
- `DJANGO_DEBUG=false`
- `DJANGO_ALLOWED_HOSTS`
- `DATABASE_URL` (PostgreSQL recommended)
- `PADINO_FIELD_ENCRYPTION_KEY` (Fernet key)
- `PADINO_HASH_PEPPER` (long random secret)
- `EDGE_SHARED_SECRET` (same value as the Cloudflare Worker secret)
- `PADINO_REQUIRE_EDGE_SIGNATURE=true`
- Production SMS provider settings and `SMS_BACKEND`

Before enabling traffic:

1. Install requirements.
2. Run `python manage.py check --deploy`.
3. Run `python manage.py migrate`.
4. Create a superuser.
5. Enforce MFA for all admin accounts.
6. Schedule `python manage.py cleanup_edge_nonces`.
7. Confirm HTTPS, database backups and log retention.

## 2. Cloudflare Worker

Configure Worker variables/secrets:

- `API_ORIGIN`: HTTPS origin of the deployed Django API.
- `EDGE_SHARED_SECRET`: exactly the same secret configured in Django.
- `CORS_ALLOWED_ORIGINS`: exact app web/admin origins where applicable.

Verify:

- Backend HMAC validation is enabled.
- Timestamp window and replay protection are working.
- `GET /api/v1/health` succeeds through the Worker.
- Requests with invalid signatures are rejected.
- The Worker does not log secrets or personal data.

## 3. Android configuration

Add local/user-level Gradle properties:

```properties
padinoApiBaseUrl=https://YOUR_WORKER_HOST/api/v1/
padinoTapsellAppKey=YOUR_PUBLISHER_APP_ID
```

Do not commit publisher keys, signing keys or private credentials.

Build and test:

```bash
cd android
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

For release:

- Configure a production signing key in a secure CI secret store.
- Do not use the debug signing key for distribution.
- Verify app versionCode/versionName increments.
- Test on supported Android versions and physical devices.
- Publish a privacy policy and terms of use before public release.

## 4. Tapsell and rewarded ads

Before enabling an AdZone:

1. Obtain written confirmation from Tapsell that the proposed cash-reward model is permitted for the publisher account and inventory.
2. Configure a real publisher App ID and production Zone ID.
3. Agree on a verifiable server-side completion signal or reconciliation report.
4. Configure the Backend AdZone with provider, external Zone ID, Rial reward, age minimum and daily cap.
5. Run test traffic and reconcile ad completions against provider evidence.
6. Do not release any reward based solely on the Android SDK callback.

The current MVP records client callbacks as telemetry. Staff must verify auditable provider evidence, then separately release Pending rewards after revenue reconciliation.

## 5. KYC, guardian and bank ownership

- Configure an approved identity-verification provider or documented manual process.
- Verify guardian identity and consent for users aged 13–17.
- Verify account ownership before setting a bank account to `verified`.
- Never expose raw national ID or IBAN in admin lists, app logs or analytics.
- Users under 13 cannot earn cash rewards; the app must not be marketed as child-directed.

## 6. Manual payout operations

- Finance reviews each withdrawal.
- A request reserves Available funds at submission.
- Rejection releases the reserved funds.
- The operator transfers funds through the approved banking process.
- Mark a request `Paid` only after the actual transfer and record its bank reference.
- Reconcile the bank statement, payout references and ledger daily.
- Require segregation of duties and audit review for final payout confirmation.

## 7. Go-live gates

Do not enable real cash rewards until all are true:

- Written ad-network approval for cash rewards.
- Legal review of Iranian advertising, consumer, privacy, tax and minor-consent requirements.
- Production SMS, KYC and bank ownership checks.
- Verified server-side ad evidence or formal revenue reconciliation.
- Security review and financial ledger reconciliation.
- Support, dispute, refund and incident procedures.
- A limited pilot with explicit budget caps and daily monitoring.
