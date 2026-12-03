package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import org.springframework.stereotype.Service
import pt.simplebooking.error.BusinessAccessDeniedException
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.dto.request.EditBookableResourceRequest
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.repository.BookableResourceRepository

@Service
class BookableResourceService(
    private val bookableResourceRepository: BookableResourceRepository,
    private val firebaseTokenService: FirebaseTokenService
) {
    fun editBookableResource(
        resourceId: String,
        decodedToken: FirebaseToken,
        request: EditBookableResourceRequest
    ) {
        if (resourceId.isBlank()) {
            throw InvalidRequestException("Resource ID must not be blank")
        }
        if (request.name == null && request.photoUrl == null && request.schedule == null) {
            throw InvalidRequestException("At least one resource field must be provided")
        }
        if (request.name != null && request.name.isBlank()) {
            throw InvalidRequestException("Resource name must not be blank")
        }

        firebaseTokenService.verifyAdminRole(decodedToken)

        val resource = bookableResourceRepository.findById(resourceId)
            ?: throw BusinessResourceNotFoundException(
                "Bookable resource with ID $resourceId not found"
            )

        val businessId = resource.businessId
            ?: throw BusinessAccessDeniedException("Business ID not found")
        firebaseTokenService.verifyBusinessOwnership(decodedToken, businessId)

        if (resource.deletedAt != null) {
            throw BusinessResourceNotFoundException(
                "Bookable resource with ID $resourceId not found"
            )
        }

        val updatedResource = resource.copy(
            name = request.name ?: resource.name,
            photoUrl = request.photoUrl ?: resource.photoUrl,
            schedule = request.schedule ?: resource.schedule
        )
        bookableResourceRepository.save(updatedResource)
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
                    photoUrl = resource.photoUrl
                )
            }
            .ifEmpty {
                throw BusinessResourceNotFoundException(
                    "No bookable resources found for business ID: $businessId"
                )
            }
    }
}
