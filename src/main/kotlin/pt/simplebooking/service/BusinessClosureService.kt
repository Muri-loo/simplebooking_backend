package pt.simplebooking.service

import com.google.firebase.auth.FirebaseToken
import org.springframework.stereotype.Service
import pt.simplebooking.error.BusinessResourceNotFoundException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.mapper.dto.BusinessClosureResponseMapper
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.models.dto.request.CreateBusinessClosureRequest
import pt.simplebooking.models.dto.response.BusinessClosureResponse
import pt.simplebooking.repository.BusinessClosureRepository

@Service
class BusinessClosureService(
    private val businessClosureRepository: BusinessClosureRepository,
    private val businessClosureResponseMapper: BusinessClosureResponseMapper,
    private val firebaseTokenService: FirebaseTokenService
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

    fun createBusinessClosure(
        request: CreateBusinessClosureRequest,
        decodedToken: FirebaseToken
    ): BusinessClosureResponse {
        validateCreateRequest(request)

        firebaseTokenService.verifyAdminRole(decodedToken)
        firebaseTokenService.verifyBusinessOwnership(decodedToken, request.businessId)

        val closure = businessClosureRepository.create(
            BusinessClosure(
                businessId = request.businessId,
                name = request.name,
                startDate = request.startDate,
                endDate = request.endDate
            )
        )

        return businessClosureResponseMapper.toDTO(closure)
    }

    fun deleteBusinessClosure(closureId: String, decodedToken: FirebaseToken) {
        firebaseTokenService.verifyAdminRole(decodedToken)
        if (closureId.isBlank()) {
            throw InvalidRequestException("Business closure ID must not be blank")
        }
        val businessId = requireOwnedBusinessId(closureId)
        firebaseTokenService.verifyBusinessOwnership(decodedToken, businessId)
        businessClosureRepository.delete(closureId)
    }

    private fun requireOwnedBusinessId(closureId: String): String =
        businessClosureRepository.findById(closureId)?.businessId
            ?: throw BusinessResourceNotFoundException(
                "Business closure with ID '$closureId' does not exist"
            )

    private fun validateCreateRequest(request: CreateBusinessClosureRequest) {
        val validationMessage = when {
            request.name != null && request.name.isBlank() ->
                "Business closure name must not be blank"
            request.endDate != null && request.endDate.isBefore(request.startDate) ->
                "Business closure end date must not be before start date"
            else -> null
        }

        if (validationMessage != null) {
            throw InvalidRequestException(validationMessage)
        }
    }
}
