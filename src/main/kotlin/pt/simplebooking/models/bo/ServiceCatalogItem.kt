package pt.simplebooking.models.bo

data class ServiceCatalogItem(
    val businessId: String? = null,
    val services: List<ServiceItem>? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

data class ServiceItem(
    val id: String? = null,
    val name: String? = null,
    val color: String? = null,
    val durationMinutes: Int? = null,
    val price: Number? = null
)

data class ServiceItemSummary(
    val id: String,
    val name: String,
    val price: Int,
)
