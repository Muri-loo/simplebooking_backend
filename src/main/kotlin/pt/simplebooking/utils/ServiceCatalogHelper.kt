package pt.simplebooking.utils

import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.dto.request.CreateServiceRequest

object ServiceCatalogHelper {
    const val DEFAULT_COLOR = "blue"

    private const val MIN_DURATION_MINUTES = 15
    private const val MAX_DURATION_MINUTES = 120
    private const val DURATION_STEP_MINUTES = 15

    private val SUPPORTED_COLORS = setOf(
        "blue",
        "green",
        "purple",
        "rose",
        "orange",
        "teal",
        "amber",
        "slate"
    )

    fun validate(request: CreateServiceRequest) {
        val validationMessage = when {
            request.name.isBlank() -> "Service name must not be blank"
            !request.price.isFinite() || request.price < 0 ->
                "Service price must be a number greater than or equal to zero"

            !isSupportedDuration(request.durationMinutes) ->
                "Service duration must be between 15 and 120 minutes in 15-minute increments"

            request.color != null && request.color !in SUPPORTED_COLORS ->
                "Service color is not supported"

            else -> null
        }

        if (validationMessage != null) {
            throw InvalidRequestException(validationMessage)
        }
    }

    private fun isSupportedDuration(durationMinutes: Int): Boolean =
        durationMinutes in MIN_DURATION_MINUTES..MAX_DURATION_MINUTES &&
            durationMinutes % DURATION_STEP_MINUTES == 0
}
