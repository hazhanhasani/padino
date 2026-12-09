from datetime import timedelta

from django.core.management.base import BaseCommand
from django.utils import timezone

from core.models import EdgeRequestNonce


class Command(BaseCommand):
    help = "Delete expired Cloudflare edge request nonces."

    def handle(self, *args, **options):
        deleted, _ = EdgeRequestNonce.objects.filter(expires_at__lt=timezone.now()).delete()
        self.stdout.write(self.style.SUCCESS(f"Deleted {deleted} expired nonce records."))
