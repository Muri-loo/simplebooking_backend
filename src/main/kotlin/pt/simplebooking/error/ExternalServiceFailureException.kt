package pt.simplebooking.error

class ExternalServiceFailureException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
