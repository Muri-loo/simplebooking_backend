package pt.simplebooking.controller

import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.config.AppLogger
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.models.dto.response.AvailableSlotsResponse
import pt.simplebooking.models.dto.response.CreateBookingResponse
import pt.simplebooking.service.BookingService
import pt.simplebooking.service.FirebaseTokenService
import pt.simplebooking.service.TurnstileService
import java.time.LocalDate

@RestController
class BookingController(
    private val firebaseTokenService: FirebaseTokenService,
    private val bookingService: BookingService,
    private val turnstileService: TurnstileService
) {

    private val logger = AppLogger.getLogger(BookingController::class.java)

    @GetMapping("/booking/available-slots")
    fun getAvailableSlotsForResourceOnDate(
        @RequestParam resourceId: String,
        @RequestParam serviceId: String,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate
    ): ResponseEntity<AvailableSlotsResponse> =
        ResponseEntity.ok(
            bookingService.getAvailableSlotsForResourceOnDate(resourceId, serviceId, date)
        )

    @PostMapping("/booking/create")
    fun createBookingUser(
        @RequestBody request: CreateBookingRequest
    ): ResponseEntity<CreateBookingResponse> {
        val startedAt = System.nanoTime()
        turnstileService.verify(request.turnstileToken)
        val verifiedAt = System.nanoTime()
        val response = bookingService.createBookingUser(request)
        val finishedAt = System.nanoTime()

        logger.info(
            "createBooking request stages: turnstile={} ms, booking={} ms, total={} ms",
            millisBetween(startedAt, verifiedAt),
            millisBetween(verifiedAt, finishedAt),
            millisBetween(startedAt, finishedAt)
        )
        return ResponseEntity.ok(response)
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

    @DeleteMapping("/booking/{bookingId}")
    fun deleteBooking(
        @PathVariable("bookingId") bookingId: String,
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<Void> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)
        bookingService.deleteBooking(bookingId, decodedToken)
        return ResponseEntity.noContent().build()
    }

    private fun millisBetween(from: Long, to: Long): Long =
        (to - from) / NANOS_PER_MILLISECOND

    private companion object {
        const val NANOS_PER_MILLISECOND = 1_000_000L
    }
}
