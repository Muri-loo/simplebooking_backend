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
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.GlobalExceptionHandler
import pt.simplebooking.models.dto.request.CreateServiceRequest
import pt.simplebooking.models.dto.response.ServiceCatalogResponse
import pt.simplebooking.service.FirebaseTokenService
import pt.simplebooking.service.ServiceCatalogService

class ServiceCatalogControllerTest {

    private lateinit var controller: ServiceCatalogController
    private lateinit var mockMvc: MockMvc

    private val mockServiceCatalogService = mockk<ServiceCatalogService>()
    private val firebaseTokenService = FirebaseTokenService(mockk(relaxed = true))

    @BeforeEach
    fun setup() {
        controller = ServiceCatalogController(
            serviceCatalogService = mockServiceCatalogService,
            firebaseTokenService = firebaseTokenService
        )

        mockMvc = MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(GlobalExceptionHandler())
            .build()
    }

    @Test
    fun shouldReturnServiceCatalogForBusiness() {
        // Arrange
        every {
            mockServiceCatalogService.getServiceCatalogByBusinessId("business-123")
        } returns listOf(
            ServiceCatalogResponse(id = "service-1", name = "Haircut", price = 13),
            ServiceCatalogResponse(id = "service-2", name = "Beard", price = 8)
        )

        // Act & Assert
        mockMvc.perform(get("/service-catalog/business-123"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("Haircut"))
            .andExpect(jsonPath("$[0].price").value(13))
            .andExpect(jsonPath("$[1].name").value("Beard"))
            .andExpect(jsonPath("$[1].price").value(8))

        verify(exactly = 1) {
            mockServiceCatalogService.getServiceCatalogByBusinessId("business-123")
        }
    }

    @Test
    fun shouldReturnNotFoundWhenServiceCatalogIsMissing() {
        // Arrange
        every {
            mockServiceCatalogService.getServiceCatalogByBusinessId("unknown")
        } throws BusinessResourceNotFoundException("Service catalog not found")

        // Act & Assert
        mockMvc.perform(get("/service-catalog/unknown"))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(
                jsonPath("$.message").value("Service catalog not found")
            )
    }

    @Test
    fun shouldCreateService() {
        // Arrange
        val idToken = "valid-token"
        val request = CreateServiceRequest(
            name = "Haircut",
            price = 13.0,
            durationMinutes = 30,
            color = "blue"
        )

        every {
            mockServiceCatalogService.createService(request, any())
        } just runs

        // Act & Assert
        mockMvc.perform(
            post("/service-catalog/create")
                .header("Authorization", "Bearer $idToken")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Haircut",
                      "price": 13,
                      "durationMinutes": 30,
                      "color": "blue"
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isCreated())
            .andExpect(content().string(""))

        verify(exactly = 1) {
            mockServiceCatalogService.createService(request, any())
        }
    }

    @Test
    fun shouldReturnBadRequestWhenCreateAuthorizationHeaderIsNotBearer() {
        // Act & Assert
        mockMvc.perform(
            post("/service-catalog/create")
                .header("Authorization", "Invalid token")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {
                      "name": "Haircut",
                      "price": 13,
                      "durationMinutes": 30
                    }
                    """.trimIndent()
                )
        )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(
                jsonPath("$.message")
                    .value("Authorization header must use the 'Bearer' scheme")
            )

        verify(exactly = 0) {
            mockServiceCatalogService.createService(any(), any())
        }
    }

    @Test
    fun shouldReturnNoContentWhenServiceIsDeleted() {
        // Arrange
        val serviceId = "service-123"
        val idToken = "valid-token"

        every {
            mockServiceCatalogService.deleteServiceCatalog(serviceId, idToken)
        } just runs

        // Act & Assert
        mockMvc.perform(
            delete("/service-catalog/$serviceId")
                .header("Authorization", "Bearer $idToken")
        )
            .andExpect(status().isNoContent())

        verify(exactly = 1) {
            mockServiceCatalogService.deleteServiceCatalog(serviceId, idToken)
        }
    }

    @Test
    fun shouldReturnBadRequestWithErrorBodyWhenAuthorizationHeaderIsNotBearer() {
        // Arrange
        val serviceId = "service-123"

        // Act & Assert
        mockMvc.perform(
            delete("/service-catalog/$serviceId")
                .header("Authorization", "Invalid token")
        )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(
                jsonPath("$.message")
                    .value("Authorization header must use the 'Bearer' scheme")
            )
            .andExpect(jsonPath("$.trace").doesNotExist())

        verify(exactly = 0) {
            mockServiceCatalogService.deleteServiceCatalog(any(), any())
        }
    }

    @Test
    fun shouldReturnBadRequestWithErrorBodyWhenBearerTokenIsMissing() {
        // Arrange
        val serviceId = "service-123"

        // Act & Assert
        mockMvc.perform(
            delete("/service-catalog/$serviceId")
                .header("Authorization", "Bearer   ")
        )
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(
                jsonPath("$.message")
                    .value("Authorization header is missing the bearer token")
            )
            .andExpect(jsonPath("$.trace").doesNotExist())

        verify(exactly = 0) {
            mockServiceCatalogService.deleteServiceCatalog(any(), any())
        }
    }
}
