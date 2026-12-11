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
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.models.bo.BusinessShop
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.bo.TimeSlot
import pt.simplebooking.models.bo.WeeklySchedule
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.repository.AvailabilityExceptionRepository
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.BookingRepository
import pt.simplebooking.repository.BusinessClosureRepository
import pt.simplebooking.repository.BusinessRepository
import pt.simplebooking.repository.CreateBookingResult
import pt.simplebooking.repository.ServiceCatalogRepository
import java.time.Instant
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

@Suppress("LargeClass")
class BookingServiceTest {

    private val bookableResourceRepository = mockk<BookableResourceRepository>()
    private val serviceCatalogRepository = mockk<ServiceCatalogRepository>()
    private val bookingRepository = mockk<BookingRepository>()
    private val availabilityExceptionRepository = mockk<AvailabilityExceptionRepository>()
    private val businessRepository = mockk<BusinessRepository>()
    private val businessClosureRepository = mockk<BusinessClosureRepository>()
    private val firebaseTokenService = mockk<FirebaseTokenService>()
    private val decodedToken = mockk<FirebaseToken>()

    @Test
    fun shouldBuildAvailableSlotsForAResourceAndDate() {
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID,
                active = true,
                schedule = WeeklySchedule(
                    friday = listOf(TimeSlot(start = "09:00", end = "10:00"))
                )
            )
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(ServiceItem(id = SERVICE_ID, durationMinutes = 30))
        every { businessRepository.findById(BUSINESS_ID) } returns
            BusinessShop(id = BUSINESS_ID)
        every {
            businessClosureRepository.findByBusinessIdAndDate(
                BUSINESS_ID,
                LocalDate.parse("2027-01-01")
            )
        } returns emptyList()
        every {
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        } returns emptyList()
        every {
            bookingRepository.findOverlappingBookings(any(), any(), any())
        } returns emptyList()

        val response = service.getAvailableSlotsForResourceOnDate(
            resourceId = RESOURCE_ID,
            serviceId = SERVICE_ID,
            date = LocalDate.parse("2027-01-01")
        )

        assertEquals(LocalDate.parse("2027-01-01"), response.date)
        assertEquals(listOf("09:00", "09:15", "09:30"), response.slots.map { it.label })
        assertEquals(listOf(true, true, true), response.slots.map { it.available })
    }

    @Test
    fun shouldRejectAvailabilityWhenBusinessIsClosedOnWeekday() {
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(id = RESOURCE_ID, businessId = BUSINESS_ID, active = false)
        assertFailsWith<BusinessResourceNotFoundException> {
            service.getAvailableSlotsForResourceOnDate(
                RESOURCE_ID,
                SERVICE_ID,
                LocalDate.parse("2027-01-01")
            )
        }

        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID,
                active = true,
                schedule = WeeklySchedule(
                    friday = listOf(TimeSlot(start = "09:00", end = "10:00"))
                )
            )
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(ServiceItem(id = SERVICE_ID, durationMinutes = 30))
        every { businessRepository.findById(BUSINESS_ID) } returns
            BusinessShop(id = BUSINESS_ID, closedDays = listOf(FRIDAY))
        every {
            businessClosureRepository.findByBusinessIdAndDate(
                BUSINESS_ID,
                LocalDate.parse("2027-01-01")
            )
        } returns emptyList()

        val response = service.getAvailableSlotsForResourceOnDate(
            resourceId = RESOURCE_ID,
            serviceId = SERVICE_ID,
            date = LocalDate.parse("2027-01-01")
        )

        assertEquals(emptyList(), response.slots)
        verify(exactly = 0) { bookingRepository.findOverlappingBookings(any(), any(), any()) }
        verify(exactly = 0) {
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        }
    }

    @Test
    fun shouldRejectAvailabilityDuringBusinessClosureDateRange() {
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID,
                active = true,
                schedule = WeeklySchedule(
                    friday = listOf(TimeSlot(start = "09:00", end = "10:00"))
                )
            )
        every { businessRepository.findById(BUSINESS_ID) } returns
            BusinessShop(id = BUSINESS_ID)
        every {
            businessClosureRepository.findByBusinessIdAndDate(
                BUSINESS_ID,
                LocalDate.parse("2027-01-01")
            )
        } returns listOf(
            BusinessClosure(
                businessId = BUSINESS_ID,
                startDate = LocalDate.parse("2026-12-31"),
                endDate = LocalDate.parse("2027-01-02")
            )
        )

        val response = service.getAvailableSlotsForResourceOnDate(
            resourceId = RESOURCE_ID,
            serviceId = SERVICE_ID,
            date = LocalDate.parse("2027-01-01")
        )

        assertEquals(emptyList(), response.slots)
        verify(exactly = 0) { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) }
        verify(exactly = 0) { bookingRepository.findOverlappingBookings(any(), any(), any()) }
        verify(exactly = 0) {
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        }
    }

    @Test
    fun shouldNotTreatOpenBusinessDateAsClosed() {
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID,
                active = true,
                schedule = WeeklySchedule(
                    friday = listOf(TimeSlot(start = "09:00", end = "10:00"))
                )
            )
        every { businessRepository.findById(BUSINESS_ID) } returns
            BusinessShop(id = BUSINESS_ID)
        every {
            businessClosureRepository.findByBusinessIdAndDate(
                BUSINESS_ID,
                LocalDate.parse("2027-01-01")
            )
        } returns emptyList()
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(ServiceItem(id = SERVICE_ID, durationMinutes = 30))
        every {
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        } returns emptyList()
        every {
            bookingRepository.findOverlappingBookings(any(), any(), any())
        } returns emptyList()

        val response = service.getAvailableSlotsForResourceOnDate(
            resourceId = RESOURCE_ID,
            serviceId = SERVICE_ID,
            date = LocalDate.parse("2027-01-01")
        )

        assertEquals(listOf("09:00", "09:15", "09:30"), response.slots.map { it.label })
    }

    @Test
    fun shouldReturnNoSlotsWhenResourceDoesNotWorkThatDay() {
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID,
                active = true,
                schedule = WeeklySchedule()
            )
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(ServiceItem(id = SERVICE_ID, durationMinutes = 30))
        every { businessRepository.findById(BUSINESS_ID) } returns
            BusinessShop(id = BUSINESS_ID)
        every {
            businessClosureRepository.findByBusinessIdAndDate(
                BUSINESS_ID,
                LocalDate.parse("2027-01-01")
            )
        } returns emptyList()
        every {
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        } returns emptyList()
        every {
            bookingRepository.findOverlappingBookings(any(), any(), any())
        } returns emptyList()

        val response = service.getAvailableSlotsForResourceOnDate(
            resourceId = RESOURCE_ID,
            serviceId = SERVICE_ID,
            date = LocalDate.parse("2027-01-01")
        )

        assertEquals(emptyList(), response.slots)
    }

    private val service = BookingService(
        firebaseTokenService = firebaseTokenService,
        bookableResourceRepository = bookableResourceRepository,
        serviceCatalogRepository = serviceCatalogRepository,
        bookingRepository = bookingRepository,
        availabilityExceptionRepository = availabilityExceptionRepository,
        businessRepository = businessRepository,
        businessClosureRepository = businessClosureRepository,
        timeZone = TIME_ZONE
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
        assertEquals(RESOURCE_EMAIL, created.captured.resourceEmail)
    }

    @Test
    fun shouldCheckTheSlotDerivedFromTheServiceDuration() {
        stubHappyPath()

        service.createBookingAdmin(adminRequest(), decodedToken)

        val start = slot<Instant>()
        val end = slot<Instant>()
        verify(exactly = 1) {
            availabilityExceptionRepository.findOverlappingExceptions(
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
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns null

        assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldRejectResourceFromAnotherBusiness() {
        stubAdminToken()
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns null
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
            resource(active = false)
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(ServiceItem(id = SERVICE_ID, durationMinutes = 30))
        assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingAdmin(adminRequest(), decodedToken)
        }

        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns null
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
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        } returns listOf(
            AvailabilityException(
                id = "exception-1",
                resourceId = RESOURCE_ID,
                reason = "Holiday"
            )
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
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        } returns emptyList()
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
    fun shouldDeleteBookingForTheAdminBusiness() {
        stubAdminToken()
        every { bookingRepository.findById(BOOKING_ID) } returns
            Booking(id = BOOKING_ID, businessId = BUSINESS_ID)
        every { bookingRepository.delete(BOOKING_ID) } just runs

        service.deleteBooking(BOOKING_ID, decodedToken)

        verify(exactly = 1) { bookingRepository.delete(BOOKING_ID) }
    }

    @Test
    fun shouldRejectDeletionOfAnUnknownBooking() {
        stubAdminToken()
        every { bookingRepository.findById(BOOKING_ID) } returns null

        val ex = assertFailsWith<BusinessResourceNotFoundException> {
            service.deleteBooking(BOOKING_ID, decodedToken)
        }

        assertEquals("Booking $BOOKING_ID was not found", ex.message)
        verify(exactly = 0) { bookingRepository.delete(any()) }
    }

    @Test
    fun shouldRejectDeletionOfABookingFromAnotherBusiness() {
        stubAdminToken()
        every { bookingRepository.findById(BOOKING_ID) } returns
            Booking(id = BOOKING_ID, businessId = "other-business")
        every {
            firebaseTokenService.verifyBusinessOwnership(decodedToken, "other-business")
        } throws BusinessAccessDeniedException("User does not own this business")

        assertFailsWith<BusinessAccessDeniedException> {
            service.deleteBooking(BOOKING_ID, decodedToken)
        }
        verify(exactly = 0) { bookingRepository.delete(any()) }
    }

    @Test
    fun shouldRejectDeletionWithoutAdminClaim() {
        every { decodedToken.uid } returns UID
        every { firebaseTokenService.verifyAdminRole(decodedToken) } throws
            BusinessAccessDeniedException("User does not have admin privileges")

        assertFailsWith<BusinessAccessDeniedException> {
            service.deleteBooking(BOOKING_ID, decodedToken)
        }
        verify(exactly = 0) { bookingRepository.findById(any()) }
        verify(exactly = 0) { bookingRepository.delete(any()) }
    }

    @Test
    fun shouldCreateCustomerBookingWhenTheSlotIsBookable() {
        stubCustomerHappyPath()

        val response = service.createBookingUser(createRequest())

        assertEquals(BOOKING_ID, response.bookingId)
        assertEquals("CONFIRMED", response.status)

        val created = slot<Booking>()
        verify(exactly = 1) { bookingRepository.create(capture(created)) }
        assertEquals(BookingOrigin.CUSTOMER, created.captured.origin)
        assertEquals("Jane Doe", created.captured.customerName)
        assertEquals("jane@example.com", created.captured.customerEmail)
        assertEquals("+351900000000", created.captured.customerPhone)
        assertEquals(FUTURE_START, created.captured.startAt)
        assertEquals(30, created.captured.durationMinutes)
        assertEquals(RESOURCE_EMAIL, created.captured.resourceEmail)
    }

    @Test
    fun shouldRejectCustomerBookingOutsideProfessionalWorkingHours() {
        stubCustomerHappyPath(
            schedule = WeeklySchedule(friday = listOf(TimeSlot("18:00", "20:00")))
        )

        assertCustomerRejected(REASON_OUTSIDE_WORKING_HOURS)
    }

    @Test
    fun shouldRejectCustomerBookingOutsideTheIntervalCoveredByTheSchedule() {
        stubCustomerHappyPath(
            schedule = WeeklySchedule(
                friday = listOf(
                    TimeSlot("09:00", "10:00"),
                    TimeSlot("10:30", "12:00")
                )
            )
        )

        assertCustomerRejected(REASON_OUTSIDE_WORKING_HOURS)
    }

    @Test
    fun shouldRejectCustomerBookingOnADayTheProfessionalDoesNotWork() {
        stubCustomerHappyPath(
            schedule = WeeklySchedule(saturday = listOf(TimeSlot("09:00", "12:00")))
        )

        assertCustomerRejected(REASON_NOT_WORKING_DAY)
    }

    @Test
    fun shouldRejectCustomerBookingOnABusinessClosedDay() {
        stubCustomerHappyPath()
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(id = RESOURCE_ID, businessId = BUSINESS_ID, active = false)
        assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingUser(createRequest())
        }

        stubCustomerHappyPath(
            business = BusinessShop(id = BUSINESS_ID, closedDays = listOf(FRIDAY))
        )

        assertCustomerRejected("Business $BUSINESS_ID is closed")
    }

    @Test
    fun shouldRejectCustomerBookingDuringABusinessClosure() {
        stubCustomerHappyPath(
            closures = listOf(
                BusinessClosure(
                    id = "closure-1",
                    businessId = BUSINESS_ID,
                    startDate = LocalDate.parse("2026-12-28"),
                    endDate = LocalDate.parse("2027-01-02")
                )
            )
        )

        assertCustomerRejected("Business $BUSINESS_ID is closed")
    }

    @Test
    fun shouldRejectCustomerBookingWhenTheBusinessDoesNotExist() {
        stubCustomerHappyPath(business = null)

        val ex = assertFailsWith<BusinessResourceNotFoundException> {
            service.createBookingUser(createRequest())
        }

        assertEquals("Business $BUSINESS_ID was not found", ex.message)
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    @Test
    fun shouldAllowAdminBookingOnBusinessClosedWeekday() {
        stubHappyPath()
        every { businessRepository.findById(BUSINESS_ID) } returns
            BusinessShop(id = BUSINESS_ID, closedDays = listOf(FRIDAY))

        val response = service.createBookingAdmin(adminRequest(), decodedToken)

        assertEquals(BOOKING_ID, response.bookingId)
        verify(exactly = 1) { bookingRepository.create(any()) }
        verify(exactly = 1) { businessRepository.findById(BUSINESS_ID) }
        verify(exactly = 0) {
            businessClosureRepository.findByBusinessIdAndDate(BUSINESS_ID, any())
        }
    }

    @Test
    fun shouldAllowAdminBookingDuringBusinessClosureDateRange() {
        stubHappyPath()
        every {
            businessClosureRepository.findByBusinessIdAndDate(BUSINESS_ID, any())
        } returns listOf(
            BusinessClosure(
                businessId = BUSINESS_ID,
                startDate = LocalDate.parse("2026-12-28"),
                endDate = LocalDate.parse("2027-01-02")
            )
        )

        val response = service.createBookingAdmin(adminRequest(), decodedToken)

        assertEquals(BOOKING_ID, response.bookingId)
        verify(exactly = 1) { bookingRepository.create(any()) }
        verify(exactly = 1) { businessRepository.findById(BUSINESS_ID) }
        verify(exactly = 0) {
            businessClosureRepository.findByBusinessIdAndDate(BUSINESS_ID, any())
        }
    }

    private fun assertCustomerRejected(reason: String) {
        val ex = assertFailsWith<ResourceUnavailableException> {
            service.createBookingUser(createRequest())
        }

        assertEquals(true, ex.message?.endsWith(reason))
        verify(exactly = 0) { bookingRepository.create(any()) }
    }

    private fun stubCustomerHappyPath(
        schedule: WeeklySchedule = WeeklySchedule(
            friday = listOf(TimeSlot("09:00", "12:00"))
        ),
        business: BusinessShop? = BusinessShop(id = BUSINESS_ID),
        closures: List<BusinessClosure> = emptyList()
    ) {
        every { bookableResourceRepository.findById(RESOURCE_ID) } returns
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID,
                emailResource = RESOURCE_EMAIL,
                active = true,
                schedule = schedule
            )
        every { serviceCatalogRepository.findByBusinessId(BUSINESS_ID) } returns
            listOf(
                ServiceItem(
                    id = SERVICE_ID,
                    name = "Haircut",
                    durationMinutes = 30,
                    price = 20
                )
            )
        every { businessRepository.findById(BUSINESS_ID) } returns business
        every {
            businessClosureRepository.findByBusinessIdAndDate(
                BUSINESS_ID,
                any()
            )
        } returns closures
        every {
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        } returns emptyList()
        every { bookingRepository.create(any()) } returns
            CreateBookingResult.Created(BOOKING_ID)
    }

    private fun stubHappyPath() {
        stubResourceAndService()
        every {
            availabilityExceptionRepository.findOverlappingExceptions(any(), any(), any())
        } returns emptyList()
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
        every { businessRepository.findById(BUSINESS_ID) } returns
            BusinessShop(id = BUSINESS_ID)
        every {
            businessClosureRepository.findByBusinessIdAndDate(
                BUSINESS_ID,
                any()
            )
        } returns emptyList()
    }

    private fun resource(
        businessId: String = BUSINESS_ID,
        deletedAt: Instant? = null,
        active: Boolean? = true
    ) = BookableResource(
        id = RESOURCE_ID,
        businessId = businessId,
        emailResource = RESOURCE_EMAIL,
        active = active,
        deletedAt = deletedAt
    )

    private fun createRequest(
        startAt: Instant = FUTURE_START
    ) = CreateBookingRequest(
        businessId = BUSINESS_ID,
        resourceId = RESOURCE_ID,
        serviceId = SERVICE_ID,
        customerName = "Jane Doe",
        customerEmail = "jane@example.com",
        customerPhone = "+351900000000",
        startAt = startAt,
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
        const val RESOURCE_EMAIL = "professional@example.com"
        const val SERVICE_ID = "service-1"
        const val BOOKING_ID = "booking-1"
        const val TURNSTILE_TOKEN = "turnstile-token"
        const val UID = "firebase-uid"
        const val TIME_ZONE = "Europe/Lisbon"
        const val FRIDAY = 5

        const val REASON_NOT_WORKING_DAY = "does not work on FRIDAY"
        const val REASON_OUTSIDE_WORKING_HOURS = "outside professional working hours"

        val FUTURE_START: Instant = Instant.parse("2027-01-01T10:00:00Z")
    }
}
