package pt.simplebooking.mapper.dto

import org.mapstruct.Mapper
import org.mapstruct.Mapping
import pt.simplebooking.models.bo.AvailabilityException
import pt.simplebooking.models.bo.BookableResource
import pt.simplebooking.models.dto.response.CalendarExceptionResponse

@Mapper(componentModel = "spring", imports = [java.util.Objects::class])
interface CalendarExceptionResponseMapper {
    @Mapping(
        target = "id",
        expression = "java(Objects.requireNonNull(exception.getId(), \"Exception ID is missing\"))"
    )
    @Mapping(
        target = "resourceId",
        expression = "java(Objects.requireNonNull(resource.getId(), \"Resource ID is missing\"))"
    )
    @Mapping(
        target = "startAt",
        expression = "java(Objects.requireNonNull(exception.getStartAt(), \"Exception start time is missing\"))"
    )
    @Mapping(
        target = "endAt",
        expression = "java(Objects.requireNonNull(exception.getEndAt(), \"Exception end time is missing\"))"
    )
    @Mapping(
        target = "resourceName",
        source = "resource.name"
    )
    fun toDTO(
        exception: AvailabilityException,
        resource: BookableResource
    ): CalendarExceptionResponse
}
