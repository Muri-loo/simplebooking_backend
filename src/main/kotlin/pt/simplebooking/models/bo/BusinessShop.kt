package pt.simplebooking.models.bo

import java.time.Instant

data class BusinessShop(
    val id: String? = null,
    val closedDays: List<Int> = emptyList(),
    val deletedAt: Instant? = null
) {
    fun isClosedOn(dayOfWeek: Int): Boolean = dayOfWeek in closedDays
}
