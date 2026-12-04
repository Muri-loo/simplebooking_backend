package pt.simplebooking.service

import com.google.cloud.storage.BlobInfo
import com.google.cloud.storage.Storage
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import pt.simplebooking.config.AppLogger
import java.util.concurrent.TimeUnit

@Service
class StorageUrlService(
    private val storage: Storage,

    @Value("\${firebase.storage-bucket}")
    private val bucketName: String
) {

    private val logger = AppLogger.getLogger(StorageUrlService::class.java)

    fun resolve(gsUrl: String): String? {
        val objectPath = gsUrl
            .takeIf { it.startsWith(GS_SCHEME) }
            ?.removePrefix(GS_SCHEME)
            ?.takeIf { it.substringBefore('/') == bucketName }
            ?.substringAfter('/', missingDelimiterValue = "")
            ?.takeIf { it.isNotBlank() }
            ?: return null

        return runCatching { signedUrl(objectPath) }
            .onFailure { logger.warn("Failed to resolve storage URL for {}", gsUrl, it) }
            .getOrNull()
    }

    private fun signedUrl(objectPath: String): String? =
        storage.get(bucketName, objectPath)?.let { blob ->
            storage.signUrl(
                BlobInfo.newBuilder(bucketName, blob.name).build(),
                SIGNED_URL_TTL_MINUTES,
                TimeUnit.MINUTES,
                Storage.SignUrlOption.withV4Signature()
            ).toString()
        }

    private companion object {
        const val GS_SCHEME = "gs://"
        const val SIGNED_URL_TTL_MINUTES = 15L
    }
}
