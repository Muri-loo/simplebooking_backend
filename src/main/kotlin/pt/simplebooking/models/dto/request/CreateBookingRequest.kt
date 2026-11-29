package pt.simplebooking.models.dto.request

import java.time.Instant

data class CreateBookingRequest(
    val businessId: String,
    val resourceId: String,
    val serviceId: String,
    val customerName: String,
    val customerEmail: String,
    val customerPhone: String,
    val startAt: Instant,
    val turnstileToken: String
)
