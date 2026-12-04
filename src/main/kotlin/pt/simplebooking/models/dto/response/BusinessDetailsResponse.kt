package pt.simplebooking.models.dto.response

data class BusinessDetailsResponse(
    val id: String,
    val name: String?,
    val slug: String?,
    val imageUrl: String?,
    val zipCode: String?,
    val address: String?,
    val locality: String?,
    val floor: String?,
    val weeklyClosedDays: List<Int>,
    val businessClosures: List<BusinessClosureResponse>
)
