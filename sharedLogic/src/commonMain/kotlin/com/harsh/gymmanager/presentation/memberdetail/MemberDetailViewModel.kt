package com.harsh.gymmanager.presentation.memberdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harsh.gymmanager.domain.model.PaymentMode
import com.harsh.gymmanager.domain.usecase.AttendanceUseCases
import com.harsh.gymmanager.domain.usecase.MemberAttendance
import com.harsh.gymmanager.domain.usecase.MemberDetail
import com.harsh.gymmanager.domain.usecase.MemberUseCases
import com.harsh.gymmanager.domain.usecase.MembershipUseCases
import com.harsh.gymmanager.domain.usecase.ObserveMemberDetailUseCase
import com.harsh.gymmanager.domain.usecase.PaymentUseCases
import com.harsh.gymmanager.presentation.CheckInPrompt
import com.harsh.gymmanager.presentation.asksBeforeCheckIn
import com.harsh.gymmanager.presentation.parseRupees
import com.harsh.gymmanager.presentation.UiMessage
import com.harsh.gymmanager.presentation.toUiMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** The "record payment" sheet for one membership. */
data class PaymentForm(
    val membershipId: String,
    val amountDue: Long,
    val amountText: String,
    val mode: PaymentMode = PaymentMode.CASH,
    /** Today unless the owner is entering a payment taken earlier. */
    val paidOn: LocalDate,
    val note: String = "",
    val error: UiMessage? = null,
    val isSaving: Boolean = false,
)

data class MemberDetailUiState(
    val isLoading: Boolean = true,
    /** Null once loaded means the member no longer exists. */
    val detail: MemberDetail? = null,
    val paymentForm: PaymentForm? = null,
    /** Null where attendance isn't shown. */
    val attendance: MemberAttendance? = null,
    /** Set while asking whether to check in a member with no membership or one that has ended. */
    val checkInPrompt: CheckInPrompt? = null,
)

sealed interface MemberDetailEvent {
    data class ShowMessage(val message: UiMessage) : MemberDetailEvent
    data object MemberDeleted : MemberDetailEvent

    /** Sent just before the payment's snackbar message, so the screen can offer a receipt. */
    data class PaymentRecorded(val membershipId: String, val paymentId: String) : MemberDetailEvent
}

class MemberDetailViewModel(
    private val memberId: String,
    observeMemberDetail: ObserveMemberDetailUseCase,
    private val memberUseCases: MemberUseCases,
    private val membershipUseCases: MembershipUseCases,
    private val paymentUseCases: PaymentUseCases,
    private val clock: Clock = Clock.System,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
    private val attendance: AttendanceUseCases? = null,
) : ViewModel() {
    private val paymentForm = MutableStateFlow<PaymentForm?>(null)
    private val checkInPrompt = MutableStateFlow<CheckInPrompt?>(null)
    private val eventChannel = Channel<MemberDetailEvent>(Channel.BUFFERED)
    val events: Flow<MemberDetailEvent> = eventChannel.receiveAsFlow()

    val state: StateFlow<MemberDetailUiState> =
        combine(
            observeMemberDetail(memberId),
            paymentForm,
            attendance?.observeMember(memberId) ?: flowOf(null),
            checkInPrompt,
        ) { detail, form, visits, prompt ->
            MemberDetailUiState(isLoading = false, detail = detail, paymentForm = form, attendance = visits, checkInPrompt = prompt)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MemberDetailUiState())

    /** Opens the payment sheet pre-filled with what is still owed. */
    fun openPaymentForm(membershipId: String) {
        val membership = state.value.detail?.memberships?.find { it.id == membershipId } ?: return
        paymentForm.value = PaymentForm(
            membershipId = membershipId,
            amountDue = membership.amountDue,
            amountText = membership.amountDue.takeIf { it > 0 }?.toString().orEmpty(),
            paidOn = clock.todayIn(timeZone),
        )
    }

    fun onPaymentAmountChange(text: String) = paymentForm.update { it?.copy(amountText = text, error = null) }

    fun onPaymentModeChange(mode: PaymentMode) = paymentForm.update { it?.copy(mode = mode) }

    fun onPaymentDateChange(date: LocalDate) = paymentForm.update { it?.copy(paidOn = date) }

    fun onPaymentNoteChange(note: String) = paymentForm.update { it?.copy(note = note) }

    fun dismissPaymentForm() {
        paymentForm.value = null
    }

    fun submitPayment() {
        val form = paymentForm.value ?: return
        if (form.isSaving) return
        val amount = parseRupees(form.amountText)
        if (amount == null || amount == 0L) {
            paymentForm.update { it?.copy(error = UiMessage.EnterAmount) }
            return
        }
        paymentForm.update { it?.copy(isSaving = true) }
        viewModelScope.launch {
            paymentUseCases.recordPayment(form.membershipId, amount, form.mode, paidOn = form.paidOn, note = form.note)
                .onSuccess { paymentId ->
                    paymentForm.value = null
                    eventChannel.send(MemberDetailEvent.PaymentRecorded(form.membershipId, paymentId))
                    eventChannel.send(MemberDetailEvent.ShowMessage(UiMessage.PaymentRecorded(amount)))
                }
                .onFailure { e -> paymentForm.update { it?.copy(isSaving = false, error = e.toUiMessage()) } }
        }
    }

    /**
     * Checks the member in for today; doing it twice is harmless. With no membership, or one that has
     * ended, it asks first instead: see [confirmCheckIn].
     */
    fun checkIn() {
        if (attendance == null) return
        val detail = state.value.detail ?: return
        val already = state.value.attendance?.today != null
        if (!already && asksBeforeCheckIn(detail.status, isPaused(detail))) {
            checkInPrompt.value = CheckInPrompt(memberId, detail.member.name, detail.status)
            return
        }
        recordCheckIn(detail, already)
    }

    /** "Check in anyway" on the sheet [checkIn] asked with. */
    fun confirmCheckIn() {
        if (checkInPrompt.value == null) return
        checkInPrompt.value = null
        val detail = state.value.detail ?: return
        recordCheckIn(detail, already = state.value.attendance?.today != null)
    }

    /** Closes the sheet without checking in, also when staff go to add a membership instead. */
    fun dismissCheckInPrompt() {
        checkInPrompt.value = null
    }

    private fun isPaused(detail: MemberDetail): Boolean {
        val today = clock.todayIn(timeZone)
        return detail.memberships.any { it.pauseOn(today)?.isRunning(today) == true }
    }

    private fun recordCheckIn(detail: MemberDetail, already: Boolean) {
        val attendance = attendance ?: return
        viewModelScope.launch {
            val message = attendance.checkIn(memberId).fold(
                {
                    if (already) UiMessage.AlreadyCheckedIn(detail.member.name)
                    else UiMessage.CheckedIn(detail.member.name, detail.status, detail.totalDue, isPaused(detail))
                },
                { it.toUiMessage() },
            )
            eventChannel.send(MemberDetailEvent.ShowMessage(message))
        }
    }

    fun undoCheckIn(checkInId: String) {
        val attendance = attendance ?: return
        val name = state.value.detail?.member?.name.orEmpty()
        run(UiMessage.CheckInUndone(name)) { attendance.undoCheckIn(checkInId) }
    }

    fun deletePayment(paymentId: String) = run(UiMessage.PaymentDeleted) { paymentUseCases.deletePayment(paymentId) }

    fun deleteMembership(membershipId: String) =
        run(UiMessage.MembershipDeleted) { membershipUseCases.deleteMembership(membershipId) }

    fun pauseMembership(membershipId: String, pausedFrom: LocalDate, resumesOn: LocalDate) =
        run(UiMessage.MembershipPaused) { membershipUseCases.pauseMembership(membershipId, pausedFrom, resumesOn) }

    fun resumeMembership(membershipId: String) =
        run(UiMessage.MembershipResumed) { membershipUseCases.resumeMembership(membershipId) }

    fun archiveMember() = run(UiMessage.MemberArchived) { memberUseCases.archiveMember(memberId) }

    fun restoreMember() = run(UiMessage.MemberRestored) { memberUseCases.restoreMember(memberId) }

    fun deleteMemberPermanently() {
        viewModelScope.launch {
            memberUseCases.deleteMemberPermanently(memberId)
                .onSuccess { eventChannel.send(MemberDetailEvent.MemberDeleted) }
                .onFailure { eventChannel.send(MemberDetailEvent.ShowMessage(it.toUiMessage())) }
        }
    }

    private fun run(successMessage: UiMessage, action: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            val message = action().fold({ successMessage }, { it.toUiMessage() })
            eventChannel.send(MemberDetailEvent.ShowMessage(message))
        }
    }
}
