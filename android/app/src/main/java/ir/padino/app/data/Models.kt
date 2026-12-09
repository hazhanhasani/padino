package ir.padino.app.data

import com.google.gson.annotations.SerializedName

data class OtpRequest(val phone: String)
data class OtpRequestResponse(
    @SerializedName("challenge_id") val challengeId: String,
    @SerializedName("expires_in") val expiresIn: Int
)
data class OtpVerifyRequest(
    val phone: String,
    @SerializedName("challenge_id") val challengeId: String,
    val code: String
)
data class OtpVerifyResponse(
    val token: String,
    @SerializedName("is_new_user") val isNewUser: Boolean,
    val profile: ProfileDto
)

data class ProfileDto(
    val phone: String,
    @SerializedName("date_of_birth") val dateOfBirth: String?,
    @SerializedName("age_band") val ageBand: String,
    @SerializedName("legal_name") val legalName: String?,
    @SerializedName("kyc_status") val kycStatus: String,
    @SerializedName("guardian_status") val guardianStatus: String
)

data class UpdateProfileRequest(
    @SerializedName("date_of_birth") val dateOfBirth: String
)
data class KycRequest(
    @SerializedName("legal_name") val legalName: String,
    @SerializedName("national_id") val nationalId: String
)
data class GuardianConsentRequest(
    @SerializedName("guardian_name") val guardianName: String,
    @SerializedName("guardian_phone") val guardianPhone: String,
    @SerializedName("consent_reference") val consentReference: String
)
data class StatusResponse(val status: String? = null, @SerializedName("kyc_status") val kycStatus: String? = null)

data class BankAccountDto(
    val id: String,
    @SerializedName("holder_type") val holderType: String,
    @SerializedName("holder_name") val holderName: String,
    @SerializedName("iban_masked") val ibanMasked: String,
    val status: String,
    @SerializedName("verified_at") val verifiedAt: String?
)
data class CreateBankAccountRequest(
    @SerializedName("holder_type") val holderType: String,
    @SerializedName("holder_name") val holderName: String,
    val iban: String
)
data class CreateBankAccountResponse(
    val id: String,
    val status: String,
    val created: Boolean
)

data class MissionDto(
    val id: String,
    val code: String,
    val title: String,
    val description: String,
    val kind: String,
    @SerializedName("reward_rial") val rewardRial: Long,
    @SerializedName("reward_toman") val rewardToman: Long
)
data class MissionClaimResponse(
    val id: String,
    val status: String,
    val created: Boolean
)

data class AdZoneDto(
    val id: String,
    val provider: String,
    @SerializedName("external_zone_id") val externalZoneId: String,
    val title: String,
    @SerializedName("reward_rial") val rewardRial: Long,
    @SerializedName("reward_toman") val rewardToman: Long,
    @SerializedName("daily_limit_user") val dailyLimitUser: Int
)
data class CreateAdSessionRequest(@SerializedName("zone_id") val zoneId: String)
data class AdSessionDto(
    @SerializedName("session_id") val sessionId: String,
    val provider: String,
    @SerializedName("external_zone_id") val externalZoneId: String,
    @SerializedName("reward_rial") val rewardRial: Long,
    @SerializedName("reward_toman") val rewardToman: Long,
    val status: String
)
data class AdEventRequest(val event: String)
data class AdEventResponse(
    @SerializedName("session_id") val sessionId: String,
    val status: String,
    @SerializedName("reward_status") val rewardStatus: String,
    val detail: String
)

data class WalletDto(
    val currency: String,
    @SerializedName("display_currency") val displayCurrency: String,
    @SerializedName("pending_rial") val pendingRial: Long,
    @SerializedName("available_rial") val availableRial: Long,
    @SerializedName("reserved_rial") val reservedRial: Long,
    @SerializedName("paid_total_rial") val paidTotalRial: Long,
    @SerializedName("pending_toman") val pendingToman: Long,
    @SerializedName("available_toman") val availableToman: Long,
    @SerializedName("reserved_toman") val reservedToman: Long,
    @SerializedName("paid_total_toman") val paidTotalToman: Long,
    @SerializedName("minimum_withdrawal_rial") val minimumWithdrawalRial: Long,
    @SerializedName("minimum_withdrawal_toman") val minimumWithdrawalToman: Long
)

data class LedgerEntryDto(
    @SerializedName("account_code") val accountCode: String,
    @SerializedName("amount_rial") val amountRial: Long
)
data class LedgerTransactionDto(
    val id: String,
    val kind: String,
    @SerializedName("reference_type") val referenceType: String,
    @SerializedName("reference_id") val referenceId: String,
    val description: String,
    @SerializedName("created_at") val createdAt: String,
    val entries: List<LedgerEntryDto>
)

data class WithdrawalDto(
    val id: String,
    @SerializedName("amount_rial") val amountRial: Long,
    @SerializedName("amount_toman") val amountToman: Long,
    val status: String,
    @SerializedName("bank_account_id") val bankAccountId: String,
    @SerializedName("requested_at") val requestedAt: String,
    @SerializedName("reviewed_at") val reviewedAt: String?,
    @SerializedName("paid_at") val paidAt: String?,
    @SerializedName("review_note") val reviewNote: String?,
    @SerializedName("payout_reference") val payoutReference: String?
)

data class CreateWithdrawalRequest(
    @SerializedName("bank_account_id") val bankAccountId: String,
    @SerializedName("amount_rial") val amountRial: Long
)
