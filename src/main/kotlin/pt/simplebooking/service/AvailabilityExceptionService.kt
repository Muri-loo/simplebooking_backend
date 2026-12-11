package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import org.springframework.stereotype.Service
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.AvailabilityExceptionResponseMapper
import pt.simplebooking.models.dto.response.AvailabilityExceptionResponse
import pt.simplebooking.repository.AvailabilityExceptionRepository

@Service
class AvailabilityExceptionService(
    private val availabilityExceptionRepository: AvailabilityExceptionRepository,
    private val availabilityExceptionResponseMapper: AvailabilityExceptionResponseMapper,
    private val firebaseTokenService: FirebaseTokenService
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

    fun deleteAvailabilityException(
        exceptionId: String,
        decodedToken: FirebaseToken
    ) {
        firebaseTokenService.verifyAdminRole(decodedToken)

        if (exceptionId.isBlank()) {
            throw InvalidRequestException("Availability exception ID must not be blank")
        }

        val businessId = requireOwnedBusinessId(exceptionId)
        firebaseTokenService.verifyBusinessOwnership(decodedToken, businessId)
        availabilityExceptionRepository.delete(exceptionId)
    }

    private fun requireOwnedBusinessId(exceptionId: String): String {
        val exception = availabilityExceptionRepository.findById(exceptionId)
            ?: throw BusinessResourceNotFoundException(
                "Availability exception with ID '$exceptionId' does not exist"
            )

        return exception.businessId
            ?: throw BusinessResourceNotFoundException(
                "Business ID not found for availability exception $exceptionId"
            )
    }
}
