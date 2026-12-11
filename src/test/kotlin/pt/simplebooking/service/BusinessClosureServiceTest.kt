package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.mapstruct.factory.Mappers
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.BusinessClosureResponseMapper
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.models.dto.request.CreateBusinessClosureRequest
import pt.simplebooking.repository.BusinessClosureRepository
import java.time.LocalDate

class BusinessClosureServiceTest {
    private val businessClosureRepository = mockk<BusinessClosureRepository>()
    private val businessClosureResponseMapper =
        Mappers.getMapper(BusinessClosureResponseMapper::class.java)
    private val firebaseTokenService = mockk<FirebaseTokenService>(relaxed = true)
    private val businessClosureService = BusinessClosureService(
        businessClosureRepository = businessClosureRepository,
        businessClosureResponseMapper = businessClosureResponseMapper,
        firebaseTokenService = firebaseTokenService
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

    @Test
    fun shouldCreateBusinessClosure() {
        val decodedToken = mockk<FirebaseToken>()
        val request = CreateBusinessClosureRequest(
            businessId = BUSINESS_ID,
            name = "Christmas",
            startDate = LocalDate.parse("2026-12-24"),
            endDate = LocalDate.parse("2026-12-26")
        )

        every { businessClosureRepository.create(any()) } answers {
            firstArg<BusinessClosure>().copy(id = CLOSURE_ID)
        }

        val response = businessClosureService.createBusinessClosure(request, decodedToken)

        assertEquals(CLOSURE_ID, response.id)
        assertEquals("Christmas", response.name)
        assertEquals(LocalDate.parse("2026-12-24"), response.startDate)
        assertEquals(LocalDate.parse("2026-12-26"), response.endDate)
        verify(exactly = 1) { firebaseTokenService.verifyAdminRole(decodedToken) }
        verify(exactly = 1) {
            firebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID)
        }
    }

    @Test
    fun shouldRejectCreateWhenBusinessOwnershipDoesNotMatch() {
        val request = CreateBusinessClosureRequest(
            businessId = " ",
            startDate = LocalDate.parse("2026-12-24")
        )

        every {
            firebaseTokenService.verifyBusinessOwnership(any(), " ")
        } throws BusinessAccessDeniedException("User does not own this business")

        assertThrows(BusinessAccessDeniedException::class.java) {
            businessClosureService.createBusinessClosure(request, mockk())
        }
        verify(exactly = 0) { businessClosureRepository.create(any()) }
    }

    @Test
    fun shouldCreateSingleDayBusinessClosure() {
        val decodedToken = mockk<FirebaseToken>()
        val date = LocalDate.parse("2026-12-25")
        val request = CreateBusinessClosureRequest(
            businessId = BUSINESS_ID,
            name = "Christmas",
            startDate = date,
            endDate = date
        )

        every { businessClosureRepository.create(any()) } answers {
            firstArg<BusinessClosure>().copy(id = CLOSURE_ID)
        }

        val response = businessClosureService.createBusinessClosure(request, decodedToken)

        assertEquals(date, response.startDate)
        assertEquals(date, response.endDate)
        verify(exactly = 1) { businessClosureRepository.create(any()) }
    }

    @Test
    fun shouldRejectCreateWhenEndDateIsBeforeStartDate() {
        val request = CreateBusinessClosureRequest(
            businessId = BUSINESS_ID,
            startDate = LocalDate.parse("2026-12-26"),
            endDate = LocalDate.parse("2026-12-24")
        )

        assertThrows(InvalidRequestException::class.java) {
            businessClosureService.createBusinessClosure(request, mockk())
        }
        verify(exactly = 0) { businessClosureRepository.create(any()) }
    }

    @Test
    fun shouldDeleteBusinessClosure() {
        val decodedToken = mockk<FirebaseToken>()

        every { businessClosureRepository.findById(CLOSURE_ID) } returns BusinessClosure(
            id = CLOSURE_ID,
            businessId = BUSINESS_ID,
            startDate = LocalDate.parse("2026-12-24")
        )
        every { businessClosureRepository.delete(CLOSURE_ID) } just runs

        businessClosureService.deleteBusinessClosure(CLOSURE_ID, decodedToken)

        verify(exactly = 1) { firebaseTokenService.verifyAdminRole(decodedToken) }
        verify(exactly = 1) {
            firebaseTokenService.verifyBusinessOwnership(decodedToken, BUSINESS_ID)
        }
        verify(exactly = 1) { businessClosureRepository.delete(CLOSURE_ID) }
    }

    @Test
    fun shouldRejectDeleteWhenClosureIsMissing() {
        every { businessClosureRepository.findById(CLOSURE_ID) } returns null

        assertThrows(BusinessResourceNotFoundException::class.java) {
            businessClosureService.deleteBusinessClosure(CLOSURE_ID, mockk())
        }
        verify(exactly = 0) { businessClosureRepository.delete(any()) }
        verify(exactly = 0) { firebaseTokenService.verifyBusinessOwnership(any(), any()) }
    }

    @Test
    fun shouldRejectDeleteWhenClosureIdIsBlank() {
        assertThrows(InvalidRequestException::class.java) {
            businessClosureService.deleteBusinessClosure(" ", mockk())
        }
        verify(exactly = 0) { businessClosureRepository.delete(any()) }
    }

    private companion object {
        const val BUSINESS_ID = "business-1"
        const val CLOSURE_ID = "closure-1"
    }
}
