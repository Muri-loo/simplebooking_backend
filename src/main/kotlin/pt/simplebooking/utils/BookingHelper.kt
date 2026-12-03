package pt.simplebooking.utils

import pt.simplebooking.config.Firestore
import pt.simplebooking.models.bo.AvailabilityException
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.bo.TimeSlot
import pt.simplebooking.models.dto.response.AvailableSlotResponse
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object BookingHelper {
    fun buildSlotsForTheDay(
        date: LocalDate,
        zoneId: ZoneId,
        resourceWorkingHours: List<TimeSlot>,
        resourceAvailableExceptions: List<AvailabilityException> = emptyList(),
        resourceBookings: List<Booking> = emptyList(),
        serviceDuration: Int,
    ): List<AvailableSlotResponse> {
        require(serviceDuration > 0) { "Service duration must be positive" }

        return resourceWorkingHours.flatMap { hours ->
            val start = LocalTime.parse(requireNotNull(hours.start))
            val end = LocalTime.parse(requireNotNull(hours.end))
            val firstStartMinute = start.hour * MINUTES_PER_HOUR + start.minute
            val lastStartMinute =
                end.hour * MINUTES_PER_HOUR + end.minute - serviceDuration

            buildList {
                var minute = firstStartMinute
                while (minute <= lastStartMinute) {
                    val candidate = LocalTime.of(
                        minute / MINUTES_PER_HOUR,
                        minute % MINUTES_PER_HOUR
                    )
                    val startAt = date.atTime(candidate).atZone(zoneId).toInstant()
                    val endAt = startAt.plusSeconds(
                        serviceDuration.toLong() * SECONDS_PER_MINUTE
                    )

                    val overlapsException = resourceAvailableExceptions.any {
                        it.overlaps(startAt, endAt)
                    }
                    val overlapsBooking = resourceBookings.any { booking ->
                        val bookingStart = booking.startAt
                        val bookingEnd = booking.endAt
                        booking.deletedAt == null &&
                                bookingStart != null &&
                                bookingEnd != null &&
                                bookingStart.isBefore(endAt) &&
                                bookingEnd.isAfter(startAt)
                    }

                    add(
                        AvailableSlotResponse(
                            startAt = startAt,
                            label = candidate.format(timeFormat),
                            available = !overlapsException && !overlapsBooking
                        )
                    )
                    minute += Firestore.Limits.CALENDAR_SLOT_MINUTES
                }
            }
        }
    }

    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")
    private const val MINUTES_PER_HOUR = 60
    private const val SECONDS_PER_MINUTE = 60L
}