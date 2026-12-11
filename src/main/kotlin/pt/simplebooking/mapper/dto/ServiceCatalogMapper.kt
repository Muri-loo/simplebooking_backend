package pt.simplebooking.mapper.dto

import org.mapstruct.Mapper
import org.mapstruct.Mapping
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.models.dto.response.ServiceCatalogAdminResponse
import pt.simplebooking.models.dto.response.ServiceCatalogResponse

@Mapper(componentModel = "spring")
interface ServiceCatalogMapper : BaseMapper<ServiceItem, ServiceCatalogResponse> {

    @Mapping(target = "price", expression = "java(bo.getPrice().intValue())")
    override fun toDTO(bo: ServiceItem): ServiceCatalogResponse

    @Mapping(target = "price", expression = "java(bo.getPrice().intValue())")
    fun toAdminDTO(bo: ServiceItem): ServiceCatalogAdminResponse
}
