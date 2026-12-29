package com.slabs.cardcircle

import android.os.Bundle
import com.slabs.cardcircle.feature.access.*
import com.slabs.cardcircle.feature.notifications.*
import com.slabs.cardcircle.navigation.Destination
import com.slabs.cardcircle.feature.wallet.WalletViewModel
import com.slabs.cardcircle.feature.wallet.WalletPanel
import com.slabs.cardcircle.core.ui.UiState
import com.slabs.cardcircle.feature.circles.InboxPanel
import com.slabs.cardcircle.feature.circles.InboxFilter
import com.slabs.cardcircle.feature.circles.InboxViewModel
import com.slabs.cardcircle.feature.circles.InboxState
import com.slabs.cardcircle.feature.identity.IdentityPanel
import com.slabs.cardcircle.feature.circles.CircleViewModel
import com.slabs.cardcircle.feature.circles.CreateCirclePanel
import androidx.fragment.app.FragmentActivity
import com.slabs.cardcircle.feature.lock.AppLockViewModel
import com.slabs.cardcircle.feature.lock.DevicePrompt
import com.slabs.cardcircle.feature.lock.LockedScreen
import com.slabs.cardcircle.feature.lock.LockSetting
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.slabs.cardcircle.feature.auth.LoginScreen
import com.slabs.cardcircle.feature.auth.LoginState
import com.slabs.cardcircle.feature.auth.LoginViewModel
import com.slabs.cardcircle.feature.auth.chooseGoogleCredential
import com.slabs.cardcircle.feature.identity.IdentityViewModel
import com.slabs.cardcircle.feature.profile.ProfilePanel
import com.slabs.cardcircle.feature.profile.ProfileViewModel
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.*
import androidx.compose.foundation.isSystemInDarkTheme
import com.slabs.cardcircle.navigation.CardCircleShell
import com.slabs.cardcircle.core.ui.theme.CardCircleTheme
import com.slabs.cardcircle.core.ui.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    private val lock by viewModels<AppLockViewModel>()
    private lateinit var prompt: DevicePrompt

    override fun onStart() {
        lock.foreground()
        super.onStart()
    }

    override fun onStop() {
        if (!isChangingConfigurations) lock.background()
        super.onStop()
    }
    private val login by viewModels<LoginViewModel>()
    private val identity by viewModels<IdentityViewModel>()
    private val notices by viewModels<NoticeViewModel>()
    private val access by viewModels<AccessViewModel>()
    private val wallet by viewModels<WalletViewModel>()
    private val inbox by viewModels<InboxViewModel>()
    private val circles by viewModels<CircleViewModel>()
    private val profile by viewModels<ProfileViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prompt = DevicePrompt(this, lock)
        val preferences = getSharedPreferences("appearance", MODE_PRIVATE)
        setContent {
            var mode by remember { mutableStateOf(ThemeMode.restore(preferences.getString("theme", null))) }
            val dark = mode.isDark(isSystemInDarkTheme())
            LaunchedEffect(dark) {
                val bars = SystemBarStyle.auto(0x22FFFFFF, 0x55000000) { dark }
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            CardCircleTheme(dark) {
                val state by login.state.collectAsState()
                val session = lock.session
                LaunchedEffect(session.enabled) {
                    if (android.os.Build.VERSION.SDK_INT >= 33) {
                        setRecentsScreenshotEnabled(!session.enabled)
                    }
                }
                if (session.locked) {
                    LockedScreen(session, lock.message, prompt::show)
                    LaunchedEffect(Unit) { prompt.show() }
                } else if (state == LoginState.SignedIn) {
                    val identityState by identity.state.collectAsState()
                    val code = (identityState as? UiState.Content)?.value
                    var reload by remember { mutableIntStateOf(0) }
                    LaunchedEffect(code, reload) { if (code != null) inbox.observe(code) }
                    val observed by inbox.state.collectAsState()
                    val visible = if (code != null && observed.owner == code) observed else InboxState()
                    var walletRetry by remember { mutableIntStateOf(0) }
                    LaunchedEffect(code, walletRetry) { if (code != null) wallet.observe(code) }
                    var pendingReview by remember { mutableStateOf(login.reviewPending()) }
                    if (pendingReview) {
                        val details by profile.state.collectAsState()
                        com.slabs.cardcircle.feature.profile.ProfileReview(
                            details, identityState, identity::retry, profile::reload, profile::save,
                            login::requestSignOut
                        ) {
                            login.finishReview()
                            pendingReview = false
                        }
                    } else com.slabs.cardcircle.feature.profile.WithNames(code?.value, profile) {
                    LaunchedEffect(code) {
                        if (code != null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                            wallet.refreshReservations(code)
                        }
                    }
                    var showInvites by remember(code) { mutableStateOf(false) }
                    LaunchedEffect(code, reload) { access.observe(code) }
                    val accessState by access.state.collectAsState()
                    val history = accessState.takeIf { it.user == code } ?: AccessState()
                    var noticeRetry by remember { mutableIntStateOf(0) }
                    var targetCircle by remember(code) { mutableStateOf<String?>(null) }
                    val feedState by notices.state.collectAsState()
                    val feed = feedState.takeIf { code != null && it.owner == code } ?: Feed()
                    LaunchedEffect(code, noticeRetry) { if (code != null) notices.observe(code) }
                    LaunchedEffect(code, visible.items, visible.now, noticeRetry) {
                        if (code != null) notices.expire(code, visible.filtered(InboxFilter.Expired))
                    }
                    val profileState by profile.state.collectAsState()
                    val account = (profileState.account as? UiState.Content)?.value
                    CardCircleShell(mode, identityState, identity::retry, visible.count,
                        account?.displayName ?: account?.fullName, feed.unread,
                        notifications = { back, go ->
                            NotificationsScreen(feed, back, { noticeRetry++ }, {
                                if (code != null) notices.mark(code, null)
                            }) { item ->
                                if (code != null) {
                                    notices.mark(code, item)
                                    targetCircle = item.circle
                                    showInvites = !item.kind.startsWith("access_")
                                    val destination = noticeDestination(item.kind)
                                    if (destination == Destination.Circles) circles.openDetails(code, item.circle)
                                    go(destination)
                                }
                            }
                        }, walletPanel = { page, navigate ->
                        if (code == null) IdentityPanel(identityState, identity::retry)
                        else key(code.value) { WalletPanel(code, page, wallet, access, history, visible.count.takeIf {
                            visible.status == com.slabs.cardcircle.feature.circles.InboxStatus.Ready
                        }, prompt::verifyReveal, prompt::verifyArchive, { walletRetry++ }, { destination ->
                            if (destination == Destination.Pending || destination == Destination.Requests) showInvites = true
                            navigate(destination)
                        }, targetCircle) }
                    }, requestsPanel = { filter ->
                        if (code == null) IdentityPanel(identityState, identity::retry)
                        else {
                            LaunchedEffect(code, reload) { wallet.refreshReservations(code) }
                            val failure by wallet.reservationFailure.collectAsState()
                            if (failure == code) androidx.compose.material3.Text(
                                androidx.compose.ui.res.stringResource(R.string.reservation_sync_failed))
                            val walletState by wallet.state.collectAsState()
                            val cards = (walletState.cards as? UiState.Content)?.value.orEmpty()
                            AccessHistory(code, history, filter, access, cards, prompt::verifyApproval, prompt::verifyReveal, targetCircle, showInvites, { showInvites = it }, { reload++ }) {
                                InboxPanel(visible, { reload++ }, inbox, filter, targetCircle)
                            }
                        }
                    }, circlePanel = { page ->
                        CreateCirclePanel(identityState, identity::retry, circles, page)
                    }, profilePanel = {
                        ProfilePanel(profileState, profile::reload, profile::save)
                    }, onSignOut = login::requestSignOut, lockSetting = {
                        LockSetting(session, lock.message, prompt::show)
                    }) { selected ->
                        preferences.edit().putString("theme", selected.name).apply()
                        mode = selected
                    }
                    }
                } else {
                    val scope = rememberCoroutineScope()
                    LoginScreen(state) {
                        scope.launch { login.signIn { chooseGoogleCredential(this@MainActivity) } }
                    }
                }
            }
        }
    }
}


