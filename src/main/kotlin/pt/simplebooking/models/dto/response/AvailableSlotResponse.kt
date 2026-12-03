package pt.simplebooking.models.dto.response

import java.time.Instant

data class AvailableSlotResponse(
    val startAt: Instant,
    val label: String,
    val available: Boolean
)
