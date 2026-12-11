package pt.simplebooking.models.dto.request

import java.time.LocalDate

data class CreateBusinessClosureRequest(
    val businessId: String,
    val name: String? = null,
    val startDate: LocalDate,
    val endDate: LocalDate? = null
)
