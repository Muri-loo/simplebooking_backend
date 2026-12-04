package pt.simplebooking.utils

import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.bo.TimeSlot
import pt.simplebooking.models.bo.WeeklySchedule
import java.time.DayOfWeek
import java.time.LocalTime

object ScheduleHelper {
    fun validate(schedule: WeeklySchedule) {
        DayOfWeek.entries.forEach { day ->
            schedule.slotsFor(day).forEach { validateSlot(day, it) }
        }
    }

    private fun validateSlot(day: DayOfWeek, slot: TimeSlot) {
        val start = parseTime(day, "start", slot.start)
        val end = parseTime(day, "end", slot.end)

        if (!end.isAfter(start)) {
            throw InvalidRequestException(
                "Schedule slot for ${day.name.lowercase()} must end after it starts"
            )
        }
    }

    private fun parseTime(day: DayOfWeek, field: String, value: String?): LocalTime =
        value?.takeIf { it.isNotBlank() }
            ?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            ?: throw InvalidRequestException(
                "Schedule slot for ${day.name.lowercase()} has a missing or invalid $field time"
            )
}
