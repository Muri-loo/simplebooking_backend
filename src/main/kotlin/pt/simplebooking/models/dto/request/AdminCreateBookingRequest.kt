package pt.simplebooking.models.dto.request

import java.time.Instant

data class AdminCreateBookingRequest(
    val resourceId: String,
    val serviceId: String,
    val startAt: Instant,
    val customerName: String?,
    val customerPhone: String?
)
