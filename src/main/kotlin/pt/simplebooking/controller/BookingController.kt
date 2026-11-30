package pt.simplebooking.controller

import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.models.dto.response.CreateBookingResponse
import pt.simplebooking.service.BookingService
import pt.simplebooking.service.FirebaseTokenService
import pt.simplebooking.service.TurnstileService

@RestController
class BookingController(
    private val firebaseTokenService: FirebaseTokenService,
    private val bookingService: BookingService,
    private val turnstileService: TurnstileService
) {

    @PostMapping("/booking/create")
    fun createBookingUser(
        @RequestBody request: CreateBookingRequest
    ): ResponseEntity<CreateBookingResponse>{
        turnstileService.verify(request.turnstileToken)
        return ResponseEntity.ok(bookingService.createBookingUser(request))
    }

    @PostMapping("/booking/create-admin")
    fun createBookingAdmin(
        @RequestBody request: AdminCreateBookingRequest,
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<CreateBookingResponse> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)
        return ResponseEntity.ok(
            bookingService.createBookingAdmin(
                data = request,
                decodedToken = decodedToken
            )
        )
    }
}
