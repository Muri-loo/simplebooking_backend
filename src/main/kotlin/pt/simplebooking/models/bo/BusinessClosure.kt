package pt.simplebooking.models.bo

import java.time.Instant
import java.time.LocalDate

data class BusinessClosure(
    val id: String? = null,
    val businessId: String? = null,
    val name: String? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null,
    val deletedAt: Instant? = null
) {
    fun covers(date: LocalDate): Boolean {
        val start = startDate ?: return false
        val end = endDate ?: start
        return !date.isBefore(start) && !date.isAfter(end)
    }
}
