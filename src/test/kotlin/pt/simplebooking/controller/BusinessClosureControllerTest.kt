package pt.simplebooking.controller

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
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.GlobalExceptionHandler
import pt.simplebooking.models.dto.response.BusinessClosureResponse
import pt.simplebooking.service.BusinessClosureService
import pt.simplebooking.service.FirebaseTokenService
import java.time.LocalDate

class BusinessClosureControllerTest {
    private val businessClosureService = mockk<BusinessClosureService>()
    private val firebaseTokenService = mockk<FirebaseTokenService>(relaxed = true)
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(
                BusinessClosureController(
                    businessClosureService = businessClosureService,
                    firebaseTokenService = firebaseTokenService
                )
            )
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

    @Test
    fun shouldCreateBusinessClosure() {
        every {
            businessClosureService.createBusinessClosure(any(), any())
        } returns BusinessClosureResponse(
            id = "closure-1",
            name = "Christmas",
            startDate = LocalDate.parse("2026-12-24"),
            endDate = LocalDate.parse("2026-12-26")
        )

        mockMvc.perform(
            post("/business-closures")
                .header("Authorization", "Bearer valid-token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "businessId": "$BUSINESS_ID",
                      "name": "Christmas",
                      "startDate": "2026-12-24",
                      "endDate": "2026-12-26"
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value("closure-1"))
            .andExpect(jsonPath("$.name").value("Christmas"))
            .andExpect(jsonPath("$.startDate").value("2026-12-24"))
            .andExpect(jsonPath("$.endDate").value("2026-12-26"))

        verify(exactly = 1) {
            businessClosureService.createBusinessClosure(any(), any())
        }
    }

    @Test
    fun shouldDeleteBusinessClosure() {
        every {
            businessClosureService.deleteBusinessClosure("closure-1", any())
        } just runs

        mockMvc.perform(
            delete("/business-closures/closure-1")
                .header("Authorization", "Bearer valid-token")
        )
            .andExpect(status().isNoContent())

        verify(exactly = 1) {
            businessClosureService.deleteBusinessClosure("closure-1", any())
        }
    }

    @Test
    fun shouldReturnNotFoundWhenDeletingMissingBusinessClosure() {
        every {
            businessClosureService.deleteBusinessClosure("closure-404", any())
        } throws BusinessResourceNotFoundException("Business closure with ID 'closure-404' does not exist")

        mockMvc.perform(
            delete("/business-closures/closure-404")
                .header("Authorization", "Bearer test-token")
        )
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Business closure with ID 'closure-404' does not exist"))
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
    }
}
