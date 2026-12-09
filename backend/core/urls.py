from django.urls import path
from .api import (
    AdClientEvent, AdZones, AdminAdSessionAction, AdminMissionClaimAction, AdminWithdrawalAction,
    AdminWithdrawalQueue, BankAccounts, CreateAdSession, GuardianConsent, Health,
    LedgerHistory, Me, MissionClaimCreate, Missions, RequestOTP, SubmitKYC, VerifyOTP,
    Wallet, Withdrawals,
)

urlpatterns = [
    path("health", Health.as_view()),
    path("auth/request-otp", RequestOTP.as_view()),
    path("auth/verify-otp", VerifyOTP.as_view()),
    path("me", Me.as_view()),
    path("me/kyc", SubmitKYC.as_view()),
    path("me/guardian-consent", GuardianConsent.as_view()),
    path("me/bank-accounts", BankAccounts.as_view()),
    path("missions", Missions.as_view()),
    path("missions/<uuid:mission_id>/claim", MissionClaimCreate.as_view()),
    path("ads/zones", AdZones.as_view()),
    path("ads/sessions", CreateAdSession.as_view()),
    path("ads/sessions/<uuid:session_id>/event", AdClientEvent.as_view()),
    path("wallet", Wallet.as_view()),
    path("wallet/ledger", LedgerHistory.as_view()),
    path("withdrawals", Withdrawals.as_view()),
    path("admin/withdrawals", AdminWithdrawalQueue.as_view()),
    path("admin/withdrawals/<uuid:withdrawal_id>/action", AdminWithdrawalAction.as_view()),
    path("admin/ad-sessions/<uuid:session_id>/action", AdminAdSessionAction.as_view()),
    path("admin/mission-claims/<uuid:claim_id>/action", AdminMissionClaimAction.as_view()),
]
