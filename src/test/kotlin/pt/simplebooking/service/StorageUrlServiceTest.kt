package pt.simplebooking.service

import com.google.auth.ServiceAccountSigner
import com.google.cloud.storage.Blob
import com.google.cloud.storage.Storage
import com.google.cloud.storage.StorageException
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.IOException
import java.net.URI
import java.net.URL
import kotlin.test.assertEquals
import kotlin.test.assertNull

class StorageUrlServiceTest {

    private val storage = mockk<Storage>()
    private val blob = mockk<Blob>()

    private lateinit var service: StorageUrlService

    @BeforeEach
    fun setup() {
        service = StorageUrlService(storage, BUCKET)
        every { blob.name } returns OBJECT_PATH
        every { storage.get(BUCKET, OBJECT_PATH) } returns blob
    }

    @Test
    fun shouldReturnSignedUrlForOwnBucket() {
        every { storage.signUrl(any(), any(), any(), *anyVararg()) } returns SIGNED_URL

        assertEquals(SIGNED_URL.toString(), service.resolve(GS_URL))
    }

    @Test
    fun shouldReturnNullWhenSigningFails() {
        every { storage.signUrl(any(), any(), any(), *anyVararg()) } throws
            ServiceAccountSigner.SigningException("signing failed", IOException("denied"))

        assertNull(service.resolve(GS_URL))
    }

    @Test
    fun shouldReturnNullWhenStorageLookupFails() {
        every { storage.get(BUCKET, OBJECT_PATH) } throws StorageException(403, "denied")

        assertNull(service.resolve(GS_URL))
    }

    @Test
    fun shouldReturnNullForUrlsOutsideConfiguredBucket() {
        assertNull(service.resolve("gs://other-bucket/$OBJECT_PATH"))
    }

    @Test
    fun shouldReturnNullForNonGsUrls() {
        assertNull(service.resolve("https://example.com/$OBJECT_PATH"))
    }

    private companion object {
        const val BUCKET = "test-bucket"
        const val OBJECT_PATH = "businesses/1/images/photo.png"
        const val GS_URL = "gs://$BUCKET/$OBJECT_PATH"
        val SIGNED_URL: URL = URI.create("https://storage.googleapis.com/$BUCKET/$OBJECT_PATH?signed=true").toURL()
    }
}
