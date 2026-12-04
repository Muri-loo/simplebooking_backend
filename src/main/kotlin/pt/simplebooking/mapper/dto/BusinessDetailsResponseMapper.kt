package pt.simplebooking.mapper.dto

import org.mapstruct.Mapper
import org.mapstruct.Mapping
import pt.simplebooking.models.bo.BusinessClosure
import pt.simplebooking.models.bo.BusinessShop
import pt.simplebooking.models.dto.response.BusinessDetailsResponse
import pt.simplebooking.models.dto.response.BusinessClosureResponse

@Mapper(componentModel = "spring", imports = [java.util.Objects::class])
interface BusinessDetailsResponseMapper {

    @Mapping(
        target = "id",
        expression = "java(Objects.requireNonNull(businessShop.getId(), \"Business ID is missing\"))"
    )
    @Mapping(target = "weeklyClosedDays", source = "businessShop.closedDays")
    @Mapping(target = "businessClosures", source = "businessClosures")
    fun toDTO(
        businessShop: BusinessShop,
        businessClosures: List<BusinessClosure>
    ): BusinessDetailsResponse

    @Mapping(
        target = "id",
        expression = "java(Objects.requireNonNull(closure.getId(), \"Business closure ID is missing\"))"
    )
    @Mapping(
        target = "isPremium",
        source = "businessShop.premium"
    )
    fun toClosureDTO(closure: BusinessClosure): BusinessClosureResponse
}
