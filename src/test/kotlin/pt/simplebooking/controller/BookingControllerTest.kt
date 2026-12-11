package pt.simplebooking.controller

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseToken
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import pt.simplebooking.error.AuthenticationFailedException
import pt.simplebooking.error.BookingConflictException
import pt.simplebooking.error.GlobalExceptionHandler
import pt.simplebooking.models.dto.response.AvailableSlotResponse
import pt.simplebooking.models.dto.response.AvailableSlotsResponse
import pt.simplebooking.models.dto.response.CreateBookingResponse
import pt.simplebooking.service.BookingService
import pt.simplebooking.service.FirebaseTokenService
import pt.simplebooking.service.TurnstileService

class BookingControllerTest {

    private lateinit var mockMvc: MockMvc

    private val bookingService = mockk<BookingService>()
    private val turnstileService = mockk<TurnstileService>()
    private val firebaseAuth = mockk<FirebaseAuth>()
    private val decodedToken = mockk<FirebaseToken>()

    @BeforeEach
    fun setup() {
        val controller = BookingController(
            firebaseTokenService = FirebaseTokenService(firebaseAuth),
            bookingService = bookingService,
            turnstileService = turnstileService
        )

        mockMvc = MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(GlobalExceptionHandler())
            .build()
    }

    @Test
    fun shouldGetAvailableSlotsForResourceOnDate() {
        val date = java.time.LocalDate.parse("2026-12-10")
        every {
            bookingService.getAvailableSlotsForResourceOnDate(
                RESOURCE_ID,
                SERVICE_ID,
                date
            )
        } returns AvailableSlotsResponse(
            date = date,
            slots = listOf(
                AvailableSlotResponse(
                    startAt = java.time.Instant.parse("2026-12-10T09:00:00Z"),
                    label = "09:00",
                    available = true
                )
            )
        )

        mockMvc.perform(
            get(AVAILABLE_SLOTS_PATH)
                .param("resourceId", RESOURCE_ID)
                .param("serviceId", SERVICE_ID)
                .param("date", "2026-12-10")
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.date").value("2026-12-10"))
            .andExpect(jsonPath("$.slots[0].startAt").value("2026-12-10T09:00:00Z"))
            .andExpect(jsonPath("$.slots[0].label").value("09:00"))
            .andExpect(jsonPath("$.slots[0].available").value(true))

        verify(exactly = 1) {
            bookingService.getAvailableSlotsForResourceOnDate(
                RESOURCE_ID,
                SERVICE_ID,
                date
            )
        }
    }

    @Test
    fun shouldCreateAdminBookingWithTheDecodedToken() {
        every { firebaseAuth.verifyIdToken(VALID_TOKEN) } returns decodedToken
        every {
            bookingService.createBookingAdmin(any(), decodedToken)
        } returns CreateBookingResponse(BOOKING_ID, "CONFIRMED")

        mockMvc.perform(
            post(ADMIN_PATH)
                .header("Authorization", "Bearer $VALID_TOKEN")
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminBody())
        )
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.bookingId").value(BOOKING_ID))
            .andExpect(jsonPath("$.status").value("CONFIRMED"))

        verify(exactly = 1) { bookingService.createBookingAdmin(any(), decodedToken) }
    }

    @Test
    fun shouldReturnBadRequestWhenTheAuthorizationHeaderIsNotBearer() {
        mockMvc.perform(
            post(ADMIN_PATH)
                .header("Authorization", "Basic $VALID_TOKEN")
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminBody())
        )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))

        verify(exactly = 0) { bookingService.createBookingAdmin(any(), any()) }
    }

    @Test
    fun shouldReturnUnauthorizedWhenTheTokenCannotBeVerified() {
        every {
            firebaseAuth.verifyIdToken(INVALID_TOKEN)
        } throws AuthenticationFailedException("Invalid Firebase ID token")

        mockMvc.perform(
            post(ADMIN_PATH)
                .header("Authorization", "Bearer $INVALID_TOKEN")
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminBody())
        )
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.status").value(401))

        verify(exactly = 0) { bookingService.createBookingAdmin(any(), any()) }
    }

    @Test
    fun shouldReturnConflictWhenTheSlotIsAlreadyBooked() {
        every { firebaseAuth.verifyIdToken(VALID_TOKEN) } returns decodedToken
        every {
            bookingService.createBookingAdmin(any(), decodedToken)
        } throws BookingConflictException("Resource $RESOURCE_ID is already booked")

        mockMvc.perform(
            post(ADMIN_PATH)
                .header("Authorization", "Bearer $VALID_TOKEN")
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminBody())
        )
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.status").value(409))
    }

    @Test
    fun shouldVerifyTurnstileBeforeCreatingAUserBooking() {
        every { turnstileService.verify(TURNSTILE_TOKEN) } just runs
        every {
            bookingService.createBookingUser(any())
        } returns CreateBookingResponse(BOOKING_ID, "CONFIRMED")

        mockMvc.perform(
            post(USER_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody())
        )
            .andExpect(status().isOk())

        verify(exactly = 1) { turnstileService.verify(TURNSTILE_TOKEN) }
    }

    @Test
    fun shouldNotCreateAUserBookingWhenTurnstileRejectsTheToken() {
        every {
            turnstileService.verify(TURNSTILE_TOKEN)
        } throws AuthenticationFailedException("Turnstile verification failed")

        mockMvc.perform(
            post(USER_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .content(userBody())
        )
            .andExpect(status().isUnauthorized())

        verify(exactly = 0) { bookingService.createBookingUser(any()) }
    }

    @Test
    fun shouldDeleteBookingWithTheDecodedToken() {
        every { firebaseAuth.verifyIdToken(VALID_TOKEN) } returns decodedToken
        every { bookingService.deleteBooking(BOOKING_ID, decodedToken) } just runs

        mockMvc.perform(
            delete("/booking/$BOOKING_ID")
                .header("Authorization", "Bearer $VALID_TOKEN")
        )
            .andExpect(status().isNoContent())

        verify(exactly = 1) { bookingService.deleteBooking(BOOKING_ID, decodedToken) }
    }

    @Test
    fun shouldReturnBadRequestWhenTheDeleteAuthorizationHeaderIsNotBearer() {
        mockMvc.perform(
            delete("/booking/$BOOKING_ID")
                .header("Authorization", "Basic $VALID_TOKEN")
        )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))

        verify(exactly = 0) { bookingService.deleteBooking(any(), any()) }
    }

    private fun adminBody() = """
        {
          "resourceId": "$RESOURCE_ID",
          "serviceId": "$SERVICE_ID",
          "startAt": "2027-01-01T10:00:00Z",
          "customerName": "Jane Doe",
          "customerPhone": null
        }
    """.trimIndent()

    private fun userBody() = """
        {
          "businessId": "$BUSINESS_ID",
          "resourceId": "$RESOURCE_ID",
          "serviceId": "$SERVICE_ID",
          "customerName": "Jane Doe",
          "customerEmail": "jane@example.com",
          "customerPhone": "+351900000000",
          "startAt": "2027-01-01T10:00:00Z",
          "turnstileToken": "$TURNSTILE_TOKEN"
        }
    """.trimIndent()

    private companion object {
        const val ADMIN_PATH = "/booking/create-admin"
        const val USER_PATH = "/booking/create"
        const val AVAILABLE_SLOTS_PATH = "/booking/available-slots"
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val SERVICE_ID = "service-1"
        const val BOOKING_ID = "booking-1"
        const val VALID_TOKEN = "valid-token"
        const val INVALID_TOKEN = "invalid-token"
        const val TURNSTILE_TOKEN = "turnstile-token"
    }
}
