package pt.simplebooking.config

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient

@Configuration
class TurnstileConfig(
    @Value("\${app.turnstile.secret-key:}")
    secretKey: String,
    @Value("\${app.turnstile.verify-url:https://challenges.cloudflare.com/turnstile/v0/siteverify}")
    private val verifyUrl: String
) {

    init {
        require(secretKey.isNotBlank()) {
            "TURNSTILE_SECRET_KEY is required."
        }
    }

    @Bean
    fun turnstileRestClient(): RestClient =
        RestClient.builder()
            .baseUrl(verifyUrl)
            .build()
}
