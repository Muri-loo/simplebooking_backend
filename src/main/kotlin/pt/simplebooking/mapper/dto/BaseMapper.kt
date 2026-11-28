package pt.simplebooking.mapper.dto

interface BaseMapper<BO, DTO> {
    fun toDTO(bo: BO): DTO
}
