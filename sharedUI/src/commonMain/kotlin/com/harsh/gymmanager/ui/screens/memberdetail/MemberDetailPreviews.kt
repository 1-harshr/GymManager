package com.harsh.gymmanager.ui.screens.memberdetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.harsh.gymmanager.domain.MembershipStatus
import com.harsh.gymmanager.domain.model.CheckIn
import com.harsh.gymmanager.domain.model.Gender
import com.harsh.gymmanager.domain.model.Member
import com.harsh.gymmanager.domain.model.Membership
import com.harsh.gymmanager.domain.model.Payment
import com.harsh.gymmanager.domain.model.PaymentMode
import com.harsh.gymmanager.domain.usecase.MemberAttendance
import com.harsh.gymmanager.domain.usecase.MemberDetail
import com.harsh.gymmanager.ui.components.MembershipCard
import com.harsh.gymmanager.ui.components.MoreMenu
import com.harsh.gymmanager.ui.components.MyGymIconButton
import com.harsh.gymmanager.ui.components.PushedHeader
import com.harsh.gymmanager.ui.components.SectionHeader
import com.harsh.gymmanager.ui.theme.screenGutter
import com.harsh.gymmanager.ui.icons.MyGymIcons
import com.harsh.gymmanager.ui.theme.MyGymSpace
import com.harsh.gymmanager.ui.theme.MyGymTheme
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn

// The member page laid out from its real parts, with sample data, for checking it in Android
// Studio's Design view without a gym to sign in to. The ⋮ menu (where Pause now lives) only
// opens in the running app; the folds (More details, Recent visits) open on click in interactive mode.

private val TODAY = LocalDate(2026, 11, 30)

private val MIHIR = Member(
    id = "m1",
    name = "Mihir Mukund",
    phone = "9576987740",
    gender = Gender.MALE,
    dateOfBirth = LocalDate(2006, 11, 10),
    joinedOn = LocalDate(2026, 11, 29),
)

/** The member in #18's screenshot: three months, fully paid, no visits yet. */
private val PAID = MemberDetail(
    member = MIHIR,
    memberships = listOf(
        Membership(
            id = "ms1", memberId = "m1", planId = "p3", planName = "3 months",
            startDate = LocalDate(2026, 11, 29), endDate = LocalDate(2027, 2, 27), price = 2500, discount = 200,
            payments = listOf(Payment(id = "pay1", membershipId = "ms1", amount = 2300, mode = PaymentMode.UPI, paidOn = LocalDate(2026, 11, 29))),
        ),
    ),
    status = MembershipStatus.ACTIVE,
    latestEndDate = LocalDate(2027, 2, 27),
    totalDue = 0,
)

/** Owing on the running month, with the next month already queued, and a few visits. */
private val OWING = MemberDetail(
    member = MIHIR.copy(gender = null, dateOfBirth = null),
    memberships = listOf(
        Membership(
            id = "ms3", memberId = "m1", planId = "p1", planName = "Monthly",
            startDate = LocalDate(2026, 12, 10), endDate = LocalDate(2027, 1, 9), price = 1000,
        ),
        Membership(
            id = "ms2", memberId = "m1", planId = "p1", planName = "Monthly",
            startDate = LocalDate(2026, 11, 10), endDate = LocalDate(2026, 12, 9), price = 1000,
            payments = listOf(Payment(id = "pay2", membershipId = "ms2", amount = 400, mode = PaymentMode.CASH, paidOn = LocalDate(2026, 11, 10))),
        ),
    ),
    status = MembershipStatus.ACTIVE,
    latestEndDate = LocalDate(2027, 1, 9),
    totalDue = 1600,
)

private val NO_VISITS = MemberAttendance(today = null, lastVisit = null, visitsThisMonth = 0, recent = emptyList())
private val SOME_VISITS = MemberAttendance(
    today = null,
    lastVisit = LocalDate(2026, 11, 28),
    visitsThisMonth = 6,
    recent = listOf(28, 26, 24, 21, 19, 17, 12, 10, 5, 3).mapIndexed { i, day ->
        val date = LocalDate(2026, 11, day)
        CheckIn(id = "c$i", memberId = "m1", date = date, at = date.atStartOfDayIn(TimeZone.UTC))
    },
)

/** Came in today: the tick, with the time and Undo beside it. */
private val IN_TODAY = SOME_VISITS.copy(
    today = CheckIn(id = "c-today", memberId = "m1", date = TODAY, at = TODAY.atStartOfDayIn(TimeZone.UTC)),
    lastVisit = TODAY,
)

@Composable
private fun MemberPagePreview(detail: MemberDetail, attendance: MemberAttendance, dark: Boolean, detailsOpen: Boolean = false, staff: Boolean = false) {
    MyGymTheme(darkTheme = dark) {
        val current = detail.memberships.firstOrNull { it.startDate <= TODAY && it.endDate >= TODAY }
        val owing = detail.memberships.filter { it.amountDue > 0 }
        Column(
            Modifier.fillMaxSize().background(MyGymTheme.colors.bg).verticalScroll(rememberScrollState()).padding(bottom = MyGymSpace.xxl),
            verticalArrangement = Arrangement.spacedBy(MyGymSpace.md),
        ) {
            PushedHeader(detail.member.name, onBack = {}, subtitle = "Joined 29 Nov 2026") {
                MyGymIconButton(MyGymIcons.Phone, "Call", onClick = {}, iconSize = 20.dp)
                MoreMenu(actions = emptyList(), contentDescription = "More")
            }
            MemberProfileCard(detail, current, TODAY, Modifier.screenGutter(), detailsOpen = detailsOpen)
            AttendanceCard(attendance, TODAY, onCheckIn = {}, onUndo = {}, modifier = Modifier.screenGutter(), visitsOpen = detailsOpen)
            MemberActions(detail, owing.lastOrNull(), renewalDue = false, onRecordPayment = {}, onSellMembership = {}, modifier = Modifier.screenGutter())
            SectionHeader("History", Modifier.screenGutter().padding(top = MyGymSpace.md))
            detail.memberships.forEach { membership ->
                MembershipCard(
                    membership, TODAY,
                    onRecordPayment = null, onDelete = {}, onPaymentClick = null,
                    modifier = Modifier.screenGutter(),
                    onPause = {}, onResume = {},
                    current = membership.id == current?.id,
                    showPayments = !staff,
                )
            }
        }
    }
}

@Preview(name = "Paid · light", widthDp = 412, heightDp = 915)
@Composable
private fun PaidLightPreview() = MemberPagePreview(PAID, NO_VISITS, dark = false)

@Preview(name = "Paid · dark", widthDp = 412, heightDp = 915)
@Composable
private fun PaidDarkPreview() = MemberPagePreview(PAID, NO_VISITS, dark = true)

@Preview(name = "Owing, renewal queued · light", widthDp = 412, heightDp = 1100)
@Composable
private fun OwingLightPreview() = MemberPagePreview(OWING, SOME_VISITS, dark = false)

@Preview(name = "Paid · light · 360dp", widthDp = 360, heightDp = 800)
@Composable
private fun PaidNarrowPreview() = MemberPagePreview(PAID, NO_VISITS, dark = false)

@Preview(name = "Both folds open · light", widthDp = 412, heightDp = 1300)
@Composable
private fun FoldsOpenPreview() = MemberPagePreview(OWING, SOME_VISITS, dark = false, detailsOpen = true)

@Preview(name = "Checked in today · light", widthDp = 412, heightDp = 915)
@Composable
private fun CheckedInPreview() = MemberPagePreview(PAID, IN_TODAY, dark = false)

@Preview(name = "Owing, as staff (no payments shown)", widthDp = 412, heightDp = 1100)
@Composable
private fun OwingStaffPreview() = MemberPagePreview(OWING, SOME_VISITS, dark = false, staff = true)
