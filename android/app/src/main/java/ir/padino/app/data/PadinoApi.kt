package ir.padino.app.data

import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface PadinoApi {
    @POST("auth/request-otp")
    suspend fun requestOtp(@Body body: OtpRequest): OtpRequestResponse

    @POST("auth/verify-otp")
    suspend fun verifyOtp(@Body body: OtpVerifyRequest): OtpVerifyResponse

    @GET("me")
    suspend fun getMe(): ProfileDto

    @PATCH("me")
    suspend fun updateProfile(@Body body: UpdateProfileRequest): ProfileDto

    @POST("me/kyc")
    suspend fun submitKyc(@Body body: KycRequest): StatusResponse

    @POST("me/guardian-consent")
    suspend fun submitGuardianConsent(@Body body: GuardianConsentRequest): StatusResponse

    @GET("me/bank-accounts")
    suspend fun getBankAccounts(): List<BankAccountDto>

    @POST("me/bank-accounts")
    suspend fun createBankAccount(@Body body: CreateBankAccountRequest): CreateBankAccountResponse

    @GET("ads/zones")
    suspend fun getAdZones(): List<AdZoneDto>

    @POST("ads/sessions")
    suspend fun createAdSession(@Body body: CreateAdSessionRequest): AdSessionDto

    @POST("ads/sessions/{sessionId}/event")
    suspend fun sendAdEvent(
        @Path("sessionId") sessionId: String,
        @Body body: AdEventRequest
    ): AdEventResponse

    @GET("missions")
    suspend fun getMissions(): List<MissionDto>

    @POST("missions/{missionId}/claim")
    suspend fun claimMission(
        @Path("missionId") missionId: String
    ): MissionClaimResponse

    @GET("wallet")
    suspend fun getWallet(): WalletDto

    @GET("wallet/ledger")
    suspend fun getLedger(): List<LedgerTransactionDto>

    @GET("withdrawals")
    suspend fun getWithdrawals(): List<WithdrawalDto>

    @POST("withdrawals")
    suspend fun createWithdrawal(
        @Header("Idempotency-Key") idempotencyKey: String,
        @Body body: CreateWithdrawalRequest
    ): WithdrawalDto
}
