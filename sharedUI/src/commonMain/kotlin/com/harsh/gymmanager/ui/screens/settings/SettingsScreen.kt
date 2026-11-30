package com.harsh.gymmanager.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.DemoMode
import com.harsh.gymmanager.LocalDemoMode
import com.harsh.gymmanager.data.remote.DevConfig
import com.harsh.gymmanager.domain.model.AppLanguage
import com.harsh.gymmanager.domain.model.AppSettings
import com.harsh.gymmanager.domain.model.HomeFeatures
import com.harsh.gymmanager.domain.model.MorningUpdate
import com.harsh.gymmanager.domain.model.ThemeMode
import com.harsh.gymmanager.domain.repository.AuthState
import com.harsh.gymmanager.ui.LocalGymRepository
import com.harsh.gymmanager.ui.LocalSnackbar
import com.harsh.gymmanager.ui.PRIVACY_URL
import com.harsh.gymmanager.ui.WEB_APP_URL
import com.harsh.gymmanager.ui.components.Avatar
import com.harsh.gymmanager.ui.components.ButtonKind
import com.harsh.gymmanager.ui.components.GymLogo
import com.harsh.gymmanager.ui.components.MyGymBottomSheet
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.components.MyGymSwitch
import com.harsh.gymmanager.ui.components.PushedHeader
import com.harsh.gymmanager.ui.components.SectionHeader
import com.harsh.gymmanager.ui.format.formatSignInPhone
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.isOwnerOrNoAccount
import com.harsh.gymmanager.ui.platform.appVersion
import com.harsh.gymmanager.ui.platform.isDebugBuild
import com.harsh.gymmanager.ui.platform.rememberNotificationPermission
import com.harsh.gymmanager.ui.theme.MyGymRadius
import com.harsh.gymmanager.ui.theme.MyGymSize
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import com.harsh.gymmanager.ui.theme.screenGutter
import gymmanager.sharedui.generated.resources.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Settings, grouped by what they're about (#13): who's signed in, the gym, messages and alerts,
 * the app itself, then the rest. Each group is one card of compact rows rather than a card and a
 * button per setting; leaving the account sits apart at the very bottom.
 */
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onEditGym: () -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onMorningUpdateChange: (MorningUpdate) -> Unit,
    onHomeFeaturesChange: (HomeFeatures) -> Unit,
    onOpenWhatsApp: () -> Unit,
    /** Who's signed in; null in demo mode, where there's no account. */
    account: AuthState.SignedIn? = null,
    onSignOut: () -> Unit = {},
    onOpenStaff: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    /** Opens a new gym's setup again; only offered in debug builds with dev tools on. */
    onReplaySetup: () -> Unit = {},
) {
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography
    // Staff get their own preferences; the gym's setup and messaging are the owner's.
    val isOwner = isOwnerOrNoAccount
    val uriHandler = LocalUriHandler.current
    var editingHome by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Picking?>(null) }
    val themeLabels = mapOf(
        ThemeMode.SYSTEM to stringResource(Res.string.theme_system),
        ThemeMode.LIGHT to stringResource(Res.string.theme_light),
        ThemeMode.DARK to stringResource(Res.string.theme_dark),
    )
    val languageLabels = mapOf(
        AppLanguage.SYSTEM to stringResource(Res.string.language_system),
        AppLanguage.ENGLISH to stringResource(Res.string.language_english),
        AppLanguage.HINDI to stringResource(Res.string.language_hindi),
    )

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PushedHeader(stringResource(Res.string.settings), onBack)
        Column(
            Modifier.screenGutter().navigationBarsPadding().padding(bottom = MyGymSpace.xxl),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
        ) {
            if (account != null) AccountCard(account)

            GroupHeader(stringResource(Res.string.section_gym))
            SettingsGroup {
                GymRow(settings, onEdit = if (isOwner) onEditGym else null)
                // Only with a gym online; the phone-only app and the demo have no staff.
                if (LocalGymRepository.current != null) {
                    RowDivider()
                    SettingsNavRow(
                        MyGymIcons.Users,
                        stringResource(Res.string.section_staff),
                        stringResource(if (isOwner) Res.string.staff_card_owner else Res.string.staff_card_staff),
                        onClickLabel = stringResource(Res.string.staff_manage),
                        onClick = onOpenStaff,
                    )
                }
            }

            // WhatsApp and the morning update (which includes the month's collections) are the owner's.
            if (isOwner) {
                GroupHeader(stringResource(Res.string.section_messages_alerts))
                SettingsGroup {
                    WhatsAppSettingsRow(onOpenWhatsApp)
                    RowDivider()
                    MorningUpdateRow(settings.morningUpdate, onMorningUpdateChange)
                }
            }

            GroupHeader(stringResource(Res.string.section_app))
            SettingsGroup {
                if (isOwner) {
                    val features = settings.homeFeatures
                    SettingsNavRow(
                        MyGymIcons.LayoutGrid,
                        stringResource(Res.string.section_home_screen),
                        homeCardsShown(features),
                        onClick = { editingHome = true },
                    )
                    RowDivider()
                }
                SettingsNavRow(
                    MyGymIcons.Moon,
                    stringResource(Res.string.section_appearance),
                    themeLabels.getValue(settings.theme),
                    onClick = { picking = Picking.Theme },
                )
                RowDivider()
                SettingsNavRow(
                    MyGymIcons.Globe,
                    stringResource(Res.string.section_language),
                    languageLabels.getValue(settings.language),
                    onClick = { picking = Picking.Language },
                )
            }

            GroupHeader(stringResource(Res.string.section_more))
            SettingsGroup {
                LocalDemoMode.current?.let { demoMode ->
                    DemoRow(demoMode)
                    RowDivider()
                }
                SettingsNavRow(
                    MyGymIcons.Home,
                    stringResource(Res.string.web_app_title),
                    stringResource(Res.string.web_app_body),
                    onClick = { uriHandler.openUri(WEB_APP_URL) },
                )
                RowDivider()
                SettingsNavRow(MyGymIcons.Info, stringResource(Res.string.privacy_policy), null, onClick = { uriHandler.openUri(PRIVACY_URL) })
                if (DevConfig.TOOLS && isDebugBuild() && isOwner) {
                    RowDivider()
                    SettingsNavRow(
                        MyGymIcons.Restore,
                        stringResource(Res.string.replay_setup),
                        stringResource(Res.string.replay_setup_body),
                        onClick = onReplaySetup,
                    )
                }
            }

            Spacer(Modifier.height(MyGymSpace.md))
            // Leaving the account, together and apart from everything else: signing out first, deleting below it.
            if (account != null) {
                MyGymButton(stringResource(Res.string.sign_out), onSignOut, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
                MyGymButton(stringResource(Res.string.delete_account), onDeleteAccount, Modifier.fillMaxWidth(), kind = ButtonKind.Danger)
            }
            Text(
                stringResource(Res.string.version, appVersion()),
                Modifier.fillMaxWidth().padding(top = MyGymSpace.sm),
                style = typography.caption,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(Res.string.credits),
                Modifier.fillMaxWidth(),
                style = typography.caption,
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
            )
        }
    }

    if (editingHome) HomeScreenSheet(settings.homeFeatures, onHomeFeaturesChange, onDismiss = { editingHome = false })
    when (picking) {
        Picking.Theme -> ChoiceSheet(
            stringResource(Res.string.section_appearance), ThemeMode.entries, settings.theme, themeLabels::getValue,
            onPick = onThemeChange, onDismiss = { picking = null },
        )
        Picking.Language -> ChoiceSheet(
            stringResource(Res.string.section_language), AppLanguage.entries, settings.language, languageLabels::getValue,
            onPick = onLanguageChange, onDismiss = { picking = null },
        )
        null -> Unit
    }
}

/** Which choice sheet is open. */
private enum class Picking { Theme, Language }

/** Pick one of a few choices; picking saves and closes. */
@Composable
private fun <T> ChoiceSheet(title: String, options: List<T>, selected: T, label: (T) -> String, onPick: (T) -> Unit, onDismiss: () -> Unit) {
    MyGymBottomSheet(onDismiss) {
        Text(title, style = MyGymTheme.typography.title)
        Column(Modifier.selectableGroup()) {
            options.forEach { option ->
                val on = option == selected
                Row(
                    Modifier.fillMaxWidth()
                        .selectable(selected = on, role = Role.RadioButton) {
                            onPick(option)
                            onDismiss()
                        }
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label(option),
                        Modifier.weight(1f),
                        style = if (on) MyGymTheme.typography.bodyStrong else MyGymTheme.typography.body,
                        color = MyGymTheme.colors.ink,
                    )
                    if (on) Icon(MyGymIcons.Check, contentDescription = null, tint = MyGymTheme.colors.accent, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/** Who's signed in. Only information: signing out and deleting are at the bottom of the screen. */
@Composable
private fun AccountCard(account: AuthState.SignedIn) {
    val who = formatSignInPhone(account.phone ?: account.email.orEmpty())
    SettingsGroup {
        Row(
            Modifier.fillMaxWidth().padding(MyGymSpace.lg).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
        ) {
            // An email gives a letter to show; a phone number doesn't, so it gets the phone icon.
            val email = account.email?.takeIf { account.phone == null && it.isNotBlank() }
            if (email != null) Avatar(email, null, size = MyGymSize.avatar) else IconDot(MyGymIcons.Phone)
            Column(Modifier.weight(1f)) {
                Text(stringResource(Res.string.signed_in_as), style = MyGymTheme.typography.caption, color = MyGymTheme.colors.inkMuted)
                Text(who, style = MyGymTheme.typography.bodyStrong, maxLines = 1)
            }
        }
    }
}

/** The gym's logo, name and address; tapping it edits them, for whoever may ([onEdit] is null for staff). */
@Composable
private fun GymRow(settings: AppSettings, onEdit: (() -> Unit)?) {
    val clickable = if (onEdit != null) {
        Modifier.clickable(onClickLabel = stringResource(Res.string.edit_gym), role = Role.Button, onClick = onEdit)
    } else {
        Modifier.semantics(mergeDescendants = true) {}
    }
    Row(
        Modifier.fillMaxWidth().then(clickable).heightIn(min = 64.dp).padding(MyGymSpace.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
    ) {
        settings.gym?.let { GymLogo(profile = it, size = MyGymSize.avatar) }
        Column(Modifier.weight(1f)) {
            Text(settings.gym?.name.orEmpty(), style = MyGymTheme.typography.title)
            settings.gym?.address?.let { Text(it, style = MyGymTheme.typography.body, color = MyGymTheme.colors.inkMuted) }
        }
        if (onEdit != null) Chevron()
    }
}

/** "1 of 2 cards shown": how many of the optional Home cards are on. */
@Composable
private fun homeCardsShown(features: HomeFeatures): String {
    val all = listOf(features.aiInsights, features.collectionsChart)
    return pluralStringResource(Res.plurals.home_cards_shown, all.size, all.count { it }, all.size)
}

/** The optional Home cards, kept in a sheet so the main list stays short. Each switch saves at once. */
@Composable
private fun HomeScreenSheet(features: HomeFeatures, onChange: (HomeFeatures) -> Unit, onDismiss: () -> Unit) {
    MyGymBottomSheet(onDismiss) {
        Text(stringResource(Res.string.section_home_screen), style = MyGymTheme.typography.title)
        SwitchRow(
            stringResource(Res.string.ai_insights),
            stringResource(Res.string.ai_insights_body),
            features.aiInsights,
        ) { onChange(features.copy(aiInsights = it)) }
        SwitchRow(
            stringResource(Res.string.collections_chart),
            stringResource(Res.string.collections_chart_body),
            features.collectionsChart,
        ) { onChange(features.copy(collectionsChart = it)) }
        MyGymButton(stringResource(Res.string.done), onDismiss, Modifier.fillMaxWidth())
    }
}

/** A setting that's on or off: its name, what it does, and the switch. */
@Composable
internal fun SwitchRow(title: String, body: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
            Text(title, style = MyGymTheme.typography.bodyStrong)
            Text(body, style = MyGymTheme.typography.body, color = MyGymTheme.colors.inkMuted)
        }
        MyGymSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * The daily notification: on or off, and when. Turning it on asks for notification permission first;
 * while it's on, tapping the row changes the time.
 */
@Composable
private fun MorningUpdateRow(update: MorningUpdate, onChange: (MorningUpdate) -> Unit) {
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var pickingTime by remember { mutableStateOf(false) }
    val denied = stringResource(Res.string.morning_update_denied)
    val title = stringResource(Res.string.morning_update)
    val askPermission = rememberNotificationPermission { granted ->
        if (granted) onChange(update.copy(enabled = true)) else scope.launch { snackbar.showSnackbar(denied) }
    }

    val setTime = stringResource(Res.string.morning_update_set_time)
    Row(
        Modifier.fillMaxWidth()
            .then(if (update.enabled) Modifier.clickable(onClickLabel = setTime, role = Role.Button) { pickingTime = true } else Modifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = MyGymSpace.lg, vertical = MyGymSpace.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
    ) {
        IconDot(MyGymIcons.Bell)
        Column(Modifier.weight(1f)) {
            Text(title, style = MyGymTheme.typography.bodyStrong)
            Text(
                if (update.enabled) {
                    stringResource(Res.string.morning_update_daily_at, timeLabel(update.minuteOfDay))
                } else {
                    stringResource(Res.string.morning_update_body)
                },
                style = MyGymTheme.typography.caption,
                color = MyGymTheme.colors.inkMuted,
            )
        }
        MyGymSwitch(
            checked = update.enabled,
            onCheckedChange = { on -> if (on) askPermission() else onChange(update.copy(enabled = false)) },
            modifier = Modifier.semantics { contentDescription = title },
        )
    }

    if (pickingTime) {
        TimeSheet(
            setTime,
            update.minuteOfDay,
            onPick = { minuteOfDay ->
                onChange(update.copy(minuteOfDay = minuteOfDay))
                pickingTime = false
            },
            onDismiss = { pickingTime = false },
        )
    }
}

/** Picks a time of day; [minuteOfDay] is where it starts, e.g. 480 for 8:00 AM. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TimeSheet(title: String, minuteOfDay: Int, onPick: (minuteOfDay: Int) -> Unit, onDismiss: () -> Unit) {
    val colors = MyGymTheme.colors
    val state = rememberTimePickerState(initialHour = minuteOfDay / 60, initialMinute = minuteOfDay % 60, is24Hour = false)
    MyGymBottomSheet(onDismiss) {
        Text(title, style = MyGymTheme.typography.title)
        TimePicker(
            state,
            Modifier.align(Alignment.CenterHorizontally),
            colors = TimePickerDefaults.colors(
                clockDialColor = colors.surfaceSunken,
                selectorColor = colors.ink,
                clockDialSelectedContentColor = colors.onInk,
                clockDialUnselectedContentColor = colors.ink,
                periodSelectorBorderColor = colors.line,
                periodSelectorSelectedContainerColor = colors.ink,
                periodSelectorSelectedContentColor = colors.onInk,
                periodSelectorUnselectedContentColor = colors.inkMuted,
                timeSelectorSelectedContainerColor = colors.ink,
                timeSelectorSelectedContentColor = colors.onInk,
                timeSelectorUnselectedContainerColor = colors.surfaceSunken,
                timeSelectorUnselectedContentColor = colors.ink,
            ),
        )
        MyGymButton(stringResource(Res.string.done), { onPick(state.hour * 60 + state.minute) }, Modifier.fillMaxWidth())
        MyGymButton(stringResource(Res.string.cancel), onDismiss, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
    }
}

/** "8:00 AM" for 480. */
@Composable
internal fun timeLabel(minuteOfDay: Int): String {
    val hour = minuteOfDay / 60
    val hour12 = if (hour % 12 == 0) 12 else hour % 12
    val minutes = (minuteOfDay % 60).toString().padStart(2, '0')
    return stringResource(if (hour < 12) Res.string.time_am else Res.string.time_pm, hour12, minutes)
}

/**
 * Sample data for showing the app, opened in its own space. During a demo the row offers the way
 * back instead.
 */
@Composable
private fun DemoRow(demoMode: DemoMode) {
    var asking by remember { mutableStateOf(false) }
    if (demoMode.active != null) {
        SettingsNavRow(MyGymIcons.X, stringResource(Res.string.demo_exit), stringResource(Res.string.demo_active_body), onClick = demoMode::exit)
    } else {
        SettingsNavRow(MyGymIcons.Sparkles, stringResource(Res.string.demo_try), stringResource(Res.string.demo_try_body), onClick = { asking = true })
    }
    if (asking) DemoStartSheet(demoMode, onDismiss = { asking = false })
}

/**
 * Says what the demo does, then builds it; the app switches to it when ready. No password: the demo
 * never touches the gym's records, so there's nothing to guard. Also on the sign-in screen.
 */
@Composable
internal fun DemoStartSheet(demoMode: DemoMode, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var failed by remember { mutableStateOf(false) }
    var starting by remember { mutableStateOf(false) }
    fun start() {
        if (starting) return
        starting = true
        failed = false
        scope.launch {
            demoMode.start().onFailure {
                starting = false
                failed = true
            }
        }
    }
    MyGymBottomSheet(onDismiss = { if (!starting) onDismiss() }) {
        Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
            Text(stringResource(Res.string.demo_start), style = MyGymTheme.typography.title)
            Text(stringResource(Res.string.demo_sheet_body), style = MyGymTheme.typography.body, color = MyGymTheme.colors.inkMuted)
            if (failed) Text(stringResource(Res.string.demo_failed), style = MyGymTheme.typography.caption, color = MyGymTheme.colors.statusDue)
        }
        MyGymButton(
            stringResource(if (starting) Res.string.demo_starting else Res.string.demo_start),
            ::start,
            Modifier.fillMaxWidth(),
            enabled = !starting,
        )
    }
}

// The building blocks of Settings' grouped cards.

@Composable
private fun GroupHeader(title: String) = SectionHeader(title, Modifier.padding(top = MyGymSpace.md, start = MyGymSpace.xs))

/** One card holding a group's rows, edge to edge so each row's whole width is tappable. */
@Composable
private fun SettingsGroup(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MyGymRadius.cardShape, color = MyGymTheme.colors.surface) {
        Column(content = content)
    }
}

/** Between rows, inset past the icon so the card reads as one list. */
@Composable
private fun RowDivider() = HorizontalDivider(Modifier.padding(start = 64.dp), color = MyGymTheme.colors.line)

@Composable
private fun Chevron() = Icon(MyGymIcons.ChevronRight, contentDescription = null, tint = MyGymTheme.colors.inkMuted, modifier = Modifier.size(20.dp))

@Composable
private fun IconDot(icon: ImageVector) {
    Box(Modifier.size(36.dp).background(MyGymTheme.colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MyGymTheme.colors.onAccentSoft, modifier = Modifier.size(18.dp))
    }
}

/** A tappable row: icon, title, an optional line saying what it's set to, and ›. */
@Composable
internal fun SettingsNavRow(
    icon: ImageVector,
    title: String,
    value: String?,
    onClickLabel: String? = null,
    badge: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
            .heightIn(min = 64.dp)
            .padding(horizontal = MyGymSpace.lg, vertical = MyGymSpace.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
    ) {
        IconDot(icon)
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
                Text(title, Modifier.weight(1f, fill = false), style = MyGymTheme.typography.bodyStrong)
                badge?.invoke()
            }
            if (value != null) Text(value, style = MyGymTheme.typography.caption, color = MyGymTheme.colors.inkMuted)
        }
        Chevron()
    }
}
