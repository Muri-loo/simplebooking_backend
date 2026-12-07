package pt.simplebooking

import com.google.cloud.firestore.Firestore
import com.google.cloud.storage.Storage
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(
    properties = [
        "app.cors.allowed-origins=http://localhost:5173",
        "app.firebase.project-id=simplebooking-ts-db563",
        "app.logging.trace-project-id=test-project",
        "app.turnstile.secret-key=test-secret",
        "firebase.storage-bucket=test-bucket",
        "SWAGGER_ENABLED=false"
    ]
)
@AutoConfigureMockMvc
class SwaggerDisabledTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var firebaseApp: FirebaseApp

    @MockitoBean
    private lateinit var firebaseAuth: FirebaseAuth

    @MockitoBean
    private lateinit var firestore: Firestore

    @MockitoBean
    private lateinit var storage: Storage

    @Test
    fun shouldNotExposeOpenApiDocsWhenSwaggerIsDisabled() {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isNotFound)
    }

    @Test
    fun shouldNotExposeSwaggerUiWhenSwaggerIsDisabled() {
        mockMvc.perform(get("/swagger-ui.html")).andExpect(status().isNotFound)
    }
}
