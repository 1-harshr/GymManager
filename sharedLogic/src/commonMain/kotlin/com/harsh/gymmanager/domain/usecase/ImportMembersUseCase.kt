package com.harsh.gymmanager.domain.usecase

import com.harsh.gymmanager.domain.importing.ImportPreview
import com.harsh.gymmanager.domain.importing.ImportedMember
import com.harsh.gymmanager.domain.importing.parseMembersCsv
import com.harsh.gymmanager.domain.repository.MemberRepository
import com.harsh.gymmanager.domain.repository.PlanRepository
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/** Adds members from a CSV file: [preview] reads and checks it, then [import] saves what it found. */
class ImportMembersUseCase(
    private val repository: MemberRepository,
    private val plans: PlanRepository,
    private val clock: Clock,
    private val timeZone: TimeZone,
) {
    /** Plans in the file are matched to the gym's own; [defaultPlanName] names a plan the file gives no name for. */
    suspend fun preview(csv: String, defaultPlanName: String): Result<ImportPreview> = resultOf {
        parseMembersCsv(csv, clock.todayIn(timeZone), repository.getPhones(), plans.observeActivePlans().first(), defaultPlanName)
    }

    /** Saves all of [members], with their memberships, in one transaction and returns how many were added. */
    suspend fun import(members: List<ImportedMember>): Result<Int> = resultOf { repository.importMembers(members) }
}
