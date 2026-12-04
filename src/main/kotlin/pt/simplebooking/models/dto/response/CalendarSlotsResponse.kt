package pt.simplebooking.models.dto.response

import java.time.LocalDate

data class CalendarSlotsResponse(
    val date: LocalDate,
    val bookings: List<CalendarBookingResponse>,
    val exceptions: List<CalendarExceptionResponse>
)
