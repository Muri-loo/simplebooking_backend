package pt.simplebooking.controller

import com.google.firebase.auth.FirebaseToken
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import pt.simplebooking.models.dto.response.CalendarSlotsResponse
import pt.simplebooking.service.CalendarService
import pt.simplebooking.service.FirebaseTokenService
import java.time.LocalDate

class CalendarControllerTest {
    private lateinit var mockMvc: MockMvc

    private val calendarService = mockk<CalendarService>()
    private val firebaseTokenService = mockk<FirebaseTokenService>()
    private val decodedToken = mockk<FirebaseToken>()

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(
                CalendarController(
                    calendarService = calendarService,
                    firebaseTokenService = firebaseTokenService
                )
            )
            .build()
    }

    @Test
    fun shouldGetCalendarForBusinessOnDateWithBearerToken() {
        val date = LocalDate.parse("2026-12-04")
        every {
            firebaseTokenService.extractBearerToken(AUTH_HEADER)
        } returns ID_TOKEN
        every { firebaseTokenService.verifyToken(ID_TOKEN) } returns decodedToken
        every {
            calendarService.getCalendarForBusinessOnDate(BUSINESS_ID, date, decodedToken)
        } returns CalendarSlotsResponse(
            date = date,
            bookings = emptyList(),
            exceptions = emptyList()
        )

        mockMvc.perform(
            get("/calendar/{businessId}", BUSINESS_ID)
                .param("date", "2026-12-04")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.date").value("2026-12-04"))
            .andExpect(jsonPath("$.bookings").isArray)
            .andExpect(jsonPath("$.exceptions").isArray)

        verify(exactly = 1) {
            calendarService.getCalendarForBusinessOnDate(BUSINESS_ID, date, decodedToken)
        }
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val AUTH_HEADER = "Bearer token"
        const val ID_TOKEN = "token"
    }
}
