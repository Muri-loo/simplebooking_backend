package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.CalendarBookingResponseMapper
import pt.simplebooking.mapper.dto.CalendarExceptionResponseMapper
import pt.simplebooking.models.dto.response.CalendarSlotsResponse
import pt.simplebooking.repository.AvailabilityExceptionRepository
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.BookingRepository
import pt.simplebooking.repository.ServiceCatalogRepository
import java.time.LocalDate
import java.time.ZoneId

@Service
class CalendarService(
    private val firebaseTokenService: FirebaseTokenService,
    private val bookableResourceRepository: BookableResourceRepository,
    private val bookingRepository: BookingRepository,
    private val serviceCatalogRepository: ServiceCatalogRepository,
    private val availabilityExceptionRepository: AvailabilityExceptionRepository,
    private val calendarBookingResponseMapper: CalendarBookingResponseMapper,
    private val calendarExceptionResponseMapper: CalendarExceptionResponseMapper,
    @Value($$"${app.business.time-zone:Europe/Lisbon}") private val timeZone: String
) {
    fun getCalendarForBusinessOnDate(
        businessId: String,
        date: LocalDate,
        decodedToken: FirebaseToken
    ): CalendarSlotsResponse {
        if (businessId.isBlank()) {
            throw InvalidRequestException("Business ID must not be blank")
        }

        firebaseTokenService.verifyAdminRole(decodedToken)
        firebaseTokenService.verifyBusinessOwnership(decodedToken, businessId)

        val zoneId = ZoneId.of(timeZone)
        val dayStart = date.atStartOfDay(zoneId).toInstant()
        val dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant()
        val resources = bookableResourceRepository.findByBusinessId(businessId)
            .filter { it.deletedAt == null }
        val servicesById = serviceCatalogRepository.findByBusinessId(businessId)
            .orEmpty()
            .associateBy { it.id }

        val bookings = resources.flatMap { resource ->
            val resourceId = requireNotNull(resource.id) {
                "Bookable resource ID is missing"
            }
            bookingRepository.findOverlappingBookings(
                resourceId = resourceId,
                startAt = dayStart,
                endAt = dayEnd
            ).map { booking ->
                val serviceColor = booking.serviceId?.let { servicesById[it]?.color }
                calendarBookingResponseMapper.toDTO(booking, resource, serviceColor)
            }
        }
        val exceptions = resources.flatMap { resource ->
            val resourceId = requireNotNull(resource.id) {
                "Bookable resource ID is missing"
            }
            availabilityExceptionRepository.findOverlappingExceptions(
                resourceId = resourceId,
                startAt = dayStart,
                endAt = dayEnd
            ).map { exception ->
                calendarExceptionResponseMapper.toDTO(exception, resource)
            }
        }

        return CalendarSlotsResponse(
            date = date,
            bookings = bookings,
            exceptions = exceptions
        )
    }
}
