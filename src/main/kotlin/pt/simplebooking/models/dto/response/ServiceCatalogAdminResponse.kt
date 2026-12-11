package pt.simplebooking.models.dto.response

data class ServiceCatalogAdminResponse(
    val id: String,
    val name: String,
    val color: String,
    val durationMinutes: Int,
    val price: Int
)
