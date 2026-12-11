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
import org.junit.jupiter.api.extension.ExtendWith
import org.springframework.boot.test.system.CapturedOutput
import org.springframework.boot.test.system.OutputCaptureExtension
import pt.simplebooking.error.AuthenticationFailedException
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.ServiceCatalogMapper
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.dto.request.CreateServiceRequest
import pt.simplebooking.models.dto.response.ServiceCatalogAdminResponse
import pt.simplebooking.models.dto.response.ServiceCatalogResponse
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.RemoveServiceResult
import pt.simplebooking.repository.ServiceCatalogRepository
import kotlin.reflect.KClass
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@ExtendWith(OutputCaptureExtension::class)
class ServiceCatalogServiceTest {

    private lateinit var service: ServiceCatalogService

    private val mockFirebaseTokenService = mockk<FirebaseTokenService>(relaxed = true)
    private val mockBookableResourceRepository = mockk<BookableResourceRepository>()
    private val mockServiceCatalogRepository = mockk<ServiceCatalogRepository>()
    private val mockServiceCatalogMapper = mockk<ServiceCatalogMapper>()
    private val mockDecodedToken = mockk<FirebaseToken>()

    @BeforeEach
    fun setup() {
        service = ServiceCatalogService(
            firebaseTokenService = mockFirebaseTokenService,
            bookableResourceRepository = mockBookableResourceRepository,
            serviceCatalogRepository = mockServiceCatalogRepository,
            serviceCatalogMapper = mockServiceCatalogMapper
        )

        every { mockServiceCatalogMapper.toDTO(any()) } answers {
            val item = firstArg<ServiceItem>()
            ServiceCatalogResponse(
                id = item.id!!,
                name = item.name!!,
                price = item.price!!.toInt()
            )
        }

        every { mockServiceCatalogMapper.toAdminDTO(any()) } answers {
            val item = firstArg<ServiceItem>()
            ServiceCatalogAdminResponse(
                id = item.id!!,
                name = item.name!!,
                color = item.color!!,
                durationMinutes = item.durationMinutes!!,
                price = item.price!!.toInt()
            )
        }

        mockAuthentication()

        every {
            mockBookableResourceRepository.findByUid(USER_ID)
        } returns BookableResource(businessId = BUSINESS_ID)

        every {
            mockServiceCatalogRepository.addService(BUSINESS_ID, any())
        } just runs

        every {
            mockServiceCatalogRepository.removeService(BUSINESS_ID, SERVICE_ID)
        } returns RemoveServiceResult.Removed
    }

    @Test
    fun shouldCreateServiceForOwnedBusiness() {
        // Arrange
        val createdServiceSlot = slot<ServiceItem>()
        every {
            mockServiceCatalogRepository.addService(BUSINESS_ID, capture(createdServiceSlot))
        } just runs

        // Act
        service.createService(
            request = CreateServiceRequest(
                name = "  Haircut  ",
                price = 13.0,
                durationMinutes = 30,
                color = "green"
            ),
            decodedToken = mockDecodedToken
        )

        // Assert
        val createdService = createdServiceSlot.captured
        assertEquals("Haircut", createdService.name)
        assertEquals("green", createdService.color)
        assertEquals(30, createdService.durationMinutes)
        assertEquals(13.0, createdService.price)
        assertTrue(createdService.id?.isNotBlank() == true)

        verify(exactly = 1) {
            mockFirebaseTokenService.verifyBusinessOwnership(
                mockDecodedToken,
                BUSINESS_ID
            )
        }
    }

    @Test
    fun shouldCreateServiceThroughTransactionalRepositoryWrite() {
        // Act
        service.createService(validCreateRequest(), decodedToken = mockDecodedToken)

        // Assert
        verify(exactly = 1) {
            mockServiceCatalogRepository.addService(BUSINESS_ID, any())
        }
        verify(exactly = 0) {
            mockServiceCatalogRepository.findByBusinessId(any())
        }
    }

    @Test
    fun shouldDefaultServiceColorWhenItIsMissing() {
        // Arrange
        val createdServiceSlot = slot<ServiceItem>()
        every {
            mockServiceCatalogRepository.addService(BUSINESS_ID, capture(createdServiceSlot))
        } just runs

        // Act
        service.createService(
            request = CreateServiceRequest(
                name = "Haircut",
                price = 13.0,
                durationMinutes = 30
            ),
            decodedToken = mockDecodedToken
        )

        // Assert
        assertEquals("blue", createdServiceSlot.captured.color)
    }

    @Test
    fun shouldAcceptEveryColorSupportedByTheFrontend() {
        // Arrange
        val createdServiceSlot = slot<ServiceItem>()
        every {
            mockServiceCatalogRepository.addService(BUSINESS_ID, capture(createdServiceSlot))
        } just runs

        // Act & Assert
        FRONTEND_SERVICE_COLORS.forEach { color ->
            service.createService(
                request = CreateServiceRequest(
                    name = "Haircut",
                    price = 13.0,
                    durationMinutes = 30,
                    color = color
                ),
                decodedToken = mockDecodedToken
            )

            assertEquals(color, createdServiceSlot.captured.color)
        }

        verify(exactly = FRONTEND_SERVICE_COLORS.size) {
            mockServiceCatalogRepository.addService(BUSINESS_ID, any())
        }
    }

    @Test
    fun shouldRejectCreateWhenNameIsBlank() {
        assertCreateRejected(
            request = CreateServiceRequest(
                name = "   ",
                price = 13.0,
                durationMinutes = 30
            ),
            expectedReason = "Service name must not be blank"
        )
    }

    @Test
    fun shouldRejectCreateWhenPriceIsNegative() {
        assertCreateRejected(
            request = CreateServiceRequest(
                name = "Haircut",
                price = -1.0,
                durationMinutes = 30
            ),
            expectedReason = "Service price must be a number greater than or equal to zero"
        )
    }

    @Test
    fun shouldRejectCreateWhenDurationIsNotSupported() {
        assertCreateRejected(
            request = CreateServiceRequest(
                name = "Haircut",
                price = 13.0,
                durationMinutes = 20
            ),
            expectedReason =
                "Service duration must be between 15 and 120 minutes in 15-minute increments"
        )
    }

    @Test
    fun shouldRejectCreateWhenColorIsNotSupported() {
        assertCreateRejected(
            request = CreateServiceRequest(
                name = "Haircut",
                price = 13.0,
                durationMinutes = 30,
                color = "magenta"
            ),
            expectedReason = "Service color is not supported"
        )
    }

    @Test
    fun shouldRejectCreateWhenAdminClaimIsMissingOrFalse() {
        every {
            mockFirebaseTokenService.verifyAdminRole(mockDecodedToken)
        } throws BusinessAccessDeniedException(
            "User does not have admin privileges"
        )

        val ex = assertFailsWith<BusinessAccessDeniedException> {
            service.createService(validCreateRequest(), mockDecodedToken)
        }

        assertEquals("User does not have admin privileges", ex.message)
        verify(exactly = 0) {
            mockServiceCatalogRepository.addService(any(), any())
        }
    }

    @Test
    fun shouldRejectCreateWhenBusinessOwnershipDoesNotMatch() {
        every {
            mockFirebaseTokenService.verifyBusinessOwnership(
                mockDecodedToken,
                BUSINESS_ID
            )
        } throws BusinessAccessDeniedException("User does not own this business")

        val ex = assertFailsWith<BusinessAccessDeniedException> {
            service.createService(validCreateRequest(), mockDecodedToken)
        }

        assertEquals("User does not own this business", ex.message)
        verify(exactly = 0) {
            mockServiceCatalogRepository.addService(any(), any())
        }
    }

    @Test
    fun shouldReturnInternalServerErrorWhenCatalogIsInvalidOnCreate() {
        val cause = IllegalArgumentException("Service catalog is not a list")
        every {
            mockServiceCatalogRepository.addService(BUSINESS_ID, any())
        } throws cause

        val ex = assertFailsWith<IllegalArgumentException> {
            service.createService(validCreateRequest(), mockDecodedToken)
        }

        assertEquals(cause, ex)
    }

    private fun assertCreateRejected(
        request: CreateServiceRequest,
        expectedReason: String
    ) {
        val ex = assertFailsWith<InvalidRequestException> {
            service.createService(request, mockDecodedToken)
        }

        assertEquals(expectedReason, ex.message)
        verify(exactly = 0) {
            mockServiceCatalogRepository.addService(any(), any())
        }
    }

    private fun validCreateRequest() = CreateServiceRequest(
        name = "Haircut",
        price = 13.0,
        durationMinutes = 30
    )

    @Test
    fun shouldRemoveRequestedService() {
        // Act
        service.deleteServiceCatalog(
            serviceId = SERVICE_ID,
            idToken = VALID_TOKEN
        )

        // Assert
        verify(exactly = 1) {
            mockServiceCatalogRepository.removeService(BUSINESS_ID, SERVICE_ID)
        }

        verify(exactly = 1) {
            mockFirebaseTokenService.verifyBusinessOwnership(
                mockDecodedToken,
                BUSINESS_ID
            )
        }
    }

    @Test
    fun shouldLogOnlyStartAndOutcomeAtInfo(output: CapturedOutput) {
        every {
            mockServiceCatalogRepository.removeService(BUSINESS_ID, FLOW_SERVICE_ID)
        } returns RemoveServiceResult.Removed

        val capturedBefore = output.all.length
        service.deleteServiceCatalog(serviceId = FLOW_SERVICE_ID, idToken = VALID_TOKEN)
        val flow = output.all.substring(capturedBefore)

        val started = flow.indexOf("Starting service deletion: serviceId=$FLOW_SERVICE_ID")
        val finished = flow.indexOf(
            "Service deleted: businessId=$BUSINESS_ID, serviceId=$FLOW_SERVICE_ID"
        )

        assertTrue(started >= 0, "Missing start log line")
        assertTrue(finished > started, "Missing or out-of-order completion log line")
        assertTrue(
            flow.lines().none { it.contains("Deleting service from Firestore") },
            "Debug detail must not be logged at INFO level"
        )
    }

    @Test
    fun shouldRejectDeletionWhenTokenIsInvalid() {
        // Arrange
        every {
            mockFirebaseTokenService.verifyToken(INVALID_TOKEN)
        } throws AuthenticationFailedException("Invalid Firebase ID token")

        // Act
        val ex = assertFailsWith<AuthenticationFailedException> {
            service.deleteServiceCatalog(
                serviceId = SERVICE_ID,
                idToken = INVALID_TOKEN
            )
        }

        // Assert
        assertEquals("Invalid Firebase ID token", ex.message)
        verify(exactly = 0) {
            mockServiceCatalogRepository.removeService(any(), any())
        }
    }

    @Test
    fun shouldRejectDeletionWhenAdminClaimIsMissingOrFalse() {
        // Arrange
        every {
            mockFirebaseTokenService.verifyAdminRole(mockDecodedToken)
        } throws BusinessAccessDeniedException(
            "User does not have admin privileges"
        )

        // Act
        val ex = assertFailsWith<BusinessAccessDeniedException> {
            service.deleteServiceCatalog(
                serviceId = SERVICE_ID,
                idToken = VALID_TOKEN
            )
        }

        // Assert
        assertEquals("User does not have admin privileges", ex.message)
        verify(exactly = 0) {
            mockFirebaseTokenService.verifyBusinessOwnership(any(), any())
        }
        verify(exactly = 0) {
            mockServiceCatalogRepository.removeService(any(), any())
        }
    }

    @Test
    fun shouldRejectDeletionWhenBusinessOwnershipDoesNotMatch() {
        // Arrange
        every {
            mockFirebaseTokenService.verifyBusinessOwnership(
                mockDecodedToken,
                BUSINESS_ID
            )
        } throws BusinessAccessDeniedException(
            "User does not own this business"
        )

        // Act
        val ex = assertFailsWith<BusinessAccessDeniedException> {
            service.deleteServiceCatalog(
                serviceId = SERVICE_ID,
                idToken = VALID_TOKEN
            )
        }

        // Assert
        assertEquals("User does not own this business", ex.message)
        verify(exactly = 0) {
            mockServiceCatalogRepository.removeService(any(), any())
        }
    }

    @Test
    fun shouldReturnNotFoundWhenBookableResourceIsMissing() {
        every {
            mockBookableResourceRepository.findByUid(USER_ID)
        } returns null

        val ex = assertFailsWith<BusinessResourceNotFoundException> {
            service.deleteServiceCatalog(
                serviceId = SERVICE_ID,
                idToken = VALID_TOKEN
            )
        }

        assertEquals("Bookable resource not found", ex.message)
    }

    @Test
    fun shouldReturnForbiddenWhenBusinessIdIsMissing() {
        every {
            mockBookableResourceRepository.findByUid(USER_ID)
        } returns BookableResource(businessId = null)

        val ex = assertFailsWith<BusinessAccessDeniedException> {
            service.deleteServiceCatalog(
                serviceId = SERVICE_ID,
                idToken = VALID_TOKEN
            )
        }

        assertEquals("Business ID not found", ex.message)
    }

    @Test
    fun shouldReturnNotFoundWhenCatalogIsMissing() {
        assertRemoveServiceFailure(
            result = RemoveServiceResult.CatalogNotFound,
            expectedType = BusinessResourceNotFoundException::class,
            expectedReason = "Service catalog not found"
        )
    }

    @Test
    fun shouldReturnNotFoundWhenServiceIsMissing() {
        assertRemoveServiceFailure(
            result = RemoveServiceResult.ServiceNotFound,
            expectedType = BusinessResourceNotFoundException::class,
            expectedReason = "Service not found"
        )
    }

    @Test
    fun shouldReturnInternalServerErrorWhenCatalogIsInvalid() {
        val cause = IllegalArgumentException("Service catalog is not a list")

        every {
            mockServiceCatalogRepository.removeService(BUSINESS_ID, SERVICE_ID)
        } returns RemoveServiceResult.InvalidCatalog(cause)

        val ex = assertFailsWith<IllegalStateException> {
            service.deleteServiceCatalog(
                serviceId = SERVICE_ID,
                idToken = VALID_TOKEN
            )
        }

        assertEquals("Invalid service catalog", ex.message)
        assertEquals(cause, ex.cause)
    }

    private fun assertRemoveServiceFailure(
        result: RemoveServiceResult,
        expectedType: KClass<out BusinessException>,
        expectedReason: String
    ) {
        every {
            mockServiceCatalogRepository.removeService(BUSINESS_ID, SERVICE_ID)
        } returns result

        val ex = assertFailsWith(expectedType) {
            service.deleteServiceCatalog(
                serviceId = SERVICE_ID,
                idToken = VALID_TOKEN
            )
        }

        assertEquals(expectedReason, ex.message)
    }

    @Test
    fun shouldReturnServiceSummariesForBusiness() {
        // Arrange
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            ServiceItem(id = SERVICE_ID, name = "Haircut", price = 13),
            ServiceItem(id = "service-2", name = "Beard", price = 8)
        )

        // Act
        val summaries = service.getServiceCatalogByBusinessId(BUSINESS_ID)

        // Assert
        assertEquals(
            listOf(
                ServiceCatalogResponse(id = SERVICE_ID, name = "Haircut", price = 13),
                ServiceCatalogResponse(id = "service-2", name = "Beard", price = 8)
            ),
            summaries
        )
    }

    @Test
    fun shouldSkipServicesWithoutNameOrPrice() {
        // Arrange
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            ServiceItem(id = "no-name", price = 13),
            ServiceItem(id = "no-price", name = "Beard"),
            ServiceItem(id = SERVICE_ID, name = "Haircut", price = 13)
        )

        // Act
        val summaries = service.getServiceCatalogByBusinessId(BUSINESS_ID)

        // Assert
        assertEquals(
            listOf(ServiceCatalogResponse(id = SERVICE_ID, name = "Haircut", price = 13)),
            summaries
        )
    }

    @Test
    fun shouldThrowNotFoundWhenServiceCatalogDoesNotExist() {
        // Arrange
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns null

        // Act & Assert
        assertFailsWith<BusinessResourceNotFoundException> {
            service.getServiceCatalogByBusinessId(BUSINESS_ID)
        }
    }

    @Test
    fun shouldThrowNotFoundWhenCatalogHasNoServices() {
        // Arrange
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns emptyList()

        // Act & Assert
        assertFailsWith<BusinessResourceNotFoundException> {
            service.getServiceCatalogByBusinessId(BUSINESS_ID)
        }
    }

    @Test
    fun shouldRejectBlankBusinessIdWhenFetchingCatalog() {
        // Act & Assert
        assertFailsWith<InvalidRequestException> {
            service.getServiceCatalogByBusinessId("   ")
        }

        verify(exactly = 0) {
            mockServiceCatalogRepository.findByBusinessId(any())
        }
    }

    @Test
    fun shouldReturnAdminServicesWithColorForBusiness() {
        // Arrange
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            ServiceItem(
                id = SERVICE_ID,
                name = "Haircut",
                color = "blue",
                durationMinutes = 30,
                price = 13
            ),
            ServiceItem(
                id = "service-2",
                name = "Beard",
                color = "green",
                durationMinutes = 15,
                price = 8
            )
        )

        // Act
        val services = service.getServiceCatalogAdmin(VALID_TOKEN)

        // Assert
        assertEquals(
            listOf(
                ServiceCatalogAdminResponse(
                    id = SERVICE_ID,
                    name = "Haircut",
                    color = "blue",
                    durationMinutes = 30,
                    price = 13
                ),
                ServiceCatalogAdminResponse(
                    id = "service-2",
                    name = "Beard",
                    color = "green",
                    durationMinutes = 15,
                    price = 8
                )
            ),
            services
        )
    }

    @Test
    fun shouldVerifyAdminRoleAndOwnershipWhenFetchingAdminCatalog() {
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            ServiceItem(
                id = SERVICE_ID,
                name = "Haircut",
                color = "blue",
                durationMinutes = 30,
                price = 13
            )
        )

        service.getServiceCatalogAdmin(VALID_TOKEN)

        verify(exactly = 1) {
            mockFirebaseTokenService.verifyAdminRole(mockDecodedToken)
        }
        verify(exactly = 1) {
            mockFirebaseTokenService.verifyBusinessOwnership(
                mockDecodedToken,
                BUSINESS_ID
            )
        }
    }

    @Test
    fun shouldSkipAdminServicesMissingRequiredFields() {
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns listOf(
            ServiceItem(
                id = "no-color",
                name = "Haircut",
                durationMinutes = 30,
                price = 13
            ),
            ServiceItem(
                id = SERVICE_ID,
                name = "Beard",
                color = "green",
                durationMinutes = 15,
                price = 8
            )
        )

        val services = service.getServiceCatalogAdmin(VALID_TOKEN)

        assertEquals(
            listOf(
                ServiceCatalogAdminResponse(
                    id = SERVICE_ID,
                    name = "Beard",
                    color = "green",
                    durationMinutes = 15,
                    price = 8
                )
            ),
            services
        )
    }

    @Test
    fun shouldThrowNotFoundWhenAdminCatalogDoesNotExist() {
        every {
            mockServiceCatalogRepository.findByBusinessId(BUSINESS_ID)
        } returns null

        assertFailsWith<BusinessResourceNotFoundException> {
            service.getServiceCatalogAdmin(VALID_TOKEN)
        }
    }

    private fun mockAuthentication() {
        every {
            mockFirebaseTokenService.verifyToken(VALID_TOKEN)
        } returns mockDecodedToken

        every { mockDecodedToken.uid } returns USER_ID

        every {
            mockFirebaseTokenService.verifyAdminRole(mockDecodedToken)
        } just runs

        every {
            mockFirebaseTokenService.verifyBusinessOwnership(
                mockDecodedToken,
                BUSINESS_ID
            )
        } just runs
    }

    private companion object {
        const val BUSINESS_ID = "business-123"
        const val USER_ID = "user-123"
        const val SERVICE_ID = "service-1"
        const val FLOW_SERVICE_ID = "service-flow-1"
        const val VALID_TOKEN = "valid-token"
        const val INVALID_TOKEN = "invalid-token"

        val FRONTEND_SERVICE_COLORS = listOf(
            "blue",
            "green",
            "purple",
            "rose",
            "orange",
            "teal",
            "amber",
            "slate"
        )
    }
}
