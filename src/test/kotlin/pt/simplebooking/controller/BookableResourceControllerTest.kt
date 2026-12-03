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
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.GlobalExceptionHandler
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.service.BookableResourceService
import pt.simplebooking.service.FirebaseTokenService

class BookableResourceControllerTest {

    private lateinit var mockMvc: MockMvc

    private val mockBookableResourceService = mockk<BookableResourceService>()
    private val mockFirebaseTokenService = mockk<FirebaseTokenService>(relaxed = true)

    @BeforeEach
    fun setup() {
        val controller = BookableResourceController(
            mockBookableResourceService,
            mockFirebaseTokenService
        )

        mockMvc = MockMvcBuilders
            .standaloneSetup(controller)
            .setControllerAdvice(GlobalExceptionHandler())
            .build()
    }

    @Test
    fun shouldReturnBookableResourcesForBusiness() {
        // Arrange
        every {
            mockBookableResourceService.getBookableResourcesByBusinessId(BUSINESS_ID)
        } returns listOf(
            BookableResourceResponse(
                id = RESOURCE_ID,
                name = RESOURCE_NAME,
                photoUrl = PHOTO_URL
            ),
            BookableResourceResponse(
                id = SECOND_RESOURCE_ID,
                name = SECOND_RESOURCE_NAME
            )
        )

        // Act & Assert
        mockMvc.perform(get("/bookable-resources/$BUSINESS_ID"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].id").value(RESOURCE_ID))
            .andExpect(jsonPath("$[0].name").value(RESOURCE_NAME))
            .andExpect(jsonPath("$[0].photoUrl").value(PHOTO_URL))
            .andExpect(jsonPath("$[1].id").value(SECOND_RESOURCE_ID))
            .andExpect(jsonPath("$[1].name").value(SECOND_RESOURCE_NAME))
            .andExpect(jsonPath("$[1].photoUrl").doesNotExist())

        verify(exactly = 1) {
            mockBookableResourceService.getBookableResourcesByBusinessId(BUSINESS_ID)
        }
    }

    @Test
    fun shouldReturnNotFoundWhenBusinessHasNoResources() {
        // Arrange
        every {
            mockBookableResourceService.getBookableResourcesByBusinessId(BUSINESS_ID)
        } throws BusinessResourceNotFoundException(
            "No bookable resources found for business ID: $BUSINESS_ID"
        )

        // Act & Assert
        mockMvc.perform(get("/bookable-resources/$BUSINESS_ID"))
            .andExpect(status().isNotFound)
            .andExpect(jsonPath("$.status").value(404))
            .andExpect(
                jsonPath("$.message").value(
                    "No bookable resources found for business ID: $BUSINESS_ID"
                )
            )
    }

    @Test
    fun shouldReturnBadRequestWhenBusinessIdIsBlank() {
        // Arrange
        every {
            mockBookableResourceService.getBookableResourcesByBusinessId(" ")
        } throws InvalidRequestException("Business ID must not be blank")

        // Act & Assert
        mockMvc.perform(get("/bookable-resources/ "))
            .andExpect(status().isBadRequest)
            .andExpect(jsonPath("$.status").value(400))
            .andExpect(
                jsonPath("$.message").value("Business ID must not be blank")
            )
    }

    private companion object {
        const val BUSINESS_ID = "9rUlQpKhQaPy4zOLTlir"
        const val RESOURCE_ID = "resource-doc-1"
        const val SECOND_RESOURCE_ID = "resource-doc-2"
        const val RESOURCE_NAME = "Rodrigo Camões Sintra"
        const val SECOND_RESOURCE_NAME = "Ana Silva"
        const val PHOTO_URL = "gs://bucket/businesses/9rUlQpKhQaPy4zOLTlir/photo.jpg"
    }
}
