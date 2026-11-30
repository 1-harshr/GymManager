package com.harsh.gymmanager.presentation

import com.harsh.gymmanager.domain.MembershipStatus
import com.harsh.gymmanager.domain.importing.ImportedMember
import com.harsh.gymmanager.domain.model.Member
import com.harsh.gymmanager.domain.model.MemberSummary
import com.harsh.gymmanager.domain.repository.MemberRepository
import com.harsh.gymmanager.domain.usecase.MemberUseCases
import com.harsh.gymmanager.presentation.memberedit.MemberEditViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class MemberEditViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val joined = LocalDate(2026, 1, 1)

    /** Keeps members in memory; only what the member form touches is implemented. */
    private class FakeMembers(vararg initial: Member) : MemberRepository {
        val members = MutableStateFlow(initial.toList())

        override fun observeMembers(query: String, archived: Boolean): Flow<List<MemberSummary>> =
            members.map { all ->
                all.filter { it.isArchived == archived }.map {
                    MemberSummary(it.id, it.name, it.phone, null, it.isArchived, null, 0, MembershipStatus.NONE)
                }
            }

        override fun observeMember(id: String): Flow<Member?> = members.map { all -> all.find { it.id == id } }

        override suspend fun addMember(member: Member): String {
            val id = "m${members.value.size + 1}"
            members.value += member.copy(id = id)
            return id
        }

        override suspend fun updateMember(member: Member) {
            members.value = members.value.map { if (it.id == member.id) member else it }
        }

        override fun observeExpiring(withinDays: Int): Flow<List<MemberSummary>> = TODO()
        override fun observeExpired(): Flow<List<MemberSummary>> = TODO()
        override fun observeWithDues(): Flow<List<MemberSummary>> = TODO()
        override suspend fun importMembers(members: List<ImportedMember>): Int = TODO()
        override suspend fun getMembers(ids: List<String>): List<Member> = TODO()
        override suspend fun getPhones(): List<String> = TODO()
        override suspend fun archiveMember(id: String): Unit = TODO()
        override suspend fun restoreMember(id: String): Unit = TODO()
        override suspend fun deleteMemberPermanently(id: String): Unit = TODO()
        override suspend fun archiveMembers(ids: List<String>): Int = TODO()
        override suspend fun restoreMembers(ids: List<String>): Int = TODO()
        override suspend fun deleteMembersPermanently(ids: List<String>): Int = TODO()
    }

    private fun useCases(repo: MemberRepository) = MemberUseCases(
        repo,
        object : Clock { override fun now() = Instant.parse("2026-06-01T00:00:00Z") },
        TimeZone.UTC,
    )

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun aNumberAlreadyOnFileIsRejected() = runTest(dispatcher) {
        val repo = FakeMembers(Member(id = "m1", name = "Ravi", phone = "9876543210", joinedOn = joined))
        val vm = MemberEditViewModel(null, useCases(repo))
        vm.onNameChange("Amit")
        vm.onPhoneChange("9876543210")
        vm.save()
        runCurrent()
        assertEquals(UiMessage.PhoneTaken("Ravi"), vm.state.value.phoneError)
        assertEquals(1, repo.members.value.size)
    }

    @Test
    fun aDifferentlyWrittenNumberStillCounts() = runTest(dispatcher) {
        // Archived members count too, so restoring one can't bring back a duplicate.
        val repo = FakeMembers(Member(id = "m1", name = "Ravi", phone = "98765 43210", joinedOn = joined, isArchived = true))
        val vm = MemberEditViewModel(null, useCases(repo))
        vm.onNameChange("Amit")
        vm.onPhoneChange("+91 98765-43210")
        vm.save()
        runCurrent()
        assertEquals(UiMessage.PhoneTaken("Ravi"), vm.state.value.phoneError)

        vm.onPhoneChange("09876543210")
        assertNull(vm.state.value.phoneError)
        vm.save()
        runCurrent()
        assertEquals(UiMessage.PhoneTaken("Ravi"), vm.state.value.phoneError)
        assertEquals(1, repo.members.value.size)
    }

    @Test
    fun editingAMemberCanKeepTheirOwnNumber() = runTest(dispatcher) {
        val repo = FakeMembers(
            Member(id = "m1", name = "Ravi", phone = "9876543210", joinedOn = joined),
            Member(id = "m2", name = "Amit", phone = "9123456780", joinedOn = joined),
        )
        val vm = MemberEditViewModel("m1", useCases(repo))
        runCurrent()
        vm.onNameChange("Ravi Kumar")
        vm.save()
        runCurrent()
        assertNull(vm.state.value.phoneError)
        assertEquals("Ravi Kumar", repo.members.value.first { it.id == "m1" }.name)
    }

    @Test
    fun editingAMemberCannotTakeAnothersNumber() = runTest(dispatcher) {
        val repo = FakeMembers(
            Member(id = "m1", name = "Ravi", phone = "9876543210", joinedOn = joined),
            Member(id = "m2", name = "Amit", phone = "9123456780", joinedOn = joined),
        )
        val vm = MemberEditViewModel("m1", useCases(repo))
        runCurrent()
        vm.onPhoneChange("+919123456780")
        vm.save()
        runCurrent()
        assertEquals(UiMessage.PhoneTaken("Amit"), vm.state.value.phoneError)
        assertEquals("9876543210", repo.members.value.first { it.id == "m1" }.phone)
    }

    @Test
    fun aNewNumberSaves() = runTest(dispatcher) {
        val repo = FakeMembers(Member(id = "m1", name = "Ravi", phone = "9876543210", joinedOn = joined))
        val vm = MemberEditViewModel(null, useCases(repo))
        vm.onNameChange("Amit")
        vm.onPhoneChange("9123456780")
        vm.save()
        runCurrent()
        assertNull(vm.state.value.phoneError)
        assertEquals(2, repo.members.value.size)
    }

    private fun TestScope.saveNewMember(phone: String): Pair<MemberEditViewModel, FakeMembers> {
        val repo = FakeMembers()
        val vm = MemberEditViewModel(null, useCases(repo))
        vm.onNameChange("Amit")
        vm.onPhoneChange(phone)
        vm.save()
        runCurrent()
        return vm to repo
    }

    @Test
    fun tooManyDigitsAreRejected() = runTest(dispatcher) {
        // Typing past 12 digits is ignored, so this is the longest number that can reach save.
        val (vm, repo) = saveNewMember("957698774411")
        assertEquals(UiMessage.EnterPhone, vm.state.value.phoneError)
        assertEquals(0, repo.members.value.size)
    }

    @Test
    fun fifteenDigitsCannotBeTyped() = runTest(dispatcher) {
        val vm = MemberEditViewModel(null, useCases(FakeMembers()))
        vm.onPhoneChange("957698774411")
        vm.onPhoneChange("957698774411111")
        assertEquals("957698774411", vm.state.value.form.phone)
        vm.onNameChange("Amit")
        vm.save()
        runCurrent()
        assertEquals(UiMessage.EnterPhone, vm.state.value.phoneError)
    }

    @Test
    fun nineDigitsAreRejected() = runTest(dispatcher) {
        val (vm, repo) = saveNewMember("987654321")
        assertEquals(UiMessage.EnterPhone, vm.state.value.phoneError)
        assertEquals(0, repo.members.value.size)
    }

    @Test
    fun aFormattedNumberSavesAsTenDigits() = runTest(dispatcher) {
        val (vm, repo) = saveNewMember("+91 98765 43210")
        assertNull(vm.state.value.phoneError)
        assertEquals("9876543210", repo.members.value.single().phone)
    }

    @Test
    fun aBlankNumberSaves() = runTest(dispatcher) {
        val (vm, repo) = saveNewMember("")
        assertNull(vm.state.value.phoneError)
        assertEquals(1, repo.members.value.size)
    }
}
