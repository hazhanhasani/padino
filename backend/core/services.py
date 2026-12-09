import hashlib
import hmac
import logging
import re
import secrets

from cryptography.fernet import Fernet
from django.conf import settings
from django.db import transaction

from .models import LedgerEntry, LedgerTransaction, WalletBalance

log = logging.getLogger("padino.sms")


def normalize_phone(value):
    phone = re.sub(r"[\s\-()]", "", str(value or ""))
    if phone.startswith("+98"):
        phone = "0" + phone[3:]
    elif phone.startswith("0098"):
        phone = "0" + phone[4:]
    if not re.fullmatch(r"09\d{9}", phone):
        raise ValueError("شماره موبایل ایران معتبر نیست.")
    return phone


def normalize_iban(value):
    iban = re.sub(r"\s+", "", str(value or "")).upper()
    if not re.fullmatch(r"IR\d{24}", iban):
        raise ValueError("شماره شبا باید با IR و ۲۴ رقم وارد شود.")
    return iban


def otp_code():
    return f"{secrets.randbelow(1_000_000):06d}"


def otp_hash(challenge_id, code):
    return hmac.new(settings.SECRET_KEY.encode(), f"{challenge_id}:{code}".encode(), hashlib.sha256).hexdigest()


def digest_sensitive(value):
    pepper = settings.PADINO_HASH_PEPPER or settings.SECRET_KEY
    return hmac.new(pepper.encode(), value.encode(), hashlib.sha256).hexdigest()


def encrypt_sensitive(value):
    if not settings.PADINO_FIELD_ENCRYPTION_KEY:
        raise RuntimeError("Encryption key is not configured.")
    return Fernet(settings.PADINO_FIELD_ENCRYPTION_KEY.encode()).encrypt(value.encode()).decode()


def deliver_otp(phone, code):
    if settings.DEBUG and settings.SMS_BACKEND == "console":
        log.warning("PADINO DEVELOPMENT OTP for %s: %s", phone, code)
        return
    raise RuntimeError("Production SMS adapter is not configured.")


def assert_can_earn(profile, minimum_age=13):
    age = profile.age()
    if age is None:
        raise ValueError("ابتدا تاریخ تولد را ثبت کنید.")
    if age < max(13, minimum_age):
        raise ValueError("کسب پاداش برای این گروه سنی فعال نیست.")
    if age < 18 and profile.guardian_status != "verified":
        raise ValueError("تأیید سرپرست قانونی لازم است.")


def assert_can_withdraw(profile, bank):
    age = profile.age()
    if age is None or age < 13:
        raise ValueError("شرایط سنی برداشت احراز نشده است.")
    if profile.kyc_status != "verified":
        raise ValueError("احراز هویت باید تأیید شود.")
    if age < 18:
        if profile.guardian_status != "verified" or bank.holder_type != "guardian":
            raise ValueError("تأیید سرپرست و حساب بانکی سرپرست لازم است.")
    elif bank.holder_type != "user":
        raise ValueError("حساب بانکی باید متعلق به خود کاربر باشد.")
    if bank.status != "verified" or not bank.verified_at:
        raise ValueError("حساب بانکی هنوز تأیید نشده است.")


@transaction.atomic
def post_ledger(*, user, kind, ref_type, ref_id, key, entries, changes, actor=None, description=""):
    if not key or not entries or sum(int(e["amount_rial"]) for e in entries) != 0:
        raise ValueError("Ledger transaction must have a unique key and balanced entries.")
    tx, created = LedgerTransaction.objects.get_or_create(
        idempotency_key=key,
        defaults={
            "user": user, "kind": kind, "reference_type": ref_type,
            "reference_id": str(ref_id), "created_by": actor, "description": description,
        },
    )
    if not created:
        if tx.user_id != user.pk or tx.kind != kind:
            raise ValueError("Idempotency key conflict.")
        return tx
    wallet, _ = WalletBalance.objects.select_for_update().get_or_create(user=user)
    for field, delta in changes.items():
        if field not in {"pending_rial", "available_rial", "reserved_rial", "paid_total_rial"}:
            raise ValueError("Unsupported wallet field.")
        value = int(getattr(wallet, field)) + int(delta)
        if value < 0:
            raise ValueError("Insufficient wallet balance.")
        setattr(wallet, field, value)
    LedgerEntry.objects.bulk_create([
        LedgerEntry(transaction=tx, account_code=e["account_code"], user=e.get("user", user), amount_rial=int(e["amount_rial"]))
        for e in entries
    ])
    wallet.save(update_fields=[*changes.keys(), "updated_at"])
    return tx


def reward_pending(user, amount, ref_type, ref_id, key, kind="ad_reward_pending", actor=None):
    amount = int(amount)
    if amount <= 0:
        raise ValueError("Reward must be positive.")
    return post_ledger(
        user=user, kind=kind, ref_type=ref_type, ref_id=ref_id, key=key, actor=actor,
        entries=[{"account_code": "USER_PENDING", "amount_rial": amount},
                 {"account_code": "PLATFORM_REWARD_EXPENSE", "user": None, "amount_rial": -amount}],
        changes={"pending_rial": amount}, description="Verified reward awaiting release",
    )


def reward_release(user, amount, ref_type, ref_id, key, actor=None):
    amount = int(amount)
    return post_ledger(
        user=user, kind="reward_release", ref_type=ref_type, ref_id=ref_id, key=key, actor=actor,
        entries=[{"account_code": "USER_PENDING", "amount_rial": -amount},
                 {"account_code": "USER_AVAILABLE", "amount_rial": amount}],
        changes={"pending_rial": -amount, "available_rial": amount}, description="Reward released after reconciliation",
    )


def reserve_withdrawal(user, amount, withdrawal_id, actor=None):
    return post_ledger(
        user=user, kind="withdrawal_reserve", ref_type="withdrawal", ref_id=withdrawal_id,
        key=f"withdrawal:{withdrawal_id}:reserve", actor=actor,
        entries=[{"account_code": "USER_AVAILABLE", "amount_rial": -amount},
                 {"account_code": "USER_RESERVED", "amount_rial": amount}],
        changes={"available_rial": -amount, "reserved_rial": amount}, description="Withdrawal funds reserved",
    )


def release_withdrawal(user, amount, withdrawal_id, actor=None):
    return post_ledger(
        user=user, kind="withdrawal_release", ref_type="withdrawal", ref_id=withdrawal_id,
        key=f"withdrawal:{withdrawal_id}:release", actor=actor,
        entries=[{"account_code": "USER_RESERVED", "amount_rial": -amount},
                 {"account_code": "USER_AVAILABLE", "amount_rial": amount}],
        changes={"reserved_rial": -amount, "available_rial": amount}, description="Withdrawal reserve released",
    )


def withdrawal_paid(user, amount, withdrawal_id, actor=None):
    return post_ledger(
        user=user, kind="withdrawal_paid", ref_type="withdrawal", ref_id=withdrawal_id,
        key=f"withdrawal:{withdrawal_id}:paid", actor=actor,
        entries=[{"account_code": "USER_RESERVED", "amount_rial": -amount},
                 {"account_code": "USER_PAID", "amount_rial": amount}],
        changes={"reserved_rial": -amount, "paid_total_rial": amount}, description="Bank transfer manually confirmed",
    )
