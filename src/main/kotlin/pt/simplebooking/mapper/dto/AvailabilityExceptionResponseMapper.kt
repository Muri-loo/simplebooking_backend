package pt.simplebooking.mapper.dto

import org.mapstruct.Mapper
import org.mapstruct.Mapping
import pt.simplebooking.models.bo.AvailabilityException
import pt.simplebooking.models.dto.response.AvailabilityExceptionResponse

@Mapper(componentModel = "spring", imports = [java.util.Objects::class])
interface AvailabilityExceptionResponseMapper :
    BaseMapper<AvailabilityException, AvailabilityExceptionResponse> {

    @Mapping(
        target = "id",
        expression =
        "java(Objects.requireNonNull(bo.getId(), \"Availability exception ID is missing\"))"
    )
    override fun toDTO(bo: AvailabilityException): AvailabilityExceptionResponse
}
