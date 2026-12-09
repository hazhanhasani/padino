import uuid
from django.conf import settings
from django.db import models
from django.utils import timezone


class OTPChallenge(models.Model):
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    phone = models.CharField(max_length=16, db_index=True)
    code_digest = models.CharField(max_length=64)
    expires_at = models.DateTimeField()
    attempts = models.PositiveSmallIntegerField(default=0)
    consumed_at = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    def usable(self):
        return self.consumed_at is None and self.expires_at > timezone.now()


class Profile(models.Model):
    KYC = [("unverified", "Unverified"), ("pending", "Pending"), ("verified", "Verified"), ("rejected", "Rejected")]
    GUARDIAN = [("not_required", "Not required"), ("pending", "Pending"), ("verified", "Verified"), ("rejected", "Rejected")]
    user = models.OneToOneField(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="padino_profile")
    phone = models.CharField(max_length=16, unique=True)
    date_of_birth = models.DateField(null=True, blank=True)
    legal_name = models.CharField(max_length=160, blank=True)
    national_id_encrypted = models.TextField(blank=True)
    national_id_digest = models.CharField(max_length=64, blank=True, db_index=True)
    kyc_status = models.CharField(max_length=16, choices=KYC, default="unverified")
    guardian_status = models.CharField(max_length=16, choices=GUARDIAN, default="not_required")
    guardian_name = models.CharField(max_length=160, blank=True)
    guardian_phone = models.CharField(max_length=16, blank=True)
    guardian_reference = models.CharField(max_length=160, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)
    updated_at = models.DateTimeField(auto_now=True)

    def age(self):
        if not self.date_of_birth:
            return None
        today = timezone.localdate()
        return today.year - self.date_of_birth.year - ((today.month, today.day) < (self.date_of_birth.month, self.date_of_birth.day))

    def age_band(self):
        age = self.age()
        return "unknown" if age is None else "under_13" if age < 13 else "minor" if age < 18 else "adult"

    def can_earn(self):
        age = self.age()
        return age is not None and age >= 13 and (age >= 18 or self.guardian_status == "verified")


class AdZone(models.Model):
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    provider = models.CharField(max_length=24, default="tapsell")
    external_zone_id = models.CharField(max_length=128)
    title = models.CharField(max_length=120, blank=True)
    reward_rial = models.PositiveBigIntegerField(default=0)
    daily_limit_user = models.PositiveSmallIntegerField(default=5)
    age_minimum = models.PositiveSmallIntegerField(default=13)
    enabled = models.BooleanField(default=False)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        constraints = [models.UniqueConstraint(fields=["provider", "external_zone_id"], name="uniq_provider_zone")]


class Mission(models.Model):
    KIND = [("daily_checkin", "Daily check-in"), ("profile_completion", "Profile completion"), ("custom", "Custom")]
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    code = models.SlugField(max_length=80, unique=True)
    title = models.CharField(max_length=160)
    description = models.TextField(blank=True)
    kind = models.CharField(max_length=24, choices=KIND, default="custom")
    reward_rial = models.PositiveBigIntegerField()
    budget_rial = models.PositiveBigIntegerField(default=0)
    reserved_rial = models.PositiveBigIntegerField(default=0)
    spent_rial = models.PositiveBigIntegerField(default=0)
    minimum_age = models.PositiveSmallIntegerField(default=13)
    requires_guardian_consent = models.BooleanField(default=True)
    is_active = models.BooleanField(default=False)
    starts_at = models.DateTimeField(null=True, blank=True)
    ends_at = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    def available(self):
        now = timezone.now()
        return self.is_active and self.reward_rial > 0 and (self.starts_at is None or self.starts_at <= now) and (self.ends_at is None or self.ends_at >= now) and self.budget_rial >= self.reserved_rial + self.spent_rial + self.reward_rial


class WalletBalance(models.Model):
    user = models.OneToOneField(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="padino_wallet")
    pending_rial = models.PositiveBigIntegerField(default=0)
    available_rial = models.PositiveBigIntegerField(default=0)
    reserved_rial = models.PositiveBigIntegerField(default=0)
    paid_total_rial = models.PositiveBigIntegerField(default=0)
    updated_at = models.DateTimeField(auto_now=True)


class BankAccount(models.Model):
    HOLDER = [("user", "User"), ("guardian", "Guardian")]
    STATUS = [("pending", "Pending"), ("verified", "Verified"), ("rejected", "Rejected")]
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.CASCADE, related_name="padino_bank_accounts")
    holder_type = models.CharField(max_length=12, choices=HOLDER, default="user")
    holder_name = models.CharField(max_length=160)
    iban_encrypted = models.TextField()
    iban_digest = models.CharField(max_length=64, db_index=True)
    iban_last4 = models.CharField(max_length=4)
    status = models.CharField(max_length=12, choices=STATUS, default="pending")
    verified_at = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        constraints = [models.UniqueConstraint(fields=["user", "iban_digest"], name="uniq_user_iban_digest")]


class LedgerTransaction(models.Model):
    KIND = [
        ("ad_reward_pending", "Ad reward pending"), ("mission_reward_pending", "Mission reward pending"),
        ("reward_release", "Reward release"), ("withdrawal_reserve", "Withdrawal reserve"),
        ("withdrawal_release", "Withdrawal release"), ("withdrawal_paid", "Withdrawal paid"),
    ]
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.PROTECT, related_name="padino_ledger_transactions")
    kind = models.CharField(max_length=32, choices=KIND)
    reference_type = models.CharField(max_length=40)
    reference_id = models.CharField(max_length=80)
    idempotency_key = models.CharField(max_length=160, unique=True)
    description = models.CharField(max_length=240, blank=True)
    metadata = models.JSONField(default=dict, blank=True)
    created_by = models.ForeignKey(settings.AUTH_USER_MODEL, null=True, blank=True, on_delete=models.SET_NULL, related_name="padino_created_ledger_transactions")
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        ordering = ["-created_at"]


class LedgerEntry(models.Model):
    transaction = models.ForeignKey(LedgerTransaction, on_delete=models.PROTECT, related_name="entries")
    account_code = models.CharField(max_length=40)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, null=True, blank=True, on_delete=models.PROTECT)
    amount_rial = models.BigIntegerField()
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        indexes = [
            models.Index(fields=["user", "created_at"], name="core_ledger_user_created_idx"),
            models.Index(fields=["account_code", "created_at"], name="core_ledger_acct_created_idx"),
        ]


class AdSession(models.Model):
    STATUS = [("created", "Created"), ("started", "Started"), ("client_rewarded", "Client rewarded"), ("verified_pending", "Verified pending"), ("released", "Released"), ("rejected", "Rejected")]
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.PROTECT, related_name="padino_ad_sessions")
    zone = models.ForeignKey(AdZone, on_delete=models.PROTECT, related_name="sessions")
    status = models.CharField(max_length=24, choices=STATUS, default="created")
    client_event = models.CharField(max_length=12, default="none")
    reward_rial = models.PositiveBigIntegerField(default=0)
    client_rewarded_at = models.DateTimeField(null=True, blank=True)
    evidence_reference = models.CharField(max_length=160, blank=True)
    verified_at = models.DateTimeField(null=True, blank=True)
    released_at = models.DateTimeField(null=True, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        indexes = [
            models.Index(fields=["user", "created_at"], name="core_ad_user_created_idx"),
            models.Index(fields=["status", "created_at"], name="core_ad_status_created_idx"),
        ]


class MissionClaim(models.Model):
    STATUS = [("pending", "Pending"), ("approved", "Approved"), ("rewarded", "Rewarded"), ("rejected", "Rejected")]
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    mission = models.ForeignKey(Mission, on_delete=models.PROTECT, related_name="claims")
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.PROTECT, related_name="padino_mission_claims")
    status = models.CharField(max_length=16, choices=STATUS, default="pending")
    claim_date = models.DateField(default=timezone.localdate)
    evidence = models.TextField(blank=True)
    review_note = models.CharField(max_length=500, blank=True)
    reviewed_by = models.ForeignKey(settings.AUTH_USER_MODEL, null=True, blank=True, on_delete=models.SET_NULL, related_name="padino_reviewed_mission_claims")
    ledger_transaction = models.ForeignKey(LedgerTransaction, null=True, blank=True, on_delete=models.PROTECT, related_name="mission_claims")
    created_at = models.DateTimeField(auto_now_add=True)
    reviewed_at = models.DateTimeField(null=True, blank=True)

    class Meta:
        constraints = [models.UniqueConstraint(fields=["mission", "user", "claim_date"], name="uniq_mission_claim_per_day")]
        ordering = ["-created_at"]


class Withdrawal(models.Model):
    STATUS = [("pending_review", "Pending review"), ("approved", "Approved"), ("rejected", "Rejected"), ("paid", "Paid")]
    id = models.UUIDField(primary_key=True, default=uuid.uuid4, editable=False)
    user = models.ForeignKey(settings.AUTH_USER_MODEL, on_delete=models.PROTECT, related_name="padino_withdrawals")
    bank_account = models.ForeignKey(BankAccount, on_delete=models.PROTECT, related_name="withdrawals")
    amount_rial = models.PositiveBigIntegerField()
    status = models.CharField(max_length=20, choices=STATUS, default="pending_review")
    idempotency_key = models.CharField(max_length=160, unique=True)
    review_note = models.CharField(max_length=500, blank=True)
    payout_reference = models.CharField(max_length=160, blank=True)
    reviewed_by = models.ForeignKey(settings.AUTH_USER_MODEL, null=True, blank=True, on_delete=models.SET_NULL, related_name="padino_reviewed_withdrawals")
    requested_at = models.DateTimeField(auto_now_add=True)
    reviewed_at = models.DateTimeField(null=True, blank=True)
    paid_at = models.DateTimeField(null=True, blank=True)

    class Meta:
        ordering = ["-requested_at"]


class AuditLog(models.Model):
    actor = models.ForeignKey(settings.AUTH_USER_MODEL, null=True, blank=True, on_delete=models.SET_NULL, related_name="padino_audit_events")
    action = models.CharField(max_length=80)
    target_type = models.CharField(max_length=60)
    target_id = models.CharField(max_length=80)
    metadata = models.JSONField(default=dict, blank=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        ordering = ["-created_at"]



class EdgeRequestNonce(models.Model):
    request_id = models.CharField(max_length=80, unique=True)
    expires_at = models.DateTimeField(db_index=True)
    created_at = models.DateTimeField(auto_now_add=True)

    class Meta:
        ordering = ["-created_at"]
