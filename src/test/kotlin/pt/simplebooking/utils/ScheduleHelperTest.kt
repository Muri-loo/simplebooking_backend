package pt.simplebooking.utils

import org.junit.jupiter.api.Test
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.bo.TimeSlot
import pt.simplebooking.models.bo.WeeklySchedule
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ScheduleHelperTest {

    @Test
    fun shouldAcceptValidSchedule() {
        ScheduleHelper.validate(
            WeeklySchedule(
                monday = listOf(TimeSlot(start = "09:00", end = "12:00")),
                sunday = listOf(TimeSlot(start = "10:00", end = "18:00"))
            )
        )
    }

    @Test
    fun shouldAcceptScheduleWithoutSlots() {
        ScheduleHelper.validate(WeeklySchedule())
    }

    @Test
    fun shouldRejectEmptySlot() {
        val exception = assertFailsWith<InvalidRequestException> {
            ScheduleHelper.validate(
                WeeklySchedule(monday = listOf(TimeSlot()))
            )
        }

        assertEquals(
            "Schedule slot for monday has a missing or invalid start time",
            exception.message
        )
    }

    @Test
    fun shouldRejectSlotWithMissingEnd() {
        assertFailsWith<InvalidRequestException> {
            ScheduleHelper.validate(
                WeeklySchedule(tuesday = listOf(TimeSlot(start = "09:00")))
            )
        }
    }

    @Test
    fun shouldRejectSlotWithInvalidTime() {
        assertFailsWith<InvalidRequestException> {
            ScheduleHelper.validate(
                WeeklySchedule(
                    wednesday = listOf(TimeSlot(start = "9am", end = "17:00"))
                )
            )
        }
    }

    @Test
    fun shouldRejectSlotThatEndsBeforeItStarts() {
        assertFailsWith<InvalidRequestException> {
            ScheduleHelper.validate(
                WeeklySchedule(
                    thursday = listOf(TimeSlot(start = "17:00", end = "09:00"))
                )
            )
        }
    }

    @Test
    fun shouldRejectSlotWithEqualStartAndEnd() {
        assertFailsWith<InvalidRequestException> {
            ScheduleHelper.validate(
                WeeklySchedule(
                    friday = listOf(TimeSlot(start = "09:00", end = "09:00"))
                )
            )
        }
    }
}
