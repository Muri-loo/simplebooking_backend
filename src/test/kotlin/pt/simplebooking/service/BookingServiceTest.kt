package pt.simplebooking.service

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import com.google.firebase.auth.FirebaseToken
import org.junit.jupiter.api.Test
import pt.simplebooking.error.BookingConflictException
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.error.ResourceUnavailableException
import pt.simplebooking.models.bo.AvailabilityException
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.bo.BookingOrigin
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.repository.AvailabilityExceptionRepository
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.BookingRepository
import pt.simplebooking.repository.CreateBookingResult
import pt.simplebooking.repository.ServiceCatalogRepository
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BookingServiceTest {

    private val bookableResourceRepository = mockk<BookableResourceRepository>()
    private val serviceCatalogRepository = mockk<ServiceCatalogRepository>()
    private val bookingRepository = mockk<BookingRepository>()
    private val availabilityExceptionRepository = mockk<AvailabilityExceptionRepository>()
    private val firebaseTokenService = mockk<FirebaseTokenService>()
    private val decodedToken = mockk<FirebaseToken>()

    private val service = BookingService(
        firebaseTokenService = firebaseTokenService,
        bookableResourceRepository = bookableResourceRepository,
        serviceCatalogRepository = serviceCatalogRepository,
        bookingRepository = bookingRepository,
        availabilityExceptionRepository = availabilityExceptionRepository
    )

    @Test
    fun shouldCreateAdminBookingWithServiceDurationAndPrice() {
        stubHappyPath()

        val response = service.createBookingAdmin(adminRequest(), decodedToken)

        assertEquals(BOOKING_ID, response.bookingId)
        assertEquals("CONFIRMED", response.status)

        val created = slot<Booking>()
        verify(exactly = 1) { bookingRepository.create(capture(created)) }
        assertEquals(BUSINESS_ID, created.captured.businessId)
        assertEquals(RESOURCE_ID, created.captured.resourceId)
        assertEquals(SERVICE_ID, created.captured.serviceId)
        assertEquals("Haircut", created.captured.serviceName)
        assertEquals(FUTURE_START, created.captured.startAt)
        assertEquals(30, created.captured.durationMinutes)
        assertEquals(20, created.captured.listPrice)
        assertEquals(0, created.captured.discount)
        assertEquals(null, created.captured.deletedAt)
        assertEquals(BookingOrigin.ADMIN, created.captured.origin)
    }

    @Test
    fun shouldCheckTheSlotDerivedFromTheServiceDuration() {
        stubHappyPath()

        service.createBookingAdmin(adminRequest(), decodedToken)

        val start = slot<Instant>()
        val end = slot<Instant>()
        verify(exactly = 1) {
            availabilityExceptionRepository.findConflictingException(
                RESOURCE_ID,
                capture(start),
                capture(end)
            )
        }
        assertEquals(FUTURE_START, start.captured)
        assertEquals(FUTURE_START.plusSeconds(30 * 60), end.captured)
    }

    @Test
    fun shouldAllowAdminBookingInThePast() {
        stubHappyPath()

        val pastStart = Instant.parse("2020-01-01T10:00:00Z")
        val response = service.createBookingAdmin(adminRequest(startAt = pastStart), decodedToken)

        assertEquals(BOOKING_ID, response.bookingId)

        val created = slot<Booking>()
        verify(exactly = 1) { bookingRepository.create(capture(created)) }
        assertEquals(pastStart, created.captured.startAt)
    }

    @Test
    fun shouldRejectUnknownResource() {
        stubAdminToken()
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns null

        assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectResourceFromAnotherBusiness() {
        stubAdminToken()
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            resource(businessId = "other-business")

        assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectDeletedResource() {
        stubAdminToken()
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            resource(deletedAt = Instant.parse("2026-01-01T00:00:00Z"))

        assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectUnknownService() {
        stubAdminToken()
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns resource()
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns emptyList()

        assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectServiceWithoutDuration() {
        stubAdminToken()
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns resource()
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(ServiceItem(id = SERVICE_ID, name = "Haircut", durationMinutes = null))

        assertFailsWith<InvalidRequestException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectStartTimeOutsideCalendarFrame() {
        stubResourceAndService()

        val ex = assertFailsWith<InvalidRequestException> {
            service.createBookingAdmin(
                adminRequest(startAt = Instant.parse("2027-01-01T10:07:00Z")),
                decodedToken
            )
        }

        assertEquals(
            "Invalid hour format: booking start must be a multiple of 15 minutes",
            ex.message
        )
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectSlotCoveredByAvailabilityException() {
        stubResourceAndService()
        every {
            availabilityExceptionRepository.findConflictingException(any(), any(), any())
        } returns AvailabilityException(
            id = "exception-1",
            resourceId = RESOURCE_ID,
            reason = "Holiday"
        )

        val ex = assertFailsWith<ResourceUnavailableException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }

        assertEquals(
            "Resource $RESOURCE_ID is unavailable for the requested slot: Holiday",
            ex.message
        )
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectSlotWithConflictingBookingDetectedDuringCreation() {
        stubResourceAndService()
        every {
            availabilityExceptionRepository.findConflictingException(any(), any(), any())
        } returns null
        every { bookingRepository.create(any()) } returns
            CreateBookingResult.Conflict(FUTURE_START)

        val ex = assertFailsWith<BookingConflictException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }

        assertEquals(
            "Resource $RESOURCE_ID is already booked starting at $FUTURE_START",
            ex.message
        )
        verify(exactly = 1) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectAdminBookingWithoutAdminClaim() {
        every { decodedToken.uid } returns UID
        every { firebaseTokenService.verifyAdminRole(decodedToken) } throws
            BusinessAccessDeniedException("User does not have admin privileges")

        assertFailsWith<BusinessAccessDeniedException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectAdminBookingForAnotherBusiness() {
        stubAdminToken()
        every {
            firebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID)
        } throws BusinessAccessDeniedException("User does not own this business")

        assertFailsWith<BusinessAccessDeniedException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectAdminBookingWhenTheUserIsNotBoundToABusiness() {
        every { decodedToken.uid } returns UID
        every { firebaseTokenService.verifyAdminRole(decodedToken) } just runs
        every { bookableResourceRepository.findByUid(UID) } returns null

        val ex = assertFailsWith<BusinessAccessDeniedException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }

        assertEquals("User is not bound to a business", ex.message)
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    private fun stubHappyPath() {
        stubResourceAndService()
        every {
            availabilityExceptionRepository.findConflictingException(any(), any(), any())
        } returns null
        every { bookingRepository.create(any()) } returns
            CreateBookingResult.Created(BOOKING_ID)
    }

    private fun stubAdminToken() {
        every { decodedToken.uid } returns UID
        every { firebaseTokenService.verifyAdminRole(decodedToken) } just runs
        every { firebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID) } just runs
        every { bookableResourceRepository.findByUid(UID) } returns resource()
    }

    private fun stubResourceAndService() {
        stubAdminToken()
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns resource()
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(
                ServiceItem(
                    id = SERVICE_ID,
                    name = "Haircut",
                    durationMinutes = 30,
                    price = 20
                )
            )
    }

    private fun resource(
        businessId: String = BUSINESS_ID,
        deletedAt: Instant? = null
    ) = BookableResource(
        id = RESOURCE_ID,
        businessId = businessId,
        deletedAt = deletedAt
    )

    private fun createRequest() = CreateBookingRequest(
        businessId = BUSINESS_ID,
        resourceId = RESOURCE_ID,
        serviceId = SERVICE_ID,
        customerName = "Jane Doe",
        customerEmail = "jane@example.com",
        customerPhone = "+351900000000",
        startAt = FUTURE_START,
        turnstileToken = TURNSTILE_TOKEN
    )

    private fun adminRequest(
        startAt: Instant = FUTURE_START
    ) = AdminCreateBookingRequest(
        resourceId = RESOURCE_ID,
        serviceId = SERVICE_ID,
        startAt = startAt,
        customerName = "Jane Doe",
        customerPhone = null
    )

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val SERVICE_ID = "service-1"
        const val BOOKING_ID = "booking-1"
        const val TURNSTILE_TOKEN = "turnstile-token"
        const val UID = "firebase-uid"

        val FUTURE_START: Instant = Instant.parse("2027-01-01T10:00:00Z")
    }
}
