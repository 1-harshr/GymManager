package com.harsh.gymmanager.ui.screens.memberdetail

import androidx.compose.ui.text.style.TextDecoration
import com.harsh.gymmanager.ui.theme.MyGymRadius
import androidx.compose.foundation.layout.height
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.material3.Surface
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import com.harsh.gymmanager.domain.usecase.MemberDetail
import com.harsh.gymmanager.ui.isOwnerOrNoAccount
import androidx.compose.ui.text.input.ImeAction
import com.harsh.gymmanager.domain.suggestions.amountSuggestions
import com.harsh.gymmanager.ui.components.GymRefreshBox
import com.harsh.gymmanager.ui.components.LoadingMark
import com.harsh.gymmanager.ui.components.rememberUsageStats
import com.harsh.gymmanager.ui.components.AmountChips
import kotlinx.datetime.LocalDate
import com.harsh.gymmanager.ui.LocalGymRepository
import com.harsh.gymmanager.ui.format.formatDateRange
import com.harsh.gymmanager.ui.format.formatDayMonth
import com.harsh.gymmanager.ui.components.DateField
import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.getString
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harsh.gymmanager.LocalAppDependencies
import com.harsh.gymmanager.domain.MembershipStatus
import com.harsh.gymmanager.domain.model.Membership
import com.harsh.gymmanager.domain.model.Payment
import com.harsh.gymmanager.domain.model.PaymentMode
import com.harsh.gymmanager.presentation.formatRupees
import com.harsh.gymmanager.presentation.memberdetail.MemberDetailEvent
import com.harsh.gymmanager.presentation.memberdetail.MemberDetailViewModel
import com.harsh.gymmanager.presentation.memberdetail.PaymentForm
import com.harsh.gymmanager.ui.LocalSnackbar
import com.harsh.gymmanager.domain.messaging.whatsAppNumber
import com.harsh.gymmanager.ui.LocalWhatsApp
import com.harsh.gymmanager.presentation.messaging.MessageRequest
import com.harsh.gymmanager.ui.components.MyGymBottomSheet
import com.harsh.gymmanager.ui.components.MyGymButton
import com.harsh.gymmanager.ui.components.MyGymCard
import com.harsh.gymmanager.ui.components.MyGymIconButton
import com.harsh.gymmanager.ui.components.MyGymTextField
import com.harsh.gymmanager.ui.components.Avatar
import com.harsh.gymmanager.ui.components.Badge
import com.harsh.gymmanager.ui.components.BadgeTone
import com.harsh.gymmanager.ui.components.ButtonKind
import com.harsh.gymmanager.ui.components.ConfirmSheet
import com.harsh.gymmanager.ui.screens.attendance.CheckInAskSheet
import com.harsh.gymmanager.ui.components.EmptyState
import com.harsh.gymmanager.ui.components.MembershipCard
import com.harsh.gymmanager.ui.components.MenuAction
import com.harsh.gymmanager.ui.components.MoreMenu
import com.harsh.gymmanager.ui.components.PushedHeader
import com.harsh.gymmanager.ui.components.SectionHeader
import com.harsh.gymmanager.ui.components.SegmentedControl
import com.harsh.gymmanager.ui.components.tone
import com.harsh.gymmanager.ui.format.asString
import com.harsh.gymmanager.ui.format.formatFull
import com.harsh.gymmanager.ui.format.formatTime
import com.harsh.gymmanager.ui.components.GhostButton
import com.harsh.gymmanager.domain.usecase.MemberAttendance
import kotlinx.datetime.daysUntil
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.harsh.gymmanager.domain.model.CheckIn
import com.harsh.gymmanager.domain.usecase.MEMBER_HEATMAP_WEEKS
import com.harsh.gymmanager.ui.format.shortMonthName
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import com.harsh.gymmanager.ui.format.resolve
import com.harsh.gymmanager.ui.format.formatPhone
import com.harsh.gymmanager.ui.format.label
import com.harsh.gymmanager.ui.format.rememberToday
import com.harsh.gymmanager.ui.format.statusLabel
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.motion.SharedKeys
import com.harsh.gymmanager.ui.motion.sharedElement
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import com.harsh.gymmanager.ui.theme.screenGutter

private sealed interface Confirm {
    data object DeleteMember : Confirm
    data class DeleteMembership(val membership: Membership) : Confirm
    data class DeletePayment(val payment: Payment) : Confirm
}

@Composable
fun MemberDetailScreen(
    memberId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onSellMembership: () -> Unit,
) {
    val deps = LocalAppDependencies.current
    val snackbar = LocalSnackbar.current
    val vm = viewModel(key = "member-$memberId") {
        MemberDetailViewModel(
            memberId, deps.observeMemberDetail, deps.memberUseCases, deps.membershipUseCases, deps.paymentUseCases,
            attendance = deps.attendance,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    // Staff don't archive or delete; that's the owner's call.
    val isOwner = isOwnerOrNoAccount
    var confirm by remember { mutableStateOf<Confirm?>(null) }
    var pausing by remember { mutableStateOf<Membership?>(null) }
    // Pausing moves dates on the gym online; demo mode's sample gym doesn't offer it.
    val canPause = LocalGymRepository.current != null
    val uriHandler = LocalUriHandler.current
    val offerWhatsApp = LocalWhatsApp.current
    val today = rememberToday()

    LaunchedEffect(vm) {
        vm.events.collect { event ->
            when (event) {
                is MemberDetailEvent.ShowMessage -> snackbar.showSnackbar(event.message.resolve())
                is MemberDetailEvent.PaymentRecorded -> offerWhatsApp(MessageRequest.Receipt(memberId, event.membershipId, event.paymentId))
                MemberDetailEvent.MemberDeleted -> {
                    onBack()
                    snackbar.showSnackbar(getString(Res.string.member_deleted))
                }
            }
        }
    }

    val detail = state.detail
    if (!state.isLoading && detail == null) {
        Column(Modifier.fillMaxSize()) {
            PushedHeader(stringResource(Res.string.member), onBack)
            EmptyState(MyGymIcons.Users, stringResource(Res.string.member_gone_title), stringResource(Res.string.member_gone_body))
        }
        return
    }
    if (detail == null) {
        Column(Modifier.fillMaxSize()) {
            PushedHeader("", onBack)
            LoadingMark(Modifier.weight(1f))
        }
        return
    }
    val member = detail.member
    // Newest first, so the last one owing is the oldest due; payments settle that first.
    val owingMemberships = detail.memberships.filter { it.amountDue > 0 }
    val oldestOwing = owingMemberships.lastOrNull()
    val renewalDue = detail.status == MembershipStatus.EXPIRING_SOON || detail.status == MembershipStatus.EXPIRED
    val currentMembership = detail.memberships.firstOrNull { it.startDate <= today && it.endDate >= today }

    GymRefreshBox(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = MyGymSpace.xxl),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.md),
        ) {
            item {
                PushedHeader(
                    member.name,
                    onBack,
                    subtitle = stringResource(Res.string.joined_on, member.joinedOn.formatFull()),
                    titleModifier = Modifier.sharedElement(SharedKeys.memberName(memberId)),
                ) {
                    if (whatsAppNumber(member.phone) != null) {
                        MyGymIconButton(MyGymIcons.MessageCircle, stringResource(Res.string.wa_message_member, member.name), onClick = { offerWhatsApp(MessageRequest.AnyFor(memberId)) }, iconSize = 20.dp)
                    }
                    member.phone?.let { phone ->
                        MyGymIconButton(MyGymIcons.Phone, stringResource(Res.string.call_person, member.name), onClick = { uriHandler.openUri("tel:$phone") }, iconSize = 20.dp)
                    }
                    MoreMenu(
                        actions = listOfNotNull(
                            MenuAction(stringResource(Res.string.edit_details), onClick = onEdit),
                            // Pausing the membership running today, or ending its pause: rare, so it lives here.
                            currentMembership?.takeIf { canPause && !member.isArchived }?.let { current ->
                                val pause = current.pauseOn(today)
                                when {
                                    pause == null -> MenuAction(stringResource(Res.string.pause_membership)) { pausing = current }
                                    else -> MenuAction(stringResource(if (pause.isRunning(today)) Res.string.end_pause else Res.string.cancel_pause)) {
                                        vm.resumeMembership(current.id)
                                    }
                                }
                            },
                            when {
                                !isOwner -> null
                                member.isArchived -> MenuAction(stringResource(Res.string.restore_member), onClick = vm::restoreMember)
                                else -> MenuAction(stringResource(Res.string.archive_member), onClick = vm::archiveMember)
                            },
                            if (isOwner) MenuAction(stringResource(Res.string.delete_permanently), destructive = true) { confirm = Confirm.DeleteMember } else null,
                        ),
                        contentDescription = stringResource(Res.string.more_for, member.name),
                    )
                }
            }
            item { MemberProfileCard(detail, currentMembership, today, Modifier.screenGutter()) }
            // Checking in comes first: it's what staff do for this member every day.
            val attendance = state.attendance
            if (attendance != null && !member.isArchived) {
                item { AttendanceCard(attendance, today, onCheckIn = vm::checkIn, onUndo = vm::undoCheckIn, modifier = Modifier.screenGutter()) }
            }
            item {
                MemberActions(detail, oldestOwing, renewalDue, onRecordPayment = { vm.openPaymentForm(it) }, onSellMembership, Modifier.screenGutter())
            }
            if (detail.memberships.isNotEmpty()) {
                item { SectionHeader(stringResource(Res.string.history), Modifier.screenGutter().padding(top = MyGymSpace.md)) }
                items(detail.memberships, key = { it.id }) { membership ->
                    MembershipCard(
                        membership,
                        today,
                        // Only needed to pick which one when more than one membership is owed on.
                        onRecordPayment = if (owingMemberships.size > 1) ({ vm.openPaymentForm(membership.id) }) else null,
                        onDelete = if (isOwner) ({ confirm = Confirm.DeleteMembership(membership) }) else null,
                        onPaymentClick = if (isOwner) ({ payment -> confirm = Confirm.DeletePayment(payment) }) else null,
                        modifier = Modifier.screenGutter(),
                        // Only a membership that hasn't ended yet, running or still to start.
                        onPause = if (canPause && membership.endDate >= today) ({ pausing = membership }) else null,
                        onResume = if (canPause) ({ vm.resumeMembership(membership.id) }) else null,
                        current = membership.id == currentMembership?.id,
                        // Staff take payments but don't see what was paid.
                        showPayments = isOwner,
                    )
                }
            }
        }
    }

    state.paymentForm?.let { form ->
        PaymentSheet(
            form = form,
            planName = detail.memberships.firstOrNull { it.id == form.membershipId }?.planName.orEmpty(),
            onAmountChange = vm::onPaymentAmountChange,
            onModeChange = vm::onPaymentModeChange,
            onDateChange = vm::onPaymentDateChange,
            today = today,
            onNoteChange = vm::onPaymentNoteChange,
            onSubmit = vm::submitPayment,
            onDismiss = vm::dismissPaymentForm,
        )
    }

    pausing?.let { membership ->
        PauseSheet(
            membership,
            today,
            onPause = { from, back ->
                pausing = null
                vm.pauseMembership(membership.id, from, back)
            },
            onDismiss = { pausing = null },
        )
    }

    when (val c = confirm) {
        Confirm.DeleteMember -> ConfirmSheet(
            title = stringResource(Res.string.delete_member_title, member.name),
            body = stringResource(Res.string.delete_member_body),
            confirmLabel = stringResource(Res.string.delete_member),
            onConfirm = { confirm = null; vm.deleteMemberPermanently() },
            onDismiss = { confirm = null },
        )
        is Confirm.DeleteMembership -> ConfirmSheet(
            title = stringResource(Res.string.delete_membership_title, c.membership.planName),
            body = pluralStringResource(Res.plurals.delete_membership_body, c.membership.payments.size, c.membership.payments.size),
            confirmLabel = stringResource(Res.string.delete_membership),
            onConfirm = { confirm = null; vm.deleteMembership(c.membership.id) },
            onDismiss = { confirm = null },
        )
        is Confirm.DeletePayment -> ConfirmSheet(
            title = stringResource(Res.string.delete_payment_title, formatRupees(c.payment.amount)),
            body = stringResource(Res.string.delete_payment_body, c.payment.paidOn.formatFull(), c.payment.mode.label()),
            confirmLabel = stringResource(Res.string.delete_payment),
            onConfirm = { confirm = null; vm.deletePayment(c.payment.id) },
            onDismiss = { confirm = null },
        )
        null -> Unit
    }

    state.checkInPrompt?.let { prompt ->
        CheckInAskSheet(
            prompt,
            onAddMembership = {
                vm.dismissCheckInPrompt()
                onSellMembership()
            },
            onCheckInAnyway = vm::confirmCheckIn,
            onDismiss = vm::dismissCheckInPrompt,
        )
    }
}

/** Who they are and where their membership stands: status, plan, when it ends, and what's owed. */
@Composable
internal fun MemberProfileCard(
    detail: MemberDetail,
    currentMembership: Membership?,
    today: LocalDate,
    modifier: Modifier = Modifier,
    detailsOpen: Boolean = false,
) {
    val member = detail.member
    MyGymCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.lg)) {
            Avatar(member.name, member.photoPath, Modifier.sharedElement(SharedKeys.memberPhoto(member.id)), size = 72.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
                val runningPause = detail.memberships.firstNotNullOfOrNull { it.pauseOn(today)?.takeIf { p -> p.isRunning(today) } }
                if (member.isArchived) {
                    Badge(stringResource(Res.string.archived), BadgeTone.Expired, showDot = false)
                } else if (runningPause != null) {
                    Badge(stringResource(Res.string.paused_until, runningPause.resumesOn.formatDayMonth()), BadgeTone.Expiring, showDot = false)
                } else {
                    Badge(statusLabel(detail.status, detail.latestEndDate, today), detail.status.tone(), showDot = false)
                }
                // The plan running today, then when it ends: short enough to never wrap.
                val endDate = detail.latestEndDate
                if (currentMembership != null) {
                    Text(currentMembership.planName, style = MyGymTheme.typography.bodyStrong)
                    val ends = stringResource(Res.string.ends_on_full, currentMembership.endDate.formatFull())
                    Text(
                        if (detail.status == MembershipStatus.ACTIVE) {
                            val left = today.daysUntil(currentMembership.endDate)
                            ends + " · " + pluralStringResource(Res.plurals.days_left, left, left)
                        } else {
                            ends
                        },
                        style = MyGymTheme.typography.body,
                    )
                    // A renewal already queued after it.
                    if (endDate != null && endDate != currentMembership.endDate) {
                        Text(stringResource(Res.string.renewed_until, endDate.formatFull()), style = MyGymTheme.typography.body)
                    }
                } else {
                    Text(
                        when {
                            endDate == null -> stringResource(Res.string.no_membership_yet)
                            detail.status == MembershipStatus.EXPIRED -> stringResource(Res.string.ended_on_full, endDate.formatFull())
                            else -> stringResource(Res.string.ends_on_full, endDate.formatFull())
                        },
                        style = MyGymTheme.typography.body,
                    )
                }
                if (detail.memberships.isNotEmpty()) {
                    Text(
                        if (detail.totalDue > 0) stringResource(Res.string.amount_due, formatRupees(detail.totalDue)) else stringResource(Res.string.nothing_due),
                        style = MyGymTheme.typography.bodyStrong,
                        color = if (detail.totalDue > 0) MyGymTheme.colors.statusDue else MyGymTheme.colors.statusActive,
                    )
                }
            }
        }
        member.notes?.let { Text(it, style = MyGymTheme.typography.body) }
        MoreDetails(
            listOfNotNull(
                member.phone?.let { stringResource(Res.string.phone) to formatPhone(it) },
                member.gender?.let { stringResource(Res.string.gender) to it.label() },
                member.dateOfBirth?.let { stringResource(Res.string.date_of_birth) to it.formatFull() },
            ),
            initiallyOpen = detailsOpen,
        )
    }
}

/** Phone, gender and birthday, folded away under "More details" so the card leads with the membership. */
@Composable
private fun MoreDetails(facts: List<Pair<String, String>>, initiallyOpen: Boolean = false) {
    if (facts.isEmpty()) return
    Fold(stringResource(Res.string.more_details), initiallyOpen) {
        Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
            facts.forEach { (label, value) ->
                Row {
                    Text(label, Modifier.weight(1f), style = MyGymTheme.typography.body, color = MyGymTheme.colors.inkMuted)
                    Text(value, style = MyGymTheme.typography.body)
                }
            }
        }
    }
}

/** The bottom of a card that opens on tap: a divider, [title] with a › that turns down, then [content]. */
@Composable
private fun Fold(title: String, initiallyOpen: Boolean = false, content: @Composable () -> Unit) {
    var open by rememberSaveable { mutableStateOf(initiallyOpen) }
    val turn by animateFloatAsState(if (open) 90f else 0f)
    Column {
        HorizontalDivider(color = MyGymTheme.colors.line)
        Row(
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button) { open = !open }
                .heightIn(min = 44.dp)
                .padding(top = MyGymSpace.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, Modifier.weight(1f), style = MyGymTheme.typography.bodyStrong)
            Icon(MyGymIcons.ChevronRight, contentDescription = null, tint = MyGymTheme.colors.inkMuted, modifier = Modifier.size(20.dp).rotate(turn))
        }
        AnimatedVisibility(open) {
            Box(Modifier.padding(top = MyGymSpace.xs)) { content() }
        }
    }
}

/** The main button is what this member needs next: a first membership, money owed, or a renewal. */
@Composable
internal fun MemberActions(
    detail: MemberDetail,
    oldestOwing: Membership?,
    renewalDue: Boolean,
    onRecordPayment: (membershipId: String) -> Unit,
    onSellMembership: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
        val sellLabel = if (detail.memberships.isEmpty()) stringResource(Res.string.sell_membership) else stringResource(Res.string.renew_membership)
        when {
            oldestOwing != null -> {
                MyGymButton(stringResource(Res.string.record_payment), { onRecordPayment(oldestOwing.id) }, Modifier.fillMaxWidth())
                MyGymButton(sellLabel, onSellMembership, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
            }
            detail.memberships.isEmpty() || renewalDue -> MyGymButton(sellLabel, onSellMembership, Modifier.fillMaxWidth())
            else -> MyGymButton(sellLabel, onSellMembership, Modifier.fillMaxWidth(), kind = ButtonKind.Secondary)
        }
    }
}

/** When the member last came and how often this month, with today's check-in or the button to make it. */
@Composable
internal fun AttendanceCard(
    attendance: MemberAttendance,
    today: LocalDate,
    onCheckIn: () -> Unit,
    onUndo: (String) -> Unit,
    modifier: Modifier = Modifier,
    visitsOpen: Boolean = false,
) {
    val colors = MyGymTheme.colors
    val lastVisit = attendance.lastVisit
    MyGymCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.md)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
                Text(stringResource(Res.string.attendance), style = MyGymTheme.typography.label, color = colors.inkMuted)
                Text(
                    when {
                        lastVisit == null -> stringResource(Res.string.no_visits_yet)
                        lastVisit == today -> stringResource(Res.string.came_in_today)
                        lastVisit.daysUntil(today) == 1 -> stringResource(Res.string.last_came_yesterday)
                        else -> lastVisit.daysUntil(today).let { pluralStringResource(Res.plurals.last_came_days_ago, it, it) }
                    },
                    style = MyGymTheme.typography.bodyStrong,
                )
                if (lastVisit != null) {
                    Text(
                        pluralStringResource(Res.plurals.visits_this_month, attendance.visitsThisMonth, attendance.visitsThisMonth),
                        style = MyGymTheme.typography.caption,
                        color = colors.inkMuted,
                    )
                }
            }
            CheckInControl(attendance.today, onCheckIn, onUndo)
        }
        if (lastVisit != null) Fold(stringResource(Res.string.recent_visits), initiallyOpen = visitsOpen) { VisitHeatmap(attendance.recent, today) }
    }
}

/**
 * Check in, which turns into a green tick once they're in: the button closes into a circle and the
 * tick pops in, then the time and Undo slide in beside it. Undo plays it backwards. Opening the page
 * on someone already in shows the tick without the show.
 */
@Composable
private fun CheckInControl(checkIn: CheckIn?, onCheckIn: () -> Unit, onUndo: (String) -> Unit) {
    val colors = MyGymTheme.colors
    val checked = checkIn != null
    // Kept while Undo fades out, after today's check-in is already gone.
    var shown by remember { mutableStateOf(checkIn) }
    if (checkIn != null) shown = checkIn
    val haptics = LocalHapticFeedback.current
    var wasChecked by remember { mutableStateOf(checked) }
    LaunchedEffect(checked) {
        if (checked && !wasChecked) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        wasChecked = checked
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
        AnimatedVisibility(
            checked,
            enter = fadeIn(tween(250, delayMillis = 350)) + slideInHorizontally(tween(300, delayMillis = 350)) { it / 3 },
            exit = fadeOut(tween(150)),
        ) {
            shown?.let { last ->
                // Both lines end on the same edge and sit centred against the tick, so Undo carries no padding of its own.
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(Res.string.checked_in_at, last.at.formatTime()), style = MyGymTheme.typography.caption, color = colors.statusActive)
                    Text(
                        stringResource(Res.string.undo),
                        Modifier.clickable(role = Role.Button) { onUndo(last.id) },
                        style = MyGymTheme.typography.bodyStrong.copy(textDecoration = TextDecoration.Underline),
                        color = colors.ink,
                    )
                }
            }
        }
        val container by animateColorAsState(if (checked) colors.statusActive else colors.accent, tween(300))
        val content by animateColorAsState(if (checked) colors.statusActiveSoft else colors.onAccent, tween(300))
        val label = stringResource(if (checked) Res.string.checked_in else Res.string.check_in)
        Surface(
            onClick = onCheckIn,
            enabled = !checked,
            modifier = Modifier
                .height(52.dp)
                .animateContentSize(spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow))
                .semantics { contentDescription = label },
            shape = MyGymRadius.pillShape,
            color = container,
            contentColor = content,
        ) {
            AnimatedContent(
                checked,
                transitionSpec = {
                    (fadeIn(tween(200, delayMillis = 100)) + scaleIn(spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium), initialScale = 0.3f))
                        .togetherWith(fadeOut(tween(100)))
                        .using(SizeTransform(clip = false))
                },
                contentAlignment = Alignment.Center,
            ) { isIn ->
                if (isIn) {
                    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        Icon(MyGymIcons.Check, contentDescription = null, Modifier.size(26.dp))
                    }
                } else {
                    Row(
                        Modifier.padding(horizontal = MyGymSpace.xl).height(52.dp),
                        horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(MyGymIcons.UserCheck, contentDescription = null, Modifier.size(20.dp))
                        Text(stringResource(Res.string.check_in), style = MyGymTheme.typography.bodyStrong, maxLines = 1)
                    }
                }
            }
        }
    }
}

/**
 * The last [MEMBER_HEATMAP_WEEKS] weeks as a grid, one column a week running Monday to Sunday,
 * with each day they came filled in.
 */
@Composable
private fun VisitHeatmap(visits: List<CheckIn>, today: LocalDate, modifier: Modifier = Modifier) {
    val colors = MyGymTheme.colors
    val firstMonday = today.minus(today.dayOfWeek.ordinal, DateTimeUnit.DAY).minus(MEMBER_HEATMAP_WEEKS - 1, DateTimeUnit.WEEK)
    val days = remember(visits) { visits.mapTo(HashSet()) { it.date } }
    val shown = days.count { it >= firstMonday }
    val summary = pluralStringResource(Res.plurals.visits_last_weeks, shown, shown, MEMBER_HEATMAP_WEEKS)
    Column(modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = summary }, verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(HEATMAP_GAP)) {
            repeat(MEMBER_HEATMAP_WEEKS) { week ->
                val monday = firstMonday.plus(week, DateTimeUnit.WEEK)
                // Each month is named over the week holding its first Monday.
                Box(Modifier.weight(1f)) {
                    if (monday.day <= 7) {
                        Text(monday.shortMonthName(), style = MyGymTheme.typography.caption, color = colors.inkMuted, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(HEATMAP_GAP)) {
            repeat(MEMBER_HEATMAP_WEEKS) { week ->
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(HEATMAP_GAP)) {
                    repeat(7) { weekday ->
                        val day = firstMonday.plus(week * 7 + weekday, DateTimeUnit.DAY)
                        val cell = Modifier.fillMaxWidth().aspectRatio(1f)
                        if (day > today) {
                            Spacer(cell)
                        } else {
                            Box(cell.clip(HEATMAP_CELL).background(if (day in days) colors.statusActive else colors.surfaceSunken))
                        }
                    }
                }
            }
        }
        Text(summary, style = MyGymTheme.typography.caption, color = colors.inkMuted)
    }
}

private val HEATMAP_GAP = 3.dp
private val HEATMAP_CELL = RoundedCornerShape(3.dp)

/**
 * When the member is away: from which day, and the day they're back. Shows where the membership will end
 * now, since every paused day moves it out.
 */
@Composable
private fun PauseSheet(membership: Membership, today: LocalDate, onPause: (from: LocalDate, back: LocalDate) -> Unit, onDismiss: () -> Unit) {
    var from by remember { mutableStateOf(maxOf(today, membership.startDate)) }
    var back by remember { mutableStateOf(from.plus(DEFAULT_PAUSE_DAYS, DateTimeUnit.DAY)) }
    val days = from.daysUntil(back)
    val valid = from >= membership.startDate && from <= membership.endDate && days > 0
    MyGymBottomSheet(onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
            Text(stringResource(Res.string.pause_membership), style = MyGymTheme.typography.title)
            Text(stringResource(Res.string.pause_sheet_body, membership.planName), style = MyGymTheme.typography.caption, color = MyGymTheme.colors.inkMuted)
        }
        DateField(
            from,
            { picked -> picked?.let { from = it; if (back <= it) back = it.plus(1, DateTimeUnit.DAY) } },
            stringResource(Res.string.paused_from_label),
        )
        DateField(back, { picked -> picked?.let { back = it } }, stringResource(Res.string.back_on_label))
        Text(
            if (valid) {
                stringResource(Res.string.pause_new_end, membership.endDate.plus(days, DateTimeUnit.DAY).formatFull(), membership.endDate.formatFull())
            } else {
                stringResource(Res.string.pause_invalid, formatDateRange(membership.startDate, membership.endDate))
            },
            style = MyGymTheme.typography.caption,
            color = if (valid) MyGymTheme.colors.inkMuted else MyGymTheme.colors.statusDue,
        )
        MyGymButton(
            if (valid) pluralStringResource(Res.plurals.pause_for_days, days, days) else stringResource(Res.string.pause_membership),
            { onPause(from, back) },
            Modifier.fillMaxWidth(),
            enabled = valid,
        )
    }
}

/** What the pause sheet suggests: a fortnight away. */
private const val DEFAULT_PAUSE_DAYS = 14

@Composable
private fun PaymentSheet(
    form: PaymentForm,
    planName: String,
    onAmountChange: (String) -> Unit,
    onModeChange: (PaymentMode) -> Unit,
    onDateChange: (LocalDate) -> Unit,
    today: LocalDate,
    onNoteChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismiss: () -> Unit,
) {
    MyGymBottomSheet(onDismiss) {
        Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
            Text(stringResource(Res.string.record_payment), style = MyGymTheme.typography.title)
            Text(stringResource(Res.string.due_on_plan, formatRupees(form.amountDue), planName), style = MyGymTheme.typography.caption, color = MyGymTheme.colors.inkMuted)
        }
        Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
            MyGymTextField(
                form.amountText, onAmountChange, stringResource(Res.string.amount),
                prefix = "₹", keyboardType = KeyboardType.Number, error = form.error?.asString(),
            )
            val usage by rememberUsageStats()
            AmountChips(amountSuggestions(form.amountDue, usage), form.amountText, onAmountChange)
        }
        SegmentedControl(PaymentMode.entries, form.mode, { it?.let(onModeChange) }, { it.label() })
        DateField(form.paidOn, { it?.let(onDateChange) }, stringResource(Res.string.paid_on_label), latest = today)
        MyGymTextField(form.note, onNoteChange, stringResource(Res.string.note), optional = true, placeholder = stringResource(Res.string.payment_note_hint), imeAction = ImeAction.Done)
        val amount = com.harsh.gymmanager.presentation.parseRupees(form.amountText)
        MyGymButton(
            if (form.isSaving) stringResource(Res.string.saving) else if (amount != null && amount > 0) stringResource(Res.string.record_amount, formatRupees(amount)) else stringResource(Res.string.record_payment),
            onSubmit,
            Modifier.fillMaxWidth(),
            enabled = !form.isSaving,
        )
    }
}
