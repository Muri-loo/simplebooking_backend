package pt.simplebooking.models.dto.request

data class CreateServiceRequest(
    val name: String,
    val price: Double,
    val durationMinutes: Int,
    val color: String? = null
)
