package pt.simplebooking.models.dto.response

import java.time.Instant

data class CalendarBookingResponse(
    val id: String,
    val resourceId: String,
    val customerName: String?,
    val resourceName: String?,
    val serviceName: String?,
    val startAt: Instant,
    val endAt: Instant,
    val customerPhone: String?,
    val customerEmail: String?,
    val listPrice: Number?,
    val discount: Number?,
    val durationMinutes: Int,
    val serviceColor: String?,
    val recurringSeriesId: String?
)
