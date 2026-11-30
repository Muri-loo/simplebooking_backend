package pt.simplebooking.models.bo

import java.time.Instant

data class AvailabilityException(
    val id: String? = null,
    val businessId: String? = null,
    val resourceId: String? = null,
    val startAt: Instant? = null,
    val endAt: Instant? = null,
    val reason: String? = null,
    val createdAt: Instant? = null,
    val updatedAt: Instant? = null,
    val deletedAt: Instant? = null
) {
    fun overlaps(startAt: Instant, endAt: Instant): Boolean {
        val exceptionStart = this.startAt
        val exceptionEnd = this.endAt

        return deletedAt == null &&
            exceptionStart != null &&
            exceptionEnd != null &&
            exceptionStart.isBefore(endAt) &&
            exceptionEnd.isAfter(startAt)
    }
}
