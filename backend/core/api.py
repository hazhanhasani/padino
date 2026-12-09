import hmac
from datetime import timedelta

from django.conf import settings
from django.contrib.auth.models import User
from django.db import transaction
from django.shortcuts import get_object_or_404
from django.utils import timezone
from rest_framework import serializers, status
from rest_framework.authtoken.models import Token
from rest_framework.permissions import AllowAny, IsAdminUser, IsAuthenticated
from rest_framework.response import Response
from rest_framework.throttling import AnonRateThrottle
from rest_framework.views import APIView

from .models import AdSession, AdZone, AuditLog, BankAccount, LedgerTransaction, Mission, MissionClaim, OTPChallenge, Profile, WalletBalance, Withdrawal
from .services import assert_can_earn, assert_can_withdraw, deliver_otp, digest_sensitive, encrypt_sensitive, normalize_iban, normalize_phone, otp_code, otp_hash, release_withdrawal, reserve_withdrawal, reward_pending, reward_release, withdrawal_paid


def profile_for(user):
    profile, _ = Profile.objects.get_or_create(user=user, defaults={"phone": user.username})
    WalletBalance.objects.get_or_create(user=user)
    return profile


def audit(actor, action, target, target_id, metadata=None):
    AuditLog.objects.create(actor=actor, action=action, target_type=target, target_id=str(target_id), metadata=metadata or {})


def withdrawal_data(item):
    return {
        "id": str(item.id), "amount_rial": item.amount_rial, "amount_toman": item.amount_rial // 10,
        "status": item.status, "bank_account_id": str(item.bank_account_id),
        "requested_at": item.requested_at, "reviewed_at": item.reviewed_at, "paid_at": item.paid_at,
        "review_note": item.review_note, "payout_reference": item.payout_reference,
    }


class OTPThrottle(AnonRateThrottle):
    scope = "otp"


class RequestOTP(APIView):
    permission_classes = [AllowAny]
    authentication_classes = []
    throttle_classes = [OTPThrottle]

    def post(self, request):
        try:
            phone = normalize_phone(request.data.get("phone"))
        except ValueError as exc:
            return Response({"detail": str(exc)}, status=400)
        recent = OTPChallenge.objects.filter(phone=phone, created_at__gte=timezone.now() - timedelta(minutes=1)).count()
        if recent >= 3:
            return Response({"detail": "برای دریافت کد کمی صبر کنید."}, status=429)
        code = otp_code()
        challenge = OTPChallenge.objects.create(phone=phone, code_digest="0" * 64, expires_at=timezone.now() + timedelta(seconds=settings.OTP_TTL_SECONDS))
        challenge.code_digest = otp_hash(challenge.id, code)
        challenge.save(update_fields=["code_digest"])
        try:
            deliver_otp(phone, code)
        except RuntimeError:
            challenge.delete()
            return Response({"detail": "درگاه پیامک هنوز برای محیط عملیاتی پیکربندی نشده است."}, status=503)
        return Response({"challenge_id": str(challenge.id), "expires_in": settings.OTP_TTL_SECONDS})


class VerifyOTP(APIView):
    permission_classes = [AllowAny]
    authentication_classes = []
    throttle_classes = [OTPThrottle]

    def post(self, request):
        challenge_id = request.data.get("challenge_id")
        code = str(request.data.get("code", ""))
        try:
            phone = normalize_phone(request.data.get("phone"))
        except ValueError as exc:
            return Response({"detail": str(exc)}, status=400)
        if not challenge_id or len(code) != 6 or not code.isdigit():
            return Response({"detail": "شناسه درخواست و کد شش‌رقمی لازم است."}, status=400)
        with transaction.atomic():
            challenge = OTPChallenge.objects.select_for_update().filter(id=challenge_id, phone=phone).first()
            if not challenge or not challenge.usable():
                return Response({"detail": "کد نامعتبر یا منقضی شده است."}, status=400)
            if challenge.attempts >= settings.OTP_MAX_ATTEMPTS:
                return Response({"detail": "تعداد تلاش مجاز تمام شده است."}, status=429)
            if not hmac.compare_digest(challenge.code_digest, otp_hash(challenge.id, code)):
                challenge.attempts += 1
                challenge.save(update_fields=["attempts"])
                return Response({"detail": "کد واردشده صحیح نیست."}, status=400)
            challenge.consumed_at = timezone.now()
            challenge.save(update_fields=["consumed_at"])
            user, created = User.objects.get_or_create(username=phone)
            if created:
                user.set_unusable_password()
                user.save(update_fields=["password"])
            profile_for(user)
            token, _ = Token.objects.get_or_create(user=user)
        p = user.padino_profile
        return Response({
            "token": token.key, "is_new_user": created,
            "profile": {"phone": p.phone, "date_of_birth": p.date_of_birth, "age_band": p.age_band(), "kyc_status": p.kyc_status, "guardian_status": p.guardian_status},
        })


class Health(APIView):
    permission_classes = [AllowAny]
    authentication_classes = []

    def get(self, request):
        return Response({"service": "padino-backend", "status": "ok", "api_version": "v1"})


class Me(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        p = profile_for(request.user)
        return Response({"phone": p.phone, "date_of_birth": p.date_of_birth, "age_band": p.age_band(), "legal_name": p.legal_name, "kyc_status": p.kyc_status, "guardian_status": p.guardian_status})

    def patch(self, request):
        p = profile_for(request.user)
        from django.utils.dateparse import parse_date
        dob = parse_date(str(request.data.get("date_of_birth", "")))
        if not dob or dob > timezone.localdate():
            return Response({"detail": "تاریخ تولد معتبر وارد کنید."}, status=400)
        if p.kyc_status != "unverified" or p.national_id_digest:
            return Response({"detail": "پس از ارسال احراز هویت، تغییر تاریخ تولد فقط از طریق پشتیبانی ممکن است."}, status=409)
        p.date_of_birth = dob
        p.save(update_fields=["date_of_birth", "updated_at"])
        return self.get(request)


class SubmitKYC(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request):
        name = str(request.data.get("legal_name", "")).strip()
        national_id = str(request.data.get("national_id", "")).strip()
        if not name or len(name) > 160 or not national_id.isdigit() or len(national_id) != 10:
            return Response({"detail": "نام و کد ملی معتبر لازم است."}, status=400)
        p = profile_for(request.user)
        age = p.age()
        if age is None or age < 13:
            return Response({"detail": "برای احراز هویت مالی، ثبت تاریخ تولد معتبر و حداقل سن ۱۳ سال لازم است."}, status=403)
        if age < 18 and p.guardian_status != "verified":
            return Response({"detail": "ابتدا رضایت سرپرست قانونی باید تأیید شود."}, status=403)
        digest = digest_sensitive(national_id)
        if Profile.objects.exclude(pk=p.pk).filter(national_id_digest=digest).exists():
            return Response({"detail": "این شناسه هویتی قبلاً ثبت شده است."}, status=409)
        try:
            encrypted = encrypt_sensitive(national_id)
        except Exception:
            return Response({"detail": "کلید رمزنگاری اطلاعات هویتی پیکربندی نشده است."}, status=503)
        p.legal_name, p.national_id_encrypted, p.national_id_digest, p.kyc_status = name, encrypted, digest, "pending"
        p.save(update_fields=["legal_name", "national_id_encrypted", "national_id_digest", "kyc_status", "updated_at"])
        return Response({"kyc_status": "pending"}, status=202)


class GuardianConsent(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request):
        p = profile_for(request.user)
        age = p.age()
        if age is None or age >= 18:
            return Response({"detail": "این فرایند فقط برای کاربران زیر ۱۸ سال است."}, status=400)
        name = str(request.data.get("guardian_name", "")).strip()
        ref = str(request.data.get("consent_reference", "")).strip()
        try:
            phone = normalize_phone(request.data.get("guardian_phone"))
        except ValueError as exc:
            return Response({"detail": str(exc)}, status=400)
        if not name or not ref:
            return Response({"detail": "اطلاعات سرپرست و مرجع رضایت لازم است."}, status=400)
        p.guardian_name, p.guardian_phone, p.guardian_reference, p.guardian_status = name, phone, ref, "pending"
        p.save(update_fields=["guardian_name", "guardian_phone", "guardian_reference", "guardian_status", "updated_at"])
        return Response({"guardian_status": "pending"}, status=202)


class BankAccounts(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        rows = BankAccount.objects.filter(user=request.user).order_by("-created_at")
        return Response([{"id": str(x.id), "holder_type": x.holder_type, "holder_name": x.holder_name, "iban_masked": f"IR********************{x.iban_last4}", "status": x.status, "verified_at": x.verified_at} for x in rows])

    def post(self, request):
        p = profile_for(request.user)
        age = p.age()
        if age is None:
            return Response({"detail": "ابتدا تاریخ تولد را در پروفایل ثبت کنید."}, status=403)
        if age < 13:
            return Response({"detail": "ثبت حساب بانکی برای کاربران زیر ۱۳ سال فعال نیست."}, status=403)
        if age < 18 and p.guardian_status != "verified":
            return Response({"detail": "ابتدا رضایت سرپرست قانونی باید تأیید شود."}, status=403)

        holder_type = request.data.get("holder_type", "user")
        holder_name = str(request.data.get("holder_name", "")).strip()
        if not holder_name or holder_type not in {"user", "guardian"}:
            return Response({"detail": "نام صاحب حساب و نوع مالکیت لازم است."}, status=400)
        if age < 18 and holder_type != "guardian":
            return Response({"detail": "برای افراد زیر ۱۸ سال حساب سرپرست لازم است."}, status=400)
        if age < 18 and (not p.guardian_name or holder_name.casefold() != p.guardian_name.casefold()):
            return Response({"detail": "نام صاحب حساب باید با نام سرپرست تأییدشده مطابقت داشته باشد."}, status=400)
        if age >= 18 and holder_type != "user":
            return Response({"detail": "حساب بانکی باید متعلق به خود کاربر باشد."}, status=400)
        if age >= 18 and p.legal_name and holder_name.casefold() != p.legal_name.casefold():
            return Response({"detail": "نام صاحب حساب باید با نام احرازشده کاربر مطابقت داشته باشد."}, status=400)

        try:
            iban = normalize_iban(request.data.get("iban"))
            encrypted = encrypt_sensitive(iban)
        except ValueError as exc:
            return Response({"detail": str(exc)}, status=400)
        except RuntimeError:
            return Response({"detail": "کلید رمزنگاری اطلاعات بانکی پیکربندی نشده است."}, status=503)

        digest = digest_sensitive(iban)
        account, created = BankAccount.objects.get_or_create(user=request.user, iban_digest=digest, defaults={
            "holder_type": holder_type, "holder_name": holder_name, "iban_encrypted": encrypted, "iban_last4": iban[-4:], "status": "pending",
        })
        return Response({"id": str(account.id), "status": account.status, "created": created}, status=201 if created else 200)


class Missions(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        p = profile_for(request.user)
        if not p.can_earn():
            return Response([])
        age = p.age()
        rows = [m for m in Mission.objects.filter(is_active=True) if m.available() and age >= m.minimum_age and (age >= 18 or not m.requires_guardian_consent or p.guardian_status == "verified")]
        return Response([{"id": str(m.id), "code": m.code, "title": m.title, "description": m.description, "kind": m.kind, "reward_rial": m.reward_rial, "reward_toman": m.reward_rial // 10} for m in rows])


class MissionClaimCreate(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request, mission_id):
        mission = get_object_or_404(Mission, pk=mission_id, is_active=True)
        try:
            assert_can_earn(profile_for(request.user), mission.minimum_age)
        except ValueError as exc:
            return Response({"detail": str(exc)}, status=403)
        if not mission.available():
            return Response({"detail": "بودجه یا ظرفیت مأموریت کافی نیست."}, status=409)
        claim, created = MissionClaim.objects.get_or_create(
            mission=mission, user=request.user, claim_date=timezone.localdate(),
            defaults={"evidence": str(request.data.get("evidence", ""))[:4000]},
        )
        return Response({"id": str(claim.id), "status": claim.status, "created": created}, status=201 if created else 200)


class AdZones(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        profile = profile_for(request.user)
        if not profile.can_earn():
            return Response([])
        age = profile.age()
        rows = AdZone.objects.filter(enabled=True, age_minimum__lte=age).order_by("title")
        return Response([{
            "id": str(zone.id),
            "provider": zone.provider,
            "external_zone_id": zone.external_zone_id,
            "title": zone.title,
            "reward_rial": zone.reward_rial,
            "reward_toman": zone.reward_rial // 10,
            "daily_limit_user": zone.daily_limit_user,
        } for zone in rows if zone.reward_rial > 0])


class CreateAdSession(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request):
        zone = get_object_or_404(AdZone, pk=request.data.get("zone_id"), enabled=True)
        try:
            assert_can_earn(profile_for(request.user), zone.age_minimum)
        except ValueError as exc:
            return Response({"detail": str(exc)}, status=403)
        if zone.reward_rial <= 0:
            return Response({"detail": "پاداش این جایگاه هنوز تنظیم نشده است."}, status=409)
        count = AdSession.objects.filter(user=request.user, zone=zone, created_at__date=timezone.localdate()).count()
        if zone.daily_limit_user and count >= zone.daily_limit_user:
            return Response({"detail": "سقف روزانه تبلیغات تکمیل شده است."}, status=429)
        item = AdSession.objects.create(user=request.user, zone=zone, reward_rial=zone.reward_rial)
        return Response({"session_id": str(item.id), "provider": zone.provider, "external_zone_id": zone.external_zone_id, "reward_rial": item.reward_rial, "reward_toman": item.reward_rial // 10, "status": item.status}, status=201)


class AdClientEvent(APIView):
    permission_classes = [IsAuthenticated]

    def post(self, request, session_id):
        item = get_object_or_404(AdSession, pk=session_id, user=request.user)
        event = request.data.get("event")
        if event not in {"started", "rewarded", "closed", "skipped", "failed"}:
            return Response({"detail": "رویداد معتبر نیست."}, status=400)
        if item.status in {"verified_pending", "released", "rejected"}:
            return Response({"detail": "وضعیت جلسه نهایی شده است."}, status=409)
        item.client_event = event
        if event == "started" and item.status == "created":
            item.status = "started"
        elif event == "rewarded" and item.status in {"created", "started"}:
            item.status = "client_rewarded"
            item.client_rewarded_at = timezone.now()
        elif event in {"skipped", "failed"} and item.status in {"created", "started"}:
            item.status = "rejected"
        item.save()
        return Response({"session_id": str(item.id), "status": item.status, "reward_status": "not_credited", "detail": "رویداد SDK به‌تنهایی موجودی قابل برداشت ایجاد نمی‌کند."})


class Wallet(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        w, _ = WalletBalance.objects.get_or_create(user=request.user)
        return Response({
            "currency": "IRR", "display_currency": "TOMAN",
            "pending_rial": w.pending_rial, "available_rial": w.available_rial, "reserved_rial": w.reserved_rial, "paid_total_rial": w.paid_total_rial,
            "pending_toman": w.pending_rial // 10, "available_toman": w.available_rial // 10, "reserved_toman": w.reserved_rial // 10, "paid_total_toman": w.paid_total_rial // 10,
            "minimum_withdrawal_rial": settings.MIN_WITHDRAWAL_RIAL,
            "minimum_withdrawal_toman": settings.MIN_WITHDRAWAL_RIAL // 10,
        })


class LedgerHistory(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        rows = LedgerTransaction.objects.filter(user=request.user).prefetch_related("entries")[:100]
        return Response([{
            "id": str(x.id), "kind": x.kind, "reference_type": x.reference_type, "reference_id": x.reference_id,
            "description": x.description, "created_at": x.created_at,
            "entries": [{"account_code": e.account_code, "amount_rial": e.amount_rial} for e in x.entries.all()],
        } for x in rows])


class Withdrawals(APIView):
    permission_classes = [IsAuthenticated]

    def get(self, request):
        rows = Withdrawal.objects.filter(user=request.user).select_related("bank_account")[:100]
        return Response([withdrawal_data(x) for x in rows])

    def post(self, request):
        key = request.headers.get("Idempotency-Key", "").strip()
        if not key or len(key) > 120:
            return Response({"detail": "هدر Idempotency-Key الزامی است."}, status=400)
        try:
            amount = int(request.data.get("amount_rial", 0))
        except (TypeError, ValueError):
            return Response({"detail": "مبلغ معتبر نیست."}, status=400)
        if amount < settings.MIN_WITHDRAWAL_RIAL:
            return Response({"detail": "مبلغ کمتر از حداقل برداشت است.", "minimum_rial": settings.MIN_WITHDRAWAL_RIAL}, status=400)
        bank = get_object_or_404(BankAccount, pk=request.data.get("bank_account_id"), user=request.user)
        try:
            assert_can_withdraw(profile_for(request.user), bank)
        except ValueError as exc:
            return Response({"detail": str(exc)}, status=403)
        scoped_key = f"{request.user.pk}:{key}"
        with transaction.atomic():
            existing = Withdrawal.objects.filter(idempotency_key=scoped_key).first()
            if existing:
                return Response(withdrawal_data(existing))
            wallet, _ = WalletBalance.objects.select_for_update().get_or_create(user=request.user)
            if wallet.available_rial < amount:
                return Response({"detail": "موجودی قابل برداشت کافی نیست."}, status=400)
            item = Withdrawal.objects.create(user=request.user, bank_account=bank, amount_rial=amount, status="pending_review", idempotency_key=scoped_key)
            reserve_withdrawal(request.user, amount, item.id, actor=request.user)
        return Response(withdrawal_data(item), status=201)


class AdminWithdrawalQueue(APIView):
    permission_classes = [IsAdminUser]

    def get(self, request):
        rows = Withdrawal.objects.filter(status__in=["pending_review", "approved"]).select_related("user", "bank_account")[:250]
        return Response([{**withdrawal_data(x), "username": x.user.username, "holder_name": x.bank_account.holder_name, "iban_masked": f"IR********************{x.bank_account.iban_last4}"} for x in rows])


class AdminWithdrawalAction(APIView):
    permission_classes = [IsAdminUser]

    def post(self, request, withdrawal_id):
        action = request.data.get("action")
        with transaction.atomic():
            item = get_object_or_404(Withdrawal.objects.select_for_update().select_related("user"), pk=withdrawal_id)
            if action == "approve" and item.status == "pending_review":
                try:
                    assert_can_withdraw(item.user.padino_profile, item.bank_account)
                except ValueError as exc:
                    return Response({"detail": str(exc)}, status=403)
                item.status = "approved"
            elif action == "reject" and item.status in {"pending_review", "approved"}:
                release_withdrawal(item.user, item.amount_rial, item.id, actor=request.user)
                item.status = "rejected"
            elif action == "mark_paid" and item.status == "approved" and request.data.get("payout_reference"):
                if not request.user.is_superuser:
                    return Response({"detail": "ثبت پرداخت نهایی فقط برای مدیر ارشد مجاز است."}, status=403)
                try:
                    assert_can_withdraw(item.user.padino_profile, item.bank_account)
                except ValueError as exc:
                    return Response({"detail": str(exc)}, status=403)
                withdrawal_paid(item.user, item.amount_rial, item.id, actor=request.user)
                item.status = "paid"
                item.paid_at = timezone.now()
                item.payout_reference = str(request.data["payout_reference"])[:160]
            else:
                return Response({"detail": "انتقال وضعیت درخواست مجاز نیست."}, status=409)
            item.review_note = str(request.data.get("review_note", ""))[:500]
            item.reviewed_by = request.user
            item.reviewed_at = timezone.now()
            item.save()
            audit(request.user, f"withdrawal_{action}", "withdrawal", item.id, {"amount_rial": item.amount_rial})
        return Response(withdrawal_data(item))


class AdminAdSessionAction(APIView):
    permission_classes = [IsAdminUser]

    def post(self, request, session_id):
        action = request.data.get("action")
        with transaction.atomic():
            item = get_object_or_404(AdSession.objects.select_for_update().select_related("user", "zone"), pk=session_id)
            if action == "verify":
                evidence = str(request.data.get("evidence_reference", "")).strip()
                if item.status != "client_rewarded" or not evidence or item.reward_rial <= 0:
                    return Response({"detail": "رویداد تکمیل و مرجع مستند تطبیق الزامی است."}, status=400)
                try:
                    assert_can_earn(item.user.padino_profile, item.zone.age_minimum)
                except ValueError as exc:
                    return Response({"detail": str(exc)}, status=403)
                reward_pending(item.user, item.reward_rial, "ad_session", item.id, f"ad-session:{item.id}:pending", actor=request.user)
                item.status, item.evidence_reference, item.verified_at = "verified_pending", evidence[:160], timezone.now()
            elif action == "release" and item.status == "verified_pending":
                reward_release(item.user, item.reward_rial, "ad_session", item.id, f"ad-session:{item.id}:release", actor=request.user)
                item.status, item.released_at = "released", timezone.now()
            elif action == "reject" and item.status in {"created", "started", "client_rewarded"}:
                item.status = "rejected"
            else:
                return Response({"detail": "انتقال وضعیت مجاز نیست."}, status=409)
            item.save()
            audit(request.user, f"ad_session_{action}", "ad_session", item.id, {"evidence": item.evidence_reference})
        return Response({"id": str(item.id), "status": item.status})


class AdminMissionClaimAction(APIView):
    permission_classes = [IsAdminUser]

    def post(self, request, claim_id):
        action = request.data.get("action")
        with transaction.atomic():
            claim = get_object_or_404(MissionClaim.objects.select_for_update().select_related("user", "mission"), pk=claim_id)
            mission = Mission.objects.select_for_update().get(pk=claim.mission_id)
            if action == "approve" and claim.status == "pending":
                if mission.budget_rial < mission.reserved_rial + mission.spent_rial + mission.reward_rial:
                    return Response({"detail": "بودجه مأموریت کافی نیست."}, status=409)
                try:
                    assert_can_earn(claim.user.padino_profile, mission.minimum_age)
                except ValueError as exc:
                    return Response({"detail": str(exc)}, status=403)
                tx = reward_pending(claim.user, mission.reward_rial, "mission_claim", claim.id, f"mission-claim:{claim.id}:pending", kind="mission_reward_pending", actor=request.user)
                mission.reserved_rial += mission.reward_rial
                mission.save(update_fields=["reserved_rial"])
                claim.status, claim.ledger_transaction = "approved", tx
            elif action == "release" and claim.status == "approved" and claim.ledger_transaction_id:
                reward_release(claim.user, mission.reward_rial, "mission_claim", claim.id, f"mission-claim:{claim.id}:release", actor=request.user)
                mission.reserved_rial -= mission.reward_rial
                mission.spent_rial += mission.reward_rial
                mission.save(update_fields=["reserved_rial", "spent_rial"])
                claim.status = "rewarded"
            elif action == "reject" and claim.status == "pending":
                claim.status = "rejected"
            else:
                return Response({"detail": "انتقال وضعیت مأموریت مجاز نیست."}, status=409)
            claim.review_note = str(request.data.get("review_note", ""))[:500]
            claim.reviewed_by, claim.reviewed_at = request.user, timezone.now()
            claim.save()
            audit(request.user, f"mission_claim_{action}", "mission_claim", claim.id, {"mission": mission.code})
        return Response({"id": str(claim.id), "status": claim.status})
