package pt.simplebooking.models.bo

data class WeeklySchedule(
    val monday: List<TimeSlot> = emptyList(),
    val tuesday: List<TimeSlot> = emptyList(),
    val wednesday: List<TimeSlot> = emptyList(),
    val thursday: List<TimeSlot> = emptyList(),
    val friday: List<TimeSlot> = emptyList(),
    val saturday: List<TimeSlot> = emptyList(),
    val sunday: List<TimeSlot> = emptyList()
)
