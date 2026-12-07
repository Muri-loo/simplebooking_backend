package pt.simplebooking.service

import org.springframework.stereotype.Service
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.BusinessClosureResponseMapper
import pt.simplebooking.models.dto.response.BusinessClosureResponse
import pt.simplebooking.repository.BusinessClosureRepository

@Service
class BusinessClosureService(
    private val businessClosureRepository: BusinessClosureRepository,
    private val businessClosureResponseMapper: BusinessClosureResponseMapper
) {

    fun getBusinessClosuresByBusinessId(businessId: String): List<BusinessClosureResponse> {
        if (businessId.isBlank()) {
            throw InvalidRequestException("Business ID must not be blank")
        }

        return businessClosureRepository.findByBusinessId(businessId)
            .mapNotNull { closure ->
                if (closure.id == null) return@mapNotNull null
                businessClosureResponseMapper.toDTO(closure)
            }
    }
}
