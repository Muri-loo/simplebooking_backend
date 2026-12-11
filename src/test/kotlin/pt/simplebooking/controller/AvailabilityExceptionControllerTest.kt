package pt.simplebooking.controller

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseToken
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.GlobalExceptionHandler
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.dto.response.AvailabilityExceptionResponse
import pt.simplebooking.service.AvailabilityExceptionService
import pt.simplebooking.service.FirebaseTokenService
import java.time.Instant

class AvailabilityExceptionControllerTest {
    private val availabilityExceptionService = mockk<AvailabilityExceptionService>()
    private val firebaseAuth = mockk<FirebaseAuth>()
    private val decodedToken = mockk<FirebaseToken>()
    private val firebaseTokenService = FirebaseTokenService(firebaseAuth)
    private lateinit var mockMvc: MockMvc

    @BeforeEach
    fun setup() {
        mockMvc = MockMvcBuilders
            .standaloneSetup(
                AvailabilityExceptionController(
                    availabilityExceptionService = availabilityExceptionService,
                    firebaseTokenService = firebaseTokenService
                )
            )
            .setControllerAdvice(GlobalExceptionHandler())
            .build()

        every { firebaseAuth.verifyIdToken(ID_TOKEN) } returns decodedToken
        every { decodedToken.claims } returns mapOf(
            "admin" to true,
            "businessId" to BUSINESS_ID
        )
    }

    @Test
    fun shouldReturnAvailabilityExceptionsForBusiness() {
        every {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(BUSINESS_ID)
        } returns listOf(
            AvailabilityExceptionResponse(
                id = EXCEPTION_ID,
                resourceId = RESOURCE_ID,
                startAt = Instant.parse("2026-12-24T09:00:00Z"),
                endAt = Instant.parse("2026-12-24T18:00:00Z"),
                reason = "Holiday"
            )
        )

        mockMvc.perform(
            get("/availability-exceptions/$BUSINESS_ID")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(EXCEPTION_ID))
            .andExpect(jsonPath("$[0].resourceId").value(RESOURCE_ID))
            .andExpect(jsonPath("$[0].startAt").value("2026-12-24T09:00:00Z"))
            .andExpect(jsonPath("$[0].endAt").value("2026-12-24T18:00:00Z"))
            .andExpect(jsonPath("$[0].reason").value("Holiday"))

        verify(exactly = 1) {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(BUSINESS_ID)
        }
    }

    @Test
    fun shouldReturnEmptyListWhenBusinessHasNoAvailabilityExceptions() {
        every {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(BUSINESS_ID)
        } returns emptyList()

        mockMvc.perform(
            get("/availability-exceptions/$BUSINESS_ID")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isOk)
            .andExpect(jsonPath("$").isEmpty)
    }

    @Test
    fun shouldReturnBadRequestWhenBusinessIdIsBlank() {        every { decodedToken.claims } returns mapOf(
            "admin" to true,
            "businessId" to " "
        )
        every {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(" ")
        } throws InvalidRequestException("Business ID must not be blank")

        mockMvc.perform(
            get("/availability-exceptions/ ")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(jsonPath("$.message").value("Business ID must not be blank"))
    }

    @Test
    fun shouldRejectUsersWithoutAdminRole() {
        every { decodedToken.claims } returns mapOf("businessId" to BUSINESS_ID)

        mockMvc.perform(
            get("/availability-exceptions/$BUSINESS_ID")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(
                jsonPath("$.message").value("User does not have admin privileges")
            )

        verify(exactly = 0) {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(any())
        }
    }

    @Test
    fun shouldRejectAdminsFromAnotherBusiness() {
        every { decodedToken.claims } returns mapOf(
            "admin" to true,
            "businessId" to "other-business"
        )

        mockMvc.perform(
            get("/availability-exceptions/$BUSINESS_ID")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.message").value("User does not own this business"))

        verify(exactly = 0) {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(any())
        }
    }

    @Test
    fun shouldRejectRequestsWithoutBearerScheme() {
        mockMvc.perform(
            get("/availability-exceptions/$BUSINESS_ID")
                .header("Authorization", "Invalid token")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(
                jsonPath("$.message")
                    .value("Authorization header must use the 'Bearer' scheme")
            )

        verify(exactly = 0) {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(any())
        }
    }

    @Test
    fun shouldRejectRequestsWithMissingBearerToken() {
        mockMvc.perform(
            get("/availability-exceptions/$BUSINESS_ID")
                .header("Authorization", "Bearer   ")
        )
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(
                jsonPath("$.message")
                    .value("Authorization header is missing the bearer token")
            )

        verify(exactly = 0) {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(any())
        }
    }

    @Test
    fun shouldRejectRequestsWithoutAuthorizationHeader() {
        mockMvc.perform(get("/availability-exceptions/$BUSINESS_ID"))
            .andExpect(status().isBadRequest)

        verify(exactly = 0) {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(any())
        }
    }

    @Test
    fun shouldDeleteAvailabilityException() {
        every {
            availabilityExceptionService.deleteAvailabilityException(EXCEPTION_ID, decodedToken)
        } just Runs

        mockMvc.perform(
            delete("/availability-exceptions/$EXCEPTION_ID")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isNoContent)

        verify(exactly = 1) {
            availabilityExceptionService.deleteAvailabilityException(
                EXCEPTION_ID,
                decodedToken
            )
        }
    }

    @Test
    fun shouldReturnNotFoundWhenDeletingMissingException() {
        every {
            availabilityExceptionService.deleteAvailabilityException(EXCEPTION_ID, decodedToken)
        } throws BusinessResourceNotFoundException(
            "Availability exception with ID '$EXCEPTION_ID' does not exist"
        )

        mockMvc.perform(
            delete("/availability-exceptions/$EXCEPTION_ID")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(
                jsonPath("$.message")
                    .value("Availability exception with ID '$EXCEPTION_ID' does not exist")
            )
    }

    @Test
    fun shouldRejectDeleteWithoutAdminRole() {
        every {
            availabilityExceptionService.deleteAvailabilityException(EXCEPTION_ID, decodedToken)
        } throws BusinessAccessDeniedException("User does not have admin privileges")

        mockMvc.perform(
            delete("/availability-exceptions/$EXCEPTION_ID")
                .header("Authorization", AUTH_HEADER)
        )
            .andExpect(status().isForbidden)
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(
                jsonPath("$.message").value("User does not have admin privileges")
            )

        verify(exactly = 1) {
            availabilityExceptionService.deleteAvailabilityException(EXCEPTION_ID, decodedToken)
        }
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val EXCEPTION_ID = "exception-1"
        const val ID_TOKEN = "token"
        const val AUTH_HEADER = "Bearer $ID_TOKEN"
    }
}
