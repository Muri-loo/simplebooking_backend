package pt.simplebooking.models.bo

import java.time.DayOfWeek

data class WeeklySchedule(
    val monday: List<TimeSlot> = emptyList(),
    val tuesday: List<TimeSlot> = emptyList(),
    val wednesday: List<TimeSlot> = emptyList(),
    val thursday: List<TimeSlot> = emptyList(),
    val friday: List<TimeSlot> = emptyList(),
    val saturday: List<TimeSlot> = emptyList(),
    val sunday: List<TimeSlot> = emptyList()
) {
    fun slotsFor(dayOfWeek: DayOfWeek): List<TimeSlot> = when (dayOfWeek) {
        DayOfWeek.MONDAY -> monday
        DayOfWeek.TUESDAY -> tuesday
        DayOfWeek.WEDNESDAY -> wednesday
        DayOfWeek.THURSDAY -> thursday
        DayOfWeek.FRIDAY -> friday
        DayOfWeek.SATURDAY -> saturday
        DayOfWeek.SUNDAY -> sunday
    }

    fun covers(dayOfWeek: DayOfWeek, startMinute: Int, endMinute: Int): Boolean =
        slotsFor(dayOfWeek).any { it.covers(startMinute, endMinute) }
}
