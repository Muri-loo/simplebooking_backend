package pt.simplebooking.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.response.AvailabilityExceptionResponse
import pt.simplebooking.service.AvailabilityExceptionService
import pt.simplebooking.service.FirebaseTokenService

@RestController
class AvailabilityExceptionController(
    private val availabilityExceptionService: AvailabilityExceptionService,
    private val firebaseTokenService: FirebaseTokenService
) {

    @DeleteMapping("/availability-exceptions/{exceptionId}")
    fun deleteAvailabilityException(
        @PathVariable("exceptionId") exceptionId: String,
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<Void> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)
        availabilityExceptionService.deleteAvailabilityException(exceptionId, decodedToken)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/availability-exceptions/{businessId}")
    fun getAvailabilityExceptionsByBusinessId(
        @PathVariable("businessId") businessId: String,
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<List<AvailabilityExceptionResponse>> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)
        firebaseTokenService.verifyAdminRole(decodedToken)
        firebaseTokenService.verifyBusinessOwnership(decodedToken, businessId)
        return ResponseEntity.ok(
            availabilityExceptionService.getAvailabilityExceptionsByBusinessId(businessId)
        )
    }
}
