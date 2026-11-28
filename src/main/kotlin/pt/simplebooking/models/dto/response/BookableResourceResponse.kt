package pt.simplebooking.models.dto.response

data class BookableResourceResponse(
    val id: String,
    val name: String,
    val photoUrl: String? = null
)
