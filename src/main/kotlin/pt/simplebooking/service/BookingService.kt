package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import org.springframework.stereotype.Service
import pt.simplebooking.config.Firestore
import pt.simplebooking.error.BookingConflictException
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.error.ResourceUnavailableException
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.bo.BookingOrigin
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.models.dto.response.CreateBookingResponse
import pt.simplebooking.repository.AvailabilityExceptionRepository
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.BookingRepository
import pt.simplebooking.repository.CreateBookingResult
import pt.simplebooking.repository.ServiceCatalogRepository
import java.time.Instant

@Service
class BookingService(
    private val firebaseTokenService: FirebaseTokenService,
    private val bookableResourceRepository: BookableResourceRepository,
    private val serviceCatalogRepository: ServiceCatalogRepository,
    private val bookingRepository: BookingRepository,
    private val availabilityExceptionRepository: AvailabilityExceptionRepository,
) {
    @Suppress("UnusedParameter")
    fun createBookingUser(data: CreateBookingRequest): CreateBookingResponse {

        return CreateBookingResponse(
            bookingId = " TODO()",
            status = ""
        )
    }

    fun createBookingAdmin(
        data: AdminCreateBookingRequest,
        decodedToken: FirebaseToken
    ): CreateBookingResponse {

        firebaseTokenService.verifyAdminRole(decodedToken)

        val businessId = findBusinessId(decodedToken.uid)

        firebaseTokenService.verifyBusinessOwnership(
            decodedToken = decodedToken,
            businessId = businessId
        )

        requireResource(businessId, data.resourceId)
        val service = requireService(businessId, data.serviceId)
        val durationMinutes = requireDuration(data.serviceId, service)

        val startAt = data.startAt
        requireCalendarSlot(startAt)
        val endAt = startAt.plusSeconds(durationMinutes.toLong() * SECONDS_PER_MINUTE)

        requireNoAvailabilityException(data.resourceId, startAt, endAt)

        val now = Instant.now()
        val bookingId = when (
            val result = bookingRepository.create(
                Booking(
                    businessId = businessId,
                    resourceId = data.resourceId,
                    serviceId = data.serviceId,
                    serviceName = service.name,
                    customerName = data.customerName,
                    customerPhone = data.customerPhone,
                    origin = BookingOrigin.ADMIN,
                    startAt = startAt,
                    durationMinutes = durationMinutes,
                    listPrice = service.price,
                    discount = 0,
                    deletedAt = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        ) {
            is CreateBookingResult.Created -> result.bookingId
            is CreateBookingResult.Conflict -> throw BookingConflictException(
                "Resource ${data.resourceId} is already booked starting at " +
                    result.conflictingStartAt
            )
        }

        return CreateBookingResponse(
            bookingId = bookingId,
            status = BOOKING_CONFIRMED
        )
    }

    private fun findBusinessId(uid: String): String {
        val resource = bookableResourceRepository.findByUid(uid)
            ?: throw BusinessAccessDeniedException(
                "User is not bound to a business"
            )

        return resource.businessId
            ?: throw BusinessAccessDeniedException(
                "Business ID not found"
            )
    }

    private fun requireNoAvailabilityException(
        resourceId: String,
        startAt: Instant,
        endAt: Instant,
    ) {
        val exception = availabilityExceptionRepository.findConflictingException(
            resourceId = resourceId,
            startAt = startAt,
            endAt = endAt
        )

        if (exception != null) {
            val reason = exception.reason?.let { ": $it" } ?: ""
            throw ResourceUnavailableException(
                "Resource $resourceId is unavailable for the requested slot$reason"
            )
        }
    }

    private fun requireResource(businessId: String, resourceId: String) {
        val resource = bookableResourceRepository.findById(resourceId)

        if (
            resource == null ||
            resource.businessId != businessId ||
            resource.deletedAt != null
        ) {
            throw BusinessResourceNotFoundException("Resource $resourceId was not found")
        }
    }

    private fun requireService(businessId: String, serviceId: String): ServiceItem {
        val service = serviceCatalogRepository
            .findByBusinessId(businessId)
            ?.firstOrNull { it.id == serviceId }

        if (service == null) {
            throw BusinessResourceNotFoundException("Service $serviceId was not found")
        }

        return service
    }

    private fun requireDuration(serviceId: String, service: ServiceItem): Int {
        val durationMinutes = service.durationMinutes

        if (durationMinutes == null || durationMinutes <= 0) {
            throw InvalidRequestException("Service $serviceId has no valid duration")
        }

        return durationMinutes
    }

    private fun requireCalendarSlot(startAt: Instant) {
        val slotMinutes = Firestore.Limits.CALENDAR_SLOT_MINUTES
        val slotSeconds = slotMinutes * SECONDS_PER_MINUTE

        if (startAt.nano != 0 || startAt.epochSecond % slotSeconds != 0L) {
            throw InvalidRequestException(
                "Invalid hour format: booking start must be a multiple of $slotMinutes minutes"
            )
        }
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
        const val BOOKING_CONFIRMED = "CONFIRMED"
    }
}
