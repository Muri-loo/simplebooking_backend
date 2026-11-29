package pt.simplebooking.service

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Test
import pt.simplebooking.error.AuthenticationFailedException
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.repository.BookableResourceRepository
import java.time.Instant
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BookingServiceTest {

    private val bookableResourceRepository = mockk<BookableResourceRepository>()
    private val turnstileService = mockk<TurnstileService>()
    private val service = BookingService(bookableResourceRepository, turnstileService)

    @Test
    fun shouldVerifyTurnstileForUserBookings() {
        every { turnstileService.verify(TURNSTILE_TOKEN) } just runs

        service.createBookingUser(createRequest())

        verify(exactly = 1) { turnstileService.verify(TURNSTILE_TOKEN) }
    }

    @Test
    fun shouldStopWhenTurnstileRejectsTheToken() {
        every { turnstileService.verify(TURNSTILE_TOKEN) } throws
            AuthenticationFailedException("Turnstile verification failed")

        val ex = assertFailsWith<AuthenticationFailedException> {
            service.createBookingUser(createRequest())
        }

        assertEquals("Turnstile verification failed", ex.message)
    }

    @Test
    fun shouldNotVerifyTurnstileForAdminBookings() {
        service.createBookingAdmin(adminRequest())

        verify(exactly = 0) { turnstileService.verify(any()) }
    }

    private fun createRequest() = CreateBookingRequest(
        businessId = "business-1",
        resourceId = "resource-1",
        serviceId = "service-1",
        customerName = "Jane Doe",
        customerEmail = "jane@example.com",
        customerPhone = "+351900000000",
        startAt = Instant.parse("2026-01-01T10:00:00Z"),
        turnstileToken = TURNSTILE_TOKEN
    )

    private fun adminRequest() = AdminCreateBookingRequest(
        businessId = "business-1",
        resourceId = "resource-1",
        serviceId = "service-1",
        customerName = "Jane Doe",
        startAt = Instant.parse("2026-01-01T10:00:00Z"),
        isAdminBooking = true
    )

    private companion object {
        const val TURNSTILE_TOKEN = "turnstile-token"
    }
}
