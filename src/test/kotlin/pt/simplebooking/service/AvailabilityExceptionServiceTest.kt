package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mapstruct.factory.Mappers
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.AvailabilityExceptionResponseMapper
import pt.simplebooking.models.bo.AvailabilityException
import pt.simplebooking.repository.AvailabilityExceptionRepository
import java.time.Instant
import kotlin.test.assertEquals

class AvailabilityExceptionServiceTest {
    private val availabilityExceptionRepository = mockk<AvailabilityExceptionRepository>()
    private val availabilityExceptionResponseMapper =
        Mappers.getMapper(AvailabilityExceptionResponseMapper::class.java)
    private val firebaseTokenService = mockk<FirebaseTokenService>()
    private val availabilityExceptionService = AvailabilityExceptionService(
        availabilityExceptionRepository = availabilityExceptionRepository,
        availabilityExceptionResponseMapper = availabilityExceptionResponseMapper,
        firebaseTokenService = firebaseTokenService
    )

    @Test
    fun shouldReturnAvailabilityExceptionsForBusiness() {
        every {
            availabilityExceptionRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            AvailabilityException(
                id = EXCEPTION_ID,
                businessId = BUSINESS_ID,
                resourceId = RESOURCE_ID,
                startAt = Instant.parse("2026-12-24T09:00:00Z"),
                endAt = Instant.parse("2026-12-24T18:00:00Z"),
                reason = "Holiday"
            )
        )

        val response = availabilityExceptionService
            .getAvailabilityExceptionsByBusinessId(BUSINESS_ID)

        assertEquals(1, response.size)
        assertEquals(EXCEPTION_ID, response[0].id)
        assertEquals(RESOURCE_ID, response[0].resourceId)
        assertEquals(Instant.parse("2026-12-24T09:00:00Z"), response[0].startAt)
        assertEquals(Instant.parse("2026-12-24T18:00:00Z"), response[0].endAt)
        assertEquals("Holiday", response[0].reason)
    }

    @Test
    fun shouldRejectBlankBusinessId() {
        assertThrows<InvalidRequestException> {
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(" ")
        }

        verify(exactly = 0) {
            availabilityExceptionRepository.findByBusinessId(any())
        }
    }

    @Test
    fun shouldReturnEmptyListWhenBusinessHasNoAvailabilityExceptions() {
        every {
            availabilityExceptionRepository.findByBusinessId(BUSINESS_ID)
        } returns emptyList()

        val response = availabilityExceptionService
            .getAvailabilityExceptionsByBusinessId(BUSINESS_ID)

        assertEquals(emptyList(), response)
    }

    @Test
    fun shouldSkipExceptionsWithoutId() {
        every {
            availabilityExceptionRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            AvailabilityException(
                id = null,
                resourceId = RESOURCE_ID,
                startAt = Instant.parse("2026-12-24T09:00:00Z"),
                endAt = Instant.parse("2026-12-24T18:00:00Z")
            ),
            AvailabilityException(
                id = EXCEPTION_ID,
                resourceId = RESOURCE_ID,
                startAt = Instant.parse("2026-12-25T09:00:00Z"),
                endAt = Instant.parse("2026-12-25T18:00:00Z")
            )
        )

        val response = availabilityExceptionService
            .getAvailabilityExceptionsByBusinessId(BUSINESS_ID)

        assertEquals(listOf(EXCEPTION_ID), response.map { it.id })
    }

    @Test
    fun shouldDeleteAvailabilityException() {
        val decodedToken = mockk<FirebaseToken>()
        every { firebaseTokenService.verifyAdminRole(decodedToken) } just Runs
        every {
            availabilityExceptionRepository.findById(EXCEPTION_ID)
        } returns AvailabilityException(
            id = EXCEPTION_ID,
            businessId = BUSINESS_ID,
            resourceId = RESOURCE_ID
        )
        every {
            firebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID)
        } just Runs
        every { availabilityExceptionRepository.delete(EXCEPTION_ID) } just Runs

        availabilityExceptionService.deleteAvailabilityException(
            exceptionId = EXCEPTION_ID,
            decodedToken = decodedToken
        )

        verify(exactly = 1) { availabilityExceptionRepository.delete(EXCEPTION_ID) }
    }

    @Test
    fun shouldRejectBlankExceptionIdOnDelete() {
        val decodedToken = mockk<FirebaseToken>()
        every { firebaseTokenService.verifyAdminRole(decodedToken) } just Runs

        assertThrows<InvalidRequestException> {
            availabilityExceptionService.deleteAvailabilityException(
                exceptionId = " ",
                decodedToken = decodedToken
            )
        }

        verify(exactly = 0) { availabilityExceptionRepository.findById(any()) }
        verify(exactly = 0) { availabilityExceptionRepository.delete(any()) }
    }

    @Test
    fun shouldRejectDeleteWhenExceptionDoesNotExist() {
        val decodedToken = mockk<FirebaseToken>()
        every { firebaseTokenService.verifyAdminRole(decodedToken) } just Runs
        every {
            availabilityExceptionRepository.findById(EXCEPTION_ID)
        } returns null

        assertThrows<BusinessResourceNotFoundException> {
            availabilityExceptionService.deleteAvailabilityException(
                exceptionId = EXCEPTION_ID,
                decodedToken = decodedToken
            )
        }

        verify(exactly = 0) { availabilityExceptionRepository.delete(any()) }
    }

    @Test
    fun shouldRejectDeleteWhenExceptionHasNoBusinessId() {
        val decodedToken = mockk<FirebaseToken>()
        every { firebaseTokenService.verifyAdminRole(decodedToken) } just Runs
        every {
            availabilityExceptionRepository.findById(EXCEPTION_ID)
        } returns AvailabilityException(id = EXCEPTION_ID, businessId = null)

        assertThrows<BusinessResourceNotFoundException> {
            availabilityExceptionService.deleteAvailabilityException(
                exceptionId = EXCEPTION_ID,
                decodedToken = decodedToken
            )
        }

        verify(exactly = 0) { availabilityExceptionRepository.delete(any()) }
    }

    @Test
    fun shouldRejectDeleteForAnotherBusiness() {
        val decodedToken = mockk<FirebaseToken>()
        every { firebaseTokenService.verifyAdminRole(decodedToken) } just Runs
        every {
            availabilityExceptionRepository.findById(EXCEPTION_ID)
        } returns AvailabilityException(
            id = EXCEPTION_ID,
            businessId = BUSINESS_ID
        )
        every {
            firebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID)
        } throws BusinessAccessDeniedException("User does not own this business")

        assertThrows<BusinessAccessDeniedException> {
            availabilityExceptionService.deleteAvailabilityException(
                exceptionId = EXCEPTION_ID,
                decodedToken = decodedToken
            )
        }

        verify(exactly = 0) { availabilityExceptionRepository.delete(any()) }
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val EXCEPTION_ID = "exception-1"
    }
}
