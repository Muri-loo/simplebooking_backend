package pt.simplebooking.service

import org.springframework.stereotype.Service
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.repository.BookableResourceRepository

@Service
class BookableResourceService(
    private val bookableResourceRepository: BookableResourceRepository,
    private val storageUrlService: StorageUrlService
) {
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
