package pt.simplebooking.mapper.dto

import org.mapstruct.Mapper
import org.mapstruct.Mapping
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.models.dto.response.BusinessClosureResponse

@Mapper(componentModel = "spring", imports = [java.util.Objects::class])
interface BusinessClosureResponseMapper : BaseMapper<BusinessClosure, BusinessClosureResponse> {

    @Mapping(
        target = "id",
        expression = "java(Objects.requireNonNull(bo.getId(), \"Business closure ID is missing\"))"
    )
    override fun toDTO(bo: BusinessClosure): BusinessClosureResponse
}
