package pt.simplebooking.service

import org.springframework.stereotype.Service
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.BusinessDetailsResponseMapper
import pt.simplebooking.models.dto.response.BusinessDetailsResponse
import pt.simplebooking.repository.BusinessClosureRepository
import pt.simplebooking.repository.BusinessRepository

@Service
class BusinessService(
    private val businessRepository: BusinessRepository,
    private val businessClosureRepository: BusinessClosureRepository,
    private val businessDetailsResponseMapper: BusinessDetailsResponseMapper,
    private val storageUrlService: StorageUrlService
) {

    fun getBusinessBySlug(slug: String): BusinessDetailsResponse {
        if (slug.isBlank()) {
            throw InvalidRequestException("Business slug must not be blank")
        }

        val business = businessRepository.findBySlug(slug)
            ?.takeIf { it.deletedAt == null }
            ?: throw BusinessResourceNotFoundException(
                "No business found for slug: $slug"
            )
        val businessClosures = businessClosureRepository.findByBusinessId(business.id)

        val response = businessDetailsResponseMapper.toDTO(
            business,
            businessClosures
        )
        return response.copy(
            imageUrl = response.imageUrl?.let(storageUrlService::resolve)
        )
    }
}
