package pt.simplebooking.models.bo

data class ServiceCatalog(
    val businessId: String? = null,
    val services: List<ServiceItem>? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)
