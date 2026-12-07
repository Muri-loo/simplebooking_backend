package pt.simplebooking.models.bo

data class TimeSlot(
    val start: String? = null,
    val end: String? = null
) {
    fun covers(startMinute: Int, endMinute: Int): Boolean {
        val slotStart = start?.let(::parseMinute)
        val slotEnd = end?.let(::parseMinute)
        return slotStart != null && slotEnd != null &&
            startMinute >= slotStart && endMinute <= slotEnd
    }

    private fun parseMinute(value: String): Int? {
        val parts = value.split(":")
        val hours = parts.getOrNull(0)?.toIntOrNull()
        val minutes = parts.getOrNull(1)?.toIntOrNull()
        return if (hours != null && minutes != null) {
            hours * MINUTES_PER_HOUR + minutes
        } else {
            null
        }
    }

    private companion object {
        const val MINUTES_PER_HOUR = 60
    }
}
