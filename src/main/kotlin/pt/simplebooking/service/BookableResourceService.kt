package pt.simplebooking.service

import org.springframework.stereotype.Service
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.bo.BookableResourceSummary
import pt.simplebooking.repository.BookableResourceRepository

@Service
class BookableResourceService(
    private val bookableResourceRepository: BookableResourceRepository
) {
    fun getBookableResourcesByBusinessId(businessId: String): List<BookableResourceSummary> {
        if (businessId.isBlank()) {
            throw InvalidRequestException("Business ID must not be blank")
        }

        return bookableResourceRepository.findByBusinessId(businessId)
            .map { resource ->
                BookableResourceSummary(
                    id = resource.id,
                    name = resource.name,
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
