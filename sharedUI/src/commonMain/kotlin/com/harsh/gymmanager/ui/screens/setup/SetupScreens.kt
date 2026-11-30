package com.harsh.gymmanager.ui.screens.setup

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
import androidx.compose.material3.HorizontalDivider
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
import com.harsh.gymmanager.presentation.setup.PresetRow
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

private val PlanPreset.nameRes: StringResource
    get() = when (this) {
        PlanPreset.MONTHLY -> Res.string.preset_monthly
        PlanPreset.THREE_MONTHS -> Res.string.preset_three_months
        PlanPreset.SIX_MONTHS -> Res.string.preset_six_months
        PlanPreset.YEARLY -> Res.string.preset_yearly
        PlanPreset.TRIAL -> Res.string.preset_trial
    }

/**
 * A new gym's first step: tick the plans it sells and price them. [onDone] moves on to members,
 * whether plans were added, the gym had some already, or the owner skipped. [replay] shows the
 * step even when the gym has plans, for testing setup again.
 */
@Composable
fun SetupPlansScreen(onDone: () -> Unit, replay: Boolean = false) {
    val deps = LocalAppDependencies.current
    val vm = viewModel { SetupPlansViewModel(deps.planUseCases, replay) }
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(vm) { vm.events.collect { if (it is SetupPlansEvent.Done) onDone() } }
    val names = PlanPreset.entries.associateWith { stringResource(it.nameRes) }
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography

    if (state.isLoading) return
    val picked = state.rows.filter { it.picked }
    val priced = picked.count { parseRupees(it.priceText) != null }
    val (said, mood) = when {
        state.rows.any { it.priceError != null } -> Res.string.buddy_plans_missing to BuddyMood.Idle
        picked.isNotEmpty() && priced == picked.size -> Res.string.buddy_plans_ready to BuddyMood.Happy
        priced > 0 -> Res.string.buddy_plans_going to BuddyMood.Happy
        else -> Res.string.buddy_plans_start to BuddyMood.Idle
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        SetupHeader(step = 1, next = stringResource(Res.string.setup_next_members), onSkip = onDone)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).screenGutter().padding(top = MyGymSpace.lg, bottom = MyGymSpace.lg),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
                Text(stringResource(Res.string.setup_plans_title), style = typography.headline)
                Text(stringResource(Res.string.setup_plans_subtitle), style = typography.body, color = colors.inkMuted)
            }
            Surface(Modifier.fillMaxWidth(), shape = MyGymRadius.cardShape, color = colors.surface) {
                Column(Modifier.padding(horizontal = MyGymSpace.lg)) {
                    state.rows.forEachIndexed { index, row ->
                        if (index > 0) HorizontalDivider(color = colors.line)
                        PresetRowItem(
                            row,
                            names.getValue(row.preset),
                            onPickedChange = { vm.onPickedChange(row.preset, it) },
                            onPriceChange = { vm.onPriceChange(row.preset, it) },
                            last = state.rows.drop(index + 1).none { it.picked },
                            onDone = { vm.save(names) },
                        )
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
                    else -> pluralStringResource(Res.plurals.setup_add_plans, state.pickedCount, state.pickedCount)
                },
                { vm.save(names) },
                Modifier.fillMaxWidth(),
                enabled = !state.isSaving && state.pickedCount > 0,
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

/** A tick and the plan's name; once ticked, its price beside it, and what that comes to a month. */
@Composable
private fun PresetRowItem(
    row: PresetRow,
    name: String,
    onPickedChange: (Boolean) -> Unit,
    onPriceChange: (String) -> Unit,
    last: Boolean,
    onDone: () -> Unit,
) {
    val colors = MyGymTheme.colors
    val months = row.preset.durationValue.takeIf { row.preset.durationUnit == DurationUnit.MONTHS && it > 1 }
    val perMonth = parseRupees(row.priceText)?.takeIf { it > 0 && months != null }?.let { (it + months!! / 2) / months }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp)
            .toggleable(row.picked, enabled = !row.saved, role = Role.Checkbox, onValueChange = onPickedChange)
            .padding(vertical = MyGymSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md),
    ) {
        val shape = RoundedCornerShape(6.dp)
        Box(
            Modifier.size(22.dp)
                .then(if (row.picked) Modifier.background(colors.accent, shape) else Modifier.border(1.5.dp, colors.inkMuted, shape)),
            contentAlignment = Alignment.Center,
        ) {
            if (row.picked) Icon(MyGymIcons.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(16.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                name,
                style = if (row.picked) MyGymTheme.typography.bodyStrong else MyGymTheme.typography.body,
                color = if (row.picked) colors.ink else colors.inkMuted,
            )
            AnimatedVisibility(row.picked && perMonth != null, enter = fadeIn(), exit = fadeOut()) {
                Text(
                    stringResource(Res.string.setup_per_month, formatRupees(perMonth ?: 0)),
                    style = MyGymTheme.typography.caption,
                    color = colors.inkMuted,
                )
            }
        }
        AnimatedVisibility(row.picked, enter = fadeIn(), exit = fadeOut()) {
            MyGymTextField(
                row.priceText,
                onPriceChange,
                stringResource(Res.string.plan_price_of, name),
                Modifier.width(128.dp),
                error = row.priceError?.asString(),
                placeholder = stringResource(Res.string.price),
                prefix = "₹",
                keyboardType = KeyboardType.Number,
                imeAction = if (last) ImeAction.Done else ImeAction.Next,
                onDone = onDone,
                hideLabel = true,
            )
        }
    }
}

/**
 * Which step of setup this is and what comes [next], over a two-part bar; [onSkip] adds a Skip on
 * the right.
 */
@Composable
private fun SetupHeader(step: Int, next: String, onSkip: (() -> Unit)? = null) {
    val colors = MyGymTheme.colors
    Column(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = MyGymSpace.gutter, vertical = MyGymSpace.sm),
        verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = MyGymSize.touchTarget),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(Res.string.setup_step, step, SETUP_STEPS) + " · " + next,
                style = MyGymTheme.typography.caption,
                color = colors.inkMuted,
            )
            if (onSkip != null) GhostButton(stringResource(Res.string.skip), onSkip, color = colors.inkMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
            repeat(SETUP_STEPS) { index ->
                Box(
                    Modifier.weight(1f).height(4.dp)
                        .background(if (index < step) colors.accent else colors.surfaceSunken, MyGymRadius.pillShape),
                )
            }
        }
    }
}

private const val SETUP_STEPS = 2

/**
 * A new gym's second step: bring members in from a file, or start without them. [onImport] opens
 * the import screen; [onLater] goes on with none.
 */
@Composable
fun SetupMembersScreen(onImport: () -> Unit, onLater: () -> Unit) {
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography
    Column(Modifier.fillMaxSize()) {
        SetupHeader(step = 2, next = stringResource(Res.string.setup_last_step))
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

/** The import choice, with a few rows of a sample file so owners can tell whether theirs fits. */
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
        Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
            Text(stringResource(Res.string.setup_sample_title), style = MyGymTheme.typography.caption, color = colors.inkMuted)
            Column(Modifier.fillMaxWidth().background(colors.surfaceSunken, MyGymRadius.fieldShape).padding(vertical = MyGymSpace.xs)) {
                SampleRow(
                    listOf(stringResource(Res.string.name), stringResource(Res.string.setup_sample_plan), stringResource(Res.string.ends), stringResource(Res.string.due)),
                    header = true,
                )
                SampleRow(listOf("Ravi Kumar", stringResource(Res.string.preset_monthly), "30/11", "₹500"))
                SampleRow(listOf("Priya Shah", stringResource(Res.string.preset_yearly), "15/03", "–"))
            }
        }
    }
}

@Composable
private fun SampleRow(cells: List<String>, header: Boolean = false) {
    val style = if (header) MyGymTheme.typography.caption.copy(fontWeight = MyGymTheme.typography.bodyStrong.fontWeight) else MyGymTheme.typography.caption
    Row(Modifier.fillMaxWidth().padding(horizontal = MyGymSpace.md, vertical = MyGymSpace.xs)) {
        cells.forEachIndexed { index, cell ->
            Text(
                cell,
                Modifier.weight(SAMPLE_WEIGHTS[index]),
                style = style,
                color = if (header) MyGymTheme.colors.inkMuted else MyGymTheme.colors.ink,
                maxLines = 1,
                textAlign = if (index == cells.lastIndex) TextAlign.End else TextAlign.Start,
            )
        }
    }
}

private val SAMPLE_WEIGHTS = listOf(1.4f, 1f, 0.8f, 0.7f)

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
