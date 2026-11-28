package pt.simplebooking.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.response.BookableResourceResponse
import pt.simplebooking.service.BookableResourceService

@RestController
class BookableResourceController(
    private val bookableResourceService: BookableResourceService
) {
    @GetMapping("/bookable-resources/{businessId}")
    fun getBookableResourcesByBusinessId(
        @PathVariable("businessId") businessId: String
    ): ResponseEntity<List<BookableResourceResponse>> =
        ResponseEntity.ok(
            bookableResourceService.getBookableResourcesByBusinessId(businessId)
        )
}
