package pt.simplebooking.utils

import org.junit.jupiter.api.Test
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.bo.TimeSlot
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.test.assertEquals

class BookingHelperTest {

    @Test
    fun shouldGenerateSlotsAndMarkOverlappingBookingsUnavailable() {
        val date = LocalDate.parse("2026-12-10")
        val slots = BookingHelper.buildSlotsForTheDay(
            date = date,
            zoneId = ZoneOffset.UTC,
            resourceWorkingHours = listOf(TimeSlot(start = "09:00", end = "10:00")),
            resourceBookings = listOf(
                Booking(
                    startAt = Instant.parse("2026-12-10T09:00:00Z"),
                    durationMinutes = 30
                )
            ),
            serviceDuration = 30
        )

        assertEquals(
            listOf("09:00", "09:15", "09:30"),
            slots.map { it.label }
        )
        assertEquals(listOf(false, false, true), slots.map { it.available })
        assertEquals(
            Instant.parse("2026-12-10T09:00:00Z"),
            slots.first().startAt
        )
    }
}
