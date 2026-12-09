from django.contrib import admin
from .models import AdSession, AdZone, AuditLog, BankAccount, EdgeRequestNonce, LedgerEntry, LedgerTransaction, Mission, MissionClaim, OTPChallenge, Profile, WalletBalance, Withdrawal


@admin.register(Profile)
class ProfileAdmin(admin.ModelAdmin):
    list_display = ("phone", "kyc_status", "guardian_status", "date_of_birth", "created_at")
    list_filter = ("kyc_status", "guardian_status")
    search_fields = ("phone", "legal_name", "national_id_digest")
    readonly_fields = ("national_id_encrypted", "national_id_digest", "created_at", "updated_at")


@admin.register(AdZone)
class AdZoneAdmin(admin.ModelAdmin):
    list_display = ("title", "provider", "external_zone_id", "reward_rial", "daily_limit_user", "enabled")
    list_filter = ("provider", "enabled")
    search_fields = ("title", "external_zone_id")


@admin.register(Mission)
class MissionAdmin(admin.ModelAdmin):
    list_display = ("title", "code", "kind", "reward_rial", "budget_rial", "reserved_rial", "spent_rial", "is_active")
    list_filter = ("kind", "is_active")
    search_fields = ("title", "code")


@admin.register(BankAccount)
class BankAccountAdmin(admin.ModelAdmin):
    list_display = ("holder_name", "holder_type", "iban_last4", "status", "verified_at", "created_at")
    list_filter = ("holder_type", "status")
    search_fields = ("holder_name", "iban_digest")
    readonly_fields = ("iban_encrypted", "iban_digest", "iban_last4", "created_at")


@admin.register(WalletBalance)
class WalletBalanceAdmin(admin.ModelAdmin):
    list_display = ("user", "pending_rial", "available_rial", "reserved_rial", "paid_total_rial", "updated_at")
    readonly_fields = ("pending_rial", "available_rial", "reserved_rial", "paid_total_rial", "updated_at")


@admin.register(LedgerTransaction)
class LedgerTransactionAdmin(admin.ModelAdmin):
    list_display = ("id", "user", "kind", "reference_type", "reference_id", "idempotency_key", "created_at")
    list_filter = ("kind",)
    search_fields = ("idempotency_key", "reference_id", "user__username")
    readonly_fields = tuple(f.name for f in LedgerTransaction._meta.fields)


@admin.register(LedgerEntry)
class LedgerEntryAdmin(admin.ModelAdmin):
    list_display = ("transaction", "account_code", "user", "amount_rial", "created_at")
    list_filter = ("account_code",)
    readonly_fields = tuple(f.name for f in LedgerEntry._meta.fields)


@admin.register(AdSession)
class AdSessionAdmin(admin.ModelAdmin):
    list_display = ("id", "user", "zone", "status", "client_event", "reward_rial", "created_at")
    list_filter = ("status", "zone__provider")
    search_fields = ("user__username", "evidence_reference")


@admin.register(MissionClaim)
class MissionClaimAdmin(admin.ModelAdmin):
    list_display = ("id", "mission", "user", "status", "claim_date", "reviewed_by")
    list_filter = ("status", "mission")
    search_fields = ("user__username", "mission__code")


@admin.register(Withdrawal)
class WithdrawalAdmin(admin.ModelAdmin):
    list_display = ("id", "user", "amount_rial", "status", "bank_account", "requested_at")
    list_filter = ("status",)
    search_fields = ("user__username", "payout_reference")
    readonly_fields = ("idempotency_key", "requested_at", "paid_at")


@admin.register(OTPChallenge)
class OTPChallengeAdmin(admin.ModelAdmin):
    list_display = ("phone", "attempts", "expires_at", "consumed_at", "created_at")
    readonly_fields = tuple(f.name for f in OTPChallenge._meta.fields)


@admin.register(AuditLog)
class AuditLogAdmin(admin.ModelAdmin):
    list_display = ("actor", "action", "target_type", "target_id", "created_at")
    list_filter = ("action", "target_type")
    readonly_fields = tuple(f.name for f in AuditLog._meta.fields)



@admin.register(EdgeRequestNonce)
class EdgeRequestNonceAdmin(admin.ModelAdmin):
    list_display = ("request_id", "expires_at", "created_at")
    search_fields = ("request_id",)
    readonly_fields = ("request_id", "expires_at", "created_at")
