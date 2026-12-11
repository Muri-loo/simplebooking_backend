package pt.simplebooking.service

import org.springframework.stereotype.Service
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.AvailabilityExceptionResponseMapper
import pt.simplebooking.models.dto.response.AvailabilityExceptionResponse
import pt.simplebooking.repository.AvailabilityExceptionRepository

@Service
class AvailabilityExceptionService(
    private val availabilityExceptionRepository: AvailabilityExceptionRepository,
    private val availabilityExceptionResponseMapper: AvailabilityExceptionResponseMapper
) {

    fun getAvailabilityExceptionsByBusinessId(
        businessId: String
    ): List<AvailabilityExceptionResponse> {
        if (businessId.isBlank()) {
            throw InvalidRequestException("Business ID must not be blank")
        }

        return availabilityExceptionRepository.findByBusinessId(businessId)
            .mapNotNull { exception ->
                if (exception.id == null) return@mapNotNull null
                availabilityExceptionResponseMapper.toDTO(exception)
            }
    }
}
