package pt.simplebooking.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.repository.BookableResourceRepository
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BookableResourceServiceTest {

    private lateinit var service: BookableResourceService

    private val mockBookableResourceRepository = mockk<BookableResourceRepository>()
    private val storageUrlService = mockk<StorageUrlService>()

    @BeforeEach
    fun setup() {
        service = BookableResourceService(mockBookableResourceRepository, storageUrlService)
        every { storageUrlService.resolve(PHOTO_URL) } returns RESOLVED_PHOTO_URL
    }

    @Test
    fun shouldMapResourcesToSummariesForBusiness() {
        // Arrange
        every {
            mockBookableResourceRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            BookableResource(
                id = RESOURCE_ID,
                name = RESOURCE_NAME,
                photoUrl = PHOTO_URL,
                businessId = BUSINESS_ID,
                active = true
            ),
            BookableResource(
                id = SECOND_RESOURCE_ID,
                name = SECOND_RESOURCE_NAME,
                businessId = BUSINESS_ID,
                active = true
            )
        )

        // Act
        val summaries = service.getBookableResourcesByBusinessId(BUSINESS_ID)

        // Assert
        assertEquals(
            listOf(
                BookableResourceResponse(
                    id = RESOURCE_ID,
                    name = RESOURCE_NAME,
                    photoUrl = RESOLVED_PHOTO_URL
                ),
                BookableResourceResponse(
                    id = SECOND_RESOURCE_ID,
                    name = SECOND_RESOURCE_NAME
                )
            ),
            summaries
        )
    }

    @Test
    fun shouldRejectBlankBusinessIdWithoutQueryingRepository() {
        // Act & Assert
        assertFailsWith<InvalidRequestException> {
            service.getBookableResourcesByBusinessId("   ")
        }

        verify(exactly = 0) {
            mockBookableResourceRepository.findByBusinessId(any())
        }
    }

    @Test
    fun shouldThrowNotFoundWhenBusinessHasNoResources() {
        // Arrange
        every {
            mockBookableResourceRepository.findByBusinessId(BUSINESS_ID)
        } returns emptyList()

        // Act & Assert
        assertFailsWith<BusinessResourceNotFoundException> {
            service.getBookableResourcesByBusinessId(BUSINESS_ID)
        }
    }

    @Test
    fun shouldSkipResourcesWithoutName() {
        // Arrange
        every {
            mockBookableResourceRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID
            ),
            BookableResource(
                id = SECOND_RESOURCE_ID,
                name = SECOND_RESOURCE_NAME,
                businessId = BUSINESS_ID
            )
        )

        // Act
        val summaries = service.getBookableResourcesByBusinessId(BUSINESS_ID)

        // Assert
        assertEquals(
            listOf(
                BookableResourceResponse(
                    id = SECOND_RESOURCE_ID,
                    name = SECOND_RESOURCE_NAME
                )
            ),
            summaries
        )
    }

    @Test
    fun shouldThrowNotFoundWhenEveryResourceIsSkipped() {
        // Arrange
        every {
            mockBookableResourceRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            BookableResource(
                id = RESOURCE_ID,
                businessId = BUSINESS_ID
            )
        )

        // Act & Assert
        assertFailsWith<BusinessResourceNotFoundException> {
            service.getBookableResourcesByBusinessId(BUSINESS_ID)
        }
    }

    private companion object {
        const val BUSINESS_ID = "9rUlQpKhQaPy4zOLTlir"
        const val RESOURCE_ID = "resource-doc-1"
        const val SECOND_RESOURCE_ID = "resource-doc-2"
        const val RESOURCE_NAME = "Rodrigo Camões Sintra"
        const val SECOND_RESOURCE_NAME = "Ana Silva"
        const val PHOTO_URL = "gs://bucket/businesses/9rUlQpKhQaPy4zOLTlir/photo.jpg"
        const val RESOLVED_PHOTO_URL = "https://storage.example.com/signed-photo"
    }
}
