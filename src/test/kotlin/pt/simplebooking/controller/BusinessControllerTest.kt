package pt.simplebooking.controller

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
import pt.simplebooking.models.dto.response.BusinessDetailsResponse
import pt.simplebooking.service.BusinessService
import java.time.LocalDate

class BusinessControllerTest {
    private val businessService = mockk<BusinessService>()
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(BusinessController(businessService))
            .build()
    }

    @Test
    fun shouldReturnBusinessDetailsForSlug() {
        every { businessService.getBusinessBySlug(SLUG) } returns BusinessDetailsResponse(
            id = BUSINESS_ID,
            name = "Simple Booking",
            slug = SLUG,
            imageUrl = null,
            zipCode = "1000-001",
            address = "Rua Principal",
            locality = "Lisboa",
            floor = null,
            isPremium = true,
            weeklyClosedDays = listOf(0, 6),
            businessClosures = listOf(
                pt.simplebooking.models.dto.response.BusinessClosureResponse(
                    id = "closure-1",
                    name = "Holiday",
                    startDate = LocalDate.parse("2026-12-25"),
                    endDate = LocalDate.parse("2026-12-26")
                )
            )
        )

        mockMvc.perform(get("/business/$SLUG"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(BUSINESS_ID))
            .andExpect(jsonPath("$.name").value("Simple Booking"))
            .andExpect(jsonPath("$.slug").value(SLUG))
            .andExpect(jsonPath("$.isPremium").value(true))
            .andExpect(jsonPath("$.weeklyClosedDays[0]").value(0))
            .andExpect(jsonPath("$.weeklyClosedDays[1]").value(6))
            .andExpect(jsonPath("$.businessClosures[0].name").value("Holiday"))
            .andExpect(jsonPath("$.businessClosures[0].startDate").value("2026-12-25"))

        verify(exactly = 1) { businessService.getBusinessBySlug(SLUG) }
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val SLUG = "simple-booking"
    }
}
