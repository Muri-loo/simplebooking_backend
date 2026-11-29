package pt.simplebooking.models.dto.request

import java.time.Instant

data class AdminCreateBookingRequest(
    val businessId: String,
    val resourceId: String,
    val serviceId: String,
    val customerName: String,
    val startAt: Instant,
    val isAdminBooking: Boolean
)
