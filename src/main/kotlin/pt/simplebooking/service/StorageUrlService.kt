package pt.simplebooking.service

import com.google.cloud.storage.BlobInfo
import com.google.cloud.storage.Storage
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.util.concurrent.TimeUnit

@Service
class StorageUrlService(
    private val storage: Storage,

    @Value("\${firebase.storage-bucket}")
    private val bucketName: String
) {

    fun resolve(gsUrl: String): String? {
        val objectPath = gsUrl
            .takeIf { it.startsWith(GS_SCHEME) }
            ?.removePrefix(GS_SCHEME)
            ?.takeIf { it.substringBefore('/') == bucketName }
            ?.substringAfter('/', missingDelimiterValue = "")
            ?.takeIf { it.isNotBlank() }
            ?: return null

        return storage.get(bucketName, objectPath)?.let { blob ->
            storage.signUrl(
                BlobInfo.newBuilder(bucketName, blob.name).build(),
                SIGNED_URL_TTL_MINUTES,
                TimeUnit.MINUTES,
                Storage.SignUrlOption.withV4Signature()
            ).toString()
        }
    }

    private companion object {
        const val GS_SCHEME = "gs://"
        const val SIGNED_URL_TTL_MINUTES = 15L
    }
}
