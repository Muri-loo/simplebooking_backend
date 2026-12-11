package pt.simplebooking.controller

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.request.CreateBusinessClosureRequest
import pt.simplebooking.models.dto.response.BusinessClosureResponse
import pt.simplebooking.service.BusinessClosureService
import pt.simplebooking.service.FirebaseTokenService

@RestController
class BusinessClosureController(
    private val businessClosureService: BusinessClosureService,
    private val firebaseTokenService: FirebaseTokenService
) {

    @GetMapping("/business-closures/{businessId}")
    fun getBusinessClosuresByBusinessId(
        @PathVariable("businessId") businessId: String
    ): ResponseEntity<List<BusinessClosureResponse>> =
        ResponseEntity.ok(
            businessClosureService.getBusinessClosuresByBusinessId(businessId)
        )

    @PostMapping("/business-closures")
    fun createBusinessClosure(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: CreateBusinessClosureRequest
    ): ResponseEntity<BusinessClosureResponse> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(
                businessClosureService.createBusinessClosure(
                    request = request,
                    decodedToken = decodedToken
                )
            )
    }

    @DeleteMapping("/business-closures/{closureId}")
    fun deleteBusinessClosure(
        @PathVariable("closureId") closureId: String,
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<Void> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)

        businessClosureService.deleteBusinessClosure(
            closureId = closureId,
            decodedToken = decodedToken
        )

        return ResponseEntity.noContent().build()
    }
}
