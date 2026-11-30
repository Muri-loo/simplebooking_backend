package pt.simplebooking.service

import org.springframework.beans.factory.annotation.Value
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.util.LinkedMultiValueMap
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import pt.simplebooking.config.AppLogger
import pt.simplebooking.error.AuthenticationFailedException
import pt.simplebooking.error.ExternalServiceFailureException
import pt.simplebooking.error.InvalidRequestException
import pt.simplebooking.models.dto.response.TurnstileResponse

@Service
class TurnstileService(
    private val turnstileClient: RestClient,
    @Value("\${app.turnstile.secret-key}")
    private val secretKey: String
) {

    private val logger = AppLogger.getLogger(TurnstileService::class.java)

    fun verify(token: String) {
        requireToken(token)
        ensureVerified(requestVerification(token))
    }

    private fun requireToken(token: String) {
        if (token.isBlank()) {
            throw InvalidRequestException("Turnstile token is required")
        }
    }

    private fun requestVerification(token: String): TurnstileResponse? {
        return try {
            turnstileClient.post()
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(verificationRequest(token))
                .retrieve()
                .body(TurnstileResponse::class.java)
        } catch (ex: RestClientException) {
            logger.error("Turnstile verification request failed", ex)
            throw ExternalServiceFailureException(
                "Turnstile verification is unavailable",
                ex
            )
        }
    }

    private fun ensureVerified(response: TurnstileResponse?) {
        if (response?.success != true) {
            logger.warn(
                "Turnstile rejected the token: errorCodes={}",
                response?.errorCodes
            )
            throw AuthenticationFailedException("Turnstile verification failed")
        }
    }

    private fun verificationRequest(token: String) =
        LinkedMultiValueMap<String, String>().apply {
            add(SECRET_FIELD, secretKey)
            add(RESPONSE_FIELD, token)
        }

    private companion object {
        const val SECRET_FIELD = "secret"
        const val RESPONSE_FIELD = "response"
    }
}
