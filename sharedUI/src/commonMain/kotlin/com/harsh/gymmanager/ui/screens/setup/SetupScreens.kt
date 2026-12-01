package com.harsh.gymmanager.ui.screens.setup

import com.harsh.gymmanager.presentation.setup.PlanRow
import com.harsh.gymmanager.presentation.setup.SetupPlansUiState
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import com.harsh.gymmanager.ui.platform.SystemBackHandler
import com.harsh.gymmanager.ui.components.MyGymIconButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harsh.gymmanager.LocalAppDependencies
import com.harsh.gymmanager.domain.model.DurationUnit
import com.harsh.gymmanager.presentation.formatRupees
import com.harsh.gymmanager.presentation.parseRupees
import com.harsh.gymmanager.presentation.setup.PlanPreset
import com.harsh.gymmanager.presentation.setup.SetupPlansEvent
import com.harsh.gymmanager.presentation.setup.SetupPlansViewModel
import com.harsh.gymmanager.ui.components.ButtonKind
import com.harsh.gymmanager.ui.components.GhostButton
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.components.MyGymCard
import com.harsh.gymmanager.ui.components.MyGymTextField
import com.harsh.gymmanager.ui.format.asString
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.screens.onboarding.ChoiceCard
import com.harsh.gymmanager.ui.screens.signin.headline
import com.harsh.gymmanager.ui.theme.MyGymRadius
import com.harsh.gymmanager.ui.theme.MyGymSize
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import com.harsh.gymmanager.ui.theme.screenGutter
import gymmanager.sharedui.generated.resources.*
import kotlinx.coroutines.flow.catch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

internal val PlanPreset.nameRes: StringResource
    get() = when (this) {
        PlanPreset.DAILY -> Res.string.preset_daily
        PlanPreset.WEEKLY -> Res.string.preset_weekly
        PlanPreset.MONTHLY -> Res.string.preset_monthly
        PlanPreset.THREE_MONTHS -> Res.string.preset_three_months
        PlanPreset.SIX_MONTHS -> Res.string.preset_six_months
        PlanPreset.YEARLY -> Res.string.preset_yearly
    }

/**
 * A new gym's first step: tick the plans it sells and price them. [onDone] moves on to members,
 * whether plans were added, the gym had some already, or the owner skipped. [replay] shows the
 * step even when the gym has plans, for testing setup again or coming back from members. [onBack],
 * when there's a screen behind setup, leaves it.
 */
@Composable
fun SetupPlansScreen(onDone: () -> Unit, replay: Boolean = false, onBack: (() -> Unit)? = null) {
    val deps = LocalAppDependencies.current
    val names = PlanPreset.entries.associateWith { stringResource(it.nameRes) }
    val vm = viewModel { SetupPlansViewModel(deps.planUseCases, names, replay) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.events.collect { if (it is SetupPlansEvent.Done) onDone() } }

    if (state.isLoading) return
    SetupPlansContent(
        state,
        onBack = onBack,
        onSkip = onDone,
        actions = PlanRowActions(onPriceChange = vm::onPriceChange, onRemove = vm::removeRow, onSave = vm::save),
    )
}

/** What the plans step does when its rows are edited. */
internal class PlanRowActions(
    val onPriceChange: (Int, String) -> Unit = { _, _ -> },
    val onRemove: (Int) -> Unit = {},
    val onSave: () -> Unit = {},
)

/** The plans step itself, apart from its ViewModel so previews can show it. */
@Composable
internal fun SetupPlansContent(
    state: SetupPlansUiState,
    onBack: (() -> Unit)?,
    onSkip: () -> Unit,
    actions: PlanRowActions = PlanRowActions(),
) {
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography
    val priced = state.rows.count { parseRupees(it.priceText) != null }
    val (said, mood) = when {
        state.rows.any { it.priceError != null } -> Res.string.buddy_plans_missing to BuddyMood.Idle
        state.rows.isNotEmpty() && priced == state.rows.size -> Res.string.buddy_plans_ready to BuddyMood.Happy
        priced > 0 -> Res.string.buddy_plans_going to BuddyMood.Happy
        else -> Res.string.buddy_plans_start to BuddyMood.Idle
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        SetupHeader(step = 1, onBack = onBack, onSkip = onSkip)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).screenGutter().padding(top = MyGymSpace.lg, bottom = MyGymSpace.lg),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.lg),
        ) {
            // Kettu below says what to do, so the title stands alone.
            Text(stringResource(Res.string.setup_plans_title), style = typography.headline)
            if (state.rows.isNotEmpty()) {
                Surface(Modifier.fillMaxWidth(), shape = MyGymRadius.cardShape, color = colors.surface) {
                    Column(Modifier.padding(start = MyGymSpace.lg, end = MyGymSpace.sm, top = MyGymSpace.xs, bottom = MyGymSpace.xs)) {
                        state.rows.forEachIndexed { index, row ->
                            PlanRowItem(row, actions, last = index == state.rows.lastIndex)
                        }
                    }
                }
            }
            state.errorMessage?.let { Text(it.asString(), style = typography.caption, color = colors.statusDue) }
        }
        Column(
            Modifier.fillMaxWidth().screenGutter().navigationBarsPadding().padding(vertical = MyGymSpace.md),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.md),
        ) {
            BuddyWithTips(said, mood, tips = listOf(Res.string.setup_plans_note, Res.string.buddy_plans_tip_trial))
            MyGymButton(
                when {
                    state.isSaving -> stringResource(Res.string.adding)
                    else -> pluralStringResource(Res.plurals.setup_add_plans, state.planCount, state.planCount)
                },
                actions.onSave,
                Modifier.fillMaxWidth(),
                enabled = !state.isSaving && state.planCount > 0,
            )
        }
    }
}

/**
 * Kettu saying [said]; each tap shows the next of [tips] instead, until what it has to say about
 * the screen changes.
 */
@Composable
private fun BuddyWithTips(said: StringResource, mood: BuddyMood, tips: List<StringResource>, modifier: Modifier = Modifier) {
    var tip by remember { mutableStateOf(-1) }
    LaunchedEffect(said) { tip = -1 }
    val message = stringResource(if (tip < 0) said else tips[tip])
    SetupBuddy(message, mood, modifier.fillMaxWidth(), onTap = { tip = (tip + 1) % tips.size })
}

/** One plan: its name, what a longer plan comes to a month, its price, and ✕ to drop it. */
@Composable
private fun PlanRowItem(row: PlanRow, actions: PlanRowActions, last: Boolean) {
    val colors = MyGymTheme.colors
    val months = row.durationValue.takeIf { row.durationUnit == DurationUnit.MONTHS && it > 1 }
    val perMonth = parseRupees(row.priceText)?.takeIf { it > 0 && months != null }?.let { (it + months!! / 2) / months }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = MyGymSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.name, style = MyGymTheme.typography.bodyStrong, color = colors.ink)
            AnimatedVisibility(perMonth != null, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    stringResource(Res.string.setup_per_month, formatRupees(perMonth ?: 0)),
                    style = MyGymTheme.typography.caption,
                    color = colors.inkMuted,
                )
            }
        }
        MyGymTextField(
            row.priceText,
            { actions.onPriceChange(row.id, it) },
            stringResource(Res.string.plan_price_of, row.name),
            Modifier.width(128.dp),
            error = row.priceError?.asString(),
            placeholder = stringResource(Res.string.price),
            prefix = "₹",
            keyboardType = KeyboardType.Number,
            imeAction = if (last) ImeAction.Done else ImeAction.Next,
            onDone = actions.onSave,
            hideLabel = true,
        )
        if (row.saved) {
            Spacer(Modifier.size(36.dp))
        } else {
            MyGymIconButton(MyGymIcons.X, stringResource(Res.string.remove_plan, row.name), onClick = { actions.onRemove(row.id) }, size = 36.dp, iconSize = 18.dp)
        }
    }
}

/**
 * Setup's top row: "Step 1 of 2" centred as a quiet heading (the heading font, regular weight,
 * smaller than the page title), back on the left when there's somewhere to go back to, and Skip on
 * the right when [onSkip] is given. The label centres on the screen, so it sits in the same place on
 * every step whichever buttons are there.
 */
@Composable
private fun SetupHeader(step: Int, onBack: (() -> Unit)?, onSkip: (() -> Unit)? = null) {
    val colors = MyGymTheme.colors
    Box(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = MyGymSpace.gutter, vertical = MyGymSpace.sm)
            .heightIn(min = MyGymSize.touchTarget),
    ) {
        if (onBack != null) {
            MyGymIconButton(MyGymIcons.ChevronLeft, stringResource(Res.string.back), onBack, Modifier.align(Alignment.CenterStart))
        }
        Text(
            stringResource(Res.string.setup_step, step, SETUP_STEPS),
            Modifier.align(Alignment.Center).semantics { heading() },
            style = MyGymTheme.typography.screenTitle.copy(fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 26.sp),
            color = colors.ink,
        )
        if (onSkip != null) {
            GhostButton(stringResource(Res.string.skip), onSkip, Modifier.align(Alignment.CenterEnd), color = colors.inkMuted)
        }
    }
}

private const val SETUP_STEPS = 2

/**
 * A new gym's second step: bring members in from a file, or start without them. [onImport] opens
 * the import screen; [onLater] goes on with none; [onBack] returns to plans.
 */
@Composable
fun SetupMembersScreen(onImport: () -> Unit, onLater: () -> Unit, onBack: () -> Unit) {
    // The phone's back gesture goes to plans too, rather than leaving setup half done.
    SystemBackHandler(enabled = true, onBack = onBack)
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography
    Column(Modifier.fillMaxSize()) {
        SetupHeader(step = 2, onBack = onBack)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).screenGutter().padding(top = MyGymSpace.lg, bottom = MyGymSpace.lg),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
                Text(stringResource(Res.string.setup_members_title), style = typography.headline)
                Text(stringResource(Res.string.setup_members_subtitle), style = typography.body, color = colors.inkMuted)
            }
            ImportChoiceCard(onImport)
            ChoiceCard(
                MyGymIcons.Clock,
                stringResource(Res.string.setup_later_title),
                stringResource(Res.string.setup_later_body),
                onLater,
            )
        }
        BuddyWithTips(
            Res.string.buddy_members,
            BuddyMood.Idle,
            tips = listOf(Res.string.buddy_members_tip_columns, Res.string.buddy_members_tip),
            Modifier.screenGutter().navigationBarsPadding().padding(vertical = MyGymSpace.md),
        )
    }
}

/** The import choice: what kind of file, and that plans and dues come in with it. */
@Composable
private fun ImportChoiceCard(onClick: () -> Unit) {
    val colors = MyGymTheme.colors
    MyGymCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.lg)) {
            IconDisc(MyGymIcons.FileUp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
                Text(stringResource(Res.string.setup_import_title), style = MyGymTheme.typography.title)
                Text(stringResource(Res.string.setup_import_body), style = MyGymTheme.typography.body, color = colors.inkMuted)
            }
            Icon(MyGymIcons.ChevronRight, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun IconDisc(icon: ImageVector) {
    val colors = MyGymTheme.colors
    Box(Modifier.size(48.dp).background(colors.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = colors.onAccentSoft, modifier = Modifier.size(24.dp))
    }
}

/**
 * The end of setup: Kettu cheers, and a summary of the plans on sale and the members in the gym,
 * which counts the [added] members brought in. [onHome] and [onAddMember] leave setup.
 */
@Composable
fun SetupDoneScreen(added: Int, onHome: () -> Unit, onAddMember: () -> Unit) {
    val deps = LocalAppDependencies.current
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography
    val plans by remember { deps.planUseCases.observePlans().catch { emit(emptyList()) } }.collectAsStateWithLifecycle(null)
    // Counts the whole gym, not just this run: a replayed setup still has the members added before.
    val members by remember { deps.memberUseCases.observeMembers().catch { emit(emptyList()) } }.collectAsStateWithLifecycle(null)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).screenGutter().padding(vertical = MyGymSpace.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(MyGymSpace.xxl))
            CheeringKettu(size = 112.dp)
            Spacer(Modifier.height(MyGymSpace.lg))
            Text(stringResource(Res.string.setup_done_title), style = typography.headline, textAlign = TextAlign.Center)
            Spacer(Modifier.height(MyGymSpace.sm))
            Text(stringResource(Res.string.buddy_done), style = typography.body, color = colors.inkMuted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(MyGymSpace.xl))
            MyGymCard {
                Text(stringResource(Res.string.setup_done_subtitle), style = typography.caption, color = colors.inkMuted)
                val planCount = plans?.size
                if (planCount != null) {
                    SummaryLine(
                        MyGymIcons.Tag,
                        if (planCount > 0) pluralStringResource(Res.plurals.setup_done_plans, planCount, planCount)
                        else stringResource(Res.string.setup_done_no_plans),
                        done = planCount > 0,
                    )
                }
                // [added] covers an import the list hasn't caught up with yet.
                val memberCount = members?.let { maxOf(it.size, added) }
                if (memberCount != null) {
                    SummaryLine(
                        MyGymIcons.Users,
                        when {
                            memberCount == 0 -> stringResource(Res.string.setup_done_no_members)
                            // Members from before this run weren't "brought in" now, so just count them.
                            memberCount > added -> pluralStringResource(Res.plurals.setup_done_gym_members, memberCount, memberCount)
                            else -> pluralStringResource(Res.plurals.setup_done_members, memberCount, memberCount)
                        },
                        done = memberCount > 0,
                    )
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().screenGutter().padding(vertical = MyGymSpace.md),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
        ) {
            MyGymButton(stringResource(Res.string.go_to_home), onHome, Modifier.fillMaxWidth())
            MyGymButton(stringResource(Res.string.add_member), onAddMember, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }
    }
}

@Composable
private fun SummaryLine(icon: ImageVector, text: String, done: Boolean) {
    val colors = MyGymTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
        IconDisc(icon)
        Text(text, Modifier.weight(1f), style = MyGymTheme.typography.body, color = if (done) colors.ink else colors.inkMuted)
        if (done) Icon(MyGymIcons.Check, contentDescription = null, tint = colors.accent, modifier = Modifier.size(20.dp))
    }
}
