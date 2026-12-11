package pt.simplebooking.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.response.BusinessClosureResponse
import pt.simplebooking.service.BusinessClosureService

@RestController
class BusinessClosureController(
    private val businessClosureService: BusinessClosureService
) {

    @GetMapping("/business-closures/{businessId}")
    fun getBusinessClosuresByBusinessId(
        @PathVariable("businessId") businessId: String
    ): ResponseEntity<List<BusinessClosureResponse>> =
        ResponseEntity.ok(
            businessClosureService.getBusinessClosuresByBusinessId(businessId)
        )
}
