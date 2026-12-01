package com.harsh.gymmanager.ui.components

import gymmanager.sharedui.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.domain.membershipStatus
import com.harsh.gymmanager.domain.EXPIRING_SOON_DAYS
import com.harsh.gymmanager.domain.model.Membership
import com.harsh.gymmanager.domain.model.Payment
import com.harsh.gymmanager.presentation.formatRupees
import com.harsh.gymmanager.ui.format.formatDateRangeShort
import com.harsh.gymmanager.ui.format.formatDayMonth
import com.harsh.gymmanager.ui.format.label
import com.harsh.gymmanager.ui.format.statusLabel
import com.harsh.gymmanager.ui.theme.MyGymRadius
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.pluralStringResource
import kotlinx.datetime.daysUntil

/** One purchase or renewal: plan, dates, what's paid and due, and its payments (owners only). */
@Composable
fun MembershipCard(
    membership: Membership,
    today: LocalDate,
    /** Null hides the card's own "record payment", e.g. when the page already offers it. */
    onRecordPayment: (() -> Unit)?,
    /** Null hides deleting the membership and its payments, for staff. */
    onDelete: (() -> Unit)?,
    onPaymentClick: ((Payment) -> Unit)?,
    modifier: Modifier = Modifier,
    /** Null where pausing isn't offered, e.g. a finished membership or demo mode. */
    onPause: (() -> Unit)? = null,
    /** Ends the running pause, or cancels one still to come. */
    onResume: (() -> Unit)? = null,
    /** The membership running today stays white; past and queued ones are greyed so it stands out. */
    current: Boolean = false,
    /** False for staff: they see only what's due, not what was paid or the payments themselves. */
    showPayments: Boolean = true,
) {
    val colors = MyGymTheme.colors
    val typography = MyGymTheme.typography
    // A renewal that hasn't started yet has no status of its own.
    val status = if (membership.startDate > today) null else membershipStatus(membership.endDate, today, EXPIRING_SOON_DAYS)
    val pause = membership.pauseOn(today)
    val actions = listOfNotNull(
        if (pause == null) onPause?.let { MenuAction(stringResource(Res.string.pause_membership), onClick = it) } else null,
        if (pause != null) {
            onResume?.let { MenuAction(stringResource(if (pause.isRunning(today)) Res.string.end_pause else Res.string.cancel_pause), onClick = it) }
        } else {
            null
        },
        onDelete?.let { MenuAction(stringResource(Res.string.delete_membership), destructive = true, onClick = it) },
    )
    val cardColor = if (current) colors.surface else colors.surfaceSunken
    MyGymCard(modifier, color = cardColor) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
            Column(Modifier.weight(1f)) {
                Text(membership.planName, style = typography.title)
                val discount = if (membership.discount > 0) " · " + stringResource(Res.string.discount_off, formatRupees(membership.discount)) else ""
                Text(formatDateRangeShort(membership.startDate, membership.endDate, today) + discount, style = typography.caption, color = colors.inkMuted)
            }
            when {
                pause?.isRunning(today) == true -> Badge(stringResource(Res.string.paused_until, pause.resumesOn.formatDayMonth()), BadgeTone.Expiring, showDot = false)
                status == null -> Badge(stringResource(Res.string.starts_on, membership.startDate.formatDayMonth()), BadgeTone.Expired, showDot = false)
                else -> Badge(statusLabel(status, membership.endDate, today), status.tone(), showDot = false)
            }
            if (actions.isNotEmpty()) {
                MoreMenu(
                    actions = actions,
                    contentDescription = stringResource(Res.string.more_for, membership.planName),
                    container = cardColor,
                )
            }
        }
        PauseNote(membership, today)
        // Money on one line: what's been paid of the price, and what's left. Staff see only what's left.
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MyGymSpace.sm)) {
            if (showPayments) {
                Text(
                    stringResource(Res.string.paid_of, formatRupees(membership.amountPaid), formatRupees(membership.amountCharged)),
                    Modifier.weight(1f),
                    style = typography.bodyStrong.copy(fontFeatureSettings = "tnum"),
                )
            }
            if (membership.amountDue > 0) {
                Text(stringResource(Res.string.amount_due, formatRupees(membership.amountDue)), style = typography.bodyStrong, color = colors.statusDue)
            } else {
                Text(stringResource(Res.string.nothing_due), style = typography.bodyStrong, color = colors.statusActive)
            }
        }
        // On a greyed card the usual track would vanish into the card itself.
        if (showPayments) PaidProgress(membership, track = if (current) colors.surfaceSunken else colors.line)
        if (showPayments && membership.payments.isNotEmpty()) {
            HorizontalDivider(color = colors.line)
            Column(verticalArrangement = Arrangement.spacedBy(MyGymSpace.xs)) {
                membership.payments.forEach { payment ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (onPaymentClick != null) {
                                    Modifier.clickable(onClickLabel = stringResource(Res.string.delete_payment)) { onPaymentClick(payment) }
                                } else {
                                    Modifier
                                },
                            )
                            .padding(vertical = MyGymSpace.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(Res.string.payment_line, payment.paidOn.formatDayMonth(), payment.mode.label()), Modifier.weight(1f), style = typography.body, color = colors.inkMuted)
                        Text(formatRupees(payment.amount), style = typography.bodyStrong.copy(fontFeatureSettings = "tnum"))
                    }
                }
            }
        }
        if (membership.amountDue > 0 && onRecordPayment != null) {
            GhostButton(stringResource(Res.string.record_payment), onRecordPayment, Modifier.padding(start = 0.dp))
        }
    }
}

@Composable
private fun PaidProgress(membership: Membership, track: Color) {
    val colors = MyGymTheme.colors
    val fraction = if (membership.amountCharged == 0L) 1f else (membership.amountPaid.toFloat() / membership.amountCharged).coerceIn(0f, 1f)
    Box(Modifier.fillMaxWidth().height(6.dp).background(track, MyGymRadius.pillShape)) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(colors.ink, MyGymRadius.pillShape))
    }
}

/**
 * A pause still to come, or how many paused days the dates already include, so a longer-than-usual
 * membership explains itself. A running pause shows as the card's badge instead.
 */
@Composable
private fun PauseNote(membership: Membership, today: LocalDate) {
    val pause = membership.pauseOn(today)
    val text = when {
        pause != null && !pause.isRunning(today) ->
            stringResource(Res.string.pause_upcoming, pause.pausedFrom.formatDayMonth(), pause.resumesOn.formatDayMonth())
        pause == null && membership.pauses.isNotEmpty() -> {
            val days = membership.pauses.sumOf { it.pausedFrom.daysUntil(it.resumesOn) }
            pluralStringResource(Res.plurals.includes_paused_days, days, days)
        }
        else -> return
    }
    Text(text, style = MyGymTheme.typography.caption, color = MyGymTheme.colors.statusExpiring)
}
