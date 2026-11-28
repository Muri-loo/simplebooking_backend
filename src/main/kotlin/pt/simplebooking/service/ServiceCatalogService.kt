package pt.simplebooking.service

import org.springframework.stereotype.Service
import pt.simplebooking.config.AppLogger
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.bo.ServiceItemSummary
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.repository.RemoveServiceResult
import pt.simplebooking.repository.ServiceCatalogRepository

@Service
class ServiceCatalogService(
    private val firebaseTokenService: FirebaseTokenService,
    private val bookableResourceRepository: BookableResourceRepository,
    private val serviceCatalogRepository: ServiceCatalogRepository
) {

    private val logger = AppLogger.getLogger(ServiceCatalogService::class.java)

    fun getServiceCatalogByBusinessId(businessId: String): List<ServiceItemSummary> {
        logger.debug("Fetching service catalog for businessId={}", businessId)

        if (businessId.isBlank()) {
            throw InvalidRequestException("Business ID must not be blank")
        }

        val services = serviceCatalogRepository.findByBusinessId(businessId)
            .orEmpty()
            .mapNotNull { service ->
                val id = service.id ?: return@mapNotNull null
                val name = service.name ?: return@mapNotNull null
                val price = service.price?.toInt() ?: return@mapNotNull null
                ServiceItemSummary(
                    id = id,
                    name = name,
                    price = price)
            }

        return services.ifEmpty {
            throw BusinessResourceNotFoundException(
                "No service catalog found for business ID: $businessId"
            )
        }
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
