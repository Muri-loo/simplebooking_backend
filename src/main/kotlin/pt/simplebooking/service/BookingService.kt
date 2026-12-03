package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import pt.simplebooking.config.AppLogger
import pt.simplebooking.config.Firestore
import pt.simplebooking.error.BookingConflictException
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.error.ResourceUnavailableException
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.bo.BookingOrigin
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.models.bo.BusinessShop
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.models.dto.response.AvailableSlotsResponse
import pt.simplebooking.models.dto.response.CreateBookingResponse
import pt.simplebooking.repository.AvailabilityExceptionRepository
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.BookingRepository
import pt.simplebooking.repository.BusinessClosureRepository
import pt.simplebooking.repository.BusinessRepository
import pt.simplebooking.repository.CreateBookingResult
import pt.simplebooking.repository.ServiceCatalogRepository
import pt.simplebooking.utils.BookingHelper
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@Service
@Suppress("LongParameterList", "TooManyFunctions")
class BookingService(
    private val firebaseTokenService: FirebaseTokenService,
    private val bookableResourceRepository: BookableResourceRepository,
    private val serviceCatalogRepository: ServiceCatalogRepository,
    private val bookingRepository: BookingRepository,
    private val availabilityExceptionRepository: AvailabilityExceptionRepository,
    private val businessRepository: BusinessRepository,
    private val businessClosureRepository: BusinessClosureRepository,
    @Value($$"${app.business.time-zone:Europe/Lisbon}") private val timeZone: String,
) {
    private val logger = AppLogger.getLogger(BookingService::class.java)

    private val zoneId: ZoneId
        get() = ZoneId.of(timeZone)

    fun getAvailableSlotsForResourceOnDate(
        resourceId: String,
        serviceId: String,
        date: LocalDate
    ): AvailableSlotsResponse {
        val resource = bookableResourceRepository.findById(resourceId)
            ?: throw BusinessResourceNotFoundException("Resource $resourceId not found")
        if (resource.active?.not() ?: false) {
            throw BusinessResourceNotFoundException("Resource $resourceId not found")
        }

        val businessId = resource.businessId
            ?: throw BusinessResourceNotFoundException(
                "Business ID not found for resource $resourceId"
            )

        val service = serviceCatalogRepository.findByBusinessId(businessId)
            ?.firstOrNull { it.id == serviceId }
            ?: throw BusinessResourceNotFoundException(
                "Service $serviceId not found for business $businessId"
            )

        val durationMinutes = service.durationMinutes
            ?.takeIf { it > 0 }
            ?: throw InvalidRequestException("Service $serviceId has no valid duration")

        val resourceWorkingHours = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> resource.schedule.monday
            DayOfWeek.TUESDAY -> resource.schedule.tuesday
            DayOfWeek.WEDNESDAY -> resource.schedule.wednesday
            DayOfWeek.THURSDAY -> resource.schedule.thursday
            DayOfWeek.FRIDAY -> resource.schedule.friday
            DayOfWeek.SATURDAY -> resource.schedule.saturday
            DayOfWeek.SUNDAY -> resource.schedule.sunday
            else -> throw InvalidRequestException("Invalid date")
        }

        val dayStart = date.atStartOfDay(zoneId).toInstant()
        val dayEnd = date.plusDays(1).atStartOfDay(zoneId).toInstant()
        val resourceAvailabilityExceptions =
            availabilityExceptionRepository.findOverlappingExceptions(
                resourceId = resourceId,
                startAt = dayStart,
                endAt = dayEnd
            )
        val resourceBookings = bookingRepository.findOverlappingBookings(
            resourceId = resourceId,
            startAt = dayStart,
            endAt = dayEnd
        )

        val dailySlots = BookingHelper.buildSlotsForTheDay(
            date = date,
            zoneId = zoneId,
            resourceWorkingHours = resourceWorkingHours,
            resourceAvailableExceptions = resourceAvailabilityExceptions,
            resourceBookings = resourceBookings,
            serviceDuration = durationMinutes
        )

        return AvailableSlotsResponse(date = date, reason = null, slots = dailySlots)
    }

    fun createBookingUser(data: CreateBookingRequest): CreateBookingResponse = runBlocking {
        val startedAt = System.nanoTime()
        val slot = resolveCustomerSlot(data)
        val resolvedAt = System.nanoTime()

        val response = createBookingCore(
            slot = slot,
            customerName = data.customerName,
            customerPhone = data.customerPhone,
            customerEmail = data.customerEmail,
            origin = BookingOrigin.CUSTOMER
        )

        val finishedAt = System.nanoTime()
        logger.info(
            "createBooking stages: resolveSlot={} ms, core={} ms, total={} ms",
            millisBetween(startedAt, resolvedAt),
            millisBetween(resolvedAt, finishedAt),
            millisBetween(startedAt, finishedAt)
        )
        response
    }

    fun createBookingAdmin(
        data: AdminCreateBookingRequest,
        decodedToken: FirebaseToken
    ): CreateBookingResponse = runBlocking {
        firebaseTokenService.verifyAdminRole(decodedToken)

        val businessId = findBusinessId(decodedToken.uid)

        firebaseTokenService.verifyBusinessOwnership(
            decodedToken = decodedToken,
            businessId = businessId
        )

        val slot = coroutineScope {
            val resource = async(Dispatchers.IO) {
                bookableResourceRepository.findById(data.resourceId)
            }
            val services = async(Dispatchers.IO) {
                serviceCatalogRepository.findByBusinessId(businessId)
            }

            resolveSlot(
                businessId = businessId,
                resourceId = data.resourceId,
                serviceId = data.serviceId,
                startAt = data.startAt,
                resource = resource.await(),
                services = services.await()
            )
        }

        createBookingCore(
            slot = slot,
            customerName = data.customerName,
            customerPhone = data.customerPhone,
            customerEmail = null,
            origin = BookingOrigin.ADMIN
        )
    }

    /**
     * The four reads are independent, so they run concurrently. Because they
     * live in one [coroutineScope], a validation failure cancels the reads that
     * are still in flight instead of leaving them orphaned.
     */
    private suspend fun resolveCustomerSlot(data: CreateBookingRequest): BookingSlot =
        coroutineScope {
            val resource = async(Dispatchers.IO) {
                bookableResourceRepository.findById(data.resourceId)
            }
            val services = async(Dispatchers.IO) {
                serviceCatalogRepository.findByBusinessId(data.businessId)
            }
            val business = async(Dispatchers.IO) {
                businessRepository.findById(data.businessId)
            }
            val closures = async(Dispatchers.IO) {
                businessClosureRepository.findByBusinessId(data.businessId)
            }

            val slot = resolveSlot(
                businessId = data.businessId,
                resourceId = data.resourceId,
                serviceId = data.serviceId,
                startAt = data.startAt,
                resource = resource.await(),
                services = services.await()
            )

            requireWorkingWeekDay(slot)
            requireDuringProfessionalWorkingHours(slot)
            requireNonBusinessClosure(slot, business.await(), closures.await())

            slot
        }

    /**
     * Everything both entry points do after their own rules passed: the
     * availability exception check and the booking creation itself.
     */
    private fun createBookingCore(
        slot: BookingSlot,
        customerName: String?,
        customerPhone: String?,
        customerEmail: String?,
        origin: BookingOrigin
    ): CreateBookingResponse {
        val availabilityStartedAt = System.nanoTime()
        requireNoAvailabilityException(slot.resourceId, slot.startAt, slot.endAt)
        val availabilityFinishedAt = System.nanoTime()

        val now = Instant.now()
        val result = bookingRepository.create(
            Booking(
                businessId = slot.businessId,
                resourceId = slot.resourceId,
                serviceId = slot.serviceId,
                serviceName = slot.service.name,
                customerName = customerName,
                customerPhone = customerPhone,
                customerEmail = customerEmail,
                origin = origin,
                startAt = slot.startAt,
                durationMinutes = slot.durationMinutes,
                listPrice = slot.service.price,
                discount = 0,
                deletedAt = null,
                createdAt = now,
                updatedAt = now
            )
        )
        val transactionFinishedAt = System.nanoTime()

        logger.info(
            "booking core stages: availability={} ms, transaction={} ms",
            millisBetween(availabilityStartedAt, availabilityFinishedAt),
            millisBetween(availabilityFinishedAt, transactionFinishedAt)
        )

        val bookingId = when (result) {
            is CreateBookingResult.Created -> result.bookingId
            is CreateBookingResult.Conflict -> throw BookingConflictException(
                "Resource ${slot.resourceId} is already booked starting at " +
                        result.conflictingStartAt
            )
        }

        return CreateBookingResponse(
            bookingId = bookingId,
            status = BOOKING_CONFIRMED
        )
    }

    private fun millisBetween(from: Long, to: Long): Long =
        (to - from) / NANOS_PER_MILLISECOND

    private fun resolveSlot(
        businessId: String,
        resourceId: String,
        serviceId: String,
        startAt: Instant,
        resource: BookableResource?,
        services: List<ServiceItem>?
    ): BookingSlot {
        val resolvedResource = requireResource(businessId, resourceId, resource)
        val service = requireService(serviceId, services)
        val durationMinutes = service.durationMinutes

        if (durationMinutes == null || durationMinutes <= 0) {
            throw InvalidRequestException("Service $serviceId has no valid duration")
        }

        val slotMinutes = Firestore.Limits.CALENDAR_SLOT_MINUTES
        val slotSeconds = slotMinutes * SECONDS_PER_MINUTE

        if (startAt.nano != 0 || startAt.epochSecond % slotSeconds != 0L) {
            throw InvalidRequestException(
                "Invalid hour format: booking start must be a multiple of $slotMinutes minutes"
            )
        }

        val endAt = startAt.plusSeconds(durationMinutes.toLong() * SECONDS_PER_MINUTE)

        return BookingSlot(
            businessId = businessId,
            resource = resolvedResource,
            service = service,
            durationMinutes = durationMinutes,
            start = startAt.atZone(zoneId),
            end = endAt.atZone(zoneId)
        )
    }

    private fun requireWorkingWeekDay(slot: BookingSlot) {
        if (slot.resource.schedule.slotsFor(slot.dayOfWeek).isEmpty()) {
            throw ResourceUnavailableException(
                "Resource ${slot.resourceId} is unavailable for the requested slot: " +
                        "does not work on ${slot.dayOfWeek}"
            )
        }
    }

    private fun requireDuringProfessionalWorkingHours(slot: BookingSlot) {
        val insideWorkingHours = slot.resource.schedule.covers(
            dayOfWeek = slot.dayOfWeek,
            startMinute = slot.startMinute,
            endMinute = slot.endMinute
        )

        if (!insideWorkingHours) {
            throw ResourceUnavailableException(
                "Resource ${slot.resourceId} is unavailable for the requested slot: " +
                        REASON_OUTSIDE_WORKING_HOURS
            )
        }
    }

    private fun requireNonBusinessClosure(
        slot: BookingSlot,
        business: BusinessShop?,
        closures: List<BusinessClosure>
    ) {
        if (business == null || business.deletedAt != null) {
            throw BusinessResourceNotFoundException(
                "Business ${slot.businessId} was not found"
            )
        }

        val reason = when {
            business.isClosedOn(slot.date.dayOfWeek.value % DAYS_PER_WEEK) ->
                "closed on ${slot.date.dayOfWeek}"

            closures.any { it.covers(slot.date) } ->
                "closed by a business closure on ${slot.date}"

            else -> null
        }

        if (reason != null) {
            throw ResourceUnavailableException(
                "Business ${slot.businessId} is unavailable for the requested slot: $reason"
            )
        }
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
        val exception = availabilityExceptionRepository.findOverlappingExceptions(
            resourceId = resourceId,
            startAt = startAt,
            endAt = endAt
        ).firstOrNull()

        if (exception != null) {
            val reason = exception.reason?.let { ": $it" } ?: ""
            throw ResourceUnavailableException(
                "Resource $resourceId is unavailable for the requested slot$reason"
            )
        }
    }

    private fun requireResource(
        businessId: String,
        resourceId: String,
        resource: BookableResource?
    ): BookableResource {
        if (
            resource == null ||
            resource.businessId != businessId ||
            resource.deletedAt != null
        ) {
            throw BusinessResourceNotFoundException("Resource $resourceId was not found")
        }

        return resource
    }

    private fun requireService(serviceId: String, services: List<ServiceItem>?): ServiceItem {
        val service = services?.firstOrNull { it.id == serviceId }

        if (service == null) {
            throw BusinessResourceNotFoundException("Service $serviceId was not found")
        }

        return service
    }

    private data class BookingSlot(
        val businessId: String,
        val resource: BookableResource,
        val service: ServiceItem,
        val durationMinutes: Int,
        val start: ZonedDateTime,
        val end: ZonedDateTime
    ) {
        val resourceId: String
            get() = resource.id.orEmpty()

        val serviceId: String
            get() = service.id.orEmpty()

        val startAt: Instant
            get() = start.toInstant()

        val endAt: Instant
            get() = end.toInstant()

        val date: LocalDate
            get() = start.toLocalDate()

        val dayOfWeek: DayOfWeek
            get() = start.dayOfWeek

        val startMinute: Int
            get() = start.hour * MINUTES_PER_HOUR + start.minute

        val endMinute: Int
            get() = end.hour * MINUTES_PER_HOUR + end.minute
    }

    private companion object {
        const val SECONDS_PER_MINUTE = 60L
        const val MINUTES_PER_HOUR = 60
        const val DAYS_PER_WEEK = 7
        const val BOOKING_CONFIRMED = "CONFIRMED"
        const val NANOS_PER_MILLISECOND = 1_000_000L

        const val REASON_OUTSIDE_WORKING_HOURS = "outside professional working hours"
    }
}
