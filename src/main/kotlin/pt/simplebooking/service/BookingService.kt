package pt.simplebooking.service

import org.springframework.stereotype.Service
import pt.simplebooking.models.dto.request.AdminCreateBookingRequest
import pt.simplebooking.models.dto.request.CreateBookingRequest
import pt.simplebooking.models.dto.response.CreateBookingResponse
import pt.simplebooking.repository.BookableResourceRepository

@Service
class BookingService(
    private val bookableResourceRepository: BookableResourceRepository,
    private val turnstileService: TurnstileService
) {
    @Suppress("UnusedParameter")
    fun createBookingAdmin(data: AdminCreateBookingRequest): CreateBookingResponse {
        return CreateBookingResponse(
            bookingId = " TODO()",
            status = ""
        )
    }

    fun createBookingUser(data: CreateBookingRequest): CreateBookingResponse {
        turnstileService.verify(data.turnstileToken)

        return CreateBookingResponse(
            bookingId = " TODO()",
            status = ""
        )
    }
}
