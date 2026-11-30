package com.harsh.gymmanager.domain.usecase

import com.harsh.gymmanager.domain.MembershipStatus
import com.harsh.gymmanager.domain.importing.normalizeIndianPhone
import com.harsh.gymmanager.domain.model.Gender
import com.harsh.gymmanager.domain.model.Member
import com.harsh.gymmanager.domain.model.MemberSummary
import com.harsh.gymmanager.domain.repository.MemberRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

enum class MemberFilter { ALL, ACTIVE, EXPIRING_SOON, EXPIRED, NO_MEMBERSHIP, WITH_DUES, ARCHIVED }

/** Members matching a name/phone search, narrowed by [MemberFilter]. */
class ObserveMembersUseCase(private val repository: MemberRepository) {
    operator fun invoke(query: String = "", filter: MemberFilter = MemberFilter.ALL): Flow<List<MemberSummary>> =
        repository.observeMembers(query, archived = filter == MemberFilter.ARCHIVED).map { members ->
            members.filter { it.matches(filter) }
        }
}

/**
 * Whether the member is listed under [filter]. Home counts with this too: each Home tile opens
 * its filter, so the number on the tile must be the length of the list it opens.
 */
fun MemberSummary.matches(filter: MemberFilter): Boolean =
    if (filter == MemberFilter.ARCHIVED) isArchived
    else !isArchived && when (filter) {
        MemberFilter.ALL -> true
        MemberFilter.ACTIVE -> status == MembershipStatus.ACTIVE
        MemberFilter.EXPIRING_SOON -> status == MembershipStatus.EXPIRING_SOON
        MemberFilter.EXPIRED -> status == MembershipStatus.EXPIRED
        MemberFilter.NO_MEMBERSHIP -> status == MembershipStatus.NONE
        MemberFilter.WITH_DUES -> amountDue > 0
        MemberFilter.ARCHIVED -> false
    }

/** Most urgent first: soonest expiry, latest lapse, or largest due; other filters keep their order. */
fun List<MemberSummary>.mostUrgentFirst(filter: MemberFilter): List<MemberSummary> = when (filter) {
    MemberFilter.EXPIRING_SOON -> sortedBy { it.latestEndDate }
    MemberFilter.EXPIRED -> sortedByDescending { it.latestEndDate }
    MemberFilter.WITH_DUES -> sortedByDescending { it.amountDue }
    else -> this
}

class ObserveMemberUseCase(private val repository: MemberRepository) {
    operator fun invoke(id: String): Flow<Member?> = repository.observeMember(id)
}

class AddMemberUseCase(
    private val repository: MemberRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    /** [joinedOn] defaults to today. */
    suspend operator fun invoke(
        name: String,
        phone: String? = null,
        gender: Gender? = null,
        dateOfBirth: LocalDate? = null,
        photoPath: String? = null,
        notes: String? = null,
        joinedOn: LocalDate? = null,
    ): Result<String> = resultOf {
        repository.addMember(
            Member(
                name = name,
                phone = phone,
                gender = gender,
                dateOfBirth = dateOfBirth,
                photoPath = photoPath,
                notes = notes,
                joinedOn = joinedOn ?: clock.todayIn(timeZone),
            )
        )
    }
}

class UpdateMemberUseCase(private val repository: MemberRepository) {
    suspend operator fun invoke(member: Member): Result<Unit> = resultOf { repository.updateMember(member) }
}

/**
 * The other member, archived ones included, who already has [phone]; null if nobody does.
 * Archived members count because restoring one would otherwise bring back a duplicate.
 */
class FindPhoneOwnerUseCase(private val repository: MemberRepository) {
    suspend operator fun invoke(phone: String, exceptMemberId: String? = null): MemberSummary? {
        val key = phoneKey(phone) ?: return null
        val everyone = repository.observeMembers(archived = false).first() + repository.observeMembers(archived = true).first()
        return everyone.firstOrNull { it.memberId != exceptMemberId && it.phone?.let(::phoneKey) == key }
    }

    // Same rule as CSV import, so "+91 98765 43210" and "09876543210" match; odd numbers compare by digits.
    private fun phoneKey(phone: String): String? =
        normalizeIndianPhone(phone) ?: phone.filter(Char::isDigit).ifEmpty { null }
}

class ArchiveMemberUseCase(private val repository: MemberRepository) {
    suspend operator fun invoke(id: String): Result<Unit> = resultOf { repository.archiveMember(id) }
}

class RestoreMemberUseCase(private val repository: MemberRepository) {
    suspend operator fun invoke(id: String): Result<Unit> = resultOf { repository.restoreMember(id) }
}

/** Also removes the member's memberships and payments. Prefer [ArchiveMemberUseCase]. */
class DeleteMemberPermanentlyUseCase(private val repository: MemberRepository) {
    suspend operator fun invoke(id: String): Result<Unit> = resultOf { repository.deleteMemberPermanently(id) }
}

/** Archives, restores or deletes many members at once; each returns how many changed. */
class BulkMemberActionsUseCase(private val repository: MemberRepository) {
    suspend fun archive(ids: Collection<String>): Result<Int> = resultOf { repository.archiveMembers(ids.toList()) }

    suspend fun restore(ids: Collection<String>): Result<Int> = resultOf { repository.restoreMembers(ids.toList()) }

    /** Also removes their memberships and payments. */
    suspend fun deletePermanently(ids: Collection<String>): Result<Int> = resultOf { repository.deleteMembersPermanently(ids.toList()) }
}

class MemberUseCases(repository: MemberRepository, clock: Clock, timeZone: TimeZone) {
    val observeMembers = ObserveMembersUseCase(repository)
    val observeMember = ObserveMemberUseCase(repository)
    val addMember = AddMemberUseCase(repository, clock, timeZone)
    val updateMember = UpdateMemberUseCase(repository)
    val findPhoneOwner = FindPhoneOwnerUseCase(repository)
    val archiveMember = ArchiveMemberUseCase(repository)
    val restoreMember = RestoreMemberUseCase(repository)
    val deleteMemberPermanently = DeleteMemberPermanentlyUseCase(repository)
    val bulk = BulkMemberActionsUseCase(repository)
}
