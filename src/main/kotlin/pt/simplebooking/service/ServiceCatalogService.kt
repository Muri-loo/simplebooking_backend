package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import org.springframework.stereotype.Service
import pt.simplebooking.config.AppLogger
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.ServiceCatalogMapper
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.dto.request.CreateServiceRequest
import pt.simplebooking.models.dto.response.ServiceCatalogAdminResponse
import pt.simplebooking.models.dto.response.ServiceCatalogResponse
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.RemoveServiceResult
import pt.simplebooking.repository.ServiceCatalogRepository
import pt.simplebooking.utils.ServiceCatalogHelper
import java.util.UUID

@Service
class ServiceCatalogService(
    private val firebaseTokenService: FirebaseTokenService,
    private val bookableResourceRepository: BookableResourceRepository,
    private val serviceCatalogRepository: ServiceCatalogRepository,
    private val serviceCatalogMapper: ServiceCatalogMapper
) {

    private val logger = AppLogger.getLogger(ServiceCatalogService::class.java)

    fun getServiceCatalogByBusinessId(businessId: String): List<ServiceCatalogResponse> {
        logger.debug("Fetching service catalog for businessId={}", businessId)

        if (businessId.isBlank()) {
            throw InvalidRequestException("Business ID must not be blank")
        }

        val services = serviceCatalogRepository.findByBusinessId(businessId)
            .orEmpty()
            .filter { service ->
                service.id != null && service.name != null && service.price != null
            }
            .map(serviceCatalogMapper::toDTO)

        return services.ifEmpty {
            throw BusinessResourceNotFoundException(
                "No service catalog found for business ID: $businessId"
            )
        }
    }

    fun getServiceCatalogAdmin(idToken: String): List<ServiceCatalogAdminResponse> {
        val decodedToken = firebaseTokenService.verifyToken(idToken)

        firebaseTokenService.verifyAdminRole(decodedToken)

        val businessId = findBusinessId(decodedToken.uid)

        firebaseTokenService.verifyBusinessOwnership(
            decodedToken = decodedToken,
            businessId = businessId
        )

        logger.debug("Fetching admin service catalog for businessId={}", businessId)

        val services = serviceCatalogRepository.findByBusinessId(businessId)
            .orEmpty()
            .filter { service ->
                service.id != null &&
                    service.name != null &&
                    service.color != null &&
                    service.durationMinutes != null &&
                    service.price != null
            }
            .map(serviceCatalogMapper::toAdminDTO)

        return services.ifEmpty {
            throw BusinessResourceNotFoundException(
                "No service catalog found for business ID: $businessId"
            )
        }
    }

    fun createService(
        request: CreateServiceRequest,
        decodedToken: FirebaseToken
    ) {
        logger.info("Starting service creation: name={}", request.name)

        ServiceCatalogHelper.validate(request)
        firebaseTokenService.verifyAdminRole(decodedToken)

        val businessId = findBusinessId(decodedToken.uid)

        firebaseTokenService.verifyBusinessOwnership(
            decodedToken = decodedToken,
            businessId = businessId
        )

        val service = ServiceItem(
            id = UUID.randomUUID().toString(),
            name = request.name.trim(),
            color = request.color ?: ServiceCatalogHelper.DEFAULT_COLOR,
            durationMinutes = request.durationMinutes,
            price = request.price
        )

        addService(businessId, service)
    }

    fun deleteServiceCatalog(serviceId: String, idToken: String) {
        logger.info("Starting service deletion: serviceId={}", serviceId)

        val decodedToken = firebaseTokenService.verifyToken(idToken)

        firebaseTokenService.verifyAdminRole(decodedToken)

        val businessId = findBusinessId(decodedToken.uid)

        firebaseTokenService.verifyBusinessOwnership(
            decodedToken = decodedToken,
            businessId = businessId
        )

        removeService(businessId, serviceId)
        logger.info("Service deleted: businessId={}, serviceId={}", businessId, serviceId)
    }

    private fun findBusinessId(uid: String): String {
        val resource = bookableResourceRepository.findByUid(uid)
            ?: throw BusinessResourceNotFoundException(
                "Bookable resource not found"
            )

        return resource.businessId
            ?: throw BusinessAccessDeniedException(
                "Business ID not found"
            )
    }

    private fun addService(businessId: String, service: ServiceItem) {
        logger.debug(
            "Adding service to Firestore: businessId={}, serviceId={}",
            businessId,
            service.id
        )

        serviceCatalogRepository.addService(businessId, service)
    }

    private fun removeService(businessId: String, serviceId: String) {
        logger.debug(
            "Deleting service from Firestore: businessId={}, serviceId={}",
            businessId,
            serviceId
        )
        val failure = serviceCatalogRepository
            .removeService(businessId, serviceId)
            .toException()

        if (failure != null) {
            throw failure
        }
    }

    private fun RemoveServiceResult.toException(): RuntimeException? =
        when (this) {
            RemoveServiceResult.Removed -> null
            RemoveServiceResult.CatalogNotFound ->
                BusinessResourceNotFoundException("Service catalog not found")

            RemoveServiceResult.BusinessMismatch ->
                BusinessAccessDeniedException(
                    "Service catalog does not belong to this business"
                )

            RemoveServiceResult.ServiceNotFound ->
                BusinessResourceNotFoundException("Service not found")

            is RemoveServiceResult.InvalidCatalog ->
                IllegalStateException("Invalid service catalog", cause)
        }
}
