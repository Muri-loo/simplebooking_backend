package pt.simplebooking.repository

import com.google.api.core.ApiFuture
import com.google.api.core.ApiFutures
import com.google.cloud.firestore.CollectionReference
import com.google.cloud.firestore.DocumentReference
import com.google.cloud.firestore.DocumentSnapshot
import com.google.cloud.firestore.Firestore
import com.google.cloud.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.aop.framework.ProxyFactory
import org.springframework.cache.annotation.AnnotationCacheOperationSource
import org.springframework.cache.concurrent.ConcurrentMapCacheManager
import org.springframework.cache.interceptor.CacheInterceptor
import org.springframework.cache.support.NullValue
import org.springframework.data.redis.cache.RedisCache
import org.springframework.data.redis.connection.RedisConnectionFactory
import pt.simplebooking.config.RedisConfig
import pt.simplebooking.config.Firestore as FirestoreConstants
import pt.simplebooking.models.bo.ServiceItem
import kotlin.test.assertEquals
import kotlin.test.assertIs

class ServiceCatalogCacheTest {

    private val mockFirestore = mockk<Firestore>()
    private val catalogCollection = mockk<CollectionReference>()
    private val catalogReference = mockk<DocumentReference>()
    private val catalogFuture = mockk<ApiFuture<DocumentSnapshot>>()
    private val catalogSnapshot = mockk<DocumentSnapshot>()
    private val transaction = mockk<Transaction>()

    private lateinit var repository: ServiceCatalogRepository

    @BeforeEach
    fun setup() {
        repository = ServiceCatalogRepository(mockFirestore)

        every {
            mockFirestore.collection(FirestoreConstants.Collections.SERVICE_CATALOGS)
        } returns catalogCollection

        every { catalogCollection.document(BUSINESS_ID) } returns catalogReference
        every { catalogReference.get() } returns catalogFuture
        every { catalogFuture.get() } returns catalogSnapshot
        every { catalogSnapshot.exists() } returns true
        every {
            catalogSnapshot.getString(
                FirestoreConstants.Fields.ServiceCatalog.BUSINESS_ID
            )
        } returns BUSINESS_ID
        every {
            catalogSnapshot.get(FirestoreConstants.Fields.ServiceCatalog.SERVICES)
        } returns existingServices

        every { transaction.get(catalogReference) } returns catalogFuture
        every {
            transaction.update(catalogReference, any<Map<String, Any>>())
        } returns transaction
        every {
            mockFirestore.runTransaction<RemoveServiceResult>(any())
        } answers {
            val callback = firstArg<Transaction.Function<RemoveServiceResult>>()
            ApiFutures.immediateFuture(callback.updateCallback(transaction))
        }
    }

    @Test
    fun shouldReadOnceFromFirestoreWhenCatalogIsCached() {
        val cachedRepository = cachedRepository(repository)

        val first = cachedRepository.findByBusinessId(BUSINESS_ID)
        val second = cachedRepository.findByBusinessId(BUSINESS_ID)

        assertEquals(first, second)
        verify(exactly = 1) { catalogReference.get() }
    }

    @Test
    fun shouldEvictCachedCatalogWhenServiceIsRemoved() {
        val cachedRepository = cachedRepository(repository)

        cachedRepository.findByBusinessId(BUSINESS_ID)
        val result = cachedRepository.removeService(BUSINESS_ID, SERVICE_ID)
        cachedRepository.findByBusinessId(BUSINESS_ID)

        assertEquals(RemoveServiceResult.Removed, result)
        verify(exactly = 2) { catalogReference.get() }
    }

    @Test
    fun shouldRoundTripCachedServicesWithConfiguredSerializer() {
        val serializationPair = redisCacheSerializationPair()
        val services = listOf(
            ServiceItem(
                id = "service-1",
                name = "Haircut",
                color = "#ffffff",
                durationMinutes = 30,
                price = 13
            )
        )

        val restored = serializationPair.read(serializationPair.write(services))

        assertEquals(services, restored)
    }

    @Test
    fun shouldRoundTripNullValueWithConfiguredSerializer() {
        val serializationPair = redisCacheSerializationPair()

        val restored = serializationPair.read(serializationPair.write(NullValue.INSTANCE))

        assertIs<NullValue>(restored)
    }

    private fun cachedRepository(target: ServiceCatalogRepository): ServiceCatalogRepository {
        val interceptor = CacheInterceptor().apply {
            setCacheManager(ConcurrentMapCacheManager())
            setCacheOperationSource(AnnotationCacheOperationSource())
            afterPropertiesSet()
            afterSingletonsInstantiated()
        }

        return ProxyFactory(target).apply {
            isProxyTargetClass = true
            addAdvice(interceptor)
        }.proxy as ServiceCatalogRepository
    }

    private fun redisCacheSerializationPair() =
        (RedisConfig()
            .cacheManager(mockk<RedisConnectionFactory>(relaxed = true))
            .getCache(CACHE_NAME) as RedisCache)
            .cacheConfiguration
            .valueSerializationPair

    private companion object {
        const val BUSINESS_ID = "business-123"
        const val SERVICE_ID = "service-1"
        const val CACHE_NAME = "service-catalog-by-business"

        val existingServices = listOf(
            mapOf<String, Any>(
                "id" to "service-1",
                "name" to "Haircut",
                "price" to 13
            ),
            mapOf<String, Any>(
                "id" to "service-2",
                "name" to "Beard",
                "price" to 8
            )
        )
    }
}
