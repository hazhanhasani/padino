package ir.padino.app.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.padino.app.ads.TapsellConsentManager
import ir.padino.app.data.*
import ir.padino.app.ui.theme.PadinoBackground
import ir.padino.app.ui.theme.PadinoGreen
import ir.padino.app.ui.theme.PadinoMuted
import ir.padino.app.ui.theme.PadinoNavy
import ir.padino.app.ui.theme.PadinoRed
import ir.padino.app.ui.theme.PadinoWhite

@Composable
fun PadinoApp(
    viewModel: PadinoViewModel,
    tapsellConfigured: Boolean,
    onAdConsentChoice: (Boolean) -> Unit
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val activity = context as? Activity
    val adAgeEligible = state.profile?.let { profile ->
        profile.ageBand == "adult" || (profile.ageBand == "minor" && profile.guardianStatus == "verified")
    } ?: false
    var showAdConsentDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(tapsellConfigured, state.isAuthenticated, adAgeEligible) {
        if (tapsellConfigured && state.isAuthenticated && adAgeEligible && activity != null &&
            TapsellConsentManager.hasChoice(activity)
        ) {
            TapsellConsentManager.initializeIfEligible(activity, ageEligible = true)
        }
    }

    if (state.isBootstrapping) {
        LoadingScreen()
        return
    }

    if (!state.isAuthenticated) {
        if (state.challengeId == null) {
            LoginScreen(
                state = state,
                onRequestOtp = viewModel::requestOtp,
                onClearMessage = viewModel::clearMessages
            )
        } else {
            OtpScreen(
                state = state,
                onVerify = viewModel::verifyOtp,
                onBack = viewModel::backToPhone,
                onClearMessage = viewModel::clearMessages
            )
        }
        return
    }

    MainShell(
        state = state,
        tapsellConfigured = tapsellConfigured,
        adAgeEligible = adAgeEligible,
        onManageAdConsent = { showAdConsentDialog = true },
        onTabSelected = viewModel::selectTab,
        onRefresh = viewModel::refresh,
        onWatchAd = { zone ->
            if (activity != null) viewModel.watchAd(zone, activity)
        },
        onClaimMission = viewModel::claimMission,
        onUpdateDate = viewModel::updateDateOfBirth,
        onSubmitKyc = viewModel::submitKyc,
        onSubmitGuardian = viewModel::submitGuardianConsent,
        onAddBank = viewModel::addBankAccount,
        onWithdraw = viewModel::requestWithdrawal,
        onLogout = viewModel::logout,
        onClearMessage = viewModel::clearMessages
    )

    if (tapsellConfigured && adAgeEligible && activity != null &&
        (!TapsellConsentManager.hasChoice(activity) || showAdConsentDialog)
    ) {
        AdConsentDialog(
            onChoice = { allowed ->
                onAdConsentChoice(allowed)
                TapsellConsentManager.initializeIfEligible(activity, ageEligible = adAgeEligible)
                showAdConsentDialog = false
            }
        )
    }
}

@Composable
private fun LoadingScreen() {
    Box(
        modifier = Modifier.fillMaxSize().background(PadinoBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BrandMark()
            Spacer(Modifier.height(18.dp))
            CircularProgressIndicator(color = PadinoGreen)
            Spacer(Modifier.height(12.dp))
            Text("در حال آماده‌سازی پادینو", color = PadinoMuted)
        }
    }
}

@Composable
private fun BrandMark() {
    Surface(
        modifier = Modifier.size(66.dp),
        shape = RoundedCornerShape(22.dp),
        color = PadinoNavy
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text("پ", color = PadinoGreen, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LoginScreen(
    state: PadinoUiState,
    onRequestOtp: (String) -> Unit,
    onClearMessage: () -> Unit
) {
    var phone by rememberSaveable { mutableStateOf("") }
    Box(
        modifier = Modifier.fillMaxSize().background(PadinoBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandMark()
            Spacer(Modifier.height(18.dp))
            Text("پادینو", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = PadinoNavy)
            Text("تماشا کن، پاداش بگیر!", color = PadinoGreen, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text("تبلیغات جایزه‌ای و مأموریت‌های روزانه", color = PadinoMuted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = PadinoWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("ورود یا ساخت حساب", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("شماره موبایل خود را وارد کنید تا کد ورود برایتان ارسال شود.", color = PadinoMuted)
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it; onClearMessage() },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("شماره موبایل") },
                        placeholder = { Text("۰۹۱۲۱۲۳۴۵۶۷") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp)
                    )
                    if (state.error != null) MessageBanner(state.error, isError = true)
                    if (state.message != null) MessageBanner(state.message, isError = false)
                    PrimaryButton(
                        text = "دریافت کد ورود",
                        loading = state.isLoading,
                        onClick = { onRequestOtp(phone) }
                    )
                    Text(
                        "با ادامه، شرایط استفاده و سیاست حفظ حریم خصوصی پادینو را می‌پذیرید.",
                        color = PadinoMuted,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun OtpScreen(
    state: PadinoUiState,
    onVerify: (String) -> Unit,
    onBack: () -> Unit,
    onClearMessage: () -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    Box(
        modifier = Modifier.fillMaxSize().background(PadinoBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BrandMark()
            Spacer(Modifier.height(20.dp))
            Text("تأیید شماره موبایل", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("کد شش‌رقمی ارسال‌شده به " + state.phone + " را وارد کنید.", color = PadinoMuted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.take(6); onClearMessage() },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("کد یک‌بارمصرف") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                visualTransformation = PasswordVisualTransformation(),
                shape = RoundedCornerShape(14.dp)
            )
            if (state.error != null) {
                Spacer(Modifier.height(10.dp))
                MessageBanner(state.error, isError = true)
            }
            if (state.message != null) {
                Spacer(Modifier.height(10.dp))
                MessageBanner(state.message, isError = false)
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("تأیید و ورود", state.isLoading, onClick = { onVerify(code) })
            TextButton(onClick = onBack) { Text("ویرایش شماره موبایل") }
            Text("اعتبار کد: " + state.otpExpiresIn + " ثانیه", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun MainShell(
    state: PadinoUiState,
    tapsellConfigured: Boolean,
    adAgeEligible: Boolean,
    onManageAdConsent: () -> Unit,
    onTabSelected: (PadinoTab) -> Unit,
    onRefresh: () -> Unit,
    onWatchAd: (AdZoneDto) -> Unit,
    onClaimMission: (MissionDto) -> Unit,
    onUpdateDate: (String) -> Unit,
    onSubmitKyc: (String, String) -> Unit,
    onSubmitGuardian: (String, String, String) -> Unit,
    onAddBank: (String, String) -> Unit,
    onWithdraw: (String, String) -> Unit,
    onLogout: () -> Unit,
    onClearMessage: () -> Unit
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = PadinoBackground,
        bottomBar = {
            NavigationBar(containerColor = PadinoWhite, tonalElevation = 4.dp) {
                PadinoTab.values().forEach { tab ->
                    NavigationBarItem(
                        selected = state.activeTab == tab,
                        onClick = { onTabSelected(tab) },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    PadinoTab.HOME -> Icons.Outlined.Home
                                    PadinoTab.ADS -> Icons.Outlined.PlayCircleOutline
                                    PadinoTab.MISSIONS -> Icons.Outlined.TaskAlt
                                    PadinoTab.WALLET -> Icons.Outlined.AccountBalanceWallet
                                    PadinoTab.PROFILE -> Icons.Outlined.PersonOutline
                                },
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label) },
                        alwaysShowLabel = true
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BrandMarkSmall()
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("پادینو", fontWeight = FontWeight.Bold, color = PadinoNavy, style = MaterialTheme.typography.titleLarge)
                    Text(state.profile?.phone.orEmpty(), color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "به‌روزرسانی", tint = PadinoNavy)
                }
            }

            if (state.error != null || state.message != null) {
                MessageBanner(
                    text = state.error ?: state.message.orEmpty(),
                    isError = state.error != null,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    onDismiss = onClearMessage
                )
            }

            when (state.activeTab) {
                PadinoTab.HOME -> HomeTab(state, onTabSelected)
                PadinoTab.ADS -> AdsTab(state, onWatchAd)
                PadinoTab.MISSIONS -> MissionsTab(state, onClaimMission)
                PadinoTab.WALLET -> WalletTab(state, onAddBank, onWithdraw)
                PadinoTab.PROFILE -> ProfileTab(state, tapsellConfigured, adAgeEligible, onManageAdConsent, onUpdateDate, onSubmitKyc, onSubmitGuardian, onLogout)
            }
        }
    }
}

@Composable
private fun BrandMarkSmall() {
    Surface(shape = RoundedCornerShape(13.dp), color = PadinoNavy, modifier = Modifier.size(42.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text("پ", color = PadinoGreen, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun HomeTab(state: PadinoUiState, onTabSelected: (PadinoTab) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("سلام، خوش آمدی 👋", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PadinoNavy)
        Text("امروز هم می‌تونی از فعالیت‌های ساده پاداش بگیری.", color = PadinoMuted)
        WalletHeroCard(state.wallet)
        if (state.profile?.dateOfBirth.isNullOrBlank()) {
            InfoCard(
                title = "تکمیل پروفایل",
                body = "برای بررسی شرایط سنی و فعال‌شدن فعالیت‌های درآمدزا، ابتدا تاریخ تولدت را ثبت کن.",
                action = "تکمیل پروفایل",
                onClick = { onTabSelected(PadinoTab.PROFILE) }
            )
        }
        Text("شروع سریع", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction("تماشای تبلیغ", "پاداش برای تکمیل", Icons.Outlined.PlayCircleOutline, Modifier.weight(1f)) {
                onTabSelected(PadinoTab.ADS)
            }
            QuickAction("مأموریت‌ها", "فعالیت‌های روزانه", Icons.Outlined.TaskAlt, Modifier.weight(1f)) {
                onTabSelected(PadinoTab.MISSIONS)
            }
        }
        QuickAction("درخواست برداشت", "تسویه با بررسی دستی", Icons.Outlined.AccountBalanceWallet, Modifier.fillMaxWidth()) {
            onTabSelected(PadinoTab.WALLET)
        }
        Text("آخرین فعالیت‌ها", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (state.ledger.isEmpty()) {
            EmptyCard("هنوز تراکنشی در کیف پول ثبت نشده است.")
        } else {
            state.ledger.take(4).forEach { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PadinoWhite)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(item.description.ifBlank { item.kind }, fontWeight = FontWeight.SemiBold)
                        Text(item.createdAt, color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun WalletHeroCard(wallet: WalletDto?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = PadinoNavy)
    ) {
        Column(Modifier.padding(20.dp)) {
            Text("موجودی قابل برداشت", color = Color(0xFFCFD8E5), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                formatToman(wallet?.availableToman ?: 0L),
                color = PadinoWhite,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                BalanceMini("در انتظار بررسی", wallet?.pendingToman ?: 0L, Modifier.weight(1f))
                BalanceMini("رزرو برداشت", wallet?.reservedToman ?: 0L, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun BalanceMini(label: String, amount: Long, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Color(0xFF1C2C47), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(label, color = Color(0xFFCFD8E5), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(4.dp))
            Text(formatToman(amount), color = PadinoWhite, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AdsTab(state: PadinoUiState, onWatchAd: (AdZoneDto) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader("تبلیغات جایزه‌ای", "با تماشای کامل تبلیغ، رویداد تکمیل برای بررسی ثبت می‌شود.")
        if (state.adZones.isEmpty()) {
            EmptyCard("در حال حاضر جایگاه تبلیغاتی واجد شرایطی برای حساب شما فعال نیست.")
        }
        state.adZones.forEach { zone ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PadinoWhite)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = CircleShape, color = Color(0xFFE7F8F1), modifier = Modifier.size(44.dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = PadinoGreen)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(zone.title.ifBlank { "تبلیغ ویدیویی" }, fontWeight = FontWeight.Bold)
                            Text("شبکه تبلیغاتی تپسل", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatToman(zone.rewardToman), color = PadinoGreen, fontWeight = FontWeight.Bold)
                    }
                    Text("سقف روزانه: " + zone.dailyLimitUser + " بار", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                    PrimaryButton(
                        text = "شروع تماشای تبلیغ",
                        loading = state.isLoading,
                        onClick = { onWatchAd(zone) }
                    )
                }
            }
        }
        InfoCard(
            title = "نحوه تأیید پاداش",
            body = "رویداد تکمیل در برنامه فقط ثبت اولیه است. پاداش پس از تأیید مستقل شبکه تبلیغاتی و تطبیق مالی به موجودی قابل برداشت منتقل می‌شود."
        )
    }
}

@Composable
private fun MissionsTab(state: PadinoUiState, onClaimMission: (MissionDto) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader("مأموریت‌های درآمدزا", "مأموریت‌ها را انجام بده و درخواست بررسی پاداش ثبت کن.")
        if (state.missions.isEmpty()) {
            EmptyCard("فعلاً مأموریت فعالی برای حساب شما وجود ندارد.")
        }
        state.missions.forEach { mission ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PadinoWhite)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(mission.title, fontWeight = FontWeight.Bold)
                            Text(mission.description, color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(formatToman(mission.rewardToman), color = PadinoGreen, fontWeight = FontWeight.Bold)
                    }
                    PrimaryButton(
                        text = "ثبت انجام مأموریت",
                        loading = state.isLoading,
                        onClick = { onClaimMission(mission) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WalletTab(
    state: PadinoUiState,
    onAddBank: (String, String) -> Unit,
    onWithdraw: (String, String) -> Unit
) {
    var iban by rememberSaveable { mutableStateOf("IR") }
    var holderName by rememberSaveable { mutableStateOf(state.profile?.legalName.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf("") }
    var selectedBankId by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionHeader("کیف پول من", "مبالغ به تومان نمایش داده می‌شوند؛ محاسبات مالی در سرور با ریال انجام می‌شود.")
        WalletHeroCard(state.wallet)

        if (state.profile?.dateOfBirth.isNullOrBlank()) {
            InfoCard("تکمیل پروفایل", "برای ثبت حساب بانکی و درخواست برداشت، ابتدا تاریخ تولد خود را در پروفایل ثبت کنید.")
            return
        }
        if (state.profile.ageBand == "under_13") {
            InfoCard("محدودیت سنی", "حساب‌های زیر ۱۳ سال امکان ثبت حساب بانکی یا دریافت پاداش نقدی در پادینو را ندارند.")
            return
        }
        if (state.profile.ageBand == "minor" && state.profile.guardianStatus != "verified") {
            InfoCard("تأیید سرپرست لازم است", "ثبت حساب بانکی و برداشت برای کاربران زیر ۱۸ سال پس از تأیید سرپرست قانونی فعال می‌شود.")
            return
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PadinoWhite)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("حساب‌های بانکی", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (state.bankAccounts.isEmpty()) {
                    Text("هنوز حساب بانکی ثبت نکرده‌ای.", color = PadinoMuted)
                }
                state.bankAccounts.forEach { bank ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedBankId == bank.id,
                            onClick = { selectedBankId = bank.id }
                        )
                        Column(Modifier.weight(1f)) {
                            Text(bank.holderName, fontWeight = FontWeight.SemiBold)
                            Text(bank.ibanMasked, color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                        }
                        StatusPill(
                            text = when (bank.status) {
                                "verified" -> "تأییدشده"
                                "rejected" -> "ردشده"
                                else -> "در انتظار"
                            },
                            positive = bank.status == "verified"
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("ثبت حساب جدید", fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = holderName,
                    onValueChange = { holderName = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("نام صاحب حساب") },
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = iban,
                    onValueChange = { iban = it.uppercase().take(26) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("شماره شبا") },
                    placeholder = { Text("IR000000000000000000000000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                    shape = RoundedCornerShape(14.dp)
                )
                PrimaryButton("ثبت حساب بانکی", state.isLoading, onClick = { onAddBank(iban, holderName) })
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PadinoWhite)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("درخواست برداشت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("حداقل برداشت: " + formatToman(state.wallet?.minimumWithdrawalToman ?: 100_000L) + ". درخواست‌ها به‌صورت دستی بررسی می‌شوند.", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("مبلغ به تومان") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp)
                )
                PrimaryButton(
                    text = "ثبت درخواست برداشت",
                    loading = state.isLoading,
                    enabled = state.bankAccounts.any { it.id == selectedBankId && it.status == "verified" },
                    onClick = { onWithdraw(amount, selectedBankId) }
                )
                if (state.bankAccounts.none { it.status == "verified" }) {
                    Text("برای برداشت، ابتدا باید حساب بانکی شما تأیید شود.", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Text("سوابق برداشت", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        if (state.withdrawals.isEmpty()) {
            EmptyCard("هنوز درخواست برداشتی ثبت نشده است.")
        } else {
            state.withdrawals.forEach { withdrawal ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PadinoWhite)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(formatToman(withdrawal.amountToman), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            StatusPill(withdrawalStatusLabel(withdrawal.status), positive = withdrawal.status == "paid")
                        }
                        Text(withdrawal.requestedAt, color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                        if (!withdrawal.reviewNote.isNullOrBlank()) Text(withdrawal.reviewNote, color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTab(
    state: PadinoUiState,
    tapsellConfigured: Boolean,
    adAgeEligible: Boolean,
    onManageAdConsent: () -> Unit,
    onUpdateDate: (String) -> Unit,
    onSubmitKyc: (String, String) -> Unit,
    onSubmitGuardian: (String, String, String) -> Unit,
    onLogout: () -> Unit
) {
    val profile = state.profile
    var dateOfBirth by rememberSaveable(profile?.dateOfBirth) { mutableStateOf(profile?.dateOfBirth.orEmpty()) }
    var legalName by rememberSaveable(profile?.legalName) { mutableStateOf(profile?.legalName.orEmpty()) }
    var nationalId by rememberSaveable { mutableStateOf("") }
    var guardianName by rememberSaveable { mutableStateOf("") }
    var guardianPhone by rememberSaveable { mutableStateOf("") }
    var consentReference by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionHeader("پروفایل کاربری", "اطلاعات هویتی و شرایط دریافت پاداش را مدیریت کن.")
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = PadinoWhite)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("اطلاعات حساب", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                ProfileLine("شماره موبایل", profile?.phone.orEmpty())
                ProfileLine("گروه سنی", when (profile?.ageBand) {
                    "adult" -> "بزرگسال"
                    "minor" -> "۱۳ تا ۱۷ سال"
                    "under_13" -> "زیر ۱۳ سال"
                    else -> "ثبت نشده"
                })
                ProfileLine("وضعیت احراز هویت", statusText(profile?.kycStatus))
                ProfileLine("وضعیت سرپرست", statusText(profile?.guardianStatus))
            }
        }

        if (profile?.dateOfBirth.isNullOrBlank()) {
            FormCard(title = "ثبت تاریخ تولد") {
                Text("تاریخ را با قالب میلادی وارد کن؛ نمونه: 2000-05-21", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = dateOfBirth,
                    onValueChange = { dateOfBirth = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("تاریخ تولد (YYYY-MM-DD)") },
                    shape = RoundedCornerShape(14.dp)
                )
                PrimaryButton("ذخیره تاریخ تولد", state.isLoading, onClick = { onUpdateDate(dateOfBirth) })
            }
        }

        if (profile?.ageBand == "minor" && profile.guardianStatus != "verified") {
            FormCard(title = "رضایت سرپرست قانونی") {
                Text("برای فعال‌شدن درآمدزایی کاربران زیر ۱۸ سال، بررسی و تأیید سرپرست لازم است.", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(guardianName, { guardianName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام سرپرست") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                OutlinedTextField(guardianPhone, { guardianPhone = it }, modifier = Modifier.fillMaxWidth(), label = { Text("شماره موبایل سرپرست") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), shape = RoundedCornerShape(14.dp))
                OutlinedTextField(consentReference, { consentReference = it }, modifier = Modifier.fillMaxWidth(), label = { Text("مرجع رضایت / توضیح مدرک") }, shape = RoundedCornerShape(14.dp))
                PrimaryButton("ارسال برای بررسی", state.isLoading, onClick = { onSubmitGuardian(guardianName, guardianPhone, consentReference) })
            }
        }

        if (profile?.ageBand == "under_13") {
            InfoCard("محدودیت سنی", "ثبت‌نام امکان‌پذیر است، اما کسب پاداش نقدی برای کاربران زیر ۱۳ سال فعال نیست.")
        }

        val canSubmitKyc = profile != null &&
            !profile.dateOfBirth.isNullOrBlank() &&
            profile.ageBand != "under_13" &&
            (profile.ageBand != "minor" || profile.guardianStatus == "verified")

        if (canSubmitKyc && (profile.kycStatus == "unverified" || profile.kycStatus == "rejected")) {
            FormCard(title = "احراز هویت") {
                Text("اطلاعات هویتی فقط برای بررسی احراز هویت استفاده می‌شود و کد ملی در Backend رمزنگاری می‌شود.", color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(legalName, { legalName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("نام و نام خانوادگی") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                OutlinedTextField(
                    nationalId,
                    { nationalId = it.take(10) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("کد ملی") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp)
                )
                PrimaryButton("ارسال احراز هویت", state.isLoading, onClick = { onSubmitKyc(legalName, nationalId) })
            }
        } else {
            InfoCard("وضعیت احراز هویت", "درخواست احراز هویت شما: " + statusText(profile?.kycStatus))
        }

        if (tapsellConfigured && adAgeEligible) {
            TextButton(onClick = onManageAdConsent) {
                Text("تنظیم رضایت تبلیغات")
            }
        }

        Button(
            onClick = onLogout,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFEDEF), contentColor = PadinoRed)
        ) {
            Text("خروج از حساب")
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ProfileLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = PadinoMuted, modifier = Modifier.weight(1f))
        Text(value.ifBlank { "—" }, fontWeight = FontWeight.SemiBold)
    }
}

private fun statusText(status: String?): String = when (status) {
    "verified" -> "تأیید شده"
    "pending" -> "در انتظار بررسی"
    "rejected" -> "رد شده"
    "unverified" -> "تکمیل نشده"
    "not_required" -> "نیازی نیست"
    else -> "ثبت نشده"
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PadinoNavy)
        Text(subtitle, color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun FormCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PadinoWhite)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    body: String,
    action: String? = null,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF7F1))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = PadinoNavy, fontWeight = FontWeight.Bold)
            Text(body, color = PadinoNavy, style = MaterialTheme.typography.bodySmall)
            if (action != null && onClick != null) {
                TextButton(onClick = onClick) { Text(action, color = PadinoGreen) }
            }
        }
    }
}

@Composable
private fun EmptyCard(text: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PadinoWhite)
    ) {
        Text(text, modifier = Modifier.padding(18.dp), color = PadinoMuted, textAlign = TextAlign.Center)
    }
}

@Composable
private fun StatusPill(text: String, positive: Boolean) {
    Surface(
        color = if (positive) Color(0xFFE7F8F1) else Color(0xFFFFF5DD),
        shape = RoundedCornerShape(50)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            color = if (positive) PadinoGreen else Color(0xFF9A6A00),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun QuickAction(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PadinoWhite)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = RoundedCornerShape(12.dp), color = Color(0xFFE7F8F1), modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = PadinoGreen)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = PadinoNavy)
                Text(subtitle, color = PadinoMuted, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PrimaryButton(
    text: String,
    loading: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled && !loading,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(vertical = 13.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = PadinoGreen,
            contentColor = PadinoWhite,
            disabledContainerColor = Color(0xFFB7DCCD)
        )
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = PadinoWhite, strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MessageBanner(
    text: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = if (isError) Color(0xFFFFEDEF) else Color(0xFFE7F8F1)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text,
                modifier = Modifier.weight(1f),
                color = if (isError) PadinoRed else PadinoNavy,
                style = MaterialTheme.typography.bodySmall
            )
            if (onDismiss != null) {
                TextButton(onClick = onDismiss) { Text("بستن") }
            }
        }
    }
}

@Composable
private fun AdConsentDialog(onChoice: (Boolean) -> Unit) {
    AlertDialog(
        onDismissRequest = { onChoice(false) },
        title = { Text("تنظیمات حریم خصوصی تبلیغات", fontWeight = FontWeight.Bold) },
        text = {
            Text("برای نمایش تبلیغات، کتابخانه تپسل ممکن است از شناسه تبلیغاتی دستگاه استفاده کند. می‌توانید با تبلیغات شخصی‌سازی‌شده موافقت کنید یا آن را رد کنید. این انتخاب بعداً از بخش پروفایل قابل تغییر است.")
        },
        confirmButton = {
            TextButton(onClick = { onChoice(true) }) { Text("موافقم") }
        },
        dismissButton = {
            TextButton(onClick = { onChoice(false) }) { Text("موافق نیستم") }
        },
        containerColor = PadinoWhite
    )
}
