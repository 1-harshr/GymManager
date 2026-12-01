package com.harsh.gymmanager

import gymmanager.sharedui.generated.resources.demo_exit
import gymmanager.sharedui.generated.resources.demo_banner
import org.jetbrains.compose.resources.stringResource
import com.harsh.gymmanager.ui.theme.MyGymSpace
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.ViewModelStore
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.ui.icons.MyGymIcons
import androidx.compose.material3.Icon
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph
import androidx.navigation.toRoute
import com.harsh.gymmanager.domain.model.AppSettings
import com.harsh.gymmanager.domain.repository.AuthRepository
import com.harsh.gymmanager.domain.repository.AuthState
import com.harsh.gymmanager.domain.repository.GymRepository
import com.harsh.gymmanager.domain.repository.MembershipState
import com.harsh.gymmanager.ui.LocalGymRepository
import com.harsh.gymmanager.ui.LocalGymRole
import com.harsh.gymmanager.navigation.StaffRoute
import com.harsh.gymmanager.navigation.DeleteAccountRoute
import com.harsh.gymmanager.ui.screens.account.DeleteAccountScreen
import com.harsh.gymmanager.ui.screens.staff.StaffScreen
import com.harsh.gymmanager.ui.format.formatSignInPhone
import com.harsh.gymmanager.ui.screens.onboarding.GymUnavailableScreen
import com.harsh.gymmanager.ui.screens.onboarding.OnboardingScreen
import com.harsh.gymmanager.ui.screens.signin.SignInScreen
import com.harsh.gymmanager.domain.model.ThemeMode
import com.harsh.gymmanager.navigation.BulkRenewRoute
import com.harsh.gymmanager.navigation.GymProfileRoute
import com.harsh.gymmanager.navigation.ImportMembersRoute
import com.harsh.gymmanager.navigation.SetupDoneRoute
import com.harsh.gymmanager.navigation.SetupMembersRoute
import com.harsh.gymmanager.navigation.SetupPlansRoute
import com.harsh.gymmanager.navigation.MainRoute
import com.harsh.gymmanager.navigation.MemberDetailRoute
import com.harsh.gymmanager.navigation.MemberEditRoute
import com.harsh.gymmanager.navigation.PlanEditRoute
import com.harsh.gymmanager.navigation.PlanMembersRoute
import com.harsh.gymmanager.navigation.SellMembershipRoute
import com.harsh.gymmanager.navigation.SettingsRoute
import com.harsh.gymmanager.presentation.settings.SettingsViewModel
import com.harsh.gymmanager.navigation.RemindersRoute
import com.harsh.gymmanager.navigation.InboxRoute
import com.harsh.gymmanager.navigation.AttendanceRoute
import com.harsh.gymmanager.navigation.GoneQuietRoute
import com.harsh.gymmanager.ui.screens.attendance.AttendanceScreen
import com.harsh.gymmanager.ui.screens.attendance.GoneQuietScreen
import com.harsh.gymmanager.ui.screens.inbox.InboxScreen
import com.harsh.gymmanager.ui.screens.reminders.RemindersScreen
import com.harsh.gymmanager.ui.messaging.WhatsAppSheet
import com.harsh.gymmanager.ui.LocalWhatsApp
import com.harsh.gymmanager.presentation.messaging.WhatsAppPromptViewModel
import com.harsh.gymmanager.presentation.messaging.MessageRequest
import com.harsh.gymmanager.ui.LocalGym
import com.harsh.gymmanager.ui.LocalLanguage
import com.harsh.gymmanager.ui.LocalSnackbar
import com.harsh.gymmanager.ui.components.MyGymSnackbarHost
import com.harsh.gymmanager.ui.motion.MyGymMotion
import com.harsh.gymmanager.ui.motion.Destination
import com.harsh.gymmanager.ui.motion.LocalSharedTransitionScope
import com.harsh.gymmanager.ui.platform.rememberIsOnline
import com.harsh.gymmanager.ui.platform.LocalAppLocale
import com.harsh.gymmanager.ui.platform.SystemBarsFor
import com.harsh.gymmanager.ui.platform.rebuildUiOnLanguageChange
import com.harsh.gymmanager.ui.screens.bulkrenew.BulkRenewScreen
import com.harsh.gymmanager.ui.screens.importmembers.ImportMembersScreen
import com.harsh.gymmanager.ui.screens.setup.SetupDoneScreen
import com.harsh.gymmanager.ui.screens.setup.SetupMembersScreen
import com.harsh.gymmanager.ui.screens.setup.SetupPlansScreen
import com.harsh.gymmanager.ui.screens.main.MainScreen
import com.harsh.gymmanager.ui.screens.memberdetail.MemberDetailScreen
import com.harsh.gymmanager.ui.screens.memberedit.MemberEditScreen
import com.harsh.gymmanager.ui.screens.planedit.PlanEditScreen
import com.harsh.gymmanager.ui.screens.planedit.PlanMembersScreen
import com.harsh.gymmanager.ui.screens.sellmembership.SellMembershipScreen
import com.harsh.gymmanager.ui.screens.settings.GymProfileScreen
import com.harsh.gymmanager.ui.screens.settings.SettingsScreen
import com.harsh.gymmanager.ui.screens.settings.WhatsAppScreen
import com.harsh.gymmanager.ui.screens.settings.autoSentText
import com.harsh.gymmanager.navigation.WhatsAppRoute
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.harsh.gymmanager.ui.theme.MyGymTheme
import gymmanager.sharedui.generated.resources.Res
import gymmanager.sharedui.generated.resources.changes_saved
import gymmanager.sharedui.generated.resources.gym_saved
import gymmanager.sharedui.generated.resources.member_added
import gymmanager.sharedui.generated.resources.membership_saved
import gymmanager.sharedui.generated.resources.msg_added
import gymmanager.sharedui.generated.resources.msg_renewed
import gymmanager.sharedui.generated.resources.plan_saved
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import gymmanager.sharedui.generated.resources.unreachable_banner
import gymmanager.sharedui.generated.resources.offline_banner
import com.harsh.gymmanager.ui.components.LoadTrouble
import com.harsh.gymmanager.ui.components.LocalLoadTrouble
import gymmanager.sharedui.generated.resources.try_again
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import com.harsh.gymmanager.ui.theme.MyGymRadius
import gymmanager.sharedui.generated.resources.signing_out
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString

/**
 * The app on the gym's real data, or on sample data while [demoMode] runs a demo. Switching
 * rebuilds every screen with fresh view models, so nothing keeps hold of the other data; a demo is
 * closed and deleted once its screens are gone. The real data needs someone signed in with [auth];
 * a demo doesn't.
 */
@Composable
fun GymManagerApp(
    real: AppDependencies,
    demoMode: DemoMode,
    auth: AuthRepository,
    gyms: GymRepository,
    onReady: () -> Unit = {},
    /** Reads the gym again when the app comes back to the front, since changes made meanwhile weren't heard. */
    onResume: suspend () -> Unit = {},
    /** True while the gym online can't be read; a banner says so and offers to try again. */
    unreachable: StateFlow<Boolean> = MutableStateFlow(false),
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        var first = true
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            // The first start already reads everything.
            if (!first) onResume()
            first = false
        }
    }
    val demo = demoMode.active
    key(demo) {
        val owner = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
        DisposableEffect(Unit) {
            onDispose {
                owner.viewModelStore.clear()
                demo?.let(demoMode::release)
            }
        }
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner, LocalDemoMode provides demoMode) {
            App(
                demo ?: real,
                auth.takeIf { demo == null },
                gyms,
                onReady,
                unreachable = if (demo == null) unreachable.collectAsStateWithLifecycle().value else false,
                onRetry = onResume,
            )
        }
    }
}

/**
 * [auth] null shows the app without anyone signed in, as in demo mode. Otherwise the gym opens once
 * someone has signed in to it; until they belong to one, [gyms] lets them set one up or join.
 */
@Composable
fun App(
    dependencies: AppDependencies,
    auth: AuthRepository? = null,
    gyms: GymRepository? = null,
    onReady: () -> Unit = {},
    unreachable: Boolean = false,
    onRetry: suspend () -> Unit = {},
) {
    val settingsVm = viewModel { SettingsViewModel(dependencies.settingsUseCases) }
    val settings = settingsVm.state.collectAsStateWithLifecycle().value
    val scope = rememberCoroutineScope()
    var signingOut by remember { mutableStateOf(false) }
    val signOut: () -> Unit = {
        if (!signingOut) {
            signingOut = true
            scope.launch {
                try {
                    auth?.signOut()
                } finally {
                    signingOut = false
                }
            }
        }
    }
    val dark = when (settings?.theme ?: ThemeMode.SYSTEM) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val inDemo = LocalDemoMode.current?.active != null
    val authState = auth?.authState?.collectAsStateWithLifecycle()?.value
    val membership = gyms?.membership?.collectAsStateWithLifecycle()?.value
    val inGym = authState is AuthState.SignedIn && membership is MembershipState.Member
    val online = rememberIsOnline()
    // The offline and can't-reach banners are ink: dark in the light theme, light in the dark one.
    val inkTop = !inDemo && (!online || (inGym && unreachable))
    // The demo banner and the sign-in hero are clay, so the status bar icons go light on them.
    val darkTop = inDemo || authState is AuthState.SignedOut
    SystemBarsFor(dark || inDemo || (inGym && unreachable), darkStatusBar = if (inkTop) !dark else dark || darkTop)
    // Hold the launch screen until both the settings and any saved sign-in are read, so neither screen flashes.
    val gymKnown = authState !is AuthState.SignedIn || membership !is MembershipState.Loading
    if (settings != null && authState !is AuthState.Loading && gymKnown) LaunchedEffect(Unit) { onReady() }
    // String resources follow the overridden configuration, so switching language keeps the current screen.
    val tag = settings?.language?.tag
    val language = tag ?: Locale.current.language
    val retry: () -> Unit = { scope.launch { onRetry() } }
    // Back online: load the gym again rather than waiting for a tap on Try again.
    LaunchedEffect(online) { if (online && inGym && unreachable) onRetry() }
    // Screens still waiting for their records say they can't load rather than waiting forever.
    val trouble = LoadTrouble(inGym && unreachable, retry)
    CompositionLocalProvider(LocalAppLocale provides tag, LocalLanguage provides language, LocalLoadTrouble provides trouble) {
        val content: @Composable () -> Unit = {
            MyGymTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(MyGymTheme.colors.bg)) {
                    if (inDemo) DemoBanner()
                    // The demo is all on the phone, so being offline doesn't matter there.
                    val offline = !online && !inDemo
                    if (offline) OfflineBanner()
                    // Only once someone is in a gym; before that the sign-in screens say what's wrong themselves.
                    // Offline already explains why the gym can't be reached.
                    else if (inGym && unreachable) UnreachableBanner(onRetry = retry)
                    // Below a banner, screens don't need their own room for the status bar.
                    val bannerShown = inDemo || offline || (inGym && unreachable)
                    Box(Modifier.weight(1f).then(if (bannerShown) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)) {
                        // Wait for stored settings so first-run setup never flashes on later launches.
                        if (settings != null) {
                            if (auth == null) AppContent(dependencies, settings, settingsVm) else when (authState) {
                                null, AuthState.Loading -> Unit
                                // Each sign-in starts afresh, and what one person had open goes when they sign out.
                                AuthState.SignedOut -> OwnViewModels { SignInScreen(auth) }
                                is AuthState.SignedIn -> key(authState.userId) { OwnViewModels {
                                    val gymRepository = checkNotNull(gyms) { "Signing in needs a GymRepository" }
                                    when (membership) {
                                        null, MembershipState.Loading -> Unit
                                        MembershipState.NoGym -> OnboardingScreen(
                                            gymRepository,
                                            signedInAs = formatSignInPhone(authState.phone ?: authState.email.orEmpty()),
                                            onSignOut = signOut,
                                        )
                                        MembershipState.Unavailable -> GymUnavailableScreen(
                                            onRetry = { scope.launch { gymRepository.refresh() } },
                                            onSignOut = signOut,
                                        )
                                        is MembershipState.Member -> key(membership.membership.gymId) {
                                            CompositionLocalProvider(
                                                LocalGymRole provides membership.membership.role,
                                                LocalGymRepository provides gymRepository,
                                            ) {
                                                AppContent(
                                                    dependencies, settings, settingsVm, authState, onSignOut = signOut, hasCloudGym = true,
                                                    needsSetup = membership.membership.isOwner && !membership.membership.isSetUp,
                                                )
                                            }
                                        }
                                    }
                                } }
                            }
                        }
                        if (signingOut) SigningOut()
                    }
                }
            }
        }
        if (rebuildUiOnLanguageChange) key(language) { content() } else content()
    }
}

/** Lets a burst of edits settle before the notifications are rescheduled. */
private val MORNING_UPDATE_SYNC_DELAY = 500.milliseconds

@OptIn(ExperimentalSharedTransitionApi::class, FlowPreview::class)
@Composable
private fun AppContent(
    dependencies: AppDependencies,
    settings: AppSettings,
    settingsVm: SettingsViewModel,
    account: AuthState.SignedIn? = null,
    onSignOut: () -> Unit = {},
    /** The gym is set up online, so the phone's own first-run setup is skipped. */
    hasCloudGym: Boolean = false,
    /** A new gym's owner hasn't added plans and members yet, so that comes before Home. */
    needsSetup: Boolean = false,
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val nav = rememberNavController()
    fun toast(res: StringResource) = scope.launch { snackbar.showSnackbar(getString(res)) }
    fun toast(res: PluralStringResource, count: Int) = scope.launch { snackbar.showSnackbar(getPluralString(res, count, count)) }
    val startDestination: Any = remember {
        when {
            needsSetup -> SetupPlansRoute()
            settings.gym == null && !hasCloudGym -> GymProfileRoute
            else -> MainRoute
        }
    }
    val gymRepository = LocalGymRepository.current
    // Best effort: if it doesn't reach the gym online, setup is simply offered again next time.
    fun finishSetup(added: Int) {
        scope.launch { runCatching { gymRepository?.finishSetup() } }
        nav.navigate(SetupDoneRoute(added)) { popUpTo(nav.graph.id) { inclusive = true } }
    }
    fun leaveSetup() = nav.navigate(MainRoute) { popUpTo(nav.graph.id) { inclusive = true } }
    val whatsApp = viewModel { WhatsAppPromptViewModel(dependencies.messaging, dependencies.whatsApp) }
    val whatsAppPrompt by whatsApp.prompt.collectAsStateWithLifecycle()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(whatsApp) {
        whatsApp.autoSent.collect { snackbar.showSnackbar(autoSentText(it.kind, it.memberName)) }
    }
    // Each time the app comes to the front: send anything queued, and send today's reminders if
    // they're due (the only way they go out on iOS).
    LaunchedEffect(dependencies, lifecycle) {
        if (dependencies.whatsApp.isAvailable) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { dependencies.whatsApp.catchUp() }
        }
    }
    LaunchedEffect(dependencies) {
        dependencies.whatsApp.observeSettings().collectLatest { dependencies.whatsAppScheduler.sync(it) }
    }
    // Reschedule the morning update whenever settings or gym data change, so iOS's pre-written text stays true.
    LaunchedEffect(dependencies) {
        combine(dependencies.settingsUseCases.observe(), dependencies.observeDashboard()) { latest, _ -> latest }
            .debounce(MORNING_UPDATE_SYNC_DELAY)
            .collectLatest { dependencies.morningUpdates.sync(it) }
    }

    CompositionLocalProvider(
        LocalAppDependencies provides dependencies,
        LocalSnackbar provides snackbar,
        LocalGym provides (settings.gym ?: LocalGym.current),
        LocalWhatsApp provides whatsApp::offer,
    ) {
        Box(Modifier.fillMaxSize()) {
            SharedTransitionLayout {
                CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                    NavHost(
                        navController = nav,
                        startDestination = startDestination,
                        enterTransition = MyGymMotion.pushEnter,
                        exitTransition = MyGymMotion.pushExit,
                        popEnterTransition = MyGymMotion.popEnter,
                        popExitTransition = MyGymMotion.popExit,
                        // A back gesture skips every pop transition, including the member page's own, and
                        // uses these instead; the library's default shrinks each screen to 70% (#10).
                        // So reuse our own back motion, with a member's page still closing into the list.
                        predictivePopEnterTransition = { _ ->
                            if (initialState.destination.hasRoute<MemberDetailRoute>() && targetState.destination.hasRoute<MainRoute>()) MyGymMotion.closeEnter else MyGymMotion.popEnter(this)
                        },
                        predictivePopExitTransition = { _ ->
                            if (initialState.destination.hasRoute<MemberDetailRoute>() && targetState.destination.hasRoute<MainRoute>()) MyGymMotion.closeExit else MyGymMotion.popExit(this)
                        },
                    ) {
                        composable<MainRoute>(
                            // Opening a member grows their page out of the list instead of sliding it in.
                            exitTransition = { if (targetState.destination.hasRoute<MemberDetailRoute>()) MyGymMotion.openExit else MyGymMotion.pushExit(this) },
                            popEnterTransition = { if (initialState.destination.hasRoute<MemberDetailRoute>()) MyGymMotion.closeEnter else MyGymMotion.popEnter(this) },
                        ) {
                            Destination {
                                MainScreen(
                                    onOpenMember = { nav.navigate(MemberDetailRoute(it)) },
                                    onAddMember = { nav.navigate(MemberEditRoute()) },
                                    onOpenPlan = { nav.navigate(PlanEditRoute(it)) },
                                    onOpenSettings = { nav.navigate(SettingsRoute) },
                                    onBulkRenew = { nav.navigate(BulkRenewRoute(it)) },
                                    onImportMembers = { nav.navigate(ImportMembersRoute()) },
                                    onOpenReminders = { nav.navigate(RemindersRoute) },
                                    onOpenInbox = { nav.navigate(InboxRoute) },
                                    onOpenAttendance = { nav.navigate(AttendanceRoute) },
                                    homeFeatures = settings.homeFeatures,
                                    membersAsGrid = settings.membersAsGrid,
                                    onMembersAsGridChange = settingsVm::onMembersAsGridChange,
                                )
                            }
                        }
                        composable<GymProfileRoute> {
                            Destination {
                                GymProfileScreen(
                                    onBack = { nav.popBackStack() },
                                    onSaved = { firstRun ->
                                        if (firstRun) {
                                            nav.navigate(MainRoute) { popUpTo<GymProfileRoute> { inclusive = true } }
                                        } else {
                                            nav.popBackStack()
                                            toast(Res.string.gym_saved)
                                        }
                                    },
                                )
                            }
                        }
                        composable<BulkRenewRoute> { entry ->
                            Destination {
                                BulkRenewScreen(
                                    memberIds = entry.toRoute<BulkRenewRoute>().ids,
                                    onBack = { nav.popBackStack() },
                                    onDone = { count -> nav.popBackStack(); toast(Res.plurals.msg_renewed, count) },
                                    onAddPlan = { nav.navigate(PlanEditRoute()) },
                                )
                            }
                        }
                        composable<ImportMembersRoute> { entry ->
                            Destination {
                                val duringSetup = entry.toRoute<ImportMembersRoute>().duringSetup
                                ImportMembersScreen(
                                    onBack = { nav.popBackStack() },
                                    onImported = { count ->
                                        if (duringSetup) {
                                            finishSetup(count)
                                        } else {
                                            nav.popBackStack()
                                            toast(Res.plurals.msg_added, count)
                                        }
                                    },
                                )
                            }
                        }
                        composable<SetupPlansRoute> { entry ->
                            Destination {
                                SetupPlansScreen(
                                    replay = entry.toRoute<SetupPlansRoute>().replay,
                                    onDone = { nav.navigate(SetupMembersRoute) { popUpTo<SetupPlansRoute> { inclusive = true } } },
                                    // Only with a screen behind it, as when replaying from Settings. A new gym's setup starts
                                    // here, with just the graph's own entry behind, which isn't somewhere to go back to.
                                    onBack = nav.previousBackStackEntry?.takeIf { it.destination !is NavGraph }?.let { { nav.popBackStack() } },
                                )
                            }
                        }
                        composable<SetupMembersRoute> {
                            Destination {
                                SetupMembersScreen(
                                    onImport = { nav.navigate(ImportMembersRoute(duringSetup = true)) },
                                    onLater = { finishSetup(0) },
                                    // Plans was taken off the stack when members opened; bring it back, shown even though the gym
                                    // may now have plans, with what's saved already ticked.
                                    onBack = { nav.navigate(SetupPlansRoute(replay = true)) { popUpTo<SetupMembersRoute> { inclusive = true } } },
                                )
                            }
                        }
                        composable<SetupDoneRoute> { entry ->
                            Destination {
                                SetupDoneScreen(
                                    added = entry.toRoute<SetupDoneRoute>().added,
                                    onHome = ::leaveSetup,
                                    onAddMember = { leaveSetup(); nav.navigate(MemberEditRoute()) },
                                )
                            }
                        }
                        composable<MemberDetailRoute>(
                            enterTransition = { if (initialState.destination.hasRoute<MainRoute>()) MyGymMotion.openEnter else MyGymMotion.pushEnter(this) },
                            popExitTransition = { if (targetState.destination.hasRoute<MainRoute>()) MyGymMotion.closeExit else MyGymMotion.popExit(this) },
                        ) { entry ->
                            Destination {
                                val id = entry.toRoute<MemberDetailRoute>().memberId
                                MemberDetailScreen(
                                    memberId = id,
                                    onBack = { nav.popBackStack() },
                                    onEdit = { nav.navigate(MemberEditRoute(id)) },
                                    onSellMembership = { nav.navigate(SellMembershipRoute(id)) },
                                )
                            }
                        }
                        composable<MemberEditRoute> { entry ->
                            Destination {
                                MemberEditScreen(
                                    memberId = entry.toRoute<MemberEditRoute>().memberId,
                                    onBack = { nav.popBackStack() },
                                    onSaved = { id, isNew ->
                                        if (isNew) {
                                            // Go straight to the new member so a membership can be sold next.
                                            nav.navigate(MemberDetailRoute(id)) { popUpTo<MemberEditRoute> { inclusive = true } }
                                            toast(Res.string.member_added)
                                            whatsApp.offer(MessageRequest.Welcome(id))
                                        } else {
                                            nav.popBackStack()
                                            toast(Res.string.changes_saved)
                                        }
                                    },
                                )
                            }
                        }
                        composable<SellMembershipRoute> { entry ->
                            Destination {
                                val memberId = entry.toRoute<SellMembershipRoute>().memberId
                                SellMembershipScreen(
                                    memberId = memberId,
                                    onBack = { nav.popBackStack() },
                                    onSold = { membershipId, paidNow ->
                                        nav.popBackStack()
                                        toast(Res.string.membership_saved)
                                        // Pay later: nothing was paid, so there's no receipt to send yet.
                                        if (paidNow) whatsApp.offer(MessageRequest.Receipt(memberId, membershipId))
                                    },
                                    onAddPlan = { nav.navigate(PlanEditRoute()) },
                                )
                            }
                        }
                        composable<PlanEditRoute> { entry ->
                            Destination {
                                PlanEditScreen(
                                    planId = entry.toRoute<PlanEditRoute>().planId,
                                    onBack = { nav.popBackStack() },
                                    onSaved = { nav.popBackStack(); toast(Res.string.plan_saved) },
                                    onOpenActiveMembers = { nav.navigate(PlanMembersRoute(it)) },
                                )
                            }
                        }
                        composable<PlanMembersRoute> { entry ->
                            Destination {
                                PlanMembersScreen(
                                    planId = entry.toRoute<PlanMembersRoute>().planId,
                                    onBack = { nav.popBackStack() },
                                    onOpenMember = { nav.navigate(MemberDetailRoute(it)) },
                                )
                            }
                        }
                        composable<RemindersRoute> {
                            Destination {
                                RemindersScreen(onBack = { nav.popBackStack() }, onOpenMember = { nav.navigate(MemberDetailRoute(it)) })
                            }
                        }
                        composable<AttendanceRoute> {
                            Destination {
                                AttendanceScreen(
                                    onBack = { nav.popBackStack() },
                                    onOpenMember = { nav.navigate(MemberDetailRoute(it)) },
                                    onOpenGoneQuiet = { nav.navigate(GoneQuietRoute) },
                                    onSellMembership = { nav.navigate(SellMembershipRoute(it)) },
                                )
                            }
                        }
                        composable<GoneQuietRoute> {
                            Destination {
                                GoneQuietScreen(onBack = { nav.popBackStack() }, onOpenMember = { nav.navigate(MemberDetailRoute(it)) })
                            }
                        }
                        composable<InboxRoute> {
                            Destination {
                                InboxScreen(onBack = { nav.popBackStack() }, onOpenMember = { nav.navigate(MemberDetailRoute(it)) })
                            }
                        }
                        composable<SettingsRoute> {
                            Destination {
                                SettingsScreen(
                                    settings = settings,
                                    onBack = { nav.popBackStack() },
                                    onEditGym = { nav.navigate(GymProfileRoute) },
                                    onThemeChange = settingsVm::onThemeChange,
                                    onLanguageChange = settingsVm::onLanguageChange,
                                    onMorningUpdateChange = settingsVm::onMorningUpdateChange,
                                    onHomeFeaturesChange = settingsVm::onHomeFeaturesChange,
                                    onOpenWhatsApp = { nav.navigate(WhatsAppRoute) },
                                    account = account,
                                    onSignOut = onSignOut,
                                    onOpenStaff = { nav.navigate(StaffRoute) },
                                    onDeleteAccount = { nav.navigate(DeleteAccountRoute) },
                                    onReplaySetup = { nav.navigate(SetupPlansRoute(replay = true)) },
                                )
                            }
                        }
                        composable<StaffRoute> {
                            Destination {
                                LocalGymRepository.current?.let { StaffScreen(it, onBack = { nav.popBackStack() }) }
                            }
                        }
                        composable<DeleteAccountRoute> {
                            Destination {
                                LocalGymRepository.current?.let {
                                    DeleteAccountScreen(it, onBack = { nav.popBackStack() }, onOpenStaff = { nav.navigate(StaffRoute) })
                                }
                            }
                        }
                        composable<WhatsAppRoute> {
                            Destination {
                                WhatsAppScreen(onBack = { nav.popBackStack() })
                            }
                        }
                    }
                }
            }
            whatsAppPrompt?.let { prompt ->
                WhatsAppSheet(prompt, onSelect = whatsApp::select, onSent = whatsApp::sent, onDismiss = whatsApp::dismiss)
            }
            // Sits above the floating tab bar.
            MyGymSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp))
        }
    }
}

/** While the phone has no internet, on every screen: nothing can be loaded or saved until it's back. */
@Composable
private fun OfflineBanner() {
    val colors = MyGymTheme.colors
    Row(
        Modifier.fillMaxWidth().background(colors.ink).statusBarsPadding()
            .padding(horizontal = MyGymSpace.gutter, vertical = MyGymSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
    ) {
        Icon(MyGymIcons.WifiOff, contentDescription = null, tint = colors.onInk, modifier = Modifier.size(16.dp))
        Text(stringResource(Res.string.offline_banner), Modifier.weight(1f), style = MyGymTheme.typography.caption, color = colors.onInk)
    }
}

/** While the gym online can't be read: what's shown may be out of date, and saving won't work until it's back. */
@Composable
private fun UnreachableBanner(onRetry: () -> Unit) {
    val colors = MyGymTheme.colors
    Row(
        Modifier.fillMaxWidth().background(colors.ink).statusBarsPadding().padding(start = MyGymSpace.gutter, end = MyGymSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(Res.string.unreachable_banner), Modifier.weight(1f), style = MyGymTheme.typography.caption, color = colors.onInk)
        TextButton(onClick = onRetry) {
            Text(stringResource(Res.string.try_again), style = MyGymTheme.typography.bodyStrong, color = colors.onInk)
        }
    }
}

/** Always on screen during a demo, so sample data is never mistaken for the gym's records. */
@Composable
private fun DemoBanner() {
    val colors = MyGymTheme.colors
    val demoMode = LocalDemoMode.current ?: return
    Row(
        Modifier.fillMaxWidth().background(colors.accent).statusBarsPadding().padding(start = MyGymSpace.gutter, end = MyGymSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(Res.string.demo_banner), Modifier.weight(1f), style = MyGymTheme.typography.bodyStrong, color = colors.onAccent)
        TextButton(onClick = demoMode::exit) {
            Text(stringResource(Res.string.demo_exit), style = MyGymTheme.typography.bodyStrong, color = colors.onAccent)
        }
    }
}

/** View models that last only as long as [content] is shown, then are cleared with it. */
@Composable
private fun OwnViewModels(content: @Composable () -> Unit) {
    val owner = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
    DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

/** Covers the app while the session is ended, so nothing can be tapped half way through. */
@Composable
private fun SigningOut() {
    Box(
        Modifier
            .fillMaxSize()
            .background(MyGymTheme.colors.scrim)
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.background(MyGymTheme.colors.surface, MyGymRadius.pillShape).padding(horizontal = MyGymSpace.xl, vertical = MyGymSpace.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
        ) {
            CircularProgressIndicator(Modifier.size(22.dp), color = MyGymTheme.colors.ink, strokeWidth = 2.5.dp)
            Text(stringResource(Res.string.signing_out), style = MyGymTheme.typography.bodyStrong, color = MyGymTheme.colors.ink)
        }
    }
}
