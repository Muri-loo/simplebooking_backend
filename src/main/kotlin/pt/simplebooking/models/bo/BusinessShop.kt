package pt.simplebooking.models.bo

import java.time.Instant

data class BusinessShop(
    val id: String,
    val name: String? = null,
    val slug: String? = null,
    val imageUrl: String? = null,
    val zipCode: String? = null,
    val address: String? = null,
    val locality: String? = null,
    val floor: String? = null,
    val closedDays: List<Int> = emptyList(),
    val isPremium: Boolean = false,
    val deletedAt: Instant? = null
) {
    fun isClosedOn(dayOfWeek: Int): Boolean = dayOfWeek in closedDays
}
