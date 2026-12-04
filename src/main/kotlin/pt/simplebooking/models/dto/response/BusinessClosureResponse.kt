package pt.simplebooking.models.dto.response

import java.time.LocalDate

data class BusinessClosureResponse(
    val id: String,
    val name: String?,
    val startDate: LocalDate?,
    val endDate: LocalDate?
)
