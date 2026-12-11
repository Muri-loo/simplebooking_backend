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
import pt.simplebooking.error.GlobalExceptionHandler
import pt.simplebooking.models.dto.response.BusinessClosureResponse
import pt.simplebooking.service.BusinessClosureService
import java.time.LocalDate

class BusinessClosureControllerTest {
    private val businessClosureService = mockk<BusinessClosureService>()
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(BusinessClosureController(businessClosureService))
            .setControllerAdvice(GlobalExceptionHandler())
            .build()
    }

    @Test
    fun shouldReturnBusinessClosuresForBusiness() {
        every {
            businessClosureService.getBusinessClosuresByBusinessId(BUSINESS_ID)
        } returns listOf(
            BusinessClosureResponse(
                id = "closure-1",
                name = "Christmas",
                startDate = LocalDate.parse("2026-12-24"),
                endDate = LocalDate.parse("2026-12-26")
            )
        )

        mockMvc.perform(get("/business-closures/$BUSINESS_ID"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value("closure-1"))
            .andExpect(jsonPath("$[0].name").value("Christmas"))
            .andExpect(jsonPath("$[0].startDate").value("2026-12-24"))
            .andExpect(jsonPath("$[0].endDate").value("2026-12-26"))

        verify(exactly = 1) {
            businessClosureService.getBusinessClosuresByBusinessId(BUSINESS_ID)
        }
    }

    @Test
    fun shouldReturnEmptyListWhenBusinessHasNoClosures() {
        every {
            businessClosureService.getBusinessClosuresByBusinessId(BUSINESS_ID)
        } returns emptyList()

        mockMvc.perform(get("/business-closures/$BUSINESS_ID"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isEmpty)
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
    }
}
