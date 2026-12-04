package pt.simplebooking.mapper.dto

import org.mapstruct.Mapper
import org.mapstruct.Mapping
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.bo.Booking
import pt.simplebooking.models.dto.response.CalendarBookingResponse

@Mapper(componentModel = "spring", imports = [java.util.Objects::class])
interface CalendarBookingResponseMapper {
    @Mapping(
        target = "id",
        expression = "java(Objects.requireNonNull(booking.getId(), \"Booking ID is missing\"))"
    )
    @Mapping(
        target = "resourceId",
        expression = "java(Objects.requireNonNull(resource.getId(), \"Resource ID is missing\"))"
    )
    @Mapping(
        target = "resourceName",
        source = "resource.name"
    )
    @Mapping(
        target = "endAt",
        expression = "java(Objects.requireNonNull(booking.getEndAt(), \"Booking end time is missing\"))"
    )
    @Mapping(target = "serviceColor", source = "serviceColor")
    fun toDTO(
        booking: Booking,
        resource: BookableResource,
        serviceColor: String?
    ): CalendarBookingResponse
}
