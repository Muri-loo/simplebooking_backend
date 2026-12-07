package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.mapstruct.factory.Mappers
import pt.simplebooking.mapper.dto.CalendarBookingResponseMapper
import pt.simplebooking.mapper.dto.CalendarExceptionResponseMapper
import pt.simplebooking.models.bo.AvailabilityException
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.dto.response.CalendarBookingResponse
import pt.simplebooking.models.dto.response.CalendarExceptionResponse
import pt.simplebooking.models.dto.response.CalendarSlotsResponse
import pt.simplebooking.repository.AvailabilityExceptionRepository
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.BookingRepository
import pt.simplebooking.repository.ServiceCatalogRepository
import java.time.Instant
import java.time.LocalDate

class CalendarServiceTest {
    private val firebaseTokenService = mockk<FirebaseTokenService>(relaxed = true)
    private val resourceRepository = mockk<BookableResourceRepository>()
    private val bookingRepository = mockk<BookingRepository>()
    private val exceptionRepository = mockk<AvailabilityExceptionRepository>()
    private val serviceCatalogRepository = mockk<ServiceCatalogRepository>()
    private val decodedToken = mockk<FirebaseToken>()
    private val calendarService = CalendarService(
        firebaseTokenService = firebaseTokenService,
        bookableResourceRepository = resourceRepository,
        bookingRepository = bookingRepository,
        serviceCatalogRepository = serviceCatalogRepository,
        availabilityExceptionRepository = exceptionRepository,
        calendarBookingResponseMapper =
            Mappers.getMapper(CalendarBookingResponseMapper::class.java),
        calendarExceptionResponseMapper =
            Mappers.getMapper(CalendarExceptionResponseMapper::class.java),
        timeZone = "Europe/Lisbon"
    )

    @Test
    @Suppress("LongMethod")
    fun shouldReturnCalendarEntriesForEveryActiveResourceOnTheBusinessDate() {
        val date = LocalDate.parse("2026-12-04")
        val dayStart = Instant.parse("2026-12-04T00:00:00Z")
        val dayEnd = Instant.parse("2026-12-05T00:00:00Z")
        val resource = BookableResource(id = RESOURCE_ID, name = "Murilo Oliveira")
        every { resourceRepository.findByBusinessId(BUSINESS_ID) } returns listOf(resource)
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns listOf(
            ServiceItem(id = SERVICE_ID, name = "Prestação Serviço B", color = SERVICE_COLOR)
        )
        every {
            bookingRepository.findOverlappingBookings(RESOURCE_ID, dayStart, dayEnd)
        } returns listOf(
            Booking(
                id = BOOKING_ID,
                serviceId = SERVICE_ID,
                recurringSeriesId = RECURRING_SERIES_ID,
                customerName = "Murilo",
                customerEmail = "murilo@example.com",
                customerPhone = "919260780",
                serviceName = "Prestação Serviço B",
                startAt = Instant.parse("2026-12-04T09:00:00Z"),
                durationMinutes = 45,
                listPrice = 12,
                discount = 0
            )
        )
        every {
            exceptionRepository.findOverlappingExceptions(RESOURCE_ID, dayStart, dayEnd)
        } returns listOf(
            AvailabilityException(
                id = EXCEPTION_ID,
                startAt = Instant.parse("2026-12-04T12:00:00Z"),
                endAt = Instant.parse("2026-12-04T13:00:00Z"),
                reason = "Break"
            )
        )

        val result = calendarService.getCalendarForBusinessOnDate(
            businessId = BUSINESS_ID,
            date = date,
            decodedToken = decodedToken
        )

        assertEquals(
            CalendarSlotsResponse(
                date = date,
                bookings = listOf(
                    CalendarBookingResponse(
                        id = BOOKING_ID,
                        resourceId = RESOURCE_ID,
                        customerName = "Murilo",
                        resourceName = "Murilo Oliveira",
                        serviceName = "Prestação Serviço B",
                        startAt = Instant.parse("2026-12-04T09:00:00Z"),
                        endAt = Instant.parse("2026-12-04T09:45:00Z"),
                        customerPhone = "919260780",
                        customerEmail = "murilo@example.com",
                        listPrice = 12,
                        discount = 0,
                        durationMinutes = 45,
                        serviceColor = SERVICE_COLOR,
                        recurringSeriesId = RECURRING_SERIES_ID
                    )
                ),
                exceptions = listOf(
                    CalendarExceptionResponse(
                        id = EXCEPTION_ID,
                        resourceId = RESOURCE_ID,
                        startAt = Instant.parse("2026-12-04T12:00:00Z"),
                        endAt = Instant.parse("2026-12-04T13:00:00Z"),
                        reason = "Break",
                        resourceName = "Murilo Oliveira"
                    )
                )
            ),
            result
        )
        verify(exactly = 1) { firebaseTokenService.verifyAdminRole(decodedToken) }
        verify(exactly = 1) {
            firebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID)
        }
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val BOOKING_ID = "booking-1"
        const val EXCEPTION_ID = "exception-1"
        const val SERVICE_ID = "service-1"
        const val SERVICE_COLOR = "#ff0000"
        const val RECURRING_SERIES_ID = "series-1"
    }
}
