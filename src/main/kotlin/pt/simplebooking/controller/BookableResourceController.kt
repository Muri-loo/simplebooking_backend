package pt.simplebooking.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.request.EditBookableResourceRequest
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.service.FirebaseTokenService
import pt.simplebooking.service.BookableResourceService

@RestController
class BookableResourceController(
    private val bookableResourceService: BookableResourceService,
    private val firebaseTokenService: FirebaseTokenService
) {
    @PatchMapping("/bookable-resources/edit")
    fun editBookableResource(
        @RequestHeader("Authorization") authHeader: String,
        @RequestBody request: EditBookableResourceRequest
    ): ResponseEntity<Void> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)
        bookableResourceService.editBookableResource(
            request.resourceId,
            decodedToken,
            request
        )
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/bookable-resources/{businessId}")
    fun getBookableResourcesByBusinessId(
        @PathVariable("businessId") businessId: String
    ): ResponseEntity<List<BookableResourceResponse>> =
        ResponseEntity.ok(
            bookableResourceService.getBookableResourcesByBusinessId(businessId)
        )
}
