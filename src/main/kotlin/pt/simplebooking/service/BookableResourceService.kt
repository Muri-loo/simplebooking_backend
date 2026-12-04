package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import org.springframework.stereotype.Service
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.BookableResourceEditableField
import pt.simplebooking.models.dto.request.EditBookableResourceRequest
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.repository.BookableResourceRepository
import pt.simplebooking.utils.ScheduleHelper

@Service
class BookableResourceService(
    private val bookableResourceRepository: BookableResourceRepository,
    private val firebaseTokenService: FirebaseTokenService,
    private val storageUrlService: StorageUrlService
) {
    fun editBookableResource(
        resourceId: String,
        decodedToken: FirebaseToken,
        request: EditBookableResourceRequest
    ) {
        validateEditRequest(resourceId, request)

        firebaseTokenService.verifyAdminRole(decodedToken)

        val resource = bookableResourceRepository.findById(resourceId)
            ?: throw BusinessResourceNotFoundException(
                "Bookable resource with ID $resourceId not found"
            )

        val businessId = resource.businessId
            ?: throw BusinessAccessDeniedException("Business ID not found")
        firebaseTokenService.verifyBusinessOwnership(decodedToken, businessId)
        ensureResourceIsActive(resourceId, resource)

        val updatedResource = resource.copy(
            name = request.name ?: resource.name,
            photoUrl = request.photoUrl ?: resource.photoUrl,
            schedule = request.schedule ?: resource.schedule
        )
        val updatedFields = buildSet {
            if (request.name != null) add(BookableResourceEditableField.NAME)
            if (request.photoUrl != null) add(BookableResourceEditableField.PHOTO_URL)
            if (request.schedule != null) add(BookableResourceEditableField.SCHEDULE)
        }
        bookableResourceRepository.save(updatedResource, updatedFields)
    }

    private fun validateEditRequest(resourceId: String, request: EditBookableResourceRequest) {
        val validationMessage = when {
            resourceId.isBlank() -> "Resource ID must not be blank"
            request.name == null && request.photoUrl == null && request.schedule == null ->
                "At least one resource field must be provided"
            request.name != null && request.name.isBlank() -> "Resource name must not be blank"
            else -> null
        }

        if (validationMessage != null) {
            throw InvalidRequestException(validationMessage)
        }

        request.schedule?.let { ScheduleHelper.validate(it) }
    }

    private fun ensureResourceIsActive(resourceId: String, resource: BookableResource) {
        if (resource.deletedAt != null) {
            throw BusinessResourceNotFoundException(
                "Bookable resource with ID $resourceId not found"
            )
        }
    }

    fun getBookableResourcesByBusinessId(businessId: String): List<BookableResourceResponse> {
        if (businessId.isBlank()) {
            throw InvalidRequestException("Business ID must not be blank")
        }

        return bookableResourceRepository.findByBusinessId(businessId)
            .mapNotNull { resource ->
                val id = resource.id ?: return@mapNotNull null
                val name = resource.name ?: return@mapNotNull null
                BookableResourceResponse(
                    id = id,
                    name = name,
                    photoUrl = resource.photoUrl?.let(storageUrlService::resolve)
                )
            }
            .ifEmpty {
                throw BusinessResourceNotFoundException(
                    "No bookable resources found for business ID: $businessId"
                )
            }
    }
}
