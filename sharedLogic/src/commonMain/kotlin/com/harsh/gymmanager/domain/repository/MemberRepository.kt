package com.harsh.gymmanager.domain.repository

import com.harsh.gymmanager.domain.EXPIRING_SOON_DAYS
import com.harsh.gymmanager.domain.importing.ImportedMember
import com.harsh.gymmanager.domain.model.Member
import com.harsh.gymmanager.domain.model.MemberSummary
import kotlinx.coroutines.flow.Flow

interface MemberRepository {
    /** Members matching [query] by name or phone; a blank query returns everyone. */
    fun observeMembers(query: String = "", archived: Boolean = false): Flow<List<MemberSummary>>

    /** Members whose latest membership ends between today and [withinDays] from now. */
    fun observeExpiring(withinDays: Int = EXPIRING_SOON_DAYS): Flow<List<MemberSummary>>

    fun observeExpired(): Flow<List<MemberSummary>>

    fun observeWithDues(): Flow<List<MemberSummary>>

    fun observeMember(id: String): Flow<Member?>

    suspend fun addMember(member: Member): String

    /** Adds all of [members], each with any membership and payment they come with, all or nothing; returns how many. */
    suspend fun importMembers(members: List<ImportedMember>): Int

    suspend fun getMembers(ids: List<String>): List<Member>

    /** Every stored phone number, as typed. */
    suspend fun getPhones(): List<String>

    suspend fun updateMember(member: Member)

    suspend fun archiveMember(id: String)

    suspend fun restoreMember(id: String)

    /** Also removes the member's memberships and payments. Prefer [archiveMember]. */
    suspend fun deleteMemberPermanently(id: String)

    /** Returns how many members changed. */
    suspend fun archiveMembers(ids: List<String>): Int

    suspend fun restoreMembers(ids: List<String>): Int

    /** Also removes their memberships and payments; returns how many were deleted. */
    suspend fun deleteMembersPermanently(ids: List<String>): Int
}
