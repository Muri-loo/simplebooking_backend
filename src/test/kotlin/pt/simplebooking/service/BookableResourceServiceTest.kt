package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.BookableResourceEditableField
import pt.simplebooking.models.bo.TimeSlot
import pt.simplebooking.models.bo.WeeklySchedule
import pt.simplebooking.models.dto.request.EditBookableResourceRequest
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.repository.BookableResourceRepository
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BookableResourceServiceTest {

    private lateinit var service: BookableResourceService

    private val mockBookableResourceRepository = mockk<BookableResourceRepository>()
    private val mockFirebaseTokenService = mockk<FirebaseTokenService>(relaxed = true)
    private val decodedToken = mockk<FirebaseToken>()
    private val storageUrlService = mockk<StorageUrlService>()

    @BeforeEach
    fun setup() {
        every { storageUrlService.resolve(PHOTO_URL) } returns RESOLVED_PHOTO_URL
        service = BookableResourceService(
            mockBookableResourceRepository,
            mockFirebaseTokenService,
            storageUrlService
        )
    }

    @Test
    fun shouldUpdateOnlyProvidedResourceFields() {
        val originalSchedule = WeeklySchedule(
            monday = listOf(TimeSlot(start = "09:00", end = "17:00"))
        )
        val updatedSchedule = WeeklySchedule(
            monday = listOf(TimeSlot(start = "10:00", end = "18:00"))
        )
        val savedResource = slot<BookableResource>()

        every {
            mockBookableResourceRepository.findById(RESOURCE_ID)
        } returns BookableResource(
            id = RESOURCE_ID,
            businessId = BUSINESS_ID,
            name = RESOURCE_NAME,
            photoUrl = PHOTO_URL,
            schedule = originalSchedule
        )
        every {
            mockBookableResourceRepository.save(capture(savedResource), any())
        } just runs

        service.editBookableResource(
            resourceId = RESOURCE_ID,
            decodedToken = decodedToken,
            request = EditBookableResourceRequest(
                resourceId = RESOURCE_ID,
                name = "Updated name",
                schedule = updatedSchedule
            )
        )

        assertEquals("Updated name", savedResource.captured.name)
        assertEquals(PHOTO_URL, savedResource.captured.photoUrl)
        assertEquals(updatedSchedule, savedResource.captured.schedule)
        verify(exactly = 1) {
            mockFirebaseTokenService.verifyAdminRole(decodedToken)
        }
        verify(exactly = 1) {
            mockFirebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID)
        }
        verify(exactly = 1) {
            mockBookableResourceRepository.save(
                any(),
                setOf(
                    BookableResourceEditableField.NAME,
                    BookableResourceEditableField.SCHEDULE
                )
            )
        }
    }

    @Test
    fun shouldRejectEditWhenAdminRoleIsMissing() {
        every {
            mockFirebaseTokenService.verifyAdminRole(decodedToken)
        } throws BusinessAccessDeniedException("User does not have admin privileges")

        assertFailsWith<BusinessAccessDeniedException> {
            service.editBookableResource(
                resourceId = RESOURCE_ID,
                decodedToken = decodedToken,
                request = EditBookableResourceRequest(
                    resourceId = RESOURCE_ID,
                    name = "Updated name"
                )
            )
        }

        verify(exactly = 0) {
            mockBookableResourceRepository.findById(any())
        }
        verify(exactly = 0) {
            mockBookableResourceRepository.save(any())
        }
    }

    @Test
    fun shouldRejectEditWhenNoFieldsAreProvided() {
        assertFailsWith<InvalidRequestException> {
            service.editBookableResource(
                resourceId = RESOURCE_ID,
                decodedToken = decodedToken,
                request = EditBookableResourceRequest(resourceId = RESOURCE_ID)
            )
        }

        verify(exactly = 0) {
            mockFirebaseTokenService.verifyAdminRole(any())
        }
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

    @Test
    fun shouldRejectScheduleSlotWithMissingTimes() {
        assertFailsWith<InvalidRequestException> {
            service.editBookableResource(
                resourceId = RESOURCE_ID,
                decodedToken = decodedToken,
                request = EditBookableResourceRequest(
                    resourceId = RESOURCE_ID,
                    schedule = WeeklySchedule(monday = listOf(TimeSlot()))
                )
            )
        }

        verify(exactly = 0) {
            mockBookableResourceRepository.findById(any())
        }
        verify(exactly = 0) {
            mockBookableResourceRepository.save(any(), any())
        }
    }

    @Test
    fun shouldRejectScheduleSlotWithInvalidTime() {
        assertFailsWith<InvalidRequestException> {
            service.editBookableResource(
                resourceId = RESOURCE_ID,
                decodedToken = decodedToken,
                request = EditBookableResourceRequest(
                    resourceId = RESOURCE_ID,
                    schedule = WeeklySchedule(
                        monday = listOf(TimeSlot(start = "not-a-time", end = "17:00"))
                    )
                )
            )
        }

        verify(exactly = 0) {
            mockBookableResourceRepository.findById(any())
        }
    }

    @Test
    fun shouldRejectScheduleSlotThatEndsBeforeItStarts() {
        assertFailsWith<InvalidRequestException> {
            service.editBookableResource(
                resourceId = RESOURCE_ID,
                decodedToken = decodedToken,
                request = EditBookableResourceRequest(
                    resourceId = RESOURCE_ID,
                    schedule = WeeklySchedule(
                        monday = listOf(TimeSlot(start = "17:00", end = "09:00"))
                    )
                )
            )
        }

        verify(exactly = 0) {
            mockBookableResourceRepository.findById(any())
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
