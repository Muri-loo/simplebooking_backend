package pt.simplebooking.models.dto.response

import java.time.Instant

data class CalendarExceptionResponse(
    val id: String,
    val resourceId: String,
    val startAt: Instant,
    val endAt: Instant,
    val reason: String?,
    val resourceName: String?,
)
