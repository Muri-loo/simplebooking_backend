package pt.simplebooking.config

import java.net.http.HttpClient
import java.time.Duration
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.web.client.RestClient

@Configuration
class TurnstileConfig(
    @Value("\${app.turnstile.secret-key:}")
    secretKey: String,
    @Value("\${app.turnstile.verify-url:https://challenges.cloudflare.com/turnstile/v0/siteverify}")
    private val verifyUrl: String,
    @Value("\${app.turnstile.connect-timeout-ms:5000}")
    private val connectTimeoutMs: Long,
    @Value("\${app.turnstile.read-timeout-ms:10000}")
    private val readTimeoutMs: Long
) {

    init {
        require(secretKey.isNotBlank()) {
            "TURNSTILE_SECRET_KEY is required."
        }
        require(connectTimeoutMs > 0) {
            "app.turnstile.connect-timeout-ms must be positive."
        }
        require(readTimeoutMs > 0) {
            "app.turnstile.read-timeout-ms must be positive."
        }
    }

    @Bean
    fun turnstileRestClient(): RestClient =
        RestClient.builder()
            .baseUrl(verifyUrl)
            .requestFactory(turnstileRequestFactory())
            .build()

    private fun turnstileRequestFactory(): JdkClientHttpRequestFactory {
        val httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(connectTimeoutMs))
            .build()
        return JdkClientHttpRequestFactory(httpClient).apply {
            setReadTimeout(Duration.ofMillis(readTimeoutMs))
        }
    }
}
