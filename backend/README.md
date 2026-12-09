# Padino Backend — Phase 1

Django REST API foundation for Padino. PostgreSQL is the production database; SQLite is for local development only.

## Implemented

- Phone OTP challenge with one-time hashed code, expiry and attempt limits.
- Token authentication.
- User profile, KYC submission, guardian-consent submission and encrypted bank-account storage.
- All-age registration; users under 13 cannot earn cash rewards. Ages 13–17 require verified guardian consent and guardian-owned bank account for withdrawal.
- Ad-zone configuration, per-zone daily limits and ad-session tracking.
- Client ad callbacks are telemetry only and never credit a wallet.
- Manual ad evidence verification and separate reward release.
- Budget-backed daily/custom mission claims with manual review.
- Double-entry ledger and wallet balance projections.
- Withdrawal request with atomic reserve, manual approve/reject and manual paid confirmation.
- Audit log and Django admin.

## Production gates

1. Implement and test a production SMS provider adapter. Current SMS is console-only in DEBUG and fails closed in production.
2. Configure PADINO_FIELD_ENCRYPTION_KEY and PADINO_HASH_PEPPER in a secret manager.
3. Obtain written ad-network approval for cash rewards and a verifiable server-side completion/reconciliation process.
4. Configure a real KYC and bank-account ownership verification provider or an approved manual process.
5. Obtain Iranian legal review for minors, guardian consent, cash rewards and the payment model.
6. Create a Django superuser and enforce MFA for admin access.
7. Deploy behind HTTPS. Configure EDGE_SHARED_SECRET and set PADINO_REQUIRE_EDGE_SIGNATURE=true only after the backend migration has run.
8. Schedule python manage.py cleanup_edge_nonces periodically to remove expired replay-protection records.

## Local setup

Use Python 3.12.

~~~bash
cd backend
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
python manage.py migrate
python manage.py createsuperuser
python manage.py runserver
~~~

With DEBUG=true and SMS_BACKEND=console, the OTP is written to the development server log. Never enable console OTP in production.

## Money

All authoritative amounts are integer Rial. Toman is display-only (Rial divided by 10). Never use floating-point values for money.

## Operations

- Verify KYC and guardian evidence in Django admin after approved identity checks.
- Verify bank account ownership before setting BankAccount.status to verified and setting verified_at.
- Configure AdZone with a reward amount only after commercial approval.
- A staff reviewer may verify an AdSession only with an auditable ad-network evidence reference.
- Release pending ad rewards only after revenue reconciliation.
- Mission approval reserves a pre-funded budget; a separate release moves the reward to Available.
- Withdrawal requests reserve Available funds immediately. Finance may approve, reject (releasing the reserve), or mark Paid only after the actual bank transfer and recording its reference.

## API

See ../docs/api-contract.md.
