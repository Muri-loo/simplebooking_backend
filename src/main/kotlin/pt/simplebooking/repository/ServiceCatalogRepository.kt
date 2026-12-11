package pt.simplebooking.repository

import com.google.cloud.firestore.FieldValue
import com.google.cloud.firestore.Firestore
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Repository
import pt.simplebooking.config.CacheNames
import pt.simplebooking.mapper.firestore.ServiceItemMapper
import pt.simplebooking.models.bo.ServiceItem
import pt.simplebooking.config.Firestore as FirestoreConstants

@Repository
class ServiceCatalogRepository(
    private val firestore: Firestore
) {

    private val collection by lazy {
        firestore.collection(FirestoreConstants.Collections.SERVICE_CATALOGS)
    }

    @Cacheable(value = [CacheNames.SERVICE_CATALOG_BY_BUSINESS], key = "#businessId")
    fun findByBusinessId(businessId: String): List<ServiceItem>? {
        val document = collection
            .document(businessId)
            .get()
            .get()

        if (!document.exists()) {
            return null
        }

        return document.get(
            FirestoreConstants.Fields.ServiceCatalog.SERVICES
        )?.let(ServiceItemMapper::fromRaw)
            ?: emptyList()
    }

    @CacheEvict(
        value = [CacheNames.SERVICE_CATALOG_BY_BUSINESS],
        key = "#businessId"
    )
    fun addService(businessId: String, service: ServiceItem) {
        val catalogReference = collection.document(businessId)

        firestore.runTransaction<Unit> { transaction ->
            val catalog = transaction.get(catalogReference).get()

            if (catalog.exists().not()) {
                transaction.set(
                    catalogReference,
                    mapOf(
                        FirestoreConstants.Fields.ServiceCatalog.BUSINESS_ID to
                                businessId,
                        FirestoreConstants.Fields.ServiceCatalog.SERVICES to
                                listOf(ServiceItemMapper.toMap(service)),
                        FirestoreConstants.Fields.ServiceCatalog.CREATED_AT to
                                FieldValue.serverTimestamp(),
                        FirestoreConstants.Fields.ServiceCatalog.UPDATED_AT to
                                FieldValue.serverTimestamp()
                    )
                )
                return@runTransaction
            }

            val services = catalog.get(
                FirestoreConstants.Fields.ServiceCatalog.SERVICES
            )?.let(ServiceItemMapper::fromRaw)
                ?: emptyList()

            transaction.update(
                catalogReference,
                mapOf(
                    FirestoreConstants.Fields.ServiceCatalog.SERVICES to
                            (services + service).map(ServiceItemMapper::toMap),
                    FirestoreConstants.Fields.ServiceCatalog.UPDATED_AT to
                            FieldValue.serverTimestamp()
                )
            )
        }.get()
    }

    @CacheEvict(
        value = [CacheNames.SERVICE_CATALOG_BY_BUSINESS],
        key = "#businessId"
    )
    fun removeService(businessId: String, serviceId: String): RemoveServiceResult {
        val catalogReference = collection
            .document(businessId)

        return firestore.runTransaction { transaction ->
            val catalog = transaction.get(catalogReference).get()

            if (!catalog.exists()) {
                return@runTransaction RemoveServiceResult.CatalogNotFound
            }

            if (
                catalog.getString(
                    FirestoreConstants.Fields.ServiceCatalog.BUSINESS_ID
                ) != businessId
            ) {
                return@runTransaction RemoveServiceResult.BusinessMismatch
            }

            val services = try {
                ServiceItemMapper.fromRaw(
                    catalog.get(FirestoreConstants.Fields.ServiceCatalog.SERVICES)
                )
            } catch (ex: IllegalArgumentException) {
                return@runTransaction RemoveServiceResult.InvalidCatalog(ex)
            }

            val updatedServices = services.filterNot { it.id == serviceId }

            if (updatedServices.size == services.size) {
                return@runTransaction RemoveServiceResult.ServiceNotFound
            }

            transaction.update(
                catalogReference,
                mapOf(
                    FirestoreConstants.Fields.ServiceCatalog.SERVICES to
                            updatedServices.map(ServiceItemMapper::toMap),
                    FirestoreConstants.Fields.ServiceCatalog.UPDATED_AT to
                            FieldValue.serverTimestamp()
                )
            )

            RemoveServiceResult.Removed
        }.get()
    }
}

sealed interface RemoveServiceResult {
    data object Removed : RemoveServiceResult
    data object CatalogNotFound : RemoveServiceResult
    data object BusinessMismatch : RemoveServiceResult
    data object ServiceNotFound : RemoveServiceResult
    data class InvalidCatalog(val cause: Exception) : RemoveServiceResult
}
