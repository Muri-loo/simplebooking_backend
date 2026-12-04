package pt.simplebooking.models.bo

import java.time.Instant

data class BookableResource(
    val id: String? = null,
    val uid: String? = null,
    val name: String? = null,
    val emailResource: String? = null,
    val active: Boolean? = null,
    val businessId: String? = null,
    val photoUrl: String? = null,
    val createdAt: Instant? = null,
    val updatedAt: Instant? = null,
    val deletedAt: Instant? = null,
    val schedule: WeeklySchedule = WeeklySchedule()
)

enum class BookableResourceEditableField {
    NAME,
    PHOTO_URL,
    SCHEDULE
}
