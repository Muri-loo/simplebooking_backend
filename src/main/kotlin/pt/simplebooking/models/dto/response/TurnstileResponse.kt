package pt.simplebooking.models.dto.response

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.fasterxml.jackson.annotation.JsonProperty

@JsonIgnoreProperties(ignoreUnknown = true)
data class TurnstileResponse(
    val success: Boolean = false,

    @JsonProperty("error-codes")
    val errorCodes: List<String> = emptyList(),

    @JsonProperty("challenge_ts")
    val challengeTs: String? = null,

    val hostname: String? = null,
    val action: String? = null,
    val cdata: String? = null
)
