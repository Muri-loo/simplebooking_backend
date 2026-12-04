package pt.simplebooking.models.dto.request

import pt.simplebooking.models.bo.WeeklySchedule

data class EditBookableResourceRequest(
    val resourceId: String,
    val name: String? = null,
    val photoUrl: String? = null,
    val schedule: WeeklySchedule? = null
)
