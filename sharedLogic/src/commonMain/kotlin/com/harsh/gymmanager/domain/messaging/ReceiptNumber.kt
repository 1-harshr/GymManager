package com.harsh.gymmanager.domain.messaging

/**
 * The receipt number shown and sent for a record [id]. Local ids are small numbers and stay as
 * they are; cloud ids are UUIDs, too long to read out, so they're cut to their first 8 hex
 * digits (5b279e90-e878-… becomes 5B279E90). The web app uses the same rule.
 */
fun receiptNumber(id: String): String =
    if (id.all { it.isDigit() }) id else id.filter { it.isLetterOrDigit() }.take(8).uppercase()
