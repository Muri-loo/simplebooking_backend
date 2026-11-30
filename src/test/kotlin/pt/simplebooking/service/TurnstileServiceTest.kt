package pt.simplebooking.service

import org.hamcrest.Matchers.containsString
import org.junit.jupiter.api.Test
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import pt.simplebooking.error.AuthenticationFailedException
import pt.simplebooking.error.ExternalServiceFailureException
import pt.simplebooking.error.InvalidRequestException
import kotlin.test.assertFailsWith

class TurnstileServiceTest {

    private val builder = RestClient.builder()
        .baseUrl(VERIFY_URL)
        .configureMessageConverters { it.registerDefaults() }

    private val server = MockRestServiceServer.bindTo(builder).build()

    private val service = TurnstileService(builder.build(), SECRET_KEY)

    @Test
    fun shouldAcceptAValidToken() {
        server.expect(requestTo(VERIFY_URL))
            .andExpect(method(HttpMethod.POST))
            .andExpect(content().string(containsString("$SECRET_FIELD=$SECRET_KEY")))
            .andExpect(content().string(containsString("$RESPONSE_FIELD=$VALID_TOKEN")))
            .andRespond(withSuccess(SUCCESS_BODY, MediaType.APPLICATION_JSON))

        service.verify(VALID_TOKEN)

        server.verify()
    }

    @Test
    fun shouldRejectAnInvalidToken() {
        server.expect(requestTo(VERIFY_URL))
            .andRespond(withSuccess(REJECTED_BODY, MediaType.APPLICATION_JSON))

        val ex = assertFailsWith<AuthenticationFailedException> {
            service.verify(VALID_TOKEN)
        }

        kotlin.test.assertEquals("Turnstile verification failed", ex.message)
    }

    @Test
    fun shouldRejectABlankTokenWithoutCallingCloudflare() {
        assertFailsWith<InvalidRequestException> {
            service.verify("   ")
        }

        server.verify()
    }

    @Test
    fun shouldReportAnUpstreamFailure() {
        server.expect(requestTo(VERIFY_URL))
            .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE))

        val ex = assertFailsWith<ExternalServiceFailureException> {
            service.verify(VALID_TOKEN)
        }

        kotlin.test.assertEquals("Turnstile verification is unavailable", ex.message)
    }

    private companion object {
        const val VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify"
        const val SECRET_KEY = "test-secret"
        const val VALID_TOKEN = "valid-token"
        const val SECRET_FIELD = "secret"
        const val RESPONSE_FIELD = "response"
        const val SUCCESS_BODY = """{"success":true}"""
        const val REJECTED_BODY =
            """{"success":false,"error-codes":["invalid-input-response"]}"""
    }
}
