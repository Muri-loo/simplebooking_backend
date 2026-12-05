package pt.simplebooking.models.bo

import java.time.Instant

data class Booking(
    val id: String? = null,
    val businessId: String? = null,
    val resourceId: String? = null,
    val resourceEmail: String? = null,
    val serviceId: String? = null,
    val recurringSeriesId: String? = null,
    val serviceName: String? = null,
    val customerName: String? = null,
    val customerEmail: String? = null,
    val customerPhone: String? = null,
    val origin: BookingOrigin? = null,
    val startAt: Instant? = null,
    val durationMinutes: Int? = null,
    val listPrice: Number? = null,
    val discount: Number? = null,
    val createdAt: Instant? = null,
    val updatedAt: Instant? = null,
    val deletedAt: Instant? = null
) {
    val endAt: Instant?
        get() = startAt?.plusSeconds((durationMinutes ?: 0).toLong() * SECONDS_PER_MINUTE)

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
    }
}

enum class BookingOrigin(val value: String) {
    ADMIN("admin"),
    CUSTOMER("customer")
}
