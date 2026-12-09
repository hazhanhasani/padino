import base64
import hashlib
import hmac
import time
from datetime import timedelta

from django.conf import settings
from django.db import IntegrityError
from django.http import JsonResponse
from django.utils import timezone

from .models import EdgeRequestNonce


class EdgeSignatureMiddleware:
    """Verify the HMAC contract used by the Padino Cloudflare Worker."""

    def __init__(self, get_response):
        self.get_response = get_response

    def __call__(self, request):
        if not settings.PADINO_REQUIRE_EDGE_SIGNATURE or not request.path.startswith("/api/v1/"):
            return self.get_response(request)

        secret = settings.EDGE_SHARED_SECRET
        if not secret or len(secret) < 32:
            return JsonResponse({"detail": "Edge signature verification is not configured."}, status=503)

        timestamp = request.META.get("HTTP_X_PADINO_EDGE_TIMESTAMP", "")
        request_id = request.META.get("HTTP_X_PADINO_EDGE_REQUEST_ID", "")
        supplied_body_hash = request.META.get("HTTP_X_PADINO_EDGE_BODY_SHA256", "")
        supplied_signature = request.META.get("HTTP_X_PADINO_EDGE_SIGNATURE", "")
        try:
            timestamp_int = int(timestamp)
        except (TypeError, ValueError):
            return JsonResponse({"detail": "Invalid edge timestamp."}, status=401)

        now = int(time.time())
        if abs(now - timestamp_int) > 300 or not request_id or len(request_id) > 80:
            return JsonResponse({"detail": "Expired or invalid edge request."}, status=401)

        actual_body_hash = hashlib.sha256(request.body).hexdigest()
        if not hmac.compare_digest(actual_body_hash, supplied_body_hash):
            return JsonResponse({"detail": "Edge body digest mismatch."}, status=401)

        canonical = "\n".join([
            request.method.upper(),
            request.get_full_path(),
            timestamp,
            request_id,
            actual_body_hash,
        ])
        digest = hmac.new(secret.encode(), canonical.encode(), hashlib.sha256).digest()
        expected_signature = base64.urlsafe_b64encode(digest).decode().rstrip("=")
        if not hmac.compare_digest(expected_signature, supplied_signature):
            return JsonResponse({"detail": "Invalid edge signature."}, status=401)

        try:
            EdgeRequestNonce.objects.create(
                request_id=request_id,
                expires_at=timezone.now() + timedelta(minutes=10),
            )
        except IntegrityError:
            return JsonResponse({"detail": "Replayed edge request."}, status=409)

        return self.get_response(request)
