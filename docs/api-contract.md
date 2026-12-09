# Padino API Contract v1

Base path: /api/v1/. Authenticated endpoints use Authorization: Token <token>. Money values are integer Rial; Toman is display-only.

## Public
- GET health
- POST auth/request-otp — phone
- POST auth/verify-otp — challenge_id, phone, code

## User
- GET me
- PATCH me — date_of_birth (locked after KYC submission)
- POST me/kyc — legal_name and national_id; sensitive values are encrypted before persistence
- POST me/guardian-consent — submission only; does not itself verify consent
- GET and POST me/bank-accounts — IBAN encrypted; new accounts remain pending until verified
- GET missions
- POST missions/{mission_id}/claim
- GET ads/zones — available, enabled and age-eligible rewarded ad zones
- POST ads/sessions — zone_id
- POST ads/sessions/{session_id}/event — client telemetry only
- GET wallet — includes the server-configured minimum withdrawal amount
- GET wallet/ledger
- GET and POST withdrawals — POST requires Idempotency-Key header, bank_account_id and amount_rial

## Staff
All staff routes require Django is_staff.
- GET admin/withdrawals
- POST admin/withdrawals/{id}/action — approve, reject, mark_paid
- POST admin/ad-sessions/{id}/action — verify, release, reject
- POST admin/mission-claims/{id}/action — approve, release, reject

## Important semantics
- A client rewarded event never changes wallet balances.
- Ad-session verify requires an auditable provider evidence reference and creates a Pending ledger reward.
- Ad-session release moves Pending to Available after reconciliation.
- Mission approve reserves mission budget and creates Pending reward.
- Mission release moves Pending to Available and records mission budget spend.
- Withdrawal creation reserves Available balance.
- Withdrawal rejection releases the reserve.
- mark_paid is an operator attestation that a bank transfer has already occurred; it does not call a bank API.
