package pt.simplebooking.service

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mapstruct.factory.Mappers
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
    private val availabilityExceptionService = AvailabilityExceptionService(
        availabilityExceptionRepository = availabilityExceptionRepository,
        availabilityExceptionResponseMapper = availabilityExceptionResponseMapper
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

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val RESOURCE_ID = "resource-1"
        const val EXCEPTION_ID = "exception-1"
    }
}
