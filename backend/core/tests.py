from datetime import date, timedelta
from django.contrib.auth.models import User
from django.test import TestCase
from rest_framework.authtoken.models import Token
from rest_framework.test import APIClient
from .models import AdZone, Profile, WalletBalance
from .services import reward_pending, reward_release, reserve_withdrawal, release_withdrawal


class LedgerTests(TestCase):
    def setUp(self):
        self.user = User.objects.create_user(username="09120000001", password=None)
        Profile.objects.create(user=self.user, phone=self.user.username, date_of_birth=date(1990, 1, 1))
        self.wallet = WalletBalance.objects.create(user=self.user)

    def test_reward_is_idempotent(self):
        reward_pending(self.user, 5000, "test", "1", "test:reward:1")
        reward_pending(self.user, 5000, "test", "1", "test:reward:1")
        self.wallet.refresh_from_db()
        self.assertEqual(self.wallet.pending_rial, 5000)

    def test_rejected_withdrawal_restores_available(self):
        reward_pending(self.user, 20000, "test", "2", "test:reward:2")
        reward_release(self.user, 20000, "test", "2", "test:release:2")
        reserve_withdrawal(self.user, 12000, "wd-1")
        release_withdrawal(self.user, 12000, "wd-1")
        self.wallet.refresh_from_db()
        self.assertEqual(self.wallet.available_rial, 20000)
        self.assertEqual(self.wallet.reserved_rial, 0)

    def test_minor_without_guardian_cannot_earn(self):
        p = self.user.padino_profile
        p.date_of_birth = date.today() - timedelta(days=16 * 365)
        p.guardian_status = "pending"
        p.save()
        self.assertFalse(p.can_earn())


class AdRewardTests(TestCase):
    def setUp(self):
        self.user = User.objects.create_user(username="09120000002", password=None)
        Profile.objects.create(user=self.user, phone=self.user.username, date_of_birth=date(1990, 1, 1))
        WalletBalance.objects.create(user=self.user)
        self.zone = AdZone.objects.create(external_zone_id="demo-zone", reward_rial=1000, enabled=True)
        self.client = APIClient()
        token = Token.objects.create(user=self.user)
        self.client.credentials(HTTP_AUTHORIZATION=f"Token {token.key}")

    def test_client_reward_callback_does_not_credit_wallet(self):
        response = self.client.post("/api/v1/ads/sessions", {"zone_id": str(self.zone.id)}, format="json")
        self.assertEqual(response.status_code, 201)
        session_id = response.data["session_id"]
        response = self.client.post(f"/api/v1/ads/sessions/{session_id}/event", {"event": "rewarded"}, format="json")
        self.assertEqual(response.data["reward_status"], "not_credited")
        self.assertEqual(WalletBalance.objects.get(user=self.user).pending_rial, 0)
