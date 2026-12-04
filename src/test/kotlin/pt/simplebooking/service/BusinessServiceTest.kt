package pt.simplebooking.service

import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.mapstruct.factory.Mappers
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.BusinessDetailsResponseMapper
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.models.bo.BusinessShop
import pt.simplebooking.repository.BusinessClosureRepository
import pt.simplebooking.repository.BusinessRepository
import java.time.Instant
import java.time.LocalDate

class BusinessServiceTest {
    private val businessRepository = mockk<BusinessRepository>()
    private val businessClosureRepository = mockk<BusinessClosureRepository>()
    private val businessDetailsResponseMapper =
        Mappers.getMapper(BusinessDetailsResponseMapper::class.java)
    private val storageUrlService = mockk<StorageUrlService>()
    private val businessService = BusinessService(
        businessRepository = businessRepository,
        businessClosureRepository = businessClosureRepository,
        businessDetailsResponseMapper = businessDetailsResponseMapper,
        storageUrlService = storageUrlService
    )

    @Test
    fun shouldReturnBusinessDetailsForSlug() {
        every { businessRepository.findBySlug(SLUG) } returns BusinessShop(
            id = BUSINESS_ID,
            name = "Simple Booking",
            slug = SLUG,
            imageUrl = BUSINESS_IMAGE_PATH,
            zipCode = "1000-001",
            address = "Rua Principal",
            locality = "Lisboa",
            floor = "1",
            closedDays = listOf(0, 6),
            isPremium = true
        )
        every { businessClosureRepository.findByBusinessId(BUSINESS_ID) } returns listOf(
            BusinessClosure(
                id = "closure-1",
                name = "Holiday",
                startDate = LocalDate.parse("2026-12-25"),
                endDate = LocalDate.parse("2026-12-26")
            )
        )
        every { storageUrlService.resolve(BUSINESS_IMAGE_PATH) } returns RESOLVED_IMAGE_URL

        val response = businessService.getBusinessBySlug(SLUG)

        assertEquals(BUSINESS_ID, response.id)
        assertEquals("Simple Booking", response.name)
        assertEquals(SLUG, response.slug)
        assertEquals(RESOLVED_IMAGE_URL, response.imageUrl)
        assertEquals("1000-001", response.zipCode)
        assertEquals("Rua Principal", response.address)
        assertEquals("Lisboa", response.locality)
        assertEquals("1", response.floor)
        assertEquals(true, response.isPremium)
        assertEquals(listOf(0, 6), response.weeklyClosedDays)
        assertEquals(1, response.businessClosures.size)
        assertEquals("closure-1", response.businessClosures[0].id)
        assertEquals("Holiday", response.businessClosures[0].name)
        assertEquals(LocalDate.parse("2026-12-25"), response.businessClosures[0].startDate)
        assertEquals(LocalDate.parse("2026-12-26"), response.businessClosures[0].endDate)
    }

    @Test
    fun shouldRejectBlankSlug() {
        assertThrows(InvalidRequestException::class.java) {
            businessService.getBusinessBySlug(" ")
        }
    }

    @Test
    fun shouldReturnNotFoundForMissingOrDeletedBusiness() {
        every { businessRepository.findBySlug(SLUG) } returns null
        assertThrows(BusinessResourceNotFoundException::class.java) {
            businessService.getBusinessBySlug(SLUG)
        }

        every { businessRepository.findBySlug(SLUG) } returns
            BusinessShop(id = BUSINESS_ID, deletedAt = Instant.now())
        assertThrows(BusinessResourceNotFoundException::class.java) {
            businessService.getBusinessBySlug(SLUG)
        }
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val SLUG = "simple-booking"
        const val BUSINESS_IMAGE_PATH = "gs://bucket/businesses/business-1/image.jpg"
        const val RESOLVED_IMAGE_URL = "https://storage.example.com/signed-image"
    }
}
