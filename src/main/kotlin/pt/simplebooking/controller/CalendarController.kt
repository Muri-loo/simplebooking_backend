package pt.simplebooking.controller

import org.springframework.format.annotation.DateTimeFormat
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import pt.simplebooking.models.dto.response.CalendarSlotsResponse
import pt.simplebooking.service.CalendarService
import pt.simplebooking.service.FirebaseTokenService
import java.time.LocalDate

@RestController
class CalendarController(
    private val calendarService: CalendarService,
    private val firebaseTokenService: FirebaseTokenService
) {
    @GetMapping("/calendar/{businessId}")
    fun getCalendarForBusinessOnDate(
        @PathVariable businessId: String,
        @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) date: LocalDate,
        @RequestHeader("Authorization") authHeader: String
    ): ResponseEntity<CalendarSlotsResponse> {
        val idToken = firebaseTokenService.extractBearerToken(authHeader)
        val decodedToken = firebaseTokenService.verifyToken(idToken)
        return ResponseEntity.ok(
            calendarService.getCalendarForBusinessOnDate(
                businessId = businessId,
                date = date,
                decodedToken = decodedToken
            )
        )
    }
}
