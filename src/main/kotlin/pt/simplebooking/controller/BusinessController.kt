package pt.simplebooking.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.response.BusinessDetailsResponse
import pt.simplebooking.service.BusinessService

@RestController
class BusinessController(
    private val businessService: BusinessService
) {

    @GetMapping("/business/{slug}")
    fun getBusinessBySlug(
        @PathVariable slug: String
    ): ResponseEntity<BusinessDetailsResponse> =
        ResponseEntity.ok(businessService.getBusinessBySlug(slug))
}
