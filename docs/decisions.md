# Padino — Product Decisions v1

## Confirmed decisions
- Platform: Android.
- Market: Iran.
- Product: cash-reward platform.
- Earning modes: rewarded ads plus daily/custom missions.
- Withdrawal workflow: manual finance review; no automatic payout integration in MVP.
- Age scope: all ages may register, but monetized activity is age-gated.
- Currency storage: integer Rial; Toman is display-only.
- Backend: Django REST Framework.
- Database: PostgreSQL preferred.
- Edge gateway: Cloudflare Worker named padino-api.
- Admin: Django admin for the first operations slice; React admin panel follows.

## Age and guardian safeguards
- Under 13: no monetized ads or cash-reward missions until the ad network and legal counsel explicitly approve a compliant alternative.
- Ages 13–17: no earning until guardian consent is verified. Withdrawal requires verified KYC and a verified bank account owned by the guardian.
- Ages 18+: verified KYC and a verified bank account owned by the user are required for withdrawal.
- These are product safeguards, not a substitute for Iranian legal review or ad-network age policy approval.

## Reward policy
- Client SDK callbacks are telemetry only.
- An ad reward remains uncredited until independently verifiable provider evidence or an approved reconciliation record exists.
- Verified ad rewards enter Pending first.
- Pending rewards become Available only after revenue reconciliation.
- Mission rewards require a funded budget, manual claim review and separate release.
- Every financial transition creates balanced ledger entries and is idempotent.

## Withdrawal policy
- User submits a withdrawal request.
- Available balance is reserved atomically.
- Finance manually reviews and approves or rejects.
- Rejection releases the reserved amount.
- Finance marks a request Paid only after the actual bank transfer and records the bank reference.
- No automatic bank API is enabled in v1.

Implementation note: the current backend slice is under review in PR #2; mobile UI and the React admin console are subsequent phases.
