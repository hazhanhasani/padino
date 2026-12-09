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



class EdgeSignatureTests(TestCase):
    def signed_headers(self, path, method="GET", body=b"", request_id=None):
        import base64
        import hashlib
        import hmac
        import time
        import uuid

        secret = "test-edge-secret-value-that-is-at-least-32-bytes"
        timestamp = str(int(time.time()))
        request_id = request_id or str(uuid.uuid4())
        body_hash = hashlib.sha256(body).hexdigest()
        canonical = "\n".join([method, path, timestamp, request_id, body_hash])
        signature = base64.urlsafe_b64encode(
            hmac.new(secret.encode(), canonical.encode(), hashlib.sha256).digest()
        ).decode().rstrip("=")
        return secret, {
            "HTTP_X_PADINO_EDGE_TIMESTAMP": timestamp,
            "HTTP_X_PADINO_EDGE_REQUEST_ID": request_id,
            "HTTP_X_PADINO_EDGE_BODY_SHA256": body_hash,
            "HTTP_X_PADINO_EDGE_SIGNATURE": signature,
        }

    def test_signed_edge_request_and_replay_protection(self):
        from django.test import Client, override_settings

        secret, headers = self.signed_headers("/api/v1/health")
        with override_settings(PADINO_REQUIRE_EDGE_SIGNATURE=True, EDGE_SHARED_SECRET=secret):
            client = Client()
            response = client.get("/api/v1/health", **headers)
            self.assertEqual(response.status_code, 200)
            replay = client.get("/api/v1/health", **headers)
            self.assertEqual(replay.status_code, 409)

    def test_unsigned_edge_request_is_rejected(self):
        from django.test import Client, override_settings

        with override_settings(
            PADINO_REQUIRE_EDGE_SIGNATURE=True,
            EDGE_SHARED_SECRET="test-edge-secret-value-that-is-at-least-32-bytes",
        ):
            response = Client().get("/api/v1/health")
            self.assertEqual(response.status_code, 401)



class AdZoneListTests(TestCase):
    def setUp(self):
        from datetime import date
        self.user = User.objects.create_user(username="09120000003", password=None)
        Profile.objects.create(user=self.user, phone=self.user.username, date_of_birth=date(1990, 1, 1))
        self.client = APIClient()
        token = Token.objects.create(user=self.user)
        self.client.credentials(HTTP_AUTHORIZATION=f"Token {token.key}")
        self.enabled_zone = AdZone.objects.create(
            external_zone_id="tapsell-live-zone", title="تبلیغ جایزه‌ای",
            reward_rial=2500, enabled=True,
        )
        AdZone.objects.create(external_zone_id="disabled-zone", reward_rial=2500, enabled=False)
        AdZone.objects.create(external_zone_id="zero-reward-zone", reward_rial=0, enabled=True)

    def test_only_enabled_payable_zones_are_listed(self):
        response = self.client.get("/api/v1/ads/zones")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(len(response.data), 1)
        self.assertEqual(response.data[0]["id"], str(self.enabled_zone.id))
        self.assertEqual(response.data[0]["reward_toman"], 250)

    def test_under_thirteen_user_sees_no_ad_zones(self):
        from datetime import date, timedelta
        profile = self.user.padino_profile
        profile.date_of_birth = date.today() - timedelta(days=12 * 365)
        profile.save(update_fields=["date_of_birth"])
        response = self.client.get("/api/v1/ads/zones")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.data, [])



class WalletMinimumTests(TestCase):
    def setUp(self):
        from datetime import date
        self.user = User.objects.create_user(username="09120000004", password=None)
        Profile.objects.create(user=self.user, phone=self.user.username, date_of_birth=date(1990, 1, 1))
        WalletBalance.objects.create(user=self.user)
        self.client = APIClient()
        token = Token.objects.create(user=self.user)
        self.client.credentials(HTTP_AUTHORIZATION=f"Token {token.key}")

    def test_wallet_exposes_server_configured_minimum_withdrawal(self):
        response = self.client.get("/api/v1/wallet")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.data["minimum_withdrawal_rial"], 1_000_000)
        self.assertEqual(response.data["minimum_withdrawal_toman"], 100_000)
