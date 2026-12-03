package pt.simplebooking.models.dto.response

import java.time.LocalDate

data class AvailableSlotsResponse(
    val date: LocalDate,
    val reason: String?,
    val slots: List<AvailableSlotResponse>
)
