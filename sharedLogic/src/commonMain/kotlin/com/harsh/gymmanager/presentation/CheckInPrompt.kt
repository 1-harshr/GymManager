package com.harsh.gymmanager.presentation

import com.harsh.gymmanager.domain.MembershipStatus

/** The "check in anyway?" sheet, shown before checking in someone with no membership or one that has ended. */
data class CheckInPrompt(val memberId: String, val name: String, val status: MembershipStatus)

/**
 * Whether to ask before checking someone in. Only members with nothing covering today ask first: no
 * membership, or one that has ended. Paused and owing members still have a membership, so they go
 * straight in and hear about it in the message after.
 */
fun asksBeforeCheckIn(status: MembershipStatus, paused: Boolean): Boolean =
    !paused && (status == MembershipStatus.NONE || status == MembershipStatus.EXPIRED)
