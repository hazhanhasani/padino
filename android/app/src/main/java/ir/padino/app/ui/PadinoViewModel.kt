package ir.padino.app.ui

import android.app.Activity
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import ir.padino.app.BuildConfig
import ir.padino.app.data.*
import ir.tapsell.mediation.Tapsell
import ir.tapsell.mediation.ad.AdStateListener
import ir.tapsell.mediation.ad.request.RequestResultListener
import ir.tapsell.mediation.ad.show.AdShowCompletionState
import org.json.JSONObject
import retrofit2.HttpException
import java.util.UUID
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class PadinoTab(val label: String) {
    HOME("خانه"),
    ADS("تبلیغات"),
    MISSIONS("مأموریت‌ها"),
    WALLET("کیف پول"),
    PROFILE("پروفایل")
}

data class PadinoUiState(
    val isBootstrapping: Boolean = true,
    val isAuthenticated: Boolean = false,
    val isLoading: Boolean = false,
    val activeTab: PadinoTab = PadinoTab.HOME,
    val phone: String = "",
    val challengeId: String? = null,
    val otpExpiresIn: Int = 0,
    val profile: ProfileDto? = null,
    val wallet: WalletDto? = null,
    val adZones: List<AdZoneDto> = emptyList(),
    val missions: List<MissionDto> = emptyList(),
    val bankAccounts: List<BankAccountDto> = emptyList(),
    val withdrawals: List<WithdrawalDto> = emptyList(),
    val ledger: List<LedgerTransactionDto> = emptyList(),
    val error: String? = null,
    val message: String? = null
)

class PadinoViewModel(application: Application) : AndroidViewModel(application) {
    private val tokenStore = SecureTokenStore(application)
    private val api = ApiFactory.create(tokenStore)
    private val _state = MutableStateFlow(PadinoUiState())
    val state = _state.asStateFlow()

    init {
        viewModelScope.launch {
            if (tokenStore.read().isNullOrBlank()) {
                _state.update { it.copy(isBootstrapping = false) }
            } else {
                _state.update { it.copy(isAuthenticated = true) }
                refresh()
                _state.update { it.copy(isBootstrapping = false) }
            }
        }
    }

    fun requestOtp(rawPhone: String) {
        val phone = normalizeIranPhone(rawPhone)
        if (phone == null) {
            setError("شماره موبایل معتبر ایران وارد کنید.")
            return
        }
        viewModelScope.launch {
            setBusy(true)
            try {
                val response = api.requestOtp(OtpRequest(phone))
                _state.update {
                    it.copy(
                        phone = phone,
                        challengeId = response.challengeId,
                        otpExpiresIn = response.expiresIn,
                        error = null,
                        message = "کد ورود ارسال شد."
                    )
                }
            } catch (error: Exception) {
                setError(error.toUserMessage())
            } finally {
                setBusy(false)
            }
        }
    }

    fun verifyOtp(rawCode: String) {
        val code = rawCode.mapNotNull { char ->
            when (char) {
                in '0'..'9' -> char
                in '۰'..'۹' -> ('0'.code + char.code - '۰'.code).toChar()
                in '٠'..'٩' -> ('0'.code + char.code - '٠'.code).toChar()
                else -> null
            }
        }.joinToString("")
        val current = _state.value
        val challengeId = current.challengeId
        if (challengeId.isNullOrBlank() || code.length != 6) {
            setError("کد شش‌رقمی را درست وارد کنید.")
            return
        }
        viewModelScope.launch {
            setBusy(true)
            try {
                val response = api.verifyOtp(OtpVerifyRequest(current.phone, challengeId, code))
                tokenStore.save(response.token)
                _state.update {
                    it.copy(
                        isAuthenticated = true,
                        challengeId = null,
                        activeTab = PadinoTab.HOME,
                        profile = response.profile,
                        error = null,
                        message = if (response.isNewUser) "حساب پادینو ساخته شد." else "خوش برگشتید."
                    )
                }
                refresh()
            } catch (error: Exception) {
                setError(error.toUserMessage())
            } finally {
                setBusy(false)
            }
        }
    }

    fun backToPhone() {
        _state.update { it.copy(challengeId = null, error = null, message = null) }
    }

    fun selectTab(tab: PadinoTab) {
        _state.update { it.copy(activeTab = tab, error = null, message = null) }
        if (tab == PadinoTab.HOME || tab == PadinoTab.WALLET) refresh()
    }

    fun refresh() {
        if (!_state.value.isAuthenticated) return
        viewModelScope.launch {
            try {
                coroutineScope {
                    val profile = async { runCatching { api.getMe() }.getOrNull() }
                    val wallet = async { runCatching { api.getWallet() }.getOrNull() }
                    val zones = async { runCatching { api.getAdZones() }.getOrNull() }
                    val missions = async { runCatching { api.getMissions() }.getOrNull() }
                    val banks = async { runCatching { api.getBankAccounts() }.getOrNull() }
                    val withdrawals = async { runCatching { api.getWithdrawals() }.getOrNull() }
                    val ledger = async { runCatching { api.getLedger() }.getOrNull() }
                    _state.update {
                        it.copy(
                            profile = profile.await() ?: it.profile,
                            wallet = wallet.await() ?: it.wallet,
                            adZones = zones.await() ?: it.adZones,
                            missions = missions.await() ?: it.missions,
                            bankAccounts = banks.await() ?: it.bankAccounts,
                            withdrawals = withdrawals.await() ?: it.withdrawals,
                            ledger = ledger.await() ?: it.ledger
                        )
                    }
                }
            } catch (error: Exception) {
                setError(error.toUserMessage())
            }
        }
    }

    fun updateDateOfBirth(isoDate: String) {
        if (!isoDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) {
            setError("تاریخ را با قالب میلادی YYYY-MM-DD وارد کنید.")
            return
        }
        runAction {
            api.updateProfile(UpdateProfileRequest(isoDate))
            "تاریخ تولد ذخیره شد."
        }
    }

    fun submitKyc(name: String, nationalId: String) {
        val asciiNationalId = toEnglishDigits(nationalId)
        if (name.isBlank() || asciiNationalId.length != 10 || !asciiNationalId.all(Char::isDigit)) {
            setError("نام و کد ملی ده‌رقمی معتبر وارد کنید.")
            return
        }
        runAction {
            api.submitKyc(KycRequest(name.trim(), asciiNationalId))
            "درخواست احراز هویت برای بررسی ارسال شد."
        }
    }

    fun submitGuardianConsent(name: String, phone: String, reference: String) {
        val normalizedPhone = normalizeIranPhone(phone)
        if (name.isBlank() || normalizedPhone == null || reference.isBlank()) {
            setError("نام، شماره موبایل و مرجع رضایت سرپرست را کامل کنید.")
            return
        }
        runAction {
            api.submitGuardianConsent(GuardianConsentRequest(name.trim(), normalizedPhone, reference.trim()))
            "اطلاعات سرپرست برای بررسی ارسال شد."
        }
    }

    fun claimMission(mission: MissionDto) {
        runAction {
            val result = api.claimMission(mission.id)
            if (result.created) "درخواست مأموریت ثبت شد و در انتظار بررسی است."
            else "این مأموریت امروز قبلاً ثبت شده است."
        }
    }

    fun addBankAccount(ibanRaw: String, holderName: String) {
        val iban = ibanRaw.filterNot(Char::isWhitespace).uppercase()
        val holderType = if (_state.value.profile?.ageBand == "minor") "guardian" else "user"
        if (!iban.matches(Regex("^IR\\d{24}$")) || holderName.isBlank()) {
            setError("شماره شبای معتبر با IR و ۲۴ رقم و نام صاحب حساب را وارد کنید.")
            return
        }
        runAction {
            val response = api.createBankAccount(CreateBankAccountRequest(holderType, holderName.trim(), iban))
            if (response.created) "حساب بانکی ثبت شد و پس از تأیید قابل استفاده است."
            else "این حساب بانکی قبلاً ثبت شده است."
        }
    }

    fun requestWithdrawal(amountTomanRaw: String, bankAccountId: String) {
        val amountToman = toEnglishDigits(amountTomanRaw).filter(Char::isDigit).toLongOrNull()
        val minimumToman = _state.value.wallet?.minimumWithdrawalToman ?: 100_000L
        if (amountToman == null || amountToman < minimumToman) {
            setError("حداقل مبلغ برداشت فعلی " + formatToman(minimumToman) + " است.")
            return
        }
        val amountRial = try {
            Math.multiplyExact(amountToman, 10L)
        } catch (_: ArithmeticException) {
            setError("مبلغ واردشده بیش از حد مجاز است.")
            return
        }
        if (bankAccountId.isBlank()) {
            setError("ابتدا یک حساب بانکی انتخاب کنید.")
            return
        }
        runAction {
            api.createWithdrawal(
                UUID.randomUUID().toString(),
                CreateWithdrawalRequest(bankAccountId, amountRial)
            )
            "درخواست برداشت ثبت شد؛ مبلغ تا پایان بررسی مالی رزرو می‌ماند."
        }
    }

    fun watchAd(zone: AdZoneDto, activity: Activity) {
        if (!BuildConfig.TAPSELL_CONFIGURED) {
            setError("شناسه برنامه تپسل هنوز در تنظیمات ساخت وارد نشده است.")
            return
        }
        if (zone.provider.lowercase() != "tapsell") {
            setError("این جایگاه تبلیغاتی هنوز به SDK فعال متصل نشده است.")
            return
        }
        viewModelScope.launch {
            setBusy(true)
            try {
                val session = api.createAdSession(CreateAdSessionRequest(zone.id))
                api.sendAdEvent(session.sessionId, AdEventRequest("started"))
                _state.update { it.copy(error = null, message = "در حال آماده‌سازی تبلیغ…") }
                Tapsell.requestRewardedAd(session.externalZoneId, object : RequestResultListener {
                    override fun onFailure(message: String) {
                        sendAdEvent(session.sessionId, "failed")
                        setError("تبلیغ در حال حاضر در دسترس نیست. $message")
                    }

                    override fun onSuccess(adId: String) {
                        Tapsell.showRewardedAd(adId, activity, object : AdStateListener.Rewarded {
                            override fun onAdClicked() = Unit

                            override fun onAdClosed(completionState: AdShowCompletionState) {
                                sendAdEvent(session.sessionId, "closed", onSuccess = { refresh() })
                            }

                            override fun onAdFailed(message: String) {
                                sendAdEvent(session.sessionId, "failed")
                                setError("نمایش تبلیغ ناموفق بود. $message")
                            }

                            override fun onAdImpression() = Unit

                            override fun onRewarded() {
                                sendAdEvent(
                                    session.sessionId,
                                    "rewarded",
                                    onSuccess = { response ->
                                        _state.update { it.copy(message = response.detail, error = null) }
                                    },
                                    onFailure = {
                                        setError("تکمیل تبلیغ دریافت شد، اما ثبت رویداد در سرور ناموفق بود. لطفاً وضعیت را دوباره بررسی کنید.")
                                    }
                                )
                            }
                        })
                    }
                })
            } catch (error: Exception) {
                setError(error.toUserMessage())
            } finally {
                setBusy(false)
            }
        }
    }

    fun logout() {
        tokenStore.clear()
        _state.value = PadinoUiState(isBootstrapping = false)
    }

    fun clearMessages() {
        _state.update { it.copy(error = null, message = null) }
    }

    private fun sendAdEvent(
        sessionId: String,
        event: String,
        onSuccess: ((AdEventResponse) -> Unit)? = null,
        onFailure: ((Throwable) -> Unit)? = null
    ) {
        viewModelScope.launch {
            try {
                val response = api.sendAdEvent(sessionId, AdEventRequest(event))
                onSuccess?.invoke(response)
            } catch (error: Exception) {
                Log.w("PadinoAds", "Unable to submit ad telemetry event: $event", error)
                onFailure?.invoke(error)
            }
        }
    }

    private fun runAction(action: suspend () -> String) {
        viewModelScope.launch {
            setBusy(true)
            try {
                val message = action()
                _state.update { it.copy(message = message, error = null) }
                refresh()
            } catch (error: Exception) {
                setError(error.toUserMessage())
            } finally {
                setBusy(false)
            }
        }
    }

    private fun setBusy(value: Boolean) {
        _state.update { it.copy(isLoading = value) }
    }

    private fun setError(value: String) {
        _state.update { it.copy(error = value, message = null) }
    }

    private fun Throwable.toUserMessage(): String {
        if (this is HttpException) {
            val body = runCatching { response()?.errorBody()?.string() }.getOrNull()
            val detail = runCatching { JSONObject(body.orEmpty()).optString("detail") }.getOrNull()
            if (!detail.isNullOrBlank() && detail != "null") return detail
            return when (code()) {
                401 -> "نشست شما معتبر نیست؛ دوباره وارد شوید."
                403 -> "این عملیات برای وضعیت فعلی حساب شما مجاز نیست."
                429 -> "تعداد درخواست‌ها زیاد است؛ کمی بعد دوباره تلاش کنید."
                503 -> "این سرویس هنوز در محیط عملیاتی فعال نشده است."
                else -> "خطای سرور (" + code() + "). دوباره تلاش کنید."
            }
        }
        val raw = message.orEmpty()
        return when {
            raw.contains("Unable to resolve host", ignoreCase = true) ||
                raw.contains("Failed to connect", ignoreCase = true) ->
                "ارتباط با سرور برقرار نشد. آدرس API و وضعیت سرور را بررسی کنید."
            raw.isNotBlank() -> raw
            else -> "خطای نامشخص رخ داد. دوباره تلاش کنید."
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PadinoViewModel::class.java)) {
                return PadinoViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}

fun toEnglishDigits(raw: String): String = raw.map { char ->
    when (char) {
        in '۰'..'۹' -> ('0'.code + char.code - '۰'.code).toChar()
        in '٠'..'٩' -> ('0'.code + char.code - '٠'.code).toChar()
        else -> char
    }
}.joinToString("")
