package com.harsh.gymmanager.domain.repository

/**
 * Reads the gym's records from the server again, for a person who asks for the latest, such as by
 * pulling a list down. Only the online gym has one; records kept on the phone are already current.
 */
fun interface GymSync {
    /**
     * Returns once the screens' reads have all come back. Throws when any of them couldn't be read,
     * usually a [com.harsh.gymmanager.domain.NoConnectionException]; what was last read stays showing.
     */
    suspend fun syncNow()
}
