package pt.simplebooking.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.models.dto.response.CreateBookingResponse
import pt.simplebooking.service.BookingService

@RestController
class BookingController(
    private val bookingService: BookingService
) {

    @PostMapping("/booking/create")
    fun createBookingUser(
        @RequestBody request: CreateBookingRequest
    ): ResponseEntity<CreateBookingResponse> =
        ResponseEntity.ok(bookingService.createBookingUser(request))

    @PostMapping("/booking/create-admin")
    fun createBookingAdmin(
        @RequestBody request: AdminCreateBookingRequest
    ): ResponseEntity<CreateBookingResponse> =
        ResponseEntity.ok(bookingService.createBookingAdmin(request))
}
