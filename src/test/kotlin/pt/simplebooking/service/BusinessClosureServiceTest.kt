package pt.simplebooking.service

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.mapstruct.factory.Mappers
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.BusinessClosureResponseMapper
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.repository.BusinessClosureRepository
import java.time.LocalDate

class BusinessClosureServiceTest {
    private val businessClosureRepository = mockk<BusinessClosureRepository>()
    private val businessClosureResponseMapper =
        Mappers.getMapper(BusinessClosureResponseMapper::class.java)
    private val businessClosureService = BusinessClosureService(
        businessClosureRepository = businessClosureRepository,
        businessClosureResponseMapper = businessClosureResponseMapper
    )

    @Test
    fun shouldReturnBusinessClosuresForBusiness() {
        every { businessClosureRepository.findByBusinessId(BUSINESS_ID) } returns listOf(
            BusinessClosure(
                id = "closure-1",
                businessId = BUSINESS_ID,
                name = "Christmas",
                startDate = LocalDate.parse("2026-12-24"),
                endDate = LocalDate.parse("2026-12-26")
            ),
            BusinessClosure(
                id = "closure-2",
                businessId = BUSINESS_ID,
                name = "New Year",
                startDate = LocalDate.parse("2026-12-31"),
                endDate = LocalDate.parse("2027-01-01")
            )
        )

        val response = businessClosureService.getBusinessClosuresByBusinessId(BUSINESS_ID)

        assertEquals(2, response.size)
        assertEquals("closure-1", response[0].id)
        assertEquals("Christmas", response[0].name)
        assertEquals(LocalDate.parse("2026-12-24"), response[0].startDate)
        assertEquals(LocalDate.parse("2026-12-26"), response[0].endDate)
        assertEquals("closure-2", response[1].id)
        assertEquals("New Year", response[1].name)
    }

    @Test
    fun shouldRejectBlankBusinessId() {
        assertThrows(InvalidRequestException::class.java) {
            businessClosureService.getBusinessClosuresByBusinessId(" ")
        }
    }

    @Test
    fun shouldReturnEmptyListWhenBusinessHasNoClosures() {
        every { businessClosureRepository.findByBusinessId(BUSINESS_ID) } returns emptyList()

        val response = businessClosureService.getBusinessClosuresByBusinessId(BUSINESS_ID)

        assertEquals(0, response.size)
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
    }
}
